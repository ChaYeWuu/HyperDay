package com.chayewuu.hypermatter.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CountdownPresentationTest {
    private val now = LocalDate.of(2026, 12, 7)
    private fun event(date: LocalDate) = CountdownEvent("test", "test", date.toEpochDay())

    @Test fun unitsCycleWithoutSkipping() {
        assertEquals(CountdownUnit.WEEKS, CountdownUnit.DAYS.next())
        assertEquals(CountdownUnit.MONTHS, CountdownUnit.WEEKS.next())
        assertEquals(CountdownUnit.DAYS, CountdownUnit.MONTHS.next())
    }

    @Test fun sameTargetHasDaysWeeksAndCalendarMonths() {
        val event = event(LocalDate.of(2027, 11, 4))
        assertEquals("332", DateUtils.countdownValue(event, CountdownUnit.DAYS, now))
        assertEquals("47周3天", DateUtils.countdownValue(event, CountdownUnit.WEEKS, now))
        assertEquals("10个月28天", DateUtils.countdownValue(event, CountdownUnit.MONTHS, now))
    }

    @Test fun todayDoesNotCreateNegativeParts() {
        val event = event(now)
        assertEquals("0", DateUtils.countdownValue(event, CountdownUnit.DAYS, now))
        assertEquals("0周0天", DateUtils.countdownValue(event, CountdownUnit.WEEKS, now))
        assertEquals("0个月0天", DateUtils.countdownValue(event, CountdownUnit.MONTHS, now))
    }

    @Test fun pastSpanUsesPositiveMagnitude() {
        val event = event(now.minusDays(15))
        assertEquals("2周1天", DateUtils.countdownValue(event, CountdownUnit.WEEKS, now))
    }

    @Test fun monthsAreNotApproximatedAsThirtyDays() {
        val start = LocalDate.of(2025, 1, 31)
        val event = event(LocalDate.of(2025, 3, 1))
        assertEquals("1个月1天", DateUtils.countdownValue(event, CountdownUnit.MONTHS, start))
    }

    @Test fun monthTotalsDoNotTurnIntoYears() {
        val event = event(LocalDate.of(2028, 1, 8))
        assertEquals("13个月1天", DateUtils.countdownValue(event, CountdownUnit.MONTHS, now))
    }

    @Test fun anniversaryKeepsElapsedAndNextOccurrenceSeparate() {
        val event = event(LocalDate.of(2020, 12, 21)).copy(
            category = CategoryStore.ID_ANNIVERSARY,
            repeatType = 4,
        )
        assertEquals(2177L, DateUtils.anniversaryElapsedDays(event, now))
        assertEquals(LocalDate.of(2026, 12, 21), DateUtils.effectiveDate(event, now))
        assertEquals("14", DateUtils.countdownValue(event, CountdownUnit.DAYS, now))
    }

    @Test fun futureAnniversaryHasNotAccumulatedElapsedDays() {
        assertNull(DateUtils.anniversaryElapsedDays(
            event(now.plusDays(1)).copy(category = CategoryStore.ID_ANNIVERSARY), now,
        ))
        assertNull(DateUtils.anniversaryElapsedDays(event(now.minusDays(1)), now))
    }

    @Test fun anniversaryDefaultUsesAnchorWithoutChangingRecurrence() {
        val start = LocalDate.of(2020, 12, 21)
        val anniversary = event(start).copy(category = CategoryStore.ID_ANNIVERSARY)
        assertEquals(true, DateUtils.usesElapsedAnniversary(anniversary, now))
        assertEquals(false, DateUtils.usesElapsedAnniversary(anniversary, start.minusDays(1)))
        assertEquals(false, DateUtils.usesElapsedAnniversary(event(start), now))
        assertEquals("2177", DateUtils.formatCountSpan(start, CountdownUnit.DAYS, now))
        assertEquals("311周0天", DateUtils.formatCountSpan(start, CountdownUnit.WEEKS, now))
        assertEquals("71个月16天", DateUtils.formatCountSpan(start, CountdownUnit.MONTHS, now))
        assertEquals("14", DateUtils.countdownValue(anniversary, CountdownUnit.DAYS, now))
        val future = anniversary.copy(epochDay = now.plusYears(2).toEpochDay())
        assertEquals(future.epochDay, DateUtils.presentationEpochDay(future, false, now))
    }

    @Test fun anniversaryCanToggleBasisWithoutChangingTheChosenUnit() {
        val anniversary = event(LocalDate.of(2020, 12, 21)).copy(
            category = CategoryStore.ID_ANNIVERSARY,
        )
        val elapsedDay = DateUtils.presentationEpochDay(anniversary, true, now)
        val nextDay = DateUtils.presentationEpochDay(anniversary, false, now)
        assertEquals(anniversary.epochDay, elapsedDay)
        assertEquals(LocalDate.of(2026, 12, 21).toEpochDay(), nextDay)
        assertEquals("71个月16天", DateUtils.formatCountSpan(LocalDate.ofEpochDay(elapsedDay), CountdownUnit.MONTHS, now))
        assertEquals("0个月14天", DateUtils.formatCountSpan(LocalDate.ofEpochDay(nextDay), CountdownUnit.MONTHS, now))
        assertEquals(elapsedDay, DateUtils.presentationEpochDay(anniversary, true, now))
    }

    @Test fun birthdayShowsZodiacBeforeAge() {
        val birth = LocalDate.of(2004, 11, 4)
        val event = event(birth).copy(
            category = CategoryStore.ID_BIRTHDAY,
            birthEpochDay = birth.toEpochDay(),
            repeatType = 4,
        )
        assertEquals("属猴 · 距离 23 岁", DateUtils.birthdayLine(event, now))
        assertEquals("属猴 · 22 岁", DateUtils.birthdayLine(event, LocalDate.of(2026, 11, 4)))
    }
}
