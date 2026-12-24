package bg.dnevnitapet.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.dnevnitapet.BuildConfig
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.AppLanguage
import bg.dnevnitapet.i18n.I18n
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.model.Category
import bg.dnevnitapet.model.FrequencyMode
import bg.dnevnitapet.model.LibraryState
import bg.dnevnitapet.model.LogEntry
import bg.dnevnitapet.model.Settings
import bg.dnevnitapet.model.SourceStatus
import bg.dnevnitapet.model.WallpaperTarget
import bg.dnevnitapet.sources.SourceRegistry
import bg.dnevnitapet.sources.label
import bg.dnevnitapet.util.Power
import bg.dnevnitapet.wallpaper.PictureRules
import bg.dnevnitapet.wallpaper.PictureRules.DayPart

private typealias Update = ((Settings) -> Settings) -> Unit

/** The sheet with the details of one row of the settings. */
@Composable
internal fun SettingsPageSheet(
    page: SettingsPage,
    vm: MainViewModel,
    s: Settings,
    st: LibraryState,
    phone: PhoneState,
    cache: Long,
    next: Long?,
    onOpenMyPhotos: () -> Unit,
    onDismiss: () -> Unit,
) {
    val update: Update = vm::updateSettings
    var showLog by remember { mutableStateOf(false) }
    SettingsSheet(page.icon(), page.tint(), page.title(), onDismiss) {
        when (page) {
            SettingsPage.PHOTOS -> PhotosPage(vm, s, st) {
                onDismiss()
                onOpenMyPhotos()
            }
            SettingsPage.FREQUENCY -> FrequencyPage(s, update)
            SettingsPage.TARGET -> TargetPage(s, update)
            SettingsPage.RULES -> RulesPage(vm, s, update)
            SettingsPage.SOURCES -> SourcesPage(s, st, update)
            SettingsPage.CATEGORIES -> CategoriesPage(s, update)
            SettingsPage.NETWORK -> NetworkPage(s, phone, update)
            SettingsPage.RELIABILITY -> ReliabilityPage(st, phone, next) { showLog = true }
            SettingsPage.MEMORY -> MemoryPage(vm, st, cache)
            SettingsPage.ABOUT -> AboutPage(vm, s, update) { showLog = true }
            SettingsPage.LANGUAGE -> LanguagePage(vm, onDismiss)
            SettingsPage.NAME -> NamePage(s) { name ->
                update { it.copy(userName = name, nameAsked = true) }
                onDismiss()
            }
        }
    }
    if (showLog) LogDialog(st.log) { showLog = false }
}

// ---------------------------------------------------------------- pictures

@Composable
private fun PhotosPage(vm: MainViewModel, s: Settings, st: LibraryState, onOpenMyPhotos: () -> Unit) {
    val importing by vm.importing.collectAsStateWithLifecycle()
    PhotoModeCard(
        s.photoMode, hasPhotos = st.myPhotos.isNotEmpty(), onSelect = vm::setPhotoMode, onAddPhotos = rememberPhotoPicker(vm),
        showTitle = false, importing = importing,
    )
    if (st.myPhotos.isNotEmpty()) {
        OutlinedButton(onClick = onOpenMyPhotos, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text(tr("Моите снимки от телефона ({0})", st.myPhotos.size))
        }
    }
}

@Composable
private fun SourcesPage(s: Settings, st: LibraryState, update: Update) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))) {
        SourceRegistry.all.forEachIndexed { i, src ->
            val configured = src.isConfigured(s)
            Segment(first = i == 0, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                SourceRow(src.displayName, src.id in s.enabledSources, configured, st.sourceStatus[src.id]) { v ->
                    update { it.copy(enabledSources = if (v) it.enabledSources + src.id else it.enabledSources - src.id) }
                }
                if (src.id == "unsplash") {
                    KeyField("Unsplash Access Key", s.unsplashKey, "https://unsplash.com/developers") { k -> update { it.copy(unsplashKey = k) } }
                }
                if (src.id == "pexels") {
                    KeyField("Pexels API key", s.pexelsKey, "https://www.pexels.com/api/") { k -> update { it.copy(pexelsKey = k) } }
                }
            }
        }
    }
}

