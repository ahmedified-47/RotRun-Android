package com.ahmed.rotrun.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.overscroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.LocalContentColor
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ahmed.rotrun.data.DeviceAccessReader
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.data.UiPulse
import com.ahmed.rotrun.logic.BrainHealthLevel
import com.ahmed.rotrun.logic.LaunchPaywallDecision
import com.ahmed.rotrun.logic.OfferQuotes
import com.ahmed.rotrun.logic.PaywallGate
import com.ahmed.rotrun.logic.PlayCatalog
import com.ahmed.rotrun.logic.Products
import com.ahmed.rotrun.logic.Scoring
import kotlinx.coroutines.delay

private enum class Tab { Home, Block, Stats, Settings }

@Composable
fun RotRunRoot(repo: RotRunRepository) {
    val state by repo.state.collectAsState()
    val toast by repo.toast.collectAsState()
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2400)
            repo.clearToast()
        }
    }
    Box(Modifier.fillMaxSize()) {
        when {
            !state.onboardingCompleted -> OnboardingScreen(repo)
            else -> MainShell(repo)
        }
        if (toast != null) {
            Text(
                toast.orEmpty(),
                color = Color.White,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.82f)).padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
        if (state.bailoutFrom.isNotBlank()) {
            LaunchedEffect(state.bailoutFrom) { delay(4000); repo.clearBailout() }
            Text(
                "${state.bailoutFrom} bailed you out. You owe them a coffee.",
                color = Color.White,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 96.dp).clip(CircleShape).background(Melt.House).padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun Gate(repo: RotRunRepository) {
    val state by repo.state.collectAsState()
    var plan by remember { mutableStateOf(Products.YEARLY) }
    var offer by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(rot().page).verticalScroll(rememberScrollState())) {
        if (offer && !state.skippedOneTimeOffer) {
            OneTimeOffer(
                onRedeem = { repo.purchase(Products.YEARLY70) },
                onOther = { repo.leaveOffer(); offer = false },
                showClose = true,
                onClose = { repo.leaveOffer(); offer = false },
            )
        } else {
            GetAccessPaywall(
                state = state,
                showClose = !state.skippedOneTimeOffer,
                showDiscountLink = !state.skippedOneTimeOffer,
                onClose = { offer = true },
                onDiscount = { offer = true },
                onPurchase = repo::purchase,
                onRestore = repo::restore,
                selected = plan,
                onSelect = { plan = it },
            )
        }
    }
}

@Composable
private fun MainShell(repo: RotRunRepository) {
    val state by repo.state.collectAsState()
    val usage by repo.usage.collectAsState()
    val refreshing by repo.refreshing.collectAsState()
    val installed by repo.installed.collectAsState()
    val batteryAsk by repo.batteryAsk.collectAsState()
    var tabName by rememberSaveable { mutableStateOf(Tab.Home.name) }
    val tab = runCatching { Tab.valueOf(tabName) }.getOrDefault(Tab.Home)
    var focusSheet by rememberSaveable { mutableStateOf(false) }
    var audio by rememberSaveable { mutableStateOf(false) }
    var talk by rememberSaveable { mutableStateOf(false) }
    var upgrade by rememberSaveable { mutableStateOf(false) }
    var offer by rememberSaveable { mutableStateOf(false) }
    var seenPaywallRequests by rememberSaveable { mutableStateOf(0) }
    var plan by remember { mutableStateOf(Products.YEARLY) }
    val catalogStatus by PlayCatalog.status.collectAsState()
    val plans by PlayCatalog.plans.collectAsState()
    val entitlementsResolved by repo.entitlementResolution.collectAsState()
    val paywallRequests by repo.paywallRequests.collectAsState()
    val context = LocalContext.current
    val look = Looks.byId(state.theme)
    val level = BrainHealthLevel.fromLabel(state.brainHealth)
    val health = Scoring.shownHealth(usage.authorized, usage.drainSeconds, state.focusMinutesToday(), level)
    val screenMinutes = if (usage.authorized) (usage.todaySeconds / 60).toInt() else null
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        repo.onForeground()
    }
    LaunchedEffect(entitlementsResolved, state.premium, state.lifetime, state.premiumUntil, state.productId, state.onboardingCompleted) {
        when (repo.coldLaunchPaywallDecision()) {
            LaunchPaywallDecision.Wait -> Unit
            LaunchPaywallDecision.Show -> {
                upgrade = true
                repo.finishColdLaunchPaywall()
            }
            LaunchPaywallDecision.Skip -> repo.finishColdLaunchPaywall()
        }
    }
    LaunchedEffect(offer, catalogStatus, plans) {
        if (offer && OfferQuotes.screenTwoGate(catalogStatus, plans) == OfferQuotes.ScreenTwoGate.Skip) {
            offer = false
        }
    }
    LaunchedEffect(Unit) {
        repo.pulses.collect { pulse ->
            when (pulse) {
                UiPulse.OpenFocusChooser -> focusSheet = true
                UiPulse.ShowAudioSlap -> audio = true
                UiPulse.OpenPaywall -> upgrade = true
                UiPulse.OpenChat -> talk = true
            }
        }
    }
    LaunchedEffect(paywallRequests) {
        if (paywallRequests > seenPaywallRequests) {
            upgrade = true
            seenPaywallRequests = paywallRequests
        }
    }
    val scene = homeSceneFor(state.theme, rot().dark)
    val scenicHome = tab == Tab.Home && !scene.light
    val canvas = when (tab) {
        Tab.Home -> scene.page
        Tab.Block -> if (rot().dark) rot().page else BlockInk.Page
        else -> rot().page
    }
    val barColor = if (tab == Tab.Home) scene.tab else rot().tab
    val tabClearance = 148.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val homeScroll = rememberScrollState()
    val blockScroll = rememberScrollState()
    val statsScroll = rememberScrollState()
    val settingsScroll = rememberScrollState()
    val scroll = when (tab) {
        Tab.Home -> homeScroll
        Tab.Block -> blockScroll
        Tab.Stats -> statsScroll
        Tab.Settings -> settingsScroll
    }
    Box(Modifier.fillMaxSize().background(canvas)) {
        CompositionLocalProvider(LocalContentColor provides if (scenicHome) Color.White else rot().ink) {
        Column(
            Modifier.fillMaxSize()
                .then(if (tab == Tab.Home) Modifier else Modifier.statusBarsPadding())
                .then(if (tab == Tab.Home) Modifier.overscroll(null) else Modifier)
                .verticalScroll(scroll)
                .padding(bottom = tabClearance),
        ) {
            when (tab) {
                Tab.Home -> HomeScreen(state, usage, refreshing, repo::refreshUsage, { talk = true }, {
                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                }, lockout = repo.lockedOut())
                Tab.Block -> BlockScreen(state, installed, repo)
                Tab.Stats -> StatsScreen(state, health, screenMinutes, repo)
                Tab.Settings -> SettingsScreen(state, installed, repo)
            }
        }
        }
        TabBar(
            tab = tab,
            bar = barColor,
            light = !scenicHome && !(rot().dark && tab != Tab.Home),
            onHome = { tabName = Tab.Home.name },
            onBlock = { tabName = Tab.Block.name },
            onStats = { tabName = Tab.Stats.name },
            onSettings = { tabName = Tab.Settings.name },
            onFocus = { if (state.focus == null) focusSheet = true },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
        if (focusSheet) {
            FocusChooser(onClose = { focusSheet = false }, repo = repo)
        }
        state.focus?.let { FocusOverlay(it, repo) }
        if (talk) TalkSheet(repo) { talk = false }
        val screenTwo = OfferQuotes.screenTwoGate(catalogStatus, plans)
        if (offer && PaywallGate.shows && screenTwo != OfferQuotes.ScreenTwoGate.Skip) {
            Box(Modifier.fillMaxSize().background(rot().page).statusBarsPadding().verticalScroll(rememberScrollState())) {
                OneTimeOffer(
                    onRedeem = { repo.purchase(Products.YEARLY70) },
                    onOther = { repo.dismissYearly70(); offer = false },
                    showClose = true,
                    onClose = { repo.dismissYearly70(); offer = false },
                )
            }
        } else if (upgrade && PaywallGate.shows && !state.premiumActive()) {
            Box(Modifier.fillMaxSize().background(rot().page).statusBarsPadding().verticalScroll(rememberScrollState())) {
                GetAccessPaywall(
                    state = state,
                    showClose = true,
                    showDiscountLink = false,
                    onClose = {
                        upgrade = false
                        if (screenTwo != OfferQuotes.ScreenTwoGate.Skip) offer = true
                    },
                    onDiscount = {},
                    onPurchase = repo::purchase,
                    onRestore = repo::restore,
                    selected = plan,
                    onSelect = { plan = it },
                )
            }
        }
        if (batteryAsk) {
            AlertDialog(
                onDismissRequest = repo::dismissBatteryAsk,
                title = { Text("Keep blocking on") },
                text = { Text("Allow RotRun to ignore battery optimisation so blocks survive a restart and stay up after you swipe the app away.") },
                confirmButton = {
                    TextButton(onClick = {
                        repo.dismissBatteryAsk()
                        DeviceAccessReader.open(context, DeviceAccessReader.batteryIntent(context))
                    }) { Text("Allow") }
                },
                dismissButton = { TextButton(onClick = repo::dismissBatteryAsk) { Text("Not now") } },
            )
        }
        if (audio) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                AudioSlap(state.cameoName.ifBlank { "a friend" }) { audio = false }
            }
        }
        val offerUp = offer && PaywallGate.shows && screenTwo != OfferQuotes.ScreenTwoGate.Skip
        val upgradeUp = !offerUp && upgrade && PaywallGate.shows && !state.premiumActive()
        BackHandler(enabled = audio || offerUp || upgradeUp || talk || focusSheet || state.focus != null) {
            when {
                audio -> audio = false
                offerUp -> offer = false
                upgradeUp -> upgrade = false
                talk -> talk = false
                focusSheet -> focusSheet = false
                else -> Unit
            }
        }
    }
}

