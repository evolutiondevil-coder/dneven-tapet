package bg.dnevnitapet.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.tr
import coil.compose.AsyncImage
import coil.request.ImageRequest

/** One action under the picture: a colourful tile with a short label below it. */
class SheetAction(
    @DrawableRes val icon: Int,
    val tint: Tint,
    val label: String,
    val enabled: Boolean = true,
    /** The sheet closes first, then the action happens. */
    val leaves: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * A picture opened from the search, the history, the favourites or "Моите снимки": a large preview in
 * the screen's shape, the title, a row of actions (one-word labels, never wrapped) and one big
 * "Сложи като тапет". Swipe down or tap outside to close.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhotoSheet(
    /** A file on the phone or an address. */
    picture: Any?,
    aspect: Float,
    title: String,
    subtitle: String,
    actions: List<SheetAction>,
    isCurrent: Boolean,
    busy: Boolean,
    /** Gets what closes the sheet, to call when the wallpaper is set. */
    onApply: (close: () -> Unit) -> Unit,
    onDismiss: () -> Unit,
    note: String? = null,
) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val context = LocalContext.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val glideAway = rememberGlideAway(state, onDismiss)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Box {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // The preview keeps the wallpaper's own shape and is at most half the screen tall.
                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val w = min(maxWidth, screenHeight * 0.44f * aspect)
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shadowElevation = 10.dp,
                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp).width(w).height(w / aspect),
                    ) {
                        AsyncImage(
                            model = remember(picture) { ImageRequest.Builder(context).data(picture).size(720, 1560).crossfade(true).build() },
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle.keepDash(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    val labels = actions.map { it.label }
                    actions.forEach { a -> ActionTile(a, labels, Modifier.weight(1f)) { if (a.leaves) glideAway(a.onClick) else a.onClick() } }
                }

                MainButton(
                    if (isCurrent) tr("Това е тапетът ти") else tr("Сложи като тапет"),
                    { onApply { glideAway {} } },
                    Modifier.fillMaxWidth().padding(top = 14.dp),
                    enabled = !isCurrent,
                    busy = busy,
                    icon = if (isCurrent) null else R.drawable.ic_s_where,
                )
                if (note != null) {
                    Text(
                        note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
            MessageHost(Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}

@Composable
private fun ActionTile(action: SheetAction, labels: List<String>, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = action.enabled,
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        modifier = modifier.alpha(if (action.enabled) 1f else 0.4f),
    ) {
        Column(
            Modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            IconTile(action.icon, action.tint, 50.dp)
            FitText(action.label, MaterialTheme.typography.labelMedium, Modifier.padding(horizontal = 2.dp), align = Alignment.Center, among = labels)
        }
    }
}
