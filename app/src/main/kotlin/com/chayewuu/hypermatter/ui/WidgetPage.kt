package com.chayewuu.hypermatter.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.chayewuu.hypermatter.data.CountdownEvent
import com.chayewuu.hypermatter.data.DateUtils
import com.chayewuu.hypermatter.data.DeerTrackerStore
import com.chayewuu.hypermatter.R
import com.chayewuu.hypermatter.ui.AppIcons
import com.chayewuu.hypermatter.ui.glass.GlassCanvasRecorder
import com.chayewuu.hypermatter.ui.glass.LiquidGlassCard
import com.chayewuu.hypermatter.ui.glass.LocalGlassBackdrop
import com.chayewuu.hypermatter.ui.glass.rememberGlassBackdrop
import com.chayewuu.hypermatter.ui.theme.LocalEventViewModel
import com.chayewuu.hypermatter.widget.CardWidget
import com.chayewuu.hypermatter.widget.CardWidgetConfigActivity
import com.chayewuu.hypermatter.widget.DayDirection
import com.chayewuu.hypermatter.widget.MinimalWidget
import com.chayewuu.hypermatter.widget.MinimalWidgetConfigActivity
import com.chayewuu.hypermatter.widget.WidgetPrefs
import com.chayewuu.hypermatter.widget.WidgetCountMode
import com.chayewuu.hypermatter.widget.widgetCount
import com.chayewuu.hypermatter.widget.dayDirection
import com.chayewuu.hypermatter.widget.eventDateLine
import com.chayewuu.hypermatter.widget.listRowDateLine
import com.chayewuu.hypermatter.widget.todayLine
import java.time.LocalDate
import java.time.YearMonth
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Widget preview & binding page (设置 → 小部件).
 *
 *  - 小部件预览: live Compose re-drawings of all five home-screen widgets
 *    (卡片 2×2 / 列表 4×2 / 极简 2×1 plus the two 🦌🦌记录器 widgets) using the
 *    current data, so the user can see what each looks like before adding it.
 *  - 已添加的小部件: every installed card/minimal instance is listed with its
 *    current binding; tapping 配置 opens that instance's config activity, so
 *    each one is bound independently.
 *  - 旧版默认绑定: the legacy global card default, kept only for old card
 *    widgets that were never individually configured. Explicit per-instance
 *    auto never follows this value.
 */
