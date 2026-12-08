package bg.dnevnitapet.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The logo's colours. */
private val LogoNavy = Color(0xFF16305C)
private val LogoBlue = Color(0xFF1C8AC9)
private val LogoTeal = Color(0xFF14A39A)
private val LogoOrange = Color(0xFFF7A21B)

/** The emblem of "Работно време" on its white badge (the logo's dark lines need white behind them). */
@Composable
fun WorkEmblem(size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, elevation: androidx.compose.ui.unit.Dp = 0.dp) {
    Box(
        modifier.size(size).shadow(elevation, CircleShape).clip(CircleShape).background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.work_emblem), contentDescription = null, modifier = Modifier.size(size * 0.78f))
    }
}

/**
 * Opening "Работно време": the emblem springs up on its white badge, a ring in the logo's orange,
 * teal and blue sweeps around it, the name rises under it and "· ГРАФИК ·" opens out with its
 * lines; then everything fades away and the month's days cascade in. About two seconds; a tap ends it.
 */
@Composable
fun WorkIntro(onDone: () -> Unit) {
    val badge = remember { Animatable(0f) }
    val ring = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val sub = remember { Animatable(0f) }
    val out = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { badge.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
        launch {
            delay(120)
            ring.animateTo(1f, tween(950, easing = Emphasized))
        }
        launch {
            delay(430)
            title.animateTo(1f, tween(480, easing = EmphasizedDecelerate))
        }
        delay(650)
        sub.animateTo(1f, tween(480, easing = EmphasizedDecelerate))
        delay(520)
        out.animateTo(1f, tween(380, easing = EmphasizedAccelerate))
        onDone()
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val nameColor = if (dark) Color.White else LogoNavy
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                alpha = 1f - out.value
                val s = 1f + 0.06f * out.value
                scaleX = s
                scaleY = s
            }
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) { detectTapGestures { onDone() } }
            .semantics { contentDescription = tr("Работно време") },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                // The sweeping ring, like the logo's arrows going round.
                Canvas(Modifier.size(250.dp).graphicsLayer { rotationZ = -110f + 200f * ring.value; alpha = (1f - out.value) }) {
                    val sweep = 300f * ring.value
                    val w = 6.dp.toPx()
                    drawArc(
                        brush = Brush.sweepGradient(listOf(LogoOrange, LogoTeal, LogoBlue, LogoNavy, LogoOrange)),
                        startAngle = 0f,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(width = w, cap = StrokeCap.Round),
                        topLeft = androidx.compose.ui.geometry.Offset(w, w),
                        size = androidx.compose.ui.geometry.Size(size.width - 2 * w, size.height - 2 * w),
                    )
                }
                WorkEmblem(
                    200.dp,
                    elevation = 14.dp,
                    modifier = Modifier.graphicsLayer {
                        val b = badge.value
                        alpha = b.coerceIn(0f, 1f)
                        scaleX = 0.55f + 0.45f * b
                        scaleY = 0.55f + 0.45f * b
                        rotationZ = (1f - b) * -12f
                    },
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                tr("РАБОТНО ВРЕМЕ"),
                style = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, letterSpacing = 0.02.em),
                color = nameColor,
                modifier = Modifier.graphicsLayer {
                    alpha = title.value
                    translationY = (1f - title.value) * 18.dp.toPx()
                },
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer { alpha = sub.value },
            ) {
                // The thin lines grow out from the word, as in the logo.
                Box(Modifier.width(56.dp * sub.value).height(2.dp).background(LogoBlue, CircleShape))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(6.dp).background(nameColor, CircleShape))
                Text(
                    tr("ГРАФИК"),
                    style = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, letterSpacing = 0.28.em),
                    color = LogoBlue,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Box(Modifier.size(6.dp).background(nameColor, CircleShape))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.width(56.dp * sub.value).height(2.dp).background(LogoBlue, CircleShape))
            }
        }
    }
}
