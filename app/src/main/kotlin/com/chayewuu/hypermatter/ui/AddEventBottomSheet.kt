package com.chayewuu.hypermatter.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.chayewuu.hypermatter.data.CategoryStore
import com.chayewuu.hypermatter.data.CountdownEvent
import com.chayewuu.hypermatter.data.DateUtils
import com.chayewuu.hypermatter.data.LunarCalendar
import com.chayewuu.hypermatter.ui.theme.LocalCategoryStore
import java.time.LocalDate
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.NumberPickerDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Repeat options. Index == the UI repeat type (0..4). "每年农历" is no
 * longer a separate option — every repeat type has its own 农历 switch, and
 * a yearly-lunar event is still persisted as repeatType 5 for compatibility.
 */
private val RepeatItems = listOf("不重复", "每天", "每周", "每月", "每年")

/** Which sub-page of the add sheet is visible. */
private enum class AddSheetPage { FORM, CONFIG, DATE }

/** Holiday quick presets. */
private data class HolidayPreset(
    val name: String,
    val repeatType: Int,
    val lunarMonth: Int? = null,
    val lunarDay: Int? = null,
    val month: Int,
    val day: Int,
)

private val LunarHolidays = listOf(
    HolidayPreset("春节", 5, lunarMonth = 1, lunarDay = 1, month = 1, day = 1),
    HolidayPreset("元宵节", 5, lunarMonth = 1, lunarDay = 15, month = 1, day = 15),
    HolidayPreset("端午节", 5, lunarMonth = 5, lunarDay = 5, month = 5, day = 5),
    HolidayPreset("七夕节", 5, lunarMonth = 7, lunarDay = 7, month = 7, day = 7),
    HolidayPreset("中秋节", 5, lunarMonth = 8, lunarDay = 15, month = 8, day = 15),
    HolidayPreset("重阳节", 5, lunarMonth = 9, lunarDay = 9, month = 9, day = 9),
    HolidayPreset("腊八节", 5, lunarMonth = 12, lunarDay = 8, month = 12, day = 8),
    HolidayPreset("除夕", 5, lunarMonth = 12, lunarDay = 30, month = 12, day = 31),
)

private val SolarHolidays = listOf(
    HolidayPreset("元旦", 4, month = 1, day = 1),
    HolidayPreset("情人节", 4, month = 2, day = 14),
    HolidayPreset("劳动节", 4, month = 5, day = 1),
    HolidayPreset("儿童节", 4, month = 6, day = 1),
    HolidayPreset("国庆节", 4, month = 10, day = 1),
    HolidayPreset("圣诞节", 4, month = 12, day = 25),
)

/** All holiday presets in dropdown order (lunar first, then solar). */
private val AllHolidays = LunarHolidays + SolarHolidays

/** Weekday list for the weekly config page (index 0 == 周一, value 1..7). */
private val WeekdayItems = (1..7).map { DateUtils.weekdayName(it) }

/** Normalizes a stored repeatType (including legacy 5) to the 0..4 UI option. */
private fun repeatOptionOf(raw: Int?): Int {
    if (raw == 5) return 4
    return (raw ?: 0).coerceIn(0, 4)
}

/**
 * Bottom sheet for adding / editing a countdown event.
 *
 * The form stays compact; tapping 重复/节假日 slides in a selection page and
 * every repeat type except 不重复 then slides into its own config page
 * (每天→时间, 每周→星期, 每月→几号, 每年→月日). Every config page has its
 * own 农历 switch, so lunar dates are no longer limited to "每年农历".
 *
 * The date picker (不重复 / 生日) is a dedicated page that mirrors MIUI's
 * date picker: title + current-date summary, independent 年/月/日 column
 * headers, three visible wheel rows, primary-colored selection without a
 * heavy selection block, a 农历 switch, and equal-width 取消/确定 buttons
 * at the bottom with a 20dp gap.
 */
