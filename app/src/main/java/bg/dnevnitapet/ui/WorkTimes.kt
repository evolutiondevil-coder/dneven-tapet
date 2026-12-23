package bg.dnevnitapet.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.work.Span
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val WHEEL_ROWS = 5
private val WheelRow = 40.dp
private const val MINUTE_STEP = 5

/** To the nearest 5 minutes (the wheels go in steps of 5). */
private fun nearestStep(minutes: Int): Int = Math.floorMod((minutes + MINUTE_STEP / 2) / MINUTE_STEP * MINUTE_STEP, 24 * 60)

/**
 * Start and end of a shift on two pairs of wheels, both in sight at once. The wheels never move on
 * by themselves and nothing is kept until "Запази" is tapped.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeRangeDialog(
    title: String,
    note: String?,
    initial: Span,
    suggestions: List<Pair<String, Span>>,
    onDismiss: () -> Unit,
    onDone: (Span) -> Unit,
) {
    var from by remember { mutableIntStateOf(nearestStep(initial.from)) }
    var to by remember { mutableIntStateOf(nearestStep(initial.to)) }
    val span = Span(from, to)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(horizontal = 16.dp).widthIn(max = 460.dp).fillMaxWidth(),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                if (note != null) {
                    Text(
                        note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TimeWheels(tr("Начало"), from, { from = it }, Modifier.weight(1f))
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 24.dp).size(20.dp),
                    )
                    TimeWheels(tr("Край"), to, { to = it }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                // How long the day is, at a glance.
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SelectedOrange.copy(alpha = 0.14f),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = SelectedOrange, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        val length = WorkText.length(span.minutes) + if (span.overnight) " · " + tr("до следващия ден") else ""
                        AnimatedContent(
                            targetState = length,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "length",
                        ) { Text(it, style = MaterialTheme.typography.titleSmall) }
                    }
                }
                if (suggestions.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        suggestions.forEach { (label, s) ->
                            ChoiceChip(
                                selected = s.from == from && s.to == to,
                                onClick = {
                                    from = nearestStep(s.from)
                                    to = nearestStep(s.to)
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text(tr("Отказ")) }
                    Button(
                        onClick = { onDone(span) },
                        colors = ButtonDefaults.buttonColors(containerColor = SelectedOrange, contentColor = OnSelectedOrange),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text(tr("Запази")) }
                }
            }
        }
    }
}

/** One time of the day on wheels (when the wallpaper changes); nothing is kept until "Запази". */
@Composable
fun TimeDialog(title: String, initial: Int, onDismiss: () -> Unit, onDone: (Int) -> Unit) {
    // A time set before to the minute (07:32) stays exact; otherwise the wheel goes in steps of 5.
    val step = if (initial % MINUTE_STEP == 0) MINUTE_STEP else 1
    var minutes by remember { mutableIntStateOf(initial) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(14.dp))
                TimeWheels(null, minutes, { minutes = it }, step = step)
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text(tr("Отказ")) }
                    Button(
                        onClick = { onDone(minutes) },
                        colors = ButtonDefaults.buttonColors(containerColor = SelectedOrange, contentColor = OnSelectedOrange),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text(tr("Запази")) }
                }
            }
        }
    }
}

/** "Начало" and its hour and minute wheels, with the chosen row lit up across both. */
@Composable
private fun TimeWheels(title: String?, minutes: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, step: Int = MINUTE_STEP) {
    val latest by rememberUpdatedState(minutes)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
        }
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.width(124.dp).height(WheelRow)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SelectedOrange.copy(alpha = 0.18f)),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Wheel(
                    count = 24,
                    value = minutes / 60,
                    onValue = { h -> onChange(h * 60 + latest % 60) },
                    text = { "%02d".format(it) },
                    description = if (title == null) tr("Час") else tr("{0} – час", title),
                )
                Text(":", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Wheel(
                    count = 60 / step,
                    value = minutes % 60 / step,
                    onValue = { m -> onChange(latest / 60 * 60 + m * step) },
                    text = { "%02d".format(it * step) },
                    description = if (title == null) tr("Минути") else tr("{0} – минути", title),
                )
            }
        }
    }
}

/**
 * A wheel of numbers that goes round and round: turn it with a finger (it stops on a number) or tap
 * a number. A gentle tick at each number.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Wheel(count: Int, value: Int, onValue: (Int) -> Unit, text: (Int) -> String, description: String) {
    val middle = remember(count) { count * 200 }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = middle + value - WHEEL_ROWS / 2)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val report by rememberUpdatedState(onValue)
    val current by rememberUpdatedState(value)
    // True while the wheel turns to a value set from outside (a suggestion): it reports nothing then.
    var turning by remember { mutableStateOf(false) }
    // The row in the middle of the wheel.
    val centre by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - mid) }?.index
                ?: (state.firstVisibleItemIndex + WHEEL_ROWS / 2)
        }
    }
    LaunchedEffect(state, count) {
        snapshotFlow { Math.floorMod(centre, count) }.collect { v ->
            if (!turning && v != current) {
                report(v)
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }
    LaunchedEffect(value) {
        val now = Math.floorMod(centre, count)
        if (now != value && !state.isScrollInProgress) {
            var delta = Math.floorMod(value - now, count)
            if (delta > count / 2) delta -= count
            turning = true
            try {
                state.animateScrollToItem(centre + delta - WHEEL_ROWS / 2)
            } finally {
                turning = false
            }
        }
    }
    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(56.dp).height(WheelRow * WHEEL_ROWS).semantics {
            contentDescription = description
            stateDescription = text(value)
        },
    ) {
        items(count * 400) { i ->
            Box(
                Modifier.fillMaxWidth().height(WheelRow)
                    .graphicsLayer {
                        // A drum: the numbers fade, shrink and tilt away from the middle.
                        val info = state.layoutInfo
                        val item = info.visibleItemsInfo.firstOrNull { it.index == i } ?: return@graphicsLayer
                        val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                        val d = (item.offset + item.size / 2f - mid) / item.size
                        val far = abs(d)
                        alpha = (1f - far * 0.34f).coerceIn(0.15f, 1f)
                        val s = 1f - (far * 0.1f).coerceAtMost(0.25f)
                        scaleX = s
                        scaleY = s
                        rotationX = (-d * 20f).coerceIn(-55f, 55f)
                        cameraDistance = 12f * density
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        scope.launch { state.animateScrollToItem(i - WHEEL_ROWS / 2) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text(Math.floorMod(i, count)),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