@Composable
private fun SourceRow(name: String, enabled: Boolean, configured: Boolean, status: SourceStatus?, onChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val failed = status != null && status.lastError.isNotBlank() && status.lastErrorAt >= status.lastSuccessAt
    val (dot, text) = when {
        !configured -> scheme.outline to tr("Нужен е безплатен ключ (виж по-долу)")
        !enabled -> scheme.outline to tr("Изключен")
        status == null || (status.lastSuccessAt == 0L && status.lastErrorAt == 0L) -> scheme.outline to tr("Още не е питан")
        failed -> scheme.error to tr("Грешка ({0}): {1}", Format.moment(status.lastErrorAt), status.lastError)
        else -> Color(0xFF2FA862) to tr("Работи · {0}", Format.moment(status.lastSuccessAt))
    }
    Row(
        Modifier.fillMaxWidth().toggleable(enabled && configured, enabled = configured, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(name.keepDash(), style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(7.dp))
                Text(text, style = MaterialTheme.typography.bodySmall, color = if (enabled && failed) scheme.error else scheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(10.dp))
        AppSwitch(enabled && configured, onCheckedChange = null, enabled = configured)
    }
}

@Composable
private fun KeyField(label: String, value: String, helpUrl: String, onSave: (String) -> Unit) {
    val context = LocalContext.current
    var text by remember(value) { mutableStateOf(value) }
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.trim() },
            label = { Text(label) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(helpUrl))) } }) {
                Text(tr("Как да взема ключ"))
            }
            Spacer(Modifier.weight(1f))
            if (text != value) TextButton(onClick = { onSave(text) }) { Text(tr("Запази")) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoriesPage(s: Settings, update: Update) {
    FlowRow(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Category.entries.forEach { c ->
            ChoiceChip(
                selected = c in s.enabledCategories,
                onClick = {
                    update {
                        val set = if (c in it.enabledCategories) it.enabledCategories - c else it.enabledCategories + c
                        it.copy(enabledCategories = set.ifEmpty { setOf(c) })
                    }
                },
                label = { Text(c.label) },
            )
        }
    }
    Hint(
        tr("Bing, Spotlight и Wikimedia не посочват категория – тя се разпознава по описанието на ") +
            tr("снимката и не е 100% точна. Снимки без разпозната категория се показват винаги. ") +
            tr("NASA е винаги „Космос“; Unsplash и Pexels търсят точно по категория."),
    )
}

// ---------------------------------------------------------------- when and where

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FrequencyPage(s: Settings, update: Update) {
    var showTime by remember { mutableStateOf(false) }
    OptionCard(
        tr("Веднъж дневно"), tr("Винаги в един и същ час"), s.frequency == FrequencyMode.DAILY,
        { update { it.copy(frequency = FrequencyMode.DAILY) } },
        leading = { IconTile(R.drawable.ic_s_often, Tint.ORANGE) },
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp)) {
            // The time itself is the button that changes it.
            Surface(
                onClick = { showTime = true },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Час на смяната"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(Format.minuteOfDay(s.dailyMinuteOfDay), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = SelectedOrange, modifier = Modifier.size(20.dp))
                }
            }
            Text(tr("На всеки:"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 2.dp, top = 12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
                listOf(1, 2, 3, 7, 14).forEach { d ->
                    ChoiceChip(selected = s.everyDays == d, onClick = { update { it.copy(everyDays = d) } }, label = { Text(if (d == 1) tr("1 ден") else tr("{0} дни", d)) })
                }
            }
        }
    }
    OptionCard(
        tr("На всеки няколко часа"), tr("Нова снимка няколко пъти на ден"), s.frequency == FrequencyMode.INTERVAL,
        { update { it.copy(frequency = FrequencyMode.INTERVAL) } },
        leading = { IconTile(R.drawable.ic_s_interval, Tint.PURPLE) },
    ) {
        FlowRow(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
            listOf(1, 2, 3, 6, 12).forEach { h ->
                ChoiceChip(selected = s.intervalHours == h, onClick = { update { it.copy(intervalHours = h) } }, label = { Text(if (h == 1) tr("1 час") else tr("{0} часа", h)) })
            }
        }
    }
    Hint(tr("„Задръж“ на главния екран (или ключът „Автоматична смяна“ горе) спира смяната, докато не я пуснеш пак."))
    if (showTime) {
        TimeDialog(tr("Час на смяната"), s.dailyMinuteOfDay, onDismiss = { showTime = false }) { m ->
            update { it.copy(dailyMinuteOfDay = m) }
            showTime = false
        }
    }
}

