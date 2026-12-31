package com.ahmed.rotrun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.ahmed.rotrun.data.AppList
import com.ahmed.rotrun.data.Blocker
import com.ahmed.rotrun.data.DayUsage
import com.ahmed.rotrun.data.Offender
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.data.TrackedApp
import com.ahmed.rotrun.data.UsageSnapshot
import com.ahmed.rotrun.data.freshState
import com.ahmed.rotrun.logic.ShieldKind
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Visual checks against the reference screens. Run with `-Protrun.snapshots` to record PNGs. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi", application = android.app.Application::class)
class ScreenSnapshots {
    @get:Rule val compose = createComposeRule()

    private val out = "build/snapshots"

    private val apps = listOf(
        TrackedApp("com.facebook.katana", "Facebook"),
        TrackedApp("com.netflix.mediaclient", "Netflix"),
        TrackedApp("com.zhiliaoapp.musically", "TikTok"),
        TrackedApp("com.whatsapp", "WhatsApp"),
        TrackedApp("com.instagram.android", "Instagram"),
        TrackedApp("com.google.android.youtube", "YouTube"),
        TrackedApp("com.kiloo.subwaysurf", "Subway Surfers"),
    )

    @Before
    fun gate() {
        assumeTrue(System.getProperty("rotrun.snapshots") == "true")
        FakeAndroidKeyStore.install()
    }

