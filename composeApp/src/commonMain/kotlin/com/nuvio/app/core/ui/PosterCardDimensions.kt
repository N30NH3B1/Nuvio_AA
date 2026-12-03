package com.nuvio.app.core.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal fun PosterCardStyleUiState.compactForLandscape(): PosterCardStyleUiState {
    val width = widthDp.coerceAtMost(84)
    return copy(
        widthDp = width,
        heightDp = (heightDp * (width.toFloat() / widthDp)).roundToInt(),
    )
}

internal const val PosterLandscapeAspectRatio = 1.77f
private const val PosterLandscapeWidthScale = 180f / 110f

internal fun landscapePosterWidth(basePosterWidthDp: Int): Dp =
    (basePosterWidthDp * PosterLandscapeWidthScale).dp

internal fun landscapePosterHeightForWidth(width: Dp): Dp =
    (width.value / PosterLandscapeAspectRatio).dp
