package bg.dnevnitapet.ui

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bg.dnevnitapet.R
import bg.dnevnitapet.i18n.I18n
import bg.dnevnitapet.i18n.tr
import bg.dnevnitapet.work.DayInfo
import bg.dnevnitapet.work.Holiday
import bg.dnevnitapet.work.Holidays
import bg.dnevnitapet.work.Mark
import bg.dnevnitapet.work.PlanKind
import bg.dnevnitapet.work.Preset
import bg.dnevnitapet.work.Shift
import bg.dnevnitapet.work.Span
import bg.dnevnitapet.work.WorkCalendar
import bg.dnevnitapet.work.WorkPlan
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max

/** Opens "Работен график" (the shortcut on the app's icon and the one on the home screen). */
const val ACTION_OPEN_WORK = "bg.dnevnitapet.OPEN_WORK"

private val NightColor = Color(0xFF5865D6)
private val VacationColor = Color(0xFF1FA593)
private val SickColor = Color(0xFFE5566A)

/** The words and times of the schedule, shared by the screen and the "Днес" card. */
object WorkText {
    fun mark(m: Mark?): String = when (m) {
        Mark.DAY -> tr("Дневна смяна")
        Mark.NIGHT -> tr("Нощна смяна")
        Mark.WORK -> tr("Работен ден")
        Mark.OFF -> tr("Почивка")
        Mark.VACATION -> tr("Отпуск")
        Mark.SICK -> tr("Болничен")
        null -> ""
    }

    fun time(minutes: Int) = "%02d:%02d".format(minutes / 60 % 24, minutes % 60)

    /** "07:00–19:00". */
    fun range(s: Span): String = "${time(s.from)}–${time(s.to)}"

    /** "12 ч", "10 ч 30 мин", "45 мин". */
    fun length(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            m == 0 -> tr("{0} ч", h)
            h == 0 -> tr("{0} мин", m)
            else -> tr("{0} ч {1} мин", h, m)
        }
    }

    /** Hours of a month as a number: "180", "172,5" (Bulgarian) or "172.5". */
    fun hoursNumber(minutes: Int): String =
        java.text.DecimalFormat("0.##", java.text.DecimalFormatSymbols.getInstance(I18n.locale)).format(minutes / 60.0)

    fun holiday(h: Holiday): String = if (h.moved) tr("Почивен ден вместо „{0}“", tr(h.name)) else tr(h.name)

    fun date(d: LocalDate): String =
        d.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", I18n.locale)).replaceFirstChar { it.uppercase() }

    fun month(ym: YearMonth): String {
        val full = ym.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, I18n.locale)
        val name = if (full.firstOrNull()?.isDigit() == true) ym.month.getDisplayName(java.time.format.TextStyle.FULL, I18n.locale) else full
        return name.replaceFirstChar { it.uppercase() } + " " + ym.year
    }

    /** "Днес: дневна смяна · 07:00–19:00" / "Днес почиваш – Коледа". */
    fun today(plan: WorkPlan, d: DayInfo): String = when {
        d.works -> tr("Днес: {0}", mark(d.mark).lowercase(I18n.locale)) + (d.times?.let { " · " + range(it) } ?: "")
        d.mark == Mark.VACATION -> tr("Днес си в отпуск")
        d.mark == Mark.SICK -> tr("Днес си в болничен")
        d.holiday != null -> tr("Днес почиваш – {0}", holiday(d.holiday))
        else -> tr("Днес почиваш")
    }

    /** "Утре: дневна смяна" / "Утре почиваш". */
    fun tomorrow(plan: WorkPlan, d: DayInfo): String = when {
        d.works -> tr("Утре: {0}", mark(d.mark).lowercase(I18n.locale)) + (d.times?.let { " " + tr("от {0}", time(it.from)) } ?: "")
        d.mark == Mark.VACATION -> tr("Утре си в отпуск")
        d.mark == Mark.SICK -> tr("Утре си в болничен")
        else -> tr("Утре почиваш")
    }

    /** "Следваща смяна: петък, 11 декември, 07:00". */
    fun next(plan: WorkPlan, today: LocalDate): String? {
        val n = WorkCalendar.nextWork(plan, today.plusDays(1), today) ?: return null
        val start = n.times?.let { ", " + time(it.from) }.orEmpty()
        val whenText = when (ChronoUnit.DAYS.between(today, n.date)) {
            1L -> tr("утре")
            2L -> tr("вдругиден")
            else -> date(n.date).replaceFirstChar { it.lowercase() }
        }
        return tr("Следваща смяна: {0}", whenText + start)
    }
}

