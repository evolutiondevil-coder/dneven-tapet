package bg.dnevnitapet.work

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** One day of a work cycle. */
@Serializable
enum class Shift { DAY, NIGHT, WORK, OFF }

/** What a day is, as shown in the calendar (and what a day can be changed to by hand). */
@Serializable
enum class Mark { DAY, NIGHT, WORK, OFF, VACATION, SICK }

@Serializable
enum class PlanKind { NONE, CYCLE, WEEKDAYS }

/** From – to, in minutes of the day (over midnight when [to] is earlier than [from]). */
@Serializable
data class Span(val from: Int, val to: Int) {
    /** How long, in minutes: 0 is a whole day (24 hours). */
    val minutes: Int get() = Math.floorMod(to - from, 24 * 60).let { if (it == 0) 24 * 60 else it }
    val overnight: Boolean get() = to <= from
}

/**
 * The user's work schedule: a repeating cycle (2/2 by 12 hours, 3/3, day–night–off…) that starts on
 * [anchor], or Monday to Friday. Hand changes of single days are kept in [overrides]. Nothing is
 * stored per day for the cycle itself: every day is worked out from the cycle, so the schedule is
 * always complete up to the end of next year.
 */
@Serializable
data class WorkPlan(
    val kind: PlanKind = PlanKind.NONE,
    val cycle: List<Shift> = emptyList(),
    /** ISO date of the cycle's first day (the first work day the user tapped). */
    val anchor: String = "",
    /** Shift times in minutes of the day. */
    val dayFrom: Int = 7 * 60,
    val dayTo: Int = 19 * 60,
    val nightFrom: Int = 19 * 60,
    val nightTo: Int = 7 * 60,
    val workFrom: Int = 9 * 60,
    val workTo: Int = 17 * 60,
    /** Cycles: on these holidays there is no shift (ids of [Holidays]). */
    val freeHolidays: Set<String> = setOf(Holidays.NEW_YEAR, Holidays.CHRISTMAS, Holidays.EASTER),
    /** Cycles: no shift on any official holiday. */
    val allHolidaysFree: Boolean = false,
    /** Days changed by hand (ISO date → what the day is). */
    val overrides: Map<String, Mark> = emptyMap(),
    val notes: Map<String, String> = emptyMap(),
    /** Hours of single days changed by hand (ISO date → from–to), e.g. a shorter shift. */
    val dayTimes: Map<String, Span> = emptyMap(),
) {
    val anchorDate: LocalDate? get() = runCatching { LocalDate.parse(anchor) }.getOrNull()
    val active: Boolean get() = kind == PlanKind.WEEKDAYS || (kind == PlanKind.CYCLE && cycle.isNotEmpty() && anchorDate != null)
}

/** A day of the calendar: what it is, and why. */
data class DayInfo(
    val date: LocalDate,
    /** null: outside the schedule (before it starts or after the end of next year). */
    val mark: Mark?,
    val holiday: Holiday?,
    /** The cycle would have a shift here, but the holiday is free. */
    val freeForHoliday: Boolean,
    /** Changed by hand. */
    val edited: Boolean,
    val note: String,
    /** The hours of a work day (the shift's, or changed for this day), null on a day off. */
    val times: Span? = null,
    /** The hours of this day were changed by hand. */
    val timesEdited: Boolean = false,
) {
    val weekend: Boolean get() = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
    val works: Boolean get() = mark == Mark.DAY || mark == Mark.NIGHT || mark == Mark.WORK
}

data class MonthStats(
    val shifts: Int,
    /** Time at work in minutes (half hours count too). */
    val minutes: Int,
    val nights: Int,
    val onHolidays: Int,
    val vacation: Int,
    val sick: Int,
) {
    val hours: Int get() = minutes / 60
}

/** Built-in schedules to start from. */
enum class Preset(val cycle: List<Shift>?) {
    TWO_TWO(listOf(Shift.DAY, Shift.DAY, Shift.OFF, Shift.OFF)),
    THREE_THREE(listOf(Shift.DAY, Shift.DAY, Shift.DAY, Shift.OFF, Shift.OFF, Shift.OFF)),
    DAY_NIGHT(listOf(Shift.DAY, Shift.NIGHT, Shift.OFF, Shift.OFF)),
    TWO_DAYS_TWO_NIGHTS(listOf(Shift.DAY, Shift.DAY, Shift.NIGHT, Shift.NIGHT, Shift.OFF, Shift.OFF, Shift.OFF, Shift.OFF)),
    WEEKDAYS(null),
}

