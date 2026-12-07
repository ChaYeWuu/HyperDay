package com.chayewuu.hypermatter.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.util.LruCache
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.chayewuu.hypermatter.R
import com.chayewuu.hypermatter.data.CountdownEvent
import com.chayewuu.hypermatter.data.CountdownUnit
import com.chayewuu.hypermatter.data.DateUtils
import com.chayewuu.hypermatter.ui.glass.liquidGlass
import com.chayewuu.hypermatter.ui.glass.rememberGlassBackdrop
import com.chayewuu.hypermatter.ui.theme.LocalEventViewModel
import com.chayewuu.hypermatter.ui.theme.LocalSettingsStore
import com.kyant.backdrop.backdrops.LayerBackdrop as LiquidBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop as liquidLayerBackdrop
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.ColorPalette
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

/** Detail-page background modes. */
private enum class BgMode { SOLID, WALLPAPER }

/** Which tuning slider is currently being dragged (floating pill shown). */
private enum class ActiveSlider {
    BG_BLUR, BG_DIM, CARD_BLUR,
    FONT_SCALE, FONT_STROKE, FONT_SHADOW_BLUR, FONT_SHADOW_ALPHA,
}

/** Labels for the per-event font weight / color cycle rows. */
private val FontWeightItems = listOf("默认", "常规", "中等", "粗体")
private val FontColorItems = listOf("自适应", "白色", "深色", "自定义")
private val StrokeColorItems = listOf("自动", "白色", "黑色", "自定义")
private val ShadowColorItems = listOf("自动", "白色", "黑色", "自定义")

// Official Miuix example card-blend presets (ColorBlendToken.kt):
// frosted glass blends for the glass card and action buttons.
private val GlassBlendDark = listOf(
    BlendColorEntry(Color(0x4DA9A9A9), BlurBlendMode.Luminosity),
    BlendColorEntry(Color(0x1A9C9C9C), BlurBlendMode.PlusDarker),
)

private val GlassBlendLight = listOf(
    // Neutral gray tint (same tone family as GlassBlendDark) instead of the
    // official Pured_Regular_Light blue cast (0x340034F9) — keeps the frosted
    // look without shifting the card blue.
    BlendColorEntry(Color(0x339C9C9C), BlurBlendMode.Overlay),
    BlendColorEntry(Color(0xB3FFFFFF), BlurBlendMode.HardLight),
)

// Default tuning values for the customizable background parameters.
private const val DEFAULT_WALLPAPER_BLUR = 28f
private const val DEFAULT_WALLPAPER_DIM = 0.35f
private const val DEFAULT_CARD_BLUR = 60f

/** Decoded wallpaper plus its average luminance (drives adaptive colors). */
private data class WallpaperInfo(
    val bitmap: ImageBitmap,
    val luminance: Float,
)

/**
 * In-memory decode cache keyed by the wallpaper Uri string: revisiting a
 * detail page shows the wallpaper on the very first frame instead of
 * flashing the solid canvas while the bitmap re-decodes.
 */
private val wallpaperCache = LruCache<String, WallpaperInfo>(4)

/**
 * Tiny (~180px) thumbnail cache, prewarmed at app start for every event
 * with a wallpaper. Since the wallpaper is rendered heavily blurred, an
 * upscaled micro thumbnail is visually indistinguishable from the full
 * bitmap — it composes the very first frame while the full decode runs.
 */
private val wallpaperThumbCache = LruCache<String, WallpaperInfo>(16)

/**
 * Prewarm [wallpaperThumbCache] for the given wallpaper Uris (called from
 * the app root once the event list is available). Tiny decodes only —
 * fast even for several photos.
 */
internal suspend fun prewarmWallpaperThumbs(context: Context, uris: List<String>) {
    withContext(Dispatchers.IO) {
        uris.forEach { uriStr ->
            if (wallpaperCache.get(uriStr) != null ||
                wallpaperThumbCache.get(uriStr) != null
            ) {
                return@forEach
            }
            runCatching {
                val uri = Uri.parse(uriStr)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val sample = maxOf(
                    1,
                    minOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1) / 180,
                )
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: return@runCatching
                wallpaperThumbCache.put(
                    uriStr,
                    WallpaperInfo(bmp.asImageBitmap(), avgLuminance(bmp)),
                )
            }
        }
    }
}

/**
 * Full-screen detail page for a single countdown event: a central frosted
 * card (content on top, start date at the bottom) with actions below —
 * share, save as image, and customize background. Three background modes:
 * solid color, the official dynamic color-blending shader, or a custom
 * gallery wallpaper (blurred, with card/button colors adapted to the
 * wallpaper's brightness).
 */
