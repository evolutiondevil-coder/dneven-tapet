package bg.dnevnitapet.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.image.ImageProcessor
import bg.dnevnitapet.image.VariantChooser
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * "Нагласи": the whole picture with a frame the shape of the phone screen. Drag to move the picture,
 * pinch to zoom; the part inside the frame becomes the wallpaper.
 */
@Composable
fun CropScreen(vm: MainViewModel, onClose: () -> Unit) {
    val state by vm.crop.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val close = {
        vm.closeCrop()
        onClose()
    }
    BackHandler(onBack = close)
    // Opened without a picture (e.g. the app was restarted by the system): go back.
    if (state is MainViewModel.CropState.Idle) LaunchedEffect(Unit) { onClose() }

    Box(Modifier.fillMaxSize().background(Backdrop)) {
        when (val s = state) {
            is MainViewModel.CropState.Ready -> CropEditor(s, busy, onCancel = close, onApply = { vm.applyCrop(it, onClose) })
            is MainViewModel.CropState.Error -> Column(
                Modifier.align(Alignment.Center).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(s.message, color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                MainButton(tr("Назад"), close, Modifier.width(180.dp))
            }
            else -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = SelectedOrange)
                Spacer(Modifier.height(16.dp))
                Text(tr("Изтеглям снимката в пълен размер…"), color = Color.White)
            }
        }
    }
}

