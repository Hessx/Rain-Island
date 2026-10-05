package app.rainisland.launcher.motion

import androidx.compose.animation.core.CubicBezierEasing

/**
 * Every duration and easing used by Rain-island lives here so they can be
 * tuned in one place. A duration is only allowed when it matches a real
 * change on screen, such as the drawer traveling or content that has already
 * arrived. Nothing in this file is a decorative delay.
 */
object MotionTokens {
    /**
     * How long the drawer takes to travel on or off the screen.
     * The app list is already in memory, so this is only the travel.
     */
    const val DrawerTravelMs = 240

    /**
     * Fade used when a loaded list becomes visible.
     * Kept short because the data is already here.
     */
    const val ContentArriveMs = 160

    /** Ease-out used for travel. Starts quickly, settles without bouncing. */
    val TravelEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}
