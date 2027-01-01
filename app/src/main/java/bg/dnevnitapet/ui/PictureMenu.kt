package bg.dnevnitapet.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.model.StoredImage
import bg.dnevnitapet.sources.SourceRegistry
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import kotlinx.coroutines.launch

/** What can be done with the picture on the main screen, behind "⋯". */
internal enum class PictureChoice { INFO, CROP, SAVE, SHARE, HIDE }

/** "⋯": the picture's own sheet. It slides away first and then does what was chosen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PictureMenu(
    image: StoredImage,
    title: String,
    mine: Boolean,
    busy: Boolean,
    footer: String,
    onDismiss: () -> Unit,
    onChoice: (PictureChoice) -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    fun choose(c: PictureChoice) {
        scope.launch { state.hide() }.invokeOnCompletion {
            onDismiss()
            onChoice(c)
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = remember(image.file) { ImageRequest.Builder(context).data(File(image.file)).size(200, 260).build() },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp, 72.dp).clip(RoundedCornerShape(16.dp)),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (mine) tr("Твоя снимка") else SourceRegistry.name(image.candidate.sourceId),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Pieces {
                LinkRow(R.drawable.ic_s_info, Tint.PURPLE, tr("Информация за снимката"), "", first = true) { choose(PictureChoice.INFO) }
                LinkRow(R.drawable.ic_s_crop, Tint.ORANGE, tr("Нагласи изрязването"), "", enabled = !busy) { choose(PictureChoice.CROP) }
                if (!mine) LinkRow(R.drawable.ic_s_save, Tint.GREEN, tr("Запази в галерията"), "") { choose(PictureChoice.SAVE) }
                LinkRow(R.drawable.ic_s_share, Tint.BLUE, tr("Сподели"), "") { choose(PictureChoice.SHARE) }
                LinkRow(R.drawable.ic_s_hide, Tint.GRAY, tr("Не показвай повече"), "", enabled = !busy) { choose(PictureChoice.HIDE) }
            }
            Text(
                footer.keepDash(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            )
        }
    }
}
