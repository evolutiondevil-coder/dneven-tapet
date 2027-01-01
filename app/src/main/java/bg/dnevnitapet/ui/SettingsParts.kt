package bg.dnevnitapet.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * The building blocks of the settings: colourful icon tiles, rows that are separate soft pieces of
 * one group, cards to choose from, and the sheet that opens behind a row.
 */

/** The colours of the icon tiles, from the light corner to the deep one. */
enum class Tint(light: Long, deep: Long) {
    BLUE(0xFF5BA8FF, 0xFF2F6BEB),
    INDIGO(0xFF8290FF, 0xFF4755DB),
    PURPLE(0xFFB48CFF, 0xFF7A4DEB),
    TEAL(0xFF2FCDB6, 0xFF0C9385),
    ORANGE(0xFFFFAE3B, 0xFFF47A00),
    PINK(0xFFFF7F96, 0xFFE0385D),
    GREEN(0xFF54CB78, 0xFF1D9C50),
    GRAY(0xFF99A2B1, 0xFF636D7E);

    val brush = Brush.linearGradient(listOf(Color(light), Color(deep)))
}

/** A white two-tone icon on a colourful rounded tile. */
@Composable
fun IconTile(@DrawableRes icon: Int, tint: Tint, size: Dp = 42.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.34f)).background(tint.brush), contentAlignment = Alignment.Center) {
        Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(size * 0.6f))
    }
}

/** A titled group: its rows are separate pieces with thin gaps, rounded together on the outside. */
@Composable
internal fun SettingsGroup(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 6.dp),
        )
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)), content = content)
    }
}

/** One piece of a group. Its corners round more while it is pressed ([press]). */
@Composable
internal fun Segment(
    first: Boolean = false,
    press: InteractionSource? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    val down = press?.collectIsPressedAsState()?.value == true
    val corner by animateDpAsState(if (down) 24.dp else 7.dp, spring(stiffness = Spring.StiffnessMediumLow), label = "corner")
    // The gap belongs to the piece (not to the group), so a hidden piece leaves no gap behind.
    Surface(
        shape = RoundedCornerShape(corner),
        color = color,
        modifier = Modifier.fillMaxWidth().padding(top = if (first) 0.dp else 3.dp),
    ) { Column(content = content) }
}

/** A line never starts with a dash: it stays with the word before it. */
internal fun String.keepDash() = replace(" – ", "\u00A0– ")

