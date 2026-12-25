package com.ahmed.rotrun.watch

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.ahmed.rotrun.R
import com.ahmed.rotrun.data.RotRunGraph
import com.ahmed.rotrun.logic.ShieldKind
import com.ahmed.rotrun.ui.RotRunTheme
import com.ahmed.rotrun.ui.ShieldScreen
import com.ahmed.rotrun.ui.shieldContent

/**
 * While Ask my brain is on screen, both shields stay down. Otherwise a window
 * event puts the shield back over the app the moment it opens.
 */
object ShieldSession {
    @Volatile
    private var held: String? = null

    @Volatile
    private var opened: Boolean = false

    fun hold(packageName: String) {
        if (packageName.isBlank()) return
        held = packageName
        opened = false
    }

    /** Ask my brain finished and the blocked app is coming forward. Keep the shield down. */
    fun markOpened(packageName: String) {
        if (packageName.isBlank()) return
        held = packageName
        opened = true
    }

    fun release() {
        held = null
        opened = false
    }

    fun blocks(packageName: String): Boolean = held != null && held == packageName

    fun openedInto(packageName: String): Boolean = opened && blocks(packageName)
}

/** Full-screen Rot shield. Accessibility uses TYPE_ACCESSIBILITY_OVERLAY. The fallback uses TYPE_APPLICATION_OVERLAY. */
object ShieldOverlay {
    fun show(
        context: Context,
        type: Int,
        packageName: String,
        label: String,
        onAsk: () -> Unit,
    ): View? {
        val repo = RotRunGraph.repo
        val kind = repo.shieldKind()
        val state = repo.state.value
        val left = state.focus?.targetMinutes?.let { target ->
            ((target * 60_000L - (System.currentTimeMillis() - state.focus.startedAt)) / 60_000L).toInt().coerceAtLeast(0) + 1
        }
        val content = shieldContent(kind, packageName, label, state.focusRecovery, left)
        val owner = OverlayOwner()
        val goHome = {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            Unit
        }
        val root = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setTag(R.id.rot_shield_owner, owner)
            setTag(R.id.rot_shield_kind, kind)
            setContent {
                RotRunTheme {
                    ShieldScreen(
                        content = content,
                        onAction = {
                            when (kind) {
                                ShieldKind.Blocked -> onAsk()
                                ShieldKind.Lockout -> {
                                    if (state.focusRecovery) repo.startRecoveryFocus()
                                    goHome()
                                }
                                else -> goHome()
                            }
                        },
                        onSecondary = goHome,
                    )
                }
            }
        }
        owner.start()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return runCatching {
            manager.addView(root, params)
            Log.i(TAG, "shown $packageName as $kind")
            root as View
        }.onFailure { error ->
            owner.stop()
            Log.w(TAG, "overlay failed for $packageName: ${error.javaClass.simpleName}")
        }.getOrNull()
    }

    /** The shield kind a view was built for, so callers can rebuild it when the kind changes. */
    fun kindOf(view: View?): ShieldKind? = view?.getTag(R.id.rot_shield_kind) as? ShieldKind

    fun hide(context: Context, view: View?) {
        if (view == null) return
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        runCatching { manager.removeView(view) }
        (view.getTag(R.id.rot_shield_owner) as? OverlayOwner)?.stop()
    }

    const val TAG = "RotShield"
}

/** Lifecycle for a ComposeView that lives in a WindowManager overlay instead of an Activity. */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
    override val viewModelStore = ViewModelStore()

    fun start() {
        saved.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun stop() {
        if (registry.currentState == Lifecycle.State.DESTROYED) return
        if (registry.currentState.isAtLeast(Lifecycle.State.CREATED)) registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        viewModelStore.clear()
    }
}
