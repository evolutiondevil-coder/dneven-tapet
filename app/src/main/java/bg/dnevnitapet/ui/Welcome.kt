package bg.dnevnitapet.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.update.ReleaseNotes
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

/** Words of the daily greeting. Pure logic, unit-tested. */
object Greeting {
    fun phrase(hour: Int): String = when (hour) {
        in 5..11 -> tr("Добро утро")
        in 12..17 -> tr("Добър ден")
        else -> tr("Добър вечер")
    }

    /** "Добър ден" → "Добър ден, Иван" (just the phrase when there is no name). */
    fun named(phrase: String, name: String): String = if (name.isBlank()) phrase else "$phrase, $name"

    /** "Петък, 20 ноември". */
    fun date(day: LocalDate): String =
        day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", bg.dnevnitapet.i18n.I18n.locale)).replaceFirstChar { it.uppercase() }

    /** The short phrases for opening the app at [time]: by the time of day, the day of the week, and general ones. */
    fun openPhrases(time: java.time.LocalDateTime): List<String> {
        val byTime = when (time.hour) {
            in 5..11 -> listOf(tr("Добро утро"), tr("Приятна сутрин"))
            in 12..17 -> listOf(tr("Добър ден"), tr("Хубав ден"))
            in 18..21 -> listOf(tr("Добър вечер"), tr("Хубава вечер"))
            else -> listOf(tr("Лека нощ"), tr("Спокойна нощ"))
        }
        val day = when (time.dayOfWeek!!) {
            java.time.DayOfWeek.MONDAY -> tr("Приятен понеделник")
            java.time.DayOfWeek.TUESDAY -> tr("Приятен вторник")
            java.time.DayOfWeek.WEDNESDAY -> tr("Приятна сряда")
            java.time.DayOfWeek.THURSDAY -> tr("Приятен четвъртък")
            java.time.DayOfWeek.FRIDAY -> tr("Приятен петък")
            java.time.DayOfWeek.SATURDAY -> tr("Приятна събота")
            java.time.DayOfWeek.SUNDAY -> tr("Приятна неделя")
        }
        // At night the day's wish sounds odd.
        val days = if (time.hour in 5..21) listOf(day) else emptyList()
        return byTime + days + listOf(tr("Здравей отново"), tr("Радвам се да те видя"))
    }

    /** One phrase for this opening, never the same as the last one. */
    fun openPhrase(time: java.time.LocalDateTime, last: String?, random: kotlin.random.Random = kotlin.random.Random.Default): String =
        openPhrases(time).filter { it != last }.random(random)
}

private class WelcomePage(val icon: ImageVector, val title: String, val text: String)

private val pages = listOf(
    WelcomePage(
        Icons.Outlined.Image, tr("Нов тапет всеки ден"),
        tr("Всяка сутрин слагам нова красива снимка – от Bing, Windows Spotlight, Wikimedia и NASA. Не трябва да правиш нищо."),
    ),
    WelcomePage(
        Icons.Outlined.Swipe, tr("Разглеждай и избирай"),
        tr("Плъзгай наляво и надясно, за да видиш следващите снимки и историята. „Избери“ слага снимката за тапет, а ♥ я пази в любими."),
    ),
    WelcomePage(
        Icons.Outlined.AutoAwesome, tr("Твои снимки и ефекти"),
        tr("Добави свои снимки от галерията („Моите снимки“), а в Настройки включи панорама, движение при накланяне или по-четливи икони."),
    ),
    WelcomePage(
        Icons.Outlined.BatteryChargingFull, tr("Последна стъпка"),
        tr("Разреши работа на заден план, за да не пропускам смяната. После натисни „Започни“ и ще сложа първата снимка."),
    ),
)

