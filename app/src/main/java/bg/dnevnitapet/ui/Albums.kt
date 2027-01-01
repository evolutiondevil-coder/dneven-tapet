package bg.dnevnitapet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.model.Album
import bg.dnevnitapet.model.LibraryState
import bg.dnevnitapet.model.PhotoMode
import bg.dnevnitapet.model.Settings
import bg.dnevnitapet.model.WallpaperTarget
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File

/**
 * "Албуми" (optional): own photos in albums; the home and the lock screen can each take their
 * own album. Off until switched on; with it off all own photos take turns as before.
 */
@Composable
fun AlbumsSection(vm: MainViewModel, st: LibraryState, s: Settings, modifier: Modifier = Modifier) {
    var openAlbum by remember { mutableStateOf<String?>(null) }
    var naming by remember { mutableStateOf(false) }
    // Which screen an album is being chosen for (true = the lock screen).
    var choosing by remember { mutableStateOf<Boolean?>(null) }
    fun nameOf(id: String) = st.albums.firstOrNull { it.id == id }?.name ?: tr("Всички мои снимки")
    Pieces(modifier) {
        ToggleRow(
            R.drawable.ic_s_album, Tint.BLUE,
            tr("Албуми"),
            tr("Отделни снимки за началния и за заключения екран"),
            checked = s.albumsOn,
            first = true,
            note = tr("По избор"),
            onChange = vm::setAlbumsOn,
        )
        Reveal(s.albumsOn) {
            Segment {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(st.albums, key = { it.id }) { a ->
                        AlbumTile(
                            album = a,
                            cover = st.myPhotos.firstOrNull { it.key in a.keys }?.file,
                            badge = when {
                                a.id == s.homeAlbum && a.id == s.lockAlbum -> tr("И двата")
                                a.id == s.homeAlbum -> tr("Начален")
                                a.id == s.lockAlbum -> tr("Заключен")
                                else -> null
                            },
                        ) { openAlbum = a.id }
                    }
                    item { NewAlbumTile { naming = true } }
                }
                if (st.albums.isEmpty()) Hint(tr("Направи първия си албум с „Нов албум“."), Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp))
            }
            if (st.albums.isNotEmpty()) {
                LinkRow(R.drawable.ic_s_home, Tint.ORANGE, tr("Начален екран"), nameOf(s.homeAlbum)) { choosing = false }
                LinkRow(R.drawable.ic_s_lock, Tint.INDIGO, tr("Заключен екран"), nameOf(s.lockAlbum)) { choosing = true }
                val hint = when {
                    s.photoMode == PhotoMode.ONLINE -> tr("Албумите важат, когато се въртят твоите снимки („Моите снимки“ или „Смесено“ отгоре).")
                    s.lockAlbum.isNotBlank() && s.target != WallpaperTarget.BOTH ->
                        tr("За албум на заключения екран избери „И двата“ в Настройки → Къде да се слага.")
                    else -> null
                }
                if (hint != null) Segment { Hint(hint, Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) }
            }
        }
    }

    choosing?.let { lock ->
        PickSheet(
            if (lock) R.drawable.ic_s_lock else R.drawable.ic_s_home,
            if (lock) Tint.INDIGO else Tint.ORANGE,
            if (lock) tr("Заключен екран") else tr("Начален екран"),
            listOf("" to tr("Всички мои снимки")) + st.albums.map { it.id to it.name },
            selected = (if (lock) s.lockAlbum else s.homeAlbum).takeIf { id -> st.albums.any { it.id == id } }.orEmpty(),
            onDismiss = { choosing = null },
        ) { vm.setScreenAlbum(lock = lock, it) }
    }
    if (naming) {
        NameDialog(title = tr("Нов албум"), initial = "", onDismiss = { naming = false }) { name ->
            naming = false
            vm.createAlbum(name) { openAlbum = it }
        }
    }
    openAlbum?.let { id ->
        val album = st.albums.firstOrNull { it.id == id }
        if (album != null) AlbumSheet(vm, album, st, onDismiss = { openAlbum = null })
    }
}

