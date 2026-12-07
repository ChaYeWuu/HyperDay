package com.chayewuu.hypermatter.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chayewuu.hypermatter.R
import com.chayewuu.hypermatter.data.CountdownEvent
import com.chayewuu.hypermatter.data.DateUtils
import com.chayewuu.hypermatter.data.EventStore
import com.chayewuu.hypermatter.data.SettingsStore
import com.chayewuu.hypermatter.ui.AppIcons
import com.chayewuu.hypermatter.ui.theme.MiuixAppTheme
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Which provider is being configured. */
enum class WidgetKind { CARD, MINIMAL }

/**
 * Shared implementation for the two widget configuration entry points.
 *
 * Two concrete activities are required because the launcher passes only
 * [AppWidgetManager.EXTRA_APPWIDGET_ID]: on first add the widget is not
 * registered yet, so its provider cannot be inferred from
 * [AppWidgetManager.getAppWidgetInfo]. Each provider XML points
 * `android:configure` at its own activity.
 *
 * Result contract: RESULT_OK + EXTRA_APPWIDGET_ID on confirm, RESULT_CANCELED
 * otherwise (which also cancels a first-time add).
 */
abstract class WidgetConfigActivityBase : ComponentActivity() {
    protected abstract val widgetKind: WidgetKind

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        enableEdgeToEdge()
        val activity = this
        val manager = AppWidgetManager.getInstance(this)
        val component = when (widgetKind) {
            WidgetKind.CARD -> ComponentName(this, CardWidget::class.java)
            WidgetKind.MINIMAL -> ComponentName(this, MinimalWidget::class.java)
        }
        val existing = manager.getAppWidgetIds(component).contains(appWidgetId)
        val rawBinding = WidgetPrefs.getInstanceBinding(this, appWidgetId)
        val initialEventId = when {
            rawBinding == null ->
                // Existing unbound card widgets keep the legacy global
                // default. A newly added widget starts in auto mode so it
                // does not silently inherit the old global setting.
                if (widgetKind == WidgetKind.CARD && existing) {
                    WidgetPrefs.getSingleEventId(this)
                } else {
                    null
                }
            rawBinding == WidgetPrefs.BINDING_AUTO -> null
            else -> rawBinding
        }
        setContent {
            val settings = remember { SettingsStore(applicationContext) }
            val colorMode by settings.colorMode.collectAsState()
            val monetColor by settings.monetColor.collectAsState()
            val monetPaletteStyle by settings.monetPaletteStyle.collectAsState()
            val monetSeedColor by settings.monetSeedColor.collectAsState()
            val eventStore = remember { EventStore(applicationContext) }
            val events by eventStore.events.collectAsState()
            MiuixAppTheme(
                colorMode = colorMode,
                monetColor = monetColor,
                monetPaletteStyle = monetPaletteStyle,
                monetSeedColor = monetSeedColor,
            ) {
                WidgetConfigScreen(
                    widgetKind = widgetKind,
                    events = events,
                    initialEventId = initialEventId,
                    initialCountMode = WidgetPrefs.getCountMode(activity, appWidgetId),
                    onCancel = {
                        activity.setResult(RESULT_CANCELED)
                        activity.finish()
                    },
                    onConfirm = { eventId, countMode ->
                        WidgetPrefs.setInstanceBinding(activity, appWidgetId, eventId)
                        WidgetPrefs.setCountMode(activity, appWidgetId, countMode)
                        when (widgetKind) {
                            WidgetKind.CARD -> updateCardWidget(activity, manager, appWidgetId)
                            WidgetKind.MINIMAL -> updateMinimalWidget(activity, manager, appWidgetId)
                        }
                        activity.setResult(
                            RESULT_OK,
                            Intent().putExtra(
                                AppWidgetManager.EXTRA_APPWIDGET_ID,
                                appWidgetId,
                            ),
                        )
                        activity.finish()
                    },
                )
            }
        }
    }
}