@Composable
fun WidgetPage(
    onBack: () -> Unit,
) {
    val viewModel = LocalEventViewModel.current
    val events by viewModel.events.collectAsState()
    val context = LocalContext.current

    // Legacy global default (card-only). New per-instance bindings live in
    // the config activity and are unaffected by this state.
    var selectedId by remember { mutableStateOf(WidgetPrefs.getSingleEventId(context)) }
    LaunchedEffect(events) {
        if (selectedId != null && events.none { it.id == selectedId }) selectedId = null
    }

    // Installed widget instances. Recomputed when a config activity returns.
    val appWidgetManager = remember(context) { AppWidgetManager.getInstance(context) }
    var installedVersion by remember { mutableIntStateOf(0) }
    val configLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { installedVersion++ }
    val installedCards = remember(installedVersion) {
        appWidgetManager
            .getAppWidgetIds(ComponentName(context, CardWidget::class.java))
            .sorted()
    }
    val installedMinimals = remember(installedVersion) {
        appWidgetManager
            .getAppWidgetIds(ComponentName(context, MinimalWidget::class.java))
            .sorted()
    }

    // 🦌🦌记录器 widgets read DeerTrackerStore rather than countdown events.
    val deerRecords = remember { DeerTrackerStore.getRecords(context) }

    val upcoming = events
        .filter { !DateUtils.isPastEvent(it) }
        .sortedBy { DateUtils.effectiveEpochDay(it) }

    // Widget feed: upcoming soonest first, then past most-recent (matches
    // the list/minimal widget providers).
    val feed = upcoming + events
        .filter { DateUtils.isPastEvent(it) }
        .sortedByDescending { DateUtils.effectiveEpochDay(it) }

    val barBackdrop = rememberBlurBackdrop()
    val glassBackdrop = rememberGlassBackdrop()
    Scaffold(
        containerColor = MiuixTheme.colorScheme.surface,
        topBar = {
            BlurredBar(barBackdrop) {
                SmallTopAppBar(
                    title = "小部件",
                    color = if (barBackdrop != null)
                        Color.Transparent
                    else
                        MiuixTheme.colorScheme.surface,
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = AppIcons.Back,
                                contentDescription = "返回",
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    },
                )
            }
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (barBackdrop != null)
                        Modifier.layerBackdrop(barBackdrop)
                    else
                        Modifier
                ),
        ) {
            // Flat-canvas recorder for the glass cards: a sibling with no
            // glass inside it (glass surfaces must never be part of the
            // subtree recording their own sample — infinite render nesting).
            GlassCanvasRecorder(glassBackdrop)
            CompositionLocalProvider(LocalGlassBackdrop provides glassBackdrop) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .overScrollVertical()
                        .scrollEndHaptic(),
                    contentPadding = PaddingValues(
                        top = paddingValues.calculateTopPadding(),
                        bottom = paddingValues.calculateBottomPadding() + 24.dp,
                    ),
                ) {
                    item {
                        SmallTitle(text = "小部件预览")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                CardWidgetPreview(
                                    event = selectedEvent(events, selectedId),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        // Square card preview (no 距离 tag).
                                        .aspectRatio(1f),
                                )
                                PreviewCaption("卡片 2×2")
                            }
                            Spacer(Modifier.width(10.dp))
                            // Bottom-aligned so the minimal widget's bottom
                            // edge lines up with the card (home-screen style:
                            // card top-left, minimal bottom-right).
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                MinimalWidgetPreview(
                                    event = feed.firstOrNull(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        // Real 2x1 cell proportions (~164 x 85 dp).
                                        .aspectRatio(1.93f),
                                )
                                PreviewCaption("极简 2×1")
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(10.dp))
                        ListWidgetPreview(
                            events = feed.take(3),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                // Real 4x2 cell proportions (~350 x 186 dp).
                                .aspectRatio(1.88f),
                        )
                        PreviewCaption("列表 4×2")
                    }

                    // 🦌🦌记录器 widgets — mirrored from widget_deer_*.xml the
                    // same way (their data comes from DeerTrackerStore).
                    item {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                DeerCalendarWidgetPreview(
                                    records = deerRecords,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        // Real 2x2 cell proportions.
                                        .aspectRatio(0.925f),
                                )
                                PreviewCaption("🦌🦌记录器 2×2")
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                DeerStatusWidgetPreview(
                                    records = deerRecords,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        // Real 2x1 cell proportions.
                                        .aspectRatio(1.93f),
                                )
                                PreviewCaption("🦌🦌记录器 2×1")
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(12.dp))
                        SmallTitle(text = stringResource(R.string.widget_page_installed))
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                        ) {
                            if (installedCards.isEmpty() && installedMinimals.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.widget_page_no_installed),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    fontSize = 14.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                )
                            } else {
                                installedCards.forEach { appWidgetId ->
                                    val boundId = WidgetPrefs.resolveCardEventId(
                                        context, appWidgetId,
                                    )
                                    val boundTitle = events
                                        .firstOrNull { it.id == boundId }
                                        ?.title
                                    WidgetInstanceRow(
                                        title = stringResource(
                                            R.string.widget_page_card_instance,
                                            appWidgetId,
                                        ),
                                        summary = stringResource(
                                            R.string.widget_count_instance_summary,
                                            if (boundTitle != null) stringResource(R.string.widget_page_bound_event, boundTitle)
                                            else stringResource(R.string.widget_page_bound_auto),
                                            stringResource(countModeLabel(WidgetPrefs.getCountMode(context, appWidgetId))),
                                        ),
                                        onClick = {
                                            configLauncher.launch(
                                                Intent(
                                                    context,
                                                    CardWidgetConfigActivity::class.java,
                                                ).putExtra(
                                                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                    appWidgetId,
                                                ),
                                            )
                                        },
                                    )
                                }
                                installedMinimals.forEach { appWidgetId ->
                                    val boundId = WidgetPrefs.resolveMinimalEventId(
                                        context, appWidgetId,
                                    )
                                    val boundTitle = events
                                        .firstOrNull { it.id == boundId }
                                        ?.title
                                    WidgetInstanceRow(
                                        title = stringResource(
                                            R.string.widget_page_minimal_instance,
                                            appWidgetId,
                                        ),
                                        summary = stringResource(
                                            R.string.widget_count_instance_summary,
                                            if (boundTitle != null) stringResource(R.string.widget_page_bound_event, boundTitle)
                                            else stringResource(R.string.widget_page_bound_auto),
                                            stringResource(countModeLabel(WidgetPrefs.getCountMode(context, appWidgetId))),
                                        ),
                                        onClick = {
                                            configLauncher.launch(
                                                Intent(
                                                    context,
                                                    MinimalWidgetConfigActivity::class.java,
                                                ).putExtra(
                                                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                    appWidgetId,
                                                ),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.widget_page_installed_hint),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp, vertical = 8.dp),
                        )
                    }

                    item {
                        Spacer(Modifier.height(12.dp))
                        SmallTitle(text = stringResource(R.string.widget_page_legacy_title))
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                        ) {
                            // Auto row: nearest upcoming (or nearest past).
                            SelectRow(
                                title = stringResource(R.string.widget_config_auto),
                                summary = stringResource(
                                    R.string.widget_config_auto_summary,
                                ),
                                selected = selectedId == null,
                                onClick = {
                                    selectedId = null
                                    WidgetPrefs.setSingleEventId(context, null)
                                    CardWidget.push(context)
                                    installedVersion++
                                },
                            )
                            events.forEach { event ->
                                SelectRow(
                                    title = event.title,
                                    summary = DateUtils.describe(event),
                                    selected = selectedId == event.id,
                                    onClick = {
                                        selectedId = event.id
                                        WidgetPrefs.setSingleEventId(context, event.id)
                                        CardWidget.push(context)
                                        installedVersion++
                                    },
                                )
                            }
                            if (events.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.widget_config_no_events),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    fontSize = 14.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.widget_page_legacy_summary),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun countModeLabel(mode: WidgetCountMode): Int = when (mode) {
    WidgetCountMode.FOLLOW_EVENT -> R.string.widget_count_follow
    WidgetCountMode.NEXT_OCCURRENCE -> R.string.widget_count_next
    WidgetCountMode.ELAPSED -> R.string.widget_count_elapsed
}

/** The pinned event if it still exists, else the auto pick. */
private fun selectedEvent(
    events: List<CountdownEvent>,
    selectedId: String?,
): CountdownEvent? {
    return selectedId?.let { id -> events.firstOrNull { it.id == id } }
        ?: events.filter { !DateUtils.isPastEvent(it) }
            .minByOrNull { DateUtils.effectiveEpochDay(it) }
        ?: events.maxByOrNull { DateUtils.effectiveEpochDay(it) }
}

// ---------------------------------------------------------------------------
// Widget previews — Compose re-drawings of the RemoteViews layouts, styled
// with Miuix tokens (surfaceContainer card, primary numbers, secondary text).
// ---------------------------------------------------------------------------

/** Uniformly scales a fixed design-space drawing of a widget (dp/sp values
 *  copied 1:1 from the real RemoteViews layouts, sized to the real MIUI
 *  grid cell) to fit whatever size the preview box receives. Font scale is
 *  neutralized inside so a large system font setting can never squeeze or
 *  overlap the drawing — the preview always shows the exact real proportions. */
@Composable
private fun ScaledWidgetBox(
    designWidth: Dp,
    designHeight: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier) {
        val scale = minOf(maxWidth / designWidth, maxHeight / designHeight)
        val density = LocalDensity.current
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                }
                .size(designWidth, designHeight)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surfaceContainer),
        ) {
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 1f),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun PreviewCaption(text: String) {
    Text(
        text = text,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
    )
}

