package com.chayewuu.hypermatter

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.RoundedCorner
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chayewuu.hypermatter.data.CalendarSyncManager
import com.chayewuu.hypermatter.data.CategoryStore
import com.chayewuu.hypermatter.data.EventStore
import com.chayewuu.hypermatter.data.EventViewModel
import com.chayewuu.hypermatter.data.NoticeFetcher
import com.chayewuu.hypermatter.data.ReminderStore
import com.chayewuu.hypermatter.data.SettingsStore
import com.chayewuu.hypermatter.reminder.ReminderScheduler
import com.chayewuu.hypermatter.ui.AboutPage
import com.chayewuu.hypermatter.ui.AddEventBottomSheet
import com.chayewuu.hypermatter.ui.BlurredBar
import com.chayewuu.hypermatter.ui.CalendarImportPage
import com.chayewuu.hypermatter.ui.CalendarSyncPage
import com.chayewuu.hypermatter.ui.CategoryPage
import com.chayewuu.hypermatter.ui.DeerTrackerPage
import com.chayewuu.hypermatter.ui.EventDetailPage
import com.chayewuu.hypermatter.ui.HomePage
import com.chayewuu.hypermatter.ui.IslandPage
import com.chayewuu.hypermatter.ui.LiveUpdatesPage
import com.chayewuu.hypermatter.ui.ReminderPage
import com.chayewuu.hypermatter.ui.SettingsPage
import com.chayewuu.hypermatter.ui.ThemePage
import com.chayewuu.hypermatter.ui.ToolsPage
import com.chayewuu.hypermatter.ui.UpdateAutoCheckHost
import com.chayewuu.hypermatter.ui.UpdatePage
import com.chayewuu.hypermatter.ui.UpdateSettingsPage
import com.chayewuu.hypermatter.ui.WidgetPage
import com.chayewuu.hypermatter.ui.prewarmWallpaperThumbs
import com.chayewuu.hypermatter.ui.rememberBlurBackdrop
import com.chayewuu.hypermatter.ui.glass.GlassCanvasRecorder
import com.chayewuu.hypermatter.ui.glass.LocalGlassBackdrop
import com.chayewuu.hypermatter.ui.glass.LocalGlassEnabled
import com.chayewuu.hypermatter.ui.glass.rememberGlassBackdrop
import com.chayewuu.hypermatter.ui.theme.LocalCategoryStore
import com.chayewuu.hypermatter.ui.theme.LocalEventViewModel
import com.chayewuu.hypermatter.ui.theme.LocalReminderStore
import com.chayewuu.hypermatter.ui.theme.LocalSettingsStore
import com.chayewuu.hypermatter.ui.theme.MiuixAppTheme
import com.kyant.backdrop.isRenderEffectSupported
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import com.chayewuu.hypermatter.ui.AppIcons
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MainActivity : ComponentActivity() {

    /** Event deep-link target set by the home-screen widgets. */
    private val pendingEventId = mutableStateOf<String?>(null)

    /** 🦌🦌记录器 widget deep link: open the recorder page. */
    private val pendingDeerTracker = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(0, 0),
            navigationBarStyle = SystemBarStyle.auto(0, 0),
        )
        pendingEventId.value = intent?.getStringExtra(EXTRA_EVENT_ID)
        pendingDeerTracker.value = intent?.getBooleanExtra(EXTRA_OPEN_DEER_TRACKER, false) == true

        val eventStore = EventStore(this)
        val settingsStore = SettingsStore(this)
        val categoryStore = CategoryStore(this)
        val reminderStore = ReminderStore(this)
        val eventViewModel = EventViewModel(eventStore)

        setContent {
            val colorMode by settingsStore.colorMode.collectAsState()
            val colorModeValue = colorMode
            val monetColor by settingsStore.monetColor.collectAsState()
            val monetColorValue = monetColor
            val monetPaletteStyle by settingsStore.monetPaletteStyle.collectAsState()
            val monetPaletteStyleValue = monetPaletteStyle
            val monetSeedColor by settingsStore.monetSeedColor.collectAsState()
            val monetSeedColorValue = monetSeedColor

            // Status / navigation bar icons must follow the APP theme (the
            // colorMode setting), not the system theme: auto() in onCreate
            // follows the system dark mode, so a forced light app theme on
            // a dark system would get invisible light icons. Re-apply
            // edge-to-edge with the matching style whenever the app theme
            // flips.
            val appDark = when (colorMode) {
                2 -> true
                1 -> false
                else -> isSystemInDarkTheme()
            }
            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = if (appDark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0),
                    navigationBarStyle = if (appDark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0),
                )
            }

            MiuixAppTheme(
                colorMode = colorModeValue,
                monetColor = monetColorValue,
                monetPaletteStyle = monetPaletteStyleValue,
                monetSeedColor = monetSeedColorValue,
            ) {
                CompositionLocalProvider(
                    LocalEventViewModel provides eventViewModel,
                    LocalSettingsStore provides settingsStore,
                    LocalCategoryStore provides categoryStore,
                    LocalReminderStore provides reminderStore,
                ) {
                    App(pendingEventId, pendingDeerTracker)
                }
            }
        }
    }

    /** Warm-start deep link from widgets: singleTask relaunches via onNewIntent. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingEventId.value = intent.getStringExtra(EXTRA_EVENT_ID)
        pendingDeerTracker.value = intent.getBooleanExtra(EXTRA_OPEN_DEER_TRACKER, false)
    }

    companion object {
        /** Widget PendingIntents use this extra to deep-link an event detail page. */
        const val EXTRA_EVENT_ID = "hyperday.extra.EVENT_ID"

        /** 🦌🦌记录器 widgets use this extra to open the recorder page. */
        const val EXTRA_OPEN_DEER_TRACKER = "hyperday.extra.OPEN_DEER_TRACKER"
    }
}

