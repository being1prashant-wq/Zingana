package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.data.local.WidgetConfigEntity
import com.example.domain.WidgetClickActionType
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeUiState
import com.example.ui.theme.InvisiblePhotoWidgetTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class HomeScreenComposeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `home screen renders empty state cleanly`() {
        composeTestRule.setContent {
            InvisiblePhotoWidgetTheme {
                HomeScreen(
                    uiState = HomeUiState(widgets = emptyList()),
                    onAddNewWidget = {},
                    onEditWidget = {},
                    onPinWidget = {},
                    onRequestDelete = {},
                    onConfirmDelete = {},
                    onDismissDelete = {},
                    onDismissMessage = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_widget_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("empty_add_widget_button").assertIsDisplayed()
    }

    @Test
    fun `home screen displays internal custom name and click action summary`() {
        val sample = WidgetConfigEntity(
            id = 42L,
            appWidgetId = 1001,
            customName = "My Music",
            sourceImagePath = "/tmp/src.png",
            croppedImagePath = "/tmp/crop.png",
            gridCols = 2,
            gridRows = 2,
            cornerRadiusDp = 24,
            clickActionType = WidgetClickActionType.OPEN_APP.storageValue,
            clickTargetPackage = "com.spotify.music",
            clickTargetLabel = "Spotify",
        )
        composeTestRule.setContent {
            InvisiblePhotoWidgetTheme {
                HomeScreen(
                    uiState = HomeUiState(widgets = listOf(sample)),
                    onAddNewWidget = {},
                    onEditWidget = {},
                    onPinWidget = {},
                    onRequestDelete = {},
                    onConfirmDelete = {},
                    onDismissDelete = {},
                    onDismissMessage = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("widget_card_42").assertIsDisplayed()
        composeTestRule.onNodeWithText("My Music").assertIsDisplayed()
        composeTestRule.onNodeWithText("Opens Spotify").assertIsDisplayed()
    }
}
