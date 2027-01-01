package bg.dnevnitapet.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.dnevnitapet.BuildConfig
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.AppLanguage
import bg.dnevnitapet.i18n.I18n
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.model.Category
import bg.dnevnitapet.model.FrequencyMode
import bg.dnevnitapet.model.PhotoMode
import bg.dnevnitapet.model.ReadableMode
import bg.dnevnitapet.model.Settings
import bg.dnevnitapet.model.WallpaperTarget
import bg.dnevnitapet.sources.SourceRegistry
import bg.dnevnitapet.sources.label
import bg.dnevnitapet.util.Power
import bg.dnevnitapet.wallpaper.Panorama
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The bottom sheets that hold the details behind a row with ›. */
internal enum class SettingsPage { PHOTOS, FREQUENCY, TARGET, RULES, SOURCES, CATEGORIES, NETWORK, RELIABILITY, MEMORY, ABOUT, LANGUAGE, NAME }

/** What the phone lets the app do in the background (asked again every time the screen is resumed). */
internal data class PhoneState(
    val unrestricted: Boolean,
    val exact: Boolean,
    val dataSaver: Boolean,
    val unusedPause: Boolean?,
    val liveActive: Boolean,
) {
    fun problems(s: Settings) = listOf(!unrestricted, !exact, unusedPause == true, dataSaver && !s.wifiOnly).count { it }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit, onOpenMyPhotos: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val st by vm.library.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose { }
    }
    var unusedPause by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(tick) {
        unusedPause = withContext(Dispatchers.IO) { Power.unusedAppPauseActive(context) }
    }
    val phone = remember(tick, s.liveOn, unusedPause) {
        PhoneState(
            unrestricted = Power.isUnrestricted(context),
            exact = vm.canScheduleExact(),
            dataSaver = Power.dataSaverBlocksBackground(context),
            unusedPause = unusedPause,
            liveActive = Panorama.isActive(context),
        )
    }
    val problems = phone.problems(s)
    val busy by vm.busy.collectAsStateWithLifecycle()
    val newVersion by vm.updateAvailable.collectAsStateWithLifecycle()
    val updateState by vm.updateState.collectAsStateWithLifecycle()
    val openLivePicker = {
        if (!Panorama.openPicker(context)) vm.hint(tr("Телефонът няма екран за живи тапети – ефектите не могат да се включат."))
    }
    val askLive = { if (!Panorama.isActive(context)) openLivePicker() }
    val cache by produceState(-1L, tick, st.queue.size, st.history.size, st.favorites.size) { value = vm.cacheBytes() }
    val next = remember(tick, st.lastChangeAt, s) { vm.nextPlanned() }
    var page by remember { mutableStateOf<SettingsPage?>(null) }
    val update: ((Settings) -> Settings) -> Unit = vm::updateSettings

    // A large title that shrinks into the bar while scrolling (the modern Android look).
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(tr("Настройки")) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Назад")) } },
                scrollBehavior = bar,
                colors = TopAppBarDefaults.largeTopAppBarColors(scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ------------------------------------------------ the wallpaper now and when it changes
            item {
                HeroCard(
                    picture = st.current?.file,
                    on = s.autoChange,
                    onChange = { v -> update { it.copy(autoChange = v) } },
                    caption = if (s.autoChange) tr("Следваща смяна") else tr("Не се сменя сам"),
                    moment = when {
                        !s.autoChange -> tr("Задържан")
                        next != null -> Format.moment(next).replaceFirstChar { it.uppercase() }
                        else -> tr("Включена")
                    },
                ) {
                    GlassChip(
                        if (problems == 0) Icons.Rounded.Check else Icons.Rounded.PriorityHigh,
                        if (problems == 0) Color(0xFF3CC97B) else SelectedOrange,
                        if (problems == 0) tr("Работи надеждно") else tr("Телефонът може да спира смяната"),
                    ) { page = SettingsPage.RELIABILITY }
                    GlassChip(Icons.Rounded.PhotoLibrary, null, tr("Готови снимки: {0}", st.queue.size)) { page = SettingsPage.MEMORY }
                }
            }

            // ------------------------------------------------ a newer version on GitHub
            newVersion?.let { r ->
                item {
                    Surface(shape = RoundedCornerShape(26.dp), color = SelectedOrange.copy(alpha = 0.16f)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconTile(R.drawable.ic_s_update, Tint.ORANGE)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tr("Нова версия {0}", r.version), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    tr("Настройките и любимите се запазват"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = vm::installUpdate,
                                shape = RoundedCornerShape(16.dp),
                                enabled = updateState != MainViewModel.UpdateState.Downloading,
                                colors = ButtonDefaults.buttonColors(containerColor = SelectedOrange, contentColor = OnSelectedOrange),
                            ) { Text(if (updateState == MainViewModel.UpdateState.Downloading) tr("Изтеглям…") else tr("Обнови")) }
                        }
                    }
                }
            }

            // ------------------------------------------------ what is used most: four big tiles
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TilePair(
                        { m -> BentoTile(R.drawable.ic_s_pictures, Tint.BLUE, tr("Какви снимки"), photoModeLabel(s.photoMode), m) { page = SettingsPage.PHOTOS } },
                        { m ->
                            BentoTile(
                                R.drawable.ic_s_my_photos, Tint.PINK, tr("Моите снимки"),
                                if (st.myPhotos.isEmpty()) tr("Добави от галерията") else tr("{0} снимки", st.myPhotos.size),
                                m,
                                onClick = onOpenMyPhotos,
                            )
                        },
                    )
                    TilePair(
                        { m -> BentoTile(R.drawable.ic_s_often, Tint.ORANGE, tr("Колко често"), frequencyLabel(s), m) { page = SettingsPage.FREQUENCY } },
                        { m ->
                            BentoTile(
                                R.drawable.ic_s_where, Tint.PURPLE, tr("Къде да се слага"), targetLabel(s), m,
                                corner = { ScreensPicture(s.target, Modifier.height(40.dp)) },
                            ) { page = SettingsPage.TARGET }
                        },
                    )
                }
            }

            // ------------------------------------------------ pictures
            item {
                SettingsGroup(tr("Снимки"), Modifier.padding(top = 10.dp)) {
                    val taste = remember(st.favorites.size, st.blocked.size, s.learnTaste) { if (s.learnTaste) vm.tasteSummary() else "" }
                    ToggleRow(
                        R.drawable.ic_s_taste, Tint.PINK, tr("Учи вкуса ми"),
                        when {
                            !s.learnTaste -> tr("Всички източници идват поред")
                            taste.isNotBlank() -> taste
                            else -> tr("Харесаните (♥) снимки ще идват по-често")
                        },
                        s.learnTaste, first = true,
                    ) { v -> update { it.copy(learnTaste = v) } }
                    val names = SourceRegistry.all.filter { it.id in s.enabledSources && it.isConfigured(s) }.map { SourceRegistry.shortName(it.id) }
                    LinkRow(R.drawable.ic_s_sources, Tint.TEAL, tr("Източници на снимки"), names.joinToString(", ").ifBlank { tr("Няма включени") }) { page = SettingsPage.SOURCES }
                    LinkRow(
                        R.drawable.ic_s_categories, Tint.GREEN, tr("Категории"),
                        if (s.enabledCategories.size == Category.entries.size) tr("Всички {0}", Category.entries.size)
                        else s.enabledCategories.joinToString(", ") { it.label },
                    ) { page = SettingsPage.CATEGORIES }
                    LinkRow(
                        R.drawable.ic_s_rules, Tint.ORANGE, tr("Според часа, сезона и времето"),
                        listOfNotNull(
                            tr("според часа").takeIf { s.timeRules },
                            tr("сезона").takeIf { s.seasonRules },
                            tr("времето").takeIf { s.weatherRules },
                        ).joinToString(", ").replaceFirstChar { it.uppercase() }.ifBlank { tr("Изключено · по избор") },
                    ) { page = SettingsPage.RULES }
                    ToggleRow(
                        R.drawable.ic_s_other, Tint.INDIGO, tr("Друга снимка при отваряне"),
                        tr("Само в приложението – тапетът на телефона остава същият"),
                        s.openOther,
                    ) { v -> update { it.copy(openOther = v) } }
                    ToggleRow(
                        R.drawable.ic_s_art, Tint.PURPLE, tr("Пауза за изкуство"),
                        tr("На всеки 30 разгледани снимки – известна картина и историята ѝ"),
                        s.artOn,
                    ) { v -> update { it.copy(artBreaks = v, artBreaksAgreed = v || it.artBreaksAgreed, artBreaksAsked = it.artBreaksAsked || v) } }
                    // Translating the stories is only for Bulgarian (in English they are original).
                    if (I18n.language == AppLanguage.BG) {
                        ToggleRow(
                            R.drawable.ic_s_translate, Tint.BLUE, tr("Описания на български"),
                            tr("Превод на телефона · еднократно ~30 MB при Wi-Fi"),
                            s.translateStories,
                        ) { v -> update { it.copy(translateStories = v) } }
                    }
                }
            }

            // ------------------------------------------------ home screen: what the live wallpaper can do
            item {
                SettingsGroup(tr("Начален екран"), Modifier.padding(top = 10.dp)) {
                    ToggleRow(
                        R.drawable.ic_s_unlock, Tint.ORANGE, tr("Нова снимка при всяко отключване"),
                        tr("Друга снимка всеки път, когато събудиш телефона"), s.changeOnUnlock, first = true,
                        note = tr("По избор · малко повече батерия"),
                        details = if (!android.os.Build.MANUFACTURER.equals("samsung", ignoreCase = true)) null else {
                            { Hint(tr("На Samsung има и вграден „Динамичен заключен екран“ – ползвай само едното от двете."), Modifier.padding(start = 64.dp, end = 14.dp, bottom = 8.dp)) }
                        },
                    ) { v -> vm.setLiveOption({ it.copy(changeOnUnlock = v) }, askLive) }
                    ToggleRow(
                        R.drawable.ic_s_tap, Tint.PINK, tr("Двойно докосване на началния екран"),
                        tr("Докосни два пъти празно място – идва следващата снимка"), s.doubleTapNext,
                    ) { v -> vm.setLiveOption({ it.copy(doubleTapNext = v) }, askLive) }
                    ToggleRow(
                        R.drawable.ic_s_panorama, Tint.TEAL, tr("Панорама"), tr("Снимката продължава между екраните"), s.panorama,
                        details = {
                            ChipLine {
                                listOf(1.5f to tr("1,5 екрана"), 2f to tr("2 екрана"), 3f to tr("3 екрана")).forEach { (w, label) ->
                                    ChoiceChip(selected = s.panoramaScreens == w, enabled = !busy, onClick = { update { it.copy(panoramaScreens = w) } }, label = { Text(label) })
                                }
                            }
                        },
                    ) { v -> vm.setPanorama(v, askLive) }
                    ToggleRow(
                        R.drawable.ic_s_tilt, Tint.BLUE, tr("Движение при накланяне"),
                        tr("Снимката се отмества, когато наклониш телефона"), s.tilt,
                    ) { v -> vm.setLiveOption({ it.copy(tilt = v) }, askLive) }
                    ToggleRow(
                        R.drawable.ic_s_readable, Tint.GREEN, tr("По-четливи икони"),
                        tr("Леко затъмнен тапет, за да се виждат иконите"), s.readableIcons != ReadableMode.OFF,
                        details = {
                            ChipLine {
                                ChoiceChip(selected = s.readableIcons == ReadableMode.DIM, onClick = { update { it.copy(readableIcons = ReadableMode.DIM) } }, label = { Text(tr("Затъмни")) })
                                ChoiceChip(selected = s.readableIcons == ReadableMode.DIM_BLUR, onClick = { update { it.copy(readableIcons = ReadableMode.DIM_BLUR) } }, label = { Text(tr("Затъмни и размажи")) })
                            }
                        },
                    ) { v -> vm.setLiveOption({ it.copy(readableIcons = if (v) ReadableMode.DIM else ReadableMode.OFF) }, askLive) }
                    ToggleRow(R.drawable.ic_s_evening, Tint.INDIGO, tr("Вечер по-тъмно"), tr("От 19:30 до 07:00, за да не блести"), s.eveningDim) { v ->
                        vm.setLiveOption({ it.copy(eveningDim = v) }, askLive)
                    }
                    // All of the above are drawn by the app's own live wallpaper: one place says whether it is on.
                    Reveal(s.liveOn) {
                        Segment {
                            Column(Modifier.padding(12.dp)) {
                                when {
                                    s.target == WallpaperTarget.LOCK -> StatusCard(
                                        ok = false,
                                        title = tr("Тапетът е само на заключения екран"),
                                        text = tr("Ефектите са за началния екран – в „Къде да се слага“ избери „Начален екран“ или „И двата“."),
                                        action = tr("Избери") to { page = SettingsPage.TARGET },
                                    )
                                    phone.liveActive -> StatusCard(true, tr("Ефектите работят"), tr("Тапетът се рисува от приложението."), null)
                                    else -> StatusCard(
                                        ok = false,
                                        title = tr("Остава една стъпка"),
                                        text = tr("„Включи“ → „Задай тапет“ → „Начален екран“. Само веднъж."),
                                        action = tr("Включи") to openLivePicker,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ------------------------------------------------ system
            item {
                SettingsGroup(tr("Система"), Modifier.padding(top = 10.dp)) {
                    LinkRow(
                        R.drawable.ic_s_name, Tint.PINK, tr("Твоето име"), s.userName.ifBlank { tr("Кажи ми как да те наричам") }, first = true,
                    ) { page = SettingsPage.NAME }
                    LinkRow(
                        R.drawable.ic_s_reliable, if (problems == 0) Tint.GREEN else Tint.ORANGE, tr("Надеждна работа на заден план"),
                        when (problems) {
                            0 -> tr("✓ Всичко е наред")
                            1 -> tr("⚠ 1 нещо за настройка")
                            else -> tr("⚠ {0} неща за настройка", problems)
                        },
                    ) { page = SettingsPage.RELIABILITY }
                    LinkRow(
                        R.drawable.ic_s_download, Tint.TEAL, tr("Изтегляне"),
                        (if (s.wifiOnly) tr("Само Wi-Fi") else tr("Wi-Fi и мобилни данни")) + if (phone.dataSaver && !s.wifiOnly) tr(" · ⚠ пестене на данни") else "",
                    ) { page = SettingsPage.NETWORK }
                    LinkRow(
                        R.drawable.ic_s_memory, Tint.INDIGO, tr("Памет"),
                        if (cache < 0) tr("Готови снимки: {0}", st.queue.size) else tr("{0} · готови снимки: {1}", Format.megabytes(cache), st.queue.size),
                    ) { page = SettingsPage.MEMORY }
                    LinkRow(R.drawable.ic_s_language, Tint.BLUE, languageTitle(), I18n.language.nativeName) { page = SettingsPage.LANGUAGE }
                    LinkRow(
                        R.drawable.ic_s_about, Tint.GRAY, tr("За приложението"),
                        tr("Версия {0}", BuildConfig.VERSION_NAME) + (newVersion?.let { tr(" · има нова {0}", it.version) } ?: ""),
                    ) { page = SettingsPage.ABOUT }
                }
            }
        }
    }

    page?.let { p ->
        SettingsPageSheet(p, vm, s, st, phone, cache, next, onOpenMyPhotos, onDismiss = { page = null })
    }
}

/** Two tiles side by side, equally high whatever their texts are. */
@Composable
private fun TilePair(left: @Composable (Modifier) -> Unit, right: @Composable (Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        left(Modifier.weight(1f).fillMaxHeight())
        right(Modifier.weight(1f).fillMaxHeight())
    }
}

/** The card at the top: the wallpaper itself, when it changes next, and the switch for it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroCard(
    picture: String?,
    on: Boolean,
    onChange: (Boolean) -> Unit,
    caption: String,
    moment: String,
    chips: @Composable () -> Unit,
) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))
            // Without a picture yet: the colours of the app's logo.
            .background(Brush.linearGradient(listOf(Color(0xFF2B4A8B), Color(0xFF7A4DA8), Color(0xFFE07A3C)))),
    ) {
        if (picture != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(File(picture)).size(1080, 720).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        // The texts stay readable over any picture, also a bright or a busy one: darker on the left,
        // where they are; the picture itself shows on the right.
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.72f), 0.5f to Color.Black.copy(alpha = 0.52f), 1f to Color.Black.copy(alpha = 0.18f))))
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.12f), 0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.3f))))
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Автоматична смяна"), color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                AppSwitch(on, onCheckedChange = onChange)
            }
            Spacer(Modifier.height(26.dp))
            Text(caption, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
            Text(moment, color = Color.White, style = MaterialTheme.typography.headlineMedium)
            FlowRow(
                Modifier.padding(top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) { chips() }
        }
    }
}

/** A see-through button over the picture; [dot] colours its icon's circle (null = plain). */
@Composable
private fun GlassChip(icon: ImageVector, dot: Color?, text: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.16f), contentColor = Color.White) {
        Row(Modifier.padding(start = 8.dp, end = 14.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(20.dp).clip(CircleShape).background(dot ?: Color.Transparent), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = if (dot == null) Color.White else Color(0xFF10240F), modifier = Modifier.size(if (dot == null) 18.dp else 14.dp))
            }
            Spacer(Modifier.width(7.dp))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

internal fun photoModeLabel(mode: PhotoMode) = when (mode) {
    PhotoMode.ONLINE -> tr("Снимки от интернет")
    PhotoMode.MINE -> tr("Само моите снимки")
    PhotoMode.MIXED -> tr("Смесено: мои и от интернет")
}

internal fun frequencyLabel(s: Settings): String = when (s.frequency) {
    FrequencyMode.DAILY ->
        (if (s.everyDays == 1) tr("Всеки ден") else tr("На всеки {0} дни", s.everyDays)) + tr(" в ") + Format.minuteOfDay(s.dailyMinuteOfDay)
    FrequencyMode.INTERVAL -> if (s.intervalHours == 1) tr("Всеки час") else tr("На всеки {0} часа", s.intervalHours)
}

internal fun targetLabel(s: Settings): String = when (s.target) {
    WallpaperTarget.HOME -> tr("Начален екран")
    WallpaperTarget.LOCK -> tr("Заключен екран")
    WallpaperTarget.BOTH -> if (s.lockDifferent) tr("И двата · различни снимки") else tr("Начален и заключен екран")
}

/** The new icon and the colour of each sheet: the same as on the row that opens it. */
@DrawableRes
internal fun SettingsPage.icon(): Int = when (this) {
    SettingsPage.PHOTOS -> R.drawable.ic_s_pictures
    SettingsPage.FREQUENCY -> R.drawable.ic_s_often
    SettingsPage.TARGET -> R.drawable.ic_s_where
    SettingsPage.RULES -> R.drawable.ic_s_rules
    SettingsPage.SOURCES -> R.drawable.ic_s_sources
    SettingsPage.CATEGORIES -> R.drawable.ic_s_categories
    SettingsPage.NETWORK -> R.drawable.ic_s_download
    SettingsPage.RELIABILITY -> R.drawable.ic_s_reliable
    SettingsPage.MEMORY -> R.drawable.ic_s_memory
    SettingsPage.ABOUT -> R.drawable.ic_s_about
    SettingsPage.NAME -> R.drawable.ic_s_name
    SettingsPage.LANGUAGE -> R.drawable.ic_s_language
}

internal fun SettingsPage.tint(): Tint = when (this) {
    SettingsPage.PHOTOS, SettingsPage.LANGUAGE -> Tint.BLUE
    SettingsPage.FREQUENCY, SettingsPage.RULES -> Tint.ORANGE
    SettingsPage.TARGET -> Tint.PURPLE
    SettingsPage.SOURCES, SettingsPage.NETWORK -> Tint.TEAL
    SettingsPage.CATEGORIES, SettingsPage.RELIABILITY -> Tint.GREEN
    SettingsPage.MEMORY -> Tint.INDIGO
    SettingsPage.ABOUT -> Tint.GRAY
    SettingsPage.NAME -> Tint.PINK
}

internal fun SettingsPage.title(): String = when (this) {
    SettingsPage.PHOTOS -> tr("Какви снимки")
    SettingsPage.FREQUENCY -> tr("Колко често")
    SettingsPage.TARGET -> tr("Къде да се слага")
    SettingsPage.RULES -> tr("Според часа, сезона и времето")
    SettingsPage.SOURCES -> tr("Източници на снимки")
    SettingsPage.CATEGORIES -> tr("Категории")
    SettingsPage.NETWORK -> tr("Изтегляне")
    SettingsPage.RELIABILITY -> tr("Надеждна работа на заден план")
    SettingsPage.MEMORY -> tr("Памет")
    SettingsPage.ABOUT -> tr("За приложението")
    SettingsPage.LANGUAGE -> languageTitle()
    SettingsPage.NAME -> tr("Твоето име")
}

/** In both languages, so it is found also by someone who does not read the current one. */
private fun languageTitle(): String = if (I18n.language == AppLanguage.EN) "Language · Език" else "Език · Language"