/** Serializable route keys for the miuix-nav back stack. */
@Serializable
private sealed interface Route : NavKey {
    @Serializable
    data object Main : Route

    @Serializable
    data object About : Route

    @Serializable
    data object Theme : Route

    @Serializable
    data object Widget : Route

    @Serializable
    data object CalendarSync : Route

    @Serializable
    data object CalendarImport : Route

    @Serializable
    data object Category : Route

    @Serializable
    data object Reminder : Route

    @Serializable
    data object Island : Route

    @Serializable
    data object LiveUpdates : Route

    @Serializable
    data object Update : Route

    @Serializable
    data object UpdateSettings : Route

    @Serializable
    data object DeerTracker : Route

    @Serializable
    data class EventDetail(val id: String) : Route
}

/**
 * System-adaptive corner radius for page transitions: prefer the device's
 * actual display corner radius (WindowInsets RoundedCorner, API 31+), then
 * the system dialog corner radius (config_dialogCornerRadius), falling back
 * to 18.dp when neither is available.
 */
@Composable
private fun rememberSystemCornerRadius(): Dp {
    val view = LocalView.current
    return remember(view) {
        var radiusPx = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            radiusPx = view.rootWindowInsets
                ?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)
                ?.radius ?: 0
        }
        if (radiusPx <= 0) {
            radiusPx = try {
                val field = Class.forName("com.android.internal.R\$dimen")
                    .getField("config_dialogCornerRadius")
                view.resources.getDimensionPixelSize(field.getInt(null))
            } catch (_: Exception) {
                0
            }
        }
        if (radiusPx > 0) {
            (radiusPx / view.resources.displayMetrics.density).dp
        } else {
            18.dp
        }
    }
}

