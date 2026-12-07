package com.chayewuu.hypermatter.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.chayewuu.hypermatter.data.CategoryStore
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt
import com.chayewuu.hypermatter.MainActivity
import com.chayewuu.hypermatter.R
import com.chayewuu.hypermatter.data.CountdownEvent
import com.chayewuu.hypermatter.data.DateUtils
import com.chayewuu.hypermatter.data.EventStore

/**
 * HyperDay home-screen widgets.
 *
 * Miuix has no AppWidget component (widgets render via RemoteViews/XML, not
 * Compose), so these layouts are hand-drawn in the Miuix/HyperOS design
 * language: rounded white/#242424 cards, Miuix light/dark palette via
 * values / values-night color resources, primary-blue accents.
 *
 * Three styles:
 *  - [CardWidget]   2x2  — one event, bound per appWidgetId by the config
 *                          activity (or auto). The big day number carries
 *                          the direction (N 天后 / N 天前, or 今天), so the
 *                          old 距离/过去 tag is gone.
 *  - [ListWidget]   4x2  — nearest 4 events (upcoming first, then past),
 *                          one row each with its own 距离/过去 tag
 *  - [MinimalWidget] 2x1 — one event, bound per appWidgetId (or auto),
 *                          with 距离/过去 tag + day number + title on one line
 *
 * Binding model:
 *  - Card and Minimal store a per-instance binding keyed by appWidgetId.
 *    The value is either an event id or an explicit AUTO sentinel.
 *  - Old card instances that were never configured keep reading the legacy
 *    global `single_event_id` for backward compatibility. Old minimal
 *    instances are auto (the global key was card-only).
 *  - Once an instance has a per-instance value — including explicit auto —
 *    later changes to the legacy global never affect it.
 *  - [ListWidget] stays a multi-event feed and has no per-instance binding.
 *
 * Data refresh triggers:
 *  - EventStore writes (see [updateAllWidgets])
 *  - System periodic update (30 min) and DATE_CHANGED / TIMEZONE_CHANGED
 *  - Manual onUpdate from the launcher
 */

/**
 * Nearest events regardless of direction: upcoming soonest first, then past
 * most-recent first. Used by the list widget (rows carry 距离/过去 tags).
 */
private fun feedEvents(context: Context): List<CountdownEvent> {
    val all = EventStore(context).events.value
    val upcoming = all
        .filter { !DateUtils.isPastEvent(it) }
        .sortedBy { DateUtils.effectiveEpochDay(it) }
    val past = all
        .filter { DateUtils.isPastEvent(it) }
        .sortedByDescending { DateUtils.effectiveEpochDay(it) }
    return upcoming + past
}

/** Auto pick: nearest upcoming event, else the most recent past event. */
private fun autoEvent(context: Context): CountdownEvent? {
    val all = EventStore(context).events.value
    return all
        .filter { !DateUtils.isPastEvent(it) }
        .minByOrNull { DateUtils.effectiveEpochDay(it) }
        ?: all.maxByOrNull { DateUtils.effectiveEpochDay(it) }
}

/**
 * Resolve a binding to an event. A null [eventId] means auto; a bound event
 * that has since been deleted also falls back to auto so the widget never
 * goes blank because of stale storage.
 */
internal fun eventForBinding(context: Context, eventId: String?): CountdownEvent? {
    if (eventId == null) return autoEvent(context)
    return EventStore(context).events.value.firstOrNull { it.id == eventId }
        ?: autoEvent(context)
}

/**
 * Per-instance widget configuration.
 *
 * Kept separate from EventStore/SettingsStore because the widget provider
 * (a plain BroadcastReceiver) reads it synchronously.
 */
object WidgetPrefs {
    private const val PREFS = "hypermatter_widgets"
    private const val KEY_SINGLE_EVENT = "single_event_id"
    private const val KEY_INSTANCE_PREFIX = "widget_event_"
    private const val KEY_COUNT_MODE_PREFIX = "widget_count_mode_"

    /** Explicit "auto" marker: distinct from "never configured". */
    internal const val BINDING_AUTO = "__auto__"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Legacy global default (card-only). Kept for old unbound instances. */
    fun getSingleEventId(context: Context): String? =
        prefs(context).getString(KEY_SINGLE_EVENT, null)

    fun setSingleEventId(context: Context, eventId: String?) {
        prefs(context).edit().putString(KEY_SINGLE_EVENT, eventId).apply()
    }