private class CurvedTabShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val bump = with(density) { 36.dp.toPx() }
        val lift = bump - with(density) { 8.dp.toPx() }
        val corner = with(density) { 18.dp.toPx() }
        val inset = with(density) { 22.dp.toPx() }
        val shoulder = with(density) { 18.dp.toPx() }
        val w = size.width
        val h = size.height
        val mid = w / 2f
        val path = Path().apply {
            moveTo(0f, corner + lift)
            quadraticBezierTo(0f, lift, inset, lift)
            lineTo(mid - bump - shoulder, lift)
            cubicTo(mid - bump + with(density) { 2.dp.toPx() }, lift, mid - bump + with(density) { 4.dp.toPx() }, 0f, mid, 0f)
            cubicTo(mid + bump - with(density) { 4.dp.toPx() }, 0f, mid + bump - with(density) { 2.dp.toPx() }, lift, mid + bump + shoulder, lift)
            lineTo(w - inset, lift)
            quadraticBezierTo(w, lift, w, corner + lift)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        return Outline.Generic(path)
    }
}

@Composable
private fun TabBar(
    tab: Tab,
    bar: Color,
    light: Boolean,
    onHome: () -> Unit,
    onBlock: () -> Unit,
    onStats: () -> Unit,
    onSettings: () -> Unit,
    onFocus: () -> Unit,
    modifier: Modifier,
) {
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val item = if (light) Color(0xFF8E8E93) else Color.White.copy(alpha = 0.8f)
    val picked = if (light) Melt.Ink else Color.White
    val chip = if (light) Color.Black.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.1f)
    val day = remember { java.time.LocalDate.now().dayOfMonth.toString() }
    Box(modifier.fillMaxWidth().height(36.dp + 88.dp + nav)) {
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(88.dp + nav).background(bar, CurvedTabShape()),
        )
        androidx.compose.foundation.layout.Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = nav + 6.dp, top = 28.dp, start = 10.dp, end = 10.dp).height(74.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabItem("Home", tab == Tab.Home, item, picked, chip, Modifier.weight(1f), onHome) {
                CartoonIcon(Glyph.House, Modifier.size(34.dp))
            }
            TabItem("Block", tab == Tab.Block, item, picked, chip, Modifier.weight(1f), onBlock) {
                CartoonIcon(Glyph.Lock, Modifier.size(34.dp), tint = if (tab == Tab.Block) Color(0xFFF4A04A) else null)
            }
            Text("Focus", color = item, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).padding(top = 40.dp))
            TabItem("Stats", tab == Tab.Stats, item, picked, chip, Modifier.weight(1f), onStats) {
                CartoonIcon(Glyph.Calendar, Modifier.size(34.dp), label = day)
            }
            TabItem("Settings", tab == Tab.Settings, item, picked, chip, Modifier.weight(1f), onSettings) {
                CartoonIcon(Glyph.Gear, Modifier.size(34.dp))
            }
        }
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 4.dp).size(78.dp).clip(CircleShape).background(Color(0xFFD5E3F2)).clickable(onClick = onFocus),
            contentAlignment = Alignment.Center,
        ) {
            RotMascot(RotPose.Spa, Modifier.size(68.dp))
        }
    }
}

@Composable
private fun TabItem(
    label: String,
    selected: Boolean,
    color: Color,
    picked: Color,
    chip: Color,
    modifier: Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(if (selected) chip else Color.Transparent).clickable(onClick = onClick).padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
    ) {
        icon()
        Text(label, color = if (selected) picked else color, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Black else FontWeight.Bold)
    }
}
