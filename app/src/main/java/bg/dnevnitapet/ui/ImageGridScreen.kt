package bg.dnevnitapet.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.model.StoredImage
import bg.dnevnitapet.sources.SourceRegistry
import bg.dnevnitapet.story.StoryText
import bg.dnevnitapet.wallpaper.MyPhotos
import java.io.File

/** History (last ~30 wallpapers) or favourites, as a grid of thumbnails. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageGridScreen(vm: MainViewModel, favorites: Boolean, onBack: () -> Unit, onOpenCrop: () -> Unit) {
    val st by vm.library.collectAsStateWithLifecycle()
    val translations by vm.translations.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<StoredImage?>(null) }
    var info by remember { mutableStateOf<StoredImage?>(null) }
    val saveToGallery = rememberGallerySave(vm)
    val context = LocalContext.current

    val items = if (favorites) st.favorites else listOfNotNull(st.current) + st.history
    // A large title that shrinks into the bar while scrolling (the modern Android look).
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(if (favorites) tr("Любими") else tr("История")) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Назад")) }
                },
                scrollBehavior = bar,
                colors = TopAppBarDefaults.largeTopAppBarColors(scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        },
    ) { padding ->
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                if (favorites) {
                    EmptyState(R.drawable.ic_s_like, Tint.PINK, tr("Още нямаш любими"), tr("Докосни ♡ върху снимка, която харесваш, и тя ще се появи тук."))
                } else {
                    EmptyState(R.drawable.ic_s_history, Tint.BLUE, tr("Още няма история"), tr("Тук ще виждаш последните 30 тапета."))
                }
            }
        } else {
            // The history opens with the wallpaper of now as one wide picture; the favourites are larger.
            val now = st.current.takeIf { !favorites }
            val rest = if (now != null) st.history else items
            LazyVerticalGrid(
                columns = GridCells.Adaptive(tileWidth(if (favorites) 150.dp else 104.dp).coerceAtMost(150.dp)),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (now != null) {
                    item(key = "now", span = { GridItemSpan(maxLineSpan) }) {
                        PictureTile(
                            File(now.file),
                            StoryText.title(now.candidate, translations.entries),
                            caption = shownWhen(now),
                            aspect = 1.45f,
                            favorite = st.isFavorite(now.key),
                            badge = tr("Сега на телефона"),
                            large = true,
                        ) { selected = now }
                    }
                    if (rest.isNotEmpty()) {
                        item(key = "before", span = { GridItemSpan(maxLineSpan) }) { PartTitle(tr("Преди това"), Modifier.padding(top = 10.dp, bottom = 2.dp)) }
                    }
                }
                items(rest, key = { it.key + it.shownAt }, contentType = { "picture" }) { image ->
                    // Pictures fade in, and the others glide into place when one is removed.
                    PictureTile(
                        File(image.file),
                        StoryText.title(image.candidate, translations.entries),
                        Modifier.animateItem(),
                        caption = Format.momentShort(image.shownAt.takeIf { it > 0 } ?: image.addedAt),
                        favorite = !favorites && st.isFavorite(image.key),
                        badge = if (image.key == st.current?.key) tr("Сега") else null,
                    ) { selected = image }
                }
            }
        }
    }

    selected?.let { image ->
        val isFavorite = st.isFavorite(image.key)
        PhotoSheet(
            picture = File(image.file),
            aspect = image.width.toFloat() / image.height.coerceAtLeast(1),
            title = StoryText.title(image.candidate, translations.entries),
            subtitle = listOf(SourceRegistry.name(image.candidate.sourceId), shownWhen(image)).filter { it.isNotBlank() }.joinToString(" · "),
            actions = listOf(
                SheetAction(if (isFavorite) R.drawable.ic_s_liked else R.drawable.ic_s_like, Tint.PINK, if (isFavorite) tr("Любима") else tr("Харесай")) {
                    vm.toggleFavorite(image.key)
                    if (favorites && isFavorite) selected = null
                },
                SheetAction(R.drawable.ic_s_crop, Tint.ORANGE, tr("Нагласи"), enabled = !busy) {
                    vm.openCrop(image)
                    selected = null
                    onOpenCrop()
                },
                SheetAction(R.drawable.ic_s_save, Tint.GREEN, tr("Запази"), enabled = !MyPhotos.isMine(image.key)) { saveToGallery(image) },
                SheetAction(R.drawable.ic_s_share, Tint.BLUE, tr("Сподели")) {
                    if (!Share.share(context, image)) vm.hint(tr("Няма приложение, с което да се сподели"))
                },
                SheetAction(R.drawable.ic_s_info, Tint.PURPLE, tr("Инфо")) {
                    info = image
                    selected = null
                },
            ),
            isCurrent = image.key == st.current?.key,
            busy = busy,
            onApply = {
                vm.apply(image)
                selected = null
            },
            onDismiss = { selected = null },
        )
    }
    info?.let { image -> InfoSheet(image, onDismiss = { info = null }, onSave = { saveToGallery(image) }) }
}

/** When it was the wallpaper (or was added, if it has not been yet). */
private fun shownWhen(image: StoredImage) = Format.moment(if (image.shownAt > 0) image.shownAt else image.addedAt)
