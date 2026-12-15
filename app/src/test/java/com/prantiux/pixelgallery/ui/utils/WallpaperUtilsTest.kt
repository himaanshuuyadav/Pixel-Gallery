package com.prantiux.pixelgallery.ui.utils

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperUtilsTest {

    @Test
    fun selectPreferredSystemPackageIndex_prefersPixelWallpaperAndStyleOverPhotos() {
        val candidates = listOf(
            WallpaperCandidateMeta(
                packageName = "com.google.android.apps.photos",
                action = WallpaperUtils.ACTION_CROP_AND_SET_WALLPAPER,
                isSystemApp = true
            ),
            WallpaperCandidateMeta(
                packageName = "com.google.android.apps.wallpaper",
                action = Intent.ACTION_ATTACH_DATA,
                isSystemApp = true
            ),
            WallpaperCandidateMeta(
                packageName = "com.google.android.apps.wallpaper",
                action = WallpaperUtils.ACTION_CROP_AND_SET_WALLPAPER,
                isSystemApp = true
            )
        )

        assertEquals(2, WallpaperUtils.selectPreferredSystemPackageIndex(candidates))
    }

    @Test
    fun selectFallbackSystemAppIndex_skipsDeprioritizedGalleryWhenOtherSystemAppExists() {
        val candidates = listOf(
            WallpaperCandidateMeta(
                packageName = "com.google.android.apps.photos",
                action = WallpaperUtils.ACTION_CROP_AND_SET_WALLPAPER,
                isSystemApp = true
            ),
            WallpaperCandidateMeta(
                packageName = "com.custom.oem.wallpapercropper",
                action = Intent.ACTION_ATTACH_DATA,
                isSystemApp = true
            )
        )

        assertEquals(1, WallpaperUtils.selectFallbackSystemAppIndex(candidates))
    }

    @Test
    fun selectPreferredSystemPackageIndex_returnsMinusOneWhenNoKnownSystemPickerMatches() {
        val candidates = listOf(
            WallpaperCandidateMeta(
                packageName = "com.example.thirdparty.editor",
                action = Intent.ACTION_ATTACH_DATA,
                isSystemApp = false
            )
        )

        assertEquals(-1, WallpaperUtils.selectPreferredSystemPackageIndex(candidates))
        assertEquals(-1, WallpaperUtils.selectFallbackSystemAppIndex(candidates))
    }

    @Test
    fun selectModernSystemPackageIndex_ignoresLegacyCropperWhenDressroomOrModernMissing() {
        val candidates = listOf(
            WallpaperCandidateMeta(
                packageName = "com.android.wallpapercropper",
                action = WallpaperUtils.ACTION_CROP_AND_SET_WALLPAPER,
                isSystemApp = true
            ),
            WallpaperCandidateMeta(
                packageName = "com.sec.android.app.wallpapercropper",
                action = Intent.ACTION_ATTACH_DATA,
                isSystemApp = true
            )
        )

        assertEquals(-1, WallpaperUtils.selectModernSystemPackageIndex(candidates))
    }

    @Test
    fun selectPreferredSystemPackageIndex_prefersSamsungDressroomOverLegacyCropper() {
        val candidates = listOf(
            WallpaperCandidateMeta(
                packageName = "com.android.wallpapercropper",
                action = WallpaperUtils.ACTION_CROP_AND_SET_WALLPAPER,
                isSystemApp = true
            ),
            WallpaperCandidateMeta(
                packageName = "com.samsung.android.app.dressroom",
                action = WallpaperUtils.ACTION_CROP_AND_SET_WALLPAPER,
                isSystemApp = true
            )
        )

        assertEquals(1, WallpaperUtils.selectPreferredSystemPackageIndex(candidates))
    }
}
