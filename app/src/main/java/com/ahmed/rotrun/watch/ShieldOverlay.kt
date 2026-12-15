package com.ahmed.rotrun.watch

import android.content.Context
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.ahmed.rotrun.R
import com.ahmed.rotrun.data.AskIntervention
import com.ahmed.rotrun.data.RotRunGraph
import com.ahmed.rotrun.logic.InterventionCopy
import com.ahmed.rotrun.logic.ShieldPalette
import com.ahmed.rotrun.logic.OverlayInsetTypes
import com.ahmed.rotrun.ui.BrainStyle
import com.ahmed.rotrun.ui.CartoonBrain
import com.ahmed.rotrun.ui.InterventionFlow
import com.ahmed.rotrun.ui.RotRunTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier

/**
 * While Ask my brain is on screen, both shields stay down. Otherwise a window
 * event puts the shield back over the app the moment it opens.
 */
object ShieldSession {
    @Volatile
    private var held: String? = null

    @Volatile
    private var opened: Boolean = false

    @Volatile
    private var chatting: Boolean = false

    @Volatile
    private var heldLabel: String = ""

    fun hold(packageName: String) {
        if (packageName.isBlank()) return
        held = packageName
        heldLabel = ""
        opened = false
        chatting = false
    }

    /** The intervention is open. The shield stays down and this package is not blocked until [endChat]. */
    fun holdForChat(packageName: String, label: String = "") {
        if (packageName.isBlank()) return
        held = packageName
        heldLabel = label
        opened = false
        chatting = true
    }

    fun endChat() {
        if (!chatting) return
        chatting = false
        held = null
        heldLabel = ""
        opened = false
    }

    fun chatPackage(): String? = if (chatting) held else null

    fun chatLabel(): String = if (chatting) heldLabel else ""

    /** Ask my brain finished and the blocked app is coming forward. Keep the shield down. */
    fun markOpened(packageName: String) {
        if (packageName.isBlank()) return
        held = packageName
        heldLabel = ""
        opened = true
        chatting = false
    }