object WorkCalendar {
    /** The schedule reaches to the end of next year (generated anew every year, nothing to extend). */
    fun until(today: LocalDate): LocalDate = LocalDate.of(today.year + 1, 12, 31)

    /** The first day the schedule shows: the whole month of its start (cycles), or this month. */
    fun from(plan: WorkPlan, today: LocalDate): LocalDate = when (plan.kind) {
        PlanKind.CYCLE -> (plan.anchorDate ?: today).withDayOfMonth(1)
        else -> today.withDayOfMonth(1).minusMonths(12)
    }

    fun day(plan: WorkPlan, date: LocalDate, today: LocalDate = LocalDate.now()): DayInfo {
        val d = dayOnly(plan, date, today)
        if (!d.works) return d
        val own = plan.dayTimes[date.toString()]
        return d.copy(times = own ?: times(plan, d.mark), timesEdited = own != null)
    }

    /** What the day is, without its hours. */
    private fun dayOnly(plan: WorkPlan, date: LocalDate, today: LocalDate): DayInfo {
        val holiday = Holidays.on(date)
        val key = date.toString()
        val note = plan.notes[key].orEmpty()
        plan.overrides[key]?.let { return DayInfo(date, it, holiday, false, true, note) }
        if (!plan.active || date.isAfter(until(today)) || date.isBefore(from(plan, today))) {
            return DayInfo(date, null, holiday, false, false, note)
        }
        return when (plan.kind) {
            PlanKind.WEEKDAYS -> {
                val weekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
                val mark = if (weekend || holiday != null) Mark.OFF else Mark.WORK
                DayInfo(date, mark, holiday, holiday != null && !weekend, false, note)
            }
            PlanKind.CYCLE -> {
                val anchor = plan.anchorDate!!
                val i = Math.floorMod(ChronoUnit.DAYS.between(anchor, date), plan.cycle.size.toLong()).toInt()
                val shift = plan.cycle[i]
                // Shift work goes on over the holidays, except the ones chosen as free
                // (moved days off are for Monday–Friday work only).
                val free = shift != Shift.OFF && holiday != null && !holiday.moved &&
                    (plan.allHolidaysFree || holiday.id in plan.freeHolidays)
                val mark = if (free) Mark.OFF else shift.toMark()
                DayInfo(date, mark, holiday, free, false, note)
            }
            PlanKind.NONE -> DayInfo(date, null, holiday, false, false, note)
        }
    }

    /** The day as the schedule has it, without hand changes (to show "по график: …"). */
    fun planned(plan: WorkPlan, date: LocalDate, today: LocalDate = LocalDate.now()): DayInfo =
        day(plan.copy(overrides = plan.overrides - date.toString(), dayTimes = plan.dayTimes - date.toString()), date, today)

    /** The hours of a shift as set for the whole schedule. */
    fun times(plan: WorkPlan, mark: Mark?): Span? = when (mark) {
        Mark.DAY -> Span(plan.dayFrom, plan.dayTo)
        Mark.NIGHT -> Span(plan.nightFrom, plan.nightTo)
        Mark.WORK -> Span(plan.workFrom, plan.workTo)
        else -> null
    }

    fun month(plan: WorkPlan, year: Int, month: Int, today: LocalDate = LocalDate.now()): MonthStats {
        val first = LocalDate.of(year, month, 1)
        val days = (0 until first.lengthOfMonth()).map { day(plan, first.plusDays(it.toLong()), today) }
        val worked = days.filter { it.works }
        return MonthStats(
            shifts = worked.size,
            minutes = worked.sumOf { it.times?.minutes ?: 0 },
            nights = worked.count { it.mark == Mark.NIGHT },
            onHolidays = worked.count { it.holiday != null && !it.holiday.moved },
            vacation = days.count { it.mark == Mark.VACATION },
            sick = days.count { it.mark == Mark.SICK },
        )
    }

    /** The next day with work from [from] on (within two months), or null. */
    fun nextWork(plan: WorkPlan, from: LocalDate, today: LocalDate = LocalDate.now()): DayInfo? =
        (0..62).asSequence().map { day(plan, from.plusDays(it.toLong()), today) }.firstOrNull { it.works }

    private fun Shift.toMark() = when (this) {
        Shift.DAY -> Mark.DAY
        Shift.NIGHT -> Mark.NIGHT
        Shift.WORK -> Mark.WORK
        Shift.OFF -> Mark.OFF
    }
}