@Composable
private fun markColor(m: Mark?): Color? = when (m) {
    Mark.DAY -> SelectedOrange
    Mark.WORK -> MaterialTheme.colorScheme.primaryContainer
    Mark.NIGHT -> NightColor
    Mark.VACATION -> VacationColor
    Mark.SICK -> SickColor
    else -> null
}

@Composable
private fun markText(m: Mark?): Color = when (m) {
    Mark.DAY -> OnSelectedOrange
    Mark.WORK -> MaterialTheme.colorScheme.onPrimaryContainer
    Mark.NIGHT, Mark.VACATION, Mark.SICK -> Color.White
    else -> MaterialTheme.colorScheme.onSurface
}

/**
 * "Работен график": a month calendar of the work shifts – 2/2 by 12 hours, Monday to Friday or any
 * cycle – with Bulgaria's official holidays (Easter included) and the days off moved from weekends.
 * Tap the first work day once and the whole schedule fills itself up to the end of next year.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkScreen(vm: MainViewModel, onBack: () -> Unit) {
    val plan by vm.workPlan.collectAsStateWithLifecycle()
    val today = remember { LocalDate.now() }
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var setup by remember { mutableStateOf(false) }
    // A cycle waiting for its first work day (tapped on the calendar).
    var picking by remember { mutableStateOf<WorkPlan?>(null) }
    var openDay by remember { mutableStateOf<LocalDate?>(null) }
    // After the schedule is made: a wave of colour spreads from the tapped day.
    var wave by remember { mutableStateOf<Pair<LocalDate, Long>?>(null) }
    // The logo's opening animation (once per start of the app); the days cascade in after it.
    var intro by remember { mutableStateOf(!vm.workIntroShown) }

    // A year back (to look up past shifts) to the end of next year; the same range whatever the schedule.
    val first = remember { YearMonth.from(today).minusMonths(12) }
    val last = YearMonth.from(WorkCalendar.until(today))
    val months = (ChronoUnit.MONTHS.between(first, last) + 1).toInt().coerceAtLeast(1)
    val start = ChronoUnit.MONTHS.between(first, YearMonth.from(today)).toInt().coerceIn(0, months - 1)
    val pager = rememberPagerState(initialPage = start, pageCount = { months })
    val shown = first.plusMonths(pager.currentPage.toLong())

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WorkEmblem(34.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(tr("Работно време"))
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Назад")) } },
                actions = {
                    if (plan.active) {
                        IconButton(onClick = { setup = true }) { Icon(Icons.Outlined.Edit, contentDescription = tr("Промени графика")) }
                    }
                    if (ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
                        IconButton(onClick = { pinShortcut(context) }) {
                            Icon(Icons.Outlined.AddToHomeScreen, contentDescription = tr("Икона на началния екран"))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "status") {
                    if (plan.active) StatusCard(plan, today) else IntroCard(onStart = { setup = true })
                }
                item(key = "month") {
                    MonthHeader(
                        title = WorkText.month(shown),
                        canBack = pager.currentPage > 0,
                        canForward = pager.currentPage < months - 1,
                        onToday = if (shown != YearMonth.from(today)) ({ scope.launch { pager.animateScrollToPage(start) } }) else null,
                        onBack = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                        onForward = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    )
                }
                item(key = "calendar") {
                    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
                            WeekdayRow()
                            HorizontalPager(state = pager, verticalAlignment = Alignment.Top) { page ->
                                MonthGrid(
                                    ready = !intro,
                                    plan = picking ?: plan,
                                    ym = first.plusMonths(page.toLong()),
                                    today = today,
                                    wave = wave,
                                    picking = picking != null,
                                    onDay = { d ->
                                        val waiting = picking
                                        if (waiting != null) {
                                            vm.saveWorkPlan(waiting.copy(anchor = d.toString(), overrides = emptyMap(), dayTimes = emptyMap()))
                                            picking = null
                                            wave = d to System.currentTimeMillis()
                                            scope.launch {
                                                snackbar.showSnackbar(tr("Готово – графикът е до {0}", Format.date(WorkCalendar.until(today).toString())))
                                            }
                                        } else {
                                            openDay = d
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                item(key = "legend") { Legend(plan) }
                if (plan.active) item(key = "summary") { MonthSummary(plan, shown, today) }
                item(key = "holidays") { MonthHolidays(plan, shown, today) }
            }

            // Choosing the first work day: a clear hint at the bottom.
            AnimatedVisibility(
                visible = picking != null,
                enter = slideInVertically(tween(320, easing = EmphasizedDecelerate)) { it } + fadeIn(),
                exit = slideOutVertically(tween(200, easing = EmphasizedAccelerate)) { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shadowElevation = 8.dp,
                    modifier = Modifier.navigationBarsPadding().padding(16.dp).fillMaxWidth(),
                ) {
                    Row(Modifier.padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.TouchApp, contentDescription = null, tint = SelectedOrange)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tr("Докосни първия работен ден"), style = MaterialTheme.typography.titleSmall)
                            Text(tr("Останалото се попълва само"), style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { picking = null }) { Text(tr("Отказ"), color = SelectedOrange) }
                    }
                }
            }
        }
    }

    if (intro) {
        WorkIntro(onDone = {
            intro = false
            vm.workIntroShown = true
        })
    }

    if (setup) {
        PlanSheet(
            current = plan,
            onDismiss = { setup = false },
            onWeekdays = { p ->
                setup = false
                // From shifts to Monday–Friday: the days changed for the shifts do not fit any more.
                vm.saveWorkPlan(if (plan.kind == PlanKind.WEEKDAYS) p else p.copy(overrides = emptyMap(), dayTimes = emptyMap()))
                wave = today to System.currentTimeMillis()
            },
            onPickFirstDay = { p ->
                setup = false
                picking = p
                scope.launch { pager.animateScrollToPage(start) }
            },
            onSaveSame = { p ->
                setup = false
                vm.saveWorkPlan(p)
            },
            onDelete = {
                setup = false
                vm.saveWorkPlan(WorkPlan())
            },
        )
    }
    openDay?.let { d -> DaySheet(vm, plan, d, today, onDismiss = { openDay = null }) }
}

/** A tap away from the schedule: its own icon on the home screen. */
private fun pinShortcut(context: Context) {
    val intent = Intent(context, MainActivity::class.java).setAction(ACTION_OPEN_WORK)
    val info = ShortcutInfoCompat.Builder(context, "work")
        .setShortLabel(tr("График"))
        .setLongLabel(tr("Работно време"))
        .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_work))
        .setIntent(intent)
        .build()
    runCatching { ShortcutManagerCompat.requestPinShortcut(context, info, null) }
}