@Composable
fun EventDetailPage(
    eventId: String,
    onBack: () -> Unit,
) {
    val viewModel = LocalEventViewModel.current
    val settingsStore = LocalSettingsStore.current
    val events by viewModel.events.collectAsState()
    val event = events.firstOrNull { it.id == eventId }

    if (event == null) {
        // Event no longer exists (e.g. cleared from settings) — leave the page.
        LaunchedEffect(eventId) { onBack() }
        return
    }

    // Dialog controls write through this helper: it re-reads the event from
    // the store's CURRENT value at click time instead of the copy captured
    // when the dialog was composed. Rapid taps between recomposition frames
    // otherwise compute the next value from a stale snapshot and write the
    // same value twice — the "tap did nothing until I re-entered" bug.
    fun updateEventFresh(transform: (CountdownEvent) -> CountdownEvent) {
        val fresh = viewModel.events.value.firstOrNull { it.id == eventId } ?: return
        viewModel.updateEvent(transform(fresh))
    }

    // System back is owned by the NavDisplay navigation-event bridge: it pops
    // this entry off the back stack (with the official predictive-back
    // animation), so no BackHandler is needed here.

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var feedbackJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun showFeedback(message: String) {
        feedbackJob?.cancel()
        feedbackJob = scope.launch {
            snackbarHostState.newestSnackbarData()?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    var showBackgroundDialog by remember { mutableStateOf(false) }
    var showFontDialog by remember { mutableStateOf(false) }
    // "恢复默认" asks for confirmation first — one tap wipes the whole
    // font customization of the card.
    var showFontResetDialog by remember { mutableStateOf(false) }
    // Other events tap to convert units; anniversaries tap elapsed/next
    // and long-press to convert units, without adding visible controls.
    var countdownUnit by remember(event.id) { mutableStateOf(CountdownUnit.DAYS) }

    val canShowElapsed = DateUtils.usesElapsedAnniversary(event)
    var showNextAnniversary by rememberSaveable(event.id) { mutableStateOf(false) }
    val elapsedBasis = canShowElapsed && !showNextAnniversary
    val countDay = DateUtils.presentationEpochDay(event, elapsedBasis)
    val isPast = elapsedBasis || DateUtils.isPastEvent(event)
    val dayNum = kotlin.math.abs(countDay - DateUtils.todayEpochDay())
    val targetDate = DateUtils.formatTargetDate(event, countDay)

    val glassSupported = isRuntimeShaderSupported()
    val colorMode by settingsStore.colorMode.collectAsState()
    val isDarkTheme = when (colorMode) {
        2 -> true
        1 -> false
        else -> isSystemInDarkTheme()
    }

    // Decode the chosen wallpaper (downsampled) off the main thread, together
    // with its average luminance for adaptive text colors. The initial value
    // prefers the full-res cache (previous visit) and falls back to the
    // prewarmed micro thumbnail — since the wallpaper renders blurred, the
    // upscaled thumb looks identical, so the very first frame is already the
    // wallpaper and no placeholder color ever flashes.
    val wallpaper by produceState<WallpaperInfo?>(
        initialValue = event.wallpaperUri?.let {
            wallpaperCache.get(it) ?: wallpaperThumbCache.get(it)
        },
        key1 = event.wallpaperUri,
    ) {
        val uriStr = event.wallpaperUri
        if (uriStr == null) {
            value = null
            return@produceState
        }
        wallpaperCache.get(uriStr)?.let {
            value = it
            return@produceState
        }
        // produceState retains its State across key changes. Explicitly
        // replace the previous Uri's image rather than exporting it as new.
        value = wallpaperThumbCache.get(uriStr)
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriStr)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val sample = maxOf(
                    1,
                    minOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1) / 1080,
                )
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }.getOrNull()?.let { bmp ->
                WallpaperInfo(bmp.asImageBitmap(), avgLuminance(bmp))
            }
        }
        if (decoded != null) {
            wallpaperCache.put(uriStr, decoded)
            value = decoded
        }
    }
    // A configured wallpaper renders the wallpaper-mode shell even while
    // the bitmap is still decoding — the solid canvas must never flash
    // through (that was the white/black blink on entering the page).
    val wallpaperConfigured = event.wallpaperUri != null
    val hasWallpaper = wallpaperConfigured && wallpaper != null

    // The frosted-glass card/buttons only make sense over a wallpaper (they
    // sample what's behind them). On the solid canvas they would blur a flat
    // color and blend into the background, so the solid mode uses the
    // standard Miuix card (white / #242424) instead.
    // In the Liquid Glass app style the sampling/rendering is upgraded from
    // Miuix textureBlur to the Kyant backdrop stack (vibrancy + blur + lens
    // refraction).
    val liquidBackdrop = rememberGlassBackdrop()
    val glassMode = glassSupported && hasWallpaper && liquidBackdrop == null

    // User-tunable parameters (persisted per event, live-adjustable in the
    // customize-background dialog).
    val bgBlur = event.wallpaperBlur?.toFloat() ?: DEFAULT_WALLPAPER_BLUR
    val bgDim = event.wallpaperDim ?: DEFAULT_WALLPAPER_DIM
    val cardBlur = event.cardBlur ?: DEFAULT_CARD_BLUR

    // The glass card/backdrop records the background layer (wallpaper or
    // shader) so the card and buttons can frost it.
    val cardBackdrop: LayerBackdrop? = if (glassMode) {
        val surfaceColor = MiuixTheme.colorScheme.surface
        rememberLayerBackdrop {
            drawRect(surfaceColor)
            drawContent()
        }
    } else {
        null
    }
    val glassBlend = if (isDarkTheme) GlassBlendDark else GlassBlendLight

    // Photo picker for the custom wallpaper.
    val wallpaperPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            updateEventFresh {
                it.copy(wallpaperUri = uri.toString(), dynamicBg = null, cardColor = null)
            }
            showBackgroundDialog = false
        }
    }

    // Live-adjustable slider values: initialized from the event when the
    // dialog opens, previewed live while dragging, persisted on release.
    var liveBgBlur by remember { mutableFloatStateOf(bgBlur) }
    var liveBgDim by remember { mutableFloatStateOf(bgDim) }
    var liveCardBlur by remember { mutableFloatStateOf(cardBlur) }
    // While any slider thumb is held down, the customize-background dialog
    // itself sinks and fades away so the wallpaper can be observed live;
    // which slider is active is tracked so a floating progress pill can
    // keep it visible.
    var activeSlider by remember { mutableStateOf<ActiveSlider?>(null) }
    LaunchedEffect(showBackgroundDialog) {
        if (showBackgroundDialog) {
            liveBgBlur = event.wallpaperBlur?.toFloat() ?: DEFAULT_WALLPAPER_BLUR
            liveBgDim = event.wallpaperDim ?: DEFAULT_WALLPAPER_DIM
            liveCardBlur = event.cardBlur ?: DEFAULT_CARD_BLUR
            activeSlider = null
        }
    }
    // Live font-dialog values (same preview-while-dragging pattern).
    var liveFontScale by remember { mutableFloatStateOf(1f) }
    var liveFontStroke by remember { mutableFloatStateOf(2.5f) }
    var liveShadowBlur by remember { mutableFloatStateOf(8f) }
    var liveShadowAlpha by remember { mutableFloatStateOf(0.45f) }
    LaunchedEffect(showFontDialog) {
        if (showFontDialog) {
            liveFontScale = event.fontScale ?: 1f
            liveFontStroke = event.fontStrokeWidth ?: 2.5f
            liveShadowBlur = event.shadowBlur ?: 8f
            liveShadowAlpha = event.shadowAlpha ?: 0.45f
            activeSlider = null
        }
    }
    // The preview follows the live slider values while the dialog is open.
    val effBgBlur = if (showBackgroundDialog) liveBgBlur else bgBlur
    val effBgDim = if (showBackgroundDialog) liveBgDim else bgDim
    val effCardBlur = if (showBackgroundDialog) liveCardBlur else cardBlur
    // Per-event typography actually rendered on the card.
    val effFontSettings = event.fontSettings().let { base ->
        if (showFontDialog)
            base.copy(
                scale = liveFontScale,
                strokeWidthDp = liveFontStroke,
                shadowBlurDp = liveShadowBlur,
                shadowAlpha = liveShadowAlpha,
            )
        else
            base
    }

    // ONE shared brightness decision for EVERY element drawn over the
    // wallpaper — the card content, the action-button icons/labels and the
    // back arrow: the photo's luminance after the dim scrim. They all flip
    // black/white together (separate thresholds previously made mid-bright
    // wallpapers flip the labels but not the card). Solid mode keeps the
    // theme's own colors.
    val wpLum = wallpaper?.luminance ?: 0f
    val wallpaperTextDark = hasWallpaper && wpLum * (1f - effBgDim) > 0.5f
    val overlayTextColor =
        if (wallpaperTextDark) Color(0xFF1B1B1F) else Color.White
    // Classic glass's light-theme HardLight blend makes the card milky
    // regardless of a dark wallpaper. Its text must follow that material,
    // not reuse the bare wallpaper's white contrast color.
    val classicGlass = glassMode && liquidBackdrop == null
    val onCard = when {
        classicGlass -> if (isDarkTheme) Color.White else Color(0xFF1B1B1F)
        wallpaperConfigured -> overlayTextColor
        else -> MiuixTheme.colorScheme.onSurface
    }
    val onCardSummary =
        if (wallpaperConfigured) onCard.copy(alpha = 0.78f)
        else MiuixTheme.colorScheme.onSurfaceVariantSummary
    val accent = when {
        wallpaperConfigured -> onCard // Keep wallpaper/material contrast and user overrides.
        isPast -> MiuixTheme.colorScheme.onSurface
        else -> MiuixTheme.colorScheme.primary
    }
    val pillFg = when {
        wallpaperConfigured -> onCard
        isPast -> MiuixTheme.colorScheme.onSurfaceVariantSummary
        else -> MiuixTheme.colorScheme.primary
    }
    // Elements directly on the background (back arrow, button labels) share
    // the same color in wallpaper mode; solid mode keeps the summary tone.
    val bgTextColor =
        if (wallpaperConfigured) overlayTextColor
        else MiuixTheme.colorScheme.onSurfaceVariantSummary

    // Unified chrome color: the per-event font color (auto/white/dark/custom)
    // recolors the action buttons AND their labels together with the card
    // texts, so the whole page follows one chosen color.
    val fontColorCustom = effFontSettings.hasExplicitTextColor
    val actionColor = effFontSettings.resolvedTextColor(bgTextColor)
    val actionIconColor = effFontSettings.resolvedTextColor(
        if (classicGlass) onCard else bgTextColor,
    )

    // Read final window pixels instead of wrapping the live backdrop tree in
    // another recording layer. Export must never alter the glass render path.
    val view = LocalView.current
    val activity = context.findActivity()
    var shareBounds by remember { mutableStateOf<Rect?>(null) }
    var hideShareChrome by remember { mutableStateOf(false) }
    var shareInProgress by remember { mutableStateOf(false) }
    val wallpaperAlpha by animateFloatAsState(
        targetValue = if (hasWallpaper) 1f else 0f,
        animationSpec = tween(250),
        label = "wallpaperAlpha",
    )
    val modeProgress by animateFloatAsState(
        targetValue = if (wallpaperConfigured) 1f else 0f,
        animationSpec = tween(350),
        label = "bgModeProgress",
    )
    val density = LocalDensity.current
    val signatureSizePx = with(density) { 16.sp.toPx() }
    val signatureBottomPx = with(density) { 48.dp.toPx() }

    fun shareCardAsImage() {
        if (shareInProgress) return
        // A prewarmed thumbnail is for the first frame only. Do not export
        // it (or the black shell / a half-faded wallpaper) on a rapid tap.
        val fullWallpaper = event.wallpaperUri?.let { wallpaperCache.get(it) }
        val bounds = shareBounds
        if (bounds == null || bounds.width <= 0f || bounds.height <= 0f ||
            (wallpaperConfigured &&
                (fullWallpaper == null || wallpaper !== fullWallpaper ||
                    wallpaperAlpha < 0.999f || modeProgress < 0.999f)) ||
            (!wallpaperConfigured && modeProgress > 0.001f)
        ) {
            showFeedback(context.getString(R.string.share_background_loading))
            return
        }
        shareInProgress = true
        scope.launch {
            var bitmap: Bitmap? = null
            try {
                val window = checkNotNull(activity?.window) { "无法读取当前窗口" }
                hideShareChrome = true
                // Wait for the chrome-free frame to be committed, not merely
                // composed, before PixelCopy reads the window's render buffer.
                val snapshot = try {
                    kotlinx.coroutines.withTimeout(5_000) {
                        view.awaitCommittedFrame()
                        copyWindowBitmap(window, bounds)
                    }
                } finally {
                    hideShareChrome = false
                }
                val shareBitmap = try {
                    withContext(Dispatchers.Default) {
                        createShareBitmap(
                            snapshot = snapshot,
                            signatureColor = bgTextColor.copy(alpha = 0.7f).toArgb(),
                            signatureSizePx = signatureSizePx,
                            signatureBottomPx = signatureBottomPx,
                        )
                    }
                } finally {
                    snapshot.recycle()
                }
                bitmap = shareBitmap
                val shareUri = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "share").apply { mkdirs() }
                    val file = File(dir, "HyperDay_${System.currentTimeMillis()}.png")
                    file.outputStream().use { out ->
                        check(shareBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            "无法编码分享图片"
                        }
                    }
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file,
                    )
                }
                val text = "「${event.title}」${DateUtils.describe(event)}" +
                    "（$targetDate）—— 来自 HyperDay"
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_TEXT, text)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "分享倒数日"))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                showFeedback(context.getString(R.string.share_failed, e.message.orEmpty()))
            } finally {
                hideShareChrome = false
                bitmap?.recycle()
                shareInProgress = false
            }
        }
    }

    val pageCanvas = MiuixTheme.colorScheme.surface
    val backdrop = rememberBlurBackdrop()
    // Background-mode crossfade: 0 = solid canvas, 1 = wallpaper shell.
    // Every mode-dependent visual (page canvas color, wallpaper layer,
    // card/button colors, top bar) tracks this single progress, so
    // switching between solid and wallpaper fades as one coherent motion
    // instead of hard-cutting branch by branch.
    val pageColor by animateColorAsState(
        targetValue = if (wallpaperConfigured) Color.Black else pageCanvas,
        animationSpec = tween(350),
        label = "pageColor",
    )
    // Keep the last decoded bitmap around so switching BACK to solid fades
    // the image out (modeProgress 1 -> 0) instead of dropping it in one
    // frame the moment wallpaperUri becomes null.
    var lastWallpaper by remember { mutableStateOf<WallpaperInfo?>(null) }
    if (wallpaper != null) lastWallpaper = wallpaper
    val displayWallpaper = wallpaper ?: lastWallpaper
    Scaffold(
        containerColor = pageColor,
        snackbarHost = {
            SnackbarHost(
                state = snackbarHostState,
                modifier = Modifier.padding(bottom = 112.dp),
            )
        },
        topBar = {
            Box(Modifier.graphicsLayer { alpha = if (hideShareChrome) 0f else 1f }) {
            Crossfade(
                targetState = wallpaperConfigured,
                animationSpec = tween(350),
                label = "topBarMode",
            ) { wp ->
                if (wp) {
                    // Wallpaper mode: the image fills the whole scaffold
                    // (under the bar too), so the bar is plain transparent.
                    // The back icon adapts to the wallpaper brightness. No
                    // title — the card below already shows the event name.
                    SmallTopAppBar(
                        title = "",
                        color = Color.Transparent,
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = AppIcons.Back,
                                    contentDescription = "返回",
                                    tint = actionColor,
                                )
                            }
                        },
                    )
                } else {
                    BlurredBar(backdrop) {
                        SmallTopAppBar(
                            title = "",
                            color = if (backdrop != null)
                                Color.Transparent
                            else
                                pageCanvas,
                            navigationIcon = {
                                IconButton(onClick = onBack) {
                                    Icon(
                                        imageVector = AppIcons.Back,
                                        contentDescription = "返回",
                                        tint = if (fontColorCustom)
                                            actionColor
                                        else
                                            MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                            },
                        )
                    }
                }
            }
            }
        },
    ) { paddingValues ->
        // Liquid Glass mode: the big card becomes a refracting glass panel.
        // The glass tint follows the APP THEME (aligned with glassBlend
        // above: light theme = milky glass, dark theme = smoked glass).
        // Neither the wallpaper brightness nor the chosen font color may
        // switch the glass to the opposite theme's look — a light-wallpaper
        // or dark-font scenario must keep light-mode glass light.
        val liquidActive = liquidBackdrop != null && hasWallpaper
        val liquidTint = when {
            isDarkTheme -> Color.Black.copy(alpha = 0.22f)
            else -> Color.White.copy(alpha = 0.18f)
        }
        val cardContent: @Composable () -> Unit = {
            // The card background follows the mode crossfade: the solid
            // surface-container card dissolves into the transparent glass
            // card as the wallpaper layer fades in (and back on revert).
            val cardTransparent = cardBackdrop != null || liquidActive || wallpaperConfigured
            val cardBg by animateColorAsState(
                targetValue = if (cardTransparent)
                    Color.Transparent
                else
                    MiuixTheme.colorScheme.surfaceContainer,
                animationSpec = tween(350),
                label = "cardBg",
            )
            val cardFg by animateColorAsState(
                targetValue = if (cardTransparent)
                    Color.Transparent
                else
                    MiuixTheme.colorScheme.onSurface,
                animationSpec = tween(350),
                label = "cardFg",
            )
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        when {
                            liquidActive -> Modifier.liquidGlass(
                                backdrop = liquidBackdrop,
                                shape = RoundedCornerShape(16.dp),
                                blurRadius = (effCardBlur * 0.35f).dp,
                                tint = liquidTint,
                            )
                            cardBackdrop != null -> Modifier.textureBlur(
                                backdrop = cardBackdrop,
                                shape = RoundedCornerShape(16.dp),
                                blurRadius = effCardBlur,
                                noiseCoefficient = BlurDefaults.NoiseCoefficient,
                                colors = BlurDefaults.blurColors(blendColors = glassBlend),
                            )
                            else -> Modifier
                        }
                    ),
                insideMargin = PaddingValues(24.dp),
                colors = CardDefaults.defaultColors(cardBg, cardFg),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                        // Short status, not another copy of the day count.
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(pillFg.copy(alpha = 0.12f))
                                .padding(horizontal = 14.dp, vertical = 5.dp),
                        ) {
                            FancyText(
                                text = stringResource(
                                    when {
                                        dayNum == 0L -> R.string.countdown_status_today
                                        isPast -> R.string.countdown_status_past
                                        else -> R.string.countdown_status_future
                                    },
                                ),
                                autoColor = pillFg,
                                settings = effFontSettings,
                                style = MiuixTheme.textStyles.footnote1,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        FancyText(
                            text = event.title,
                            autoColor = onCard,
                            settings = effFontSettings,
                            style = MiuixTheme.textStyles.main,
                            fontSize = 24.sp,
                            defaultWeight = FontWeight.Bold,
                        )
                        if (!event.note.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            FancyText(
                                text = event.note,
                                autoColor = onCardSummary,
                                settings = effFontSettings,
                                style = MiuixTheme.textStyles.body2,
                            )
                        }
                        // 生日: 周岁 + 生肖 under the title.
                        DateUtils.birthdayLine(event)?.let { birthdayInfo ->
                            Spacer(Modifier.height(6.dp))
                            FancyText(
                                text = birthdayInfo,
                                autoColor = pillFg,
                                settings = effFontSettings,
                                style = MiuixTheme.textStyles.footnote1,
                            )
                        }
                        Spacer(Modifier.height(26.dp))
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                // Keep the focal block stable, but allow larger
                                // system fonts and converted spans to grow.
                                .heightIn(min = 160.dp * LocalDensity.current.fontScale)
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    enabled = canShowElapsed || dayNum != 0L,
                                    onClickLabel = if (canShowElapsed) stringResource(
                                        if (elapsedBasis) R.string.count_basis_show_next else R.string.count_basis_show_elapsed,
                                    ) else null,
                                    onClick = {
                                        if (canShowElapsed) showNextAnniversary = !showNextAnniversary
                                        else countdownUnit = countdownUnit.next()
                                    },
                                    onLongClickLabel = if (canShowElapsed) stringResource(R.string.count_basis_change_unit) else null,
                                    onLongClick = if (canShowElapsed) ({ countdownUnit = countdownUnit.next() }) else null,
                                ),
                        ) {
                            FancyText(
                                    text = if (canShowElapsed) stringResource(
                                        if (elapsedBasis) R.string.count_basis_already else R.string.count_basis_next,
                                    ) else "",
                                    autoColor = accent,
                                    settings = effFontSettings,
                                    style = MiuixTheme.textStyles.body1,
                                    applyScale = false,
                                )
                            Box(
                                modifier = Modifier.heightIn(min = 132.dp * LocalDensity.current.fontScale),
                                contentAlignment = Alignment.Center,
                            ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (dayNum == 0L && !elapsedBasis) {
                                FancyText(
                                    text = stringResource(R.string.countdown_today),
                                    autoColor = accent,
                                    settings = effFontSettings,
                                    fontSize = 48.sp,
                                    defaultWeight = FontWeight.Bold,
                                    applyScale = false,
                                )
                            } else if (countdownUnit != CountdownUnit.DAYS) {
                                FancyText(
                                    text = DateUtils.formatCountSpan(java.time.LocalDate.ofEpochDay(countDay), countdownUnit),
                                    autoColor = accent,
                                    settings = effFontSettings,
                                    style = MiuixTheme.textStyles.title2,
                                    fontSize = 40.sp,
                                    defaultWeight = FontWeight.Bold,
                                    applyScale = false,
                                )
                                FancyText(
                                    text = if (elapsedBasis) "" else stringResource(
                                        if (isPast) R.string.countdown_before else R.string.countdown_after,
                                    ),
                                    autoColor = accent,
                                    settings = effFontSettings,
                                    style = MiuixTheme.textStyles.body1,
                                    applyScale = false,
                                )
                            } else {
                                // The day number stays fully fixed: at 88sp it
                                // is the dominant glyph on the card and a visual
                                // 1.6× would overflow the card's width.
                                FancyText(
                                    text = dayNum.toString(),
                                    autoColor = accent,
                                    settings = effFontSettings,
                                    fontSize = 88.sp,
                                    defaultWeight = FontWeight.Bold,
                                    applyScale = false,
                                )
                                FancyText(
                                    text = stringResource(
                                        if (elapsedBasis) R.string.count_basis_days
                                        else if (isPast) R.string.countdown_days_before else R.string.countdown_days_after,
                                    ),
                                    autoColor = accent,
                                    settings = effFontSettings,
                                    style = MiuixTheme.textStyles.body1,
                                    applyScale = false,
                                )
                            }
                            }
                            }
                        }
                        Spacer(Modifier.height(30.dp))
                        // Hairline divider above the target date block
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .height(1.dp)
                                .background(onCardSummary.copy(alpha = 0.25f)),
                        )
                        Spacer(Modifier.height(16.dp))
                        FancyText(
                            text = stringResource(if (elapsedBasis) R.string.count_basis_start_date else R.string.event_detail_target_date),
                            autoColor = onCardSummary,
                            settings = effFontSettings,
                            style = MiuixTheme.textStyles.footnote2,
                        )
                        Spacer(Modifier.height(4.dp))
                        FancyText(
                            text = targetDate,
                            autoColor = onCard,
                            settings = effFontSettings,
                            style = MiuixTheme.textStyles.body1,
                        )
                    }
            }
        }

        val content: @Composable () -> Unit = {
            // The card is centered on its own and the action row is anchored
            // to the bottom: scaling the card's text grows it symmetrically
            // around its fixed center, so the card never shifts while the
            // size slider is being dragged.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        // Bias the card's center upward so it sits in the
                        // middle of the actually-free area between the top
                        // bar and the bottom-anchored action row (centering
                        // on the full screen made the whole composition feel
                        // bottom-heavy).
                        .padding(bottom = 96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    cardContent()
                }
            }
        }

        // Keep actions outside the export layer without moving either the
        // card or the wallpaper: their layout constraints remain unchanged.
        val actions: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                // Four actions: share / save as image / customize background /
                // font settings. Labels sit directly on the page background
                // (outside the glass circles) — they follow the unified
                // action color (per-event font color / adaptive).
                val onBackgroundText = actionColor
                // Non-glass fallback look: an explicit font color tints the
                // circle; wallpaper mode (incl. the brief decode-pending
                // window) uses a translucent circle so the solid
                // surfaceContainer never pops on the dark shell. Both
                // colors ride the mode crossfade for a smooth switch.
                val btnFallbackContainer by animateColorAsState(
                    targetValue = when {
                        fontColorCustom -> actionColor.copy(alpha = 0.18f)
                        wallpaperConfigured -> Color.White.copy(alpha = 0.15f)
                        else -> MiuixTheme.colorScheme.surfaceContainer
                    },
                    animationSpec = tween(350),
                    label = "btnContainer",
                )
                val btnFallbackContent by animateColorAsState(
                    targetValue = when {
                        fontColorCustom || wallpaperConfigured -> onBackgroundText
                        else -> MiuixTheme.colorScheme.onSurface
                    },
                    animationSpec = tween(350),
                    label = "btnContent",
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 14.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ActionButton(
                        icon = AppIcons.Share,
                        label = "分享",
                        onCardText = onBackgroundText,
                        iconColor = actionIconColor,
                        glassBackdrop = cardBackdrop,
                        glassBlend = glassBlend,
                        blurRadius = effCardBlur * 0.6f,
                        liquidBackdrop = if (liquidActive) liquidBackdrop else null,
                        liquidTint = liquidTint,
                        fallbackContainer = btnFallbackContainer,
                        fallbackContent = btnFallbackContent,
                    ) { shareCardAsImage() }
                    ActionButton(
                        icon = AppIcons.Background,
                        label = "自定义背景",
                        onCardText = onBackgroundText,
                        iconColor = actionIconColor,
                        glassBackdrop = cardBackdrop,
                        glassBlend = glassBlend,
                        blurRadius = effCardBlur * 0.6f,
                        liquidBackdrop = if (liquidActive) liquidBackdrop else null,
                        liquidTint = liquidTint,
                        fallbackContainer = btnFallbackContainer,
                        fallbackContent = btnFallbackContent,
                    ) { showBackgroundDialog = true }
                    ActionButton(
                        icon = AppIcons.Rename,
                        label = "字体设置",
                        onCardText = onBackgroundText,
                        iconColor = actionIconColor,
                        glassBackdrop = cardBackdrop,
                        glassBlend = glassBlend,
                        blurRadius = effCardBlur * 0.6f,
                        liquidBackdrop = if (liquidActive) liquidBackdrop else null,
                        liquidTint = liquidTint,
                        fallbackContainer = btnFallbackContainer,
                        fallbackContent = btnFallbackContent,
                    ) { showFontDialog = true }
                }
            }
        }

        // Record everything under the top bar so the progressive blur can
        // sample it, then layer the chosen background mode. The wallpaper
        // layer stays composed while modeProgress > 0 so both directions of
        // the solid <-> wallpaper switch crossfade; content() lives in ONE
        // place so no state inside it resets mid-transition.
        val showingWallpaperLayer = wallpaperConfigured || modeProgress > 0.01f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (backdrop != null && modeProgress < 0.99f)
                        Modifier.layerBackdrop(backdrop)
                    else
                        Modifier
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { shareBounds = it.boundsInWindow() },
            ) {
                if (showingWallpaperLayer) {
                    // Keep the same viewport and effect chain for screen and
                    // export. Only the background is a glass sampling source.
                    val layerAlpha = modeProgress * (if (hasWallpaper) wallpaperAlpha else 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (cardBackdrop != null)
                                    Modifier.layerBackdrop(cardBackdrop)
                                else
                                    Modifier
                            )
                            .then(
                                if (liquidBackdrop != null)
                                    Modifier.liquidLayerBackdrop(liquidBackdrop)
                                else
                                    Modifier
                            ),
                    ) {
                        if (displayWallpaper != null) {
                            Image(
                                bitmap = displayWallpaper.bitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .blur(effBgBlur.dp)
                                    .graphicsLayer { alpha = layerAlpha },
                            )
                            if (effBgDim > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = layerAlpha }
                                        .background(Color.Black.copy(alpha = effBgDim)),
                                )
                            }
                        }
                    }
                }
                content()
            }
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (hideShareChrome) 0f else 1f }) {
                actions()
            }

            // Custom window-dim scrim for the customize-background dialog.
            // The dialog's built-in enableWindowDim scrim can only snap on
            // and off, so it would stay grayed while the dialog is sunk for
            // slider tuning. This one animates: it fades out together with
            // the sinking dialog and back in when it returns.
            val scrimAlpha by animateFloatAsState(
                targetValue = if ((showBackgroundDialog || showFontDialog) && activeSlider == null) 1f else 0f,
                animationSpec = tween(200),
                label = "dialogScrim",
            )
            if (scrimAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = scrimAlpha }
                        .background(MiuixTheme.colorScheme.windowDimming),
                )
            }

            // Floating progress pill: while a slider thumb is held (the
            // dialog has sunk away), keep the active slider's title, value
            // and progress visible at the bottom of the screen.
            if ((showBackgroundDialog || showFontDialog) && activeSlider != null) {
                val pill = when (activeSlider!!) {
                    ActiveSlider.BG_BLUR ->
                        Triple("背景模糊度", "${liveBgBlur.toInt()} dp", liveBgBlur / 50f)
                    ActiveSlider.BG_DIM ->
                        Triple("背景遮罩", "${(liveBgDim * 100).toInt()}%", liveBgDim / 0.8f)
                    ActiveSlider.CARD_BLUR ->
                        Triple("卡片模糊度", "${liveCardBlur.toInt()}", liveCardBlur / 120f)
                    ActiveSlider.FONT_SCALE ->
                        Triple("字体大小", "${(liveFontScale * 100).toInt()}%", (liveFontScale - 0.8f) / 0.8f)
                    ActiveSlider.FONT_STROKE ->
                        Triple("描边宽度", "${liveFontStroke.toInt()} dp", (liveFontStroke - 1f) / 5f)
                    ActiveSlider.FONT_SHADOW_BLUR ->
                        Triple("阴影模糊", "${liveShadowBlur.toInt()} dp", liveShadowBlur / 20f)
                    ActiveSlider.FONT_SHADOW_ALPHA ->
                        Triple("阴影浓度", "${(liveShadowAlpha * 100).toInt()}%", liveShadowAlpha)
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp)
                        .padding(horizontal = 32.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = pill.first,
                            color = Color.White,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                        Text(
                            text = pill.second,
                            color = Color.White,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    // Slim progress track mirroring the slider position.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(pill.third.coerceIn(0.02f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                    }
                }
            }
        }

        // Customize background. IMPORTANT: this dialog lives INSIDE the
        // Scaffold content and opts out of renderInRootScaffold — by default
        // an OverlayDialog renders into the ROOT (outermost, i.e. the main
        // tabs) Scaffold, which is covered by this page, so the dialog
        // would be invisible.
        // While any slider thumb is held down, THIS dialog (not the event
        // card behind it) sinks and fades out of the way so the wallpaper
        // being tuned stays fully visible. The in-progress drag keeps working
        // (pointer events follow the pointer id, not the on-screen position).
        val dialogSink by animateFloatAsState(
            targetValue = if (activeSlider != null) 1f else 0f,
            animationSpec = tween(200),
            label = "dialogSink",
        )
        OverlayDialog(
            title = "自定义背景",
            summary = "选择背景样式，文字自动适应壁纸明暗，玻璃跟随应用主题",
            show = showBackgroundDialog,
            onDismissRequest = { showBackgroundDialog = false },
            renderInRootScaffold = false,
            modifier = Modifier.graphicsLayer {
                translationY = dialogSink * 240.dp.toPx()
                alpha = 1f - dialogSink
            },
            // Dimming is handled by the page's own animated scrim above.
            enableWindowDim = false,
        ) {
            // The popup content lives in the Scaffold popup host's own
            // composition; plain values captured outside it (bgMode, event
            // fields) can go stale there — the page's recomposition does
            // not reliably propagate a fresh content lambda into the popup.
            // Reading the store's StateFlow INSIDE this scope keeps every
            // row, check mark and slider section live (same mechanism that
            // already makes the sliders track liveBgBlur etc.).
            val liveEvents by viewModel.events.collectAsState()
            val liveEvent = liveEvents.firstOrNull { it.id == eventId } ?: event
            val dialogBgMode =
                if (liveEvent.wallpaperUri != null) BgMode.WALLPAPER else BgMode.SOLID
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BgModeRow(
                    icon = AppIcons.Background,
                    label = "纯色背景",
                    selected = dialogBgMode == BgMode.SOLID,
                ) {
                    updateEventFresh {
                        it.copy(wallpaperUri = null, dynamicBg = null, cardColor = null)
                    }
                }
                BgModeRow(
                    icon = AppIcons.Image,
                    label = "自定义壁纸",
                    selected = dialogBgMode == BgMode.WALLPAPER,
                ) {
                    wallpaperPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }

                // ---- Live tuning sliders ----
                if (dialogBgMode == BgMode.WALLPAPER) {
                    SliderPreference(
                        title = "背景模糊度",
                        value = liveBgBlur,
                        onValueChange = {
                            activeSlider = ActiveSlider.BG_BLUR
                            liveBgBlur = it
                        },
                        valueRange = 0f..50f,
                        valueText = "${liveBgBlur.toInt()} dp",
                        onValueChangeFinished = {
                            activeSlider = null
                            updateEventFresh { it.copy(wallpaperBlur = liveBgBlur.toInt()) }
                        },
                    )
                    SliderPreference(
                        title = "背景遮罩",
                        value = liveBgDim,
                        onValueChange = {
                            activeSlider = ActiveSlider.BG_DIM
                            liveBgDim = it
                        },
                        valueRange = 0f..0.8f,
                        valueText = "${(liveBgDim * 100).toInt()}%",
                        onValueChangeFinished = {
                            activeSlider = null
                            updateEventFresh { it.copy(wallpaperDim = liveBgDim) }
                        },
                    )
                }
                if (dialogBgMode == BgMode.WALLPAPER && glassSupported) {
                    SliderPreference(
                        title = "卡片模糊度",
                        value = liveCardBlur,
                        onValueChange = {
                            activeSlider = ActiveSlider.CARD_BLUR
                            liveCardBlur = it
                        },
                        valueRange = 0f..120f,
                        valueText = "${liveCardBlur.toInt()}",
                        onValueChangeFinished = {
                            activeSlider = null
                            updateEventFresh { it.copy(cardBlur = liveCardBlur) }
                        },
                    )
                }
            }
        }

        // "恢复默认" confirmation: one tap would wipe the whole font
        // customization of this card, so ask first (same cancel/confirm
        // pattern as the delete dialogs elsewhere). Must stay inside the
        // Scaffold content and not render into the root scaffold — this
        // page covers the main tabs scaffold.
        OverlayDialog(
            title = "恢复默认样式",
            summary = "将清除这张卡片的全部字体自定义，恢复为默认样式。确定继续吗？",
            show = showFontResetDialog,
            onDismissRequest = { showFontResetDialog = false },
            renderInRootScaffold = false,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                TextButton(
                    text = "取消",
                    onClick = { showFontResetDialog = false },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "恢复",
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = {
                        showFontResetDialog = false
                        updateEventFresh {
                            it.copy(
                                fontScale = null,
                                fontWeight = null,
                                textColor = null,
                                textColorCustom = null,
                                fontStroke = null,
                                fontStrokeWidth = null,
                                strokeColor = null,
                                strokeColorCustom = null,
                                fontShadow = null,
                                shadowColor = null,
                                shadowColorCustom = null,
                                shadowBlur = null,
                                shadowAlpha = null,
                            )
                        }
                        liveFontScale = 1f
                        liveFontStroke = 2.5f
                        liveShadowBlur = 8f
                        liveShadowAlpha = 0.45f
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Per-event typography dialog (same shell as the background dialog:
        // inside the Scaffold, no root rendering, custom scrim, sinks away
        // while a slider thumb is held so the card text stays visible).
        // The content scrolls — the full option set exceeds one screen.
        OverlayDialog(
            title = "字体设置",
            summary = "自定义这张卡片的文字样式",
            show = showFontDialog && !showFontResetDialog,
            onDismissRequest = { showFontDialog = false },
            renderInRootScaffold = false,
            modifier = Modifier.graphicsLayer {
                translationY = dialogSink * 240.dp.toPx()
                alpha = 1f - dialogSink
            },
            enableWindowDim = false,
        ) {
            // Same live-read pattern as the background dialog above: the
            // font settings come from the store's CURRENT state so every
            // cycle row, switch, palette and conditional section updates
            // the moment a write lands — no exit-and-reenter needed.
            val liveEvents by viewModel.events.collectAsState()
            val liveEvent = liveEvents.firstOrNull { it.id == eventId } ?: event
            val fs = liveEvent.fontSettings()
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                // Reset the WHOLE font customization for this event: every
                // font* field back to null (= defaults) and the live slider
                // values re-synced so the preview snaps back instantly.
                // Destructive, so it opens the confirmation dialog below.
                TextButton(
                    text = "恢复默认",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showFontResetDialog = true },
                )
                SliderPreference(
                    title = "字体大小",
                    value = liveFontScale,
                    onValueChange = {
                        activeSlider = ActiveSlider.FONT_SCALE
                        liveFontScale = it
                    },
                    valueRange = 0.8f..1.6f,
                    valueText = "${(liveFontScale * 100).toInt()}%",
                    onValueChangeFinished = {
                        activeSlider = null
                        updateEventFresh { it.copy(fontScale = liveFontScale) }
                    },
                )
                OverlayDropdownPreference(
                    title = "字体粗细",
                    summary = "选择卡片文字的字重",
                    items = FontWeightItems,
                    selectedIndex = fs.weightIdx,
                    renderInRootScaffold = false,
                    onSelectedIndexChange = { index ->
                        updateEventFresh { it.copy(fontWeight = index) }
                    },
                )
                OverlayDropdownPreference(
                    title = "文字颜色",
                    summary = "自定义时在下方色板中选色",
                    items = FontColorItems,
                    selectedIndex = fs.colorIdx,
                    renderInRootScaffold = false,
                    onSelectedIndexChange = { index ->
                        updateEventFresh { it.copy(textColor = index) }
                    },
                )
                AnimatedVisibility(
                    visible = fs.colorIdx == 3,
                    enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(200)) + fadeOut(tween(200)),
                ) {
                    ColorPalette(
                        color = fs.colorCustom,
                        onColorChanged = { c ->
                            updateEventFresh {
                                it.copy(textColorCustom = c.toArgb().toLong())
                            }
                        },
                    )
                }
                SwitchPreference(
                    title = "文字描边",
                    summary = "为文字添加对比色描边",
                    checked = fs.strokeOn,
                    onCheckedChange = { checked ->
                        updateEventFresh { it.copy(fontStroke = checked) }
                    },
                )
                Column {
                        SliderPreference(
                            title = "描边宽度",
                            summary = if (!fs.strokeOn) "请先开启文字描边" else null,
                            enabled = fs.strokeOn,
                            value = liveFontStroke,
                            onValueChange = {
                                activeSlider = ActiveSlider.FONT_STROKE
                                liveFontStroke = it
                            },
                            valueRange = 1f..6f,
                            valueText = "${liveFontStroke.toInt()} dp",
                            onValueChangeFinished = {
                                activeSlider = null
                                updateEventFresh { it.copy(fontStrokeWidth = liveFontStroke) }
                            },
                        )
                        OverlayDropdownPreference(
                            title = "描边颜色",
                            summary = if (fs.strokeOn) "自定义时在下方色板中选色" else "请先开启文字描边",
                            enabled = fs.strokeOn,
                            items = StrokeColorItems,
                            selectedIndex = fs.strokeColorIdx,
                            renderInRootScaffold = false,
                            onSelectedIndexChange = { index ->
                                updateEventFresh { it.copy(strokeColor = index) }
                            },
                        )
                        AnimatedVisibility(
                            visible = fs.strokeOn && fs.strokeColorIdx == 3,
                            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                            exit = shrinkVertically(tween(200)) + fadeOut(tween(200)),
                        ) {
                            ColorPalette(
                                color = fs.strokeColorCustom,
                                onColorChanged = { c ->
                                    updateEventFresh {
                                        it.copy(strokeColorCustom = c.toArgb().toLong())
                                    }
                                },
                            )
                        }
                }
                SwitchPreference(
                    title = "文字阴影",
                    summary = "为文字添加柔和投影",
                    checked = fs.shadowOn,
                    onCheckedChange = { checked ->
                        updateEventFresh { it.copy(fontShadow = checked) }
                    },
                )
                Column {
                        OverlayDropdownPreference(
                            title = "阴影颜色",
                            summary = if (fs.shadowOn) "自定义时在下方色板中选色" else "请先开启文字阴影",
                            enabled = fs.shadowOn,
                            items = ShadowColorItems,
                            selectedIndex = fs.shadowColorIdx,
                            renderInRootScaffold = false,
                            onSelectedIndexChange = { index ->
                                updateEventFresh { it.copy(shadowColor = index) }
                            },
                        )
                        AnimatedVisibility(
                            visible = fs.shadowOn && fs.shadowColorIdx == 3,
                            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                            exit = shrinkVertically(tween(200)) + fadeOut(tween(200)),
                        ) {
                            ColorPalette(
                                color = fs.shadowColorCustom,
                                onColorChanged = { c ->
                                    updateEventFresh {
                                        it.copy(shadowColorCustom = c.toArgb().toLong())
                                    }
                                },
                            )
                        }
                        SliderPreference(
                            title = "阴影模糊",
                            summary = if (!fs.shadowOn) "请先开启文字阴影" else null,
                            enabled = fs.shadowOn,
                            value = liveShadowBlur,
                            onValueChange = {
                                activeSlider = ActiveSlider.FONT_SHADOW_BLUR
                                liveShadowBlur = it
                            },
                            valueRange = 0f..20f,
                            valueText = "${liveShadowBlur.toInt()} dp",
                            onValueChangeFinished = {
                                activeSlider = null
                                updateEventFresh { it.copy(shadowBlur = liveShadowBlur) }
                            },
                        )
                        SliderPreference(
                            title = "阴影浓度",
                            summary = if (!fs.shadowOn) "请先开启文字阴影" else null,
                            enabled = fs.shadowOn,
                            value = liveShadowAlpha,
                            onValueChange = {
                                activeSlider = ActiveSlider.FONT_SHADOW_ALPHA
                                liveShadowAlpha = it
                            },
                            valueRange = 0f..1f,
                            valueText = "${(liveShadowAlpha * 100).toInt()}%",
                            onValueChangeFinished = {
                                activeSlider = null
                                updateEventFresh { it.copy(shadowAlpha = liveShadowAlpha) }
                            },
                        )
                }
            }
        }
    }
}

