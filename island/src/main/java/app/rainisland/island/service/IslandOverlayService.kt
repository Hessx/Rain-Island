package app.rainisland.island.service

import android.accessibilityservice.AccessibilityService
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Dialog
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.rainisland.island.EventKind
import app.rainisland.island.IslandState
import app.rainisland.island.motion.MotionTokens
import app.rainisland.island.ui.IslandSize
import app.rainisland.island.ui.RainIsland
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Owns the island's window. Rain island uses the accessibility service only for
 * its window type, TYPE_ACCESSIBILITY_OVERLAY, the one window allowed over the
 * status bar and the camera cutout. It reads no screen content.
 *
 * Compose needs a lifecycle to run, and a service doesn't have one the way an
 * activity does, so this class provides it.
 */
class IslandOverlayService : AccessibilityService(), LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private var dialog: Dialog? = null
    private var entrance: ValueAnimator? = null
    private var watchingLock = false
    private var scores: Job? = null
    private var esports: Job? = null
    private val landscape = MutableStateFlow(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // The window is only as big as the pill, so touches anywhere else go
    // straight to the app underneath.
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        title = "Rain Island"
    }

    override fun onCreate() {
        super.onCreate()
        savedState.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    override fun onServiceConnected() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        IslandState.loadOffset(this)
        landscape.value = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        placeAtCamera()
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@IslandOverlayService)
            setViewTreeSavedStateRegistryOwner(this@IslandOverlayService)
            setContent { RainIsland() }
        }
        val cameraY = params.y
        val animate = ValueAnimator.areAnimatorsEnabled()
        if (animate) params.y = middleOfScreenY()
        dialog = islandWindow(view).also { it.show() }
        applyParams()
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        IslandState.setOverlayConnected(true)
        if (animate) travelTo(cameraY)
        followPositionNudges()
        followReplyField()
        followLockScreen()
        followOrientation()
        RainTimer.restore(this)
        if (scores == null) scores = ScoreWatcher(this, scope).start()
        if (esports == null) esports = EsportsWatcher(this, scope).start()
    }

    // ---- When to hide, and when to keep quiet ----

    private val lockChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // USER_PRESENT means you just unlocked. On One UI the keyguard can
            // still report "locked" for a moment during the unlock animation,
            // so trust the broadcast instead of asking.
            if (intent.action == Intent.ACTION_USER_PRESENT) IslandState.setLocked(false) else checkLock()
        }
    }

    private fun checkLock() =
        IslandState.setLocked(getSystemService(KeyguardManager::class.java).isKeyguardLocked)

    /** While the phone is locked, messages show only that they arrived. */
    private fun followLockScreen() {
        if (watchingLock) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, lockChanges, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        watchingLock = true
        checkLock()
        // Belt and braces: whenever something new shows while we think the
        // phone is locked, ask again, so a missed unlock can't keep messages hidden.
        scope.launch {
            IslandState.island.map { it.current?.id }.distinctUntilChanged().collect {
                if (IslandState.island.value.locked) checkLock()
            }
        }
    }

    /** Sideways is for videos and games, so only a call may show there. */
    private fun followOrientation() {
        scope.launch {
            combine(landscape, IslandState.island) { sideways, ui -> sideways && ui.current?.kind != EventKind.Call }
                .distinctUntilChanged()
                .collect { hide ->
                    dialog?.window?.decorView?.visibility = if (hide) View.GONE else View.VISIBLE
                }
        }
    }

    /**
     * The island's window. A Dialog is the simplest way for a service to own a
     * Window it can resize and refocus for the reply field. It never acts like a
     * dialog: it can't be cancelled, doesn't dim, and doesn't take focus.
     */
    private fun islandWindow(content: ComposeView): Dialog =
        Dialog(this, android.R.style.Theme_Translucent_NoTitleBar).apply {
            setCancelable(false)
            setCanceledOnTouchOutside(false)
            setContentView(content)
            window?.run {
                setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
                clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                // The pill draws over the status bar on purpose; don't pad it away from it.
                setDecorFitsSystemWindows(false)
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                attributes = params
            }
        }

    private fun applyParams() {
        val window = dialog?.window ?: return
        window.attributes = params
        window.setLayout(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT)
    }

    /**
     * The window normally never takes focus, so the app underneath keeps the
     * keyboard. While the reply field is open, the island takes it instead.
     */
    private fun followReplyField() {
        scope.launch {
            IslandState.island.map { it.replying }.distinctUntilChanged().drop(1).collect { replying ->
                if (dialog == null) return@collect
                params.flags = if (replying) {
                    params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
                } else {
                    params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                }
                params.softInputMode = if (replying) {
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                } else {
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
                }
                applyParams()
            }
        }
    }

    /** Move the pill as soon as the up/down nudge in the app changes. */
    private fun followPositionNudges() {
        scope.launch {
            IslandState.offsetDp.drop(1).collect {
                if (dialog == null) return@collect
                entrance?.cancel()
                placeAtCamera()
                applyParams()
            }
        }
    }

    /**
     * The entrance: the pill appears in the middle of the screen, travels up,
     * and shrinks onto the camera. Skipped when the phone has animations off.
     */
    private fun travelTo(cameraY: Int) {
        IslandState.setArriving(true)
        val from = params.y
        entrance?.cancel()
        entrance = ValueAnimator.ofInt(from, cameraY).apply {
            duration = MotionTokens.EntranceMs
            interpolator = PathInterpolator(0.19f, 1f, 0.22f, 1f) // MotionTokens.Expo
            addUpdateListener {
                if (dialog == null) return@addUpdateListener
                params.y = it.animatedValue as Int
                applyParams()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    IslandState.setArriving(false)
                }
            })
            start()
        }
    }

    /** Top of the window when the compact pill is centered on the screen. */
    private fun middleOfScreenY(): Int {
        val density = resources.displayMetrics.density
        val height = IslandSize.CompactHeight.value * density
        return ((windowManager.currentWindowMetrics.bounds.height() - height) / 2).roundToInt()
    }

    /** Rotation or a resolution change moves the camera, so line up again. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        landscape.value = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (dialog == null) return
        entrance?.cancel()
        placeAtCamera()
        applyParams()
    }

    /**
     * Centers the resting pill on the camera hole. The top edge stays put, so
     * when the pill grows it grows sideways and downward from the camera.
     */
    private fun placeAtCamera() {
        val metrics = windowManager.currentWindowMetrics
        val density = resources.displayMetrics.density
        val restHeight = IslandSize.RestHeight.value * density
        val camera = metrics.windowInsets.displayCutout?.boundingRectTop?.takeUnless { it.isEmpty }
        val nudge = IslandState.offsetDp.value * density
        if (camera != null) {
            // The camera is a round hole, so its width is its diameter. Some
            // phones report a cutout rectangle taller than the hole itself, so
            // find the center from the top edge and the width, not the height.
            val cameraCenterY = camera.top + camera.width() / 2f
            params.x = camera.centerX() - metrics.bounds.width() / 2
            params.y = (cameraCenterY - restHeight / 2 + nudge).roundToInt().coerceAtLeast(0)
        } else {
            // No cutout at the top (for example in landscape): sit just below the top edge.
            params.x = 0
            params.y = (8 * density + nudge).roundToInt().coerceAtLeast(0)
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        removeIsland()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (watchingLock) unregisterReceiver(lockChanges)
        scope.cancel()
        removeIsland()
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    private fun removeIsland() {
        entrance?.cancel()
        entrance = null
        IslandState.setArriving(false)
        dialog?.dismiss()
        dialog = null
        IslandState.setOverlayConnected(false)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}