@Composable
private fun CropEditor(
    s: MainViewModel.CropState.Ready,
    busy: Boolean,
    onCancel: () -> Unit,
    onApply: (ImageProcessor.CropFraction) -> Unit,
) {
    val density = LocalDensity.current
    val image = remember(s.preview) { s.preview.asImageBitmap() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val boxW = constraints.maxWidth.toFloat()
        val boxH = constraints.maxHeight.toFloat()
        // Room for the title and hint above the frame and the buttons below it, plus the system bars.
        val statusTop = WindowInsets.statusBars.getTop(density).toFloat()
        val navBottom = WindowInsets.navigationBars.getBottom(density).toFloat()
        val topSpace = statusTop + with(density) { 124.dp.toPx() }
        val bottomSpace = navBottom + with(density) { 116.dp.toPx() }

        // The frame has the phone screen's shape and fills the free space.
        val aspect = s.screenWidth.toFloat() / s.screenHeight
        var frameH = (boxH - topSpace - bottomSpace).coerceAtLeast(100f)
        var frameW = frameH * aspect
        if (frameW > boxW * 0.9f) {
            frameW = boxW * 0.9f
            frameH = frameW / aspect
        }
        val frameLeft = (boxW - frameW) / 2
        val frameTop = topSpace + (boxH - topSpace - bottomSpace - frameH) / 2

        val iw = image.width.toFloat()
        val ih = image.height.toFloat()
        val minScale = max(frameW / iw, frameH / ih)
        // Do not allow zooming so far that the wallpaper would look blurry.
        val sourcePerPreviewPx = s.sourceHeight / ih
        val maxScale = max(minScale, frameH * sourcePerPreviewPx * VariantChooser.MAX_UPSCALE.toFloat() / s.screenHeight)

        fun clamp(scale: Float, o: Offset) = Offset(
            o.x.coerceIn(frameLeft + frameW - iw * scale, frameLeft),
            o.y.coerceIn(frameTop + frameH - ih * scale, frameTop),
        )

        fun initial(): Pair<Float, Offset> {
            val c = s.initial
            return if (c != null) {
                val sc = (frameH / ((c.bottom - c.top) * ih)).coerceIn(minScale, maxScale)
                sc to clamp(sc, Offset(frameLeft - c.left * iw * sc, frameTop - c.top * ih * sc))
            } else {
                minScale to clamp(minScale, Offset(frameLeft + (frameW - iw * minScale) / 2, frameTop + (frameH - ih * minScale) / 2))
            }
        }

        val start = remember(s, boxW, boxH) { initial() }
        var scale by remember(start) { mutableFloatStateOf(start.first) }
        var offset by remember(start) { mutableStateOf(start.second) }

        val outside = remember { Path() }
        // The thirds appear under the finger and fade away.
        var touched by remember { mutableStateOf(false) }
        val lines by animateFloatAsState(if (touched) 1f else 0f, tween(if (touched) 120 else 600), label = "lines")

        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        touched = true
                        do { val e = awaitPointerEvent() } while (e.changes.any { it.pressed })
                        touched = false
                    }
                }
                .pointerInput(start) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(minScale, maxScale)
                        val f = newScale / scale
                        val moved = Offset(
                            centroid.x - (centroid.x - offset.x) * f + pan.x,
                            centroid.y - (centroid.y - offset.y) * f + pan.y,
                        )
                        scale = newScale
                        offset = clamp(newScale, moved)
                    }
                }
                .pointerInput(start) {
                    // Double tap: back to the whole picture.
                    detectTapGestures(onDoubleTap = {
                        scale = minScale
                        offset = clamp(minScale, Offset(frameLeft + (frameW - iw * minScale) / 2, frameTop + (frameH - ih * minScale) / 2))
                    })
                },
        ) {
            drawImage(
                image,
                dstOffset = IntOffset(offset.x.roundToInt(), offset.y.roundToInt()),
                dstSize = IntSize((iw * scale).roundToInt(), (ih * scale).roundToInt()),
                filterQuality = FilterQuality.High,
            )
            // Everything outside the frame is darker; the frame has the round corners of a phone.
            val corner = CornerRadius(26.dp.toPx())
            val frame = Rect(Offset(frameLeft, frameTop), Size(frameW, frameH))
            outside.rewind()
            outside.fillType = PathFillType.EvenOdd
            outside.addRect(Rect(Offset.Zero, size))
            outside.addRoundRect(RoundRect(frame, corner))
            drawPath(outside, Backdrop.copy(alpha = 0.72f))
            // Rule-of-thirds lines while the picture moves, and the frame.
            val thin = Color.White.copy(alpha = 0.3f * lines)
            if (lines > 0f) {
                for (k in 1..2) {
                    val x = frameLeft + frameW * k / 3
                    val y = frameTop + frameH * k / 3
                    drawLine(thin, Offset(x, frameTop), Offset(x, frameTop + frameH), strokeWidth = 1.dp.toPx())
                    drawLine(thin, Offset(frameLeft, y), Offset(frameLeft + frameW, y), strokeWidth = 1.dp.toPx())
                }
            }
            drawRoundRect(Color.White, frame.topLeft, frame.size, corner, style = Stroke(width = 2.5.dp.toPx()))
        }

        // The two gestures, in short, under the title.
        Column(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(tr("Нагласи изрязването"), color = Color.White, style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GestureHint(Icons.Outlined.OpenWith, tr("Плъзни"))
                GestureHint(Icons.Outlined.ZoomIn, tr("Приближи с два пръста"))
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp).widthIn(max = 480.dp).fillMaxWidth()
                .clip(RoundedCornerShape(28.dp)).background(Panel).padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Back to how it was when the editor opened.
            Surface(
                onClick = {
                    val (sc, o) = initial()
                    scale = sc
                    offset = o
                },
                shape = RoundedCornerShape(20.dp),
                color = PanelButton,
                contentColor = Color.White,
                modifier = Modifier.size(54.dp),
            ) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = tr("Върни както беше")) }
            }
            Surface(onClick = onCancel, shape = RoundedCornerShape(20.dp), color = PanelButton, contentColor = Color.White, modifier = Modifier.weight(1f).height(54.dp)) {
                Box(contentAlignment = Alignment.Center) { Text(tr("Отказ"), style = MaterialTheme.typography.titleSmall, maxLines = 1) }
            }
            MainButton(
                tr("Готово"),
                onClick = {
                    val w = iw * scale
                    val h = ih * scale
                    onApply(
                        ImageProcessor.CropFraction(
                            ((frameLeft - offset.x) / w).coerceIn(0f, 1f),
                            ((frameTop - offset.y) / h).coerceIn(0f, 1f),
                            ((frameLeft + frameW - offset.x) / w).coerceIn(0f, 1f),
                            ((frameTop + frameH - offset.y) / h).coerceIn(0f, 1f),
                        ),
                    )
                },
                modifier = Modifier.weight(1.3f),
                busy = busy,
            )
        }
    }
}

@Composable
private fun GestureHint(icon: ImageVector, text: String) {
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(PanelButton).padding(start = 9.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = SelectedOrange, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(7.dp))
        Text(text, color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** Warm dark colours of the editor (the same by day and by night, so the picture stands out). */
private val Backdrop = Color(0xFF17120E)
private val Panel = Color(0xFF29221D)
private val PanelButton = Color(0xFF3A322C)
