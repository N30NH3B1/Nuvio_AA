package com.nuvio.app.core.ui

import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.chrisbanes.haze.rememberHazeState
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w640dp-h320dp-land")
class PosterZoomActionOverlayTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun landscapePlacesActionsBesideTheTitleAndLetsTheLastActionScrollIntoView() {
        var selected: Int? = null
        compose.setContent {
            NuvioTheme {
                NuvioPosterZoomActionOverlay(
                    imageUrl = null,
                    title = "Episode preview",
                    subtitle = "Season 2, episode 3",
                    anchor = null,
                    actions = List(8) { index ->
                        PosterZoomOverlayAction(Icons.Default.Info, "Action $index") { selected = index }
                    },
                    hazeState = rememberHazeState(),
                    onDismissed = {},
                    landscapeBrowsing = true,
                )
            }
        }

        val title = compose.onNodeWithText("Episode preview").getUnclippedBoundsInRoot()
        val firstAction = compose.onNodeWithText("Action 0").getUnclippedBoundsInRoot()
        assertTrue(title.right < firstAction.left)

        compose.onNodeWithText("Action 7").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(7, selected) }
    }
}
