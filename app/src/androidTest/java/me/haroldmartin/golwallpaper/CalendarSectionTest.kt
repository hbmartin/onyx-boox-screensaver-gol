package me.haroldmartin.golwallpaper

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import me.haroldmartin.golwallpaper.domain.CalendarOverlaySettings
import me.haroldmartin.golwallpaper.domain.CalendarSource
import me.haroldmartin.golwallpaper.ui.CalendarSection
import me.haroldmartin.golwallpaper.ui.CalendarSectionCallbacks
import me.haroldmartin.golwallpaper.ui.theme.GoLWallpaperTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun confirmingCommitsTheLastCalendar() = selectLastCalendar(confirm = true)

    @Test
    fun cancellingDiscardsTheLastCalendar() = selectLastCalendar(confirm = false)

    private fun selectLastCalendar(confirm: Boolean) {
        val sources = List(50) { index ->
            CalendarSource(
                id = index.toLong(),
                displayName = "Calendar $index",
                accountName = "person$index@example.com",
                isPrimary = index == 0,
            )
        }
        val open = mutableStateOf(true)
        var committed = setOf(7L)
        val draft = mutableStateOf(committed)
        var confirmed = 0
        var dismissed = 0
        composeRule.setContent {
            GoLWallpaperTheme {
                CalendarSection(
                    settings = CalendarOverlaySettings(),
                    uiState = CalendarUiState(
                        sources = sources,
                        draftSelectedIds = draft.value,
                        isPickerVisible = open.value,
                    ),
                    callbacks = CalendarSectionCallbacks(
                        onPermissionResult = {},
                        onOpenPicker = {},
                        onDisable = {},
                        onSettingsChange = {},
                        onToggleDraft = { id ->
                            draft.value = if (id in draft.value) draft.value - id else draft.value + id
                        },
                        onConfirmPicker = {
                            committed = draft.value
                            confirmed++
                            open.value = false
                        },
                        onDismissPicker = {
                            dismissed++
                            open.value = false
                        },
                    ),
                )
            }
        }
        composeRule.onNode(hasScrollToIndexAction()).performScrollTo().performScrollToIndex(sources.lastIndex)
        composeRule.onNodeWithText("person49@example.com").assertIsDisplayed()
        composeRule.onNodeWithText("Calendar 49").assertIsDisplayed().performClick().assertIsOn()
        composeRule.onNodeWithText(if (confirm) "Done" else "Cancel").performScrollTo().performClick()
        composeRule.onNodeWithText("Calendar 49").assertDoesNotExist()
        composeRule.runOnIdle {
            assertEquals(if (confirm) 1 else 0, confirmed)
            assertEquals(if (confirm) 0 else 1, dismissed)
            assertEquals(if (confirm) setOf(7L, 49L) else setOf(7L), committed)
        }
    }

    @Test
    fun enabledOverlayShowsSelectedCalendars() {
        composeRule.setContent {
            GoLWallpaperTheme {
                CalendarSection(
                    settings = CalendarOverlaySettings(
                        isEnabled = true,
                        selectedCalendarIds = setOf(7, 8),
                    ),
                    uiState = CalendarUiState(
                        sources = listOf(
                            CalendarSource(
                                id = 7,
                                displayName = "Work",
                                accountName = "person@example.com",
                                isPrimary = true,
                            ),
                            CalendarSource(
                                id = 8,
                                displayName = "Personal",
                                accountName = "person@example.com",
                                isPrimary = false,
                            ),
                        ),
                    ),
                    callbacks = CalendarSectionCallbacks(
                        onPermissionResult = {},
                        onOpenPicker = {},
                        onDisable = {},
                        onSettingsChange = {},
                        onToggleDraft = {},
                        onConfirmPicker = {},
                        onDismissPicker = {},
                    ),
                )
            }
        }

        composeRule.onNodeWithText("Calendar overlay").performClick()

        composeRule.onAllNodesWithText("Selected calendars:").assertCountEquals(0)
        composeRule.onNodeWithText("Work, Personal").assertIsDisplayed().assertHasClickAction()
        composeRule.onAllNodesWithText("Choose calendars").assertCountEquals(0)
    }

    @Test
    fun disabledOverlayCollapsedHidesStatusIndicator() {
        composeRule.setContent {
            GoLWallpaperTheme {
                CalendarSection(
                    settings = CalendarOverlaySettings(
                        isEnabled = false,
                        selectedCalendarIds = setOf(7),
                    ),
                    uiState = CalendarUiState(
                        sources = listOf(
                            CalendarSource(
                                id = 7,
                                displayName = "Work",
                                accountName = "person@example.com",
                                isPrimary = true,
                            ),
                        ),
                    ),
                    callbacks = emptyCallbacks(),
                )
            }
        }

        composeRule.onNodeWithText("Calendar overlay").assertIsDisplayed()
        composeRule.onAllNodesWithText("On").assertCountEquals(0)
        composeRule.onAllNodesWithText("Work").assertCountEquals(0)
    }

    @Test
    fun enabledOverlayCollapsedShowsStatusAndSelectedCalendars() {
        composeRule.setContent {
            GoLWallpaperTheme {
                CalendarSection(
                    settings = CalendarOverlaySettings(
                        isEnabled = true,
                        selectedCalendarIds = setOf(7, 8),
                    ),
                    uiState = CalendarUiState(
                        sources = listOf(
                            CalendarSource(
                                id = 7,
                                displayName = "Work",
                                accountName = "person@example.com",
                                isPrimary = true,
                            ),
                            CalendarSource(
                                id = 8,
                                displayName = "Personal",
                                accountName = "person@example.com",
                                isPrimary = false,
                            ),
                        ),
                    ),
                    callbacks = emptyCallbacks(),
                )
            }
        }

        composeRule.onNodeWithText("On").assertIsDisplayed()
        composeRule.onNodeWithText("Work, Personal").assertIsDisplayed()

        composeRule.onNodeWithText("Calendar overlay").performClick()
        composeRule.onAllNodesWithText("On").assertCountEquals(0)
        composeRule.onNodeWithText("Work, Personal").assertIsDisplayed().assertHasClickAction()

        composeRule.onNodeWithText("Calendar overlay").performClick()
        composeRule.onNodeWithText("On").assertIsDisplayed()
        composeRule.onNodeWithText("Work, Personal").assertIsDisplayed()
    }

    @Test
    fun enabledOverlayCollapsedWithoutLoadedSourcesShowsOnBadge() {
        composeRule.setContent {
            GoLWallpaperTheme {
                CalendarSection(
                    settings = CalendarOverlaySettings(
                        isEnabled = true,
                        selectedCalendarIds = setOf(7),
                    ),
                    uiState = CalendarUiState(),
                    callbacks = emptyCallbacks(),
                )
            }
        }

        composeRule.onNodeWithText("Calendar overlay").assertIsDisplayed()
        composeRule.onNodeWithText("On").assertIsDisplayed()
    }

    private fun emptyCallbacks() = CalendarSectionCallbacks(
        onPermissionResult = {},
        onOpenPicker = {},
        onDisable = {},
        onSettingsChange = {},
        onToggleDraft = {},
        onConfirmPicker = {},
        onDismissPicker = {},
    )
}
