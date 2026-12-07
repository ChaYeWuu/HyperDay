package com.chayewuu.hypermatter.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Presentation only; does not change the event's target or recurrence. */
enum class CountdownUnit {
    DAYS, WEEKS, MONTHS;

    fun next(): CountdownUnit = entries[(ordinal + 1) % entries.size]
}

/**
 * Pure date arithmetic for [CountdownEvent].
 * All calculations use [LocalDate] and whole-day precision (no time component).
 */
object DateUtils {

    fun today(): LocalDate = LocalDate.now()

    fun todayEpochDay(): Long = today().toEpochDay()

    /**
     * Whether the event should be treated as "past" (days since).
     * Recurring events never count as past — they always target the next
     * occurrence.
     */
    fun isPastEvent(event: CountdownEvent): Boolean {
        if (isRecurring(event)) return false
        return event.isPast ?: (event.epochDay < todayEpochDay())
    }

    /** Whether this event repeats (daily/weekly/monthly/yearly/lunar-yearly). */
    fun isRecurring(event: CountdownEvent): Boolean = effectiveRepeatType(event) != 0

    /**
     * Whether the event's date/repeat is expressed in the lunar calendar.
     *
     * `repeatType == 5` is the legacy "每年农历" representation; every other
     * repeat type opts into lunar by carrying lunar month/day components
     * (the picker always stores them when the 农历 switch is on, even for
     * daily/weekly where the recurrence itself is calendar-independent).
     * Solar events have both fields null.
     */
    fun isLunarCalendar(event: CountdownEvent): Boolean =
        event.repeatType == 5 || event.lunarMonth != null || event.lunarDay != null

    /** The stored lunar month (sign-encoded, see [LunarCalendar.decodeLunarMonth]), or the anchor's. */
    fun lunarMonthValue(event: CountdownEvent): Int {
        event.lunarMonth?.let { return it }
        val ld = LunarCalendar.solarToLunar(LocalDate.ofEpochDay(event.epochDay))
        return LunarCalendar.encodeLunarMonth(ld.month, ld.isLeapMonth)
    }

    /** The stored lunar day, or the anchor date's lunar day. */
    fun lunarDayValue(event: CountdownEvent): Int {
        event.lunarDay?.let { return it }
        return LunarCalendar.solarToLunar(LocalDate.ofEpochDay(event.epochDay)).day
    }

    /**
     * Effective repeat type: an explicit setting (1..5) always wins; events in
     * the built-in 纪念日 / 生日 categories default to yearly (4) —
     * anniversaries and birthdays roll to the next year after the day passes
     * instead of falling into "past".
     *
     * Public so [CalendarSyncManager] can map it onto RRULEs.
     */
    fun effectiveRepeatType(event: CountdownEvent): Int {
        val explicit = event.repeatType ?: 0
        if (explicit != 0) return explicit
        return if (event.category == CategoryStore.ID_ANNIVERSARY ||
            event.category == CategoryStore.ID_BIRTHDAY
        ) {
            4
        } else {
            0
        }
    }

    // ------------------------------------------------------------------
    // 生日 category: 周岁 + 生肖
    // ------------------------------------------------------------------

    /** Whether the event belongs to the built-in 生日 category. */
    fun isBirthday(event: CountdownEvent): Boolean =
        event.category == CategoryStore.ID_BIRTHDAY

    /** The stored birth date, or null when the event has none. */
    fun birthDate(event: CountdownEvent): LocalDate? =
        event.birthEpochDay?.let { LocalDate.ofEpochDay(it) }

    /**
     * Full years lived (周岁) on [today], or null when the event is not a
     * birthday or has no plausible birth date.
     */
    fun ageOf(event: CountdownEvent, today: LocalDate = today()): Int? {
        if (!isBirthday(event)) return null
        val birth = birthDate(event) ?: return null
        val age = ChronoUnit.YEARS.between(birth, today)
        return if (age in 0..130) age.toInt() else null
    }

    /**
     * 生肖 of a birthday event. The switch happens at 春节, not 元旦: a birth
     * date before that year's Spring Festival belongs to the previous lunar
     * year, which is exactly how [LunarCalendar.solarToLunar] reports it.
     */
    fun zodiacOf(event: CountdownEvent): String? {
        if (!isBirthday(event)) return null
        val birth = birthDate(event) ?: return null
        if (birth.year !in 1900..2100) return null
        val names = arrayOf("鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪")
        val index = ((LunarCalendar.solarToLunar(birth).year - 1900) % 12 + 12) % 12
        return "属${names[index]}"
    }

