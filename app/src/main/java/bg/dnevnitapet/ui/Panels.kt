package bg.dnevnitapet.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.model.Category
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/*
 * What all panels outside the settings share, in the same style: the big orange button and the soft
 * one beside it, the switch between two places, small questions, and the picture tile.
 */

/**
 * One line that is never cut: with a large font on a narrow phone the letters get a little smaller.
 * [among] = the labels beside it in the same row: all of them get the size the longest one needs.
 */
@Composable
internal fun FitText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    align: Alignment = Alignment.CenterStart,
    among: List<String> = listOf(text),
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier, contentAlignment = align) {
        val room = constraints.maxWidth
        val fitting = remember(among, style, room) {
            var fit = style
            // (Large fonts do not grow evenly on Android 14+, so one step is not always enough.)
            for (step in 1..4) {
                val wide = among.maxOf { measurer.measure(it, fit, softWrap = false, maxLines = 1).size.width }
                if (wide <= room || fit.fontSize.value < 7f) break
                fit = fit.copy(fontSize = fit.fontSize * (room * 0.98f / wide))
            }
            fit
        }
        Text(text, style = fitting, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/** The narrowest picture of a grid: wider with a large font, so the titles on them have room. */
@Composable
internal fun tileWidth(usual: Dp): Dp = usual * LocalDensity.current.fontScale.coerceIn(1f, 1.35f)

/**
 * Closes a sheet from its own buttons the way a swipe does: it glides down, and only then it is gone
 * ([onGone]) and the chosen thing happens. A second quick tap does nothing more.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberGlideAway(state: SheetState, onGone: () -> Unit): (then: () -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    val gone by rememberUpdatedState(onGone)
    var leaving by remember { mutableStateOf(false) }
    return { then ->
        if (!leaving) {
            leaving = true
            scope.launch { state.hide() }.invokeOnCompletion {
                gone()
                then()
            }
        }
    }
}

/** The one thing to do on a panel: wide and orange. */
@Composable
internal fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    @DrawableRes icon: Int? = null,
) {
    val press = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = SelectedOrange, contentColor = OnSelectedOrange),
        contentPadding = PaddingValues(horizontal = 12.dp),
        interactionSource = press,
        modifier = modifier.heightIn(min = 54.dp).pressScale(press, 0.97f),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onSurface)
        } else {
            if (icon != null) {
                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        }
    }
}

/** The second choice beside or under [MainButton]: soft, without an outline. [danger] = deletes something. */
@Composable
internal fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    @DrawableRes icon: Int? = null,
) {
    val press = remember { MutableInteractionSource() }
    val scheme = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (danger) scheme.error.copy(alpha = 0.12f) else scheme.surfaceContainerHighest,
            contentColor = if (danger) scheme.error else scheme.onSurface,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp),
        interactionSource = press,
        modifier = modifier.heightIn(min = 54.dp).pressScale(press, 0.97f),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
}

/** Two (or three) places side by side; the orange piece glides to the chosen one. */
@Composable
internal fun SlidingSwitch(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    track: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ink: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val at by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow), label = "switch")
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(track).padding(4.dp)) {
        val part = maxWidth / options.size
        val partPx = constraints.maxWidth.toFloat() / options.size
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier.offset { IntOffset((partPx * at).roundToInt(), 0) }
                    .width(part).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(SelectedOrange),
            )
        }
        Row {
            options.forEachIndexed { i, text ->
                val color by animateColorAsState(if (i == selected) OnSelectedOrange else ink, label = "ink")
                Box(
                    Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(16.dp))
                        .selectable(i == selected, role = Role.Tab, onClick = { onSelect(i) })
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) { FitText(text, MaterialTheme.typography.titleSmall, color = color, align = Alignment.Center, among = options) }
            }
        }
    }
}

/** The title above a part of a panel, like the groups of the settings. */
@Composable
internal fun PartTitle(text: String, modifier: Modifier = Modifier, note: String? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Rows rounded together on the outside (a group of the settings without a title). */
@Composable
internal fun Pieces(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)), content = content)

/** A filled text field without a line under it. */
@Composable
internal fun softFieldColors(container: Color = MaterialTheme.colorScheme.surfaceContainerHigh): TextFieldColors =
    TextFieldDefaults.colors(
        focusedContainerColor = container,
        unfocusedContainerColor = container,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        cursorColor = SelectedOrange,
    )

/**
 * A small question in the middle of the screen: its picture, the question, what happens, and two equal
 * buttons. [content] goes between the text and the buttons (a name to type, what is new).
 */
@Composable
internal fun AskDialog(
    @DrawableRes icon: Int,
    tint: Tint,
    title: String,
    text: String?,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismiss: String = tr("Отказ"),
    enabled: Boolean = true,
    busy: Boolean = false,
    danger: Boolean = false,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 440.dp).fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                IconTile(icon, tint, 56.dp)
                Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (text != null) {
                        Text(
                            text.keepDash(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    content?.invoke(this)
                }
                Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftButton(dismiss, onDismiss, Modifier.weight(1f), enabled = !busy)
                    if (danger) SoftButton(confirm, onConfirm, Modifier.weight(1f), enabled = enabled, danger = true)
                    else MainButton(confirm, onConfirm, Modifier.weight(1f), enabled = enabled, busy = busy)
                }
            }
        }
    }
}