@Composable
private fun AlbumTile(album: Album, cover: String?, badge: String?, onClick: () -> Unit) {
    Column(Modifier.width(120.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            if (cover != null) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current).data(File(cover)).size(300, 300).crossfade(true).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.align(Alignment.Center)) { IconTile(R.drawable.ic_s_album, Tint.GRAY, 46.dp) }
            }
            if (badge != null) PictureBadge(badge, Modifier.align(Alignment.TopStart).padding(8.dp))
        }
        Text(album.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp, start = 4.dp))
        Text(
            "${album.keys.size} ${if (album.keys.size == 1) tr("снимка") else tr("снимки")}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
        )
    }
}

@Composable
private fun NewAlbumTile(onClick: () -> Unit) {
    Column(Modifier.width(120.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(SelectedOrange), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = OnSelectedOrange, modifier = Modifier.size(28.dp))
            }
        }
        Text(tr("Нов албум"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 7.dp, start = 4.dp))
    }
}

/** An album: tap photos to put them in or take them out; rename or delete it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlbumSheet(vm: MainViewModel, album: Album, st: LibraryState, onDismiss: () -> Unit) {
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val glideAway = rememberGlideAway(sheetState, onDismiss)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(R.drawable.ic_s_album, Tint.BLUE, 48.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(album.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        tr("Докосни снимка, за да я добавиш или махнеш"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { renaming = true }) { Icon(Icons.Outlined.Edit, contentDescription = tr("Преименувай")) }
                IconButton(onClick = { deleting = true }) {
                    Icon(Icons.Outlined.Delete, contentDescription = tr("Изтрий албума"), tint = MaterialTheme.colorScheme.error)
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(96.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = false).padding(top = 14.dp).clip(RoundedCornerShape(18.dp)),
            ) {
                items(st.myPhotos, key = { it.key }) { photo ->
                    val inside = photo.key in album.keys
                    Box(
                        Modifier.aspectRatio(photo.width.toFloat() / photo.height.coerceAtLeast(1)).clip(RoundedCornerShape(18.dp))
                            .clickable { vm.toggleInAlbum(album.id, photo.key) },
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current).data(File(photo.file)).size(280, 600).crossfade(true).build(),
                            contentDescription = photo.candidate.description.ifBlank { photo.candidate.title },
                            contentScale = ContentScale.Crop,
                            alpha = if (inside) 1f else 0.55f,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp).clip(CircleShape)
                                .background(if (inside) SelectedOrange else Color.Black.copy(alpha = 0.35f))
                                .border(2.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (inside) Icon(Icons.Filled.Check, contentDescription = tr("В албума"), tint = OnSelectedOrange, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            MainButton(tr("Готово"), { glideAway {} }, Modifier.fillMaxWidth().padding(vertical = 14.dp))
        }
    }
    if (renaming) {
        NameDialog(title = tr("Име на албума"), initial = album.name, onDismiss = { renaming = false }) {
            renaming = false
            vm.renameAlbum(album.id, it)
        }
    }
    if (deleting) {
        AskDialog(
            R.drawable.ic_s_delete, Tint.PINK,
            title = tr("Да изтрия ли „{0}“?", album.name),
            text = tr("Снимките остават в „Моите снимки“ – трие се само албумът."),
            confirm = tr("Изтрий"),
            danger = true,
            onConfirm = {
                deleting = false
                glideAway { vm.deleteAlbum(album.id) }
            },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AskDialog(
        R.drawable.ic_s_album, Tint.BLUE,
        title = title,
        text = null,
        confirm = tr("Готово"),
        enabled = name.isNotBlank(),
        onConfirm = { onDone(name) },
        onDismiss = onDismiss,
    ) {
        TextField(
            value = name,
            onValueChange = { name = it.take(30) },
            placeholder = { Text(tr("напр. Пътувания")) },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            colors = softFieldColors(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onDone(name) }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