    /** Raw per-instance value; null = never configured, [BINDING_AUTO] = auto. */
    fun getInstanceBinding(context: Context, appWidgetId: Int): String? =
        prefs(context).getString(KEY_INSTANCE_PREFIX + appWidgetId, null)

    /** Null [eventId] stores the explicit AUTO marker (not "unbound"). */
    fun setInstanceBinding(context: Context, appWidgetId: Int, eventId: String?) {
        prefs(context).edit()
            .putString(KEY_INSTANCE_PREFIX + appWidgetId, eventId ?: BINDING_AUTO)
            .apply()
    }

    /** Remove an instance binding when its widget is deleted. */
    fun clearInstanceBinding(context: Context, appWidgetId: Int) {
        prefs(context).edit()
            .remove(KEY_INSTANCE_PREFIX + appWidgetId)
            .remove(KEY_COUNT_MODE_PREFIX + appWidgetId)
            .apply()
    }

    fun getCountMode(context: Context, appWidgetId: Int): WidgetCountMode =
        WidgetCountMode.entries.firstOrNull {
            it.storageKey == prefs(context).getString(KEY_COUNT_MODE_PREFIX + appWidgetId, null)
        } ?: WidgetCountMode.FOLLOW_EVENT

    fun setCountMode(context: Context, appWidgetId: Int, mode: WidgetCountMode) {
        prefs(context).edit().putString(KEY_COUNT_MODE_PREFIX + appWidgetId, mode.storageKey).apply()
    }

    /** Card: unbound instances fall back to the legacy global id. */
    fun resolveCardEventId(context: Context, appWidgetId: Int): String? =
        resolveCardBinding(getInstanceBinding(context, appWidgetId), getSingleEventId(context))

    /** Minimal: never inherits the legacy card-only global id. */
    fun resolveMinimalEventId(context: Context, appWidgetId: Int): String? =
        resolveMinimalBinding(getInstanceBinding(context, appWidgetId))

    internal fun resolveCardBinding(
        instanceValue: String?,
        legacyGlobalId: String?,
    ): String? = when (instanceValue) {
        null -> legacyGlobalId
        BINDING_AUTO -> null
        else -> instanceValue
    }

    internal fun resolveMinimalBinding(instanceValue: String?): String? =
        when (instanceValue) {
            null, BINDING_AUTO -> null
            else -> instanceValue
        }
}

/** Stored independently from the chosen event, including for auto-bound widgets. */
enum class WidgetCountMode(val storageKey: String) {
    FOLLOW_EVENT("event_default"), NEXT_OCCURRENCE("next"), ELAPSED("elapsed");
}

internal data class WidgetCount(
    val days: Long,
    val elapsed: Boolean,
    val difference: Long,
)

internal fun widgetCount(
    event: CountdownEvent,
    mode: WidgetCountMode = WidgetCountMode.FOLLOW_EVENT,
    now: LocalDate = LocalDate.now(),
): WidgetCount {
    val elapsed = when (mode) {
        WidgetCountMode.FOLLOW_EVENT -> event.category == CategoryStore.ID_ANNIVERSARY &&
            event.epochDay <= now.toEpochDay()
        WidgetCountMode.NEXT_OCCURRENCE -> false
        WidgetCountMode.ELAPSED -> true
    }
    // Future starts are not accumulated elapsed time yet: show remaining days
    // to the real anchor, never a negative "已过" or an earlier recurrence.
    val futureAnniversaryStart = event.category == CategoryStore.ID_ANNIVERSARY &&
        event.epochDay > now.toEpochDay()
    val target = if (elapsed || futureAnniversaryStart) event.epochDay
        else DateUtils.effectiveDate(event, now).toEpochDay()
    val difference = target - now.toEpochDay()
    return WidgetCount(abs(difference), elapsed && difference <= 0L, difference)
}

/** Direction of the day count shown by the card widget. */
internal enum class DayDirection { AFTER, BEFORE, TODAY }

internal fun dayDirection(dayDiff: Long): DayDirection = when {
    dayDiff > 0L -> DayDirection.AFTER
    dayDiff < 0L -> DayDirection.BEFORE
    else -> DayDirection.TODAY
}