    /**
     * "属狗 · 距离 20 岁" for birthday events — the age part counts up to the
     * NEXT birthday so it pairs with the day number on the card; on the
     * birthday itself it reads "属狗 · 20 岁" (that age has just been
     * reached). Null for everything else.
     */
    fun birthdayLine(event: CountdownEvent, today: LocalDate = today()): String? {
        if (!isBirthday(event)) return null
        val daysLeft = effectiveDate(event, today).toEpochDay() - today.toEpochDay()
        val parts = buildList {
            zodiacOf(event)?.let { add(it) }
            ageOf(event, today)?.let { age ->
                add(if (daysLeft <= 0L) "$age 岁" else "距离 ${age + 1} 岁")
            }
        }
        return parts.joinToString(" · ").ifBlank { null }
    }

    /**
     * The effective target date: for one-off events the stored date; for
     * recurring events the next occurrence at/after [now].
     *
     * [now] is injectable for deterministic tests; production callers use
     * the default (the real current date).
     */
    fun effectiveDate(event: CountdownEvent, now: LocalDate = today()): LocalDate {
        if (!isRecurring(event)) return LocalDate.ofEpochDay(event.epochDay)
        val anchor = LocalDate.ofEpochDay(event.epochDay)
        val lunar = isLunarCalendar(event)
        return when (effectiveRepeatType(event)) {
            1 -> now // daily
            2 -> { // weekly: chosen weekday (or the anchor's, legacy)
                val weekday = event.repeatWeekday ?: anchor.dayOfWeek.value
                val delta = (weekday - now.dayOfWeek.value + 7) % 7
                now.plusDays(delta.toLong())
            }
            3 -> { // monthly: chosen day-of-month (clamped), lunar or solar
                if (lunar) {
                    LunarCalendar.nextLunarMonthly(lunarDayValue(event), now)
                } else {
                    val targetDay = event.repeatMonthDay ?: anchor.dayOfMonth
                    val candidate = now.withDayOfMonth(
                        targetDay.coerceIn(1, now.lengthOfMonth()),
                    )
                    if (candidate.isBefore(now)) {
                        val nextMonth = now.plusMonths(1)
                        nextMonth.withDayOfMonth(
                            targetDay.coerceIn(1, nextMonth.lengthOfMonth()),
                        )
                    } else {
                        candidate
                    }
                }
            }
            4 -> { // yearly: chosen month/day (Feb 29 -> Feb 28 fallback)
                if (lunar) {
                    val (month, leap) = LunarCalendar.decodeLunarMonth(lunarMonthValue(event))
                    LunarCalendar.nextLunarAnniversary(
                        month, lunarDayValue(event), leap, now,
                    )
                } else {
                    val targetMonth = event.repeatYearMonth ?: anchor.monthValue
                    val targetDay = event.repeatMonthDay ?: anchor.dayOfMonth
                    val candidate = safeDateOf(now.year, targetMonth, targetDay)
                    if (candidate.isBefore(now)) {
                        safeDateOf(now.year + 1, targetMonth, targetDay)
                    } else {
                        candidate
                    }
                }
            }
            5 -> { // legacy "每年农历" + new yearly-lunar representation
                val (month, leap) = LunarCalendar.decodeLunarMonth(lunarMonthValue(event))
                LunarCalendar.nextLunarAnniversary(
                    month, lunarDayValue(event), leap, now,
                )
            }
            else -> anchor
        }
    }

    /** Feb 29 tolerant date construction. */
    private fun safeDateOf(year: Int, month: Int, day: Int): LocalDate {
        val validDay = day.coerceIn(1, LocalDate.of(year, month, 1).lengthOfMonth())
        return LocalDate.of(year, month, validDay)
    }

