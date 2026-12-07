package com.chayewuu.hypermatter.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Focused tests for [DateUtils.formatTargetDate]: the target date must stay
 * in the event's selected calendar (no solar + lunar duplication).
 */
class DateUtilsTargetDateTest {

    @Test
    fun solarTargetDateShowsSolarDateOnly() {
        val event = CountdownEvent(
            id = "solar",
            title = "",
            epochDay = LocalDate.of(2027, 11, 4).toEpochDay(),
        )
        assertEquals(
            "2027年11月4日",
            DateUtils.formatTargetDate(event, event.epochDay),
        )
    }

    @Test
    fun lunarTargetDateUsesLunarYearMonthAndDay() {
        val event = CountdownEvent(
            id = "lunar",
            title = "",
            epochDay = LocalDate.of(2027, 11, 4).toEpochDay(),
            repeatType = 5,
            lunarMonth = 10,
            lunarDay = 7,
        )
        val target = DateUtils.formatTargetDate(event, event.epochDay)
        assertEquals("农历2027年十月初七", target)
        assertFalse(target.contains("2027年11月4日"))
    }

    @Test
    fun calendarFlagOverloadMatchesEventOverload() {
        val epochDay = LocalDate.of(2027, 11, 4).toEpochDay()
        assertEquals(
            "农历2027年十月初七",
            DateUtils.formatTargetDate(epochDay, lunarCalendar = true),
        )
        assertEquals(
            "2027年11月4日",
            DateUtils.formatTargetDate(epochDay, lunarCalendar = false),
        )
    }

    @Test
    fun lunarYearCrossingGregorianJanuaryUsesLunarYear() {
        // 2025 Spring Festival is 2025-01-29, so the day before is still
        // lunar 2024 腊月廿九 (that month has 29 days).
        val event = CountdownEvent(
            id = "crossing",
            title = "",
            epochDay = LocalDate.of(2024, 1, 1).toEpochDay(),
            repeatType = 4,
            lunarMonth = 12,
            lunarDay = 29,
        )
        assertEquals(
            "农历2024年腊月廿九",
            DateUtils.formatTargetDate(
                event,
                LocalDate.of(2025, 1, 28).toEpochDay(),
            ),
        )
    }

    @Test
    fun leapMonthKeepsLeapMarker() {
        val event = CountdownEvent(
            id = "leap",
            title = "",
            epochDay = LocalDate.of(2023, 1, 1).toEpochDay(),
            repeatType = 4,
            lunarMonth = -2, // leap 2nd month
            lunarDay = 1,
        )
        assertEquals(
            "农历2023年闰二月初一",
            DateUtils.formatTargetDate(
                event,
                LocalDate.of(2023, 3, 22).toEpochDay(),
            ),
        )
    }

    @Test
    fun recurringLunarTargetDateUsesNextOccurrenceWithoutSolarDuplicate() {
        val event = CountdownEvent(
            id = "annual-lunar",
            title = "纪念日",
            epochDay = LocalDate.of(2020, 1, 1).toEpochDay(),
            repeatType = 5,
            lunarMonth = 10,
            lunarDay = 7,
        )
        val next = DateUtils.effectiveDate(event, LocalDate.of(2027, 1, 1))
        assertEquals(LocalDate.of(2027, 11, 4), next)
        assertEquals(
            "农历2027年十月初七",
            DateUtils.formatTargetDate(event, next.toEpochDay()),
        )
    }
}