@Composable
private fun ColumnScope.TargetPage(s: Settings, update: Update) {
    listOf(
        Triple(WallpaperTarget.HOME, tr("Начален екран"), tr("Зад иконите на приложенията")),
        Triple(WallpaperTarget.LOCK, tr("Заключен екран"), tr("Когато телефонът е заключен")),
        Triple(WallpaperTarget.BOTH, tr("И двата"), tr("Начален и заключен екран")),
    ).forEach { (target, title, text) ->
        OptionCard(
            title, text, s.target == target, { update { it.copy(target = target) } },
            leading = { Box(Modifier.width(62.dp), contentAlignment = Alignment.Center) { ScreensPicture(target, Modifier.height(54.dp)) } },
            details = if (target != WallpaperTarget.BOTH) null else {
                {
                    SwitchLine(tr("Различни снимки на двата екрана"), tr("При всяка смяна заключеният екран получава друга снимка"), s.lockDifferent) { v ->
                        update { it.copy(lockDifferent = v) }
                    }
                }
            },
        )
    }
    Reveal(s.target != WallpaperTarget.HOME) {
        Hint(tr("Ако телефонът ти сам сменя заключения екран (напр. „Динамичен заключен екран“ на Samsung или „Карусел“ на Xiaomi), той ще бъде заменен от тази снимка."))
    }
}

/**
 * Two small phones – the home screen with its icons and the lock screen with its clock; the ones
 * that get the wallpaper are in colour.
 */
@Composable
internal fun ScreensPicture(target: WallpaperTarget, modifier: Modifier = Modifier) {
    val off = MaterialTheme.colorScheme.outline
    val home by animateColorAsState(if (target != WallpaperTarget.LOCK) Color.White else off, label = "home")
    val lock by animateColorAsState(if (target != WallpaperTarget.HOME) Color.White else off, label = "lock")
    Canvas(modifier.aspectRatio(1.12f)) {
        val w = size.height * 0.52f
        val phone = Size(w, size.height)
        val r = CornerRadius(w * 0.24f)
        val line = size.height * 0.035f
        fun frame(x: Float, lit: Boolean) {
            if (lit) {
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFF6B7BFF), Color(0xFFB46BE0), Color(0xFFFF9A3D))),
                    topLeft = Offset(x, 0f), size = phone, cornerRadius = r,
                )
            } else {
                drawRoundRect(
                    off.copy(alpha = 0.7f), topLeft = Offset(x + line / 2, line / 2),
                    size = Size(phone.width - line, phone.height - line), cornerRadius = r, style = Stroke(line),
                )
            }
        }
        // The home screen: two rows of icons at the bottom.
        frame(0f, target != WallpaperTarget.LOCK)
        val cell = w / 4f
        val icon = w * 0.17f
        for (row in 0..1) for (col in 0..2) {
            drawRoundRect(
                home, topLeft = Offset(cell * (col + 1) - icon / 2, size.height * (0.63f + row * 0.16f)),
                size = Size(icon, icon), cornerRadius = CornerRadius(icon * 0.35f),
            )
        }
        // The lock screen: the clock at the top, a line of text under it.
        val x = size.width - w
        frame(x, target != WallpaperTarget.HOME)
        drawRoundRect(lock, topLeft = Offset(x + w * 0.24f, size.height * 0.2f), size = Size(w * 0.52f, size.height * 0.1f), cornerRadius = CornerRadius(line))
        drawRoundRect(lock, topLeft = Offset(x + w * 0.34f, size.height * 0.36f), size = Size(w * 0.32f, size.height * 0.045f), cornerRadius = CornerRadius(line))
        drawCircle(lock, radius = w * 0.1f, center = Offset(x + w / 2, size.height * 0.84f))
    }
}

