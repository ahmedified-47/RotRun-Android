package com.ahmed.rotrun.data

import android.app.Activity
import android.content.Context
import com.ahmed.rotrun.billing.PlayBilling
import com.ahmed.rotrun.icon.LauncherIcons
import com.ahmed.rotrun.logic.BrainHealthLevel
import com.ahmed.rotrun.logic.BlockRules
import com.ahmed.rotrun.logic.CameoOffer
import com.ahmed.rotrun.logic.FriendCameoSurface
import com.ahmed.rotrun.logic.InterventionXp
import com.ahmed.rotrun.logic.withoutAppList
import com.ahmed.rotrun.logic.PaywallGate
import com.ahmed.rotrun.logic.Products
import com.ahmed.rotrun.logic.PurchaseSignIn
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
import kotlinx.coroutines.CancellationException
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
    data object ClosePaywall : UiPulse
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
    private val _purchaseError = MutableStateFlow<String?>(null)
    val purchaseError: StateFlow<String?> = _purchaseError.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _installed = MutableStateFlow<List<TrackedApp>>(emptyList())
    val installed: StateFlow<List<TrackedApp>> = _installed.asStateFlow()

    private val _access = MutableStateFlow(DeviceAccess())
    val access: StateFlow<DeviceAccess> = _access.asStateFlow()

    private val _batteryAsk = MutableStateFlow(false)
    val batteryAsk: StateFlow<Boolean> = _batteryAsk.asStateFlow()

    private val _accessGate = MutableStateFlow(false)
    val accessGate: StateFlow<Boolean> = _accessGate.asStateFlow()

    private val _pulses = MutableSharedFlow<UiPulse>(extraBufferCapacity = 8)
    val pulses: SharedFlow<UiPulse> = _pulses.asSharedFlow()

    /** Stays set until the paywall is dismissed. A SharedFlow pulse can be missed while a dialog is closing. */
    private val _paywallOpen = MutableStateFlow(false)
    val paywallOpen: StateFlow<Boolean> = _paywallOpen.asStateFlow()
    private var host: WeakReference<Activity>? = null
    val backend = Backend(app, this)

    private val _goalStreak = MutableStateFlow(backend.cachedGoalStreak())
    val goalStreak: StateFlow<Int> = _goalStreak.asStateFlow()

    fun showGoalStreak(value: Int) {
        _goalStreak.value = value.coerceAtLeast(0)
    }
    private val billing = PlayBilling(
        app,
        accountId = { backend.userId },
        onEntitlement = ::applyEntitlement,
        storedGrant = { _state.value.productId to _state.value.purchaseToken },
        onMessage = ::note,
        onPurchased = { dismissPaywall() },
        sync = { purchases -> backend.syncPlayPurchases(purchases) },
    )

    init {
        backend.bindPlaySync { billing.uploadOwned() }
        backend.onSignedIn = { billing.start() }
        refreshAccess()
    }
    private val launchFinished = AtomicBoolean(false)
    private var usageGeneration = 0

    fun attach(activity: Activity) {
        host = WeakReference(activity)
    }

    fun requestPaywall() {
        if (!PaywallGate.shows) return
        _paywallOpen.value = true
        _pulses.tryEmit(UiPulse.OpenPaywall)
    }

    fun dismissPaywall() {
        _paywallOpen.value = false
        _pulses.tryEmit(UiPulse.ClosePaywall)
    }

    fun clearToast() {
        _toast.value = null
    }

    fun toast(message: String) {
        _toast.value = message
    }

    private fun note(message: String) {
        _purchaseError.value = message
        toast(message)
    }

    fun onLaunch() {
        update { current ->
            var next = rollDay(current)
            next = expireFocus(next)
            next = clampRewards(next)
            next = capStoredBlocks(next)
            next
        }
        val state = _state.value
        val startWatcher = com.ahmed.rotrun.logic.BlockArming.shouldWatch(
            armingReady(),
            state.focus != null,
            state.blockers.any { it.apps.isNotEmpty() },
            state.appLists.any { it.apps.isNotEmpty() },
        )
        // When the watcher starts, it calls finishLaunch after startForeground.
        // Doing that work here first blows the foreground-service deadline.
        if (!startWatcher) finishLaunch()
    }

    fun finishLaunch() {
        if (!launchFinished.compareAndSet(false, true)) return
        billing.start()
        backend.restore()
        BlockScheduler.scheduleNext(app, _state.value)
        com.ahmed.rotrun.watch.RefreshWork.enqueue(app)
        refreshAccess()
        refreshUsage()
        loadInstalled()
        considerBatteryPrompt(_state.value)
        LauncherIcons.apply(app, _state.value.appIcon)
        scope.launch(Dispatchers.IO) { backend.syncAccount(_state.value, allowPull = true) }
    }

    fun onForeground() {
        rollOpenDay()
        recapFreeBlocks()
        refreshAccess()
        refreshUsage()
        loadInstalled()
        billing.start()
        com.ahmed.rotrun.watch.UpgradeReminders.sync(app, _state.value, backend.userId)
        com.ahmed.rotrun.watch.RotNudges.consider(app, this)
    }

    fun declineUsageAccess() {
        toast("Usage access is off. Connect it from Home or Settings.")
    }

    fun refreshAccess() {
        _access.value = DeviceAccessReader.read(app)
        val ready = armingReady()
        com.ahmed.rotrun.watch.GatePrompt.latch(ready)
        if (ready) {
            _accessGate.value = false
            com.ahmed.rotrun.watch.GatePrompt.reset()
            com.ahmed.rotrun.watch.CoverHold.clear()
            com.ahmed.rotrun.watch.CoverLoose.clear()
        }
        com.ahmed.rotrun.watch.WatchController.sync(app, _state.value, armingReady())
    }

    fun requestAccessGate() {
        _accessGate.value = true
    }

    fun dismissBatteryAsk() {
        app.getSharedPreferences("rotrun.flags", Context.MODE_PRIVATE).edit().putBoolean("battery.prompted", true).apply()
        _batteryAsk.value = false
    }

    fun refreshUsage() {
        rollOpenDay()
        val generation = ++usageGeneration
        val previous = _usage.value
        val saved = _state.value
        _refreshing.value = true
        scope.launch {
            val snapshot = try {
                withContext(Dispatchers.Default) { UsageReader.read(app, saved) }
            } catch (cancelled: CancellationException) {
                if (generation == usageGeneration) _refreshing.value = false
                throw cancelled
            } catch (_: Exception) {
                previous
            }
            if (generation != usageGeneration) return@launch
            val shown = mergeHomeUsage(previous, snapshot)
            _usage.value = shown
            publishWidget()
            _refreshing.value = false
            withContext(Dispatchers.IO) {
                backend.syncScreenTime(shown)
                backend.syncStreak(_state.value)
                publishDailyXp()
            }
        }
    }

    /**
     * Upsert today's score from the chosen Easy, Medium, or Hard goal.
     * A refresh with no new minutes does not replace a higher same-day score.
     */
    fun syncDailyXp() {
        val state = _state.value
        val level = BrainHealthLevel.fromLabel(state.brainHealth)
        val streak = backend.refreshGoalStreak()
        showGoalStreak(streak)
        val today = Scoring.dayKey()
        val userId = backend.userId.orEmpty()
        val loaded = Scoring.measuredMinutes(
            Scoring.scoredMinutes(_usage.value.todaySeconds, _usage.value.authorized),
        )
        val previous = backend.storedDailyXp()
        val decided = Scoring.nextDailyXp(
            today = today,
            minutesLoaded = loaded,
            askCount = state.askBrainCount,
            ransomDebit = state.ransomDebit,
            level = level,
            userId = userId,
            previous = previous,
            streak = streak,
            bailout = if (state.xpDay == today) state.bailoutXp else 0,
        )
        val post = decided ?: previous
            ?.takeIf { it.userId == userId && it.day == today }
            ?.let { stored -> Scoring.measuredMinutes(stored.minutes)?.let { stored.copy(minutes = it) } }
            ?: return
        if (backend.publishXp(post)) backend.rememberDailyXp(post)
    }

    fun publishDailyXp() {
        scope.launch(Dispatchers.IO) {
            syncDailyXp()
            backend.refreshFriendCameo(shownDailyXp())
        }
    }

    /** Today's score for the friend cameo cache. A day with no minutes yet is 0, not a perfect score. */
    fun shownDailyXp(): Int {
        val state = _state.value
        val level = BrainHealthLevel.fromLabel(state.brainHealth)
        val minutes = Scoring.measuredMinutes(Scoring.scoredMinutes(_usage.value.todaySeconds, _usage.value.authorized))
        if (minutes != null) {
            val bonus = if (state.xpDay == Scoring.dayKey()) state.bailoutXp else 0
            return Scoring.dailyXp(minutes, level.goalMinutes, state.askBrainCount, state.ransomDebit, level.xpMultiplier, _goalStreak.value, bonus)
        }
        val stored = backend.storedDailyXp()
        return if (stored?.day == Scoring.dayKey() && stored.userId == backend.userId) stored.xp else 0
    }

    fun loadInstalled() {
        scope.launch {
            val apps = withContext(Dispatchers.Default) { UsageReader.installedApps(app) }
            _installed.value = apps
        }
    }

    fun update(commit: Boolean = false, block: (SavedState) -> SavedState) {
        val previous: SavedState
        val next: SavedState
        synchronized(lock) {
            previous = _state.value
            next = block(previous)
            _state.value = next
            persist(next, commit)
        }
        publishWidget()
        WatchController.sync(app, next, armingReady())
        if (previous.appIcon != next.appIcon) {
            val failure = LauncherIcons.apply(app, next.appIcon)
            toast(failure ?: LauncherIcons.refreshNote)
        }
        if (previous.blockers != next.blockers || previous.appLists != next.appLists) {
            considerBatteryPrompt(next)
            scope.launch(Dispatchers.IO) { backend.pushBlockers(next) }
        }
    }

    fun wouldExceedFreeCap(proposed: Set<String>, exceptBlocker: String? = null, exceptList: String? = null): Boolean =
        overFreeCap(proposed, exceptBlocker, exceptList)

    fun applyRemoteBlocks(lists: List<AppList>, blockers: List<Blocker>) {
        if (lists.isEmpty() && blockers.isEmpty()) return
        var trimmed = false
        update { current ->
            val merged = current.copy(
                appLists = lists.ifEmpty { current.appLists },
                blockers = blockers.ifEmpty { current.blockers },
            )
            val next = capStoredBlocks(merged)
            trimmed = next.blockers != merged.blockers || next.appLists != merged.appLists
            next
        }
        if (trimmed) requestPaywall()
    }

    fun advance() = update { stepForward(it, backend.userId) }

    fun back() = update { stepBack(it, backend.userId) }

    fun declineAccess() = update { current ->
        val offerMissing = OnboardingStep.OneTimeOffer.skipped(current.copy(yearly70Dismissed = false, premium = false), backend.userId)
        if (current.yearly70Dismissed || offerMissing) {
            stepForward(current.copy(declinedGetAccess = true, onboardingStep = OnboardingStep.OneTimeOffer.raw), backend.userId)
        } else {
            current.copy(declinedGetAccess = true, onboardingStep = OnboardingStep.OneTimeOffer.raw)
        }
    }

    fun leaveOffer() = update { current ->
        val marked = current.copy(yearly70Dismissed = true, skippedOneTimeOffer = true, declinedGetAccess = true)
        stepForward(marked.copy(onboardingStep = OnboardingStep.OneTimeOffer.raw), backend.userId)
    }

    fun dismissYearly70() = update { it.copy(yearly70Dismissed = true, skippedOneTimeOffer = true) }

    fun purchase(productId: String) {
        val activity = host?.get()
        if (activity == null) {
            note("Open RotRun and try that purchase again.")
            return
        }
        _purchaseError.value = null
        when (PurchaseSignIn.beforeBilling(backend.userId)) {
            PurchaseSignIn.Next.LaunchBilling -> billing.buy(activity, productId)
            PurchaseSignIn.Next.StartSignIn -> backend.signIn(activity) { error ->
                when (PurchaseSignIn.afterSignIn(backend.userId, error)) {
                    PurchaseSignIn.Next.LaunchBilling -> billing.buy(activity, productId)
                    else -> note(error?.takeIf { it.isNotBlank() } ?: "Google sign-in didn’t finish.")
                }
            }
            PurchaseSignIn.Next.StayOnPaywall -> note("Google sign-in didn’t finish.")
        }
    }

    fun restore() {
        val activity = host?.get()
        if (!com.ahmed.rotrun.logic.BillingQuotes.acceptDevicePurchase(backend.userId)) {
            if (activity == null) {
                note(com.ahmed.rotrun.logic.BillingQuotes.SIGN_IN_MESSAGE)
                return
            }
            backend.signIn(activity) { error ->
                if (!com.ahmed.rotrun.logic.BillingQuotes.acceptDevicePurchase(backend.userId)) {
                    note(error?.takeIf { it.isNotBlank() } ?: com.ahmed.rotrun.logic.BillingQuotes.SIGN_IN_MESSAGE)
                } else {
                    billing.restore()
                }
            }
            return
        }
        billing.restore()
    }

    fun refreshBilling() = billing.start()

    private fun applyEntitlement(
        productId: String?,
        lifetime: Boolean,
        active: Boolean,
        expiresAtMillis: Long?,
        purchaseToken: String?,
        playReportedGone: Boolean,
    ) {
        if (!com.ahmed.rotrun.logic.BillingQuotes.acceptDevicePurchase(backend.userId)) return
        update(commit = true) { current ->
            val grant = com.ahmed.rotrun.logic.BillingQuotes.grantAfterQuery(
                storedPremium = current.premium,
                storedProductId = current.productId,
                storedToken = current.purchaseToken,
                storedLifetime = current.lifetime,
                storedUntil = current.premiumUntil,
                playActive = active,
                playReportedGone = playReportedGone,
                playProductId = productId,
                playToken = purchaseToken,
                playLifetime = lifetime,
                serverExpiresAt = expiresAtMillis,
                now = System.currentTimeMillis(),
            )
            val playConfirmed = active && !productId.isNullOrBlank()
            val owner = com.ahmed.rotrun.logic.BillingQuotes.grantOwner(
                signedInUserId = backend.userId,
                storedGrantUserId = current.grantUserId,
                grantPremium = grant.premium,
                playConfirmed = playConfirmed,
                playReportedGone = playReportedGone,
            )
            val next = current.copy(
                premium = grant.premium,
                lifetime = grant.lifetime,
                productId = grant.productId,
                premiumUntil = grant.premiumUntil,
                purchaseToken = grant.token,
                grantUserId = owner,
            )
            if (grant.premium && !next.onboardingCompleted && OnboardingStep.fromRaw(next.onboardingStep).let {
                    it == OnboardingStep.GetAccess || it == OnboardingStep.OneTimeOffer || it == OnboardingStep.PurchaseComplete
                }
            ) {
                stepForward(next.copy(onboardingStep = OnboardingStep.PurchaseComplete.raw - 1), backend.userId)
            } else {
                next
            }
        }
    }

    fun saveBlocker(blocker: Blocker): Boolean {
        if (!armingReady()) {
            toast("Turn on every block permission first")
            return false
        }
        val current = _state.value
        val previous = current.blockers.firstOrNull { it.id == blocker.id }?.packageOrder().orEmpty()
        val exceptList = if (blocker.id == "brick") blocker.appListId else null
        val (kept, trimmed) = BlockRules.cappedSelection(
            packagesOutside(current, exceptBlocker = blocker.id, exceptList = exceptList),
            blocker.packageOrder(),
            current.excluded.map { it.packageName }.toSet(),
            current.proFor(backend.userId),
            PaywallGate.shows,
            replacing = previous,
        )
        val allow = kept.toSet()
        val nextBlocker = blocker.copy(
            apps = blocker.apps.filter { it.packageName in allow },
            modeApps = blocker.modeApps.mapValues { (_, apps) -> apps.filter { it.packageName in allow } },
        )
        update { saved ->
            val without = saved.blockers.filterNot { it.id == nextBlocker.id }
            val lists = if (nextBlocker.id == "brick") {
                saved.appLists.map { list ->
                    if (list.id == nextBlocker.appListId) list.copy(apps = nextBlocker.apps) else list
                }
            } else {
                saved.appLists
            }
            saved.copy(blockers = listOf(nextBlocker) + without, appLists = lists)
        }
        if (trimmed) {
            toast(BlockRules.FREE_LIMIT_MESSAGE)
            requestPaywall()
        } else {
            toast("Saved ${blocker.name}")
        }
        com.ahmed.rotrun.watch.BlockScheduler.scheduleNext(app, _state.value)
        return true
    }

    fun deleteBlocker(id: String) {
        val name = _state.value.blockers.firstOrNull { it.id == id }?.name ?: "Blocker"
        update { current ->
            if (id == "brick") current else current.copy(blockers = current.blockers.filterNot { it.id == id })
        }
        toast("Deleted $name")
    }

    fun saveRotRunApps(apps: List<TrackedApp>) {
        val current = _state.value
        val previous = current.appLists.firstOrNull { it.id == "list.brainmelt" }?.apps?.map { it.packageName }.orEmpty()
        val (kept, trimmed) = BlockRules.cappedSelection(
            packagesOutside(current, exceptBlocker = "brick", exceptList = "list.brainmelt"),
            apps.map { it.packageName },
            current.excluded.map { it.packageName }.toSet(),
            current.proFor(backend.userId),
            PaywallGate.shows,
            replacing = previous,
        )
        val allow = kept.toSet()
        val chosen = apps.filter { it.packageName in allow }
        update { saved ->
            val lists = saved.appLists.ifEmpty { listOf(AppList("list.brainmelt", "RotRun Apps")) }.map { list ->
                if (list.id == "list.brainmelt") list.copy(apps = chosen) else list
            }
            saved.copy(appLists = lists, blockers = saved.blockers.map { if (it.id == "brick") it.copy(apps = chosen) else it })
        }
        if (trimmed) {
            toast(BlockRules.FREE_LIMIT_MESSAGE)
            requestPaywall()
        }
    }

    fun saveList(list: AppList): Boolean {
        val current = _state.value
        val previous = current.appLists.firstOrNull { it.id == list.id }?.apps?.map { it.packageName }.orEmpty()
        val linked = current.blockers.filter { it.appListId == list.id }.map { it.id }.toSet()
        val (kept, trimmed) = BlockRules.cappedSelection(
            packagesOutside(current, exceptList = list.id, exceptBlockers = linked),
            list.apps.map { it.packageName },
            current.excluded.map { it.packageName }.toSet(),
            current.proFor(backend.userId),
            PaywallGate.shows,
            replacing = previous,
        )
        val chosen = list.copy(apps = list.apps.filter { it.packageName in kept.toSet() })
        update { saved ->
            val lists = saved.appLists.toMutableList()
            val index = lists.indexOfFirst { it.id == chosen.id }
            if (index >= 0) lists[index] = chosen else lists.add(chosen)
            val blockers = saved.blockers.map { blocker ->
                if (blocker.appListId == chosen.id && blocker.id == "brick") blocker.copy(apps = chosen.apps) else blocker
            }
            saved.copy(appLists = lists, blockers = blockers)
        }
        if (trimmed) {
            toast(BlockRules.FREE_LIMIT_MESSAGE)
            requestPaywall()
        } else {
            toast("Saved ${list.name}")
        }
        return true
    }

    fun deleteList(id: String) {
        val name = _state.value.appLists.firstOrNull { it.id == id }?.name ?: return
        update { it.withoutAppList(id) }
        toast("Deleted $name")
    }

    fun startFocus(targetMinutes: Int?, legendary: Boolean, scopeName: String) {
        if (!armingReady()) {
            toast("Turn on every block permission first")
            return
        }
        val session = FocusSession(
            startedAt = System.currentTimeMillis(),
            targetMinutes = if (legendary) null else targetMinutes,
            legendary = legendary,
            scope = scopeName,
        )
        update { it.copy(focus = session) }
        val target = if (legendary || targetMinutes == null) "As long as you can!" else "${targetMinutes}m"
        val apps = if (scopeName == "brainrot") "RotRun Apps" else "All Apps"
        val legend = if (legendary) " · Legendary" else ""
        toast("Focus started · $target · $apps$legend")
    }

    fun endFocus() {
        val had = _state.value.focus != null
        update { expireFocus(it, force = true) }
        if (had) toast("Focus ended")
    }

    fun maybeExpireFocus() {
        update { expireFocus(it, force = false) }
    }

    fun chargeAskBrain(token: Long) {
        var charged = false
        update(commit = true) { current ->
            val ledger = InterventionXp.presentAsk(current.dayLedger(), token, Scoring.dayKey())
            charged = ledger.askBrainCount > (if (current.xpDay == ledger.xpDay) current.askBrainCount else 0)
            current.withLedger(ledger)
        }
        if (charged) {
            toast("−${InterventionXp.ASK_XP} XP · caught rotting")
            publishDailyXp()
        }
    }

    fun grantUnlock(minutes: Int): Boolean {
        if (_state.value.focus != null) return false
        val until = System.currentTimeMillis() + minutes * 60_000L
        update(commit = true) { current ->
            current.withLedger(InterventionXp.unlock(current.dayLedger(), minutes)).copy(unlockUntil = until)
        }
        com.ahmed.rotrun.watch.BlockScheduler.scheduleNext(app, _state.value)
        return true
    }

    fun payRansom() {
        update(commit = true) { current ->
            current.withLedger(InterventionXp.payRansom(current.dayLedger(), Scoring.dayKey()))
        }
        toast("−${InterventionXp.RANSOM_XP} XP · ransom paid")
        publishDailyXp()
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

    @Volatile
    private var chatPending = false

    /** Talk sheet. Buffered so a launch that arrives before the shell collects still opens chat. */
    fun requestChat() {
        chatPending = true
        _pulses.tryEmit(UiPulse.OpenChat)
    }

    private val _askIntervention = MutableStateFlow<AskIntervention?>(null)
    val askIntervention: StateFlow<AskIntervention?> = _askIntervention.asStateFlow()

    /** One enabled intervention style, shown until the user leaves it. A second call does not roll again. */
    fun requestAskIntervention(packageName: String, label: String, forcedMode: String? = null) {
        if (packageName.isBlank()) return
        if (AskInterventionPlan.alreadyShowing(_askIntervention.value)) return
        val mode = forcedMode?.takeIf { it.isNotBlank() } ?: askMode()
        _askIntervention.value = AskIntervention(
            packageName = packageName,
            label = label.ifBlank { "this app" },
            mode = mode,
        )
        chargeAskBrain(System.currentTimeMillis())
    }

    fun clearAskIntervention() {
        cameoBeforeOpen = false
        _askIntervention.value = null
        if (_state.value.askOpen) {
            update(commit = true) { current -> current.withLedger(InterventionXp.dismiss(current.dayLedger())) }
        }
    }

    fun takeChatRequest(): Boolean {
        if (!chatPending) return false
        chatPending = false
        return true
    }

    /**
     * Random pool includes Cameo at any health when a real friend is cached and the device is online.
     * When every standard style is off, a real friend who is online is Cameo.
     * The confirm and the bailout stay on the health-0 last resort.
     * Continuing out of a standard style at 0 health is handled by [holdCameoBeforeOpen].
     * The friend comes from the local cache. This does not call Supabase.
     */
    fun askMode(): String {
        val current = _state.value
        val level = BrainHealthLevel.fromLabel(current.brainHealth)
        val health = Scoring.shownHealth(
            _usage.value.authorized,
            _usage.value.todaySeconds,
            current.focusMinutesToday(),
            level,
        )
        val friend = FriendCameoDisk.surface(app, current.friendCameo) is FriendCameoSurface.Friend
        return CameoOffer.mode(
            health,
            current.standardDialogue,
            current.breathingExercise,
            current.mirrorMode,
            current.quickCheck,
            friend,
            isDeviceOnline(app),
        )
    }

    /** Same pick as [askMode]. */
    fun pickStyle(): String? = askMode()

    private var cameoBeforeOpen = false

    /** The user chose to open after a standard style. Cameo is next, and it does not charge another Ask. */
    fun holdCameoBeforeOpen() {
        cameoBeforeOpen = true
        val current = _askIntervention.value
        if (current != null && current.mode != "cameo") {
            _askIntervention.value = current.copy(mode = "cameo")
        }
    }

    /**
     * Walk-away from a last-resort Cameo. Pays the difficulty bailout the first time today.
     * A random Cameo from the Ask-my-brain pool pays nothing. Opening the app does not call this.
     */
    fun recordWalkAwayBailout() {
        val current = _state.value
        val level = BrainHealthLevel.fromLabel(current.brainHealth)
        val health = Scoring.shownHealth(
            _usage.value.authorized,
            _usage.value.todaySeconds,
            current.focusMinutesToday(),
            level,
        )
        val friend = FriendCameoDisk.surface(app, current.friendCameo) is FriendCameoSurface.Friend
        val lastResortConfirm = cameoBeforeOpen || CameoOffer.lastResort(
            health,
            current.standardDialogue,
            current.breathingExercise,
            current.mirrorMode,
            current.quickCheck,
            friend,
        )
        if (!lastResortConfirm) return
        val reward = Scoring.bailoutReward(BrainHealthLevel.fromLabel(_state.value.brainHealth))
        var granted = false
        update(commit = true) { current ->
            val today = Scoring.dayKey()
            val before = InterventionXp.roll(current.dayLedger(), today)
            if (before.bailoutPaid) return@update current
            granted = true
            current.withLedger(InterventionXp.grantBailout(before, today, reward))
        }
        if (granted) publishDailyXp()
    }

    fun isBlocked(packageName: String, safety: Set<String>): Boolean =
        com.ahmed.rotrun.logic.BlockArming.enforced(armingReady(), rulesBlocked(packageName, safety))

    /** Schedule and limit rules, ignoring whether the grants are armed. */
    fun rulesBlocked(packageName: String, safety: Set<String>): Boolean {
        val current = _state.value
        val excluded = current.excluded.map { it.packageName }.toSet()
        val ordered = current.blockers.flatMap { it.packageOrder() } + current.appLists.flatMap { list -> list.apps.map { it.packageName } }
        val keep = BlockRules.freeKeepSet(ordered, excluded, current.proFor(backend.userId), PaywallGate.shows)
        val windows = current.blockers.map { blocker ->
            val linked = current.appLists.firstOrNull { it.id == blocker.appListId }?.apps?.map { it.packageName }.orEmpty()
            val packages = BlockRules.enforcedPackages(blocker.apps.map { it.packageName }, linked)
            BlockRules.Window(
                packages = if (keep == null) packages else packages.filter { it in keep }.toSet(),
                mode = blocker.mode,
                days = blocker.days.toSet(),
                startHour = blocker.startHour,
                endHour = blocker.endHour,
                limitMinutes = blocker.limitMinutes,
            )
        }
        val focus = current.focus?.let {
            BlockRules.FocusGate(allApps = it.scope != "brainrot", brainrot = brickPackages(current))
        }
        val nowMillis = System.currentTimeMillis()
        val seconds = if (focus == null && packageName !in safety && packageName !in excluded && nowMillis >= current.unlockUntil) {
            UsageReader.todaySeconds(app, packageName)
        } else {
            0L
        }
        return BlockRules.isBlocked(
            packageName = packageName,
            safety = safety,
            excluded = excluded,
            focus = focus,
            unlockUntil = current.unlockUntil,
            nowMillis = nowMillis,
            now = ZonedDateTime.now(),
            usageSeconds = seconds,
            windows = windows,
            chatPackage = com.ahmed.rotrun.watch.ShieldSession.chatPackage(),
        )
    }

    private fun packagesOutside(
        current: SavedState,
        exceptBlocker: String? = null,
        exceptList: String? = null,
        exceptBlockers: Set<String> = emptySet(),
    ): List<String> {
        val skip = exceptBlockers + listOfNotNull(exceptBlocker)
        return buildList {
            current.blockers.forEach { blocker ->
                if (blocker.id !in skip) addAll(blocker.packageOrder())
            }
            current.appLists.forEach { list ->
                if (list.id != exceptList) addAll(list.apps.map { it.packageName })
            }
        }
    }

    private fun recapFreeBlocks() {
        val before = _state.value
        if (capStoredBlocks(before) === before) return
        update { capStoredBlocks(it) }
        requestPaywall()
    }

    private fun capStoredBlocks(current: SavedState): SavedState {
        val excluded = current.excluded.map { it.packageName }.toSet()
        val ordered = current.blockers.flatMap { it.packageOrder() } + current.appLists.flatMap { list -> list.apps.map { it.packageName } }
        val keep = BlockRules.freeKeepSet(ordered, excluded, current.proFor(backend.userId), PaywallGate.shows) ?: return current
        fun keepApps(apps: List<TrackedApp>) = apps.filter { it.packageName in excluded || it.packageName in keep }
        val lists = current.appLists.map { it.copy(apps = keepApps(it.apps)) }
        val blockers = current.blockers.map { blocker ->
            blocker.copy(
                apps = keepApps(blocker.apps),
                modeApps = blocker.modeApps.mapValues { (_, apps) -> keepApps(apps) },
            )
        }
        if (lists == current.appLists && blockers == current.blockers) return current
        return current.copy(appLists = lists, blockers = blockers)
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
        return BlockRules.overFreeCap(existing, proposed, excluded, current.proFor(backend.userId), PaywallGate.shows)
    }

    private fun considerBatteryPrompt(state: SavedState) {
        val hasApps = state.blockers.any { it.apps.isNotEmpty() } || state.appLists.any { it.apps.isNotEmpty() }
        if (!hasApps) return
        val prompted = app.getSharedPreferences("rotrun.flags", Context.MODE_PRIVATE).getBoolean("battery.prompted", false)
        if (prompted) return
        if (DeviceAccessReader.read(app).batteryUnrestricted) return
        _batteryAsk.value = true
    }

    fun armingSteps(): List<com.ahmed.rotrun.logic.BlockArming.Step> {
        val access = DeviceAccessReader.read(app)
        val alarm = app.getSystemService(android.app.AlarmManager::class.java)
        val exact = android.os.Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()
        return com.ahmed.rotrun.logic.BlockArming.steps(
            usage = access.usage,
            accessibilityEnabled = access.accessibility,
            accessibilityBound = com.ahmed.rotrun.watch.BlockAccessibilityService.connected,
            overlay = access.overlay,
            notificationsGranted = access.notifications,
            needsNotifications = android.os.Build.VERSION.SDK_INT >= 33,
            batteryUnrestricted = access.batteryUnrestricted,
            exactAlarms = exact,
        )
    }

    fun armingReady(): Boolean = com.ahmed.rotrun.logic.BlockArming.canArm(armingSteps())

    fun safetyPackages(): Set<String> = UsageReader.safetyPackages(app)

    private fun brickPackages(current: SavedState): Set<String> {
        val brick = current.blockers.firstOrNull { it.id == "brick" } ?: return emptySet()
        val fromList = current.appLists.firstOrNull { it.id == brick.appListId }?.apps.orEmpty()
        val apps = if (brick.apps.isNotEmpty()) brick.apps else fromList
        val names = apps.map { it.packageName }
        val keep = BlockRules.freeKeepSet(
            names,
            current.excluded.map { it.packageName }.toSet(),
            current.proFor(backend.userId),
            PaywallGate.shows,
        )
        return if (keep == null) names.toSet() else names.filter { it in keep }.toSet()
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
            WatchController.sync(app, _state.value, armingReady())
        }
    }

    private fun SavedState.dayLedger() = InterventionXp.DayLedger(
        xpDay = xpDay,
        askBrainCount = askBrainCount,
        ransomDebit = ransomDebit,
        askOpen = askOpen,
        lastAskToken = lastAskToken,
        bailoutPaid = bailoutPaid,
        bailoutXp = bailoutXp,
    )

    private fun SavedState.withLedger(ledger: InterventionXp.DayLedger) = copy(
        xpDay = ledger.xpDay,
        askBrainCount = ledger.askBrainCount,
        ransomDebit = ledger.ransomDebit,
        askOpen = ledger.askOpen,
        lastAskToken = ledger.lastAskToken,
        bailoutPaid = ledger.bailoutPaid,
        bailoutXp = ledger.bailoutXp,
    )

    private fun rollDay(current: SavedState): SavedState {
        val today = Scoring.dayKey()
        val yesterday = Scoring.dayKey(LocalDate.now().minusDays(1))
        val streak = Scoring.nextOpenStreak(current.lastOpenDay, current.streak, today, yesterday)
        var next = current.copy(streak = streak, longestStreak = maxOf(current.longestStreak, streak), lastOpenDay = today)
        val ledger = InterventionXp.roll(next.dayLedger(), today)
        next = next.withLedger(ledger)
        return next
    }

    private fun clampRewards(current: SavedState): SavedState {
        var next = current
        if (themeStreak(next.theme) > next.streak) next = next.copy(theme = "Grassy")
        if (iconStreak(next.appIcon) > next.streak) next = next.copy(appIcon = "Default")
        return next
    }

    /** Same re-check RootView runs when Rewards or App Icon opens. */
    fun recheckRewards() {
        val next = clampRewards(_state.value)
        if (next != _state.value) update { next }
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
        return current.copy(focus = null, focusMinutesByDay = map)
    }

    private fun publishWidget() {
        val current = _state.value
        val level = com.ahmed.rotrun.logic.BrainHealthLevel.fromLabel(current.brainHealth)
        val health = Scoring.shownHealth(_usage.value.authorized, _usage.value.todaySeconds, current.focusMinutesToday(), level)
        val known = health != null
        val shown = health ?: 0
        val offenders = if (!known) {
            "Connect usage"
        } else {
            _usage.value.offenders.filter { it.seconds > 0 }.take(5)
                .joinToString("\n") { "${it.label}\t${it.seconds}\t${it.packageName}" }
                .ifBlank { "" }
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

    private fun persist(state: SavedState, commit: Boolean = false) {
        val editor = prefs.edit().putString("state", encode(state).toString())
        if (commit) editor.commit() else editor.apply()
    }

    private fun encode(state: SavedState): JSONObject = JSONObject().apply {
        put("onboardingCompleted", state.onboardingCompleted)
        put("onboardingStep", state.onboardingStep)
        put("pendingResumeStep", state.pendingResumeStep ?: -1)
        put("premium", state.premium)
        put("productId", state.productId ?: "")
        put("premiumUntil", state.premiumUntil)
        put("lifetime", state.lifetime)
        put("purchaseToken", state.purchaseToken)
        put("grantUserId", state.grantUserId)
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
        put("quickCheck", state.quickCheck)
        put("friendCameo", state.friendCameo)
        put("streak", state.streak)
        put("longestStreak", state.longestStreak)
        put("lastOpenDay", state.lastOpenDay)
        put("askBrainCount", state.askBrainCount)
        put("ransomDebit", state.ransomDebit)
        put("bailoutPaid", state.bailoutPaid)
        put("bailoutXp", state.bailoutXp)
        put("askOpen", state.askOpen)
        put("xpDay", state.xpDay)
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
        val lists = if (json.has("appLists")) json.optJSONArray("appLists").toLists() else fresh.appLists
        val blockers = json.optJSONArray("blockers").toBlockers().ifEmpty { fresh.blockers }
        val focusJson = json.optJSONObject("focus")
        return SavedState(
            onboardingCompleted = json.optBoolean("onboardingCompleted"),
            onboardingStep = json.optInt("onboardingStep"),
            pendingResumeStep = json.optInt("pendingResumeStep", -1).takeIf { it >= 0 },
            premium = json.optBoolean("premium"),
            productId = json.optString("productId").ifBlank { null },
            premiumUntil = json.optLong("premiumUntil"),
            lifetime = json.optBoolean("lifetime") || json.optString("productId") == Products.LIFETIME,
            purchaseToken = json.optString("purchaseToken"),
            grantUserId = json.optString("grantUserId"),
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
            appIcon = LauncherIcons.persistedChoice(json.optString("appIcon", "Default")),
            standardDialogue = json.optBoolean("standardDialogue", true),
            breathingExercise = json.optBoolean("breathingExercise", true),
            mirrorMode = json.optBoolean("mirrorMode", true),
            quickCheck = json.optBoolean("quickCheck", true),
            friendCameo = json.optBoolean("friendCameo", true),
            streak = json.optInt("streak", 1),
            longestStreak = json.optInt("longestStreak", json.optInt("streak", 1)),
            lastOpenDay = json.optString("lastOpenDay"),
            askBrainCount = json.optInt("askBrainCount"),
            ransomDebit = json.optInt("ransomDebit"),
            bailoutPaid = json.optBoolean("bailoutPaid"),
            bailoutXp = json.optInt("bailoutXp"),
            askOpen = json.optBoolean("askOpen"),
            xpDay = json.optString("xpDay"),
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

fun stepForward(state: SavedState, userId: String? = null): SavedState {
    var cursor = state.onboardingStep + 1
    while (cursor <= OnboardingStep.EnableFirstRule.raw) {
        val next = OnboardingStep.fromRaw(cursor)
        if (!next.skipped(state, userId)) return state.copy(onboardingStep = next.raw)
        cursor++
    }
    return state.copy(onboardingCompleted = true)
}

fun stepBack(state: SavedState, userId: String? = null): SavedState {
    if (state.onboardingStep <= 0) return state
    var cursor = state.onboardingStep - 1
    while (cursor > 0) {
        val next = OnboardingStep.fromRaw(cursor)
        if (!next.skipped(state, userId)) return state.copy(onboardingStep = next.raw)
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
    .put("symbol", blocker.symbol)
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
                    symbol = item.optString("symbol", "phone").ifBlank { "phone" },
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
