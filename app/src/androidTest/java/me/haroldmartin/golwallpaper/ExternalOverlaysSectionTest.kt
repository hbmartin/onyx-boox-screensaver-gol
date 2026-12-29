package me.haroldmartin.golwallpaper

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.haroldmartin.golwallpaper.domain.DiscoveredOverlayApp
import me.haroldmartin.golwallpaper.domain.ExternalOverlay
import me.haroldmartin.golwallpaper.domain.ExternalOverlaySettingsUpdate
import me.haroldmartin.golwallpaper.domain.OverlayCorner
import me.haroldmartin.golwallpaper.domain.OverlayRenderMode
import me.haroldmartin.golwallpaper.domain.OverlaySize
import me.haroldmartin.golwallpaper.ui.ExternalOverlaysCallbacks
import me.haroldmartin.golwallpaper.ui.ExternalOverlaysSection
import me.haroldmartin.golwallpaper.ui.theme.GoLWallpaperTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExternalOverlaysSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun collapsedHeaderShowsBadgeAndLabelsOnlyWhenEnabled() {
        val enabled = ExternalOverlay(
            packageName = "com.example.weather",
            slotId = "forecast",
            label = "Weather",
            isEnabled = true,
            hasImage = true,
        )
        val pending = ExternalOverlay(
            packageName = "com.example.reader",
            slotId = "book",
            label = "Reading",
            isEnabled = false,
            hasImage = true,
        )

        composeRule.setContent {
            GoLWallpaperTheme {
                ExternalOverlaysSection(
                    overlays = listOf(enabled, pending),
                    uiState = ExternalOverlaysUiState(
                        appLabels = mapOf(
                            "com.example.weather" to "Weather App",
                            "com.example.reader" to "Reader App",
                        ),
                    ),
                    callbacks = emptyCallbacks(),
                    nowMillis = 10_000L,
                )
            }
        }

        composeRule.onNodeWithText("External overlays").assertIsDisplayed()
        composeRule.onNodeWithText("On").assertIsDisplayed()
        composeRule.onNodeWithText("Weather").assertIsDisplayed()

        composeRule.onNodeWithText("External overlays").performClick()
        composeRule.onAllNodesWithText("On").assertCountEquals(0)
        composeRule.onNodeWithText("Reader App · Pending approval").assertIsDisplayed()
    }

    @Test
    fun userCanEnableStyleAndRemoveOverlayAndRequestDiscoveredAppUpdate() {
        var lastUpdate: ExternalOverlaySettingsUpdate? = null
        var removedCount = 0
        var refreshedPackage: String? = null
        val overlay = ExternalOverlay(
            packageName = "com.example.weather",
            slotId = "forecast",
            label = "Weather",
            isEnabled = true,
            corner = OverlayCorner.TOP_LEFT,
            size = OverlaySize.MEDIUM,
            renderMode = OverlayRenderMode.RGBA,
            hasFrame = true,
            hasImage = true,
        )

        composeRule.setContent {
            GoLWallpaperTheme {
                ExternalOverlaysSection(
                    overlays = listOf(overlay),
                    uiState = ExternalOverlaysUiState(
                        discoveredApps = listOf(
                            DiscoveredOverlayApp(
                                packageName = "com.example.notes",
                                displayName = "Notes",
                            ),
                        ),
                        appLabels = mapOf("com.example.weather" to "Weather App"),
                    ),
                    callbacks = ExternalOverlaysCallbacks(
                        onUpdateOverlay = { _, update -> lastUpdate = update },
                        onRemoveOverlay = { removedCount++ },
                        onRequestOverlayRefresh = {},
                        onRequestAppRefresh = { pkg -> refreshedPackage = pkg },
                    ),
                    nowMillis = 10_000L,
                )
            }
        }

        composeRule.onNodeWithText("External overlays").performClick()
        composeRule.onNodeWithText("Tint to theme").performClick()
        assertEquals(OverlayRenderMode.ALPHA_MASK, lastUpdate?.renderMode)

        composeRule.onNodeWithText("Request update").performClick()
        assertEquals("com.example.notes", refreshedPackage)

        composeRule.onNodeWithContentDescription("Remove overlay").performClick()
        assertTrue(removedCount == 1)
    }

    private fun emptyCallbacks() = ExternalOverlaysCallbacks(
        onUpdateOverlay = { _, _ -> },
        onRemoveOverlay = {},
        onRequestOverlayRefresh = {},
        onRequestAppRefresh = {},
    )
}