/** "Според часа, сезона и времето": all three optional; the usual picture comes when nothing suits. */
@Composable
private fun RulesPage(vm: MainViewModel, s: Settings, update: Update) {
    Hint(
        tr("Подходяща снимка идва първа при всяка смяна. Ако няма подходяща, идва обикновената. Любимите и скритите се спазват както досега."),
        Modifier.padding(bottom = 4.dp),
    )
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))) {
        ToggleRow(
            R.drawable.ic_s_often, Tint.ORANGE, tr("Снимки според часа"), tr("Сутрин едни, вечер други"),
            s.timeRules, first = true,
            details = {
                DayPart.entries.forEach { part ->
                    DayPartRow(part, PictureRules.categoryFor(s, part)) { c ->
                        update {
                            when (part) {
                                DayPart.MORNING -> it.copy(morningCategory = c)
                                DayPart.DAY -> it.copy(dayCategory = c)
                                DayPart.EVENING -> it.copy(eveningCategory = c)
                                DayPart.NIGHT -> it.copy(nightCategory = c)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            },
        ) { v -> update { it.copy(timeRules = v) } }
        ToggleRow(
            R.drawable.ic_s_season, Tint.GREEN, tr("Според сезона"), tr("Зиме – сняг и планини, лете – море и плажове"),
            s.seasonRules,
        ) { v -> update { it.copy(seasonRules = v) } }
        ToggleRow(
            R.drawable.ic_s_weather, Tint.BLUE, tr("Според времето навън"), tr("Дъжд – уютни снимки, слънце – ярки, сняг – зимни"),
            s.weatherRules, note = tr("По избор · ползва интернет и твоя град"),
            details = { CityField(vm, s, update) },
        ) { v -> update { it.copy(weatherRules = v) } }
    }
}

@Composable
private fun CityField(vm: MainViewModel, s: Settings, update: Update) {
    var city by remember { mutableStateOf(s.weatherCity) }
    var now by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(s.weatherCity) {
        if (s.weatherCity.isNotBlank()) vm.checkWeather(s.weatherCity) { now = it ?: tr("не намирам града") }
    }
    Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
        OutlinedTextField(
            value = city,
            onValueChange = { city = it.take(40) },
            label = { Text(tr("Твоят град")) },
            placeholder = { Text(tr("напр. София")) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    s.weatherCity.isBlank() -> tr("Напиши града си и натисни „Запази“.")
                    now == null -> tr("Проверявам времето…")
                    else -> tr("Сега в {0}: {1}", s.weatherCity, now)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = 6.dp),
            )
            TextButton(onClick = {
                now = null
                update { it.copy(weatherCity = city.trim()) }
            }, enabled = city.trim() != s.weatherCity) { Text(tr("Запази")) }
        }
    }
}

@Composable
private fun DayPartRow(part: DayPart, category: Category?, onSelect: (Category?) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 70.dp, end = 14.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(part.label, style = MaterialTheme.typography.bodyLarge)
            Text(part.hours, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box {
            ChoiceChip(selected = category != null, onClick = { menu = true }, label = { Text((category?.label ?: tr("Без значение")) + " ▾", maxLines = 1, softWrap = false) })
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(18.dp)) {
                DropdownMenuItem(text = { Text(tr("Без значение")) }, onClick = {
                    menu = false
                    onSelect(null)
                })
                Category.entries.forEach { c ->
                    DropdownMenuItem(text = { Text(c.label) }, onClick = {
                        menu = false
                        onSelect(c)
                    })
                }
            }
        }
    }
}

// ---------------------------------------------------------------- system

@Composable
private fun NetworkPage(s: Settings, phone: PhoneState, update: Update) {
    OptionCard(
        tr("Wi-Fi и мобилни данни"), tr("Нови снимки идват навсякъде"), !s.wifiOnly, { update { it.copy(wifiOnly = false) } },
        leading = { IconTile(R.drawable.ic_s_data, Tint.BLUE) },
    )
    OptionCard(
        tr("Само Wi-Fi"), tr("Пази мобилните ти данни"), s.wifiOnly, { update { it.copy(wifiOnly = true) } },
        leading = { IconTile(R.drawable.ic_s_download, Tint.TEAL) },
    )
    Hint(tr("Изтеглят се по 1–2 MB на снимка. Готовите снимки се сменят и без интернет."))
    if (phone.dataSaver && !s.wifiOnly) {
        val context = LocalContext.current
        StatusCard(
            ok = false,
            title = tr("„Пестене на данни“ е включено"),
            text = tr("Телефонът спира мобилните данни за приложенията на заден план. Разреши ги за Дневен тапет."),
            action = tr("Разреши") to { Power.openDataSaverSettings(context) },
        )
    }
}

