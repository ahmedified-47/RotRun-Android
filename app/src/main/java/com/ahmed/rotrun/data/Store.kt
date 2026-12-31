package com.ahmed.rotrun.data

import android.app.Activity
import android.content.Context
import com.ahmed.rotrun.billing.PlayBilling
import com.ahmed.rotrun.icon.LauncherIcons
import com.ahmed.rotrun.logic.AccountEntitlements
import com.ahmed.rotrun.logic.BlockRules
import com.ahmed.rotrun.logic.BrainHealthLevel
import com.ahmed.rotrun.logic.LaunchPaywall
import com.ahmed.rotrun.logic.LaunchPaywallDecision
import com.ahmed.rotrun.logic.Lockout
import com.ahmed.rotrun.logic.OfferQuotes
import com.ahmed.rotrun.logic.PlayCatalog
import com.ahmed.rotrun.logic.ShieldKind
import com.ahmed.rotrun.logic.UsageGuard
import com.ahmed.rotrun.logic.UsageReading
import com.ahmed.rotrun.logic.PaywallGate
import com.ahmed.rotrun.logic.Products
import com.ahmed.rotrun.logic.Scoring
import com.ahmed.rotrun.watch.BlockScheduler
import com.ahmed.rotrun.watch.WatchController
import com.ahmed.rotrun.widget.BrainWidgetProvider
import com.ahmed.rotrun.widget.FocusWidgetProvider
import java.lang.ref.WeakReference
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

sealed interface UiPulse {
    data object OpenFocusChooser : UiPulse
    data object ShowAudioSlap : UiPulse
    data object OpenPaywall : UiPulse
    data object OpenChat : UiPulse
}

