package bg.dnevnitapet.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The app starts. Android 12+ first shows its own splash: the round logo in the middle of a dark
 * screen. This continues from exactly there – the same round logo in the same place lifts up a
 * little, a warm glow opens behind it and the name rises under it; after about two seconds
 * everything fades into the main screen (where the greeting follows). Meanwhile the app already
 * looks for a new version and new pictures.
 */
@Composable
fun SplashLogo(onDone: () -> Unit) {
    // Older Android has no splash of its own: there the logo first appears.
    val systemSplash = android.os.Build.VERSION.SDK_INT >= 31
    val appear = remember { Animatable(if (systemSplash) 1f else 0f) }
    val lift = remember { Animatable(0f) }
    val name = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        if (!systemSplash) appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 260f))
        delay(150)
        launch { lift.animateTo(1f, tween(700, easing = EaseOutCubic)) }
        delay(300)
        name.animateTo(1f, tween(500, easing = EaseOutCubic))
        delay(650)
        fade.animateTo(0f, tween(350))
        onDone()
    }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .background(Color(0xFF17120E))
            // Taps wait for the animation (it is short).
            .pointerInput(Unit) { detectTapGestures { } }
            .semantics { contentDescription = tr("Дневен тапет") },
        contentAlignment = Alignment.Center,
    ) {
        // A soft orange glow that opens behind the logo.
        Box(
            Modifier.size(300.dp)
                .graphicsLayer {
                    translationY = -LIFT.toPx() * lift.value
                    alpha = lift.value
                    scaleX = 0.5f + 0.5f * lift.value
                    scaleY = 0.5f + 0.5f * lift.value
                }
                .background(Brush.radialGradient(listOf(SelectedOrange.copy(alpha = 0.38f), Color.Transparent)), CircleShape),
        )
        // The round logo, where the system's splash left it (160 dp in the middle).
        Image(
            painterResource(R.mipmap.ic_launcher_background),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(160.dp)
                .graphicsLayer {
                    val s = (0.7f + 0.3f * appear.value) * (1f - 0.2f * lift.value)
                    alpha = appear.value.coerceIn(0f, 1f)
                    scaleX = s
                    scaleY = s
                    translationY = -LIFT.toPx() * lift.value
                }
                .clip(CircleShape),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 150.dp).graphicsLayer {
                alpha = name.value
                translationY = (1f - name.value) * 16.dp.toPx()
            },
        ) {
            Text(
                tr("Дневен тапет"),
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                tr("Нов тапет всеки ден"),
                color = Color(0xFFD8C3B4),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** How far the logo rises to make room for the name. */
private val LIFT = 56.dp