/** An official holiday in Bulgaria (Labour Code, art. 154), or a day off moved from a weekend holiday. */
data class Holiday(
    val date: LocalDate,
    val id: String,
    /** The Bulgarian name (translated where shown). */
    val name: String,
    /** A working day that is free instead of a holiday that fell on Saturday or Sunday. */
    val moved: Boolean = false,
)

object Holidays {
    const val NEW_YEAR = "new-year"
    const val LIBERATION = "liberation"
    const val LABOUR = "labour"
    const val ST_GEORGE = "st-george"
    const val CULTURE = "culture"
    const val UNIFICATION = "unification"
    const val INDEPENDENCE = "independence"
    const val CHRISTMAS_EVE = "christmas-eve"
    const val CHRISTMAS = "christmas"
    const val CHRISTMAS_2 = "christmas-2"
    const val GOOD_FRIDAY = "good-friday"
    const val HOLY_SATURDAY = "holy-saturday"
    const val EASTER = "easter"
    const val EASTER_MONDAY = "easter-monday"

    /** Orthodox Easter Sunday (Meeus' Julian computus, moved to the Gregorian calendar; 1900–2099). */
    fun orthodoxEaster(year: Int): LocalDate {
        val a = year % 4
        val b = year % 7
        val c = year % 19
        val d = (19 * c + 15) % 30
        val e = (2 * a + 4 * b - d + 34) % 7
        val month = (d + e + 114) / 31
        val day = (d + e + 114) % 31 + 1
        return LocalDate.of(year, month, day).plusDays(13)
    }

    private val cache = HashMap<Int, Map<LocalDate, Holiday>>()

    fun on(date: LocalDate): Holiday? = of(date.year)[date]

    /** All holidays of [year] (with the moved days off), by date. */
    @Synchronized
    fun of(year: Int): Map<LocalDate, Holiday> = cache.getOrPut(year) { build(year).associateBy { it.date } }

    fun list(year: Int): List<Holiday> = of(year).values.sortedBy { it.date }

    private fun build(year: Int): List<Holiday> {
        fun d(m: Int, day: Int) = LocalDate.of(year, m, day)
        val fixed = listOf(
            Holiday(d(1, 1), NEW_YEAR, "Нова година"),
            Holiday(d(3, 3), LIBERATION, "Ден на Освобождението"),
            Holiday(d(5, 1), LABOUR, "Ден на труда"),
            Holiday(d(5, 6), ST_GEORGE, "Гергьовден"),
            Holiday(d(5, 24), CULTURE, "Ден на просветата и културата"),
            Holiday(d(9, 6), UNIFICATION, "Ден на Съединението"),
            Holiday(d(9, 22), INDEPENDENCE, "Ден на Независимостта"),
            Holiday(d(12, 24), CHRISTMAS_EVE, "Бъдни вечер"),
            Holiday(d(12, 25), CHRISTMAS, "Коледа"),
            Holiday(d(12, 26), CHRISTMAS_2, "Коледа"),
        )
        val easter = orthodoxEaster(year)
        val easterDays = listOf(
            Holiday(easter.minusDays(2), GOOD_FRIDAY, "Велики петък"),
            Holiday(easter.minusDays(1), HOLY_SATURDAY, "Велика събота"),
            Holiday(easter, EASTER, "Великден"),
            Holiday(easter.plusDays(1), EASTER_MONDAY, "Великден"),
        )
        // On the same day the fixed holiday wins (e.g. 1 May on Holy Saturday).
        val all = LinkedHashMap<LocalDate, Holiday>()
        (easterDays + fixed).forEach { all[it.date] = it }
        // A fixed holiday on Saturday or Sunday: the first working day after it is free.
        for (h in fixed.sortedBy { it.date }) {
            if (h.date.dayOfWeek != DayOfWeek.SATURDAY && h.date.dayOfWeek != DayOfWeek.SUNDAY) continue
            var next = h.date.plusDays(1)
            while (next.dayOfWeek == DayOfWeek.SATURDAY || next.dayOfWeek == DayOfWeek.SUNDAY || all.containsKey(next)) {
                next = next.plusDays(1)
            }
            // (Moves never leave the year: the Christmas days move to 27–30 December at the latest.)
            all[next] = Holiday(next, h.id, h.name, moved = true)
        }
        return all.values.sortedBy { it.date }
    }
}