class RotRunRepository(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("rotrun", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Any()

    private val _state = MutableStateFlow(load())
    val state: StateFlow<SavedState> = _state.asStateFlow()

    private val _usage = MutableStateFlow(UsageSnapshot())
    val usage: StateFlow<UsageSnapshot> = _usage.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _installed = MutableStateFlow<List<TrackedApp>>(emptyList())
    val installed: StateFlow<List<TrackedApp>> = _installed.asStateFlow()

    private val _access = MutableStateFlow(DeviceAccess())
    val access: StateFlow<DeviceAccess> = _access.asStateFlow()

    private val _entitlementResolution = MutableStateFlow(false)
    val entitlementResolution: StateFlow<Boolean> = _entitlementResolution.asStateFlow()

    private val _paywallRequests = MutableStateFlow(0)
    val paywallRequests: StateFlow<Int> = _paywallRequests.asStateFlow()

    private val _batteryAsk = MutableStateFlow(false)
    val batteryAsk: StateFlow<Boolean> = _batteryAsk.asStateFlow()

    private val _pulses = MutableSharedFlow<UiPulse>(extraBufferCapacity = 8)
    val pulses: SharedFlow<UiPulse> = _pulses.asSharedFlow()
    private var host: WeakReference<Activity>? = null
    val backend = Backend(app, this)
    private val billing = PlayBilling(
        app,
        ::applyPlayEntitlement,
        ::toast,
        accountId = { backend.userId },
        onPurchases = ::syncPlayPurchases,
    )
    private val launchFinished = AtomicBoolean(false)
    private var entitlementSettled = false
    @Volatile private var suppressHomePaywallOnce = false
    @Volatile private var coldLaunchPaywallPending = true
    private val cachedPremiumAtLaunch = _state.value.premiumActive()
    private var playSettled = false
    private var playActive = false
    private var playProductId: String? = null
    private var playLifetime = false
    private var serverSettled = false
    private var serverFetchOk = false
    private var serverGrant: AccountEntitlements.Grant? = null
    private var awaitingRestore = false

    fun attach(activity: Activity) {
        host = WeakReference(activity)
    }

    fun requestPaywall() {
        if (!PaywallGate.shows) return
        billing.refresh()
        _paywallRequests.value = _paywallRequests.value + 1
        _pulses.tryEmit(UiPulse.OpenPaywall)
    }

    fun refreshCatalog() {
        billing.refresh()
    }

    fun clearToast() {
        _toast.value = null
    }

    fun toast(message: String) {
        _toast.value = message
    }

    fun onLaunch() {
        update { current ->
            var next = rollDay(current)
            next = expireFocus(next)
            next = clampRewards(next)
            next
        }
        val state = _state.value
        val watching = state.focus != null || state.blockers.any { it.apps.isNotEmpty() } || state.appLists.any { it.apps.isNotEmpty() }
        // When the watcher starts, it calls finishLaunch after startForeground.
        // Doing that work here first blows the foreground-service deadline.
        if (!watching) finishLaunch()
    }

    fun finishLaunch() {
        if (!launchFinished.compareAndSet(false, true)) return
        billing.start()
        backend.restore()
        refreshAccountEntitlements()
        BlockScheduler.scheduleNext(app, _state.value)
        com.ahmed.rotrun.watch.UpgradeReminders.sync(app, _state.value)
        com.ahmed.rotrun.watch.RefreshWork.enqueue(app)
        refreshAccess()
        refreshUsage()
        loadInstalled()
        considerBatteryPrompt(_state.value)
        LauncherIcons.apply(app, _state.value.appIcon)
        scope.launch(Dispatchers.IO) { backend.syncAccount(_state.value, allowPull = true) }
        refreshFriendCameo()
    }

    fun refreshFriendCameo() {
        if (!_state.value.friendCameo) return
        scope.launch(Dispatchers.IO) {
            val graph = backend.loadFriendGraph() ?: return@launch
            val snapshot = _usage.value
            val xp = Scoring.dailyXp(
                (snapshot.todaySeconds / 60).toInt(),
                _state.value.goalHours * 60,
                _state.value.askBrainCount,
                _state.value.ransomDebit,
                _state.value.recoveryXp,
            )
            backend.rememberFriendCameo(graph, xp)
        }
    }

    fun onForeground() {
        rollOpenDay()
        refreshAccess()
        refreshUsage()
        loadInstalled()
        billing.start()
        refreshAccountEntitlements()
        com.ahmed.rotrun.watch.RotRoutineAlarms.rescheduleAll(app)
        com.ahmed.rotrun.watch.UpgradeReminders.sync(app, _state.value)
        refreshFriendCameo()
        com.ahmed.rotrun.watch.RotNudges.consider(app, this)
    }

    fun declineUsageAccess() {
        toast("Usage access is off. Connect it from Home or Settings.")
    }

    fun refreshAccess() {
        _access.value = DeviceAccessReader.read(app)
    }

    fun dismissBatteryAsk() {
        app.getSharedPreferences("rotrun.flags", Context.MODE_PRIVATE).edit().putBoolean("battery.prompted", true).apply()
        _batteryAsk.value = false
    }

    fun refreshUsage() {
        rollOpenDay()
        _refreshing.value = true
        scope.launch {
            val snapshot = withContext(Dispatchers.Default) { UsageReader.read(app, _state.value) }
            applyUsage(snapshot)
            val kept = _usage.value
            publishWidget()
            _refreshing.value = false
            withContext(Dispatchers.IO) {
                backend.syncScreenTime(kept)
                backend.syncStreak(_state.value)
                if (kept.authorized) {
                    val xp = Scoring.dailyXp((kept.todaySeconds / 60).toInt(), _state.value.goalHours * 60, _state.value.askBrainCount, _state.value.ransomDebit, _state.value.recoveryXp)
                    backend.syncXp(xp, backend.savedDisplayName())
                }
            }
        }
    }

    fun loadInstalled() {
        scope.launch {
            val apps = withContext(Dispatchers.Default) { UsageReader.installedApps(app) }
            _installed.value = apps
        }
    }

    fun update(block: (SavedState) -> SavedState) {
        val previous: SavedState
        val next: SavedState
        synchronized(lock) {
            previous = _state.value
            next = block(previous)
            _state.value = next
            persist(next)
        }
        publishWidget()
        WatchController.sync(app, next)
        if (previous.premiumActive() != next.premiumActive()) {
            com.ahmed.rotrun.watch.UpgradeReminders.sync(app, next)
        }
        if (previous.appIcon != next.appIcon) LauncherIcons.apply(app, next.appIcon)
        if (previous.blockers != next.blockers || previous.appLists != next.appLists) {
            considerBatteryPrompt(next)
            scope.launch(Dispatchers.IO) { backend.pushBlockers(next) }
        }
    }

    fun wouldExceedFreeCap(proposed: Set<String>, exceptBlocker: String? = null, exceptList: String? = null): Boolean =
        overFreeCap(proposed, exceptBlocker, exceptList)

    fun applyRemoteBlocks(lists: List<AppList>, blockers: List<Blocker>) {
        if (lists.isEmpty() && blockers.isEmpty()) return
        update { current ->
            val next = current.copy(
                appLists = lists.ifEmpty { current.appLists },
                blockers = blockers.ifEmpty { current.blockers },
            )
            if (entitlementSettled && !next.premiumActive()) clampFreeBlocks(next) else next
        }
    }

    fun advance() = update { com.ahmed.rotrun.logic.ShortOnboarding.advance(it, backend.signedIn) }

    fun back() = update { com.ahmed.rotrun.logic.ShortOnboarding.back(it) }

    fun finishOnboarding() = update { current ->
        val finished = com.ahmed.rotrun.logic.ShortOnboarding.finish(current)
        suppressHomePaywallOnce = true
        coldLaunchPaywallPending = false
        finished
    }

    fun declineOnboardingAccess() = update { current ->
        val gate = OfferQuotes.screenTwoGate(PlayCatalog.status.value, PlayCatalog.plans.value)
        val next = com.ahmed.rotrun.logic.ShortOnboarding.declineAccess(
            current,
            openScreenTwo = gate != OfferQuotes.ScreenTwoGate.Skip,
        )
        if (next.onboardingCompleted) {
            suppressHomePaywallOnce = true
            coldLaunchPaywallPending = false
        }
        next
    }

    fun leaveOnboardingOffer() = update { current ->
        suppressHomePaywallOnce = true
        coldLaunchPaywallPending = false
        com.ahmed.rotrun.logic.ShortOnboarding.leaveOffer(current)
    }

    fun coldLaunchPaywallDecision(): LaunchPaywallDecision = LaunchPaywall.decide(
        paywallShows = PaywallGate.shows,
        signedIn = backend.signedIn,
        onboardingCompleted = _state.value.onboardingCompleted,
        coldLaunchPending = coldLaunchPaywallPending,
        cachedPremium = cachedPremiumAtLaunch,
        entitlementsResolved = playSettled && (serverSettled || !backend.signedIn),
        premiumNow = _state.value.premiumActive(),
    )

    fun finishColdLaunchPaywall() {
        coldLaunchPaywallPending = false
    }

    fun consumeHomePaywallSuppress(): Boolean {
        val skip = suppressHomePaywallOnce
        suppressHomePaywallOnce = false
        return skip
    }

    fun declineAccess() = update { current ->
        val offerMissing = OnboardingStep.OneTimeOffer.skipped(current.copy(yearly70Dismissed = false, premium = false))
        if (current.yearly70Dismissed || offerMissing) {
            stepForward(current.copy(declinedGetAccess = true, onboardingStep = OnboardingStep.OneTimeOffer.raw))
        } else {
            current.copy(declinedGetAccess = true, onboardingStep = OnboardingStep.OneTimeOffer.raw)
        }
    }

    fun leaveOffer() = update { current ->
        val marked = current.copy(yearly70Dismissed = true, skippedOneTimeOffer = true, declinedGetAccess = true)
        stepForward(marked.copy(onboardingStep = OnboardingStep.OneTimeOffer.raw))
    }

    fun dismissYearly70() = update { it.copy(yearly70Dismissed = true, skippedOneTimeOffer = true) }

    fun purchase(productId: String) {
        val activity = host?.get()
        if (activity == null) {
            toast("Open RotRun and try that purchase again.")
            return
        }
        billing.buy(activity, productId)
    }

    fun restore() {
        awaitingRestore = true
        billing.restore()
        refreshAccountEntitlements()
    }

    fun refreshAccountEntitlements() {
        if (!backend.signedIn) {
            serverSettled = true
            serverFetchOk = true
            serverGrant = null
            reconcileEntitlements()
            publishEntitlementResolution()
            return
        }
        scope.launch(Dispatchers.IO) {
            val rows = backend.fetchEntitlements()
            withContext(Dispatchers.Main) {
                serverSettled = true
                if (rows != null) {
                    serverFetchOk = true
                    serverGrant = AccountEntitlements.activeGrant(rows, System.currentTimeMillis())
                } else {
                    serverFetchOk = false
                }
                reconcileEntitlements()
            }
        }
    }

    fun onSignedOut() {
        serverSettled = true
        serverFetchOk = true
        serverGrant = null
        reconcileEntitlements()
        publishEntitlementResolution()
    }

    private fun syncPlayPurchases(purchases: List<AccountEntitlements.PlayPurchase>) {
        if (purchases.isEmpty() || !backend.signedIn) return
        scope.launch(Dispatchers.IO) {
            backend.syncPlayPurchases(purchases)
            val rows = backend.fetchEntitlements()
            withContext(Dispatchers.Main) {
                if (rows != null) {
                    serverSettled = true
                    serverFetchOk = true
                    serverGrant = AccountEntitlements.activeGrant(rows, System.currentTimeMillis())
                    reconcileEntitlements()
                }
            }
        }
    }

    private fun applyPlayEntitlement(productId: String?, lifetime: Boolean, active: Boolean) {
        playSettled = true
        playActive = active
        playProductId = productId
        playLifetime = lifetime
        reconcileEntitlements()
    }

    private fun reconcileEntitlements() {
        val now = System.currentTimeMillis()
        val fallbackUntil = now + 400L * 24 * 60 * 60 * 1000
        val merged = AccountEntitlements.merge(
            playActive = playActive,
            playProductId = playProductId,
            playLifetime = playLifetime,
            server = serverGrant,
            now = now,
            playFallbackUntil = fallbackUntil,
        )
        val wasPremium = _state.value.premiumActive()
        if (merged != null) {
            applyGrant(merged)
            entitlementSettled = playSettled
            if (!wasPremium) toast("RotRun Premium is on.")
        } else if (
            AccountEntitlements.shouldClear(
                playSettled = playSettled,
                playActive = playActive,
                signedIn = backend.signedIn,
                serverSettled = serverSettled,
                serverFetchOk = serverFetchOk,
                merged = merged,
            )
        ) {
            update { current ->
                current.copy(premium = false, lifetime = false, productId = null, premiumUntil = 0L)
            }
            entitlementSettled = true
            update { clampFreeBlocks(it) }
        } else if (playSettled) {
            entitlementSettled = true
        }
        if (awaitingRestore && playSettled && (serverSettled || !backend.signedIn)) {
            awaitingRestore = false
            toast(
                if (_state.value.premiumActive()) "Purchases restored."
                else "No active RotRun Premium purchase found for this account.",
            )
        }
        publishEntitlementResolution()
    }

    private fun publishEntitlementResolution() {
        _entitlementResolution.value = playSettled && (serverSettled || !backend.signedIn)
    }

    private fun applyGrant(grant: AccountEntitlements.Grant) {
        update { current ->
            val next = current.copy(
                premium = true,
                lifetime = grant.lifetime,
                productId = grant.productId,
                premiumUntil = grant.premiumUntil,
            )
            val shortStep = com.ahmed.rotrun.logic.ShortOnboardingStep.fromRaw(next.onboardingStep)
            if (!next.onboardingCompleted && shortStep.isPaywall()) {
                suppressHomePaywallOnce = true
                coldLaunchPaywallPending = false
                com.ahmed.rotrun.logic.ShortOnboarding.finish(next)
            } else if (!next.onboardingCompleted && OnboardingStep.fromRaw(next.onboardingStep).let {
                    it == OnboardingStep.GetAccess || it == OnboardingStep.OneTimeOffer || it == OnboardingStep.PurchaseComplete
                }
            ) {
                stepForward(next.copy(onboardingStep = OnboardingStep.PurchaseComplete.raw - 1))
            } else {
                next
            }
        }
    }

    fun saveBlocker(blocker: Blocker): Boolean {
        val proposed = blocker.packageOrder().toSet()
        if (overFreeCap(proposed, exceptBlocker = blocker.id, exceptList = if (blocker.id == "brick") blocker.appListId else null)) {
            toast(BlockRules.FREE_LIMIT_MESSAGE)
            requestPaywall()
            return false
        }
        update { current ->
            val without = current.blockers.filterNot { it.id == blocker.id }
            val lists = if (blocker.id == "brick") {
                current.appLists.map { list ->
                    if (list.id == blocker.appListId) list.copy(apps = blocker.apps) else list
                }
            } else {
                current.appLists
            }
            current.copy(blockers = listOf(blocker) + without, appLists = lists)
        }
        toast("Saved ${blocker.name}")
        return true
    }

    fun deleteBlocker(id: String) {
        val name = _state.value.blockers.firstOrNull { it.id == id }?.name ?: "Blocker"
        update { current ->
            if (id == "brick") current else current.copy(blockers = current.blockers.filterNot { it.id == id })
        }
        toast("Deleted $name")
    }

    fun saveList(list: AppList): Boolean {
        if (overFreeCap(list.apps.map { it.packageName }.toSet(), exceptList = list.id)) {
            toast(BlockRules.FREE_LIMIT_MESSAGE)
            requestPaywall()
            return false
        }
        update { current ->
            val lists = current.appLists.toMutableList()
            val index = lists.indexOfFirst { it.id == list.id }
            if (index >= 0) lists[index] = list else lists.add(list)
            val blockers = current.blockers.map { blocker ->
                if (blocker.appListId == list.id && blocker.id == "brick") blocker.copy(apps = list.apps) else blocker
            }
            current.copy(appLists = lists, blockers = blockers)
        }
        toast("Saved ${list.name}")
        return true
    }

    fun startFocus(targetMinutes: Int?, legendary: Boolean, scopeName: String) {
        if (!_state.value.premiumActive() && scopeName != "brainrot") {
            toast(BlockRules.FREE_LIMIT_MESSAGE)
            requestPaywall()
            return
        }
        val session = FocusSession(
            startedAt = System.currentTimeMillis(),
            targetMinutes = if (legendary) null else targetMinutes,
            legendary = legendary,
            scope = scopeName,
        )
        update { it.copy(focus = session) }
        com.ahmed.rotrun.watch.ShieldSession.release()
        refreshShields()
        val target = if (legendary || targetMinutes == null) "As long as you can!" else "${targetMinutes}m"
        val apps = if (scopeName == "brainrot") "Brainrot Apps" else "All Apps"
        val legend = if (legendary) " · Legendary" else ""
        toast("Focus started · $target · $apps$legend")
    }

    fun endFocus() {
        val had = _state.value.focus != null
        val before = _state.value.recoveryXp
        update { expireFocus(it, force = true) }
        com.ahmed.rotrun.watch.ShieldSession.release()
        refreshShields()
        if (had) toast("Focus ended")
        afterRecovery(before)
    }

    fun maybeExpireFocus() {
        val session = _state.value.focus ?: return
        val target = session.targetMinutes ?: return
        if (System.currentTimeMillis() - session.startedAt < target * 60_000L) return
        val before = _state.value.recoveryXp
        update { expireFocus(it, force = false) }
        com.ahmed.rotrun.watch.ShieldSession.release()
        refreshShields()
        afterRecovery(before)
    }

    private fun afterRecovery(before: Int) {
        if (_state.value.recoveryXp <= before) return
        toast("+${Lockout.RECOVERY_XP} XP · brain recovered")
        quietAt = 0L
        refreshUsage()
    }

    fun chargeAskBrain(token: Long) {
        var charged = false
        update { current ->
            if (token == current.lastAskToken) current
            else {
                charged = true
                current.copy(askBrainCount = current.askBrainCount + 1, lastAskToken = token)
            }
        }
        if (charged) toast("−20 XP · caught rotting")
    }

    fun grantUnlock(minutes: Int): Boolean {
        if (lockedOut()) {
            toast("Brain Health is at 0%. No unlocks until it recovers.")
            return false
        }
        if (_state.value.focus != null) return false
        val until = System.currentTimeMillis() + minutes * 60_000L
        update { it.copy(unlockUntil = until) }
        return true
    }

    fun payRansom() {
        update { it.copy(ransomDebit = it.ransomDebit + 100) }
        toast("−100 XP · ransom paid")
    }

    fun noteBailout(from: String) {
        val name = from.ifBlank { "a friend" }.take(40)
        update {
            it.copy(cameoName = name, cameoKind = "bailout", cameoDay = Scoring.dayKey(), bailoutFrom = name)
        }
    }

    fun clearBailout() = update { it.copy(bailoutFrom = "") }

    fun noteAudioSlap(from: String) {
        val name = from.ifBlank { "a friend" }.take(40)
        update { it.copy(cameoName = name, cameoKind = "audioSlap", cameoDay = Scoring.dayKey()) }
        _pulses.tryEmit(UiPulse.ShowAudioSlap)
    }

    fun pinDuel(name: String, theirScore: Int = 0) {
        val who = name.ifBlank { "a friend" }.take(40)
        val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        update {
            it.copy(
                cameoName = who,
                cameoKind = "duel",
                cameoDay = Scoring.dayKey(),
                duelName = who,
                duelScore = theirScore,
                duelUntil = midnight,
            )
        }
        toast("Duel pinned vs $who. More Daily XP before midnight.")
    }

    fun connectPlayGames() = update { it.copy(playGamesConnected = true) }

    fun requestFocusChooser() {
        _pulses.tryEmit(UiPulse.OpenFocusChooser)
    }

    fun pickStyle(): String? {
        val current = _state.value
        val styles = com.ahmed.rotrun.logic.AskBrainRoute.choices(
            standardDialogue = current.standardDialogue,
            mirrorMode = com.ahmed.rotrun.logic.StylePrefs.mirrorEnabled(current.mirrorMode, current.brainCall),
            quickCheck = current.quickCheck,
            breathingExercise = current.breathingExercise,
            friendCameo = com.ahmed.rotrun.logic.StylePrefs.cameoEligible(current.friendCameo),
        )
        return com.ahmed.rotrun.logic.AskBrainRoute.choose(styles)
    }

    /** Current Brain Health, or null while usage access is off or the reading is not from today. */
    fun health(): Int? {
        rollOpenDay()
        val current = _state.value
        val usage = _usage.value
        return UsageGuard.healthToday(
            UsageReading(usage.day, usage.authorized, usage.drainSeconds, usage.todaySeconds),
            Scoring.dayKey(),
            current.focusMinutesToday(),
            BrainHealthLevel.fromLabel(current.brainHealth),
        )
    }

    /** True while the 0% lockout toggle is on and today's Brain Health sits at 0%. */
    fun lockedOut(): Boolean {
        val current = _state.value
        if (!current.zeroLockout) return false
        refreshQuietly()
        maybeExpireFocus()
        return Lockout.active(_state.value.zeroLockout, health())
    }

    fun shieldKind(): ShieldKind {
        val focus = _state.value.focus
        val locked = lockedOut()
        return when {
            locked -> ShieldKind.Lockout
            focus != null -> ShieldKind.Focus
            else -> ShieldKind.Blocked
        }
    }

    fun setZeroLockout(on: Boolean) {
        update { it.copy(zeroLockout = on, focusRecovery = if (on) it.focusRecovery else false) }
        if (on) {
            quietAt = 0L
            applyUsage(UsageReader.read(app, _state.value))
            refreshUsage()
        } else {
            com.ahmed.rotrun.watch.ShieldSession.release()
        }
        refreshShields()
    }

    fun openChat() {
        _pulses.tryEmit(UiPulse.OpenChat)
    }

    fun recordRoutine(message: String) {
        val text = message.trim()
        if (text.isEmpty()) return
        val prefs = app.getSharedPreferences("rotrun.flags", android.content.Context.MODE_PRIVATE)
        val delivered = prefs.getString("routine.delivered", "").orEmpty().split('\n').filter { it.isNotBlank() }.toMutableList()
        if (text in delivered) return
        delivered += text
        while (delivered.size > 40) delivered.removeAt(0)
        prefs.edit().putString("routine.delivered", delivered.joinToString("\n")).apply()
        backend.noteFromRot(text)
    }

    fun ingestRoutine(message: String) {
        recordRoutine(message)
        openChat()
    }

    fun setFocusRecovery(on: Boolean) = update { it.copy(focusRecovery = on && it.zeroLockout) }

    fun startRecoveryFocus(): Boolean {
        val current = _state.value
        if (!current.zeroLockout || !current.focusRecovery || current.focus != null) return false
        val session = FocusSession(
            startedAt = System.currentTimeMillis(),
            targetMinutes = Lockout.RECOVERY_MINUTES,
            legendary = false,
            scope = "brainrot",
            recovery = true,
        )
        update { it.copy(focus = session) }
        com.ahmed.rotrun.watch.ShieldSession.release()
        refreshShields()
        toast("Recovery Focus started · ${Lockout.RECOVERY_MINUTES}m")
        return true
    }

    @Volatile
    private var quietAt = 0L

    /** Keeps Brain Health fresh for the services without the backend sync refreshUsage does. */
    private fun refreshQuietly() {
        val now = System.currentTimeMillis()
        val wait = if (_state.value.zeroLockout) 5_000L else 60_000L
        if (now - quietAt < wait) return
        quietAt = now
        scope.launch {
            applyUsage(withContext(Dispatchers.Default) { UsageReader.read(app, _state.value) })
        }
    }

    private fun applyUsage(snapshot: UsageSnapshot) {
        val today = Scoring.dayKey()
        val previous = _usage.value
        val merged = UsageGuard.merge(
            UsageReading(previous.day, previous.authorized, previous.drainSeconds, previous.todaySeconds),
            UsageReading(snapshot.day, snapshot.authorized, snapshot.drainSeconds, snapshot.todaySeconds),
            today,
        )
        _usage.value = if (merged.authorized && merged.day == today && snapshot.day == today && snapshot.authorized) {
            snapshot.copy(day = today, drainSeconds = merged.drainSeconds, todaySeconds = merged.todaySeconds)
        } else if (merged.authorized && merged.day == today) {
            previous.copy(day = today, authorized = true, drainSeconds = merged.drainSeconds, todaySeconds = merged.todaySeconds)
        } else {
            UsageSnapshot(day = today)
        }
        publishWidget()
    }

    private fun refreshShields() {
        com.ahmed.rotrun.watch.BlockWatchService.refresh()
    }

    fun isBlocked(packageName: String, safety: Set<String>): Boolean {
        val current = _state.value
        val excluded = current.excluded.map { it.packageName }.toSet()
        val ordered = buildList {
            current.blockers.forEach { addAll(it.packageOrder()) }
            current.appLists.forEach { list -> addAll(list.apps.map { it.packageName }) }
        }
        val premium = current.premiumActive()
        val allowed = BlockRules.freeAllowed(ordered, premium)
        val windows = current.blockers.map { blocker ->
            val active = blocker.apps.ifEmpty {
                current.appLists.firstOrNull { it.id == blocker.appListId }?.apps.orEmpty()
            }
            BlockRules.Window(
                packages = active.map { it.packageName }.filter { it in allowed }.toSet(),
                mode = blocker.mode,
                days = blocker.days.toSet(),
                startHour = blocker.startHour,
                endHour = blocker.endHour,
                limitMinutes = blocker.limitMinutes,
            )
        }
        val focus = current.focus?.let {
            BlockRules.focusGate(
                allApps = it.scope != "brainrot",
                brainrot = brickPackages(current),
                allowed = allowed,
                premium = premium,
            )
        }
        val lockout = if (lockedOut()) allowed else null
        val nowMillis = System.currentTimeMillis()
        val seconds = if (lockout == null && focus == null && packageName !in safety && packageName !in excluded && nowMillis >= current.unlockUntil) {
            UsageReader.todaySeconds(app, packageName)
        } else {
            0L
        }
        return BlockRules.isBlocked(
            packageName = packageName,
            safety = safety,
            excluded = excluded,
            focus = focus,
            lockout = lockout,
            unlockUntil = current.unlockUntil,
            nowMillis = nowMillis,
            now = ZonedDateTime.now(),
            usageSeconds = seconds,
            windows = windows,
        )
    }

    private fun overFreeCap(proposed: Set<String>, exceptBlocker: String? = null, exceptList: String? = null): Boolean {
        val current = _state.value
        val excluded = current.excluded.map { it.packageName }.toSet()
        val existing = buildSet {
            current.blockers.forEach { blocker ->
                if (blocker.id == exceptBlocker) return@forEach
                addAll(blocker.packageOrder())
            }
            current.appLists.forEach { list ->
                if (list.id == exceptList) return@forEach
                addAll(list.apps.map { it.packageName })
            }
        }
        return BlockRules.overFreeCap(existing, proposed, excluded, current.premiumActive())
    }

    private fun clampFreeBlocks(current: SavedState): SavedState {
        if (current.premiumActive()) return current
        val excluded = current.excluded.map { it.packageName }.toSet()
        val ordered = buildList {
            current.blockers.forEach { addAll(it.packageOrder()) }
            current.appLists.forEach { list -> addAll(list.apps.map { it.packageName }) }
        }
        val allowed = BlockRules.freeAllowed(ordered, premium = false)
        fun keep(apps: List<TrackedApp>) = apps.filter { it.packageName in allowed || it.packageName in excluded }
        return current.copy(
            appLists = current.appLists.map { it.copy(apps = keep(it.apps)) },
            blockers = current.blockers.map { blocker ->
                blocker.copy(
                    apps = keep(blocker.apps),
                    modeApps = blocker.modeApps.mapValues { keep(it.value) },
                )
            },
        )
    }

    private fun considerBatteryPrompt(state: SavedState) {
        val hasApps = state.blockers.any { it.apps.isNotEmpty() } || state.appLists.any { it.apps.isNotEmpty() }
        if (!hasApps) return
        val prompted = app.getSharedPreferences("rotrun.flags", Context.MODE_PRIVATE).getBoolean("battery.prompted", false)
        if (prompted) return
        if (DeviceAccessReader.read(app).batteryUnrestricted) return
        _batteryAsk.value = true
    }

    fun safetyPackages(): Set<String> = UsageReader.safetyPackages(app)

    private fun brickPackages(current: SavedState): Set<String> {
        val brick = current.blockers.firstOrNull { it.id == "brick" } ?: return emptySet()
        val fromList = current.appLists.firstOrNull { it.id == brick.appListId }?.apps.orEmpty()
        val apps = if (brick.apps.isNotEmpty()) brick.apps else fromList
        return apps.map { it.packageName }.toSet()
    }

    private fun brainrotPackages(current: SavedState): Set<String> = brickPackages(current)

    private fun rollOpenDay() {
        val changed = synchronized(lock) {
            val previous = _state.value
            val next = clampRewards(expireFocus(rollDay(previous)))
            if (next == previous) return@synchronized false
            _state.value = next
            persist(next)
            true
        }
        if (changed) {
            publishWidget()
            WatchController.sync(app, _state.value)
        }
        val usageDay = _usage.value.day
        if (usageDay.isNotBlank() && usageDay != Scoring.dayKey()) {
            quietAt = 0L
            refreshUsage()
            refreshShields()
        }
    }

    private fun rollDay(current: SavedState): SavedState {
        val today = Scoring.dayKey()
        val yesterday = Scoring.dayKey(LocalDate.now().minusDays(1))
        val streak = Scoring.nextOpenStreak(current.lastOpenDay, current.streak, today, yesterday)
        var next = current.copy(streak = streak, longestStreak = maxOf(current.longestStreak, streak), lastOpenDay = today)
        if (next.xpDay != today) {
            next = next.copy(xpDay = today, askBrainCount = 0, ransomDebit = 0, recoveryXp = 0)
        }
        return next
    }

    private fun clampRewards(current: SavedState): SavedState {
        var next = current
        if (themeStreak(next.theme) > next.streak) next = next.copy(theme = "Grassy")
        if (iconStreak(next.appIcon) > next.streak) next = next.copy(appIcon = "Default")
        return next
    }

    private fun expireFocus(current: SavedState, force: Boolean = false): SavedState {
        val session = current.focus ?: return current
        val elapsed = System.currentTimeMillis() - session.startedAt
        val reached = session.targetMinutes != null && elapsed >= session.targetMinutes * 60_000L
        if (!force && !reached) return current
        val cap = session.targetMinutes?.times(60L)
        val creditSeconds = if (cap == null) elapsed / 1000 else minOf(elapsed / 1000, cap)
        val creditMinutes = (creditSeconds / 60).toInt().coerceAtLeast(0)
        val day = Scoring.dayKey()
        val map = current.focusMinutesByDay.toMutableMap()
        map[day] = (map[day] ?: 0) + creditMinutes
        val bonus = if (Lockout.recoveryEarned(current.focusRecovery, session.recovery, creditMinutes)) Lockout.RECOVERY_XP else 0
        return current.copy(focus = null, focusMinutesByDay = map, recoveryXp = current.recoveryXp + bonus)
    }

    private fun publishWidget() {
        val current = _state.value
        val level = com.ahmed.rotrun.logic.BrainHealthLevel.fromLabel(current.brainHealth)
        val health = Scoring.shownHealth(_usage.value.authorized, _usage.value.drainSeconds, current.focusMinutesToday(), level)
        val known = health != null
        val shown = health ?: 0
        val offenders = if (!known) {
            "Connect usage"
        } else {
            _usage.value.offenders.filter { it.seconds >= 60 }.take(3)
                .joinToString("\n") { "${it.label}  ${Scoring.formatDuration(it.seconds)}" }
                .ifBlank { "No apps yet" }
        }
        val focus = current.focus
        prefs.edit()
            .putBoolean("widget_known", known)
            .putInt("widget_health", shown)
            .putString("widget_caption", if (known) Scoring.caption(shown) else "Connect usage")
            .putString("widget_offenders", offenders)
            .putInt("widget_streak", current.streak)
            .putBoolean("widget_focus_on", focus != null)
            .putLong("widget_focus_started", focus?.startedAt ?: 0L)
            .putInt("widget_focus_target", focus?.targetMinutes ?: 0)
            .apply()
        BrainWidgetProvider.updateAll(app)
        FocusWidgetProvider.updateAll(app)
    }

    private fun load(): SavedState {
        val raw = prefs.getString("state", null) ?: return freshState()
        return runCatching { decode(JSONObject(raw)) }.getOrElse { freshState() }
    }

    private fun persist(state: SavedState) {
        prefs.edit().putString("state", encode(state).toString()).apply()
    }

    private fun encode(state: SavedState): JSONObject = JSONObject().apply {
        put("onboardingCompleted", state.onboardingCompleted)
        put("onboardingStep", state.onboardingStep)
        put("pendingResumeStep", state.pendingResumeStep ?: -1)
        put("premium", state.premium)
        put("productId", state.productId ?: "")
        put("premiumUntil", state.premiumUntil)
        put("lifetime", state.lifetime)
        put("introUsed", state.introUsed)
        put("declinedGetAccess", state.declinedGetAccess)
        put("skippedOneTimeOffer", state.skippedOneTimeOffer)
        put("yearly70Dismissed", state.yearly70Dismissed)
        put("upgradeReminders", state.upgradeReminders)
        put("chatDay", state.chatDay)
        put("chatCount", state.chatCount)
        put("persona", state.persona ?: "")
        put("screenTimeAffect", state.screenTimeAffect ?: "")
        put("triedReduce", state.triedReduce ?: "")
        put("loseControl", state.loseControl ?: "")
        put("goal", state.goal ?: "")
        put("ageRange", state.ageRange ?: "")
        put("rotReveal", state.rotReveal.toDouble())
        put("estimatedDailyHours", state.estimatedDailyHours)
        put("peakFocus", state.peakFocus)
        put("goalHours", state.goalHours)
        put("brainHealth", state.brainHealth)
        put("theme", state.theme)
        put("appIcon", state.appIcon)
        put("standardDialogue", state.standardDialogue)
        put("breathingExercise", state.breathingExercise)
        put("mirrorMode", state.mirrorMode)
        put("brainCall", state.brainCall)
        put("quickCheck", state.quickCheck)
        put("friendCameo", state.friendCameo)
        put("streak", state.streak)
        put("longestStreak", state.longestStreak)
        put("lastOpenDay", state.lastOpenDay)
        put("askBrainCount", state.askBrainCount)
        put("ransomDebit", state.ransomDebit)
        put("xpDay", state.xpDay)
        put("zeroLockout", state.zeroLockout)
        put("focusRecovery", state.focusRecovery)
        put("recoveryXp", state.recoveryXp)
        put("focusMinutesByDay", JSONObject(state.focusMinutesByDay.mapValues { it.value }))
        put("appLists", JSONArray().apply { state.appLists.forEach { put(encodeList(it)) } })
        put("blockers", JSONArray().apply { state.blockers.forEach { put(encodeBlocker(it)) } })
        put("excluded", JSONArray().apply { state.excluded.forEach { put(encodeApp(it)) } })
        put("unlockUntil", state.unlockUntil)
        state.focus?.let { put("focus", encodeFocus(it)) }
        put("playGamesConnected", state.playGamesConnected)
        put("cameoName", state.cameoName)
        put("cameoKind", state.cameoKind)
        put("cameoDay", state.cameoDay)
        put("duelName", state.duelName)
        put("duelScore", state.duelScore)
        put("duelUntil", state.duelUntil)
        put("lastAskToken", state.lastAskToken)
        put("bailoutFrom", state.bailoutFrom)
    }

    private fun decode(json: JSONObject): SavedState {
        val fresh = freshState()
        val lists = json.optJSONArray("appLists").toLists().ifEmpty { fresh.appLists }
        val blockers = json.optJSONArray("blockers").toBlockers().ifEmpty { fresh.blockers }
        val focusJson = json.optJSONObject("focus")
        return SavedState(
            onboardingCompleted = json.optBoolean("onboardingCompleted"),
            onboardingStep = if (json.optBoolean("onboardingCompleted")) {
                json.optInt("onboardingStep")
            } else {
                json.optInt("onboardingStep").takeIf { it in 0..com.ahmed.rotrun.logic.ShortOnboardingStep.OneTimeOffer.raw } ?: 0
            },
            pendingResumeStep = json.optInt("pendingResumeStep", -1).takeIf { it >= 0 },
            premium = json.optBoolean("premium"),
            productId = json.optString("productId").ifBlank { null },
            premiumUntil = json.optLong("premiumUntil"),
            lifetime = json.optBoolean("lifetime") || json.optString("productId") == Products.LIFETIME,
            introUsed = json.optBoolean("introUsed"),
            declinedGetAccess = json.optBoolean("declinedGetAccess"),
            skippedOneTimeOffer = json.optBoolean("skippedOneTimeOffer"),
            yearly70Dismissed = json.optBoolean("yearly70Dismissed") || json.optBoolean("skippedOneTimeOffer"),
            upgradeReminders = json.optBoolean("upgradeReminders"),
            chatDay = json.optString("chatDay"),
            chatCount = json.optInt("chatCount"),
            persona = json.optString("persona").ifBlank { null },
            screenTimeAffect = json.optString("screenTimeAffect").ifBlank { null },
            triedReduce = json.optString("triedReduce").ifBlank { null },
            loseControl = json.optString("loseControl").ifBlank { null },
            goal = json.optString("goal").ifBlank { null },
            ageRange = json.optString("ageRange").ifBlank { null },
            rotReveal = json.optDouble("rotReveal", 0.35).toFloat(),
            estimatedDailyHours = json.optInt("estimatedDailyHours", 6),
            peakFocus = json.optString("peakFocus", "Work Focus"),
            goalHours = json.optInt("goalHours", 4),
            brainHealth = json.optString("brainHealth", "Medium"),
            theme = json.optString("theme", "Grassy"),
            appIcon = json.optString("appIcon", "Default"),
            standardDialogue = json.optBoolean("standardDialogue", true),
            breathingExercise = json.optBoolean("breathingExercise", true),
            mirrorMode = com.ahmed.rotrun.logic.StylePrefs.mirrorEnabled(
                json.optBoolean("mirrorMode", true),
                json.optBoolean("brainCall", json.optBoolean("mirrorMode", true)),
            ),
            brainCall = com.ahmed.rotrun.logic.StylePrefs.mirrorEnabled(
                json.optBoolean("mirrorMode", true),
                json.optBoolean("brainCall", json.optBoolean("mirrorMode", true)),
            ),
            quickCheck = json.optBoolean("quickCheck", true),
            friendCameo = json.optBoolean("friendCameo", true),
            streak = json.optInt("streak", 1),
            longestStreak = json.optInt("longestStreak", json.optInt("streak", 1)),
            lastOpenDay = json.optString("lastOpenDay"),
            askBrainCount = json.optInt("askBrainCount"),
            ransomDebit = json.optInt("ransomDebit"),
            xpDay = json.optString("xpDay"),
            zeroLockout = json.optBoolean("zeroLockout"),
            focusRecovery = json.optBoolean("focusRecovery"),
            recoveryXp = json.optInt("recoveryXp"),
            focusMinutesByDay = json.optJSONObject("focusMinutesByDay").toIntMap(),
            appLists = lists,
            blockers = blockers,
            excluded = json.optJSONArray("excluded").toApps(),
            unlockUntil = json.optLong("unlockUntil"),
            focus = focusJson?.let {
                FocusSession(
                    startedAt = it.optLong("startedAt"),
                    targetMinutes = if (it.has("targetMinutes") && !it.isNull("targetMinutes")) it.optInt("targetMinutes") else null,
                    legendary = it.optBoolean("legendary"),
                    scope = it.optString("scope", "all"),
                    recovery = it.optBoolean("recovery"),
                )
            },
            playGamesConnected = json.optBoolean("playGamesConnected"),
            cameoName = json.optString("cameoName"),
            cameoKind = json.optString("cameoKind"),
            cameoDay = json.optString("cameoDay"),
            duelName = json.optString("duelName"),
            duelScore = json.optInt("duelScore"),
            duelUntil = json.optLong("duelUntil"),
            lastAskToken = json.optLong("lastAskToken"),
            bailoutFrom = json.optString("bailoutFrom"),
        )
    }
}

fun themeStreak(theme: String): Int = when (theme) {
    "Sunrise" -> 3
    "Zen" -> 7
    "Twilight" -> 14
    "Cosmic" -> 30
    else -> 0
}

fun iconStreak(icon: String): Int = when (icon) {
    "Spark" -> 3
    "Zen" -> 7
    "Scholar" -> 14
    "Cosmic" -> 30
    else -> 0
}

fun stepForward(state: SavedState): SavedState {
    var cursor = state.onboardingStep + 1
    while (cursor <= OnboardingStep.EnableFirstRule.raw) {
        val next = OnboardingStep.fromRaw(cursor)
        if (!next.skipped(state)) return state.copy(onboardingStep = next.raw)
        cursor++
    }
    return state.copy(onboardingCompleted = true)
}

fun stepBack(state: SavedState): SavedState {
    if (state.onboardingStep <= 0) return state
    var cursor = state.onboardingStep - 1
    while (cursor > 0) {
        val next = OnboardingStep.fromRaw(cursor)
        if (!next.skipped(state)) return state.copy(onboardingStep = next.raw)
        cursor--
    }
    return state.copy(onboardingStep = 0)
}

private fun encodeApp(app: TrackedApp) = JSONObject().put("packageName", app.packageName).put("label", app.label)

private fun encodeList(list: AppList) = JSONObject()
    .put("id", list.id)
    .put("name", list.name)
    .put("apps", JSONArray().apply { list.apps.forEach { put(encodeApp(it)) } })

private fun encodeBlocker(blocker: Blocker) = JSONObject()
    .put("id", blocker.id)
    .put("name", blocker.name)
    .put("mode", blocker.mode)
    .put("appListId", blocker.appListId)
    .put("startHour", blocker.startHour)
    .put("endHour", blocker.endHour)
    .put("limitMinutes", blocker.limitMinutes)
    .put("days", JSONArray(blocker.days))
    .put("apps", JSONArray().apply { blocker.apps.forEach { put(encodeApp(it)) } })
    .put("modeApps", JSONObject().apply {
        blocker.modeApps.forEach { (mode, apps) ->
            put(mode, JSONArray().apply { apps.forEach { put(encodeApp(it)) } })
        }
    })

private fun encodeFocus(session: FocusSession) = JSONObject()
    .put("startedAt", session.startedAt)
    .put("legendary", session.legendary)
    .put("scope", session.scope)
    .put("recovery", session.recovery)
    .apply { if (session.targetMinutes != null) put("targetMinutes", session.targetMinutes) }

private fun JSONArray?.toApps(): List<TrackedApp> {
    if (this == null) return emptyList()
    return buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            val packageName = item.optString("packageName")
            if (packageName.isBlank()) continue
            add(TrackedApp(packageName, item.optString("label", packageName)))
        }
    }
}

