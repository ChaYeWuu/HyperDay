package com.chayewuu.hypermatter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** One theme-owned accent treatment for every category; names carry identity. */
@Composable
fun CategoryTag(name: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(MiuixTheme.colorScheme.tertiaryContainer, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = name,
            color = MiuixTheme.colorScheme.onTertiaryContainer,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}
