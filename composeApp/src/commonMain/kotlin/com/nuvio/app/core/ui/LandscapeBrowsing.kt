package com.nuvio.app.core.ui

import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

internal enum class LandscapeDriverSide(val rowDirection: LayoutDirection) {
    Left(LayoutDirection.Ltr),
    Right(LayoutDirection.Rtl),
    ;

    companion object {
        fun fromKey(key: String?): LandscapeDriverSide =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: Left
    }
}

internal val LocalLandscapeBrowsing = staticCompositionLocalOf { false }
internal val LocalLandscapeDriverSide = staticCompositionLocalOf { LandscapeDriverSide.Left }

@Composable
internal fun backRowDirection(hasBack: Boolean = true): LayoutDirection =
    if (hasBack && LocalLandscapeBrowsing.current) LocalLandscapeDriverSide.current.rowDirection
    else LocalLayoutDirection.current

@Composable
internal fun Modifier.placeLandscapeBack(): Modifier {
    if (!LocalLandscapeBrowsing.current) return this
    val edge = if (LocalLandscapeDriverSide.current == LandscapeDriverSide.Right) AbsoluteAlignment.Right else AbsoluteAlignment.Left
    return fillMaxWidth().wrapContentWidth(edge)
}

// Order the panes independently of the direction used to render their contents.
@Composable
internal fun OrderedLandscapeRow(
    direction: LayoutDirection,
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    content: @Composable RowScope.() -> Unit,
) {
    val contentDirection = LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        Row(
            modifier = modifier,
            horizontalArrangement = horizontalArrangement,
            verticalAlignment = verticalAlignment,
        ) {
            val rowScope = this
            CompositionLocalProvider(LocalLayoutDirection provides contentDirection) {
                rowScope.content()
            }
        }
    }
}

internal fun isLandscapeBrowsingWindow(width: Dp, height: Dp): Boolean =
    width >= 480.dp && height > 0.dp && width > height

@Composable
internal fun Modifier.landscapeBrowsingInsets(): Modifier =
    if (LocalLandscapeBrowsing.current) {
        windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
    } else {
        this
    }