/** `android:configure` target for the 2x2 card widget. */
class CardWidgetConfigActivity : WidgetConfigActivityBase() {
    override val widgetKind = WidgetKind.CARD
}

/** `android:configure` target for the 2x1 minimal widget. */
class MinimalWidgetConfigActivity : WidgetConfigActivityBase() {
    override val widgetKind = WidgetKind.MINIMAL
}

@Composable
private fun WidgetConfigScreen(
    widgetKind: WidgetKind,
    events: List<CountdownEvent>,
    initialEventId: String?,
    initialCountMode: WidgetCountMode,
    onCancel: () -> Unit,
    onConfirm: (String?, WidgetCountMode) -> Unit,
) {
    // Same ordering as the widget feed: upcoming soonest first, then past
    // most-recent first.
    val ordered = remember(events) {
        val upcoming = events
            .filter { !DateUtils.isPastEvent(it) }
            .sortedBy { DateUtils.effectiveEpochDay(it) }
        val past = events
            .filter { DateUtils.isPastEvent(it) }
            .sortedByDescending { DateUtils.effectiveEpochDay(it) }
        upcoming + past
    }
    // A stored event id that no longer exists (or a legacy default pointing
    // at a deleted event) starts in auto mode. Saveable so an unconfirmed
    // selection survives a configuration change.
    var selectedId by rememberSaveable {
        mutableStateOf(initialEventId?.takeIf { id -> events.any { it.id == id } })
    }
    var selectedCountMode by rememberSaveable { mutableStateOf(initialCountMode) }
    LaunchedEffect(events) {
        if (selectedId != null && events.none { it.id == selectedId }) selectedId = null
    }

    Scaffold(
        containerColor = MiuixTheme.colorScheme.surface,
        topBar = {
            SmallTopAppBar(
                title = stringResource(R.string.widget_config_title),
                color = MiuixTheme.colorScheme.surface,
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(
                            imageVector = AppIcons.Back,
                            contentDescription = stringResource(R.string.widget_config_cancel),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                item {
                    Text(
                        text = stringResource(
                            if (widgetKind == WidgetKind.CARD) {
                                R.string.widget_config_hint_card
                            } else {
                                R.string.widget_config_hint_minimal
                            },
                        ),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
                item(key = "countMode") {
                    SmallTitle(text = stringResource(R.string.widget_count_mode_title))
                    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                        WidgetCountMode.entries.forEach { mode ->
                            val (title, summary) = when (mode) {
                                WidgetCountMode.FOLLOW_EVENT -> R.string.widget_count_follow to R.string.widget_count_follow_summary
                                WidgetCountMode.NEXT_OCCURRENCE -> R.string.widget_count_next to R.string.widget_count_next_summary
                                WidgetCountMode.ELAPSED -> R.string.widget_count_elapsed to R.string.widget_count_elapsed_summary
                            }
                            ConfigSelectRow(
                                title = stringResource(title),
                                summary = stringResource(summary),
                                selected = selectedCountMode == mode,
                                onClick = { selectedCountMode = mode },
                            )
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    SmallTitle(text = stringResource(R.string.widget_config_event_section))
                }
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        ConfigSelectRow(
                            title = stringResource(R.string.widget_config_auto),
                            summary = stringResource(R.string.widget_config_auto_summary),
                            selected = selectedId == null,
                            onClick = { selectedId = null },
                        )
                        ordered.forEach { event ->
                            ConfigSelectRow(
                                title = event.title,
                                summary = DateUtils.describe(event),
                                selected = selectedId == event.id,
                                onClick = { selectedId = event.id },
                            )
                        }
                        if (ordered.isEmpty()) {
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
                }
            }
            TextButton(
                text = stringResource(R.string.widget_config_confirm),
                onClick = { onConfirm(selectedId, selectedCountMode) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

/** One selectable row (auto or a concrete event). */
@Composable
private fun ConfigSelectRow(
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
        AnimatedVisibility(visible = selected) {
            Icon(
                imageVector = AppIcons.Ok,
                contentDescription = stringResource(R.string.widget_config_selected),
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}
