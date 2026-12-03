package com.nuvio.app.features.home.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.LocalLandscapeBrowsing

@Composable
internal fun homeSectionHorizontalPaddingForWidth(maxWidthDp: Float): Dp =
    when {
        LocalLandscapeBrowsing.current -> 12.dp
        maxWidthDp >= 1440f -> 32.dp
        maxWidthDp >= 1024f -> 28.dp
        maxWidthDp >= 768f -> 24.dp
        else -> 16.dp
    }