/** 距离/过去 tag pill shared by the list and minimal previews. The card
 *  preview no longer has a tag: its day number carries 天后/天前 instead. */
@Composable
private fun WidgetTagPill(
    event: CountdownEvent?,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 10.sp,
    horizontal: Dp = 6.dp,
    vertical: Dp = 2.dp,
) {
    Pill(
        text = if (event == null) "距离"
        else if (DateUtils.isPastEvent(event)) "过去" else "距离",
        modifier = modifier,
        fontSize = fontSize,
        horizontal = horizontal,
        vertical = vertical,
    )
}

/** The rounded 8dp tag pill itself (widget_tag_bg in the real layouts). */
@Composable
private fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 10.sp,
    horizontal: Dp = 6.dp,
    vertical: Dp = 2.dp,
) {
    Box(
        modifier = modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .padding(horizontal = horizontal, vertical = vertical),
    ) {
        Text(
            text = text,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = fontSize,
        )
    }
}

/** Big day number + direction used by the card preview. Mirrors the
 *  provider: N 天后 / N 天前, or 今天 when the target is today. */
@Composable
private fun CenteredDayNumber(
    event: CountdownEvent?,
    modifier: Modifier = Modifier,
) {
    if (event == null) {
        Text(
            text = "--",
            color = MiuixTheme.colorScheme.primary,
            fontSize = 42.sp,
            fontWeight = FontWeight.Bold,
            modifier = modifier,
        )
    } else {
        val count = widgetCount(event)
        val direction = dayDirection(count.difference)
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = if (direction == DayDirection.TODAY) {
                    stringResource(R.string.widget_today)
                } else {
                    count.days.toString()
                },
                color = MiuixTheme.colorScheme.primary,
                fontSize = 42.sp,
                fontWeight = FontWeight.Bold,
            )
            if (direction != DayDirection.TODAY) {
                Text(
                    text = stringResource(
                        if (direction == DayDirection.AFTER) {
                            R.string.widget_days_after
                        } else {
                            if (count.elapsed) R.string.widget_count_days_elapsed else R.string.widget_days_before
                        },
                    ),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun CardWidgetPreview(
    event: CountdownEvent?,
    modifier: Modifier = Modifier,
) {
    // Square 2x2 card preview mirroring widget_card.xml: no 距离 tag,
    // centered title/date/day-number, symmetric 16dp padding.
    ScaledWidgetBox(designWidth = 185.dp, designHeight = 185.dp, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            PreviewHeader(event)
            CenteredDayNumber(
                event = event,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
    }
}

/** "今日 · M月d日 周X" right-aligned label used by the minimal preview. */
@Composable
private fun TodayLabel() {
    Text(
        text = remember { todayLine() },
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        fontSize = 10.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Centered title + date line for the card preview. */
@Composable
private fun PreviewHeader(event: CountdownEvent?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = event?.title ?: stringResource(R.string.widget_empty_title),
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = if (event == null) {
                stringResource(R.string.widget_empty_hint)
            } else if (widgetCount(event).elapsed) {
                stringResource(R.string.widget_count_start_date, DateUtils.formatTargetDate(event, event.epochDay))
            } else {
                eventDateLine(event)
            },
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        )
    }
}

@Composable
private fun ListWidgetPreview(
    events: List<CountdownEvent>,
    modifier: Modifier = Modifier,
) {
    // Design space = the real 4x2 cell (~350 x 186 dp); mirrors
    // widget_list.xml / widget_list_row.xml 1:1 and scales as a whole.
    ScaledWidgetBox(designWidth = 350.dp, designHeight = 186.dp, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
        // Header: calendar glyph + today's date (matches the real widget).
        Row(
            modifier = Modifier.padding(bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.widget_calendar_icon),
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurfaceVariantSummary),
            )
            Text(
                text = remember { todayLine() },
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 5.dp),
            )
        }
        if (events.isEmpty()) {
            Text(
                text = "还没有倒数日",
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
        } else {
            // Mirrors widget_list_row.xml: HyperOS list style — tag + title
            // on the first line, zero-padded date below, "N 天" right-aligned
            // at the row edge (no fixed columns in the middle).
            Column {
                events.forEach { event ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                WidgetTagPill(event)
                                Text(
                                    text = event.title,
                                    color = MiuixTheme.colorScheme.onSurface,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 6.dp),
                                )
                            }
                            Text(
                                text = listRowDateLine(event),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp),
                        ) {
                            Text(
                                text = DateUtils.dayNumber(event).toString(),
                                color = MiuixTheme.colorScheme.primary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "天",
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(start = 2.dp),
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun MinimalWidgetPreview(
    event: CountdownEvent?,
    modifier: Modifier = Modifier,
) {
    // Design space = the real 2x1 cell (~164 x 85 dp); mirrors
    // widget_minimal.xml 1:1 and scales as a whole.
    ScaledWidgetBox(designWidth = 164.dp, designHeight = 85.dp, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            // Mirrors the per-event default used by the real minimal widget.
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (event != null && widgetCount(event).elapsed) {
                    Pill(text = stringResource(R.string.widget_count_elapsed_tag))
                } else WidgetTagPill(event)
                Spacer(Modifier.weight(1f))
                TodayLabel()
            }
            // Mirrors widget_minimal.xml: the bottom row fills the remaining
            // space with its contents vertically centered; 18sp title,
            // 24sp day number, 11sp unit.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = event?.title ?: "还没有倒数日",
                    color = MiuixTheme.colorScheme.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                Text(
                    text = event?.let { widgetCount(it).days.toString() } ?: "--",
                    color = MiuixTheme.colorScheme.primary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "天",
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 3.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 🦌🦌记录器 widget previews — mirrors of widget_deer_status.xml (2×1) and
// widget_deer_calendar.xml (2×2), fed by the live DeerTrackerStore records.
// ---------------------------------------------------------------------------

@Composable
private fun DeerStatusWidgetPreview(
    records: Map<Long, Int>,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val quit = DeerTrackerStore.daysQuit(records, today)
    val todayHit = records[today.toEpochDay()] == DeerTrackerStore.STATUS_HIT
    // Design space = the real 2x1 cell (~164 x 85 dp).
    ScaledWidgetBox(designWidth = 164.dp, designHeight = 85.dp, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            // Top row: 已戒 pill (left) + today's state (right).
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(text = "已戒")
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (todayHit) "今日已记录" else "今日未记录",
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // Bottom row: 24sp days-quit number + 天 (left), 最长 N 天 (right).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = quit?.toString() ?: "--",
                    color = MiuixTheme.colorScheme.primary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (quit != null) {
                    Text(
                        text = "天",
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 3.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (quit == null) "还没有记录"
                    else "最长 ${DeerTrackerStore.bestQuit(records, today)} 天",
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DeerCalendarWidgetPreview(
    records: Map<Long, Int>,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val month = remember(today) { YearMonth.from(today) }
    val quit = DeerTrackerStore.daysQuit(records, today)
    // Monday-first grid, blanks before the 1st, one row per week (max 6) —
    // exactly what the provider renders.
    val leading = month.atDay(1).dayOfWeek.value - 1
    val daysInMonth = month.lengthOfMonth()
    val weeks = ((leading + daysInMonth + 6) / 7).coerceAtMost(6)
    val todayEpochDay = today.toEpochDay()
    // Design space = the real 2x2 cell (~185 x 200 dp).
    ScaledWidgetBox(designWidth = 185.dp, designHeight = 200.dp, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Text(
                text = buildString {
                    append(if (quit == null) "还没有记录" else "已戒 $quit 天")
                    append(" · 本月破戒 ${DeerTrackerStore.monthHits(records, month)} 次")
                },
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // 一二三四五六日 header (8sp), one equal-width column per cell.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                    Text(
                        text = label,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        fontSize = 8.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 1.dp),
                    )
                }
            }
            // Weighted rows, mirroring widget_deer_calendar.xml: the visible
            // weeks split the leftover height, so the grid fills the cell
            // (a 5-week month gets taller cells instead of a bottom gap).
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 3.dp),
            ) {
                for (week in 0 until weeks) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        for (slot in 0 until 7) {
                            val day = week * 7 + slot - leading + 1
                            val inMonth = day in 1..daysInMonth
                            val epochDay = if (inMonth) month.atDay(day).toEpochDay() else null
                            val hit = epochDay != null &&
                                records[epochDay] == DeerTrackerStore.STATUS_HIT
                            val isToday = epochDay == todayEpochDay
                            val background = when {
                                epochDay == null -> Color.Transparent
                                hit -> MiuixTheme.colorScheme.primary
                                isToday -> MiuixTheme.colorScheme.primary.copy(alpha = 0.20f)
                                else -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.07f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(1.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                                    .background(background),
                                contentAlignment = Alignment.Center,
                            ) {
                                // Every cell carries its small day number; a
                                // 破戒 day adds the 🦌 above the date.
                                if (!inMonth) return@Box
                                Text(
                                    text = if (hit) "🦌\n$day" else day.toString(),
                                    color = when {
                                        hit -> Color.White
                                        isToday -> MiuixTheme.colorScheme.primary
                                        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                                    },
                                    fontSize = if (hit) 7.sp else 8.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One installed widget instance row: current binding + 配置 action. */
@Composable
private fun WidgetInstanceRow(
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = summary,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            text = stringResource(R.string.widget_page_configure),
            color = MiuixTheme.colorScheme.primary,
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

/** One selectable event row (auto row or a pinned event). */
@Composable
private fun SelectRow(
    title: String,
    summary: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = summary,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        androidx.compose.animation.AnimatedVisibility(visible = selected) {
            Icon(
                imageVector = AppIcons.Ok,
                contentDescription = "已选择",
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}
