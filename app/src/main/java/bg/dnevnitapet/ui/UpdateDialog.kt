package bg.dnevnitapet.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.AppLanguage
import bg.dnevnitapet.i18n.I18n
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.update.ReleaseInfo
import bg.dnevnitapet.update.ReleaseNotes

/**
 * "Има нова версия": shown every time the app starts while a newer version waits on GitHub.
 * "Обнови" downloads it and opens the phone's installer; "По-късно" asks again next time.
 */
@Composable
fun UpdateDialog(release: ReleaseInfo, downloading: Boolean, onUpdate: () -> Unit, onLater: () -> Unit) {
    // The notes on GitHub are in Bulgarian.
    val news = remember(release) { if (I18n.language == AppLanguage.BG) ReleaseNotes.current(release.notes).take(4) else emptyList() }
    AskDialog(
        icon = R.drawable.ic_s_update,
        tint = Tint.ORANGE,
        title = tr("Нова версия {0}", release.version),
        text = tr("Настройките, историята и любимите се запазват."),
        confirm = if (downloading) tr("Изтеглям…") else tr("Обнови"),
        dismiss = tr("По-късно"),
        busy = downloading,
        onConfirm = onUpdate,
        onDismiss = onLater,
    ) {
        if (news.isNotEmpty()) {
            Pieces {
                news.forEachIndexed { i, item ->
                    Segment(first = i == 0, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall)
                            if (item.text.isNotBlank()) {
                                Text(item.text.keepDash().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
