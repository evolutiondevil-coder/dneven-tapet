package bg.dnevnitapet.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import bg.dnevnitapet.Graph
import bg.dnevnitapet.R
import bg.dnevnitapet.archive.Thumbs
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.model.StoredImage
import bg.dnevnitapet.sources.SourceRegistry
import bg.dnevnitapet.story.MapTiles
import bg.dnevnitapet.story.StoryText
import bg.dnevnitapet.wallpaper.MyPhotos
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import java.net.URLEncoder

private sealed class Translation {
    data object Off : Translation()
    data object Working : Translation()
    data class Done(val story: StoryText.Story) : Translation()
    /** No language pack yet and no Wi-Fi. */
    data object NeedsWifi : Translation()
}

/**
 * "Историята на снимката": the picture with its title and place, the story in Bulgarian (translated on
 * the phone, the original one tap away), a small map, links, and who made it. [onSave] null = the
 * picture is not on the phone, so there is nothing to save yet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoSheet(image: StoredImage, onDismiss: () -> Unit, onSave: (() -> Unit)?) {
    val context = LocalContext.current
    val graph = remember { Graph.get(context) }
    val c = image.candidate
    val mine = c.sourceId == MyPhotos.SOURCE_ID
    val original = remember(c.key) { StoryText.original(c) }
    var retry by remember { mutableIntStateOf(0) }
    var anyNetwork by remember { mutableStateOf(false) }
    val translation by produceState<Translation>(Translation.Working, c.key, retry) {
        value = Translation.Working
        if (!StoryText.translatable(c) || !graph.settings.value.translateStories) {
            value = Translation.Off
            return@produceState
        }
        // Already translated before: at once.
        graph.stories.story(c)?.let {
            value = Translation.Done(it)
            return@produceState
        }
        value = if (graph.stories.prepare(anyNetwork)) {
            graph.stories.story(c)?.let { Translation.Done(it) } ?: Translation.Off
        } else {
            Translation.NeedsWifi
        }
    }
    var showOriginal by remember { mutableStateOf(false) }
    val story = (translation as? Translation.Done)?.story?.takeIf { !showOriginal } ?: original
    val place = original.location
    val map by produceState<Pair<Bitmap, MapTiles.View>?>(null, place) {
        if (place.isBlank() || mine) return@produceState
        val at = graph.places.locate(place) ?: return@produceState
        value = graph.places.map(at.first, at.second, MAP_W, MAP_H)
    }

    // The picture itself: the file on the phone, or a small one from its source.
    val picture = remember(image.file, c.key) { File(image.file).takeIf { image.file.isNotBlank() && it.exists() } ?: Thumbs.url(c, 960) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Box {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StoryHeader(picture, story.title, story.location, if (mine) tr("Твоя снимка") else tr("Историята на снимката"))
                if (story.description.isNotBlank()) {
                    Text(story.description.keepDash(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 6.dp))
                }
                TranslationLine(
                    translation,
                    showOriginal,
                    onToggle = { showOriginal = !showOriginal },
                    onDownloadNow = {
                        anyNetwork = true
                        retry++
                    },
                )

                Pieces {
                    var first = true
                    fun isFirst() = first.also { first = false }
                    if (!mine && place.isNotBlank()) {
                        map?.let { (bitmap, view) -> Segment(isFirst()) { MapPreview(bitmap, view) { openMap(context, place) } } }
                        LinkRow(R.drawable.ic_s_place, Tint.ORANGE, tr("Покажи на картата"), story.location.ifBlank { place }, isFirst()) { openMap(context, place) }
                    }
                    if (!mine) {
                        LinkRow(R.drawable.ic_s_story, Tint.BLUE, tr("Прочети в Уикипедия"), tr("Търси мястото и историята му"), isFirst()) {
                            val q = URLEncoder.encode(StoryText.wikipediaQuery(story), "UTF-8")
                            open(context, "https://bg.wikipedia.org/w/index.php?search=$q")
                        }
                    }
                    if (c.infoUrl.isNotBlank()) {
                        LinkRow(R.drawable.ic_s_browser, Tint.PURPLE, tr("Научи повече"), tr("Отваря страницата на снимката"), isFirst()) { open(context, c.infoUrl) }
                    }
                    if (!mine && onSave != null) {
                        LinkRow(R.drawable.ic_s_save, Tint.GREEN, tr("Запази в галерията"), tr("В пълен размер"), isFirst(), onClick = onSave)
                    }
                }

                // Who made it, where it comes from, when and how large it is.
                val copyright = c.copyright.takeIf { it.isNotBlank() && it.removePrefix("©").trim() != c.author }
                val facts = listOfNotNull(
                    c.author.takeIf { it.isNotBlank() }?.let { tr("Автор") to it },
                    if (mine) null else tr("Източник") to SourceRegistry.name(c.sourceId),
                    c.date.takeIf { it.isNotBlank() }?.let { tr("Дата") to Format.date(it) },
                    if (image.width > 0) tr("Размер") to "${image.width} × ${image.height}" else null,
                    copyright?.let { tr("Права") to it },
                )
                if (facts.isNotEmpty()) {
                    Pieces {
                        facts.forEachIndexed { i, (name, value) ->
                            Segment(first = i == 0) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(20.dp))
                                    Text(value, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                if (!mine) Hint(tr("Снимката е собственост на автора си. Използва се само като личен тапет."))
            }
            MessageHost(Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}

/** The wide picture at the top of the story, with the title and the place on it. */
@Composable
private fun StoryHeader(picture: Any?, title: String, place: String, label: String) {
    val context = LocalContext.current
    Box(Modifier.fillMaxWidth().heightIn(min = 216.dp).clip(RoundedCornerShape(26.dp)).background(Tint.GRAY.brush)) {
        if (picture != null) {
            AsyncImage(
                model = remember(picture) { ImageRequest.Builder(context).data(picture).size(1080).crossfade(true).build() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        PictureBadge(label, Modifier.padding(14.dp))
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f), Color.Black.copy(alpha = 0.78f))))
                .padding(start = 16.dp, end = 16.dp, top = 52.dp, bottom = 15.dp),
        ) {
            Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (place.isNotBlank()) {
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Place, contentDescription = null, tint = SelectedOrange, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(place, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun TranslationLine(t: Translation, showOriginal: Boolean, onToggle: () -> Unit, onDownloadNow: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when (t) {
        Translation.Off -> Unit
        Translation.Working -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text(tr("Превеждам на български…"), style = MaterialTheme.typography.bodySmall, color = muted)
        }
        is Translation.Done -> Surface(
            onClick = onToggle,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(Modifier.padding(start = 8.dp, end = 14.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(R.drawable.ic_s_translate, Tint.TEAL, 26.dp)
                Spacer(Modifier.width(10.dp))
                Text(if (showOriginal) tr("Покажи на български") else tr("Преведено автоматично · Покажи оригинала"), style = MaterialTheme.typography.labelLarge)
            }
        }
        Translation.NeedsWifi -> StatusCard(
            ok = false,
            title = tr("Превод на български"),
            text = tr("Ще се изтегли при Wi-Fi – еднократно, около 30 MB."),
            action = tr("Изтегли сега") to onDownloadNow,
        )
    }
}

@Composable
private fun MapPreview(bitmap: Bitmap, view: MapTiles.View, onClick: () -> Unit) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(132.dp).clickable(onClick = onClick),
    ) {
        Image(image, contentDescription = tr("Карта"), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(132.dp))
        // The pin where the place is (the map is cropped to the box from the middle).
        val density = LocalDensity.current
        val boxW = with(density) { maxWidth.toPx() }
        val boxH = with(density) { 132.dp.toPx() }
        val scale = maxOf(boxW / bitmap.width, boxH / bitmap.height)
        val x = (view.pinX - bitmap.width / 2f) * scale + boxW / 2f
        val y = (view.pinY - bitmap.height / 2f) * scale + boxH / 2f
        Icon(
            Icons.Filled.Place,
            contentDescription = null,
            tint = Color(0xFFE53935),
            modifier = Modifier.size(32.dp).offset(
                x = with(density) { x.toDp() } - 16.dp,
                y = with(density) { y.toDp() } - 30.dp,
            ),
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.Black.copy(alpha = 0.55f),
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
        ) {
            Text("© OpenStreetMap", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
        }
    }
}

private fun open(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Opens the phone's map app at the place (or a map in the browser). */
private fun openMap(context: android.content.Context, place: String) {
    val geo = Uri.parse("geo:0,0?q=" + Uri.encode(place))
    val ok = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geo).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!ok) open(context, "https://www.openstreetmap.org/search?query=" + Uri.encode(place))
}

/** Size of the map drawn behind the 132 dp box (cropped from the middle). */
private const val MAP_W = 900
private const val MAP_H = 300