/** Date line under the title: repeat rule for recurring, otherwise date + weekday. */
internal fun eventDateLine(event: CountdownEvent): String {
    val repeat = DateUtils.repeatLabel(event)
    if (repeat.isNotBlank()) return repeat
    val day = DateUtils.effectiveEpochDay(event)
    return "${DateUtils.formatEventDate(event, day)} ${DateUtils.weekdayLabel(day)}"
}

/**
 * Zero-padded uniform date for list widget rows: "2026年01月05日 周六".
 * Every row renders the same width (weekday is always two CJK chars), so
 * the rows column-align on the secondary line under the title.
 */
internal fun listRowDateLine(event: CountdownEvent): String {
    val date = java.time.LocalDate.ofEpochDay(DateUtils.effectiveEpochDay(event))
    return "${date.year}年${date.monthValue.toString().padStart(2, '0')}月" +
        "${date.dayOfMonth.toString().padStart(2, '0')}日 ${DateUtils.weekdayLabel(date.toEpochDay())}"
}

/** "今日 · M月d日 周X" line shown next to the tag pill on minimal/list widgets. */
internal fun todayLine(): String {
    val today = java.time.LocalDate.now()
    return "今日 · ${today.monthValue}月${today.dayOfMonth}日 ${DateUtils.weekdayLabel(today.toEpochDay())}"
}

/** Open the event detail page (deep link into MainActivity). */
private fun openEvent(context: Context, eventId: String): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        putExtra(MainActivity.EXTRA_EVENT_ID, eventId)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return PendingIntent.getActivity(
        context,
        eventId.hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/** Open the app home. */
private fun openApp(context: Context, requestCode: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java)
    return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

/**
 * Only DATE_CHANGED / TIMEZONE_CHANGED are handled manually (the day rolled
 * over). Everything else — APPWIDGET_UPDATE, APPWIDGET_DELETED, options
 * changes, etc. — goes to the AppWidgetProvider super implementation so
 * onUpdate/onDeleted/onAppWidgetOptionsChanged actually fire.
 */
private fun isManualRefreshAction(intent: Intent): Boolean =
    intent.action == Intent.ACTION_DATE_CHANGED ||
        intent.action == Intent.ACTION_TIMEZONE_CHANGED

// ---------------------------------------------------------------------------
// Card widget (2x2) — one event, centered, no 距离 tag
// ---------------------------------------------------------------------------

class CardWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { updateCardWidget(context, appWidgetManager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (isManualRefreshAction(intent)) push(context) else super.onReceive(context, intent)
    }

    /** The launcher resized the widget — re-render the content. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?,
    ) {
        updateCardWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.clearInstanceBinding(context, it) }
        super.onDeleted(context, appWidgetIds)
    }

    companion object {
        fun push(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CardWidget::class.java))
            ids.forEach { updateCardWidget(context, manager, it) }
        }
    }
}

internal fun updateCardWidget(
    context: Context,
    manager: AppWidgetManager,
    appWidgetId: Int,
) {
    val event = eventForBinding(context, WidgetPrefs.resolveCardEventId(context, appWidgetId))
    val views = RemoteViews(context.packageName, R.layout.widget_card)
    if (event == null) {
        views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_empty_title))
        views.setTextViewText(R.id.widget_date, context.getString(R.string.widget_empty_hint))
        views.setTextViewText(R.id.widget_days, "--")
        views.setTextViewText(R.id.widget_days_unit, "")
        views.setOnClickPendingIntent(R.id.widget_root, openApp(context, 1000 + appWidgetId))
    } else {
        val count = widgetCount(event, WidgetPrefs.getCountMode(context, appWidgetId))
        views.setTextViewText(R.id.widget_title, event.title)
        views.setTextViewText(
            R.id.widget_date,
            if (count.elapsed) context.getString(
                R.string.widget_count_start_date,
                DateUtils.formatTargetDate(event, event.epochDay),
            ) else eventDateLine(event),
        )
        when (dayDirection(count.difference)) {
            DayDirection.TODAY -> {
                views.setTextViewText(R.id.widget_days, context.getString(R.string.widget_today))
                views.setTextViewText(R.id.widget_days_unit, "")
            }
            DayDirection.AFTER -> {
                views.setTextViewText(
                    R.id.widget_days,
                    count.days.toString(),
                )
                views.setTextViewText(
                    R.id.widget_days_unit,
                    context.getString(R.string.widget_days_after),
                )
            }
            DayDirection.BEFORE -> {
                views.setTextViewText(
                    R.id.widget_days,
                    count.days.toString(),
                )
                views.setTextViewText(
                    R.id.widget_days_unit,
                    context.getString(
                        if (count.elapsed) R.string.widget_count_days_elapsed else R.string.widget_days_before,
                    ),
                )
            }
        }
        views.setOnClickPendingIntent(R.id.widget_root, openEvent(context, event.id))
    }
    manager.updateAppWidget(appWidgetId, squareCardViews(context, manager.getAppWidgetOptions(appWidgetId), views))
}

/** Insets in host-content dp, not guessed launcher grid dimensions. */
internal data class SquareCardInsets(val horizontal: Float, val vertical: Float, val side: Float)

internal fun squareCardInsets(width: Float, height: Float): SquareCardInsets {
    val w = width.takeIf { it.isFinite() && it > 0f } ?: 0f
    val h = height.takeIf { it.isFinite() && it > 0f } ?: 0f
    val side = minOf(w, h)
    return SquareCardInsets((w - side) / 2f, (h - side) / 2f, side)
}

private fun squareCardViews(context: Context, options: Bundle, base: RemoteViews): RemoteViews {
    fun atSize(width: Float, height: Float): RemoteViews {
        val insets = squareCardInsets(width, height)
        val density = context.resources.displayMetrics.density
        val views = base.clone()
        val horizontal = (insets.horizontal * density).roundToInt()
        val vertical = (insets.vertical * density).roundToInt()
        views.setViewPadding(R.id.widget_root, horizontal, vertical, horizontal, vertical)
        if (insets.side in 1f..149f) {
            val padding = (8f * density).roundToInt()
            views.setViewPadding(R.id.widget_card_box, padding, padding, padding, padding)
            views.setTextViewTextSize(R.id.widget_title, android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
            views.setTextViewTextSize(R.id.widget_days, android.util.TypedValue.COMPLEX_UNIT_SP, 32f)
            views.setTextViewTextSize(R.id.widget_date, android.util.TypedValue.COMPLEX_UNIT_SP, 10f)
        }
        return views
    }
    if (Build.VERSION.SDK_INT >= 31) {
        @Suppress("DEPRECATION")
        val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            ?.filter { it.width.isFinite() && it.height.isFinite() && it.width > 0f && it.height > 0f }
            ?.distinct()
        if (!sizes.isNullOrEmpty()) {
            // System responsive RemoteViews choose an exact host size at runtime.
            return RemoteViews(sizes.take(16).associateWith { atSize(it.width, it.height) })
        }
    }
    val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).toFloat()
    val maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH).toFloat()
    val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT).toFloat()
    val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).toFloat()
    if (minWidth > 0f && maxWidth > 0f && minHeight > 0f && maxHeight > 0f) {
        return RemoteViews(atSize(maxWidth, minHeight), atSize(minWidth, maxHeight))
    }
    // Some launchers omit the ranges until their first options-changed event.
    return if (minWidth > 0f && minHeight > 0f) atSize(minWidth, minHeight) else base
}

