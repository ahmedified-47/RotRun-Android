package com.ahmed.rotrun

import android.app.UiAutomation
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import com.ahmed.rotrun.data.AppList
import com.ahmed.rotrun.data.Blocker
import com.ahmed.rotrun.data.RotRunGraph
import com.ahmed.rotrun.data.TrackedApp
import com.ahmed.rotrun.data.UsageReader
import com.ahmed.rotrun.watch.ShieldOverlay
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Drives a real device or emulator. Screenshots land in the app files dir
 * under rot5/ so they can be pulled after the run.
 */
@RunWith(AndroidJUnit4::class)
class ShieldProofTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice
    private val target = instrumentation.targetContext

    init {
        // The default UiAutomation connection suppresses every other accessibility service,
        // which the system then records as a crash. Keep RotRun's service bound.
        device = UiDevice.getInstance(instrumentation)
        instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
    }

    @Before
    fun grantWatching() {
        shell("appops set ${target.packageName} GET_USAGE_STATS allow")
        shell("appops set ${target.packageName} SYSTEM_ALERT_WINDOW allow")
        shell("appops set ${target.packageName} android:system_alert_window allow")
        shell("pm grant ${target.packageName} android.permission.POST_NOTIFICATIONS")
        shell("dumpsys deviceidle whitelist +${target.packageName}")
        shell("appops set ${target.packageName} SCHEDULE_EXACT_ALARM allow")
        // A crashed service stays crashed until it is removed from the enabled list.
        // Instrumentation restarts the process, which the system records as that crash.
        shell("settings put secure enabled_accessibility_services null")
        shell("settings put secure accessibility_enabled 0")
        shell("settings put secure enabled_accessibility_services ${target.packageName}/com.ahmed.rotrun.watch.BlockAccessibilityService")
        shell("settings put secure accessibility_enabled 1")
    }

    @Test
    fun freeSecondAppOpensThePaywall() {
        launchHome()
        val app = pickTarget()
        val repo = RotRunGraph.repo
        repo.update { current ->
            current.copy(
                premium = false,
                lifetime = false,
                productId = null,
                appLists = listOf(AppList("list.brainmelt", "RotRun Apps", listOf(app))),
                blockers = listOf(Blocker(id = "brick", name = "Brick Mode", mode = "allDay", apps = listOf(app))),
            )
        }
        device.findObject(By.text("Block")).click()
        assertTrue(settle(20_000) { device.hasObject(By.text("Edit")) })
        device.findObject(By.text("Edit")).click()
        assertTrue(settle(20_000) { device.hasObject(By.text("Add More Apps")) })
        device.findObject(By.text("Add More Apps")).click()
        assertTrue("picker never opened", settle(20_000) { device.hasObject(By.text("Search apps")) })
        val boxes = device.findObjects(By.checkable(true))
        val extra = boxes.firstOrNull { !it.isChecked } ?: error("picker has no unchecked app")
        extra.click()
        val opened = settle(20_000) { device.hasObject(By.text("RotRun Premium")) }
        shot("free-limit-paywall")
        assertTrue("paywall did not open for the second free app", opened)
    }

    @Test
    fun pickerSavesAnAppAndSettingsAreCards() {
        launchHome()
        device.findObject(By.text("Block")).click()
        assertTrue(settle(20_000) { device.hasObject(By.text("Edit")) })
        device.findObject(By.text("Edit")).click()
        assertTrue(settle(20_000) { device.hasObject(By.text("Add More Apps")) })
        device.findObject(By.text("Add More Apps")).click()
        assertTrue("picker never opened", settle(20_000) { device.hasObject(By.text("Search apps")) })
        shot("picker")
        val box = device.findObject(By.checkable(true))
        assertNotNull("picker should show a checkbox next to an app icon", box)
        box.click()
        device.findObject(By.text("Save")).click()
        assertTrue("saved list never showed a count", settle(20_000) { device.hasObject(By.textContains(" apps")) })
        val count = device.findObject(By.textContains(" apps"))
        assertTrue(count.text != "0 apps")
        shot("list-after-save")

        device.findObject(By.text("Settings")).click()
        assertTrue(settle(20_000) { device.hasObject(By.text("App Icon")) })
        device.findObject(By.text("App Icon")).click()
        assertTrue(settle(20_000) { device.hasObject(By.text("Grassy")) })
        assertTrue(device.hasObject(By.text("Spark")))
        shot("app-icon")
        device.findObject(By.text("Grassy")).click()
        val grassy = ComponentName(target, "com.ahmed.rotrun.icon.Grassy")
        val enabled = target.packageManager.getComponentEnabledSetting(grassy)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, enabled)
    }

    @Test
    fun shieldFiresForAllDayScheduleAndDailyLimit() {
        val app = pickTarget()
        prove("all-day", app, Blocker(id = "brick", name = "Brick Mode", mode = "allDay", apps = listOf(app)))
        prove("schedule", app, scheduleBlocker(app))
        prove("daily-limit", app, Blocker(id = "brick", name = "Brick Mode", mode = "dailyLimit", limitMinutes = 0, apps = listOf(app)))
    }

    private fun prove(name: String, app: TrackedApp, blocker: Blocker) {
        val repo = RotRunGraph.repo
        repo.update { current ->
            current.copy(
                onboardingCompleted = true,
                premium = true,
                lifetime = true,
                appLists = listOf(AppList("list.brainmelt", "RotRun Apps", listOf(app))),
                blockers = listOf(blocker),
                focus = null,
                unlockUntil = 0L,
            )
        }
        val bound = waitUntil(15_000) { com.ahmed.rotrun.watch.BlockAccessibilityService.connected }
        val steps = repo.armingSteps().map { it.id }
        device.pressHome()
        Thread.sleep(800)
        val launch = target.packageManager.getLaunchIntentForPackage(app.packageName)
            ?: error("No launcher for ${app.packageName}")
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        target.startActivity(launch)
        val shown = settle(45_000) {
            device.hasObject(By.text("Ask my brain")) || shellText("logcat -d -s ${ShieldOverlay.TAG}:I").contains("shown ${app.packageName}")
        }
        shot("shield-$name")
        assertTrue(
            "Rot shield did not appear for $name (${app.packageName}) bound=$bound arming=$steps connected=${com.ahmed.rotrun.watch.BlockAccessibilityService.connected}",
            shown,
        )
        device.pressHome()
    }

    private fun scheduleBlocker(app: TrackedApp): Blocker {
        val hour = ZonedDateTime.now().hour
        return Blocker(
            id = "brick",
            name = "Brick Mode",
            mode = "schedule",
            startHour = hour,
            endHour = (hour + 2) % 24,
            apps = listOf(app),
        )
    }

    private fun pickTarget(): TrackedApp {
        val safety = UsageReader.safetyPackages(target)
        val apps = UsageReader.installedApps(target)
        val preferred = listOf(
            "com.google.android.deskclock",
            "com.google.android.calculator",
            "com.android.chrome",
            "com.google.android.apps.photos",
        )
        return preferred.firstNotNullOfOrNull { packageName ->
            apps.firstOrNull { it.packageName == packageName && target.packageManager.getLaunchIntentForPackage(packageName) != null }
        } ?: apps.firstOrNull { it.packageName !in safety && target.packageManager.getLaunchIntentForPackage(it.packageName) != null }
            ?: error("No launchable app outside the safety set. Saw ${apps.map { it.label }}")
    }

    private fun launchHome() {
        val intent = Intent(target, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        target.startActivity(intent)
        val ready = waitUntil { RotRunGraph.ready() }
        assertTrue("repository never started", ready)
        RotRunGraph.repo.update {
            it.copy(
                onboardingCompleted = true,
                premium = true,
                lifetime = true,
                yearly70Dismissed = true,
                streak = 30,
                appIcon = "Default",
            )
        }
        assertTrue(
            "home never showed Settings",
            settle(90_000) { device.hasObject(By.text("Settings")) },
        )
        shot("home")
    }

    /**
     * Clicks through the emulator's System UI ANR ("Wait") and the battery prompt.
     * The block shield has no dismiss button, so this does not look for one.
     */
    private fun settle(timeoutMs: Long, probe: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            device.findObject(By.text("Wait"))?.click()
            if (device.hasObject(By.text("Keep blocking on"))) {
                device.findObject(By.text("Not now"))?.click()
            }
            if (probe()) return true
            Thread.sleep(500)
        }
        return probe()
    }

    private fun shellText(command: String): String {
        val stream = instrumentation.uiAutomation.executeShellCommand(command)
        return stream.use { FileInputStream(it.fileDescriptor).bufferedReader().readText() }
    }

    private fun shot(name: String) {
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val dir = File(target.filesDir, "rot5").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private fun shell(command: String) {
        shellText(command)
    }

    private fun waitUntil(timeoutMs: Long = 10_000, probe: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (probe()) return true
            Thread.sleep(100)
        }
        return probe()
    }
}