@Composable
private fun App(
    pendingEventId: MutableState<String?>,
    pendingDeerTracker: MutableState<Boolean>,
) {
    // Liquid Glass app style: enabled by the settings switch and only when
    // the device supports RenderEffect (API 31+); below that every glass
    // component silently falls back to its classic Miuix counterpart.
    val settingsStore = LocalSettingsStore.current
    val appStyle by settingsStore.appStyle.collectAsState()
    val glassEnabled =
        appStyle == SettingsStore.STYLE_LIQUID_GLASS && isRenderEffectSupported()

    // Prewarm tiny wallpaper thumbnails on the IO dispatcher so entering a
    // detail page composes the (blurred) wallpaper on its very first frame.
    val eventViewModel = LocalEventViewModel.current
    val events by eventViewModel.events.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(events) {
        prewarmWallpaperThumbs(context, events.mapNotNull { it.wallpaperUri })
    }

    val backStack = rememberNavBackStack<Route>(Route.Main)
    val systemCorner = rememberSystemCornerRadius()

    // Re-plan reminder alarms on start and whenever the event list changes
    // (added events with a reminded category immediately get an alarm).
    // The same hook drives 自动同步: with the switch on, the system calendar
    // is rebuilt from the current selection after every data change (and on
    // start), off the main thread and silent unless it fails.
    LaunchedEffect(events) {
        runCatching { ReminderScheduler.reschedule(context) }
        withContext(Dispatchers.IO) {
            runCatching { CalendarSyncManager.autoSyncIfEnabled(context, events) }
        }
    }

    // 🦌🦌记录器 widget deep link: push the recorder page once, then consume.
    LaunchedEffect(pendingDeerTracker.value) {
        if (pendingDeerTracker.value) {
            backStack.removeAll { it is Route.DeerTracker }
            backStack.add(Route.DeerTracker)
            pendingDeerTracker.value = false
        }
    }

    // Widget deep link: push the event detail page once, then consume.
    LaunchedEffect(pendingEventId.value) {
        val eventId = pendingEventId.value
        if (eventId != null) {
            // miuix-nav requires a unique contentKey per back stack entry —
            // drop any stale duplicate (e.g. detail already open when the
            // widget is tapped again) before pushing the deep-linked page.
            backStack.removeAll { it is Route.EventDetail && it.id == eventId }
            backStack.add(Route.EventDetail(eventId))
            pendingEventId.value = null
        }
    }

    CompositionLocalProvider(LocalGlassEnabled provides glassEnabled) {
        // Official Miuix navigation: NavDisplay + NavTransitions.MiuixDefault —
        // the detail page slides in full-width from the trailing (right) edge,
        // the covered main page parallaxes a quarter width toward the leading
        // edge with a light alpha falloff, and both programmatic pops and the
        // predictive back gesture run on the same depth driver. The detail route
        // also opts into the edge swipe-to-dismiss (finger left-to-right), and
        // the effects layer adds the official slide-style 0.5 dim scrim.
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            transition = NavTransitions.MiuixDefault,
            effects = NavDisplayEffects(
                // Official iOS-style corner clip: the entering page gets
                // rounded corners while it slides in from the edge. Radius
                // follows the system: the device's display corner radius
                // when available, else the system dialog corner radius.
                cornerClipRadius = systemCorner,
                dimAmount = 0.5f,
            ),
        ) {
            entry<Route.Main> {
                MainTabs(
                    onOpenEvent = { backStack.add(Route.EventDetail(it)) },
                    onOpenAbout = { backStack.add(Route.About) },
                    onOpenTheme = { backStack.add(Route.Theme) },
                    onOpenWidget = { backStack.add(Route.Widget) },
                    onOpenCalendarSync = { backStack.add(Route.CalendarSync) },
                    onOpenCategory = { backStack.add(Route.Category) },
                    onOpenReminder = { backStack.add(Route.Reminder) },
                    onOpenUpdate = { backStack.add(Route.Update) },
                    onOpenDeerTracker = { backStack.add(Route.DeerTracker) },
                )
            }
            entry<Route.About>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                AboutPage(onBack = { backStack.removeLastOrNull() })
            }
            entry<Route.Theme>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                ThemePage(onBack = { backStack.removeLastOrNull() })
            }
            entry<Route.Widget>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                WidgetPage(onBack = { backStack.removeLastOrNull() })
            }
            entry<Route.CalendarSync>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                CalendarSyncPage(
                    onBack = { backStack.removeLastOrNull() },
                    onOpenImport = { backStack.add(Route.CalendarImport) },
                )
            }
            entry<Route.CalendarImport>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                CalendarImportPage(onBack = { backStack.removeLastOrNull() })
            }
            entry<Route.Category>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                CategoryPage(onBack = { backStack.removeLastOrNull() })
            }
            entry<Route.Reminder>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                ReminderPage(
                    onBack = { backStack.removeLastOrNull() },
                    onOpenIsland = { backStack.add(Route.Island) },
                    onOpenLiveUpdates = { backStack.add(Route.LiveUpdates) },
                )
            }
            entry<Route.Island>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                IslandPage(onBack = { backStack.removeLastOrNull() })
            }
            entry<Route.LiveUpdates>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                LiveUpdatesPage(onBack = { backStack.removeLastOrNull() })
            }
            entry<Route.Update>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                UpdatePage(
                    onBack = { backStack.removeLastOrNull() },
                    onOpenSettings = { backStack.add(Route.UpdateSettings) },
                )
            }
            entry<Route.UpdateSettings>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                UpdateSettingsPage(onBack = { backStack.removeLastOrNull() })
            }
            entry<Route.DeerTracker>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                DeerTrackerPage(onBack = { backStack.removeLastOrNull() })
            }
            entry<Route.EventDetail>(swipeDismiss = NavSwipeDirection.LeftToRight) { route ->
                EventDetailPage(
                    eventId = route.id,
                    onBack = { backStack.removeLastOrNull() },
                )
            }
        }
    }
}