@Composable
private fun RowTexts(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (subtitle.isNotBlank()) {
            Text(
                subtitle.keepDash(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A row that opens its details. */
@Composable
internal fun LinkRow(
    @DrawableRes icon: Int,
    tint: Tint,
    title: String,
    subtitle: String,
    first: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val press = remember { MutableInteractionSource() }
    Segment(first, press) {
        Row(
            Modifier.fillMaxWidth().clickable(press, LocalIndication.current, enabled = enabled, onClick = onClick).alpha(if (enabled) 1f else 0.45f)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(icon, tint)
            Spacer(Modifier.width(14.dp))
            RowTexts(title, subtitle, Modifier.weight(1f))
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

/** A row with a switch (the whole row toggles it); [details] unfold under it while it is on. */
@Composable
internal fun ToggleRow(
    @DrawableRes icon: Int,
    tint: Tint,
    title: String,
    subtitle: String,
    checked: Boolean,
    first: Boolean = false,
    note: String? = null,
    enabled: Boolean = true,
    details: (@Composable ColumnScope.() -> Unit)? = null,
    onChange: (Boolean) -> Unit,
) {
    val press = remember { MutableInteractionSource() }
    Segment(first, press) {
        Row(
            Modifier.fillMaxWidth()
                .toggleable(checked, press, LocalIndication.current, enabled = enabled, role = Role.Switch, onValueChange = onChange)
                .alpha(if (enabled) 1f else 0.45f)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(icon, tint)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                RowTexts(title, subtitle)
                // "По избор …": options that use a bit more battery or need a permission.
                if (note != null) OptionalNote(note, Modifier.padding(top = 7.dp))
            }
            Spacer(Modifier.width(10.dp))
            AppSwitch(checked, onCheckedChange = null)
        }
        if (details != null) Reveal(checked, details)
    }
}

/** Choices that belong to the row above (e.g. the panorama's width). */
@Composable
internal fun ChipLine(content: @Composable () -> Unit) {
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(
        Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

/** Small orange label under an optional setting ("По избор · малко повече батерия"). */
@Composable
internal fun OptionalNote(text: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(50), color = SelectedOrange.copy(alpha = 0.16f), modifier = modifier) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSystemInDarkTheme()) Color(0xFFFFB74D) else Color(0xFF8A4B00),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

/** One of the big squares at the top of the settings: what is used most, with its value now. */
@Composable
internal fun BentoTile(
    @DrawableRes icon: Int,
    tint: Tint,
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    corner: @Composable () -> Unit = {},
    onClick: () -> Unit,
) {
    val press = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        interactionSource = press,
        modifier = modifier.pressScale(press, 0.96f),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconTile(icon, tint, 46.dp)
                corner()
            }
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 14.dp))
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/**
 * One of a few answers: a whole card instead of a small round button. The chosen one is outlined in
 * orange with a ✓; [under] stands below the texts, and its [details] (e.g. the time) unfold inside it.
 */
@Composable
fun OptionCard(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    under: (@Composable () -> Unit)? = null,
    details: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (selected) SelectedOrange.copy(alpha = 0.13f) else scheme.surfaceContainerHigh, tween(260, easing = Emphasized), label = "fill")
    val edge by animateColorAsState(if (selected) SelectedOrange else Color.Transparent, tween(260, easing = Emphasized), label = "edge")
    Surface(shape = RoundedCornerShape(22.dp), color = fill, border = BorderStroke(2.dp, edge), modifier = modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier.fillMaxWidth().selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leading != null) {
                    leading()
                    Spacer(Modifier.width(14.dp))
                }
                Column(Modifier.weight(1f)) {
                    RowTexts(title, subtitle.orEmpty())
                    under?.invoke()
                }
                Spacer(Modifier.width(10.dp))
                CheckMark(selected)
            }
            if (details != null) Reveal(selected, details)
        }
    }
}

/** An empty ring, or an orange circle whose ✓ pops in. */
@Composable
internal fun CheckMark(selected: Boolean) {
    val scale by animateFloatAsState(
        if (selected) 1f else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "check",
    )
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(22.dp).border(2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), CircleShape))
        Box(
            Modifier.size(24.dp).graphicsLayer {
                scaleX = scale
                scaleY = scale
            }.clip(CircleShape).background(SelectedOrange),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Check, contentDescription = null, tint = OnSelectedOrange, modifier = Modifier.size(17.dp)) }
    }
}

/** Something that works (green) or needs one more step (orange, with its button). */
@Composable
internal fun StatusCard(ok: Boolean, title: String, text: String, action: Pair<String, () -> Unit>?, modifier: Modifier = Modifier) {
    val color = if (ok) Color(0xFF2FA862) else SelectedOrange
    Surface(shape = RoundedCornerShape(20.dp), color = color.copy(alpha = 0.13f), modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                    Icon(
                        if (ok) Icons.Rounded.Check else Icons.Rounded.PriorityHigh,
                        contentDescription = null,
                        tint = if (ok) Color.White else OnSelectedOrange,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                RowTexts(title, text, Modifier.weight(1f))
            }
            if (action != null) {
                Button(
                    onClick = action.second,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SelectedOrange, contentColor = OnSelectedOrange),
                    modifier = Modifier.align(Alignment.End).padding(top = 8.dp),
                ) { Text(action.first) }
            }
        }
    }
}

@Composable
internal fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 4.dp),
    )
}

/** The details behind a row, as a sheet from the bottom, headed by the row's own icon. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsSheet(
    @DrawableRes icon: Int,
    tint: Tint,
    title: String,
    onDismiss: () -> Unit,
    state: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Box {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(icon, tint, 48.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(title, style = MaterialTheme.typography.titleLarge)
                }
                content()
            }
            // Messages of the buttons in the sheet show on it (behind it they would not be seen).
            MessageHost(Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}
