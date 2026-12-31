package com.ahmed.rotrun

import androidx.test.core.app.ApplicationProvider
import com.ahmed.rotrun.data.AppList
import com.ahmed.rotrun.data.Blocker
import com.ahmed.rotrun.data.RotRunRepository
import com.ahmed.rotrun.data.TrackedApp
import com.ahmed.rotrun.ui.FakeAndroidKeyStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class FreeTierLimitTest {
    private val calendar = TrackedApp("com.google.android.calendar", "Calendar")
    private val chrome = TrackedApp("com.android.chrome", "Chrome")

    @Before
    fun reset() {
        FakeAndroidKeyStore.install()
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("rotrun", android.content.Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun freeUserCanSaveOneAppAndTheSecondSaveOpensTheLimit() {
        val repo = repo()
        val brick = repo.state.value.blockers.first { it.id == "brick" }
        assertTrue(repo.saveBlocker(brick.copy(apps = listOf(calendar))))
        assertFalse(repo.saveBlocker(brick.copy(apps = listOf(calendar, chrome))))
        assertEquals(listOf("com.google.android.calendar"), repo.state.value.blockers.first { it.id == "brick" }.apps.map { it.packageName })
        assertTrue(repo.wouldExceedFreeCap(setOf(calendar.packageName, chrome.packageName), exceptBlocker = "brick", exceptList = "list.brainmelt"))
        assertTrue(repo.isBlocked(calendar.packageName, emptySet()))
        assertFalse(repo.isBlocked(chrome.packageName, emptySet()))
    }

    @Test
    fun freeAllAppsFocusIsRefusedAndDoesNotBlockASecondApp() {
        val repo = repo()
        val brick = repo.state.value.blockers.first { it.id == "brick" }
        assertTrue(repo.saveBlocker(brick.copy(apps = listOf(calendar))))
        repo.startFocus(30, false, "all")
        assertNull(repo.state.value.focus)
        repo.startFocus(30, false, "brainrot")
        assertEquals("brainrot", repo.state.value.focus?.scope)
        assertTrue(repo.isBlocked(calendar.packageName, emptySet()))
        assertFalse(repo.isBlocked(chrome.packageName, emptySet()))
    }

    @Test
    fun premiumKeepsUnlimitedBlockingAndAllAppsFocus() {
        val repo = repo()
        repo.update { it.copy(premium = true, lifetime = true, productId = "lifetime") }
        val brick = repo.state.value.blockers.first { it.id == "brick" }
        assertTrue(repo.saveBlocker(brick.copy(apps = listOf(calendar, chrome))))
        assertEquals(2, repo.state.value.blockers.first { it.id == "brick" }.apps.size)
        assertFalse(repo.wouldExceedFreeCap(setOf(calendar.packageName, chrome.packageName), exceptBlocker = "brick", exceptList = "list.brainmelt"))
        repo.startFocus(30, false, "all")
        assertEquals("all", repo.state.value.focus?.scope)
        assertTrue(repo.isBlocked(calendar.packageName, emptySet()))
        assertTrue(repo.isBlocked(chrome.packageName, emptySet()))
        assertTrue(repo.isBlocked("com.google.android.gm", emptySet()))
    }

    @Test
    fun remoteRestoreCannotLeaveAFreeUserWithTwoBlockedApps() {
        val repo = repo()
        repo.applyRemoteBlocks(
            lists = listOf(AppList("list.brainmelt", "RotRun Apps", listOf(calendar, chrome))),
            blockers = listOf(Blocker(id = "brick", name = "Brick Mode", mode = "allDay", apps = listOf(calendar, chrome))),
        )
        // Billing has not settled yet, so the restored rows stay until entitlement is known.
        // Runtime still refuses the second app.
        assertTrue(repo.isBlocked(calendar.packageName, emptySet()))
        assertFalse(repo.isBlocked(chrome.packageName, emptySet()))
    }

    private fun repo(): RotRunRepository =
        RotRunRepository(ApplicationProvider.getApplicationContext())
}