@Composable
private fun MainTabs(
    onOpenEvent: (String) -> Unit,
    onOpenAbout: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenWidget: () -> Unit,
    onOpenCalendarSync: () -> Unit,
    onOpenCategory: () -> Unit,
    onOpenReminder: () -> Unit,
    onOpenUpdate: () -> Unit,
    onOpenDeerTracker: () -> Unit,
) {
    val pagerState = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()
    // One intent owner for ordinary and liquid navigation. Invalidate the old
    // token BEFORE cancellation: its finally must never unlock a newer click.
    var selectedIndex by remember { mutableIntStateOf(pagerState.currentPage) }
    var isNavigating by remember { mutableStateOf(false) }
    var navigationToken by remember { mutableLongStateOf(0L) }
    var navigationJob by remember { mutableStateOf<Job?>(null) }
    fun selectPage(index: Int) {
        if (index !in 0 until pagerState.pageCount ||
            (index == selectedIndex && (isNavigating || pagerState.currentPage == index))
        ) return
        val token = ++navigationToken
        navigationJob?.cancel()
        selectedIndex = index
        isNavigating = true
        navigationJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                // Explicit user choice: animate all three peer destinations.
                // The shared intent lock still protects rapid clicks and drags.
                pagerState.animateScrollToPage(
                    index,
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = 300,
                        easing = androidx.compose.animation.core.EaseInOut,
                    ),
                )
            } finally {
                if (navigationToken == token) {
                    isNavigating = false
                    selectedIndex = pagerState.currentPage
                }
            }
        }
    }
    val isPagerDragged by pagerState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(isPagerDragged) {
        if (isPagerDragged) {
            ++navigationToken
            navigationJob?.cancel()
            isNavigating = false
            selectedIndex = pagerState.currentPage
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage to isNavigating }.collectLatest { (page, locked) ->
            if (!locked) selectedIndex = page
        }
    }
    // Each destination keeps its own collapse state when switching tabs.
    val homeScrollBehavior = MiuixScrollBehavior(canScroll = { pagerState.currentPage == 0 })
    val toolsScrollBehavior = MiuixScrollBehavior(canScroll = { pagerState.currentPage == 1 })
    val settingsScrollBehavior = MiuixScrollBehavior(canScroll = { pagerState.currentPage == 2 })
    val tabScrollBehaviors = listOf(homeScrollBehavior, toolsScrollBehavior, settingsScrollBehavior)
    val windowSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current.density
    val widthDp = windowSize.width / density
    val heightDp = windowSize.height / density
    val isWideWindow = widthDp >= 840f ||
        (widthDp >= 600f && heightDp > 0f && heightDp / widthDp < 1.2f)
    val viewModel = LocalEventViewModel.current

    // Home's category filter is hoisted here so a new event can inherit it
    // from BOTH triggers: the classic in-page FAB and the liquid-glass +
    // action docked next to the bottom tab bar.
    var homeSelectedCategory by rememberSaveable { mutableStateOf<String?>(null) }

    // The add-event sheet is owned here (not inside HomePage) so that BOTH
    // triggers can open it: the classic in-page FAB and, in liquid-glass
    // mode, the + action docked next to the bottom tab bar.
    var showAddSheet by remember { mutableStateOf(false) }
    var addSheetComposed by remember { mutableStateOf(false) }
    var addSheetSession by remember { mutableLongStateOf(0L) }
    // Category captured when the sheet opens. Edit mode still wins inside
    // the sheet; this only seeds a brand-new event.
    var addSheetInitialCategory by remember { mutableStateOf<String?>(null) }
    fun openAddSheet(initialCategory: String? = null) {
        if (addSheetComposed) return // Keep the closing draft intact until exit completes.
        addSheetInitialCategory = initialCategory
        ++addSheetSession
        addSheetComposed = true
        showAddSheet = true
    }

    val settingsStore = LocalSettingsStore.current
    val floatingBottomBar by settingsStore.floatingBottomBar.collectAsState()
    val glassBottomBar by settingsStore.glassBottomBar.collectAsState()

    val navItems = listOf(
        NavigationItem("首页", AppIcons.Home),
        NavigationItem("小工具", AppIcons.GridView),
        NavigationItem("设置", AppIcons.Settings),
    )

    val titles = listOf("HyperDay", "小工具", "设置")

    // Page canvas: `surface` (light gray / dark black). This shell backdrop
    // feeds only the fixed navigation; each moving page records its own bar.
    val backdrop = rememberBlurBackdrop()
    // Legacy card glass still samples a separate flat canvas. Native Miuix
    // navigation samples the ordinary Miuix backdrop, outside its recording.
    val glassCanvasBackdrop = rememberGlassBackdrop()
    val glassNavItems = remember(navItems) {
        navItems.map { GlassNavigationItem(icon = it.icon, label = it.label) }
    }

    val navBarContent: @Composable RowScope.() -> Unit = {
        navItems.forEachIndexed { index, item ->
            NavigationBarItem(
                selected = selectedIndex == index,
                onClick = { selectPage(index) },
                icon = item.icon,
                label = item.label,
            )
        }
    }

    Scaffold(
        containerColor = MiuixTheme.colorScheme.surface,
        // Each pager destination owns its top bar, so title and content travel
        // together during a drag, as in the upstream example. Only nav is fixed.
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            // Layout and material are independent. Native upstream components
            // supply their own selection, press and glass animations.
            AnimatedContent(
                targetState = floatingBottomBar to glassBottomBar,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "navigationAppearance",
            ) { (floating, glass) ->
                when {
                    floating && glass -> GlassNavigationBar(
                        items = glassNavItems,
                        selectedIndex = selectedIndex,
                        onSelect = ::selectPage,
                        backdrop = backdrop,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    floating -> FloatingNavigationBar {
                        navItems.forEachIndexed { index, item ->
                            FloatingNavigationBarItem(
                                selected = selectedIndex == index,
                                onClick = { selectPage(index) },
                                icon = item.icon,
                                label = item.label,
                            )
                        }
                    }
                    glass -> Box(
                        Modifier.glassPanel(
                            backdrop = backdrop,
                            shape = GlassShape(CornerSize(0.dp), CornerSize(0.dp), CornerSize(0.dp), CornerSize(0.dp)),
                            material = top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults.material(),
                            shadow = null,
                            stroke = null,
                            fallback = Modifier.background(MiuixTheme.colorScheme.surface),
                        ),
                    ) {
                        NavigationBar(
                            color = Color.Transparent,
                            showDivider = false,
                            content = navBarContent,
                        )
                    }
                    else -> NavigationBar(content = navBarContent)
                }
            }
        },
    ) { paddingValues ->
        // Record the pager content into the backdrops so the blurred top bar
        // and the glass nav bar can sample whatever scrolls beneath them.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
        ) {
            // Flat-canvas recorder for the glass cards/FAB: a sibling with no
            // glass inside, keeping the render tree acyclic.
            GlassCanvasRecorder(glassCanvasBackdrop)
            CompositionLocalProvider(LocalGlassBackdrop provides glassCanvasBackdrop) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    overscrollEffect = null,
                    verticalAlignment = androidx.compose.ui.Alignment.Top,
                ) { page ->
                    val pageBackdrop = rememberBlurBackdrop()
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MiuixTheme.colorScheme.surface,
                        topBar = {
                            BlurredBar(pageBackdrop) {
                                TopAppBar(
                                    title = titles[page],
                                    color = if (pageBackdrop != null) Color.Transparent else MiuixTheme.colorScheme.surface,
                                    expandable = !isWideWindow,
                                    scrollBehavior = tabScrollBehaviors[page],
                                )
                            }
                        },
                    ) { pagePadding ->
                        val contentPadding = PaddingValues(
                            top = pagePadding.calculateTopPadding(),
                            bottom = maxOf(pagePadding.calculateBottomPadding(), paddingValues.calculateBottomPadding()),
                        )
                        Box(
                            Modifier.fillMaxSize().then(
                                if (pageBackdrop != null) Modifier.layerBackdrop(pageBackdrop) else Modifier,
                            ),
                        ) {
                            when (page) {
                                0 -> HomePage(
                                    contentPadding = contentPadding,
                                    scrollBehavior = homeScrollBehavior,
                                    onOpenEvent = onOpenEvent,
                                    onAddClick = { openAddSheet(homeSelectedCategory) },
                                    // FAB stays consistent across all four navigation combinations.
                                    showFab = true,
                                    selectedCategory = homeSelectedCategory,
                                    onSelectedCategoryChange = { homeSelectedCategory = it },
                                )
                                1 -> ToolsPage(
                                    contentPadding = contentPadding,
                                    scrollBehavior = toolsScrollBehavior,
                                    onOpenDeerTracker = onOpenDeerTracker,
                                )
                                2 -> SettingsPage(
                                    contentPadding = contentPadding,
                                    scrollBehavior = settingsScrollBehavior,
                                    onOpenAbout = onOpenAbout,
                                    onOpenTheme = onOpenTheme,
                                    onOpenWidget = onOpenWidget,
                                    onOpenCalendarSync = onOpenCalendarSync,
                                    onOpenCategory = onOpenCategory,
                                    onOpenReminder = onOpenReminder,
                                    onOpenUpdate = onOpenUpdate,
                                )
                            }
                        }
                    }
                }
            }

            // Add-event sheet: opened from the classic FAB or the glass
            // bottom-bar + action. It must live INSIDE the Scaffold content
            // so the overlay can render into the scaffold's popup host —
            // outside the Scaffold it would simply never appear.
            if (addSheetComposed) {
                val session = addSheetSession
                key(session) {
                    AddEventBottomSheet(
                        show = showAddSheet,
                        initialCategory = addSheetInitialCategory,
                        onDismiss = { showAddSheet = false },
                        onDismissFinished = {
                            if (!showAddSheet && addSheetSession == session) addSheetComposed = false
                        },
                        onConfirm = { title, epochDay, note, repeatType, lunarMonth, lunarDay,
                                      repeatWeekday, repeatMonthDay, repeatYearMonth, timeHour, timeMinute,
                                      category, birthEpochDay ->
                            if (showAddSheet) {
                                viewModel.addEvent(
                                    title, epochDay, note, repeatType, lunarMonth, lunarDay,
                                    repeatWeekday, repeatMonthDay, repeatYearMonth, timeHour, timeMinute,
                                    category, birthEpochDay,
                                )
                                showAddSheet = false
                            }
                        },
                    )
                }
            }

            // Startup update check (once per day, silent unless a new
            // release is found). Lives inside the Scaffold content so the
            // overlay can render into the scaffold's popup host.
            UpdateAutoCheckHost()

            // Remote notice / announcement (公告 / 入群提示), ported from
            // HyperIntervals: a notice.json at the repo root drives this
            // dialog without shipping an app update. Same Scaffold-content
            // hosting rule as the update check above.
            RemoteNoticeHost()
        }
    }
}

