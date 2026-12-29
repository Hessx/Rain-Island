package app.rainisland.island.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.rainisland.island.IslandState
import app.rainisland.island.ui.IslandSize
import app.rainisland.island.ui.RainIsland
import kotlin.math.roundToInt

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
    private var islandView: ComposeView? = null

    // The window is only as big as the pill (plus its touch margin), so touches
    // anywhere else go straight to the app underneath.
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
        placeAtCamera()
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@IslandOverlayService)
            setViewTreeSavedStateRegistryOwner(this@IslandOverlayService)
            setContent { RainIsland() }
        }
        windowManager.addView(view, params)
        islandView = view
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        IslandState.setOverlayConnected(true)
    }

    /** Rotation or a resolution change moves the camera, so line up again. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val view = islandView ?: return
        placeAtCamera()
        windowManager.updateViewLayout(view, params)
    }

    /**
     * Centers the resting pill on the camera hole. The top edge stays put, so
     * when the pill grows it grows sideways and downward from the camera.
     */
    private fun placeAtCamera() {
        val metrics = windowManager.currentWindowMetrics
        val density = resources.displayMetrics.density
        val margin = IslandSize.TouchMargin.value * density
        val restHeight = IslandSize.RestHeight.value * density
        val camera = metrics.windowInsets.displayCutout?.boundingRectTop?.takeUnless { it.isEmpty }
        if (camera != null) {
            params.x = camera.centerX() - metrics.bounds.width() / 2
            params.y = (camera.exactCenterY() - restHeight / 2 - margin).roundToInt().coerceAtLeast(0)
        } else {
            // No cutout at the top (for example in landscape): sit just below the top edge.
            params.x = 0
            params.y = (8 * density).roundToInt()
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        removeIsland()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        removeIsland()
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    private fun removeIsland() {
        islandView?.let { windowManager.removeView(it) }
        islandView = null
        IslandState.setOverlayConnected(false)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}
