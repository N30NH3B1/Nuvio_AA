package com.nuvio.app.core.ui

import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.mutableStateOf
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
    fun landscapeMovesScrollableActionsToEitherDriverSide() {
        var selected: Int? = null
        val driverSide = mutableStateOf(LandscapeDriverSide.Left)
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
                    driverSide = driverSide.value,
                )
            }
        }

        fun titleBounds() = compose.onNodeWithText("Episode preview").getUnclippedBoundsInRoot()
        fun actionBounds() = compose.onNodeWithText("Action 0").getUnclippedBoundsInRoot()
        assertTrue(actionBounds().right < titleBounds().left)

        compose.runOnIdle { driverSide.value = LandscapeDriverSide.Right }
        assertTrue(titleBounds().right < actionBounds().left)

        compose.onNodeWithText("Action 7").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(7, selected) }
    }
}
