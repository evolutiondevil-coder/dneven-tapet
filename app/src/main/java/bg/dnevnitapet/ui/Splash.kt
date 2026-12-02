package bg.dnevnitapet.ui

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The app starts. The round logo rests on colour that continues it – one time its own colours
 * blurred over the whole screen, the next time the sunset of the logo – and "breathes" for a
 * moment. Then the colour slowly turns into today's picture (the main screen underneath) while the
 * logo shrinks and flies to its place in the bar at the top. About 2.5 seconds.
 */
@Composable
fun SplashLogo(
    sunset: Boolean,
    anchor: () -> androidx.compose.ui.geometry.Rect?,
    onPhase: (MainViewModel.SplashPhase) -> Unit,
    onFinished: () -> Unit,
) {
    // Android 12+ has shown the round logo already: start from exactly that; older phones fade it in.
    val systemSplash = Build.VERSION.SDK_INT >= 31
    val appear = remember { Animatable(if (systemSplash) 1f else 0f) }
    val breathe = remember { Animatable(0f) }
    val fly = remember { Animatable(0f) }
    val gone = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { appear.animateTo(1f, tween(350)) }
        breathe.animateTo(1f, tween(900, easing = EaseInOutSine))
        onPhase(MainViewModel.SplashPhase.REVEAL)
        // The bar fades in while the logo is still on its way, so it is all there when the logo lands.
        launch {
            delay(780)
            onPhase(MainViewModel.SplashPhase.LANDED)
        }
        fly.animateTo(1f, tween(1300, easing = CubicBezierEasing(0.5f, 0f, 0.2f, 1f)))
        // No bar to land in (e.g. the first start): the logo fades away where it is.
        if (anchor() == null) gone.animateTo(1f, tween(250))
        // Landed: the bar shows its own logo at exactly this place. Both stay for a moment, one on
        // top of the other, so the change cannot blink.
        onPhase(MainViewModel.SplashPhase.DONE)
        delay(160)
        onFinished()
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .semantics { contentDescription = tr("Дневен тапет") },
    ) {
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        // The colour, fading into the picture underneath.
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = 1f - fly.value
                val s = 1f + 0.08f * fly.value
                scaleX = s
                scaleY = s
            },
        ) {
            if (sunset) SunsetSky() else LogoHaze()
        }
        // A soft light that breathes behind the logo before it flies.
        Box(
            Modifier.align(Alignment.Center).size(320.dp).graphicsLayer {
                val b = breathe.value
                alpha = (if (b < 0.6f) b / 0.6f else 1f) * (1f - fly.value)
                scaleX = 0.8f + 0.3f * b
                scaleY = 0.8f + 0.3f * b
            }.background(Brush.radialGradient(listOf(Color(0x99FFF0D2), Color(0x00FFD7A0))), CircleShape),
        )
        // The logo: from the middle (where the system's splash left it) to the bar at the top left.
        val start = 160.dp
        val end = 32.dp
        Image(
            painterResource(R.mipmap.ic_launcher_background),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.align(Alignment.Center).size(start)
                .graphicsLayer {
                    val f = fly.value
                    val b = breathe.value
                    // Where it lands: the bar's logo as measured on the screen (or the usual place).
                    val target = anchor()
                    val endSize = target?.width ?: end.toPx()
                    val endX = target?.center?.x ?: 30.dp.toPx()
                    val endY = target?.center?.y ?: (statusTop.toPx() + 28.dp.toPx())
                    val size = start.toPx() + (endSize - start.toPx()) * f
                    val s = size / start.toPx() * (0.75f + 0.25f * appear.value) * (1f + 0.04f * b * (1f - f))
                    scaleX = s
                    scaleY = s
                    translationX = (endX - maxWidth.toPx() / 2f) * f
                    translationY = (endY - maxHeight.toPx() / 2f) * f
                    alpha = appear.value * (1f - gone.value) * (if (target == null) 1f - 0.6f * f else 1f)
                }
                .shadow(((1f - fly.value) * 16f).dp, CircleShape)
                .clip(CircleShape)
                .border(3.dp, Color.White.copy(alpha = 0.55f * breathe.value * (1f - fly.value)), CircleShape),
        )
    }
}

/** The logo's own colours, blurred over the whole screen (a gradient of them on Android before 12). */
@Composable
private fun LogoHaze() {
    if (Build.VERSION.SDK_INT >= 31) {
        Image(
            painterResource(R.mipmap.ic_launcher_background),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.35f) }),
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = 1.3f
                scaleY = 1.3f
            }.blur(56.dp),
        )
    } else {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFFF59A62), Color(0xFFFFC56E), Color(0xFFF7956C), Color(0xFFE58C8F), Color(0xFF5F8EC4))),
            ),
        )
    }
}

/** The sunset of the logo: a lavender sky, pink, and a golden sun in the middle. */
@Composable
private fun SunsetSky() {
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF7E74C6), Color(0xFFC27DB4), Color(0xFFF49A86), Color(0xFFE08AA0), Color(0xFF6F67B0))))
            .background(Brush.radialGradient(listOf(Color(0xF2FFD68C), Color(0xBFFFAA6E), Color(0x00FF8C78)))),
    )
}