/** One of several answers, chosen on a sheet (instead of a small drop-down menu). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> PickSheet(
    @DrawableRes icon: Int,
    tint: Tint,
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val glideAway = rememberGlideAway(state, onDismiss)
    SettingsSheet(icon, tint, title, onDismiss, state) {
        options.forEach { (value, label) ->
            OptionCard(label, null, value == selected, {
                onSelect(value)
                glideAway {}
            })
        }
    }
}

/** A small label on a picture ("Сега"). */
@Composable
internal fun PictureBadge(text: String, modifier: Modifier = Modifier) {
    Surface(color = SelectedOrange, contentColor = OnSelectedOrange, shape = RoundedCornerShape(10.dp), modifier = modifier) {
        Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
    }
}

/** A picture in a list: rounded, its title over a soft shade at the bottom. */
@Composable
internal fun PictureTile(
    picture: Any?,
    title: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    description: String = title,
    aspect: Float = 0.66f,
    favorite: Boolean = false,
    faded: Boolean = false,
    badge: String? = null,
    large: Boolean = false,
    onClick: () -> Unit,
) {
    val press = remember { MutableInteractionSource() }
    val context = LocalContext.current
    val request = remember(picture) { ImageRequest.Builder(context).data(picture).crossfade(true).build() }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(if (large) 26.dp else 20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = Color.White,
        interactionSource = press,
        modifier = modifier.fillMaxWidth().aspectRatio(aspect).pressScale(press, 0.97f),
    ) {
        Box {
            AsyncImage(request, contentDescription = description, contentScale = ContentScale.Crop, alpha = if (faded) 0.4f else 1f, modifier = Modifier.fillMaxSize())
            if (title.isNotBlank()) PictureTexts(title, caption, large)
            if (badge != null) PictureBadge(badge, Modifier.align(Alignment.TopStart).padding(if (large) 14.dp else 8.dp))
            if (favorite) {
                Icon(
                    Icons.Filled.Favorite, contentDescription = null, tint = Color(0xFFFF6B81),
                    modifier = Modifier.align(Alignment.TopEnd).padding(if (large) 14.dp else 8.dp).size(if (large) 24.dp else 20.dp),
                )
            }
        }
    }
}

@Composable
private fun BoxScope.PictureTexts(title: String, caption: String?, large: Boolean) {
    Column(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(PictureShade)
            .padding(start = if (large) 16.dp else 10.dp, end = if (large) 16.dp else 10.dp, top = 36.dp, bottom = if (large) 14.dp else 9.dp),
    ) {
        Text(
            title,
            style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (caption != null) {
            Text(
                caption,
                style = if (large) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val PictureShade = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.74f)))

/** The picture and the colour of a category, the same everywhere. */
internal val Category.icon: Int
    get() = when (this) {
        Category.NATURE -> R.drawable.ic_s_nature
        Category.MOUNTAINS -> R.drawable.ic_s_mountains
        Category.SEA -> R.drawable.ic_s_sea
        Category.CITIES -> R.drawable.ic_s_cities
        Category.SPACE -> R.drawable.ic_s_space
        Category.ANIMALS -> R.drawable.ic_s_animals
        Category.ARCHITECTURE -> R.drawable.ic_s_architecture
    }

internal val Category.tint: Tint
    get() = when (this) {
        Category.NATURE -> Tint.GREEN
        Category.MOUNTAINS -> Tint.INDIGO
        Category.SEA -> Tint.BLUE
        Category.CITIES -> Tint.ORANGE
        Category.SPACE -> Tint.PURPLE
        Category.ANIMALS -> Tint.TEAL
        Category.ARCHITECTURE -> Tint.PINK
    }

/** A colourful tile with a name: a topic to look through. [picture] leans out of its corner, or the [icon] does. */
@Composable
internal fun TopicTile(text: String, @DrawableRes icon: Int, tint: Tint, picture: Any?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    val context = LocalContext.current
    Surface(onClick = onClick, shape = RoundedCornerShape(22.dp), color = Color.Transparent, contentColor = Color.White, interactionSource = press, modifier = modifier.pressScale(press, 0.96f)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 84.dp).background(tint.brush)) {
            if (picture != null) {
                AsyncImage(
                    model = remember(picture) { ImageRequest.Builder(context).data(picture).size(200, 260).crossfade(true).build() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.align(Alignment.CenterEnd).offset(x = 8.dp, y = 10.dp).rotate(14f).size(56.dp, 76.dp).clip(RoundedCornerShape(12.dp)),
                )
            } else {
                Image(painterResource(icon), contentDescription = null, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 12.dp).size(38.dp))
            }
            // (Over the picture: a long word like "Архитектура" is never broken.)
            FitText(
                text,
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, shadow = Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 1f), 6f)),
                Modifier.align(Alignment.CenterStart).fillMaxWidth().padding(start = 16.dp, end = if (picture != null) 30.dp else 50.dp),
            )
        }
    }
}
