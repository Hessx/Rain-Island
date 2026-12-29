package app.rainisland.island.motion

import androidx.compose.animation.core.CubicBezierEasing

/**
 * Every duration and easing used by the island lives here so they can be tuned
 * in one place. Values come from the Vitor Hesse brand book v2.2 (chapter 08).
 * A duration is only allowed when it matches a real change on screen.
 */
object MotionTokens {
    /** dur.instant: press feedback, focus ring. */
    const val InstantMs = 150

    /** dur.quick: the island changing shape (rest, compact, expanded). */
    const val ShapeChangeMs = 300

    /**
     * The island's shape moves on a spring, not a fixed-length curve, so it can
     * follow your finger and settle with a little weight, like a real object.
     * About 0.65 damping gives one small, soft overshoot; 300 stiffness lands
     * in roughly the same 300 ms as before. Chosen in the "Spring morph"
     * prototype (variation A).
     */
    const val ShapeDamping = 0.65f
    const val ShapeStiffness = 300f

    /** While your finger is on the island it tracks closely, with no wobble. */
    const val DragDamping = 1f
    const val DragStiffness = 1_500f

    /**
     * How long One UI's own pop-up usually stays before it slides away. When a
     * message pops up there, the island waits this long, then "catches" it.
     * Tune on the phone: Settings can make pop-ups stay longer.
     */
    const val PopUpHoldMs = 5_000L

    /** The island holds the pop-up's size for this long before shrinking into the pill. */
    const val CatchFrameMs = 70L

    /** Content inside the island fades in after the shape has mostly landed. */
    const val ContentFadeMs = 180
    const val ContentDelayMs = 120

    /**
     * How long a new message stays in the compact pill before it shrinks back.
     * Long enough to read a name and "1 new" at a glance; the message stays
     * one tap away afterwards. Live events (music, timer, call) ignore this.
     */
    const val CompactHoldMs = 4_000L

    /**
     * The entrance: when the overlay turns on, the pill travels from the middle
     * of the screen onto the camera. It's the island's one showpiece moment, so
     * it uses ease.expo over 900 ms, the brand's timing for big reveals.
     */
    const val EntranceMs = 900L

    /** ease.expo (expo.out): fast start, long settle. Used for the entrance. */
    val Expo = CubicBezierEasing(0.19f, 1f, 0.22f, 1f)

    /** A timer stays on screen this long after it reaches zero, so you see it end. */
    const val EndedHoldMs = 3_000L

    /** ease.settle, back.out(1.1): weight, barely any overshoot. Used for shape changes. */
    val Settle = CubicBezierEasing(0.34f, 1.18f, 0.64f, 1f)

    /** ease.out: content arriving inside the island after the shape lands. */
    val Out = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
}
