package com.nuvio.app.core.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val LocalLandscapeBrowsing = staticCompositionLocalOf { false }

internal fun isLandscapeBrowsingWindow(width: Dp, height: Dp): Boolean =
    width >= 480.dp && height > 0.dp && width > height

@Composable
internal fun Modifier.landscapeBrowsingInsets(): Modifier =
    if (LocalLandscapeBrowsing.current) {
        windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
    } else {
        this
    }