    private fun shot(name: String, time: Long = 2_400L, content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides time) {
                RotRunTheme { content() }
            }
        }
        compose.onRoot().captureRoboImage("$out/$name.png")
    }

    private fun usage() = UsageSnapshot(
        authorized = true,
        todaySeconds = 2 * 3600L + 1 * 60,
        drainSeconds = 53 * 60L,
        pickups = 16,
        avgSeconds = 4 * 3600L,
        diffPercent = 50,
        belowAverage = true,
        offenders = listOf(
            Offender("com.instagram.android", "Instagram", 3600L + 20 * 60),
            Offender("com.zhiliaoapp.musically", "TikTok", 50 * 60),
            Offender("com.google.android.youtube", "YouTube", 31 * 60),
        ),
        hourlyToday = List(24) { if (it in 8..13) 0.4f else 0f },
        hourlyAvg = List(24) { if (it in 7..22) 0.25f else 0f },
        week = listOf("M", "T", "W", "T", "F", "S", "S").mapIndexed { i, l -> DayUsage("d$i", l, (2 + i % 3) * 3600L) },
    )

    @Test
    @Config(qualifiers = "w393dp-h2300dp-xxhdpi")
    fun home() = shot("home", time = 0L) {
        val state = freshState().copy(theme = "Grassy", streak = 1)
        Box(Modifier.fillMaxSize().background(homeSceneFor(state.theme, false).page)) {
            HomeScreen(state, usage(), refreshing = false, onRefresh = {}, onTalk = {}, onConnect = {}, hour = 14)
        }
    }

    @Test
    @Config(qualifiers = "w393dp-h900dp-xxhdpi")
    fun homeSunrise() = homeTheme("home-sunrise", "Sunrise")

    @Test
    @Config(qualifiers = "w393dp-h900dp-xxhdpi")
    fun homeZen() = homeTheme("home-zen", "Zen")

    @Test
    @Config(qualifiers = "w393dp-h900dp-xxhdpi")
    fun homeTwilight() = homeTheme("home-twilight", "Twilight")

    @Test
    @Config(qualifiers = "w393dp-h900dp-xxhdpi")
    fun homeCosmic() = homeTheme("home-cosmic", "Cosmic")

    private fun homeTheme(name: String, theme: String) = shot(name, time = 0L) {
        val state = freshState().copy(theme = theme, streak = 7)
        Box(Modifier.fillMaxSize().background(homeSceneFor(state.theme, false).page)) {
            HomeScreen(state, usage(), refreshing = false, onRefresh = {}, onTalk = {}, onConnect = {}, hour = 14)
        }
    }

    @Test
    fun interventionAsk() = intervention("intervention-1")

    @Test
    fun interventionLimit() = intervention("intervention-2", "Yes I really do")

    @Test
    fun interventionOuch() = intervention("intervention-3", "Yes I really do", "10 Mins")

    private fun intervention(name: String, vararg taps: String) {
        val repo = RotRunRepository(ApplicationProvider.getApplicationContext())
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 2_400L) {
                RotRunTheme { InterventionFlow("Instagram", "standard", repo, onDismiss = {}, onUnlock = {}) }
            }
        }
        taps.forEach { compose.onNodeWithText(it).performClick() }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$out/$name.png")
    }

    @Test
    @Config(qualifiers = "w393dp-h852dp-night-xxhdpi")
    fun talkChat() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("rotrun", android.content.Context.MODE_PRIVATE).edit().remove("chat.turns").apply()
        val repo = RotRunRepository(context)
        repo.backend.prepareChatPreview()
        shot("talk-chat", time = 0L) { TalkSheet(repo) {} }
    }

    @Test
    @Config(qualifiers = "w393dp-h852dp-night-xxhdpi")
    fun talkVoiceCall() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("rotrun", android.content.Context.MODE_PRIVATE).edit().remove("chat.turns").apply()
        val repo = RotRunRepository(context)
        repo.backend.prepareVoicePreview("Talking")
        shot("talk-voice-call", time = 0L) { TalkSheet(repo) {} }
    }

    @Test
    @Config(qualifiers = "w393dp-h852dp-night-xxhdpi")
    fun talkRoutines() {
        val repo = RotRunRepository(ApplicationProvider.getApplicationContext())
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme { TalkSheet(repo) {} }
            }
        }
        compose.onNodeWithText("Routines").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$out/talk-routines.png")
        compose.onNodeWithText("Add routine").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Cancel").performScrollTo()
        compose.onRoot().captureRoboImage("$out/talk-routine-editor.png")
    }

    @Test
    fun videoCall() = shot("video-call") { IncomingCall(onDecline = {}, onAccept = {}) }

    @Test
    fun shieldBlocked() = shot("shield-blocked") {
        ShieldScreen(shieldContent(ShieldKind.Blocked, "com.sample.app1", "Instagram", false, null), {}, {})
    }

    @Test
    fun shieldFocus() = shot("shield-focus") {
        ShieldScreen(shieldContent(ShieldKind.Focus, "com.instagram.android", "Instagram", false, null), {}, {})
    }

    @Test
    fun shieldFocusBeach() = shot("shield-focus-beach") {
        ShieldScreen(shieldContent(ShieldKind.Focus, "com.whatsapp", "WhatsApp", false, null), {}, {})
    }

    @Test
    fun breathing() {
        val repo = RotRunRepository(ApplicationProvider.getApplicationContext())
        shot("breathing") { InterventionFlow("Instagram", "breathing", repo, onDismiss = {}, onUnlock = {}) }
    }

    @Test
    fun cameo() {
        val repo = RotRunRepository(ApplicationProvider.getApplicationContext())
        repo.update { it.copy(cameoName = "Sara", cameoKind = "note", cameoDay = com.ahmed.rotrun.logic.Scoring.dayKey()) }
        shot("cameo") { InterventionFlow("Instagram", "cameo", repo, onDismiss = {}, onUnlock = {}) }
    }

    @Test
    @Config(qualifiers = "w393dp-h900dp-xxhdpi")
    fun homeLowHealth() = shot("home-low-health", time = 0L) {
        val state = freshState().copy(theme = "Sunrise", streak = 7)
        val tired = usage().copy(drainSeconds = 6 * 3600L)
        Box(Modifier.fillMaxSize().background(homeSceneFor(state.theme, false).page)) {
            HomeScreen(state, tired, refreshing = false, onRefresh = {}, onTalk = {}, onConnect = {}, hour = 14)
        }
    }

    @Test
    fun shieldLockout() = shot("shield-lockout") {
        ShieldScreen(shieldContent(ShieldKind.Lockout, "com.instagram.android", "Instagram", true, null), {}, {})
    }

    @Test
    @Config(qualifiers = "w393dp-h1900dp-xxhdpi")
    fun block() {
        val repo = RotRunRepository(ApplicationProvider.getApplicationContext())
        val state = freshState().copy(
            blockers = listOf(
                Blocker(id = "work", name = "Work Focus", mode = "schedule", startHour = 9, endHour = 17, apps = apps),
                Blocker(id = "limit", name = "Daily Limit", mode = "dailyLimit", limitMinutes = 30, apps = apps),
            ),
            appLists = listOf(AppList("list.brainmelt", "RotRun Apps", apps)),
        )
        shot("block") {
            Box(Modifier.fillMaxSize().background(BlockInk.Page).verticalScroll(rememberScrollState())) {
                BlockScreen(state, emptyList(), repo)
            }
        }
    }

    @Test
    fun editList() = shot("edit-list") {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.White)) {
            EditListSheet(AppList("list.brainmelt", "RotRun Apps", apps), {}, {}, {}, {})
        }
    }

    @Test
    @Config(qualifiers = "w393dp-h1400dp-xxhdpi")
    fun settingsAppIcon() {
        val repo = RotRunRepository(ApplicationProvider.getApplicationContext())
        compose.setContent {
            CompositionLocalProvider(LocalRotTime provides 0L) {
                RotRunTheme {
                    Box(Modifier.fillMaxSize().background(rotPage()).verticalScroll(rememberScrollState())) {
                        SettingsScreen(freshState().copy(streak = 7, theme = "Sunrise", appIcon = "Default"), emptyList(), repo)
                    }
                }
            }
        }
        compose.onNodeWithText("App Icon").performScrollTo()
        compose.onNodeWithText("App Icon").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("$out/settings-app-icon.png")
    }

    @Composable
    private fun rotPage() = rot().page
}
