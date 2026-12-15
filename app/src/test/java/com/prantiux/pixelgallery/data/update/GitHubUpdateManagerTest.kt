package com.prantiux.pixelgallery.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdateManagerTest {

    @Test
    fun isNewerVersion_detectsMajorMinorPatchIncreases() {
        assertTrue(GitHubUpdateManager.isNewerVersion("v2.0.0", "1.9.9"))
        assertTrue(GitHubUpdateManager.isNewerVersion("1.2.0", "1.1.9"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(GitHubUpdateManager.isNewerVersion("V1.1", "1.0"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.1.1", "1.1"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2", "1.1.1"))
        assertTrue(GitHubUpdateManager.isNewerVersion("1.0.1", "1.0"))
    }

    @Test
    fun isNewerVersion_returnsFalseForSameOrOlderVersions() {
        assertFalse(GitHubUpdateManager.isNewerVersion("v1.0", "1.0"))
        assertFalse(GitHubUpdateManager.isNewerVersion("v1.0.0", "1.0"))
        assertFalse(GitHubUpdateManager.isNewerVersion("0.9.9", "1.0"))
        assertFalse(GitHubUpdateManager.isNewerVersion("1.1.0", "1.2.0"))
    }

    @Test
    fun isNewerVersion_handlesPrereleaseAndBuildMetadata() {
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.0", "1.2.0-beta.1"))
        assertFalse(GitHubUpdateManager.isNewerVersion("v1.2.0-rc1", "1.2.0"))
        assertFalse(GitHubUpdateManager.isNewerVersion("v1.2.0-beta.2", "1.2.0-beta.1"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.1-beta.1+42", "1.2.0+10"))
    }

    @Test
    fun isNewerVersion_rejectsBlankTags() {
        assertFalse(GitHubUpdateManager.isNewerVersion("", "1.0"))
        assertFalse(GitHubUpdateManager.isNewerVersion("v", "1.0"))
        assertFalse(GitHubUpdateManager.isNewerVersion("   ", "1.0"))
    }

    @Test
    fun pickApkAsset_prefersNonDebugApkOverDebugOrOtherFiles() {
        val checksum = GitHubAsset("checksums.txt", "https://example.com/checksums.txt", 128L, "text/plain")
        val debugApk = GitHubAsset("PixelGallery-debug.apk", "https://example.com/debug.apk", 12_000_000L, "application/vnd.android.package-archive")
        val releaseApk = GitHubAsset("PixelGallery-v1.1-release.apk", "https://example.com/release.apk", 10_000_000L, "application/vnd.android.package-archive")

        assertEquals(releaseApk, GitHubUpdateManager.pickApkAsset(listOf(checksum, debugApk, releaseApk)))
        assertEquals(debugApk, GitHubUpdateManager.pickApkAsset(listOf(checksum, debugApk)))
        assertNull(GitHubUpdateManager.pickApkAsset(listOf(checksum)))
        assertNull(GitHubUpdateManager.pickApkAsset(emptyList()))
    }
}