    /**
     * Human-readable repeat label, e.g. "每周六" / "每月农历十五" /
     * "每年 农历八月十五".
     */
    fun repeatLabel(event: CountdownEvent): String {
        val lunar = isLunarCalendar(event)
        return when (effectiveRepeatType(event)) {
            1 -> {
                val h = event.timeHour
                val m = event.timeMinute
                val base = if (h != null && m != null)
                    "每天 %02d:%02d".format(h, m)
                else
                    "每天"
                if (lunar) "$base（农历）" else base
            }
            2 -> {
                val base = "每周${weekdayName(event.repeatWeekday ?: LocalDate.ofEpochDay(event.epochDay).dayOfWeek.value)}"
                if (lunar) "$base（农历）" else base
            }
            3 -> {
                if (lunar) {
                    "每月农历${lunarDayName(lunarDayValue(event))}"
                } else {
                    "每月${event.repeatMonthDay ?: LocalDate.ofEpochDay(event.epochDay).dayOfMonth}日"
                }
            }
            4 -> {
                if (lunar) {
                    val (m, leap) = LunarCalendar.decodeLunarMonth(lunarMonthValue(event))
                    "每年农历${LunarCalendar.monthLabel(m, leap)}${lunarDayName(lunarDayValue(event))}"
                } else {
                    val anchor = LocalDate.ofEpochDay(event.epochDay)
                    val m = event.repeatYearMonth ?: anchor.monthValue
                    val d = event.repeatMonthDay ?: anchor.dayOfMonth
                    "每年${m}月${d}日"
                }
            }
            5 -> {
                val (m, leap) = LunarCalendar.decodeLunarMonth(lunarMonthValue(event))
                "每年农历${LunarCalendar.monthLabel(m, leap)}${lunarDayName(lunarDayValue(event))}"
            }
            else -> ""
        }
    }

    /** Weekday name for a java.time DayOfWeek value (1=周一..7=周日). */
    fun weekdayName(weekday: Int): String {
        val names = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        return names[(weekday - 1).coerceIn(0, 6)]
    }

