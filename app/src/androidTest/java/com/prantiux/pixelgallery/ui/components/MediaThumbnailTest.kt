package com.prantiux.pixelgallery.ui.components

import android.net.Uri
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.prantiux.pixelgallery.model.MediaItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumentation UI tests for MediaThumbnail badges and selection states.
 */
@RunWith(AndroidJUnit4::class)
class MediaThumbnailTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun videoThumbnail_showsVideoDurationPill() {
        val videoItem = MediaItem(
            id = 1L,
            uri = Uri.parse("content://test/video"),
            displayName = "test.mp4",
            bucketId = "test",
            bucketName = "Test",
            dateAdded = System.currentTimeMillis(),
            size = 1024L,
            mimeType = "video/mp4",
            duration = 125000L, // 2:05
            isVideo = true,
            isFavorite = false
        )

        composeTestRule.setContent {
            MediaThumbnail(
                item = videoItem,
                isSelected = false,
                isSelectionMode = false,
                shape = RoundedCornerShape(4.dp),
                onClick = {},
                onLongClick = {},
                showFavorite = true
            )
        }

        composeTestRule.onNodeWithText("2:05").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Video").assertIsDisplayed()
    }

    @Test
    fun imageThumbnail_doesNotShowVideoPill() {
        val imageItem = MediaItem(
            id = 2L,
            uri = Uri.parse("content://test/image"),
            displayName = "test.jpg",
            bucketId = "test",
            bucketName = "Test",
            dateAdded = System.currentTimeMillis(),
            size = 1024L,
            mimeType = "image/jpeg",
            duration = 0L,
            isVideo = false,
            isFavorite = false
        )

        composeTestRule.setContent {
            MediaThumbnail(
                item = imageItem,
                isSelected = false,
                isSelectionMode = false,
                shape = RoundedCornerShape(4.dp),
                onClick = {},
                onLongClick = {},
                showFavorite = true
            )
        }

        composeTestRule.onNodeWithContentDescription("Video").assertDoesNotExist()
    }

    @Test
    fun favoriteThumbnail_showsGoldStar() {
        val favoriteItem = MediaItem(
            id = 3L,
            uri = Uri.parse("content://test/favorite"),
            displayName = "favorite.jpg",
            bucketId = "test",
            bucketName = "Test",
            dateAdded = System.currentTimeMillis(),
            size = 1024L,
            mimeType = "image/jpeg",
            duration = 0L,
            isVideo = false,
            isFavorite = true
        )

        composeTestRule.setContent {
            MediaThumbnail(
                item = favoriteItem,
                isSelected = false,
                isSelectionMode = false,
                shape = RoundedCornerShape(4.dp),
                onClick = {},
                onLongClick = {},
                showFavorite = true
            )
        }

        composeTestRule.onNodeWithContentDescription("Favorited").assertIsDisplayed()
    }

    @Test
    fun selectionMode_unselected_showsEmptyCheckmark() {
        val item = MediaItem(
            id = 4L,
            uri = Uri.parse("content://test/item"),
            displayName = "test.jpg",
            bucketId = "test",
            bucketName = "Test",
            dateAdded = System.currentTimeMillis(),
            size = 1024L,
            mimeType = "image/jpeg",
            duration = 0L,
            isVideo = false,
            isFavorite = false
        )

        composeTestRule.setContent {
            MediaThumbnail(
                item = item,
                isSelected = false,
                isSelectionMode = true,
                shape = RoundedCornerShape(4.dp),
                onClick = {},
                onLongClick = {},
                showFavorite = true
            )
        }

        composeTestRule.onNodeWithContentDescription("Selected").assertDoesNotExist()
    }

    @Test
    fun selectionMode_selected_showsFilledCheckmark() {
        val item = MediaItem(
            id = 5L,
            uri = Uri.parse("content://test/selected"),
            displayName = "selected.jpg",
            bucketId = "test",
            bucketName = "Test",
            dateAdded = System.currentTimeMillis(),
            size = 1024L,
            mimeType = "image/jpeg",
            duration = 0L,
            isVideo = false,
            isFavorite = false
        )

        composeTestRule.setContent {
            MediaThumbnail(
                item = item,
                isSelected = true,
                isSelectionMode = true,
                shape = RoundedCornerShape(4.dp),
                onClick = {},
                onLongClick = {},
                showFavorite = true
            )
        }

        composeTestRule.onNodeWithContentDescription("Selected").assertIsDisplayed()
    }

    @Test
    fun selectionMode_hidesFavoriteStar() {
        val favoriteItem = MediaItem(
            id = 6L,
            uri = Uri.parse("content://test/fav-select"),
            displayName = "fav.jpg",
            bucketId = "test",
            bucketName = "Test",
            dateAdded = System.currentTimeMillis(),
            size = 1024L,
            mimeType = "image/jpeg",
            duration = 0L,
            isVideo = false,
            isFavorite = true
        )

        composeTestRule.setContent {
            MediaThumbnail(
                item = favoriteItem,
                isSelected = false,
                isSelectionMode = true,
                shape = RoundedCornerShape(4.dp),
                onClick = {},
                onLongClick = {},
                showFavorite = true
            )
        }

        composeTestRule.onNodeWithContentDescription("Favorited").assertDoesNotExist()
    }
}