/** Full-width tappable row for background-mode selection (with check mark). */
@Composable
private fun BgModeRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    RadioButtonPreference(
        title = label,
        selected = selected,
        onClick = onClick,
        radioButtonLocation = RadioButtonLocation.End,
        startAction = {
            Icon(imageVector = icon, contentDescription = null)
        },
    )
}

/**
 * Circular action button with a label below it. When [liquidBackdrop] is set
 * (Liquid Glass app style), the circle becomes a refracting glass lens;
 * otherwise when [glassBackdrop] is set it becomes frosted glass (official
 * textureBlur) instead of solid surfaceContainer.
 */
@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    onCardText: Color,
    iconColor: Color,
    glassBackdrop: LayerBackdrop?,
    glassBlend: List<BlendColorEntry>,
    blurRadius: Float,
    liquidBackdrop: LiquidBackdrop?,
    liquidTint: Color,
    fallbackContainer: Color,
    fallbackContent: Color,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    // The clickable sits on the clipped circular icon container, so both the
    // ripple and the long-press highlight are bounded to the circle shape
    // instead of the whole column (rectangular box).
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .then(
                    when {
                        liquidBackdrop != null -> Modifier.liquidGlass(
                            backdrop = liquidBackdrop,
                            // Percent-rounded CornerBasedShape — supported by
                            // the lens effect (plain CircleShape is an oval).
                            shape = RoundedCornerShape(50),
                            blurRadius = (blurRadius * 0.25f).dp,
                            tint = liquidTint,
                            lensHeight = 10.dp,
                            lensAmount = 14.dp,
                        )
                        glassBackdrop != null -> Modifier.textureBlur(
                            backdrop = glassBackdrop,
                            shape = CircleShape,
                            blurRadius = blurRadius,
                            noiseCoefficient = BlurDefaults.NoiseCoefficient,
                            colors = BlurDefaults.blurColors(blendColors = glassBlend),
                        )
                        else -> Modifier.background(fallbackContainer)
                    }
                )
                .clickable(onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onClick()
                }),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (glassBackdrop != null || liquidBackdrop != null) iconColor
                else fallbackContent,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            color = if (glassBackdrop != null || liquidBackdrop != null) onCardText
            else fallbackContent,
            style = MiuixTheme.textStyles.footnote1,
        )
    }
}

