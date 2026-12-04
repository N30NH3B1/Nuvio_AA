package com.nuvio.app.features.details

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.LandscapeDriverSide
import com.nuvio.app.core.ui.LocalLandscapeBrowsing
import com.nuvio.app.core.ui.LocalLandscapeDriverSide
import com.nuvio.app.core.ui.NuvioTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w640dp-h320dp-land")
class DetailHeaderDriverSideTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun detailBackFollowsTheDriverSideBeforeAndAfterScrolling() {
        val side = mutableStateOf(LandscapeDriverSide.Left)
        val collapsed = mutableStateOf(false)
        var backPresses = 0

        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(
                    LocalLandscapeBrowsing provides true,
                    LocalLandscapeDriverSide provides side.value,
                ) {
                    Box(Modifier.size(640.dp, 320.dp)) {
                        DetailHeaderOverlay(
                            meta = MetaDetails(id = "test", type = "movie", name = "Test title"),
                            isSaved = false,
                            isHeroCollapsed = collapsed,
                            backgroundColor = null,
                            headerBackground = null,
                            onBack = { backPresses++ },
                            onToggleSaved = {},
                        )
                    }
                }
            }
        }

        val back = compose.onNodeWithContentDescription("Back")
        fun backBounds() = back.getUnclippedBoundsInRoot()

        assertTrue(backBounds().right < 320.dp)
        compose.runOnIdle { side.value = LandscapeDriverSide.Right }
        assertTrue(backBounds().left > 320.dp)
        back.performClick()

        compose.runOnIdle { collapsed.value = true }
        assertTrue(backBounds().left > 320.dp)
        compose.runOnIdle { side.value = LandscapeDriverSide.Left }
        assertTrue(backBounds().right < 320.dp)
        back.performClick()
        compose.runOnIdle { assertEquals(2, backPresses) }
    }
}
