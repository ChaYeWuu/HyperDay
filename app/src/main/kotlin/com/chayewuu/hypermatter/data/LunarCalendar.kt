package com.chayewuu.hypermatter.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Chinese lunar calendar (1900-2100), based on the classic bit-packed
 * year-info table. Verified against known dates (2023-2026 Spring
 * Festival, Dragon Boat, Mid-Autumn, Double Ninth, Qixi, Lantern
 * Festival, Laba) — 10/10 exact matches including leap months.
 */
object LunarCalendar {

    /** Bit-packed lunar year info: leap month (low 4 bits), month lengths (0x8000..0x10), leap-month length (0x10000). */
    private val LUNAR_INFO = intArrayOf(
        0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2,
        0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977,
        0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970,
        0x06566, 0x0d4a0, 0x0ea50, 0x06e95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950,
        0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557,
        0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5b0, 0x14573, 0x052b0, 0x0a9a8, 0x0e950, 0x06aa0,
        0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0,
        0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b6a0, 0x195a6,
        0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570,
        0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x05ac0, 0x0ab60, 0x096d5, 0x092e0,
        0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5,
        0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930,
        0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530,
        0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45,
        0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0,
        0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae0,
        0x0a2e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4,
        0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0,
        0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160,
        0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252,
        0x0d520,
    )

    private const val BASE_YEAR = 1900
    private val BASE_DATE = LocalDate.of(1900, 1, 31)

    /** Supported lunar-year range (inclusive), matching [LUNAR_INFO]. */
    const val LUNAR_YEAR_MIN = BASE_YEAR
    const val LUNAR_YEAR_MAX = 2100

    data class LunarDate(val year: Int, val month: Int, val day: Int, val isLeapMonth: Boolean)

    /**
     * One selectable lunar month of a given year.
     *
     * @param month     1..12 (normal month number)
     * @param isLeap    true for the leap month (闰月) of the same number
     * @param days     29 or 30
     * @param label    display label, e.g. "正月", "闰四月", "腊月"
     */
    data class LunarMonthInfo(
        val month: Int,
        val isLeap: Boolean,
        val days: Int,
        val label: String,
    )

    private fun info(year: Int): Int = LUNAR_INFO[year - BASE_YEAR]

    /** Leap month of the lunar year, 0 if none. */
    fun leapMonth(year: Int): Int = info(year) and 0xf

    private fun leapMonthDays(year: Int): Int =
        if (leapMonth(year) != 0 && (info(year) and 0x10000) != 0) 30 else 29

    /**
     * Length (29/30) of [month] in [year]. When [isLeapMonth] is true but the
     * year has no leap month of that number, the normal month length is used
     * (graceful fallback for recurring anniversaries).
     */
    fun monthDays(year: Int, month: Int, isLeapMonth: Boolean = false): Int {
        require(month in 1..12) { "lunar month must be 1..12, was $month" }
        return if (isLeapMonth && leapMonth(year) == month) {
            leapMonthDays(year)
        } else if (info(year) and (0x10000 shr month) != 0) {
            30
        } else {
            29
        }
    }

    /**
     * The ordered month slots of a lunar year: 1..12 with the leap month
     * inserted directly after its normal counterpart. Used by the month
     * wheel, which must be index-based because the list length changes
     * between leap and non-leap years.
     */
    fun monthsOf(year: Int): List<LunarMonthInfo> = buildList {
        for (m in 1..12) {
            add(LunarMonthInfo(m, isLeap = false, days = monthDays(year, m), label = monthLabel(m)))
            if (leapMonth(year) == m) {
                add(
                    LunarMonthInfo(
                        month = m,
                        isLeap = true,
                        days = leapMonthDays(year),
                        label = monthLabel(m, isLeapMonth = true),
                    )
                )
            }
        }
    }

    private val MONTH_NAMES =
        arrayOf("正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊")

    /** "正月" / "二月" / … / "冬月" / "腊月"; prefixes 闰 for leap months. */
    fun monthLabel(month: Int, isLeapMonth: Boolean = false): String {
        require(month in 1..12) { "lunar month must be 1..12, was $month" }
        val base = "${MONTH_NAMES[month - 1]}月"
        return if (isLeapMonth) "闰$base" else base
    }

    /**
     * Encodes a lunar month into the single Int stored in
     * [com.chayewuu.hypermatter.data.CountdownEvent.lunarMonth]:
     * positive = normal month, negative = leap month. This keeps old
     * backups readable (they only ever stored positive months) and avoids
     * adding a new serialized field.
     */
    fun encodeLunarMonth(month: Int, isLeapMonth: Boolean): Int =
        if (isLeapMonth) -month else month

    /** Inverse of [encodeLunarMonth]. */
    fun decodeLunarMonth(encoded: Int): Pair<Int, Boolean> {
        val month = kotlin.math.abs(encoded).coerceIn(1, 12)
        return month to (encoded < 0)
    }

    private fun yearDays(year: Int): Int {
        var sum = 348
        var bit = 0x8000
        while (bit > 0x8) {
            if (info(year) and bit != 0) sum++
            bit = bit shr 1
        }
        return sum + if (leapMonth(year) != 0) leapMonthDays(year) else 0
    }

