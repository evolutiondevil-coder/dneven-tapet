package bg.dnevnitapet.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.dnevnitapet.R
import bg.dnevnitapet.archive.ArchiveEntry
import bg.dnevnitapet.archive.ArchiveSearch
import bg.dnevnitapet.archive.ColorBucket
import bg.dnevnitapet.archive.Thumbs
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.model.Category
import bg.dnevnitapet.model.StoredImage
import bg.dnevnitapet.sources.SourceRegistry
import bg.dnevnitapet.sources.label
import bg.dnevnitapet.sources.searchQuery
import bg.dnevnitapet.story.StoryText
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * "Търсене": pictures from the internet (topics to look through, or any word) and the pictures seen
 * on this phone, with filters by topic, colour, country, source and year.
 */
@Composable
fun ArchiveScreen(vm: MainViewModel, onBack: () -> Unit) {
    val archive by vm.archive.collectAsStateWithLifecycle()
    val translations by vm.translations.collectAsStateWithLifecycle()
    val web by vm.web.collectAsStateWithLifecycle()

    // 0 = in the internet (the main use), 1 = the pictures seen on this phone.
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var text by rememberSaveable { mutableStateOf(web.query) }
    var filters by remember { mutableStateOf(ArchiveSearch.Query()) }
    var open by remember { mutableStateOf<ArchiveEntry?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current

    // Typing searches the internet by itself after a short pause.
    LaunchedEffect(text, tab) {
        if (tab != 0 || text.trim() == web.query) return@LaunchedEffect
        delay(700)
        vm.searchWeb(text)
    }

    val entries = archive.entries
    val query = filters.copy(text = text)
    // Hundreds of pictures with their stories: looked through away from the main thread (typing stays
    // smooth), and only while they are on screen. Null = not looked through yet.
    val own = tab == 1
    val index = remember(entries, translations) { ArchiveSearch.Index(entries, translations.entries) }
    val matching by produceState<List<ArchiveEntry>?>(null, index, query, own) {
        if (own) value = withContext(Dispatchers.Default) { index.find(query) { ensureActive() } }
    }
    val gridState = rememberLazyGridState()
    // Near the end of the internet results: the next page.
    LaunchedEffect(gridState, tab) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { last -> if (tab == 0 && last >= gridState.layoutInfo.totalItemsCount - 6) vm.searchWebMore() }
    }

    fun search(words: String, english: String) {
        text = words
        keyboard?.hide()
        vm.searchWeb(words, english = english)
    }
    // Back from the results goes to the topics first.
    val results = tab == 0 && web.query.isNotEmpty()
    fun clear() {
        text = ""
        vm.searchWeb("")
    }
    BackHandler(enabled = results) { clear() }

    Scaffold(
        topBar = {
            SearchBar(
                text = text,
                onText = { text = it },
                onBack = { if (results) clear() else onBack() },
                onSearch = {
                    keyboard?.hide()
                    if (tab == 0) vm.searchWeb(text)
                },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(tileWidth(104.dp)),
            contentPadding = PaddingValues(start = Side, end = Side, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 32.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "where", span = { GridItemSpan(maxLineSpan) }) {
                // Two places to search: the internet, or the pictures already seen here.
                SlidingSwitch(listOf(tr("В интернет"), tr("Видени от мен")), tab, { tab = it }, Modifier.padding(bottom = 6.dp))
            }

            if (tab == 0) {
                if (web.query.isEmpty()) {
                    item(key = "topics", span = { GridItemSpan(maxLineSpan) }) { Topics(entries, ::search) }
                } else {
                    item(key = "categories", span = { GridItemSpan(maxLineSpan) }) {
                        // Another topic is one tap away.
                        CategoryChips(selected = { web.query == it.label }, onClick = { search(it.label, it.searchQuery) })
                    }
                    item(key = "found", span = { GridItemSpan(maxLineSpan) }) {
                        ResultsTitle(
                            title = "„${web.query}“",
                            text = when {
                                web.loading && web.results.isEmpty() -> tr("Търся в интернет…")
                                web.results.isEmpty() -> ""
                                else -> countOf(web.results.size) + (web.english?.let { tr(" · търсено и като „{0}“", it) } ?: "")
                            },
                        )
                    }
                    if (web.loading && web.results.isEmpty()) {
                        items(9, contentType = { "waiting" }) { WaitingTile(it) }
                    }
                    items(web.results, key = { "web:" + it.candidate.key }, contentType = { "picture" }) { w ->
                        // New results fade in as they arrive.
                        PictureTile(w.thumbUrl, StoryText.title(w.candidate, translations.entries), Modifier.animateItem(), aspect = 0.75f) {
                            open = ArchiveEntry(w.candidate, addedAt = 0)
                        }
                    }
                    item(key = "end", span = { GridItemSpan(maxLineSpan) }) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                            when {
                                web.loading && web.results.isNotEmpty() -> CircularProgressIndicator(Modifier.size(28.dp), color = SelectedOrange)
                                !web.loading && web.results.isEmpty() ->
                                    EmptyState(R.drawable.ic_s_search, Tint.GRAY, tr("Нищо не намерих"), tr("Опитай с друга дума или провери връзката."))
                                web.end -> Text(
                                    tr("Това е всичко за това търсене."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else {
                if (entries.isNotEmpty()) {
                    item(key = "filters", span = { GridItemSpan(maxLineSpan) }) {
                        Filters(entries, filters, { translations.entries[it] ?: it }, onChange = { filters = it })
                    }
                }
                when {
                    entries.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(R.drawable.ic_s_show, Tint.BLUE, tr("Още няма видени снимки"), tr("Тук се събират снимките, които видиш в приложението."))
                    }
                    matching?.isEmpty() == true -> item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            R.drawable.ic_s_search, Tint.GRAY, tr("Нищо не намерих"), tr("Опитай с друга дума или махни някой филтър."),
                            action = tr("Изчисти търсенето") to {
                                text = ""
                                filters = ArchiveSearch.Query()
                            },
                        )
                    }
                    else -> {
                        val found = matching.orEmpty()
                        if (found.isNotEmpty()) {
                            item(key = "found", span = { GridItemSpan(maxLineSpan) }) { ResultsTitle(countOf(found.size), "") }
                        }
                        items(found, key = { it.candidate.key }, contentType = { "picture" }) { e ->
                            PictureTile(File(e.thumb), StoryText.title(e.candidate, translations.entries), Modifier.animateItem(), aspect = 0.75f) { open = e }
                        }
                    }
                }
            }
        }
    }

    open?.let { e -> ArchiveSheet(vm, e, StoryText.title(e.candidate, translations.entries), onDismiss = { open = null }) }
}

/** The margin at the sides of the screen. */
private val Side = 16.dp

private fun countOf(n: Int) = "$n ${if (n == 1) tr("снимка") else tr("снимки")}"

/** Rows that scroll sideways reach the edges of the screen (the grid leaves margins). */
private fun Modifier.toEdges(side: Dp) = layout { measurable, constraints ->
    val extra = side.roundToPx()
    val wide = constraints.maxWidth + 2 * extra
    val p = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
    layout(constraints.maxWidth, p.height) { p.place(-extra, 0) }
}

/** Always in sight at the top: back, and the field to type in. */
@Composable
private fun SearchBar(text: String, onText: (String) -> Unit, onBack: () -> Unit, onSearch: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(start = 4.dp, end = Side, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Назад")) }
        TextField(
            value = text,
            onValueChange = onText,
            placeholder = { Text(tr("Търси снимки"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SelectedOrange) },
            trailingIcon = if (text.isEmpty()) null else ({ IconButton(onClick = { onText("") }) { Icon(Icons.Rounded.Close, tr("Изчисти")) } }),
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            colors = softFieldColors(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            modifier = Modifier.weight(1f),
        )
    }
}

/** Before the first search: topics as colourful tiles, each with a picture of it seen lately, and a few words to try. */
@Composable
private fun Topics(entries: List<ArchiveEntry>, onSearch: (words: String, english: String) -> Unit) {
    // A picture of each topic from the ones already on the phone.
    val pictures = remember(entries) {
        Category.entries.associateWith { c -> entries.firstOrNull { it.candidate.category == c && it.thumb.isNotEmpty() }?.thumb?.let(::File) }
    }
    val perRow = if (LocalConfiguration.current.screenWidthDp >= 600) 4 else 2
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PartTitle(tr("Разгледай по теми"), Modifier.padding(top = 6.dp))
        (Category.entries + null).chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { c ->
                    if (c != null) {
                        TopicTile(c.label, c.icon, c.tint, pictures[c], Modifier.weight(1f)) { onSearch(c.label, c.searchQuery) }
                    } else {
                        TopicTile(tr("Изненадай ме"), R.drawable.ic_s_sparkle, Tint.GRAY, null, Modifier.weight(1f)) {
                            ideas().random().let { (words, english) -> onSearch(words, english) }
                        }
                    }
                }
            }
        }
        PartTitle(tr("Още идеи"), Modifier.padding(top = 10.dp))
        LazyRow(
            Modifier.toEdges(Side),
            contentPadding = PaddingValues(horizontal = Side),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(ideas()) { (words, english) -> ChoiceChip(selected = false, onClick = { onSearch(words, english) }, label = { Text(words) }) }
        }
        Text(
            tr("Свободни снимки от Wikimedia Commons и NASA. Изтегля се само тази, която избереш.").keepDash(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

/** Words that give beautiful wallpapers, with the English ones that find them. */
private fun ideas() = listOf(
    tr("Залез") to "sunset landscape",
    tr("Водопад") to "waterfall",
    tr("Северно сияние") to "aurora borealis",
    tr("Есенна гора") to "autumn forest",
    tr("Фар") to "lighthouse coast",
    tr("Езеро") to "mountain lake reflection",
    tr("Сняг") to "snow landscape",
    tr("Цветя") to "flower field",
    tr("Мост") to "bridge night",
    tr("България") to "Bulgaria landscape",
)

@Composable
private fun CategoryChips(selected: (Category) -> Boolean, onClick: (Category) -> Unit, all: (Boolean)? = null, onAll: () -> Unit = {}) {
    LazyRow(
        Modifier.toEdges(Side),
        contentPadding = PaddingValues(horizontal = Side),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (all != null) item { ChoiceChip(selected = all, onClick = onAll, label = { Text(tr("Всички")) }) }
        items(Category.entries.toList()) { c -> ChoiceChip(selected = selected(c), onClick = { onClick(c) }, label = { Text(c.label) }) }
    }
}

@Composable
private fun ResultsTitle(title: String, text: String) {
    Column(Modifier.padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A breathing empty tile where a picture will be. */
@Composable
private fun WaitingTile(index: Int) {
    val breath by rememberInfiniteTransition(label = "waiting").animateFloat(
        0.45f, 1f, infiniteRepeatable(tween(900, delayMillis = index % 3 * 90, easing = Emphasized), RepeatMode.Reverse), label = "breath",
    )
    Box(Modifier.aspectRatio(0.75f).graphicsLayer { alpha = breath }.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh))
}

/** "Видени от мен": topic, main colour, and country, source and year (each on its own sheet). */
@Composable
private fun Filters(entries: List<ArchiveEntry>, q: ArchiveSearch.Query, name: (String) -> String, onChange: (ArchiveSearch.Query) -> Unit) {
    val countries = remember(entries) { ArchiveSearch.countries(entries) }
    val years = remember(entries) { ArchiveSearch.years(entries) }
    val sources = remember(entries) { ArchiveSearch.sources(entries) }
    var sheet by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CategoryChips(
            selected = { q.category == it },
            onClick = { onChange(q.copy(category = if (q.category == it) null else it)) },
            all = q.category == null,
            onAll = { onChange(q.copy(category = null)) },
        )
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ColorBucket.all.forEach { (bucket, argb) ->
                ColorDot(Color(argb), bucket == "bw", selected = q.color == bucket, label = ColorBucket.label(bucket)) {
                    onChange(q.copy(color = if (q.color == bucket) null else bucket))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill(q.country?.let(name) ?: tr("Държава"), q.country != null, Modifier.weight(1f)) { sheet = "country" }
            FilterPill(q.source?.let(SourceRegistry::name)?.substringBefore(" –") ?: tr("Източник"), q.source != null, Modifier.weight(1f)) { sheet = "source" }
            FilterPill(q.year?.toString() ?: tr("Година"), q.year != null, Modifier.weight(1f)) { sheet = "year" }
        }
    }
    when (sheet) {
        "country" -> PickSheet(
            R.drawable.ic_s_place, Tint.ORANGE, tr("Държава"),
            listOf<Pair<String?, String>>(null to tr("Всички държави")) + countries.map { it to name(it) }, q.country, { sheet = null },
        ) { onChange(q.copy(country = it)) }
        "source" -> PickSheet(
            R.drawable.ic_s_sources, Tint.BLUE, tr("Източник"),
            listOf<Pair<String?, String>>(null to tr("Всички източници")) + sources.map { it to SourceRegistry.name(it) }, q.source, { sheet = null },
        ) { onChange(q.copy(source = it)) }
        "year" -> PickSheet(
            R.drawable.ic_s_calendar, Tint.PURPLE, tr("Година"),
            listOf<Pair<Int?, String>>(null to tr("Всички години")) + years.map { it to it.toString() }, q.year, { sheet = null },
        ) { onChange(q.copy(year = it)) }
    }
}

@Composable
private fun FilterPill(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) SelectedOrange else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (selected) OnSelectedOrange else MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    ) {
        Row(Modifier.heightIn(min = 42.dp).padding(start = 12.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            FitText(label, MaterialTheme.typography.labelLarge, Modifier.weight(1f, fill = false), align = Alignment.Center)
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun ColorDot(color: Color, split: Boolean, selected: Boolean, label: String, onClick: () -> Unit) {
    val fill = if (split) Brush.linearGradient(0.5f to Color.White, 0.5f to Color(0xFF222222)) else Brush.linearGradient(listOf(color, color))
    Box(
        Modifier.size(36.dp)
            .then(if (selected) Modifier.border(3.dp, SelectedOrange, CircleShape) else Modifier)
            .padding(5.dp)
            .clip(CircleShape)
            .background(fill)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = label
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = if (split) SelectedOrange else Color.White, modifier = Modifier.size(17.dp))
    }
}

/** A picture opened in the search: bigger preview, its story, "Сложи като тапет". */
@Composable
private fun ArchiveSheet(vm: MainViewModel, e: ArchiveEntry, title: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val busy by vm.busy.collectAsStateWithLifecycle()
    val st by vm.library.collectAsStateWithLifecycle()
    val c = e.candidate
    val local = remember(st, c.key) {
        (listOfNotNull(st.current) + st.queue + st.history + st.favorites).firstOrNull { it.key == c.key && File(it.file).exists() }
    }
    val saveToGallery = rememberGallerySave(vm)
    var story by remember { mutableStateOf(false) }
    val isCurrent = st.current?.key == c.key
    PhotoSheet(
        picture = local?.file?.let(::File) ?: Thumbs.url(c, 960) ?: File(e.thumb),
        aspect = 9f / 16f,
        title = title,
        subtitle = listOf(SourceRegistry.name(c.sourceId), c.date.takeIf { it.isNotBlank() }?.let(Format::date).orEmpty()).filter { it.isNotBlank() }.joinToString(" · "),
        actions = listOfNotNull(
            SheetAction(R.drawable.ic_s_story, Tint.PURPLE, tr("За снимката")) { story = true },
            if (c.infoUrl.isBlank()) null
            else SheetAction(R.drawable.ic_s_browser, Tint.BLUE, tr("В браузъра")) {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(c.infoUrl))) }
            },
        ),
        isCurrent = isCurrent,
        busy = busy,
        onApply = { close -> vm.applyArchive(e, close) },
        onDismiss = onDismiss,
        note = if (local == null && !isCurrent) tr("Снимката ще се изтегли в пълен размер.") else null,
    )
    if (story) {
        val big = c.variants.maxByOrNull { it.width }
        InfoSheet(
            local ?: StoredImage(c, e.thumb, big?.width ?: 0, big?.height ?: 0, addedAt = e.addedAt),
            onDismiss = { story = false },
            // Only a picture on the phone can be saved from here (the others: after "Сложи като тапет").
            onSave = local?.let { { saveToGallery(it) } },
        )
    }
}
