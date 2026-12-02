package bg.dnevnitapet.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/*
 * One way of moving for the whole app (Material 3 "expressive" motion): things that arrive
 * decelerate into place, things that leave accelerate away, and touch feedback is a soft spring.
 */

/** Arriving: fast start, long gentle settle. */
val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Leaving: slow start, quick exit. */
val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/** Moving from one place to another on screen. */
val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * Content that appears and disappears inside a column (an option's details under its switch):
 * it unfolds and fades in, folds and fades out, and everything below moves smoothly.
 */
@Composable
fun ColumnScope.Reveal(visible: Boolean, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)) +
            fadeIn(tween(260, delayMillis = 60, easing = EmphasizedDecelerate)),
        exit = fadeOut(tween(120, easing = EmphasizedAccelerate)) +
            shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)),
    ) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

/** Pressed things give a little under the finger and spring back (pass the button's interaction source). */
fun Modifier.pressScale(interaction: InteractionSource, pressed: Float = 0.92f): Modifier = composed {
    val down by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (down) pressed else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
