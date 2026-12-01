package bg.dnevnitapet.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
 * The app starts: the logo springs up with a warm glow, the name rises under it, and after about
 * two seconds everything fades into the main screen (where the greeting follows). Meanwhile the
 * app already looks for a new version and new pictures.
 */
@Composable
fun SplashLogo(onDone: () -> Unit) {
    val logo = remember { Animatable(0f) }
    val name = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        launch { logo.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 220f)) }
        launch { glow.animateTo(1f, tween(1400, easing = EaseOutCubic)) }
        delay(350)
        name.animateTo(1f, tween(500, easing = EaseOutCubic))
        delay(800)
        fade.animateTo(0f, tween(350))
        onDone()
    }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .background(Brush.radialGradient(listOf(Color(0xFF3A2A1C), Color(0xFF17120E)), radius = 1300f))
            // Taps wait for the animation (it is short).
            .pointerInput(Unit) { detectTapGestures { } }
            .semantics { contentDescription = tr("Дневен тапет") },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(180.dp), contentAlignment = Alignment.Center) {
                // A soft orange glow that opens behind the logo.
                Box(
                    Modifier.size(180.dp)
                        .graphicsLayer {
                            alpha = glow.value * 0.9f
                            scaleX = 0.6f + 0.4f * glow.value
                            scaleY = 0.6f + 0.4f * glow.value
                        }
                        .background(Brush.radialGradient(listOf(SelectedOrange.copy(alpha = 0.45f), Color.Transparent)), CircleShape),
                )
                Image(
                    painterResource(R.mipmap.ic_launcher_background),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(112.dp)
                        .graphicsLayer {
                            val v = logo.value
                            alpha = v.coerceIn(0f, 1f)
                            scaleX = 0.6f + 0.4f * v
                            scaleY = 0.6f + 0.4f * v
                            rotationZ = (1f - v) * -10f
                        }
                        .shadow(18.dp, RoundedCornerShape(30.dp))
                        .clip(RoundedCornerShape(30.dp)),
                )
            }
            Spacer(Modifier.height(8.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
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
                Text(
                    tr("Нов тапет всеки ден"),
                    color = Color(0xFFD8C3B4),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
