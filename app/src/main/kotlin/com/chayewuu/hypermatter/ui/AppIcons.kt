// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.chayewuu.hypermatter.ui

import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Background
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.HomeButton
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.Months
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Rename
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.Update
import top.yukonga.miuix.kmp.symbol.toImageVector

/**
 * Cached [ImageVector]s materialized from the official Miuix variable symbol
 * set (`miuix-icons-symbol`).
 *
 * Miuix APIs that accept `imageVector` / `icon: ImageVector` (navigation
 * items, top-app-bar actions, menus) need a static vector, so each symbol is
 * converted once here instead of on every recomposition. Names follow the
 * app's semantic usage; `Home`/`Close` map to the upstream `HomeButton`/
 * `Close1` symbols.
 */
object AppIcons {
    // Decode only symbols actually used by a screen, then reuse their vectors.
    val Add: ImageVector by lazy { MiuixIcons.Symbol.Add.toImageVector() }
    val Back: ImageVector by lazy { MiuixIcons.Symbol.Back.toImageVector() }
    val Background: ImageVector by lazy { MiuixIcons.Symbol.Background.toImageVector() }
    val ChevronBackward: ImageVector by lazy { MiuixIcons.Symbol.ChevronBackward.toImageVector() }
    val ChevronForward: ImageVector by lazy { MiuixIcons.Symbol.ChevronForward.toImageVector() }
    val Close: ImageVector by lazy { MiuixIcons.Symbol.Close1.toImageVector() }
    val Delete: ImageVector by lazy { MiuixIcons.Symbol.Delete.toImageVector() }
    val Edit: ImageVector by lazy { MiuixIcons.Symbol.Edit.toImageVector() }
    val GridView: ImageVector by lazy { MiuixIcons.Symbol.GridView.toImageVector() }
    val Home: ImageVector by lazy { MiuixIcons.Symbol.HomeButton.toImageVector() }
    val Image: ImageVector by lazy { MiuixIcons.Symbol.Image.toImageVector() }
    val Months: ImageVector by lazy { MiuixIcons.Symbol.Months.toImageVector() }
    val More: ImageVector by lazy { MiuixIcons.Symbol.More.toImageVector() }
    val Ok: ImageVector by lazy { MiuixIcons.Symbol.Ok.toImageVector() }
    val Rename: ImageVector by lazy { MiuixIcons.Symbol.Rename.toImageVector() }
    val Settings: ImageVector by lazy { MiuixIcons.Symbol.Settings.toImageVector() }
    val Share: ImageVector by lazy { MiuixIcons.Symbol.Share.toImageVector() }
    val Update: ImageVector by lazy { MiuixIcons.Symbol.Update.toImageVector() }
}