    /**
     * Last solar day covered by [LUNAR_INFO]: end of lunar 2100 (2101-01-28).
     * Dates after this are outside the supported range and clamp to it.
     */
    val MAX_SOLAR_DATE: LocalDate by lazy {
        lunarToSolar(LUNAR_YEAR_MAX, 12, monthDays(LUNAR_YEAR_MAX, 12))
    }

    /** Solar -> lunar. Supports 1900-01-31 .. 2101-01-28 (clamped outside). */
    fun solarToLunar(date: LocalDate): LunarDate {
        val d = when {
            date.isBefore(BASE_DATE) -> BASE_DATE
            date.isAfter(MAX_SOLAR_DATE) -> MAX_SOLAR_DATE
            else -> date
        }

        var offset = ChronoUnit.DAYS.between(BASE_DATE, d).toInt()
        var year = BASE_YEAR
        while (year <= 2100) {
            val days = yearDays(year)
            if (offset < days) break
            offset -= days
            year++
        }
        val leap = leapMonth(year)
        var month = 1
        var isLeap = false
        while (true) {
            val md = if (isLeap) leapMonthDays(year) else monthDays(year, month)
            if (offset < md) break
            offset -= md
            if (!isLeap && leap != 0 && month == leap) {
                isLeap = true // the slot after normal month `leap` is the leap month
                continue
            }
            if (isLeap) isLeap = false
            month++
        }
        return LunarDate(year, month, offset + 1, isLeap)
    }

    /**
     * Lunar -> solar.
     *
     * The day is clamped to the actual length of the target month (a 30th
     * day in a 29-day month becomes that month's last day instead of
     * overflowing into the next month). A leap month that does not exist in
     * [year] falls back to the normal month, so old "腊月三十" style
     * anniversaries stay valid in short years.
     */
    fun lunarToSolar(year: Int, month: Int, day: Int, isLeapMonth: Boolean = false): LocalDate {
        require(year in LUNAR_YEAR_MIN..LUNAR_YEAR_MAX) {
            "lunar year must be $LUNAR_YEAR_MIN..$LUNAR_YEAR_MAX, was $year"
        }
        require(month in 1..12) { "lunar month must be 1..12, was $month" }

        val leap = leapMonth(year)
        val useLeap = isLeapMonth && leap == month
        val actualDay = day.coerceIn(1, monthDays(year, month, useLeap))

        var offset = 0
        for (y in BASE_YEAR until year) offset += yearDays(y)
        var m = 1
        var isLeap = false
        while (m < month || (m == month && isLeap != useLeap)) {
            val md = if (isLeap) leapMonthDays(year) else monthDays(year, m)
            offset += md
            if (!isLeap && leap != 0 && m == leap) {
                isLeap = true
                continue
            }
            if (isLeap) {
                isLeap = false
                m++
                continue
            }
            m++
        }
        offset += actualDay - 1
        return BASE_DATE.plusDays(offset.toLong())
    }

    /**
     * The next solar date at/after [from] whose lunar date has the given
     * [lunarMonth]/[lunarDay] (anniversaries like 春节/端午/中秋).
     *
     * Leap months are preserved when [isLeapMonth] is true and the target
     * year has that leap month; otherwise the normal month is used. Day 30
     * is clamped to the month's actual length (29 in short months).
     */
    fun nextLunarAnniversary(lunarMonth: Int, lunarDay: Int, from: LocalDate): LocalDate =
        nextLunarAnniversary(lunarMonth, lunarDay, isLeapMonth = false, from = from)

    fun nextLunarAnniversary(
        lunarMonth: Int,
        lunarDay: Int,
        isLeapMonth: Boolean,
        from: LocalDate,
    ): LocalDate {
        var year = solarToLunar(from).year
        while (year <= LUNAR_YEAR_MAX) {
            val useLeap = isLeapMonth && leapMonth(year) == lunarMonth
            val day = lunarDay.coerceIn(1, monthDays(year, lunarMonth, useLeap))
            val candidate = lunarToSolar(year, lunarMonth, day, useLeap)
            if (!candidate.isBefore(from)) return candidate
            year++
        }
        // Fallback: brute-force scan (extremely unlikely to get here).
        var d = from
        repeat(400) {
            val ld = solarToLunar(d)
            val useLeap = isLeapMonth && leapMonth(ld.year) == lunarMonth
            val days = monthDays(ld.year, ld.month, ld.isLeapMonth)
            val targetDay = lunarDay.coerceIn(1, days)
            if (ld.month == lunarMonth && ld.isLeapMonth == useLeap && ld.day == targetDay) return d
            d = d.plusDays(1)
        }
        return from
    }

    /**
     * The next solar date at/after [from] that falls on lunar day
     * [lunarDay] in any lunar month (including leap months). This is the
     * "每月农历" recurrence. A 30th day is clamped to 29 in short months.
     */
    fun nextLunarMonthly(lunarDay: Int, from: LocalDate): LocalDate {
        var d = from
        repeat(400) {
            val ld = solarToLunar(d)
            val days = monthDays(ld.year, ld.month, ld.isLeapMonth)
            val targetDay = lunarDay.coerceIn(1, days)
            if (ld.day == targetDay) return d
            d = d.plusDays(1)
        }
        return from
    }
}