    fun lunarMonthName(m: Int): String =
        arrayOf("正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "十一", "十二")[m - 1]

    fun lunarDayName(d: Int): String {
        val prefixes = arrayOf("初", "十", "廿", "三")
        val digits = arrayOf("一", "二", "三", "四", "五", "六", "七", "八", "九", "十")
        return when (d) {
            10 -> "初十"
            20 -> "二十"
            30 -> "三十"
            else -> {
                val prefix = prefixes[d / 10]
                val digit = digits[(d % 10) - 1]
                "$prefix$digit"
            }
        }
    }

    /**
     * Day difference for display: recurring events always report the
     * distance to their next occurrence.
     */
    fun dayDifference(event: CountdownEvent): Long {
        if (isRecurring(event)) {
            return effectiveDate(event).toEpochDay() - todayEpochDay()
        }
        return event.epochDay - todayEpochDay()
    }

    /**
     * Effective epoch day for sorting/display (recurring -> next occurrence).
     */
    fun effectiveEpochDay(event: CountdownEvent): Long {
        if (isRecurring(event)) return effectiveDate(event).toEpochDay()
        return event.epochDay
    }

    /**
     * Human-readable summary such as "还有 42 天" or "已过去 30 天".
     */
    fun describe(event: CountdownEvent): String {
        val diff = dayDifference(event)
        val past = isPastEvent(event)
        return when {
            diff == 0L -> "就是今天"
            past -> "已过去 ${-diff} 天"
            else -> "还有 $diff 天"
        }
    }

    /**
     * Short label used on the home card — just the number.
     */
    fun dayNumber(event: CountdownEvent): Long {
        return kotlin.math.abs(dayDifference(event))
    }

    /** Three display units for the same effective target (months are calendar months). */
    fun countdownValue(
        event: CountdownEvent,
        unit: CountdownUnit,
        now: LocalDate = today(),
    ): String {
        val target = effectiveDate(event, now)
        return formatCountSpan(target, unit, now)
    }

    /** Format any count target without changing recurrence or the original anchor. */
    fun formatCountSpan(target: LocalDate, unit: CountdownUnit, now: LocalDate = today()): String {
        val start = minOf(now, target)
        val end = maxOf(now, target)
        val days = ChronoUnit.DAYS.between(start, end)
        return when (unit) {
            CountdownUnit.DAYS -> days.toString()
            CountdownUnit.WEEKS -> "${days / 7}周${days % 7}天"
            CountdownUnit.MONTHS -> {
                val months = ChronoUnit.MONTHS.between(start, end)
                val remainder = ChronoUnit.DAYS.between(start.plusMonths(months), end)
                "${months}个月${remainder}天"
            }
        }
    }

    /** Anniversaries count from their actual start by default, but not before it begins. */
    fun usesElapsedAnniversary(event: CountdownEvent, now: LocalDate = today()): Boolean =
        event.category == CategoryStore.ID_ANNIVERSARY && event.epochDay <= now.toEpochDay()

    fun presentationEpochDay(event: CountdownEvent, elapsed: Boolean, now: LocalDate = today()): Long =
        if (elapsed || (event.category == CategoryStore.ID_ANNIVERSARY && event.epochDay > now.toEpochDay())) {
            event.epochDay
        } else effectiveDate(event, now).toEpochDay()

    /** Cumulative elapsed time is independent of the next annual occurrence. */
    fun anniversaryElapsedDays(event: CountdownEvent, now: LocalDate = today()): Long? {
        if (event.category != CategoryStore.ID_ANNIVERSARY) return null
        val days = now.toEpochDay() - event.epochDay
        return days.takeIf { it >= 0L }
    }

    /**
     * Number of years between the event and today (for anniversary display).
     */
    fun yearSpan(event: CountdownEvent): Long {
        return ChronoUnit.YEARS.between(
            LocalDate.ofEpochDay(event.epochDay),
            today(),
        )
    }

    /**
     * Format the event date as "2025年6月15日".
     */
    fun formatDate(epochDay: Long): String {
        val date = LocalDate.ofEpochDay(epochDay)
        return "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
    }

    /**
     * Date line for an event, adding the lunar reading when the event is
     * expressed in the lunar calendar:
     * `2025年10月6日 · 农历八月十五`.
     *
     * [epochDay] is the date to render (callers pass either the stored date or
     * [effectiveEpochDay]); the lunar part comes from converting that same day,
     * so it always matches what is shown. Pure — no `today()` involved.
     */
    fun formatEventDate(event: CountdownEvent, epochDay: Long): String {
        val solarText = formatDate(epochDay)
        if (!isLunarCalendar(event)) return solarText
        val lunar = LunarCalendar.solarToLunar(LocalDate.ofEpochDay(epochDay))
        return "$solarText · 农历${LunarCalendar.monthLabel(lunar.month, lunar.isLeapMonth)}${lunarDayName(lunar.day)}"
    }

    /**
     * Convenience overload using the event's selected calendar. Target date
     * only: solar -> `2027年11月4日`, lunar -> `农历2027年十月初七`.
     *
     * The lunar year comes from converting [epochDay], so a date in
     * Gregorian January keeps its previous lunar year (e.g. 2025-01-28 is
     * `农历2024年腊月廿九`) and leap months keep their 闰 marker.
     *
     * Unlike [formatEventDate] this never mixes both calendars. Target-date
     * displays use it on its own, without prepending [repeatLabel]. Pure — no
     * `today()` involved.
     */
    fun formatTargetDate(event: CountdownEvent, epochDay: Long): String =
        formatTargetDate(epochDay, isLunarCalendar(event))

    /**
     * Selected-calendar target date without an event instance.
     *
     * @param lunarCalendar true renders the lunar reading
     *        (`农历2027年十月初七`), false the solar date (`2027年11月4日`).
     */
    fun formatTargetDate(epochDay: Long, lunarCalendar: Boolean): String {
        if (!lunarCalendar) return formatDate(epochDay)
        val lunar = LunarCalendar.solarToLunar(LocalDate.ofEpochDay(epochDay))
        return "农历${lunar.year}年${LunarCalendar.monthLabel(lunar.month, lunar.isLeapMonth)}${lunarDayName(lunar.day)}"
    }

    /**
     * Convert a solar month/day rule to the stored lunar rule, keeping the
     * same day: returns (sign-encoded lunar month, lunar day).
     */
    fun solarRuleToLunar(year: Int, month: Int, day: Int): Pair<Int, Int> {
        val lunar = LunarCalendar.solarToLunar(safeDateOf(year, month, day))
        return LunarCalendar.encodeLunarMonth(lunar.month, lunar.isLeapMonth) to lunar.day
    }

    /**
     * Convert a stored lunar rule back to a solar month/day rule for [lunarYear],
     * keeping the same day (short-month day 30 falls back to the month's last day).
     */
    fun lunarRuleToSolar(lunarYear: Int, lunarMonth: Int, lunarDay: Int): Pair<Int, Int> {
        val (month, leap) = LunarCalendar.decodeLunarMonth(lunarMonth)
        val year = lunarYear.coerceIn(LunarCalendar.LUNAR_YEAR_MIN, LunarCalendar.LUNAR_YEAR_MAX)
        val solar = LunarCalendar.lunarToSolar(year, month, lunarDay, leap)
        return solar.monthValue to solar.dayOfMonth
    }

    /**
     * Format the event date as "2025-06-15".
     */
 fun formatDateShort(epochDay: Long): String {
        val date = LocalDate.ofEpochDay(epochDay)
        return "${date.year}-${date.monthValue.toString().padStart(2, '0')}-${date.dayOfMonth.toString().padStart(2, '0')}"
    }

    /**
     * Weekday label such as "周六".
     */
    fun weekdayLabel(epochDay: Long): String {
        val date = LocalDate.ofEpochDay(epochDay)
        val names = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        return names[date.dayOfWeek.value - 1]
    }
}
