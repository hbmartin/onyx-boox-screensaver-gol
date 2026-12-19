package me.haroldmartin.golwallpaper

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.haroldmartin.golwallpaper.domain.CUSTOM_STARTING_PATTERN
import me.haroldmartin.golwallpaper.ui.PatternPicker
import me.haroldmartin.golwallpaper.ui.theme.GoLWallpaperTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PatternPickerTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun correctsAndAppliesAPatternInsideVerticallyScrollableParent() {
        val selections = mutableListOf<Pair<String?, String?>>()
        composeRule.setContent {
            GoLWallpaperTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    PatternPicker(selectedPattern = null) { value, name -> selections.add(value to name) }
                }
            }
        }

        composeRule.onNodeWithText("Reset Starting Pattern: Random Noise")
            .assertIsDisplayed().assertHasClickAction().performClick()
        composeRule.onNodeWithText("Reset Starting Pattern").assertIsDisplayed()
        composeRule.onNodeWithText("Random Noise").assertIsDisplayed()

        val input = composeRule.onNode(hasSetTextAction())
        val apply = composeRule.onNodeWithText("Apply Pasted Pattern")
        input.performScrollTo().performTextReplacement("AZA")
        apply.performScrollTo().performClick()
        assertEquals("Not a valid RLE pattern", input.fetchSemanticsNode().config[SemanticsProperties.Error])
        composeRule.runOnIdle { assertEquals(0, selections.size) }

        val pattern = "bob\$2bo\$3o!"
        input.performScrollTo().performTextReplacement(pattern)
        assertFalse(input.fetchSemanticsNode().config.contains(SemanticsProperties.Error))
        apply.performScrollTo().performClick()
        composeRule.onNodeWithText("Reset Starting Pattern").assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(listOf(pattern to CUSTOM_STARTING_PATTERN), selections) }
    }
}
