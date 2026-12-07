// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.chayewuu.hypermatter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Shared ordinary-bar material: 25dp backdrop blur and an 80% theme surface
 * scrim. The recorded content is a sibling of this bar, never its controls.
 *
 * Usage pattern:
 * ```
 * val backdrop = rememberBlurBackdrop()
 * Scaffold(
 *     topBar = {
 *         BlurredBar(backdrop) {
 *             SmallTopAppBar(title = ..., color = if (backdrop != null) Color.Transparent else surface)
 *         }
 *     },
 * ) { padding ->
 *     Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
 *         // scrollable content that slides under the bar
 *     }
 * }
 * ```
 */
@Composable
fun rememberBlurBackdrop(): LayerBackdrop? {
    if (!isRuntimeShaderSupported()) return null
    val surfaceColor = MiuixTheme.colorScheme.surface
    return rememberLayerBackdrop(backgroundColor = surfaceColor)
}

/**
 * Paints only the backdrop behind the bar, including its status-bar inset.
 * Content must be recorded into [backdrop] via `Modifier.layerBackdrop`.
 * A solid theme surface is used when backdrop effects are unavailable.
 */
@Composable
fun BlurredBar(
    backdrop: LayerBackdrop?,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = if (backdrop != null) {
            Modifier.progressiveTextureBlur(
                backdrop = backdrop,
                shape = RectangleShape,
                gradient = ProgressiveBlur.Top.copy(curve = 2.2f),
                blurRadius = 25f,
                colors = BlurDefaults.blurColors(
                    blendColors = listOf(
                        BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(0.3f)),
                    ),
                ),
            )
        } else {
            Modifier.background(MiuixTheme.colorScheme.surface)
        },
    ) {
        content()
    }
}