// ---------------------------------------------------------------------------
// List widget (4x2) — multi-event feed, no per-instance binding
// ---------------------------------------------------------------------------

class ListWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { updateListWidget(context, appWidgetManager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (isManualRefreshAction(intent)) push(context) else super.onReceive(context, intent)
    }

    /** The launcher resized the widget — re-render the content. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?,
    ) {
        updateListWidget(context, appWidgetManager, appWidgetId)
    }

    companion object {
        fun push(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ListWidget::class.java))
            ids.forEach { updateListWidget(context, manager, it) }
        }
    }
}

private fun updateListWidget(
    context: Context,
    manager: AppWidgetManager,
    appWidgetId: Int,
) {
    // Row-count adaptivity: the compacted two-line rows (3 × ~37dp +
    // header + paddings ≈ 164dp) fit the smallest documented MIUI 4x2
    // drawable area (~172dp), but launchers report even shorter cells in
    // some grid configurations — in that case two rows guarantee no
    // clipping. This is a coarse decision (2 vs 3), so the known
    // inaccuracy of the reported options heights doesn't matter.
    val minHeightDp = runCatching {
        manager.getAppWidgetOptions(appWidgetId)
            .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    }.getOrDefault(0)
    val rowCount = if (minHeightDp in 1 until 168) 2 else 3
    val events = feedEvents(context).take(rowCount)
    val views = RemoteViews(context.packageName, R.layout.widget_list)
    views.setTextViewText(R.id.widget_header_date, todayLine())
    views.removeAllViews(R.id.widget_rows)
    if (events.isEmpty()) {
        val row = RemoteViews(context.packageName, R.layout.widget_list_row)
        row.setTextViewText(R.id.widget_row_tag, "")
        row.setTextViewText(R.id.widget_row_title, context.getString(R.string.widget_empty_title))
        row.setTextViewText(R.id.widget_row_date, "")
        row.setTextViewText(R.id.widget_row_days, "--")
        row.setTextViewText(R.id.widget_row_days_unit, "")
        row.setOnClickPendingIntent(R.id.widget_row_root, openApp(context, appWidgetId))
        views.addView(R.id.widget_rows, row)
    } else {
        events.forEach { event ->
            val row = RemoteViews(context.packageName, R.layout.widget_list_row)
            row.setTextViewText(
                R.id.widget_row_tag,
                if (DateUtils.isPastEvent(event)) "过去" else "距离",
            )
            row.setTextViewText(R.id.widget_row_title, event.title)
            row.setTextViewText(R.id.widget_row_date, listRowDateLine(event))
            row.setTextViewText(R.id.widget_row_days, DateUtils.dayNumber(event).toString())
            row.setTextViewText(R.id.widget_row_days_unit, "天")
            row.setOnClickPendingIntent(R.id.widget_row_root, openEvent(context, event.id))
            views.addView(R.id.widget_rows, row)
        }
    }
    // Header area (outside rows) opens the app home.
    views.setOnClickPendingIntent(R.id.widget_root, openApp(context, 2000 + appWidgetId))
    manager.updateAppWidget(appWidgetId, views)
}

// ---------------------------------------------------------------------------
// Minimal widget (2x1) — one event, per-instance binding
// ---------------------------------------------------------------------------

class MinimalWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { updateMinimalWidget(context, appWidgetManager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (isManualRefreshAction(intent)) push(context) else super.onReceive(context, intent)
    }

    /** The launcher resized the widget — re-render the content. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?,
    ) {
        updateMinimalWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetPrefs.clearInstanceBinding(context, it) }
        super.onDeleted(context, appWidgetIds)
    }

    companion object {
        fun push(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MinimalWidget::class.java))
            ids.forEach { updateMinimalWidget(context, manager, it) }
        }
    }
}

internal fun updateMinimalWidget(
    context: Context,
    manager: AppWidgetManager,
    appWidgetId: Int,
) {
    val event = eventForBinding(
        context,
        WidgetPrefs.resolveMinimalEventId(context, appWidgetId),
    )
    val views = RemoteViews(context.packageName, R.layout.widget_minimal)
    views.setTextViewText(R.id.widget_today, todayLine())
    if (event == null) {
        views.setTextViewText(R.id.widget_tag, "")
        views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_empty_title))
        views.setTextViewText(R.id.widget_days, "--")
        views.setTextViewText(R.id.widget_days_unit, "")
        views.setOnClickPendingIntent(R.id.widget_root, openApp(context, 3000 + appWidgetId))
    } else {
        val count = widgetCount(event, WidgetPrefs.getCountMode(context, appWidgetId))
        views.setTextViewText(
            R.id.widget_tag,
            if (count.elapsed) context.getString(R.string.widget_count_elapsed_tag)
            else if (count.difference < 0) "过去" else "距离",
        )
        views.setTextViewText(R.id.widget_title, event.title)
        views.setTextViewText(R.id.widget_days, count.days.toString())
        views.setTextViewText(R.id.widget_days_unit, "天")
        views.setOnClickPendingIntent(R.id.widget_root, openEvent(context, event.id))
    }
    manager.updateAppWidget(appWidgetId, views)
}

/**
 * Refresh every HyperDay widget. Called by EventStore after each write so the
 * home screen stays in sync with in-app changes.
 */
fun updateAllWidgets(context: Context) {
    CardWidget.push(context)
    ListWidget.push(context)
    MinimalWidget.push(context)
    // 🦌🦌记录器 widgets read DeerTrackerStore, not EventStore, but refreshing
    // them here too keeps "one call refreshes everything" true for the caller.
    pushDeerWidgets(context)
}
