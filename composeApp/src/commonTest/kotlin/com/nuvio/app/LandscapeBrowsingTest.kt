package com.nuvio.app

import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.PosterCardStyleUiState
import com.nuvio.app.core.ui.compactForLandscape
import com.nuvio.app.core.ui.isLandscapeBrowsingWindow
import com.nuvio.app.features.home.components.continueWatchingLandscapeCardWidth
import com.nuvio.app.features.home.components.homeHeroLayout
import com.nuvio.app.features.home.components.landscapePosterGridColumnCount
import com.nuvio.app.features.home.components.rememberContinueWatchingLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LandscapeBrowsingTest {
    @Test
    fun layoutSwitchesWithTheAvailableWindow() {
        assertTrue(isLandscapeBrowsingWindow(640.dp, 320.dp))
        assertTrue(isLandscapeBrowsingWindow(840.dp, 560.dp))
        assertFalse(isLandscapeBrowsingWindow(320.dp, 640.dp))
        assertFalse(isLandscapeBrowsingWindow(640.dp, 640.dp))
        assertFalse(isLandscapeBrowsingWindow(460.dp, 300.dp))
    }

    @Test
    fun railDoesNotUndoShortViewportHeroSizing() {
        val layout = homeHeroLayout(maxWidthDp = 480f, viewportHeightDp = 360f, landscapeBrowsing = true)
        assertTrue(layout.isTablet)
        assertEquals(216f, layout.heroHeight.value, 0.001f)
    }

    @Test
    fun compactCardsKeepTheirArtworkProportionsAndUseTheAvailableWidth() {
        val style = PosterCardStyleUiState(widthDp = 126, heightDp = 189, hideLabelsEnabled = true)
        val compactStyle = style.compactForLandscape()
        assertEquals(style.copy(widthDp = 84, heightDp = 126), compactStyle)
        val smallerStyle = style.copy(widthDp = 72, heightDp = 108)
        assertEquals(smallerStyle, smallerStyle.compactForLandscape())
        assertTrue(continueWatchingLandscapeCardWidth(compactStyle.widthDp) in 140.dp..170.dp)

        val layout = rememberContinueWatchingLayout(584f, compactStyle, landscapeBrowsing = true)
        assertEquals(100.dp, layout.wideCardHeight)
        assertEquals(84.dp, layout.posterCardWidth)
        assertEquals(120.dp, rememberContinueWatchingLayout(390f, style).wideCardHeight)
        assertEquals(5, landscapePosterGridColumnCount(584.dp))
        assertEquals(8, landscapePosterGridColumnCount(824.dp))
    }
}