/**
 * Startup remote-notice host: fetches notice.json (Gitee → GitHub proxy,
 * daily cache) and shows an OverlayDialog when the notice id is unseen.
 * Tapping 完成 marks it seen; tapping outside only hides it for this
 * launch, so the notice resurfaces until acknowledged.
 */
@Composable
private fun RemoteNoticeHost() {
    val context = LocalContext.current
    var notice by remember {
        mutableStateOf<NoticeFetcher.RemoteNotice?>(null)
    }
    var showNotice by remember { mutableStateOf(false) }
    var noticeSession by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        // Once per calendar day the fetch actually hits the network; on
        // later launches the cached prefs result below still applies.
        val today = java.text.SimpleDateFormat(
            "yyyy-MM-dd", java.util.Locale.getDefault(),
        ).format(java.util.Date())
        val prefs = context.getSharedPreferences("remote_notice_prefs", Context.MODE_PRIVATE)
        val cachedId = prefs.getString("last_fetch_date", "")
        if (cachedId != today) {
            val fetched = withContext(Dispatchers.IO) { NoticeFetcher.fetch() }
            if (fetched != null) {
                prefs.edit()
                    .putString("last_fetch_date", today)
                    .putString("cached_id", fetched.id)
                    .putString("cached_title", fetched.title)
                    .putString("cached_content", fetched.content)
                    .apply()
            } else {
                prefs.edit().putString("last_fetch_date", today).apply()
            }
        }
        // Compose the effective notice from cache (fresh or today's).
        val id = prefs.getString("cached_id", "") ?: ""
        if (id.isNotBlank()) {
            val candidate = NoticeFetcher.RemoteNotice(
                id = id,
                title = prefs.getString("cached_title", "") ?: "",
                content = prefs.getString("cached_content", "") ?: "",
            )
            if (NoticeFetcher.shouldShow(context, candidate)) {
                // Small delay so the home page renders first (same rhythm
                // as the HyperIntervals update dialog).
                kotlinx.coroutines.delay(600)
                ++noticeSession
                notice = candidate
                showNotice = true
            }
        }
    }

    notice?.let { current ->
        val session = noticeSession
        OverlayDialog(
            show = showNotice,
            title = current.title,
            summary = current.content.ifBlank { null },
            onDismissRequest = { showNotice = false },
            onDismissFinished = {
                if (!showNotice && noticeSession == session) notice = null
            },
        ) {
            TextButton(
                text = "完成",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                onClick = {
                    NoticeFetcher.markSeen(context, current)
                    showNotice = false
                },
            )
        }
    }
}