@Composable
fun AddEventBottomSheet(
    show: Boolean,
    onDismiss: () -> Unit,
    editEvent: CountdownEvent? = null,
    onDismissFinished: (() -> Unit)? = null,
    onConfirm: (
        title: String,
        epochDay: Long,
        note: String?,
        repeatType: Int,
        lunarMonth: Int?,
        lunarDay: Int?,
        repeatWeekday: Int?,
        repeatMonthDay: Int?,
        repeatYearMonth: Int?,
        timeHour: Int?,
        timeMinute: Int?,
        category: String?,
        birthEpochDay: Long?,
    ) -> Unit,
) {
    val today = DateUtils.today()
    val view = LocalView.current
    val categoryStore = LocalCategoryStore.current
    val categories by categoryStore.categories.collectAsState()

    // Edit mode: the sheet is freshly composed for each edit target, so a
    // plain remember{} seeded from the event gives the prefilled draft.
    // Birthday events hold the real birth date separately from the
    // recurrence anchor, so the picker seeds from that one.
    val initialDate = editEvent?.let {
        LocalDate.ofEpochDay(it.birthEpochDay ?: it.epochDay)
    } ?: today
    val initialLunar = editEvent?.let { DateUtils.isLunarCalendar(it) } ?: false
    val initialLunarDate = if (initialLunar) LunarCalendar.solarToLunar(initialDate) else null

    var title by remember { mutableStateOf(editEvent?.title ?: "") }
    var note by remember { mutableStateOf(editEvent?.note ?: "") }
    var year by remember { mutableIntStateOf(initialDate.year) }
    var month by remember { mutableIntStateOf(initialDate.monthValue) }
    var day by remember { mutableIntStateOf(initialDate.dayOfMonth) }
    // UI repeat option 0..4 (legacy 5 is shown as 每年 + 农历).
    var repeatType by remember { mutableIntStateOf(repeatOptionOf(editEvent?.repeatType)) }
    // Per-event calendar choice; applies to whichever repeat type is active.
    var isLunar by remember { mutableStateOf(initialLunar) }
    // Sign-encoded lunar month (negative = leap), see LunarCalendar.
    var lunarMonth by remember {
        mutableStateOf(
            editEvent?.lunarMonth
                ?: initialLunarDate?.let {
                    LunarCalendar.encodeLunarMonth(it.month, it.isLeapMonth)
                }
        )
    }
    var lunarDay by remember { mutableStateOf(editEvent?.lunarDay ?: initialLunarDate?.day) }
    // Per-type repeat config drafts.
    var weekday by remember { mutableIntStateOf(editEvent?.repeatWeekday ?: initialDate.dayOfWeek.value) }
    var monthDay by remember { mutableIntStateOf(editEvent?.repeatMonthDay ?: initialDate.dayOfMonth) }
    var yearMonth by remember { mutableIntStateOf(editEvent?.repeatYearMonth ?: initialDate.monthValue) }
    var hour by remember { mutableIntStateOf(editEvent?.timeHour ?: 9) }
    var minute by remember { mutableIntStateOf(editEvent?.timeMinute ?: 0) }
    var page by remember { mutableStateOf(AddSheetPage.FORM) }
    // Category draft: null = uncategorized.
    var category by remember { mutableStateOf(editEvent?.category) }
    // True while repeatType==4 was auto-set by picking the 纪念日 category
    // (not chosen manually in the repeat dropdown): leaving 纪念日 then
    // reverts the draft back to 不重复.
    var anniversaryAutoRepeat by remember { mutableStateOf(false) }
    // Same idea for 生日: yearly by default, but the recurrence month/day
    // come from the birth-date picker on the form itself.
    var birthdayAutoRepeat by remember { mutableStateOf(false) }

    // Date-picker draft (the physical solar date is the source of truth;
    // switching 公历/农历 only changes how it is displayed/edited, so the
    // selected day never jumps).
    var pickerDate by remember { mutableStateOf(initialDate) }
    var pickerLunar by remember { mutableStateOf(initialLunar) }

    val isBirthdayCategory = category == CategoryStore.ID_BIRTHDAY

    // Wheel styling: primary for the centered value, weakened for the rest,
    // and no selection background block (NumberPicker has none).
    val pickerColors = NumberPickerDefaults.colors(
        selectedTextColor = MiuixTheme.colorScheme.primary,
        unselectedTextColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
    val pickerTextStyle = MiuixTheme.textStyles.title2
    val headerStyle = MiuixTheme.textStyles.footnote2
    val headerColor = MiuixTheme.colorScheme.onSurfaceVariantSummary

    /** Shared "go back one level" used by the back gesture and × button. */
    fun pageBack() {
        page = when (page) {
            AddSheetPage.FORM -> return
            else -> AddSheetPage.FORM
        }
    }

    /** Seeds the lunar draft from a physical date (solar -> lunar). */
    fun seedLunarFrom(date: LocalDate) {
        val ld = LunarCalendar.solarToLunar(date)
        lunarMonth = LunarCalendar.encodeLunarMonth(ld.month, ld.isLeapMonth)
        lunarDay = ld.day
    }

    /**
     * 公历/农历 switch shared by every config page. Turning it on converts
     * the current selection to lunar; turning it off converts back — in both
     * directions the physical day is preserved.
     */
    fun toggleLunar(checked: Boolean) {
        if (checked == isLunar) return
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (checked) {
            // Reuse the retained lunar draft when it is still in sync with
            // the solar selection; only seed when there is none (fresh
            // event, or the solar month/day was edited while 农历 was off).
            if (lunarMonth == null || lunarDay == null) {
                when (repeatType) {
                    0, 1, 2 -> seedLunarFrom(safeLocalDate(year, month, day))
                    3 -> seedLunarFrom(safeDateOf(year, month, monthDay))
                    4 -> seedLunarFrom(safeDateOf(year, yearMonth, monthDay))
                }
            }
        } else {
            // Convert back using the lunar year of the *selected* solar
            // date, not the form anchor's lunar year: around 春节 the two
            // can differ by one, which would move the selected month/day.
            val solarAnchor = when (repeatType) {
                3 -> safeDateOf(year, month, monthDay)
                4 -> safeDateOf(year, yearMonth, monthDay)
                else -> safeLocalDate(year, month, day)
            }
            val lunarAnchor = LunarCalendar.solarToLunar(solarAnchor)
            val encoded = lunarMonth
                ?: LunarCalendar.encodeLunarMonth(lunarAnchor.month, lunarAnchor.isLeapMonth)
            val ld = lunarDay ?: lunarAnchor.day
            when (repeatType) {
                0, 1, 2 -> Unit
                3 -> {
                    // Same helper as the tests: one conversion for month and day.
                    monthDay = DateUtils.lunarRuleToSolar(lunarAnchor.year, encoded, ld).second
                }
                4 -> {
                    val (solarMonth, solarDay) =
                        DateUtils.lunarRuleToSolar(lunarAnchor.year, encoded, ld)
                    yearMonth = solarMonth
                    monthDay = solarDay
                }
            }
            // The solar fallback only carries month/day, so it cannot by
            // itself rebuild the lunar year. Keep the lunar draft around;
            // toggling back on then restores the exact same lunar date.
        }
        isLunar = checked
    }

    /** Opens the date picker seeded from the current form date. */
    fun openDatePicker() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        pickerDate = safeLocalDate(year, month, day)
        pickerLunar = isLunar
        page = AddSheetPage.DATE
    }

    /** Applies the date-picker draft back to the form. */
    fun applyPicker() {
        val picked = pickerDate
        year = picked.year
        month = picked.monthValue
        day = picked.dayOfMonth
        isLunar = pickerLunar
        if (pickerLunar) {
            seedLunarFrom(picked)
        } else {
            lunarMonth = null
            lunarDay = null
        }
        // Keep the repeat seeds in sync with the picked date so the preview
        // and the confirmed event describe the same day.
        when (repeatType) {
            2 -> weekday = picked.dayOfWeek.value
            3 -> monthDay = picked.dayOfMonth
            4 -> {
                yearMonth = picked.monthValue
                monthDay = picked.dayOfMonth
            }
        }
        if (isBirthdayCategory) {
            yearMonth = picked.monthValue
            monthDay = picked.dayOfMonth
        }
        page = AddSheetPage.FORM
    }

    fun applyPreset(preset: HolidayPreset) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        title = preset.name
        val lunarPreset = preset.lunarMonth != null && preset.lunarDay != null
        repeatType = if (preset.repeatType == 5) 4 else preset.repeatType
        isLunar = lunarPreset
        // A preset is a deliberate choice; don't let a category-auto repeat
        // revert it when the category is changed later.
        anniversaryAutoRepeat = false
        birthdayAutoRepeat = false
        if (lunarPreset) {
            lunarMonth = LunarCalendar.encodeLunarMonth(preset.lunarMonth!!, isLeapMonth = false)
            lunarDay = preset.lunarDay
            val anchor = LunarCalendar.nextLunarAnniversary(
                // 除夕 falls on the last day of the lunar year; the day is
                // clamped to 29 when 腊月 has only 29 days.
                preset.lunarMonth!!, preset.lunarDay!!, today,
            )
            year = anchor.year
            month = anchor.monthValue
            day = anchor.dayOfMonth
            yearMonth = anchor.monthValue
            monthDay = anchor.dayOfMonth
        } else {
            lunarMonth = null
            lunarDay = null
            val candidate = safeDateOf(today.year, preset.month, preset.day)
            val anchor = if (candidate.isBefore(today)) {
                safeDateOf(today.year + 1, preset.month, preset.day)
            } else {
                candidate
            }
            year = anchor.year
            month = anchor.monthValue
            day = anchor.dayOfMonth
            // Solar yearly holidays must carry their real month/day in the
            // repeat fields, otherwise the confirm callback emits today.
            yearMonth = preset.month
            monthDay = preset.day
        }
    }

    /**
     * Tapping a repeat option: 不重复 returns straight to the form; every
     * other type slides into its own config page seeded from the current
     * selection. The 农历 choice is preserved and re-seeded for the new type.
     */
    fun selectRepeat(index: Int) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        val previousType = repeatType
        repeatType = index
        // A retained lunar draft belongs to the previous repeat type; drop
        // it when 农历 is off so the next toggle re-seeds from solar.
        if (!isLunar) {
            lunarMonth = null
            lunarDay = null
        }
        // A manual repeat choice is deliberate — it survives category changes.
        anniversaryAutoRepeat = false
        birthdayAutoRepeat = false
        val selected = safeLocalDate(year, month, day)
        when (index) {
            0 -> {
                // Keep the calendar choice; a one-off still has a real date.
                if (isLunar) seedLunarFrom(selected)
                // Stays on the form — the dropdown collapses on selection.
            }
            // Keep the previously chosen weekday when re-entering the
            // weekly config; otherwise seed from the selected date.
            2 -> {
                if (previousType != 2) weekday = selected.dayOfWeek.value
                if (isLunar) seedLunarFrom(selected)
                page = AddSheetPage.CONFIG
            }
            3 -> {
                if (previousType != 3 && previousType != 4) {
                    monthDay = selected.dayOfMonth
                    if (isLunar) seedLunarFrom(selected)
                }
                page = AddSheetPage.CONFIG
            }
            4 -> {
                if (previousType != 4) {
                    yearMonth = selected.monthValue
                    if (previousType != 3) monthDay = selected.dayOfMonth
                    if (isLunar) {
                        val ld = LunarCalendar.solarToLunar(selected)
                        lunarMonth = LunarCalendar.encodeLunarMonth(ld.month, ld.isLeapMonth)
                        if (previousType != 3 || lunarDay == null) lunarDay = ld.day
                    }
                }
                page = AddSheetPage.CONFIG
            }
            else -> {
                if (isLunar) seedLunarFrom(selected)
                page = AddSheetPage.CONFIG
            }
        }
    }

    val anchorDate = safeLocalDate(year, month, day)
    val anchorLunar = LunarCalendar.solarToLunar(anchorDate)
    val repeatSummary = when (repeatType) {
        0 -> "不重复"
        1 -> "每天 %02d:%02d".format(hour, minute) + if (isLunar) "（农历）" else ""
        2 -> "每周${DateUtils.weekdayName(weekday)}" + if (isLunar) "（农历）" else ""
        3 -> if (isLunar) {
            val d = lunarDay ?: anchorLunar.day
            "每月农历${DateUtils.lunarDayName(d)}"
        } else {
            "每月${monthDay}日"
        }
        4 -> if (isLunar) {
            val encoded = lunarMonth
                ?: LunarCalendar.encodeLunarMonth(anchorLunar.month, anchorLunar.isLeapMonth)
            val (lm, leap) = LunarCalendar.decodeLunarMonth(encoded)
            val d = lunarDay ?: anchorLunar.day
            "每年农历${LunarCalendar.monthLabel(lm, leap)}${DateUtils.lunarDayName(d)}"
        } else {
            "每年${yearMonth}月${monthDay}日"
        }
        else -> "不重复"
    }

    val sheetTitle = when (page) {
        AddSheetPage.FORM -> if (editEvent != null) "编辑倒数日" else "添加倒数日"
        AddSheetPage.CONFIG -> RepeatItems[repeatType] + if (isLunar) " · 农历" else ""
        AddSheetPage.DATE -> "选择日期"
    }

    OverlayBottomSheet(
        title = sheetTitle,
        show = show,
        onDismissFinished = onDismissFinished,
        // Silver-gray canvas so the white cards stand out (light:
        // #F7F7F7, dark: black — same as the page canvas).
        backgroundColor = MiuixTheme.colorScheme.surface,
        // On sub-pages the sheet itself must not consume the back gesture
        // (or drag-dismiss / outside-tap): those are routed one level back
        // by the BackHandler below. Only the form page allows direct dismiss.
        allowDismiss = page == AddSheetPage.FORM,
        startAction = {
            IconButton(
                onClick = {
                    if (page != AddSheetPage.FORM) {
                        pageBack()
                    } else {
                        onDismiss()
                    }
                },
            ) {
                Icon(
                    imageVector = MiuixIcons.Close,
                    contentDescription = "取消",
                    tint = MiuixTheme.colorScheme.onBackground,
                )
            }
        },
        endAction = {
            // The date picker owns its bottom 取消/确定 buttons; keep the
            // top-right ✓ for the form/config pages only.
            if (page != AddSheetPage.DATE) {
                IconButton(
                    onClick = {
                        when (page) {
                            AddSheetPage.FORM -> {
                                if (title.isNotBlank()) {
                                    val date = safeLocalDate(year, month, day)
                                    // 生日: the picked date IS the birth date; it is
                                    // stored separately and also drives the yearly
                                    // recurrence (solar month/day, or the lunar
                                    // equivalent when the 农历 switch is on).
                                    val birth = if (isBirthdayCategory) date else null
                                    val effectiveRepeat = when {
                                        birth != null -> if (isLunar) 5 else 4
                                        repeatType == 4 && isLunar -> 5
                                        else -> repeatType
                                    }
                                    // Lunar components: birthdays always derive
                                    // them from the birth date; other types use
                                    // the config/page selection with the anchor
                                    // date as a fallback.
                                    val lunarOut = if (isLunar) {
                                        val ld = LunarCalendar.solarToLunar(birth ?: date)
                                        val encoded = when {
                                            birth != null -> LunarCalendar.encodeLunarMonth(
                                                ld.month, ld.isLeapMonth,
                                            )
                                            else -> lunarMonth
                                                ?: LunarCalendar.encodeLunarMonth(
                                                    ld.month, ld.isLeapMonth,
                                                )
                                        }
                                        encoded to (lunarDay ?: ld.day)
                                    } else {
                                        null
                                    }
                                    onConfirm(
                                        title, date.toEpochDay(), note,
                                        effectiveRepeat,
                                        lunarOut?.first,
                                        lunarOut?.second,
                                        if (effectiveRepeat == 2) weekday else null,
                                        when {
                                            birth != null && effectiveRepeat == 4 ->
                                                birth.dayOfMonth
                                            effectiveRepeat == 3 || effectiveRepeat == 4 -> monthDay
                                            else -> null
                                        },
                                        when {
                                            birth != null && effectiveRepeat == 4 ->
                                                birth.monthValue
                                            effectiveRepeat == 4 -> yearMonth
                                            else -> null
                                        },
                                        if (effectiveRepeat == 1) hour else null,
                                        if (effectiveRepeat == 1) minute else null,
                                        category,
                                        birth?.toEpochDay(),
                                    )
                                }
                            }
                            AddSheetPage.CONFIG -> {
                                // Confirming the config page just returns to the
                                // form; the auto-repeat stays "unconfirmed", so
                                // switching the category still reverts it.
                                page = AddSheetPage.FORM
                            }
                            AddSheetPage.DATE -> Unit
                        }
                    },
                ) {
                    Icon(
                        imageVector = MiuixIcons.Ok,
                        contentDescription = "确定",
                        tint = if (title.isNotBlank() || page != AddSheetPage.FORM)
                            MiuixTheme.colorScheme.primary
                        else
                            MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        },
        onDismissRequest = {
            // Back/outside dismiss from a sub-page only pops one level.
            if (page != AddSheetPage.FORM) pageBack() else onDismiss()
        },
    ) {
        // Must live INSIDE the sheet content: it then composes within the
        // sheet's popup after the sheet's own NavigationBackHandler, so on
        // sub-pages this handler receives the back gesture first and walks
        // back one page instead of the sheet sliding fully off-screen.
        BackHandler(enabled = page != AddSheetPage.FORM) { pageBack() }

        AnimatedContent(
            targetState = page,
            transitionSpec = {
                if (targetState == AddSheetPage.FORM) {
                    // back: selection page slides out to the right
                    (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it } + fadeOut())
                } else {
                    // forward: selection page slides in from the right
                    (slideInHorizontally { it } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 4 } + fadeOut())
                }
            },
            label = "addSheetPage",
        ) { current ->
            when (current) {
                AddSheetPage.FORM -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        // Scrollable so the IME shrinking the sheet never
                        // squashes the date row together — content keeps
                        // its intrinsic height and scrolls instead.
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TextField(
                        value = title,
                        onValueChange = { title = it },
                        label = "事件名称",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    TextField(
                        value = note,
                        onValueChange = { note = it },
                        label = "备注（可选）",
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Entry rows: repeat rule + holiday quick presets, both
                    // as Miuix dropdowns (selection stays on the form; every
                    // repeat type except 不重复 then slides one level deeper
                    // into its own config page).
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OverlayDropdownPreference(
                            title = "重复",
                            summary = repeatSummary,
                            items = RepeatItems,
                            selectedIndex = repeatType,
                            showValue = false,
                            renderInRootScaffold = false,
                            onSelectedIndexChange = { selectRepeat(it) },
                        )
                        // Category: 未分类 + every category (built-in & custom).
                        val categoryItems = listOf("未分类") + categories.map { it.name }
                        val categoryIndex = if (category == null) 0
                        else categories.indexOfFirst { it.id == category } + 1
                        OverlayDropdownPreference(
                            title = "分类",
                            summary = if (categoryIndex in categoryItems.indices) categoryItems[categoryIndex] else "未分类",
                            items = categoryItems,
                            selectedIndex = categoryIndex,
                            showValue = false,
                            renderInRootScaffold = false,
                            onSelectedIndexChange = { index ->
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                val picked = if (index == 0) null else categories.getOrNull(index - 1)?.id
                                if (picked == CategoryStore.ID_ANNIVERSARY && repeatType == 0) {
                                    // 纪念日 defaults to a yearly repeat: slide
                                    // straight into the 每年 month/day config page,
                                    // seeded from the currently picked date (same
                                    // flow as choosing 每年 in the repeat dropdown).
                                    val selected = safeLocalDate(year, month, day)
                                    repeatType = 4
                                    yearMonth = selected.monthValue
                                    monthDay = selected.dayOfMonth
                                    if (isLunar) seedLunarFrom(selected) else {
                                        lunarMonth = null
                                        lunarDay = null
                                    }
                                    anniversaryAutoRepeat = true
                                    page = AddSheetPage.CONFIG
                                } else if (anniversaryAutoRepeat && picked != CategoryStore.ID_ANNIVERSARY) {
                                    // Leaving 纪念日 drops the category-auto
                                    // yearly repeat so the form isn't stuck on it.
                                    repeatType = 0
                                    anniversaryAutoRepeat = false
                                    if (isLunar) seedLunarFrom(safeLocalDate(year, month, day)) else {
                                        lunarMonth = null
                                        lunarDay = null
                                    }
                                }
                                if (picked == CategoryStore.ID_BIRTHDAY) {
                                    // 生日 defaults to a yearly repeat, but no
                                    // config page: the birth-date picker right
                                    // below supplies the month/day (and the year
                                    // that drives 年龄/生肖).
                                    val selected = safeLocalDate(year, month, day)
                                    if (repeatType == 0 || repeatType == 4) {
                                        repeatType = 4
                                        yearMonth = selected.monthValue
                                        monthDay = selected.dayOfMonth
                                        if (isLunar) seedLunarFrom(selected) else {
                                            lunarMonth = null
                                            lunarDay = null
                                        }
                                    }
                                    birthdayAutoRepeat = true
                                } else if (birthdayAutoRepeat && picked != CategoryStore.ID_BIRTHDAY) {
                                    repeatType = 0
                                    birthdayAutoRepeat = false
                                    if (isLunar) seedLunarFrom(safeLocalDate(year, month, day)) else {
                                        lunarMonth = null
                                        lunarDay = null
                                    }
                                }
                                category = picked
                            },
                        )
                        OverlayDropdownPreference(
                            title = "节假日",
                            summary = "快速添加节日，自动设置日期与重复",
                            items = AllHolidays.map { it.name },
                            // No persistent selection — picking a preset
                            // fills the form instead of marking a value.
                            selectedIndex = -1,
                            maxHeight = 320.dp,
                            renderInRootScaffold = false,
                            onSelectedIndexChange = { applyPreset(AllHolidays[it]) },
                        )
                    }

                    // Date row — meaningful for one-off events and birthdays.
                    // Recurring events get their parameters from the config
                    // page, but the anchor year is still retained in epochDay.
                    if (repeatType == 0 || isBirthdayCategory) {
                        val lunarText = "农历${LunarCalendar.monthLabel(anchorLunar.month, anchorLunar.isLeapMonth)}${DateUtils.lunarDayName(anchorLunar.day)}"
                        val dateText = "${year}年${month}月${day}日" +
                            if (isLunar) " · $lunarText" else ""
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { openDatePicker() }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isBirthdayCategory) "出生日期" else "日期",
                                        style = MiuixTheme.textStyles.body1,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (isBirthdayCategory) {
                                            "用于计算年龄与生肖 · $dateText"
                                        } else {
                                            dateText
                                        },
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                Icon(
                                    imageVector = MiuixIcons.ChevronForward,
                                    contentDescription = "选择日期",
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }

                    // One-line live preview (compact — keeps the form
                    // short enough to never need scrolling).
                    val previewText = when {
                        // 生日: the picked date is the birth date, so the
                        // preview can already show 周岁 + 生肖.
                        isBirthdayCategory -> {
                            val birth = safeLocalDate(year, month, day)
                            val probeRepeat = if (isLunar) 5 else 4
                            val ld = if (isLunar) LunarCalendar.solarToLunar(birth) else null
                            val probe = CountdownEvent(
                                id = "preview",
                                title = "",
                                epochDay = birth.toEpochDay(),
                                birthEpochDay = birth.toEpochDay(),
                                category = CategoryStore.ID_BIRTHDAY,
                                repeatType = probeRepeat,
                                lunarMonth = ld?.let {
                                    LunarCalendar.encodeLunarMonth(it.month, it.isLeapMonth)
                                },
                                lunarDay = ld?.day,
                                repeatMonthDay = if (probeRepeat == 4) birth.dayOfMonth else null,
                                repeatYearMonth = if (probeRepeat == 4) birth.monthValue else null,
                            )
                            val nextDate = DateUtils.effectiveDate(probe)
                            val diff = nextDate.toEpochDay() - DateUtils.todayEpochDay()
                            val info = DateUtils.birthdayLine(probe).orEmpty()
                            buildString {
                                append(info.ifBlank { DateUtils.repeatLabel(probe) })
                                if (diff == 0L) append("，就是今天")
                                else append("，还有 $diff 天")
                            }
                        }
                        repeatType == 0 -> {
                            val selectedDate = safeLocalDate(year, month, day)
                            val diff = selectedDate.toEpochDay() - DateUtils.todayEpochDay()
                            val lunarSuffix = if (isLunar) {
                                val ld = LunarCalendar.solarToLunar(selectedDate)
                                "（农历${LunarCalendar.monthLabel(ld.month, ld.isLeapMonth)}${DateUtils.lunarDayName(ld.day)}）"
                            } else ""
                            when {
                                diff == 0L -> "就是今天$lunarSuffix"
                                diff > 0 -> "距离 ${selectedDate.year}年${selectedDate.monthValue}月${selectedDate.dayOfMonth}日$lunarSuffix 还有 $diff 天"
                                else -> "距离 ${selectedDate.year}年${selectedDate.monthValue}月${selectedDate.dayOfMonth}日$lunarSuffix 已过去 ${-diff} 天"
                            }
                        }
                        // Daily: the countdown is always "today" — just the rule.
                        repeatType == 1 -> repeatSummary
                        else -> {
                            val probeRepeat = if (repeatType == 4 && isLunar) 5 else repeatType
                            val probe = CountdownEvent(
                                id = "preview",
                                title = "",
                                epochDay = DateUtils.todayEpochDay(),
                                note = null,
                                repeatType = probeRepeat.takeIf { it != 0 },
                                lunarMonth = if (isLunar) lunarMonth else null,
                                lunarDay = if (isLunar) lunarDay else null,
                                repeatWeekday = if (repeatType == 2) weekday else null,
                                repeatMonthDay = if (repeatType == 3 || repeatType == 4) monthDay else null,
                                repeatYearMonth = if (repeatType == 4) yearMonth else null,
                                timeHour = if (repeatType == 1) hour else null,
                                timeMinute = if (repeatType == 1) minute else null,
                            )
                            val nextDate = DateUtils.effectiveDate(probe)
                            val diff = nextDate.toEpochDay() - DateUtils.todayEpochDay()
                            if (diff == 0L) "「$repeatSummary」 就是今天"
                            else "「$repeatSummary」 下次 ${nextDate.year}年${nextDate.monthValue}月${nextDate.dayOfMonth}日，还有 $diff 天"
                        }
                    }
                    Text(
                        text = previewText,
                        color = MiuixTheme.colorScheme.primary,
                        style = MiuixTheme.textStyles.subtitle,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                AddSheetPage.CONFIG -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                ) {
                    // Every repeat type gets its own 公历/农历 choice.
                    Card(modifier = Modifier.fillMaxWidth()) {
                        SwitchPreference(
                            checked = isLunar,
                            onCheckedChange = { toggleLunar(it) },
                            title = "农历",
                            summary = when (repeatType) {
                                1, 2 -> "每天/每周的重复与历法无关，仅记录选择的历法"
                                3 -> if (isLunar) {
                                    "按农历每月第${lunarDay ?: 1}天重复"
                                } else {
                                    "按公历每月第${monthDay}天重复"
                                }
                                4 -> if (isLunar) "按农历月日重复" else "按公历月日重复"
                                else -> ""
                            },
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    when (repeatType) {
                        // 每天 → time of day
                        1 -> Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(16.dp),
                        ) {
                            Column {
                                Row {
                                    Text(
                                        text = "时",
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        style = headerStyle,
                                        color = headerColor,
                                    )
                                    Text(
                                        text = "分",
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        style = headerStyle,
                                        color = headerColor,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    NumberPicker(
                                        value = hour,
                                        onValueChange = { hour = it },
                                        range = 0..23,
                                        label = { "%02d".format(it) },
                                        visibleItemCount = 3,
                                        wrapAround = true,
                                        colors = pickerColors,
                                        textStyle = pickerTextStyle,
                                        modifier = Modifier.weight(1f),
                                    )
                                    NumberPicker(
                                        value = minute,
                                        onValueChange = { minute = it },
                                        range = 0..59,
                                        label = { "%02d".format(it) },
                                        visibleItemCount = 3,
                                        wrapAround = true,
                                        colors = pickerColors,
                                        textStyle = pickerTextStyle,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }

                        // 每周 → weekday list
                        2 -> Card(modifier = Modifier.fillMaxWidth()) {
                            WeekdayItems.forEachIndexed { index, label ->
                                SelectRow(
                                    label = label,
                                    selected = weekday == index + 1,
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        weekday = index + 1
                                        page = AddSheetPage.FORM
                                    },
                                )
                            }
                        }

                        // 每月 → day of month (lunar day when 农历 is on)
                        3 -> Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(16.dp),
                        ) {
                            Column {
                                Text(
                                    text = "日",
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center,
                                    style = headerStyle,
                                    color = headerColor,
                                )
                                NumberPicker(
                                    value = if (isLunar) (lunarDay ?: 1) else monthDay,
                                    onValueChange = { value ->
                                        if (isLunar) {
                                            lunarDay = value
                                        } else {
                                            monthDay = value
                                            // Solar edit invalidates the retained
                                            // lunar draft (see toggleLunar).
                                            lunarMonth = null
                                            lunarDay = null
                                        }
                                    },
                                    range = if (isLunar) 1..30 else 1..31,
                                    label = { if (isLunar) DateUtils.lunarDayName(it) else "$it" },
                                    visibleItemCount = 3,
                                    wrapAround = true,
                                    colors = pickerColors,
                                    textStyle = pickerTextStyle,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (isLunar) {
                                    Text(
                                        text = "农历小月自动按廿九计算",
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                            }
                        }

                        // 每年 → month + day (lunar months include 闰月)
                        4 -> {
                            val lunarMonths = LunarCalendar.monthsOf(anchorLunar.year)
                            val encoded = lunarMonth
                                ?: LunarCalendar.encodeLunarMonth(
                                    anchorLunar.month, anchorLunar.isLeapMonth,
                                )
                            val (selMonth, selLeap) = LunarCalendar.decodeLunarMonth(encoded)
                            val monthIndex = lunarMonths
                                .indexOfFirst { it.month == selMonth && it.isLeap == selLeap }
                                .let { idx ->
                                    if (idx >= 0) idx
                                    else lunarMonths.indexOfFirst {
                                        it.month == selMonth && !it.isLeap
                                    }.coerceAtLeast(0)
                                }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Column {
                                    Row {
                                        Text(
                                            text = "月",
                                            modifier = Modifier.weight(1f),
                                            textAlign = TextAlign.Center,
                                            style = headerStyle,
                                            color = headerColor,
                                        )
                                        Text(
                                            text = "日",
                                            modifier = Modifier.weight(1f),
                                            textAlign = TextAlign.Center,
                                            style = headerStyle,
                                            color = headerColor,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (isLunar) {
                                            NumberPicker(
                                                value = monthIndex,
                                                onValueChange = { idx ->
                                                    val spec = lunarMonths[idx]
                                                    lunarMonth = LunarCalendar.encodeLunarMonth(
                                                        spec.month, spec.isLeap,
                                                    )
                                                    lunarDay = (lunarDay ?: anchorLunar.day)
                                                        .coerceIn(1, spec.days)
                                                },
                                                range = 0 until lunarMonths.size,
                                                label = { lunarMonths[it].label },
                                                visibleItemCount = 3,
                                                colors = pickerColors,
                                                textStyle = pickerTextStyle,
                                                modifier = Modifier.weight(1f),
                                            )
                                        } else {
                                            NumberPicker(
                                                value = yearMonth,
                                                onValueChange = { value ->
                                                    yearMonth = value
                                                    // Solar edit invalidates the
                                                    // retained lunar draft.
                                                    lunarMonth = null
                                                    lunarDay = null
                                                },
                                                range = 1..12,
                                                label = { "$it" },
                                                visibleItemCount = 3,
                                                wrapAround = true,
                                                colors = pickerColors,
                                                textStyle = pickerTextStyle,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        NumberPicker(
                                            value = if (isLunar) {
                                                (lunarDay ?: anchorLunar.day).coerceIn(1, 30)
                                            } else {
                                                monthDay
                                            },
                                            onValueChange = { value ->
                                                if (isLunar) {
                                                    lunarDay = value
                                                } else {
                                                    monthDay = value
                                                    // Solar edit invalidates the
                                                    // retained lunar draft.
                                                    lunarMonth = null
                                                    lunarDay = null
                                                }
                                            },
                                            range = if (isLunar) 1..30 else 1..31,
                                            label = { if (isLunar) DateUtils.lunarDayName(it) else "$it" },
                                            visibleItemCount = 3,
                                            wrapAround = true,
                                            colors = pickerColors,
                                            textStyle = pickerTextStyle,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (isLunar) {
                                        Text(
                                            text = "闰月仅在该年存在时生效，否则按同名普通月计算；小月按廿九计算",
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            modifier = Modifier.padding(top = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "· 调整完成后点击右上角 ✓ 返回",
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.body2,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                AddSheetPage.DATE -> {
                    val solar = pickerDate
                    val lunar = LunarCalendar.solarToLunar(solar)
                    val lunarText = "农历${lunar.year}年${LunarCalendar.monthLabel(lunar.month, lunar.isLeapMonth)}${DateUtils.lunarDayName(lunar.day)}"
                    val solarText = "${solar.year}年${solar.monthValue}月${solar.dayOfMonth}日"
                    val summary = if (pickerLunar) "$lunarText · $solarText" else "$solarText · $lunarText"
                    val baseSolarRange = if (isBirthdayCategory) {
                        (today.year - 120)..today.year
                    } else {
                        (today.year - 50)..(today.year + 50)
                    }
                    // Keep the current date's year in range even when a lunar
                    // selection converts to a solar year outside the default
                    // window (e.g. lunar 1900 -> solar 1901).
                    val solarYearRange = minOf(baseSolarRange.first, solar.year)..maxOf(baseSolarRange.last, solar.year)
                    val lunarYearRange = LunarCalendar.LUNAR_YEAR_MIN..LunarCalendar.LUNAR_YEAR_MAX

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp),
                    ) {
                        Text(
                            text = summary,
                            color = MiuixTheme.colorScheme.primary,
                            style = MiuixTheme.textStyles.subtitle,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Card(modifier = Modifier.fillMaxWidth()) {
                            SwitchPreference(
                                checked = pickerLunar,
                                onCheckedChange = { checked ->
                                    pickerLunar = checked
                                    // Keep the selected day inside the lunar
                                    // table (1900-01-31 .. 2101-01-28) so the
                                    // lunar wheels always read back the day.
                                    if (checked && pickerDate.isAfter(LunarCalendar.MAX_SOLAR_DATE)) {
                                        pickerDate = LunarCalendar.MAX_SOLAR_DATE
                                    }
                                },
                                title = "农历",
                                summary = "切换公历/农历时保持同一天",
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(16.dp),
                        ) {
                            Column {
                                Row {
                                    Text(
                                        text = "年",
                                        modifier = Modifier.weight(1.5f),
                                        textAlign = TextAlign.Center,
                                        style = headerStyle,
                                        color = headerColor,
                                    )
                                    Text(
                                        text = "月",
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        style = headerStyle,
                                        color = headerColor,
                                    )
                                    Text(
                                        text = "日",
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        style = headerStyle,
                                        color = headerColor,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (pickerLunar) {
                                        val lunarMonths = LunarCalendar.monthsOf(lunar.year)
                                        val monthIndex = lunarMonths
                                            .indexOfFirst {
                                                it.month == lunar.month && it.isLeap == lunar.isLeapMonth
                                            }
                                            .let { idx ->
                                                if (idx >= 0) idx
                                                else lunarMonths.indexOfFirst {
                                                    it.month == lunar.month && !it.isLeap
                                                }.coerceAtLeast(0)
                                            }
                                        val maxDay = LunarCalendar.monthDays(
                                            lunar.year, lunar.month, lunar.isLeapMonth,
                                        )
                                        NumberPicker(
                                            value = lunar.year,
                                            onValueChange = { y ->
                                                // Leap-month selection falls back
                                                // to the normal month in years
                                                // without that leap month.
                                                pickerDate = LunarCalendar.lunarToSolar(
                                                    y, lunar.month, lunar.day, lunar.isLeapMonth,
                                                )
                                            },
                                            range = lunarYearRange,
                                            label = { "$it" },
                                            visibleItemCount = 3,
                                            colors = pickerColors,
                                            textStyle = pickerTextStyle,
                                            modifier = Modifier.weight(1.5f),
                                        )
                                        NumberPicker(
                                            value = monthIndex,
                                            onValueChange = { idx ->
                                                val spec = lunarMonths[idx]
                                                val d = lunar.day.coerceIn(1, spec.days)
                                                pickerDate = LunarCalendar.lunarToSolar(
                                                    lunar.year, spec.month, d, spec.isLeap,
                                                )
                                            },
                                            range = 0 until lunarMonths.size,
                                            label = { lunarMonths[it].label },
                                            visibleItemCount = 3,
                                            colors = pickerColors,
                                            textStyle = pickerTextStyle,
                                            modifier = Modifier.weight(1f),
                                        )
                                        NumberPicker(
                                            value = lunar.day.coerceIn(1, maxDay),
                                            onValueChange = { d ->
                                                pickerDate = LunarCalendar.lunarToSolar(
                                                    lunar.year, lunar.month, d, lunar.isLeapMonth,
                                                )
                                            },
                                            range = 1..maxDay,
                                            label = { DateUtils.lunarDayName(it) },
                                            visibleItemCount = 3,
                                            wrapAround = true,
                                            colors = pickerColors,
                                            textStyle = pickerTextStyle,
                                            modifier = Modifier.weight(1f),
                                        )
                                    } else {
                                        NumberPicker(
                                            value = solar.year,
                                            onValueChange = { y ->
                                                pickerDate = safeDateOf(
                                                    y, solar.monthValue, solar.dayOfMonth,
                                                )
                                            },
                                            range = solarYearRange,
                                            label = { "$it" },
                                            visibleItemCount = 3,
                                            colors = pickerColors,
                                            textStyle = pickerTextStyle,
                                            modifier = Modifier.weight(1.5f),
                                        )
                                        NumberPicker(
                                            value = solar.monthValue,
                                            onValueChange = { m ->
                                                pickerDate = safeDateOf(
                                                    solar.year, m, solar.dayOfMonth,
                                                )
                                            },
                                            range = 1..12,
                                            label = { "$it" },
                                            visibleItemCount = 3,
                                            wrapAround = true,
                                            colors = pickerColors,
                                            textStyle = pickerTextStyle,
                                            modifier = Modifier.weight(1f),
                                        )
                                        NumberPicker(
                                            value = solar.dayOfMonth,
                                            onValueChange = { d ->
                                                pickerDate = safeDateOf(
                                                    solar.year, solar.monthValue, d,
                                                )
                                            },
                                            range = 1..solar.lengthOfMonth(),
                                            label = { "$it" },
                                            visibleItemCount = 3,
                                            wrapAround = true,
                                            colors = pickerColors,
                                            textStyle = pickerTextStyle,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            Button(
                                onClick = { page = AddSheetPage.FORM },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(),
                            ) {
                                Text("取消")
                            }
                            Button(
                                onClick = {
                                    applyPicker()
                                    page = AddSheetPage.FORM
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Text("确定")
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One selectable row with an Ok checkmark when selected (Miuix style). */
@Composable
private fun SelectRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = if (selected)
                MiuixTheme.colorScheme.primary
            else
                MiuixTheme.colorScheme.onSurface,
            style = MiuixTheme.textStyles.body1,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = MiuixIcons.Ok,
                contentDescription = "已选择",
                tint = MiuixTheme.colorScheme.primary,
            )
        }
    }
}

/** Safely construct a LocalDate, clamping the day if the selected day is invalid. */
private fun safeLocalDate(year: Int, month: Int, day: Int): LocalDate {
    val validDay = day.coerceIn(1, LocalDate.of(year, month, 1).lengthOfMonth())
    return LocalDate.of(year, month, validDay)
}

/** Feb 29 tolerant date construction for presets. */
private fun safeDateOf(year: Int, month: Int, day: Int): LocalDate {
    val validDay = day.coerceIn(1, LocalDate.of(year, month, 1).lengthOfMonth())
    return LocalDate.of(year, month, validDay)
}
