package bg.dnevnitapet.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.model.PhotoMode
import bg.dnevnitapet.model.StoredImage
import bg.dnevnitapet.wallpaper.MyPhotos
import java.io.File

/**
 * "Моите снимки": photos picked from the phone's gallery. The app keeps its own copies (the
 * originals are not touched) and can rotate them instead of, or together with, internet pictures.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyPhotosScreen(vm: MainViewModel, onBack: () -> Unit, onOpenCrop: () -> Unit) {
    val st by vm.library.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val importing by vm.importing.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<StoredImage?>(null) }
    val context = LocalContext.current

    val pickPhotos = rememberPhotoPicker(vm)
    val room = MyPhotos.MAX_PHOTOS - st.myPhotos.size
    val bytes by produceState(0L, st.myPhotos.size) { value = vm.myPhotosBytes() }

    // A large title that shrinks into the bar while scrolling (the modern Android look).
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(tr("Моите снимки")) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Назад")) } },
                scrollBehavior = bar,
                colors = TopAppBarDefaults.largeTopAppBarColors(scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        },
        floatingActionButton = {
            // (Without photos yet the button stands under the text in the middle instead.)
            if (importing == null && room > 0 && st.myPhotos.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = pickPhotos,
                    shape = RoundedCornerShape(22.dp),
                    containerColor = SelectedOrange,
                    contentColor = OnSelectedOrange,
                    icon = { Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null) },
                    text = { Text(tr("Добави снимки")) },
                )
            }
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 96.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                // The button below is there already; the card only opens the picker when there are no photos.
                PhotoModeCard(settings.photoMode, hasPhotos = st.myPhotos.isNotEmpty(), onSelect = vm::setPhotoMode, onAddPhotos = pickPhotos, showAddButton = false)
            }
            if (st.myPhotos.isNotEmpty() || importing != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    StorageCard(st.myPhotos.size, bytes, importing, Modifier.padding(top = 8.dp))
                }
            }
            if (st.myPhotos.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    AlbumsSection(vm, st, settings, Modifier.padding(top = 4.dp))
                }
                item(span = { GridItemSpan(maxLineSpan) }) { PartTitle(tr("Всички снимки"), Modifier.padding(top = 8.dp, bottom = 2.dp)) }
            } else if (importing == null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(
                        R.drawable.ic_s_my_photos, Tint.PINK,
                        tr("Още нямаш добавени снимки"),
                        tr("Добави снимки от галерията и те ще се сменят като тапет."),
                        action = tr("Добави снимки") to pickPhotos,
                    )
                }
            }
            items(st.myPhotos, key = { it.key }, contentType = { "picture" }) { photo ->
                val blocked = photo.key in st.blocked
                Box(Modifier.animateItem()) {
                    // (No title over it: these are your own photos, called IMG_1234.)
                    PictureTile(
                        File(photo.file),
                        title = "",
                        description = photo.candidate.description.ifBlank { photo.candidate.title },
                        faded = blocked,
                        badge = when {
                            blocked -> tr("Скрита")
                            photo.key == st.current?.key -> tr("Сега")
                            else -> null
                        },
                    ) { selected = photo }
                }
            }
        }
    }

    selected?.let { photo ->
        val blocked = photo.key in st.blocked
        PhotoSheet(
            picture = File(photo.file),
            aspect = photo.width.toFloat() / photo.height.coerceAtLeast(1),
            title = photo.candidate.description.ifBlank { photo.candidate.title },
            subtitle = if (blocked) tr("Скрита – не се показва в редуването") else "",
            actions = listOfNotNull(
                SheetAction(R.drawable.ic_s_crop, Tint.ORANGE, tr("Нагласи"), leaves = true) {
                    vm.openCrop(photo)
                    onOpenCrop()
                },
                if (blocked) {
                    SheetAction(R.drawable.ic_s_show, Tint.GREEN, tr("Покажи"), leaves = true) { vm.unblock(photo.key) }
                } else {
                    null
                },
                SheetAction(R.drawable.ic_s_share, Tint.BLUE, tr("Сподели")) {
                    if (!Share.share(context, photo)) vm.hint(tr("Няма приложение, с което да се сподели"))
                },
                SheetAction(R.drawable.ic_s_delete, Tint.PINK, tr("Махни"), leaves = true) { vm.removeMine(photo.key) },
            ),
            isCurrent = photo.key == st.current?.key,
            busy = busy,
            onApply = { close ->
                vm.applyMine(photo.key)
                close()
            },
            onDismiss = { selected = null },
        )
    }
}

/** How many photos there are and how much room is left; while photos are added – how far it is. */
@Composable
private fun StorageCard(count: Int, bytes: Long, importing: Pair<Int, Int>?, modifier: Modifier = Modifier) {
    val part by animateFloatAsState(
        if (importing != null) importing.first.toFloat() / importing.second.coerceAtLeast(1) else count.toFloat() / MyPhotos.MAX_PHOTOS,
        tween(500, easing = Emphasized),
        label = "part",
    )
    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(R.drawable.ic_s_memory, Tint.TEAL)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        when {
                            importing != null -> tr("Добавям снимки… {0} от {1}", importing.first, importing.second)
                            count == 1 -> tr("1 снимка")
                            else -> tr("{0} снимки", count)
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        listOfNotNull(
                            tr("Място за още {0}", MyPhotos.MAX_PHOTOS - count),
                            Format.megabytes(bytes).takeIf { bytes > 0 },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                Box(Modifier.fillMaxWidth(part.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(SelectedOrange))
            }
            Text(
                tr("Приложението пази свои копия. Снимките в галерията ти не се променят и не се трият."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Opens the system photo picker (no storage permission needed; the app copies what is picked). */
@Composable
fun rememberPhotoPicker(vm: MainViewModel): () -> Unit {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)) { uris ->
        vm.addMyPhotos(uris)
    }
    return remember(picker) { { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
}

/**
 * Choice of where the wallpapers come from; used here and in the settings. Choosing own photos
 * while there are none opens the phone's photo picker right away.
 */
@Composable
fun PhotoModeCard(
    mode: PhotoMode,
    hasPhotos: Boolean,
    onSelect: (PhotoMode) -> Unit,
    onAddPhotos: () -> Unit,
    showAddButton: Boolean = true,
    showTitle: Boolean = true,
    importing: Pair<Int, Int>? = null,
) {
    val choose: (PhotoMode) -> Unit = { m ->
        onSelect(m)
        if (m != PhotoMode.ONLINE && !hasPhotos && importing == null) onAddPhotos()
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showTitle) {
            Text(
                tr("Какви снимки да се въртят"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp),
            )
        }
        OptionCard(
            tr("Снимки от интернет"), "Bing, Spotlight, Wikimedia, NASA…", mode == PhotoMode.ONLINE, { choose(PhotoMode.ONLINE) },
            leading = { IconTile(R.drawable.ic_s_language, Tint.BLUE) },
        )
        OptionCard(
            tr("Моите снимки от телефона"), tr("Само снимките, добавени тук – в разбъркан ред"), mode == PhotoMode.MINE, { choose(PhotoMode.MINE) },
            leading = { IconTile(R.drawable.ic_s_my_photos, Tint.PINK) },
        )
        OptionCard(
            tr("Смесено"), tr("Редуват се: една твоя, една от интернет"), mode == PhotoMode.MIXED, { choose(PhotoMode.MIXED) },
            leading = { IconTile(R.drawable.ic_s_mixed, Tint.PURPLE) },
        )
        if (importing != null) {
            Text(
                tr("Добавям снимки… {0} от {1}", importing.first, importing.second),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            )
        } else if (mode != PhotoMode.ONLINE && showAddButton) {
            MainButton(if (hasPhotos) tr("Добави още снимки") else tr("Избери снимки от телефона"), onAddPhotos, Modifier.fillMaxWidth(), icon = R.drawable.ic_s_my_photos)
        }
        if (mode != PhotoMode.ONLINE && !hasPhotos && importing == null) {
            Text(
                tr("Добави поне една снимка, иначе няма какво да се върти."),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}
