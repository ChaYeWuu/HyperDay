package com.chayewuu.hypermatter.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import java.time.LocalDate
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chayewuu.hypermatter.R
import com.chayewuu.hypermatter.data.CategoryStore
import com.chayewuu.hypermatter.data.CountdownEvent
import com.chayewuu.hypermatter.data.CountdownUnit
import com.chayewuu.hypermatter.data.DateUtils
import com.chayewuu.hypermatter.ui.glass.GlassFab
import com.chayewuu.hypermatter.ui.glass.LiquidGlassCard
import com.chayewuu.hypermatter.ui.theme.LocalCategoryStore
import com.chayewuu.hypermatter.ui.theme.LocalEventViewModel
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun HomePage(
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    onOpenEvent: (String) -> Unit = {},
    onAddClick: () -> Unit = {},
    showFab: Boolean = true,
    // Owned by MainTabs so the add-event sheet can inherit the active filter.
    selectedCategory: String? = null,
    onSelectedCategoryChange: (String?) -> Unit = {},
) {
    val viewModel = LocalEventViewModel.current
    val events by viewModel.events.collectAsState()
    val view = LocalView.current
    val categoryStore = LocalCategoryStore.current
    val categories by categoryStore.categories.collectAsState()

    // null = 全部 (no category filter). State is hoisted to MainTabs.
    val upcoming = remember(events, selectedCategory) {
        // Recurring events always target their next occurrence and never
        // fall into the "past" bucket; sorting uses the effective date.
        events
            .filter { !DateUtils.isPastEvent(it) }
            .filter { selectedCategory == null || it.category == selectedCategory }
            .sortedBy { DateUtils.effectiveEpochDay(it) }
    }
    val past = remember(events, selectedCategory) {
        events
            .filter { DateUtils.isPastEvent(it) }
            .filter { selectedCategory == null || it.category == selectedCategory }
            .sortedByDescending { it.epochDay }
    }

    /** Category display name for a card pill (null = uncategorized). */
    fun categoryName(id: String?): String? = categoryStore.byId(id)?.name

    // Pending deletion: set by the card's long-press menu, consumed by the
    // confirmation dialog below.
    var deleteTarget by remember { mutableStateOf<CountdownEvent?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    // Pending edit: set by the card's long-press menu, opens the add sheet
    // in edit mode (prefilled).
    var editTarget by remember { mutableStateOf<CountdownEvent?>(null) }
    var showEditSheet by remember { mutableStateOf(false) }
    var editSheetSession by remember { mutableLongStateOf(0L) }
    fun requestEdit(event: CountdownEvent) {
        if (editTarget != null) return // Do not replace a draft during its exit.
        ++editSheetSession
        editTarget = event
        showEditSheet = true
    }

    fun requestDelete(event: CountdownEvent) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (deleteTarget != null) return
        deleteTarget = event
        showDeleteDialog = true
    }

    // Content extends under the blurred top bar (frosted when scrolled);
    // the bar's height is fed to the list as content padding instead.
    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                // Miuix overscroll bounce + boundary haptic
                .scrollEndHaptic()
                .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            overscrollEffect = null,
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding() + 96.dp,
            ),
        ) {
            // Category filter chips (全部 + every category), HyperOS pill
            // style; only shown once events exist.
            if (events.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CategoryChip(
                            label = "全部",
                            selected = selectedCategory == null,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onSelectedCategoryChange(null)
                            },
                        )
                        categories.forEach { category ->
                            CategoryChip(
                                label = category.name,
                                selected = selectedCategory == category.id,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    onSelectedCategoryChange(category.id)
                                },
                            )
                        }
                    }
                }
            }

            item(key = "emptyState") {
                AnimatedVisibility(visible = upcoming.isEmpty() && past.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = AppIcons.Months,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "还没有倒数日",
                                color = MiuixTheme.colorScheme.onSurface,
                                style = MiuixTheme.textStyles.subtitle,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "点击右下角 + 添加",
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                style = MiuixTheme.textStyles.body2,
                            )
                        }
                    }
                }
            }

            if (upcoming.isNotEmpty()) {
                item(key = "upcomingTitle") {
                    SmallTitle(
                        text = if (upcoming.any { DateUtils.usesElapsedAnniversary(it) })
                            stringResource(R.string.count_basis_active_events) else "即将到来",
                        modifier = Modifier.animateItem(),
                    )
                }
                items(upcoming, key = { it.id }) { event ->
                    EventCard(
                        event = event,
                        categoryName = categoryName(event.category),
                        onEdit = { requestEdit(event) },
                        onDelete = { requestDelete(event) },
                        onOpen = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onOpenEvent(event.id)
                        },
                        modifier = Modifier
                            .animateItem()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    )
                }
            }

            if (past.isNotEmpty()) {
                item(key = "pastTitle") { SmallTitle(text = "已经过去", modifier = Modifier.animateItem()) }
                items(past, key = { it.id }) { event ->
                    EventCard(
                        event = event,
                        categoryName = categoryName(event.category),
                        onEdit = { requestEdit(event) },
                        onDelete = { requestDelete(event) },
                        onOpen = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onOpenEvent(event.id)
                        },
                        modifier = Modifier
                            .animateItem()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    )
                }
            }
        }

        // FAB: lifted above the bottom NavigationBar via outer contentPadding.
        // In liquid-glass mode this becomes a primary-tinted glass circle —
        // or is hidden entirely (the + moves into the glass bottom bar).
        if (showFab) {
            GlassFab(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onAddClick()
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = 16.dp,
                        bottom = contentPadding.calculateBottomPadding() + 16.dp,
                    ),
            ) {
                Icon(
                    imageVector = AppIcons.Add,
                    contentDescription = "添加倒数日",
                    tint = Color.White,
                )
            }
        }
    }

    // Miuix-style delete confirmation (same pattern as the settings
    // clear-all dialog): cancel / delete side by side.
    deleteTarget?.let { target ->
        OverlayDialog(
            title = "删除倒数日",
            summary = "确定要删除「${target.title}」吗？此操作不可撤销。",
            show = showDeleteDialog,
            onDismissRequest = { showDeleteDialog = false },
            onDismissFinished = { if (!showDeleteDialog) deleteTarget = null },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                TextButton(
                    text = "取消",
                    onClick = { showDeleteDialog = false },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "删除",
                    onClick = {
                        if (showDeleteDialog) viewModel.deleteEvent(target.id)
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // Edit sheet: the add sheet in edit mode, prefilled with the target's
    // current values. Confirm writes back with updateEvent — a copy of the
    // fresh event so wallpaper / font customizations are preserved.
    editTarget?.let { target ->
        val session = editSheetSession
        key(session) {
            AddEventBottomSheet(
                show = showEditSheet,
                editEvent = target,
                onDismiss = { showEditSheet = false },
                onDismissFinished = {
                    if (!showEditSheet && editSheetSession == session) editTarget = null
                },
                onConfirm = { title, epochDay, note, repeatType,
                              lunarMonth, lunarDay, repeatWeekday, repeatMonthDay,
                              repeatYearMonth, timeHour, timeMinute, category, birthEpochDay ->
                    if (!showEditSheet) return@AddEventBottomSheet
                    val fresh = viewModel.events.value.firstOrNull { it.id == target.id } ?: target
                    viewModel.updateEvent(
                        fresh.copy(
                            title = title.trim(),
                            epochDay = epochDay,
                            note = note?.trim()?.ifBlank { null },
                            repeatType = repeatType.takeIf { it != 0 },
                            lunarMonth = lunarMonth,
                            lunarDay = lunarDay,
                            repeatWeekday = repeatWeekday,
                            repeatMonthDay = repeatMonthDay,
                            repeatYearMonth = repeatYearMonth,
                            timeHour = timeHour,
                            timeMinute = timeMinute,
                            category = category,
                            // Leaving the 生日 category drops the birth date so a
                            // re-used event doesn't keep computing an age.
                            birthEpochDay = if (category == CategoryStore.ID_BIRTHDAY) {
                                birthEpochDay
                            } else {
                                null
                            },
                        )
                    )
                    showEditSheet = false
                },
            )
        }
    }
}

@Composable
private fun EventCard(
    event: CountdownEvent,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    categoryName: String? = null,
) {
    val canShowElapsed = DateUtils.usesElapsedAnniversary(event)
    var showNextAnniversary by rememberSaveable(event.id) { mutableStateOf(false) }
    val elapsedBasis = canShowElapsed && !showNextAnniversary
    val effectiveDay = DateUtils.presentationEpochDay(event, elapsedBasis)
    val dayNum = kotlin.math.abs(effectiveDay - DateUtils.todayEpochDay())
    val isPast = elapsedBasis || DateUtils.isPastEvent(event)
    // Switching the right-hand count must not replace the anniversary's
    // original date on the left or shift its descriptive content.
    val displayedDate = if (event.category == CategoryStore.ID_ANNIVERSARY) event.epochDay else effectiveDay
    val targetDate = DateUtils.formatTargetDate(event, displayedDate)
    // Selected-calendar date only; the lunar reading already carries its calendar.
    val dateLine = if (DateUtils.isLunarCalendar(event)) {
        targetDate
    } else {
        "$targetDate ${DateUtils.weekdayLabel(displayedDate)}"
    }

    val view = LocalView.current
    var showMenu by remember { mutableStateOf(false) }
    // Same target, three presentations: days -> weeks/days -> months/days.
    var countdownUnit by remember(event.id) { mutableStateOf(CountdownUnit.DAYS) }
    val dayColor = if (isPast && !elapsedBasis)
        MiuixTheme.colorScheme.onSurface
    else
        MiuixTheme.colorScheme.primary
    val direction = stringResource(
        if (isPast) R.string.countdown_days_before else R.string.countdown_days_after,
    )

    Box(modifier = modifier) {
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            insideMargin = PaddingValues(16.dp),
            onClick = onOpen,
            onLongClick = {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                showMenu = true
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left describes the event; the right owns its countdown.
                Column(
                    modifier = Modifier.weight(1f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = event.title,
                            color = MiuixTheme.colorScheme.onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (categoryName != null) {
                            Spacer(Modifier.width(6.dp))
                            CategoryTag(name = categoryName)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = dateLine,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.body2,
                    )
                    // 生日: 周岁 + 生肖 (hidden when no birth date is stored).
                    DateUtils.birthdayLine(event)?.let { birthdayInfo ->
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = birthdayInfo,
                            color = MiuixTheme.colorScheme.primary,
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                    if (!event.note.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = event.note,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                }

                // One focal count: anniversary taps switch elapsed/next;
                // long-press preserves unit conversion without extra controls.
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        // Content-sized: the old 96dp floor (plus a reserved
                        // 52dp number slot) inflated every card and left the
                        // short left column floating in empty space.
                        .widthIn(max = 168.dp)
                        .padding(start = 12.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .combinedClickable(
                            enabled = canShowElapsed || dayNum != 0L,
                            onClickLabel = if (canShowElapsed) stringResource(
                                if (elapsedBasis) R.string.count_basis_show_next else R.string.count_basis_show_elapsed,
                            ) else null,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                if (canShowElapsed) showNextAnniversary = !showNextAnniversary
                                else countdownUnit = countdownUnit.next()
                            },
                            onLongClickLabel = if (canShowElapsed) stringResource(R.string.count_basis_change_unit) else null,
                            onLongClick = if (canShowElapsed) ({
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                countdownUnit = countdownUnit.next()
                            }) else null,
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    // Label, number and unit share one baseline inside a single
                    // line: the right block only needs the height of the big
                    // number, so the card no longer stretches past the left
                    // column and leave an empty gap beneath it.
                    Row(verticalAlignment = Alignment.Bottom) {
                        if (canShowElapsed) {
                            Text(
                                text = stringResource(if (elapsedBasis) R.string.count_basis_already else R.string.count_basis_next),
                                color = dayColor,
                                style = MiuixTheme.textStyles.footnote1,
                                maxLines = 1,
                                modifier = Modifier
                                    .alignByBaseline()
                                    .padding(end = 4.dp),
                            )
                        }
                        Text(
                            text = when {
                                dayNum == 0L && !elapsedBasis -> stringResource(R.string.countdown_today)
                                else -> DateUtils.formatCountSpan(LocalDate.ofEpochDay(effectiveDay), countdownUnit)
                            },
                            color = dayColor,
                            style = MiuixTheme.textStyles.title2,
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 14.sp,
                                maxFontSize = if (countdownUnit == CountdownUnit.DAYS && dayNum != 0L) 36.sp
                                    else 34.sp,
                            ),
                            maxLines = 1,
                            softWrap = false,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .alignByBaseline()
                                .weight(1f, fill = false),
                        )
                        val suffix = when {
                            dayNum == 0L && !elapsedBasis -> ""
                            elapsedBasis -> if (countdownUnit == CountdownUnit.DAYS) {
                                stringResource(R.string.count_basis_days)
                            } else ""
                            countdownUnit != CountdownUnit.DAYS -> stringResource(
                                if (isPast) R.string.countdown_before else R.string.countdown_after,
                            )
                            else -> direction
                        }
                        if (suffix.isNotEmpty()) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = suffix,
                                color = dayColor,
                                style = MiuixTheme.textStyles.footnote1,
                                maxLines = 1,
                                modifier = Modifier.alignByBaseline(),
                            )
                        }
                    }
                }
            }
        }

        // Long-press context menu, Miuix list popup anchored to this card.
        OverlayListPopup(
            show = showMenu,
            alignment = PopupPositionProvider.Align.BottomStart,
            onDismissRequest = { showMenu = false },
        ) {
            ListPopupColumn {
                MenuRow(
                    icon = AppIcons.Edit,
                    label = "编辑",
                    onClick = {
                        showMenu = false
                        onEdit()
                    },
                )
                MenuRow(
                    icon = AppIcons.Delete,
                    label = "删除",
                    onClick = {
                        showMenu = false
                        onDelete()
                    },
                )
            }
        }
    }
}

/** HyperOS-style filter pill for the category row. */
@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backgroundColor by animateColorAsState(
        if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceContainer,
        label = "categoryBackground",
    )
    val textColor by animateColorAsState(
        if (selected) Color.White else MiuixTheme.colorScheme.onSurface,
        label = "categoryText",
    )
    val weight by animateIntAsState(if (selected) 500 else 400, label = "categoryWeight")
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = textColor,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight(weight),
        )
    }
}

/** One row of the card long-press context menu. */
@Composable
private fun MenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = MiuixTheme.colorScheme.onSurface,
            style = MiuixTheme.textStyles.body1,
        )
    }
}