    /** A chat hold survives the intervention activity finishing. */
    fun release() {
        if (chatting) return
        held = null
        heldLabel = ""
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
        onLeave: () -> Unit,
        onCoverLost: () -> Unit = {},
    ): View? {
        val copy = InterventionCopy.forPackage(packageName, label)
        val density = context.resources.displayMetrics.density
        fun px(dp: Int) = (dp * density).toInt()
        val rounded = androidx.core.content.res.ResourcesCompat.getFont(context, R.font.nunito)
        fun face(weight: Int): android.graphics.Typeface {
            val base = rounded ?: return if (weight >= 600) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
            return if (Build.VERSION.SDK_INT >= 28) {
                android.graphics.Typeface.create(base, weight, false)
            } else {
                android.graphics.Typeface.create(base, if (weight >= 600) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            }
        }
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(ShieldPalette.background(copy.id))
        }
        val topGap = android.view.View(context).apply {
            minimumHeight = px(12)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val mascot = OverlayHost(context).apply {
            val compose = ComposeView(context).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent { CartoonBrain(BrainStyle.Meadow, Modifier.fillMaxSize()) }
            }
            addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        val mascotWrap = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(px(176), px(176)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = px(28)
            }
            addView(mascot)
        }
        val title = TextView(context).apply {
            text = copy.headline
            setTextColor(android.graphics.Color.WHITE)
            textSize = 34f
            typeface = face(700)
            gravity = Gravity.CENTER
            setLineSpacing(px(2).toFloat(), 1f)
            letterSpacing = -0.3f / 34f
            setPadding(px(28), 0, px(28), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val copyInk = 0xD1FFFFFF.toInt()
        val body = TextView(context).apply {
            text = copy.body
            setTextColor(copyInk)
            textSize = 17f
            typeface = face(400)
            gravity = Gravity.CENTER
            setLineSpacing(px(4).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val footer = copy.footer?.let { line ->
            TextView(context).apply {
                text = line
                setTextColor(copyInk)
                textSize = 17f
                typeface = face(600)
                gravity = Gravity.CENTER
                setLineSpacing(px(4).toFloat(), 1f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = px(12) }
            }
        }
        val copyStack = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(px(32), px(16), px(32), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            addView(body)
            if (footer != null) addView(footer)
        }
        val bottomGap = android.view.View(context).apply {
            minimumHeight = px(28)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val button = TextView(context).apply {
            text = "Ask my brain"
            setTextColor(android.graphics.Color.WHITE)
            textSize = 18f
            typeface = face(700)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = 18f * density
                setColor(ShieldPalette.accent(copy.id))
                setStroke(px(1).coerceAtLeast(1), 0x2EFFFFFF)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                px(56),
            ).apply {
                marginStart = px(24)
                marginEnd = px(24)
                bottomMargin = px(16)
            }
            setOnClickListener {
                if (!AskLaunchPolicy.acceptTap(AskBrainLaunch.launching)) return@setOnClickListener
                isEnabled = false
                onAsk()
            }
        }
        root.addView(topGap)
        root.addView(mascotWrap)
        root.addView(title)
        root.addView(copyStack)
        root.addView(bottomGap)
        root.addView(button)
        padForBars(root)
        captureBack(root, onLeave)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= 30) {
                fitInsetsTypes = 0
                fitInsetsSides = 0
            }
        }
        // The service WindowManager's default token is null until the platform hands one over.
        // On target 36 that becomes "unknown token null" and the shield never appears.
        // createWindowContext fetches the accessibility overlay token for this display.
        val windowContext = overlayContext(context, type)
        val manager = windowContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        // The window recomposer looks at the view added to the window, not at a child.
        // The mascot is a ComposeView, so that root has to own the lifecycle or the
        // process dies with ViewTreeLifecycleOwner not found the moment the shield attaches.
        val host = OverlayHost(windowContext)
        host.addView(root, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        return runCatching {
            manager.addView(host, params)
            watchDetach(host, onCoverLost)
            Log.i(TAG, "shown $packageName")
            host
        }.onFailure { error ->
            host.destroy()
            Log.w(TAG, "overlay failed for $packageName", error)
        }.getOrNull()
    }

    private fun overlayContext(context: Context, type: Int): Context {
        if (!accessibilityOverlayNeedsWindowContext(type, context is android.accessibilityservice.AccessibilityService, Build.VERSION.SDK_INT)) {
            return context
        }
        return runCatching { context.createWindowContext(type, null) }.getOrDefault(context)
    }

    fun cover(
        context: Context,
        type: Int,
        packageName: String,
        label: String,
        ask: AskIntervention?,
        onAsk: () -> Unit,
        onNah: () -> Unit,
        onUnlock: (Int) -> Unit,
        onCoverLost: () -> Unit = {},
    ): View? {
        if (ask == null || !RotRunGraph.ready()) return show(context, type, packageName, label, onAsk, onNah, onCoverLost)
        val host = OverlayHost(context)
        val compose = ComposeView(context).apply {
            setViewTreeLifecycleOwner(host)
            setViewTreeSavedStateRegistryOwner(host)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                RotRunTheme {
                    InterventionFlow(
                        appName = ask.label.ifBlank { label },
                        startMode = ask.mode,
                        packageName = packageName,
                        repo = RotRunGraph.repo,
                        onDismiss = onNah,
                        onUnlock = onUnlock,
                    )
                }
            }
        }
        host.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        padForBars(host)
        captureBack(host, onNah)
        ViewCompat.setOnApplyWindowInsetsListener(host) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime(),
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        val manager = overlayContext(context, type).getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return runCatching {
            manager.addView(host, params(type))
            host.requestApplyInsets()
            watchDetach(host, onCoverLost)
            Log.i(TAG, "chat $packageName")
            host
        }.onFailure { error ->
            Log.w(TAG, "chat failed for $packageName: ${error.javaClass.simpleName}")
            host.destroy()
        }.getOrNull()
    }

    fun hide(context: Context, view: View?) {
        if (view == null) return
        view.tag = "removing"
        destroyHosts(view)
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        runCatching { manager.removeView(view) }
    }

    private fun watchDetach(view: View, onCoverLost: () -> Unit) {
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                if (v.tag == "removing") return
                onCoverLost()
            }
        })
    }

    private fun destroyHosts(view: View?) {
        if (view is OverlayHost) view.destroy()
        if (view is android.view.ViewGroup) {
            for (index in 0 until view.childCount) destroyHosts(view.getChildAt(index))
        }
    }

    private fun params(type: Int): WindowManager.LayoutParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        type,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 28) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (Build.VERSION.SDK_INT >= 30) {
            fitInsetsTypes = 0
            fitInsetsSides = 0
        }
    }

    private fun captureBack(view: View, onLeave: () -> Unit) {
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        view.setOnKeyListener { _, keyCode, event ->
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_UP) {
                onLeave()
                true
            } else {
                false
            }
        }
        if (Build.VERSION.SDK_INT >= 33) registerBack(view, onLeave) else view.post { view.requestFocus() }
    }

    @androidx.annotation.RequiresApi(33)
    private fun registerBack(view: View, onLeave: () -> Unit) {
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                v.findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                ) { onLeave() }
                v.requestFocus()
            }

            override fun onViewDetachedFromWindow(v: View) = Unit
        })
    }

    private fun padForBars(view: View) {
        val pad = barPadding(view.context)
        view.setPadding(
            view.paddingLeft + pad[0],
            view.paddingTop + pad[1],
            view.paddingRight + pad[2],
            view.paddingBottom + pad[3],
        )
    }

    private fun barPadding(context: Context): IntArray {
        if (Build.VERSION.SDK_INT >= 30) {
            val measured = runCatching { measuredBars(context) }.getOrNull()
            if (measured != null) return measured
        }
        val density = context.resources.displayMetrics.density
        return intArrayOf(0, (24 * density).toInt(), 0, (48 * density).toInt())
    }

    @androidx.annotation.RequiresApi(30)
    private fun measuredBars(context: Context): IntArray {
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val windowInsets = manager.currentWindowMetrics.windowInsets
        val stableMask = OverlayInsetTypes.ignoringVisibility(
            android.view.WindowInsets.Type.systemBars(),
            android.view.WindowInsets.Type.displayCutout(),
        )
        val stable = windowInsets.getInsetsIgnoringVisibility(stableMask)
        val ime = windowInsets.getInsets(android.view.WindowInsets.Type.ime())
        return intArrayOf(
            maxOf(stable.left, ime.left),
            maxOf(stable.top, ime.top),
            maxOf(stable.right, ime.right),
            maxOf(stable.bottom, ime.bottom),
        )
    }

    const val TAG = "RotShield"
}

private class OverlayHost(context: Context) : FrameLayout(context), LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    init {
        saved.performAttach()
        saved.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
        setViewTreeLifecycleOwner(this)
        setViewTreeSavedStateRegistryOwner(this)
    }

    fun destroy() {
        if (registry.currentState != Lifecycle.State.DESTROYED) registry.currentState = Lifecycle.State.DESTROYED
    }
}

/**
 * Target 36 rejects TYPE_ACCESSIBILITY_OVERLAY when LayoutParams.token is null
 * ("unknown token null"). The service WindowManager does not fill that token.
 * createWindowContext on the accessibility service does.
 */
internal fun accessibilityOverlayNeedsWindowContext(type: Int, fromAccessibilityService: Boolean, sdkInt: Int): Boolean =
    fromAccessibilityService && sdkInt >= 30 && type == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