@Composable
private fun ReliabilityPage(st: LibraryState, phone: PhoneState, next: Long?, onLog: () -> Unit) {
    val context = LocalContext.current
    StatusCard(
        ok = phone.unrestricted,
        title = if (phone.unrestricted) tr("Батерия: без ограничения") else tr("Батерия: оптимизирана"),
        text = if (phone.unrestricted) tr("Системата няма да спира смяната.") else tr("Телефонът може да спре приложението и да пропусне смяната."),
        action = if (phone.unrestricted) null else (tr("Разреши") to { Power.requestUnrestricted(context) }),
    )
    StatusCard(
        ok = phone.exact,
        title = if (phone.exact) tr("Точни аларми: разрешени") else tr("Точни аларми: забранени"),
        text = if (phone.exact) tr("Смяната става точно в избрания час.") else tr("Смяната може да закъснее (наваксва при първа възможност)."),
        action = if (phone.exact) null else (tr("Разреши") to { Power.openExactAlarmSettings(context) }),
    )
    if (phone.unusedPause != null) {
        val off = phone.unusedPause == false
        StatusCard(
            ok = off,
            title = if (off) tr("Пауза при неизползване: изключена") else tr("Пауза при неизползване: включена"),
            text = if (off) tr("Android няма да спре приложението, ако дълго не го отваряш.")
            else tr("Ако не отваряш приложението няколко месеца, Android може да го спре. Изключи „Пауза на активността, ако не се използва“."),
            action = if (off) null else (tr("Изключи") to { Power.openUnusedAppSettings(context) }),
        )
    }
    VendorSteps()
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Fact(tr("Последна смяна"), Format.moment(st.lastChangeAt))
            Fact(tr("Последна автоматична"), Format.moment(st.lastAutoChangeAt))
            Fact(tr("Следваща планирана"), next?.let(Format::moment) ?: "—")
        }
    }
    TextButton(onClick = onLog) { Text(tr("Дневник на събитията")) }
}

/** "Последна смяна ………… днес 07:30". */
@Composable
private fun Fact(name: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VendorSteps() {
    val context = LocalContext.current
    val vendor = remember { Power.vendor() }
    var showAll by remember { mutableStateOf(false) }
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("За твоя телефон: {0}", vendor.label), style = MaterialTheme.typography.titleMedium)
            Text(Power.steps(vendor), style = MaterialTheme.typography.bodySmall)
            Text(
                tr("Не натискай „Принудително спиране“ за приложението – това спира и графика до следващото му отваряне. ") +
                    tr("Имената на менютата се различават според марката и версията."),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { Power.openBatterySettings(context) }) { Text(tr("Батерия")) }
                if (Power.hasAutoStartScreen()) {
                    OutlinedButton(onClick = { if (!Power.openAutoStartSettings(context)) Power.openAppDetails(context) }) { Text(tr("Автоматично стартиране")) }
                }
                TextButton(onClick = { Power.openAppDetails(context) }) { Text(tr("За приложението")) }
            }
            TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) tr("Скрий другите марки") else tr("Други марки телефони")) }
            Reveal(showAll) {
                Power.Vendor.entries.filter { it != vendor }.forEach { v ->
                    Text(v.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                    Text(Power.steps(v), style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { Power.openUrl(context, "https://dontkillmyapp.com/") }) { Text(tr("Още съвети: dontkillmyapp.com")) }
            }
        }
    }
}

@Composable
private fun MemoryPage(vm: MainViewModel, st: LibraryState, cache: Long) {
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(if (cache < 0) "…" else Format.megabytes(cache), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.alignByBaseline())
                Spacer(Modifier.width(8.dp))
                Text(tr("заети"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.alignByBaseline())
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Count(st.queue.size, tr("готови"), Modifier.weight(1f))
                Count(st.history.size, tr("в историята"), Modifier.weight(1f))
                Count(st.favorites.size, tr("любими"), Modifier.weight(1f))
            }
        }
    }
    Hint(tr("Пазят се до 5 готови снимки, 30 в историята и всички любими."))
    Button(
        onClick = vm::prepareNow,
        colors = ButtonDefaults.buttonColors(containerColor = SelectedOrange, contentColor = OnSelectedOrange),
        modifier = Modifier.fillMaxWidth().height(50.dp),
    ) { Text(tr("Изтегли нови сега")) }
    OutlinedButton(onClick = vm::clearQueue, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(tr("Изчисти готовите")) }
}

