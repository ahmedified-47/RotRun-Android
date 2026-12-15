package com.ahmed.rotrun

import android.view.WindowManager
import com.ahmed.rotrun.watch.accessibilityOverlayNeedsWindowContext
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShieldWindowTest {
    @Test
    fun accessibilityOverlayOnTarget36UsesTheServiceWindowContext() {
        val overlay = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        assertTrue(accessibilityOverlayNeedsWindowContext(overlay, fromAccessibilityService = true, sdkInt = 36))
        assertFalse(accessibilityOverlayNeedsWindowContext(overlay, fromAccessibilityService = false, sdkInt = 36))
        assertFalse(accessibilityOverlayNeedsWindowContext(overlay, fromAccessibilityService = true, sdkInt = 29))
        assertFalse(
            accessibilityOverlayNeedsWindowContext(
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                fromAccessibilityService = true,
                sdkInt = 36,
            ),
        )
    }
}
