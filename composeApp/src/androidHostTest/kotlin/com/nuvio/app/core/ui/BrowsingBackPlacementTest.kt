package com.nuvio.app.core.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material3.Text
import com.nuvio.app.features.settings.TabletPageHeader
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w640dp-h320dp-land")
class BrowsingBackPlacementTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun headersAndStandaloneButtonsTrackThePhysicalDriverSide() {
        val side = mutableStateOf(LandscapeDriverSide.Right)
        val browsing = mutableStateOf(true)
        var presses = 0

        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(
                    LocalLandscapeBrowsing provides browsing.value,
                    LocalLandscapeDriverSide provides side.value,
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                ) {
                    Column(Modifier.size(640.dp, 320.dp)) {
                        NuvioScreenHeader(title = "Party", onBack = { presses++ }) {
                            Text("Action")
                        }
                        TabletPageHeader(title = "Layout", showBack = true, onBack = { presses++ })
                        NuvioBackButton(onClick = { presses++ }, modifier = Modifier.placeLandscapeBack())
                    }
                }
            }
        }

        val buttons = compose.onAllNodesWithContentDescription("Back")
        fun checkPlacement(right: Boolean) {
            buttons.assertCountEquals(3)
            for (index in 0..2) {
                val bounds = buttons[index].getUnclippedBoundsInRoot()
                assertTrue(if (right) bounds.left > 320.dp else bounds.right < 320.dp)
                buttons[index].performClick()
            }
        }
        checkPlacement(right = true)
        compose.runOnIdle { side.value = LandscapeDriverSide.Left }
        checkPlacement(right = false)
        compose.runOnIdle { browsing.value = false }
        checkPlacement(right = true)
        compose.runOnIdle { assertEquals(9, presses) }
    }
}