@Composable
private fun Count(n: Int, label: String, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier) {
        Column(Modifier.padding(vertical = 12.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$n", style = MaterialTheme.typography.titleLarge)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutPage(vm: MainViewModel, s: Settings, update: Update, onLog: () -> Unit) {
    val context = LocalContext.current
    val newVersion by vm.updateAvailable.collectAsStateWithLifecycle()
    val updateState by vm.updateState.collectAsStateWithLifecycle()
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            val logo = remember { runCatching { context.packageManager.getApplicationIcon(context.packageName).toBitmap(192, 192).asImageBitmap() }.getOrNull() }
            if (logo != null) {
                Image(logo, contentDescription = null, modifier = Modifier.size(60.dp).clip(RoundedCornerShape(18.dp)))
                Spacer(Modifier.width(16.dp))
            }
            Column {
                Text(tr("Дневен тапет"), style = MaterialTheme.typography.titleLarge)
                Text(tr("Версия {0}", BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    val r = newVersion
    if (r != null) {
        Button(
            onClick = vm::installUpdate,
            enabled = updateState != MainViewModel.UpdateState.Downloading,
            colors = ButtonDefaults.buttonColors(containerColor = SelectedOrange, contentColor = OnSelectedOrange),
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) { Text(if (updateState == MainViewModel.UpdateState.Downloading) tr("Изтеглям…") else tr("Обнови до {0}", r.version)) }
    } else {
        OutlinedButton(onClick = { vm.checkForUpdate(manual = true) }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(tr("Провери сега")) }
    }
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        SwitchLine(tr("Проверявай за нова версия"), tr("Проверява при всяко отваряне и пита, ако има нова"), s.checkUpdates) { v -> update { it.copy(checkUpdates = v) } }
    }
    Hint(
        tr("Без реклами, акаунти и проследяване. Приложението се свързва само с източниците на снимки ") +
            tr("и с GitHub, за да провери за нова версия. Снимките са собственост на авторите си и се ползват само като личен тапет."),
    )
    TextButton(onClick = onLog) { Text(tr("Дневник на събитията")) }
}

@Composable
private fun LanguagePage(vm: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AppLanguage.entries.forEach { lang ->
        OptionCard(
            lang.nativeName, null, lang == I18n.language,
            {
                onDismiss()
                context.findActivityForLanguage()?.let { vm.setLanguage(lang, it) }
            },
            leading = {
                val tint = if (lang == AppLanguage.BG) Tint.GREEN else Tint.BLUE
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(tint.brush), contentAlignment = Alignment.Center) {
                    Text(lang.code.uppercase(), color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
            },
        )
    }
    Hint(tr("Приложението се рестартира, за да смени езика."))
}

/** A line with a switch inside a card. */
@Composable
private fun SwitchLine(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        AppSwitch(checked, onCheckedChange = null)
    }
}

@Composable
private fun LogDialog(log: List<LogEntry>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Събития")) },
        text = {
            LazyColumn(Modifier.height(420.dp)) {
                val entries = log.asReversed()
                if (entries.isEmpty()) item { Text(tr("Още няма събития.")) }
                items(entries.size) { i ->
                    val e = entries[i]
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(Format.moment(e.at), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(e.message, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Затвори")) } },
    )
}

private tailrec fun android.content.Context.findActivityForLanguage(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivityForLanguage()
    else -> null
}

// ---------------------------------------------------------------- the user's name

/** Kept only with "Запази"; an empty field takes the name out of the greetings. */
@Composable
private fun ColumnScope.NamePage(s: Settings, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(s.userName) }
    val name = PersonName.clean(text)
    NameForm(text, { text = it }, onDone = { onSave(name) })
    Button(
        onClick = { onSave(name) },
        enabled = name != s.userName,
        modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(52.dp),
    ) { Text(if (name.isEmpty() && s.userName.isNotEmpty()) tr("Премахни името") else tr("Запази")) }
}
