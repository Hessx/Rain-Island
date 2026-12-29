package app.rainisland.island.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import app.rainisland.island.IslandState

/**
 * Rain island uses the accessibility service only for its overlay window type
 * (TYPE_ACCESSIBILITY_OVERLAY), the one window allowed over the status bar and camera cutout.
 * It reads no screen content.
 *
 * Step 2 adds the window and the Compose pill here.
 */
class IslandOverlayService : AccessibilityService() {

    override fun onServiceConnected() {
        IslandState.setOverlayConnected(true)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        IslandState.setOverlayConnected(false)
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}