private fun JSONArray?.toLists(): List<AppList> {
    if (this == null) return emptyList()
    return buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            add(AppList(item.optString("id"), item.optString("name"), item.optJSONArray("apps").toApps()))
        }
    }
}

private fun JSONArray?.toBlockers(): List<Blocker> {
    if (this == null) return emptyList()
    return buildList {
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            val daysJson = item.optJSONArray("days")
            val days = if (daysJson == null) {
                (0..6).toList()
            } else {
                buildList { for (day in 0 until daysJson.length()) add(daysJson.optInt(day)) }
            }
            add(
                Blocker(
                    id = item.optString("id"),
                    name = item.optString("name"),
                    mode = item.optString("mode", "allDay"),
                    appListId = item.optString("appListId", "list.brainmelt"),
                    startHour = item.optInt("startHour", 9),
                    endHour = item.optInt("endHour", 17),
                    limitMinutes = item.optInt("limitMinutes", 30),
                    days = days,
                    apps = item.optJSONArray("apps").toApps(),
                    modeApps = item.optJSONObject("modeApps").toModeApps(),
                ),
            )
        }
    }
}

private fun JSONObject?.toModeApps(): Map<String, List<TrackedApp>> {
    if (this == null) return emptyMap()
    return buildMap {
        val keys = keys()
        while (keys.hasNext()) {
            val key = keys.next()
            put(key, optJSONArray(key).toApps())
        }
    }
}

private fun JSONObject?.toIntMap(): Map<String, Int> {
    if (this == null) return emptyMap()
    return buildMap {
        val keys = keys()
        while (keys.hasNext()) {
            val key = keys.next()
            put(key, optInt(key))
        }
    }
}