/**
 * First start: four short pages that say what the app does; the last one asks for unrestricted
 * battery use and starts. "Пропусни" jumps to the last page.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WelcomeScreen(name: String, unrestricted: Boolean, busy: Boolean, onAllow: () -> Unit, onStart: () -> Unit) {
    val pager = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val last = pages.lastIndex
    BackHandler(enabled = pager.currentPage > 0) { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
            // Touches must not reach the screen below.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(400.dp)) {
                Image(
                    painterResource(R.mipmap.ic_launcher_background),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0.55f to Color.Transparent, 1f to MaterialTheme.colorScheme.surface),
                    ),
                )
                if (pager.currentPage < last) {
                    Surface(
                        onClick = { scope.launch { pager.animateScrollToPage(last) } },
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Black.copy(alpha = 0.35f),
                        modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp),
                    ) {
                        Text(tr("Пропусни"), color = Color.White, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { i ->
                val page = pages[i]
                Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(page.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(tr("Стъпка {0} от {1}", i + 1, pages.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (i == 0 && name.isNotBlank()) {
                        Text(tr("Приятно ми е, {0}!", name), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(page.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(page.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (i == last) {
                        Spacer(Modifier.height(4.dp))
                        if (unrestricted) {
                            Text(tr("✓ Работа на заден план: разрешена"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                        } else {
                            OutlinedButton(onClick = onAllow) { Text(tr("Разреши работа на заден план")) }
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(pages.size) { i ->
                        Box(
                            Modifier.height(8.dp).width(if (i == pager.currentPage) 24.dp else 8.dp)
                                .background(
                                    if (i == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape,
                                ),
                        )
                    }
                }
                Button(
                    onClick = { if (pager.currentPage < last) scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } else onStart() },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    when {
                        busy -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        pager.currentPage < last -> Text(tr("Напред"), style = MaterialTheme.typography.titleSmall)
                        else -> Text(tr("Започни"), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}

/** Once after every update: what is new in this version. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewSheet(version: String, name: String, items: List<ReleaseNotes.Item>, onOpenSettings: () -> Unit, onDone: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDone, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 22.dp, end = 22.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(tr("Обновено до версия {0}", version), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(Greeting.named(tr("Какво ново"), name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
            }
            items.forEach { item ->
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        if (item.text.isNotBlank()) {
                            Text(item.text.keepDash().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Narrow sides: with a large font the word still fits.
                val sides = PaddingValues(horizontal = 8.dp)
                OutlinedButton(onClick = onOpenSettings, contentPadding = sides, modifier = Modifier.weight(1f).height(50.dp)) { Text(tr("Настройки"), maxLines = 1) }
                Button(onClick = onDone, contentPadding = sides, modifier = Modifier.weight(1f).height(50.dp)) { Text(tr("Супер"), maxLines = 1) }
            }
        }
    }
}

/**
 * The first opening of the day: date, "Добро утро" and today's picture, for about two seconds.
 * A tap closes it earlier.
 */
@Composable
fun DailyGreeting(greeting: String, name: String, date: String, wallpaperLine: String, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 2400, easing = LinearEasing))
        onDone()
    }
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.5f))))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone),
    ) {
        Column(
            Modifier.statusBarsPadding().padding(start = 28.dp, end = 28.dp, top = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(date, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.titleSmall)
            GreetingText(greeting, name, TextAlign.Start)
            Text(wallpaperLine, color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyLarge)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier.width(140.dp),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.25f),
            )
            TextButton(onClick = onDone) { Text(tr("Докосни, за да продължиш"), color = Color.White.copy(alpha = 0.85f)) }
        }
    }
}

/** The greeting of an opening in the middle of the picture, on a soft shade: readable over any picture. */
@Composable
internal fun GreetingOverPicture(phrase: String, name: String, alpha: () -> Float) {
    Box(
        Modifier.fillMaxSize().drawWithCache {
            // Across the whole width and with no edge: it looks like a part of the picture.
            val middle = size.height / 2 - 40.dp.toPx()
            val reach = size.height * 0.34f
            val shade = Brush.verticalGradient(
                0f to Color.Transparent, 0.25f to Color.Black.copy(alpha = 0.16f), 0.5f to Color.Black.copy(alpha = 0.40f),
                0.75f to Color.Black.copy(alpha = 0.16f), 1f to Color.Transparent,
                startY = middle - reach, endY = middle + reach,
            )
            // Drawn straight on the picture. (A layer as big as the screen, only to fade it, is heavy
            // for the phone, and the Android 15 emulator fell over at it.)
            onDrawBehind { drawRect(shade, Offset(0f, middle - reach), Size(size.width, reach * 2), alpha = alpha().coerceIn(0f, 1f)) }
        },
    ) {
        GreetingText(
            phrase, name, TextAlign.Center,
            Modifier.align(Alignment.Center).padding(horizontal = 24.dp).padding(bottom = 80.dp).graphicsLayer { this.alpha = alpha() },
        )
    }
}

/** A greeting over the picture: the phrase light, and under it the name, large – it is what matters. */
@Composable
internal fun GreetingText(phrase: String, name: String, align: TextAlign, modifier: Modifier = Modifier) {
    val shadow = Shadow(Color.Black.copy(alpha = 0.75f), Offset(0f, 2f), 18f)
    if (name.isBlank()) {
        Text(phrase, color = Color.White, style = MaterialTheme.typography.displaySmall.copy(shadow = shadow), fontWeight = FontWeight.Light, textAlign = align, modifier = modifier)
        return
    }
    Column(
        // Read out as one sentence.
        modifier.clearAndSetSemantics { contentDescription = Greeting.named(phrase, name) },
        horizontalAlignment = if (align == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Text("$phrase,", color = Color.White, style = MaterialTheme.typography.headlineMedium.copy(shadow = shadow), fontWeight = FontWeight.Light, textAlign = align)
        // A long name still fits on one line.
        val size = when {
            name.length <= 8 -> 52.sp
            name.length <= 12 -> 40.sp
            else -> 30.sp
        }
        Text(name, color = Color.White, style = MaterialTheme.typography.displayMedium.copy(shadow = shadow, fontSize = size, lineHeight = size * 1.15f), fontWeight = FontWeight.Bold, textAlign = align)
    }
}