/** Average perceptual luminance (0..1) of a bitmap, stride-sampled. */
private fun avgLuminance(bitmap: Bitmap): Float {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return 0f
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    val step = maxOf(1, pixels.size / 10000)
    var sum = 0f
    var count = 0
    var index = 0
    while (index < pixels.size) {
        val p = pixels[index]
        val r = (p shr 16 and 0xFF) / 255f
        val g = (p shr 8 and 0xFF) / 255f
        val b = (p and 0xFF) / 255f
        sum += 0.2126f * r + 0.7152f * g + 0.0722f * b
        count++
        index += step
    }
    return if (count == 0) 0f else sum / count
}

/**
 * Scale the fully rendered scene as a whole, keeping its viewport/crop and
 * blur-to-content ratio. Only the signature is added using software Canvas;
 * copying to ARGB_8888 first also handles hardware-backed snapshots safely.
 */
internal fun createShareBitmap(
    snapshot: Bitmap,
    signatureColor: Int,
    signatureSizePx: Float,
    signatureBottomPx: Float,
): Bitmap {
    val outputWidth = minOf(1080, snapshot.width)
    val scale = outputWidth.toFloat() / snapshot.width
    val outputHeight = (snapshot.height * scale).roundToInt().coerceAtLeast(1)
    val software = checkNotNull(snapshot.copy(Bitmap.Config.ARGB_8888, false))
    try {
        val output = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawBitmap(
            software, null,
            android.graphics.RectF(0f, 0f, outputWidth.toFloat(), outputHeight.toFloat()),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = signatureColor
            textSize = signatureSizePx * scale
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT
        }
        canvas.drawText(
            "HyperDay", outputWidth / 2f,
            outputHeight - signatureBottomPx * scale, paint,
        )
        return output
    } finally {
        software.recycle()
    }
}