@Composable
private fun IntroCard(onStart: () -> Unit) {
    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WorkEmblem(88.dp, elevation = 6.dp)
            Text(tr("Направи своя работен график"), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                tr("Избери вида – 2/2, понеделник–петък или друг – и докосни първия работен ден. Графикът се попълва сам до края на следващата година."),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Button(
                onClick = onStart,
                colors = ButtonDefaults.buttonColors(containerColor = SelectedOrange, contentColor = OnSelectedOrange),
                modifier = Modifier.padding(top = 6.dp),
            ) { Text(tr("Започни")) }
        }
    }
}

/** Today at a glance: on shift or free, and when the next shift is. */
@Composable
private fun StatusCard(plan: WorkPlan, today: LocalDate) {
    val d = WorkCalendar.day(plan, today, today)
    val working = d.works
    val brush = if (working) {
        Brush.linearGradient(listOf(SelectedOrange, Color(0xFFFF7A59)))
    } else {
        Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surfaceContainer))
    }
    val ink = if (working) OnSelectedOrange else MaterialTheme.colorScheme.onSurface
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(brush).padding(20.dp)) {
        AnimatedContent(targetState = WorkText.today(plan, d), label = "today") { line ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(WorkText.date(today), style = MaterialTheme.typography.labelLarge, color = ink.copy(alpha = 0.75f))
                Text(line, style = MaterialTheme.typography.headlineSmall, color = ink)
                val next = WorkText.next(plan, today)
                if (next != null) Text(next, style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.85f))
            }
        }
    }
}

@Composable
private fun MonthHeader(
    title: String,
    canBack: Boolean,
    canForward: Boolean,
    onToday: (() -> Unit)?,
    onBack: () -> Unit,
    onForward: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AnimatedContent(
            targetState = title,
            transitionSpec = {
                (slideInVertically(tween(260, easing = EmphasizedDecelerate)) { it / 2 } + fadeIn(tween(200))) togetherWith
                    (slideOutVertically(tween(160, easing = EmphasizedAccelerate)) { -it / 2 } + fadeOut(tween(120)))
            },
            label = "month",
            modifier = Modifier.weight(1f),
        ) { t ->
            Text(t, style = MaterialTheme.typography.headlineSmall)
        }
        if (onToday != null) {
            TextButton(onClick = onToday) { Text(tr("Днес")) }
        }
        IconButton(onClick = onBack, enabled = canBack) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = tr("Предишен месец")) }
        IconButton(onClick = onForward, enabled = canForward) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = tr("Следващ месец")) }
    }
}

