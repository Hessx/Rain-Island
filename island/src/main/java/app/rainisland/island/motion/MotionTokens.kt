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

    /** ease.settle, back.out(1.1): weight, barely any overshoot. Used for shape changes. */
    val Settle = CubicBezierEasing(0.34f, 1.18f, 0.64f, 1f)

    /** ease.out: content arriving inside the island after the shape lands. */
    val Out = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
}
