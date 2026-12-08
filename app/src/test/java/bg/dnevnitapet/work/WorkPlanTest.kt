package bg.dnevnitapet.work

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WorkPlanTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val today = d("2026-12-08")

    @Test
    fun orthodoxEaster() {
        assertEquals(d("2024-05-05"), Holidays.orthodoxEaster(2024))
        assertEquals(d("2025-04-20"), Holidays.orthodoxEaster(2025))
        assertEquals(d("2026-04-12"), Holidays.orthodoxEaster(2026))
        assertEquals(d("2027-05-02"), Holidays.orthodoxEaster(2027))
        assertEquals(d("2028-04-16"), Holidays.orthodoxEaster(2028))
    }

    @Test
    fun holidaysOf2026WithMovedDays() {
        val h = Holidays.of(2026)
        assertEquals(Holidays.NEW_YEAR, h[d("2026-01-01")]?.id)
        assertEquals(Holidays.GOOD_FRIDAY, h[d("2026-04-10")]?.id)
        assertEquals(Holidays.EASTER, h[d("2026-04-12")]?.id)
        assertEquals(Holidays.EASTER_MONDAY, h[d("2026-04-13")]?.id)
        // 24 May 2026 is a Sunday: Monday 25 May is free instead.
        assertTrue(h[d("2026-05-25")]!!.moved)
        // 6 September 2026 is a Sunday: Monday 7 September.
        assertTrue(h[d("2026-09-07")]!!.moved)
        // Christmas 2026: 24 Thursday, 25 Friday, 26 Saturday → Monday 28 December.
        assertTrue(h[d("2026-12-28")]!!.moved)
        assertNull(h[d("2026-12-29")])
    }

    @Test
    fun christmasOnTheWeekendMovesTwoDays() {
        // 2027: 24 Friday, 25 Saturday, 26 Sunday → Monday 27 and Tuesday 28 December.
        val h = Holidays.of(2027)
        assertTrue(h[d("2027-12-27")]!!.moved)
        assertTrue(h[d("2027-12-28")]!!.moved)
        assertNull(h[d("2027-12-29")])
        // 1 May 2027 is Holy Saturday as well (one day off) and a Saturday: moved past Easter Monday to Tuesday 4 May.
        assertEquals(Holidays.LABOUR, h[d("2027-05-01")]?.id)
        assertTrue(h[d("2027-05-04")]!!.moved)
    }

    @Test
    fun twoTwoCycle() {
        val plan = WorkPlan(kind = PlanKind.CYCLE, cycle = Preset.TWO_TWO.cycle!!, anchor = "2026-12-09")
        fun m(s: String) = WorkCalendar.day(plan, d(s), today).mark
        assertEquals(Mark.DAY, m("2026-12-09"))
        assertEquals(Mark.DAY, m("2026-12-10"))
        assertEquals(Mark.OFF, m("2026-12-11"))
        assertEquals(Mark.OFF, m("2026-12-12"))
        assertEquals(Mark.DAY, m("2026-12-13"))
        // The whole month of the start is shown, earlier days too.
        assertEquals(Mark.DAY, m("2026-12-05"))
        assertEquals(Mark.OFF, m("2026-12-07"))
        assertNull(m("2026-11-30"))
        // Up to the end of next year, not further.
        assertEquals(Mark.DAY, m("2027-12-29"))
        assertNull(m("2028-01-01"))
    }

    @Test
    fun shiftWorkersAreFreeOnlyOnTheChosenHolidays() {
        // 2027-01-01 is day 23 from 2026-12-09: 23 % 4 = 3 → off anyway; anchor so that it is a shift day.
        val plan = WorkPlan(kind = PlanKind.CYCLE, cycle = Preset.TWO_TWO.cycle!!, anchor = "2026-12-31")
        val newYear = WorkCalendar.day(plan, d("2027-01-01"), today)
        assertEquals(Mark.OFF, newYear.mark)
        assertTrue(newYear.freeForHoliday)
        // 3 March 2027 is not among the free ones: a shift as usual.
        val p2 = plan.copy(anchor = "2027-03-03")
        assertEquals(Mark.DAY, WorkCalendar.day(p2, d("2027-03-03"), today).mark)
        // Unless all holidays are free.
        assertEquals(Mark.OFF, WorkCalendar.day(p2.copy(allHolidaysFree = true), d("2027-03-03"), today).mark)
    }

    @Test
    fun weekdaysAndHandChanges() {
        val plan = WorkPlan(kind = PlanKind.WEEKDAYS)
        assertEquals(Mark.WORK, WorkCalendar.day(plan, d("2026-12-09"), today).mark)
        assertEquals(Mark.OFF, WorkCalendar.day(plan, d("2026-12-12"), today).mark)
        assertEquals(Mark.OFF, WorkCalendar.day(plan, d("2026-12-28"), today).mark)
        val edited = plan.copy(overrides = mapOf("2026-12-09" to Mark.VACATION))
        val day = WorkCalendar.day(edited, d("2026-12-09"), today)
        assertEquals(Mark.VACATION, day.mark)
        assertTrue(day.edited)
        assertEquals(Mark.WORK, WorkCalendar.planned(edited, d("2026-12-09"), today).mark)
    }

    @Test
    fun monthStats() {
        val plan = WorkPlan(kind = PlanKind.CYCLE, cycle = Preset.TWO_TWO.cycle!!, anchor = "2026-12-01")
        val s = WorkCalendar.month(plan, 2026, 12, today)
        // Dec 2026 from the 1st: 1,2,5,6,9,10,13,14,17,18,21,22,(25 Christmas free),26,29,30 = 15 shifts.
        assertEquals(15, s.shifts)
        assertEquals(180, s.hours)
        // 24 December is a day off in the cycle; 26 December (Christmas, 2nd day) is worked.
        assertEquals(1, s.onHolidays)
        assertFalse(WorkCalendar.day(plan, d("2026-12-25"), today).works)
    }

    @Test
    fun spans() {
        assertEquals(12 * 60, Span(7 * 60, 19 * 60).minutes)
        assertEquals(12 * 60, Span(19 * 60, 7 * 60).minutes)
        assertTrue(Span(19 * 60, 7 * 60).overnight)
        assertFalse(Span(7 * 60, 19 * 60).overnight)
        assertEquals(24 * 60, Span(8 * 60, 8 * 60).minutes)
        assertEquals(8 * 60 + 30, Span(8 * 60, 16 * 60 + 30).minutes)
    }

    @Test
    fun hoursOfOneDay() {
        val plan = WorkPlan(kind = PlanKind.CYCLE, cycle = Preset.TWO_TWO.cycle!!, anchor = "2026-12-01")
        assertEquals(Span(7 * 60, 19 * 60), WorkCalendar.day(plan, d("2026-12-01"), today).times)
        assertNull(WorkCalendar.day(plan, d("2026-12-03"), today).times)
        // 1 December ended at 16:30: 2,5 hours less in the month.
        val shorter = plan.copy(dayTimes = mapOf("2026-12-01" to Span(7 * 60, 16 * 60 + 30)))
        val day = WorkCalendar.day(shorter, d("2026-12-01"), today)
        assertEquals(Span(7 * 60, 16 * 60 + 30), day.times)
        assertTrue(day.timesEdited)
        assertFalse(day.edited)
        assertEquals(Span(7 * 60, 19 * 60), WorkCalendar.planned(shorter, d("2026-12-01"), today).times)
        val s = WorkCalendar.month(shorter, 2026, 12, today)
        assertEquals(180 * 60 - 150, s.minutes)
        assertEquals(177, s.hours)
        // Hours kept for a day that is not worked any more count for nothing.
        val off = shorter.copy(overrides = mapOf("2026-12-01" to Mark.VACATION))
        assertNull(WorkCalendar.day(off, d("2026-12-01"), today).times)
        assertEquals(14, WorkCalendar.month(off, 2026, 12, today).shifts)
        assertEquals(168, WorkCalendar.month(off, 2026, 12, today).hours)
    }
}
