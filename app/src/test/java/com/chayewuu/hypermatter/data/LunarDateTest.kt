package com.chayewuu.hypermatter.data

import java.time.LocalDate
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for the lunar calendar / repeat-date work:
 *  - solar <-> lunar conversion round-trips (switching calendar keeps the day)
 *  - leap months and 29/30-day months
 *  - lunar monthly/yearly recurrence and reminder/effective-date consumers
 *  - old backup JSON (repeatType 5, no new fields) still decodes
 */
class LunarDateTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun solarLunarRoundTripPreservesTheSameDay() {
        val dates = listOf(
            LocalDate.of(1900, 1, 31),
            LocalDate.of(2023, 3, 22), // 2023 leap 2nd month, day 1
            LocalDate.of(2023, 4, 20),
            LocalDate.of(2024, 2, 10), // 2024 Spring Festival
            LocalDate.of(2024, 9, 17), // 2024 Mid-Autumn
            LocalDate.of(2025, 1, 29), // 2025 Spring Festival
            LocalDate.of(2025, 10, 6), // 2025 Mid-Autumn
            LocalDate.of(2100, 12, 31),
        )
        dates.forEach { date ->
            val lunar = LunarCalendar.solarToLunar(date)
            val back = LunarCalendar.lunarToSolar(
                lunar.year, lunar.month, lunar.day, lunar.isLeapMonth,
            )
            assertEquals("round trip $date", date, back)
        }
    }

    @Test
    fun knownFestivalsMatch() {
        val spring = LunarCalendar.solarToLunar(LocalDate.of(2024, 2, 10))
        assertEquals(1, spring.month)
        assertEquals(1, spring.day)
        assertFalse(spring.isLeapMonth)

        val midAutumn = LunarCalendar.solarToLunar(LocalDate.of(2024, 9, 17))
        assertEquals(8, midAutumn.month)
        assertEquals(15, midAutumn.day)
    }

    @Test
    fun leapMonthIsListedAndSelectable() {
        val months = LunarCalendar.monthsOf(2023)
        assertEquals(13, months.size)
        val leap = months.first { it.month == 2 && it.isLeap }
        assertEquals(29, leap.days)
        assertEquals("闰二月", leap.label)

        val leapDate = LunarCalendar.lunarToSolar(2023, 2, 15, isLeapMonth = true)
        val back = LunarCalendar.solarToLunar(leapDate)
        assertEquals(2023, back.year)
        assertEquals(2, back.month)
        assertEquals(15, back.day)
        assertTrue(back.isLeapMonth)
    }

    @Test
    fun leapMonthFallsBackToNormalMonthWhenAbsent() {
        // 2024 has no leap 2nd month.
        assertEquals(0, LunarCalendar.leapMonth(2024))
        assertEquals(
            LunarCalendar.lunarToSolar(2024, 2, 15, isLeapMonth = false),
            LunarCalendar.lunarToSolar(2024, 2, 15, isLeapMonth = true),
        )

        val anniversary = LunarCalendar.nextLunarAnniversary(
            lunarMonth = 2,
            lunarDay = 15,
            isLeapMonth = true,
            from = LunarCalendar.lunarToSolar(2024, 1, 1),
        )
        val back = LunarCalendar.solarToLunar(anniversary)
        assertEquals(2, back.month)
        assertEquals(15, back.day)
        assertFalse(back.isLeapMonth)
    }

    @Test
    fun dayThirtyIsClampedInShortMonths() {
        // 2024's 12th lunar month has 29 days.
        assertEquals(29, LunarCalendar.monthDays(2024, 12))
        val lastDay = LunarCalendar.lunarToSolar(2024, 12, 30)
        val back = LunarCalendar.solarToLunar(lastDay)
        assertEquals(2024, back.year)
        assertEquals(12, back.month)
        assertEquals(29, back.day) // clamped, not next year's month 1

        // 除夕 (12/30) in a 29-day 腊月 must land on 腊月廿九.
        val newYearEve = LunarCalendar.nextLunarAnniversary(
            lunarMonth = 12,
            lunarDay = 30,
            from = LunarCalendar.lunarToSolar(2024, 12, 1),
        )
        val eve = LunarCalendar.solarToLunar(newYearEve)
        assertEquals(2024, eve.year)
        assertEquals(12, eve.month)
        assertEquals(29, eve.day)
    }

    @Test
    fun nextLunarMonthlyRespectsLeapMonthsAndClampsDayThirty() {
        val from = LocalDate.of(2024, 1, 1)
        val next = LunarCalendar.nextLunarMonthly(15, from)
        assertFalse(next.isBefore(from))
        assertEquals(15, LunarCalendar.solarToLunar(next).day)

        val next30 = LunarCalendar.nextLunarMonthly(30, from)
        val lunar30 = LunarCalendar.solarToLunar(next30)
        val days = LunarCalendar.monthDays(lunar30.year, lunar30.month, lunar30.isLeapMonth)
        assertEquals(minOf(30, days), lunar30.day)

        // A leap month is a normal occurrence: 2023-03-22 is 闰二月初一.
        val leapFirst = LunarCalendar.nextLunarMonthly(1, LocalDate.of(2023, 3, 22))
        assertEquals(LocalDate.of(2023, 3, 22), leapFirst)
        assertTrue(LunarCalendar.solarToLunar(leapFirst).isLeapMonth)
    }

    @Test
    fun leapMonthYearlyRecurrenceUsesLeapMonthWhenPresent() {
        val event = CountdownEvent(
            id = "leap-anniversary",
            title = "",
            epochDay = LocalDate.of(2023, 1, 1).toEpochDay(),
            repeatType = 4,
            lunarMonth = -2, // leap 2nd month
            lunarDay = 15,
        )
        val next = DateUtils.effectiveDate(event, LocalDate.of(2023, 1, 1))
        assertEquals(LocalDate.of(2023, 4, 5), next)
        val lunar = LunarCalendar.solarToLunar(next)
        assertEquals(2, lunar.month)
        assertEquals(15, lunar.day)
        assertTrue(lunar.isLeapMonth)
        assertEquals("每年农历闰二月十五", DateUtils.repeatLabel(event))
    }

    @Test
    fun lunarYearlyEffectiveDateUsesNextLunarOccurrence() {
        val event = CountdownEvent(
            id = "mid-autumn",
            title = "中秋",
            epochDay = LocalDate.of(2020, 1, 1).toEpochDay(),
            repeatType = 5,
            lunarMonth = 8,
            lunarDay = 15,
        )
        val next = DateUtils.effectiveDate(event, LocalDate.of(2024, 1, 1))
        assertEquals(LocalDate.of(2024, 9, 17), next)
        assertTrue(DateUtils.isLunarCalendar(event))
        assertEquals("每年农历八月十五", DateUtils.repeatLabel(event))
    }

    @Test
    fun lunarMonthlyEffectiveDateUsesNextLunarDay() {
        val event = CountdownEvent(
            id = "lunar-monthly",
            title = "",
            epochDay = LocalDate.of(2024, 1, 1).toEpochDay(),
            repeatType = 3,
            lunarMonth = 1,
            lunarDay = 15,
        )
        val now = LocalDate.of(2024, 1, 1)
        val next = DateUtils.effectiveDate(event, now)
        assertFalse(next.isBefore(now))
        assertEquals(15, LunarCalendar.solarToLunar(next).day)
        assertTrue(DateUtils.isLunarCalendar(event))
        assertEquals("每月农历十五", DateUtils.repeatLabel(event))
    }

    @Test
    fun solarYearlyRemainsUnchanged() {
        val event = CountdownEvent(
            id = "solar-yearly",
            title = "",
            epochDay = LocalDate.of(2020, 1, 1).toEpochDay(),
            repeatType = 4,
            repeatYearMonth = 2,
            repeatMonthDay = 29,
        )
        // Existing solar semantics: Feb 29 falls back to Feb 28 in a
        // non-leap year, so from 2024-03-01 the next occurrence is 2025-02-28.
        val next = DateUtils.effectiveDate(event, LocalDate.of(2024, 3, 1))
        assertEquals(LocalDate.of(2025, 2, 28), next)
        assertFalse(DateUtils.isLunarCalendar(event))
        assertEquals("每年2月29日", DateUtils.repeatLabel(event))
    }

    @Test
    fun lunarYear2100EndIsSupportedAndBeyondIsClamped() {
        // Lunar 2100 ends on solar 2101-01-28 (腊月廿九); 2100-12-31 is 腊月初一.
        assertEquals(LocalDate.of(2101, 1, 28), LunarCalendar.lunarToSolar(2100, 12, 29))
        assertEquals(LunarCalendar.LunarDate(2100, 12, 1, false), LunarCalendar.solarToLunar(LocalDate.of(2100, 12, 31)))

        val end = LunarCalendar.solarToLunar(LocalDate.of(2101, 1, 28))
        assertEquals(LunarCalendar.LunarDate(2100, 12, 29, false), end)
        assertEquals(
            LunarCalendar.lunarToSolar(end.year, end.month, end.day, end.isLeapMonth),
            LocalDate.of(2101, 1, 28),
        )
        // Beyond the table: clamp to the last supported lunar day, not 2100-12-31
        // (which would jump the picker back to 腊月初一).
        assertEquals(end, LunarCalendar.solarToLunar(LocalDate.of(2101, 2, 1)))
    }

    @Test
    fun formatEventDateAddsLunarReadingOnlyForLunarEvents() {
        val lunarOneOff = CountdownEvent(
            id = "one-off-lunar",
            title = "中秋",
            epochDay = LocalDate.of(2025, 10, 6).toEpochDay(),
            repeatType = 0,
            lunarMonth = 8,
            lunarDay = 15,
        )
        assertEquals(
            "2025年10月6日 · 农历八月十五",
            DateUtils.formatEventDate(lunarOneOff, lunarOneOff.epochDay),
        )

        val solar = lunarOneOff.copy(repeatType = 4, lunarMonth = null, lunarDay = null)
        assertEquals(
            "2025年10月6日",
            DateUtils.formatEventDate(solar, solar.epochDay),
        )

        // A leap-month event keeps its 闰 marker.
        val leap = lunarOneOff.copy(lunarMonth = -2, lunarDay = 1)
        assertEquals(
            "2023年3月22日 · 农历闰二月初一",
            DateUtils.formatEventDate(leap, LocalDate.of(2023, 3, 22).toEpochDay()),
        )
    }

    @Test
    fun calendarRuleConversionKeepsTheSameDayAcrossYears() {
        // Solar 2024-01-15 == lunar 2023-12-05 (lunar year differs from solar year).
        val (month1, day1) = DateUtils.solarRuleToLunar(2024, 1, 15)
        assertEquals(12, month1)
        assertEquals(5, day1)
        assertEquals(1 to 15, DateUtils.lunarRuleToSolar(2023, month1, day1))

        // Lunar 2023-12-29 -> solar 2024-02-08.
        assertEquals(12 to 29, DateUtils.solarRuleToLunar(2024, 2, 8))
        assertEquals(2 to 8, DateUtils.lunarRuleToSolar(2023, 12, 29))

        // Lunar 2024-12-30 in a 29-day month -> 2025-01-28 (clamped to 廿九).
        assertEquals(1 to 28, DateUtils.lunarRuleToSolar(2024, 12, 30))
        assertEquals(12 to 29, DateUtils.solarRuleToLunar(2025, 1, 28))

        // Leap month survives the round trip.
        assertEquals(-2 to 1, DateUtils.solarRuleToLunar(2023, 3, 22))
        assertEquals(3 to 22, DateUtils.lunarRuleToSolar(2023, -2, 1))
    }

    @Test
    fun lunarYearlyRuleInMonthTwelveRollsIntoNextSolarYear() {
        val event = CountdownEvent(
            id = "lunar-new-year-eve",
            title = "除夕",
            epochDay = LocalDate.of(2023, 12, 1).toEpochDay(),
            repeatType = 4,
            lunarMonth = 12,
            lunarDay = 29,
        )
        // From just after 2024 Spring Festival, the next 腊月廿九 is 2025-01-28.
        val next = DateUtils.effectiveDate(event, LocalDate.of(2024, 2, 9))
        assertEquals(LocalDate.of(2025, 1, 28), next)
        assertEquals(12, LunarCalendar.solarToLunar(next).month)
        assertEquals(29, LunarCalendar.solarToLunar(next).day)
    }

    @Test
    fun legacyBackupWithoutNewFieldsDecodes() {
        val legacy = """
            {"id":"old","title":"中秋","epochDay":18000,"repeatType":5,"lunarMonth":8,"lunarDay":15}
        """.trimIndent()
        val event = json.decodeFromString(CountdownEvent.serializer(), legacy)
        assertEquals(5, event.repeatType)
        assertEquals(8, event.lunarMonth)
        assertEquals(15, event.lunarDay)
        assertTrue(DateUtils.isLunarCalendar(event))
        assertNotNull(DateUtils.effectiveDate(event, LocalDate.of(2024, 1, 1)))
    }

    @Test
    fun lunarFieldsRoundTripThroughJson() {
        val event = CountdownEvent(
            id = "leap",
            title = "闰月",
            epochDay = LocalDate.of(2023, 3, 22).toEpochDay(),
            repeatType = 3,
            lunarMonth = -2, // leap 2nd month
            lunarDay = 30,
        )
        val encoded = json.encodeToString(CountdownEvent.serializer(), event)
        val decoded = json.decodeFromString(CountdownEvent.serializer(), encoded)
        assertEquals(event, decoded)
        assertEquals(-2, decoded.lunarMonth)
        assertEquals(30, decoded.lunarDay)
    }

    @Test
    fun unknownFutureFieldsAreIgnored() {
        val future = """
            {"id":"future","title":"x","epochDay":18000,"repeatType":4,
             "lunarMonth":-4,"lunarDay":1,"someFutureField":true}
        """.trimIndent()
        val event = json.decodeFromString(CountdownEvent.serializer(), future)
        assertEquals(4, event.repeatType)
        assertEquals(-4, event.lunarMonth)
        assertEquals(1, event.lunarDay)
    }
}