@Composable
private fun WeekdayRow() {
    val first = remember { LocalDate.of(2024, 1, 1) } // a Monday
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        for (i in 0 until 7) {
            val day = first.plusDays(i.toLong())
            val name = day.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT_STANDALONE, I18n.locale).take(2)
            Text(
                name.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelMedium,
                color = if (i >= 5) MaterialTheme.colorScheme.error.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** The month: six weeks of days that cascade in when shown, and a wave of colour after the schedule is made. */
@Composable
private fun MonthGrid(
    ready: Boolean,
    plan: WorkPlan,
    ym: YearMonth,
    today: LocalDate,
    wave: Pair<LocalDate, Long>?,
    picking: Boolean,
    onDay: (LocalDate) -> Unit,
) {
    val firstDay = ym.atDay(1)
    val offset = firstDay.dayOfWeek.value - 1
    val reveal = remember(ym) { Animatable(0f) }
    LaunchedEffect(ym, ready) { if (ready) reveal.animateTo(1f, tween(700, easing = EmphasizedDecelerate)) }
    val waveAnim = remember { Animatable(1f) }
    LaunchedEffect(wave) {
        if (wave != null) {
            waveAnim.snapTo(0f)
            waveAnim.animateTo(1f, tween(1100, easing = Emphasized))
        }
    }
    // Where the wave starts: the tapped day if it is in this month, else the top left.
    val origin = wave?.first?.takeIf { YearMonth.from(it) == ym }?.let { offset + it.dayOfMonth - 1 } ?: 0
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (row in 0 until 6) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (col in 0 until 7) {
                    val index = row * 7 + col
                    val dayNo = index - offset + 1
                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                        if (dayNo in 1..ym.lengthOfMonth()) {
                            val date = ym.atDay(dayNo)
                            val info = WorkCalendar.day(plan, date, today)
                            val distance = max(abs(row - origin / 7), abs(col - origin % 7)).toFloat()
                            DayCell(
                                info = info,
                                isToday = date == today,
                                appear = { ((reveal.value * 1.6f - index * 0.022f) / 0.6f).coerceIn(0f, 1f) },
                                fill = { ((waveAnim.value * 7f - distance) / 1.4f).coerceIn(0f, 1f) },
                                highlight = picking,
                                onClick = { onDay(date) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    info: DayInfo,
    isToday: Boolean,
    appear: () -> Float,
    fill: () -> Float,
    highlight: Boolean,
    onClick: () -> Unit,
) {
    val bg = markColor(info.mark)
    val holidayInk = MaterialTheme.colorScheme.error
    val ink = when {
        bg != null -> markText(info.mark)
        info.holiday != null -> holidayInk
        info.mark == null -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        info.weekend -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
    val ring = MaterialTheme.colorScheme.onSurface
    val label = buildString {
        append(WorkText.date(info.date))
        if (info.mark != null) append(", ").append(WorkText.mark(info.mark))
        info.holiday?.let { append(", ").append(WorkText.holiday(it)) }
    }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                val p = appear()
                alpha = p
                scaleX = 0.8f + 0.2f * p
                scaleY = 0.8f + 0.2f * p
            }
            .clip(RoundedCornerShape(14.dp))
            .then(if (isToday) Modifier.border(2.dp, ring, RoundedCornerShape(14.dp)) else Modifier)
            .then(if (highlight) Modifier.border(1.dp, SelectedOrange.copy(alpha = 0.5f), RoundedCornerShape(14.dp)) else Modifier)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (bg != null) {
            // The colour of the shift grows out from the middle (the wave after making the schedule).
            Box(
                Modifier.fillMaxSize().padding(if (isToday) 3.dp else 0.dp)
                    .graphicsLayer {
                        val f = fill()
                        scaleX = 0.3f + 0.7f * f
                        scaleY = 0.3f + 0.7f * f
                        alpha = f
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                info.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isToday || info.holiday != null) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = ink,
            )
            // Small signs under the number: night, holiday, a hand change or a note.
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(8.dp)) {
                if (info.mark == Mark.NIGHT) Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = Color.White, modifier = Modifier.size(8.dp))
                if (info.holiday != null) Dot(if (bg != null) Color.White else holidayInk)
                if (info.edited || info.timesEdited || info.note.isNotBlank()) Dot(if (bg != null) ink.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Dot(color: Color) {
    Box(Modifier.size(5.dp).clip(CircleShape).background(color))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(plan: WorkPlan) {
    val items = buildList {
        if (plan.kind == PlanKind.CYCLE && Shift.DAY in plan.cycle) add(tr("Дневна") to SelectedOrange)
        if (plan.kind == PlanKind.CYCLE && Shift.NIGHT in plan.cycle) add(tr("Нощна") to NightColor)
        if (plan.kind == PlanKind.WEEKDAYS) add(tr("Работен ден") to MaterialTheme.colorScheme.primaryContainer)
        add(tr("Празник") to MaterialTheme.colorScheme.error)
        if (plan.active) {
            add(tr("Отпуск") to VacationColor)
            add(tr("Болничен") to SickColor)
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(horizontal = 6.dp)) {
        items.forEach { (name, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(6.dp))
                Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The month in numbers: shifts, hours, nights, holidays at work. */
@Composable
private fun MonthSummary(plan: WorkPlan, ym: YearMonth, today: LocalDate) {
    val s = WorkCalendar.month(plan, ym.year, ym.monthValue, today)
    Column {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SummaryTile(s.shifts.toString(), if (plan.kind == PlanKind.WEEKDAYS) tr("работни дни") else tr("смени"), Modifier.weight(1f))
        SummaryTile(WorkText.hoursNumber(s.minutes), tr("часа"), Modifier.weight(1f))
        SummaryTile(s.onHolidays.toString(), tr("на празник"), Modifier.weight(1f))
        if (s.nights > 0) SummaryTile(s.nights.toString(), tr("нощни"), Modifier.weight(1f))
    }
    if (s.vacation > 0 || s.sick > 0) {
        Text(
            listOfNotNull(
                tr("Отпуск: {0} дни", s.vacation).takeIf { s.vacation > 0 },
                tr("Болничен: {0} дни", s.sick).takeIf { s.sick > 0 },
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, start = 6.dp),
        )
    }
    }
}

@Composable
private fun SummaryTile(value: String, label: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp)) {
        AnimatedContent(
            targetState = value,
            transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
            label = "value",
        ) { v -> Text(v, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary) }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** The holidays of the month, and whether you work on them. */
@Composable
private fun MonthHolidays(plan: WorkPlan, ym: YearMonth, today: LocalDate) {
    val list = Holidays.list(ym.year).filter { it.date.monthValue == ym.monthValue }
    if (list.isEmpty()) return
    Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Celebration, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("Празници през месеца"), style = MaterialTheme.typography.titleSmall)
            }
            list.forEachIndexed { i, h ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 64.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                val d = WorkCalendar.day(plan, h.date, today)
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.error.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                        Text(h.date.dayOfMonth.toString(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(WorkText.holiday(h), style = MaterialTheme.typography.bodyMedium)
                        Text(WorkText.date(h.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (plan.active && d.mark != null) {
                        Text(
                            if (d.works) tr("на работа") else tr("почиваш"),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (d.works) SelectedOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ setting up the schedule

private enum class Choice(val preset: Preset?) { TWO_TWO(Preset.TWO_TWO), THREE_THREE(Preset.THREE_THREE), DAY_NIGHT(Preset.DAY_NIGHT), TWO_TWO_NIGHTS(Preset.TWO_DAYS_TWO_NIGHTS), WEEKDAYS(Preset.WEEKDAYS), CUSTOM(null) }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PlanSheet(
    current: WorkPlan,
    onDismiss: () -> Unit,
    onWeekdays: (WorkPlan) -> Unit,
    onPickFirstDay: (WorkPlan) -> Unit,
    onSaveSame: (WorkPlan) -> Unit,
    onDelete: () -> Unit,
) {
    val initial = remember {
        when {
            current.kind == PlanKind.WEEKDAYS -> Choice.WEEKDAYS
            current.kind == PlanKind.CYCLE -> Choice.entries.firstOrNull { it.preset?.cycle == current.cycle } ?: Choice.CUSTOM
            else -> Choice.TWO_TWO
        }
    }
    var choice by remember { mutableStateOf(initial) }
    var custom by remember { mutableStateOf(if (current.kind == PlanKind.CYCLE) current.cycle else Preset.TWO_TWO.cycle!!) }
    var draft by remember { mutableStateOf(current) }
    var timeOf by remember { mutableStateOf<String?>(null) }
    var askDelete by remember { mutableStateOf(false) }
    val cycle = if (choice == Choice.CUSTOM) custom else choice.preset?.cycle
    val weekdays = choice == Choice.WEEKDAYS
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(Modifier.fillMaxWidth()) {
        LazyColumn(
            Modifier.weight(1f, fill = false),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text(tr("Какъв е графикът ти?"), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 4.dp)) }
            items(Choice.entries.size) { i ->
                val c = Choice.entries[i]
                val (title, text) = when (c) {
                    Choice.TWO_TWO -> tr("2/2 · по 12 часа") to tr("Два дни работа, два почивни")
                    Choice.THREE_THREE -> tr("3/3 · по 12 часа") to tr("Три дни работа, три почивни")
                    Choice.DAY_NIGHT -> tr("Ден · нощ · 2 почивни") to tr("Дневна смяна, нощна, после два почивни дни")
                    Choice.TWO_TWO_NIGHTS -> tr("2 дневни · 2 нощни · 4 почивни") to tr("Осемдневен цикъл")
                    Choice.WEEKDAYS -> tr("Понеделник – петък") to tr("Почивни са съботата, неделята и празниците")
                    Choice.CUSTOM -> tr("Свой цикъл") to tr("Подреди дните сам")
                }
                ChoiceCard(title, text, selected = choice == c, cycle = if (c == Choice.CUSTOM) custom else c.preset?.cycle) { choice = c }
            }
            if (choice == Choice.CUSTOM) {
                item { CycleEditor(custom) { custom = it } }
            }
            item { Text(tr("Часове"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 10.dp)) }
            if (weekdays) {
                item { TimeRow(tr("Работни часове"), draft.workFrom, draft.workTo) { timeOf = "work" } }
            } else {
                if (cycle?.contains(Shift.DAY) == true) item { TimeRow(tr("Дневна смяна"), draft.dayFrom, draft.dayTo) { timeOf = "day" } }
                if (cycle?.contains(Shift.NIGHT) == true) item { TimeRow(tr("Нощна смяна"), draft.nightFrom, draft.nightTo) { timeOf = "night" } }
            }
            if (!weekdays) {
                item { Text(tr("Почивам на празници"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 10.dp)) }
                item {
                    Text(
                        tr("На смени обикновено се работи и по празниците. Избери в кои дни не се работи."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val free = listOf(
                    Holidays.NEW_YEAR to tr("1 януари – Нова година"),
                    Holidays.CHRISTMAS to tr("25 декември – Коледа"),
                    Holidays.EASTER to tr("Великден"),
                )
                items(free.size) { i ->
                    val (id, name) = free[i]
                    SwitchLine(name, draft.allHolidaysFree || id in draft.freeHolidays, enabled = !draft.allHolidaysFree) { on ->
                        draft = draft.copy(freeHolidays = if (on) draft.freeHolidays + id else draft.freeHolidays - id)
                    }
                }
                item {
                    SwitchLine(tr("Всички официални празници"), draft.allHolidaysFree) { on -> draft = draft.copy(allHolidaysFree = on) }
                }
            }
        }
        // The actions stay at the bottom, always in sight.
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp)) {
            val samePattern = current.active && ((weekdays && current.kind == PlanKind.WEEKDAYS) || (!weekdays && current.kind == PlanKind.CYCLE && current.cycle == cycle))
            Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (weekdays) {
                            onWeekdays(draft.copy(kind = PlanKind.WEEKDAYS, cycle = emptyList(), anchor = ""))
                        } else {
                            onPickFirstDay(draft.copy(kind = PlanKind.CYCLE, cycle = cycle.orEmpty()))
                        }
                    },
                    enabled = weekdays || (cycle != null && Shift.OFF in cycle && cycle.any { it != Shift.OFF }),
                    colors = ButtonDefaults.buttonColors(containerColor = SelectedOrange, contentColor = OnSelectedOrange),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text(if (weekdays) tr("Готово") else tr("Избери първия работен ден")) }
                if (samePattern) {
                    // Only hours or holidays changed: the days stay where they are.
                    OutlinedButton(onClick = { onSaveSame(draft.copy(kind = current.kind, cycle = current.cycle, anchor = current.anchor)) }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Запази, без да местиш дните"))
                    }
                }
                if (current.active) {
                    TextButton(onClick = { askDelete = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(tr("Изтрий графика"), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        }
    }

    timeOf?.let { which ->
        fun h(a: Int, b: Int) = Span(a * 60, b * 60)
        val (title, initial, usual) = when (which) {
            "day" -> Triple(tr("Дневна смяна"), Span(draft.dayFrom, draft.dayTo), listOf(h(6, 18), h(7, 19), h(8, 20), Span(7 * 60 + 30, 19 * 60 + 30)))
            "night" -> Triple(tr("Нощна смяна"), Span(draft.nightFrom, draft.nightTo), listOf(h(18, 6), h(19, 7), h(20, 8), Span(19 * 60 + 30, 7 * 60 + 30)))
            else -> Triple(tr("Работни часове"), Span(draft.workFrom, draft.workTo), listOf(Span(8 * 60, 16 * 60 + 30), h(8, 17), Span(8 * 60 + 30, 17 * 60 + 30), h(9, 18)))
        }
        TimeRangeDialog(
            title = title,
            note = tr("Завърти колелцата или избери отдолу. Нищо не се запазва, докато не натиснеш „Запази“."),
            initial = initial,
            suggestions = usual.map { WorkText.range(it) to it },
            onDismiss = { timeOf = null },
        ) { s ->
            draft = when (which) {
                "day" -> draft.copy(dayFrom = s.from, dayTo = s.to)
                "night" -> draft.copy(nightFrom = s.from, nightTo = s.to)
                else -> draft.copy(workFrom = s.from, workTo = s.to)
            }
            timeOf = null
        }
    }
    if (askDelete) {
        AlertDialog(
            onDismissRequest = { askDelete = false },
            title = { Text(tr("Да изтрия ли графика?")) },
            text = { Text(tr("Смените и промените по дни се изтриват. Празниците остават в календара.")) },
            confirmButton = { TextButton(onClick = { askDelete = false; onDelete() }) { Text(tr("Изтрий"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { askDelete = false }) { Text(tr("Отказ")) } },
        )
    }
}

@Composable
private fun ChoiceCard(title: String, text: String, selected: Boolean, cycle: List<Shift>?, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) SelectedOrange.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer,
        border = if (selected) BorderStroke(2.dp, SelectedOrange) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(10.dp))
            CyclePreview(cycle)
        }
    }
}

/** The cycle as little squares (or a week for Monday–Friday). */
@Composable
private fun CyclePreview(cycle: List<Shift>?) {
    val days = cycle ?: listOf(Shift.WORK, Shift.WORK, Shift.WORK, Shift.WORK, Shift.WORK, Shift.OFF, Shift.OFF)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        days.take(8).forEach { s ->
            Box(
                Modifier.size(width = 9.dp, height = 18.dp).clip(RoundedCornerShape(3.dp)).background(
                    when (s) {
                        Shift.DAY -> SelectedOrange
                        Shift.NIGHT -> NightColor
                        Shift.WORK -> SelectedOrange.copy(alpha = 0.75f)
                        Shift.OFF -> MaterialTheme.colorScheme.outlineVariant
                    },
                ),
            )
        }
    }
}

/** Your own cycle: tap a day to change it (day → night → off), add or remove days. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CycleEditor(cycle: List<Shift>, onChange: (List<Shift>) -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Докосни ден, за да го смениш: дневна → нощна → почивка"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                cycle.forEachIndexed { i, s ->
                    val (bg, ink, letter) = when (s) {
                        Shift.DAY -> Triple(SelectedOrange, OnSelectedOrange, tr("Д"))
                        Shift.NIGHT -> Triple(NightColor, Color.White, tr("Н"))
                        else -> Triple(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.colorScheme.onSurfaceVariant, "–")
                    }
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(bg).clickable {
                            val next = when (s) {
                                Shift.DAY -> Shift.NIGHT
                                Shift.NIGHT -> Shift.OFF
                                else -> Shift.DAY
                            }
                            onChange(cycle.toMutableList().also { it[i] = next })
                        },
                        contentAlignment = Alignment.Center,
                    ) { Text(letter, color = ink, style = MaterialTheme.typography.titleSmall) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { if (cycle.size > 2) onChange(cycle.dropLast(1)) }, enabled = cycle.size > 2) {
                    Icon(Icons.Outlined.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr("Ден"))
                }
                OutlinedButton(onClick = { if (cycle.size < 14) onChange(cycle + Shift.OFF) }, enabled = cycle.size < 14) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr("Ден"))
                }
                Text(tr("{0} дни в цикъла", cycle.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TimeRow(title: String, from: Int, to: Int, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text("${WorkText.time(from)} – ${WorkText.time(to)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun SwitchLine(title: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(enabled = enabled) { onChange(!checked) }.padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled, colors = choiceSwitchColors())
    }
}

// ------------------------------------------------------------------ one day

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DaySheet(vm: MainViewModel, plan: WorkPlan, date: LocalDate, today: LocalDate, onDismiss: () -> Unit) {
    val info = WorkCalendar.day(plan, date, today)
    val planned = WorkCalendar.planned(plan, date, today)
    var note by remember(date) { mutableStateOf(info.note) }
    var editTimes by remember(date) { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = {
            if (note != info.note) vm.setWorkNote(date, note)
            onDismiss()
        },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(WorkText.date(date) + " " + date.year, style = MaterialTheme.typography.headlineSmall)
            info.holiday?.let { h ->
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Celebration, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(WorkText.holiday(h), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            if (info.mark != null) {
                Text(WorkText.mark(info.mark), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (info.edited) tr("Променено ръчно · по график: {0}", WorkText.mark(planned.mark).lowercase(I18n.locale))
                    else if (info.freeForHoliday) tr("По график – почиваш заради празника")
                    else tr("По график"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val times = info.times
                if (times != null) {
                    DayTimesRow(
                        times = times,
                        shift = WorkCalendar.times(plan, info.mark),
                        edited = info.timesEdited,
                        onEdit = { editTimes = true },
                        onReset = { vm.setWorkTimes(date, null) },
                    )
                }
                Text(tr("Смени деня"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val choices = buildList {
                        if (plan.kind == PlanKind.WEEKDAYS) add(Mark.WORK) else { add(Mark.DAY); add(Mark.NIGHT) }
                        add(Mark.OFF); add(Mark.VACATION); add(Mark.SICK)
                    }
                    choices.forEach { m ->
                        ChoiceChip(selected = info.mark == m, onClick = { vm.setWorkDay(date, m) }, label = { Text(WorkText.mark(m)) })
                    }
                }
                if (info.edited) {
                    TextButton(onClick = { vm.setWorkDay(date, null) }) { Text(tr("Върни по график")) }
                }
            } else if (plan.active) {
                Text(tr("Денят е извън графика."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(200) },
                label = { Text(tr("Бележка")) },
                placeholder = { Text(tr("напр. размяна с колега")) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    val times = info.times
    if (editTimes && times != null) {
        val shift = WorkCalendar.times(plan, info.mark) ?: times
        // Quick ones: the shift as scheduled, or ending 1–4 hours earlier.
        val quick = buildList {
            add(tr("По график") to shift)
            for (n in 1..4) if (shift.minutes > n * 60) add(tr("{0} ч по-малко", n) to Span(shift.from, Math.floorMod(shift.to - n * 60, 24 * 60)))
        }
        TimeRangeDialog(
            title = tr("Часове за {0}", WorkText.date(date).replaceFirstChar { it.lowercase(I18n.locale) }),
            note = tr("Денят е бил по-кратък или по-дълъг? Промени началото или края – часовете за месеца се смятат наново."),
            initial = times,
            suggestions = quick,
            onDismiss = { editTimes = false },
        ) { s ->
            vm.setWorkTimes(date, s)
            editTimes = false
        }
    }
}

/** The hours of one day: as scheduled, or changed for this day (with the way back). */
@Composable
private fun DayTimesRow(times: Span, shift: Span?, edited: Boolean, onEdit: () -> Unit, onReset: () -> Unit) {
    Surface(
        onClick = onEdit,
        shape = RoundedCornerShape(20.dp),
        color = if (edited) SelectedOrange.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainer,
        border = if (edited) BorderStroke(1.dp, SelectedOrange.copy(alpha = 0.6f)) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = if (edited) 4.dp else 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = SelectedOrange, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(WorkText.range(times) + " · " + WorkText.length(times.minutes), style = MaterialTheme.typography.titleMedium)
                    if (edited && shift != null) {
                        Text(tr("Часовете са променени"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(tr("По график: {0}", WorkText.range(shift)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(tr("Докосни, за да коригираш часовете"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                TextButton(onClick = onEdit) { Text(tr("Промени")) }
            }
            if (edited) {
                TextButton(onClick = onReset, modifier = Modifier.padding(start = 22.dp)) { Text(tr("Върни часовете по график")) }
            }
        }
    }
}

/** The line about the schedule on the "Днес" card: today and tomorrow, or an invitation. */
fun workCardLines(plan: WorkPlan, today: LocalDate = LocalDate.now()): Pair<String, String> =
    if (!plan.active) {
        tr("Направи своя график") to tr("2/2, понеделник–петък или свой")
    } else {
        WorkText.today(plan, WorkCalendar.day(plan, today, today)) to WorkText.tomorrow(plan, WorkCalendar.day(plan, today.plusDays(1), today))
    }
