package com.foldstudio.wallpaper

import com.foldstudio.wallpaper.data.WallpaperRepository
import com.foldstudio.wallpaper.engine.ScreenLockWallpaperMonitor
import com.foldstudio.wallpaper.engine.WallpaperAlignmentRenderer
import com.foldstudio.wallpaper.foldable.FoldPostureMonitor
import com.foldstudio.wallpaper.model.DEFAULT_COLLECTION_ID
import com.foldstudio.wallpaper.model.DeviceDimensionProfile
import com.foldstudio.wallpaper.model.FoldDisplayTarget
import com.foldstudio.wallpaper.model.PictureAlignment
import com.foldstudio.wallpaper.model.RotationScheduleConfig
import com.foldstudio.wallpaper.model.ScaleMode
import com.foldstudio.wallpaper.model.ScreenDimensions
import com.foldstudio.wallpaper.model.WallpaperCollection
import com.foldstudio.wallpaper.model.WallpaperItem
import com.foldstudio.wallpaper.model.navigateAdjacentWallpaper
import com.foldstudio.wallpaper.update.GitHubOtaUpdater
import com.foldstudio.wallpaper.update.GitHubReleaseAsset
import com.foldstudio.wallpaper.update.GitHubReleaseInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WallpaperAlignmentRendererTest {

    @Test
    fun fillMode_horizontalPan_alignsLeftCenterAndRightEdges() {
        // Source 2000x1000 into Z Fold 8 Cover target 1000x2000 -> scale = 2.0, scaledW = 4000, scaledH = 2000
        val srcW = 2000f
        val srcH = 1000f
        val dstW = 1000f
        val dstH = 2000f

        val left = WallpaperAlignmentRenderer.computeTransformParams(
            srcW, srcH, dstW, dstH,
            PictureAlignment(horizontalBias = -1f, scaleMode = ScaleMode.FILL)
        )
        assertEquals(2.0f, left.scaleX, 0.001f)
        assertEquals(0f, left.translateX, 0.001f)

        val center = WallpaperAlignmentRenderer.computeTransformParams(
            srcW, srcH, dstW, dstH,
            PictureAlignment(horizontalBias = 0f, scaleMode = ScaleMode.FILL)
        )
        assertEquals((dstW - 4000f) / 2f, center.translateX, 0.001f)

        val right = WallpaperAlignmentRenderer.computeTransformParams(
            srcW, srcH, dstW, dstH,
            PictureAlignment(horizontalBias = 1f, scaleMode = ScaleMode.FILL)
        )
        assertEquals(dstW - 4000f, right.translateX, 0.001f)
    }

    @Test
    fun fillMode_verticalPan_alignsTopCenterAndBottomEdges() {
        // Source 1000x2000 into near-square Main Unfolded 1000x1000 -> scale = 1.0, scaledW = 1000, scaledH = 2000
        val srcW = 1000f
        val srcH = 2000f
        val dstW = 1000f
        val dstH = 1000f

        val top = WallpaperAlignmentRenderer.computeTransformParams(
            srcW, srcH, dstW, dstH,
            PictureAlignment(verticalBias = -1f, scaleMode = ScaleMode.FILL)
        )
        assertEquals(0f, top.translateY, 0.001f)

        val center = WallpaperAlignmentRenderer.computeTransformParams(
            srcW, srcH, dstW, dstH,
            PictureAlignment(verticalBias = 0f, scaleMode = ScaleMode.FILL)
        )
        assertEquals(-500f, center.translateY, 0.001f)

        val bottom = WallpaperAlignmentRenderer.computeTransformParams(
            srcW, srcH, dstW, dstH,
            PictureAlignment(verticalBias = 1f, scaleMode = ScaleMode.FILL)
        )
        assertEquals(dstH - 2000f, bottom.translateY, 0.001f)
    }

    @Test
    fun interactiveZoomAndPanOffset_scaleAndClampCorrectly() {
        val result = WallpaperAlignmentRenderer.computeTransformParams(
            srcWidth = 1000f,
            srcHeight = 1000f,
            dstWidth = 1000f,
            dstHeight = 1000f,
            alignment = PictureAlignment(
                horizontalBias = 0.7f,
                verticalBias = -0.6f,
                panOffsetX = 0.8f, // clamped to +1.0
                panOffsetY = -0.9f, // clamped to -1.0
                zoom = 2.0f,
                scaleMode = ScaleMode.FILL
            )
        )
        assertEquals(2.0f, result.scaleX, 0.001f)
        assertEquals(2.0f, result.scaleY, 0.001f)
        assertEquals(-1000f, result.translateX, 0.001f)
        assertEquals(0f, result.translateY, 0.001f)
    }

    @Test
    fun centerMode_fitsEntireImageCenteredAndRespectsPanAndReset() {
        // Source 1000x1000 into 1000x2000 -> baseScale = 1.0, scaled = 1000x1000, vertical slack = 1000
        val centered = WallpaperAlignmentRenderer.computeTransformParams(
            1000f, 1000f, 1000f, 2000f,
            PictureAlignment(scaleMode = ScaleMode.CENTER)
        )
        assertEquals(1.0f, centered.scaleX, 0.001f)
        assertEquals(0f, centered.translateX, 0.001f)
        assertEquals(500f, centered.translateY, 0.001f)

        val pannedTop = WallpaperAlignmentRenderer.computeTransformParams(
            1000f, 1000f, 1000f, 2000f,
            PictureAlignment(verticalBias = -1f, scaleMode = ScaleMode.CENTER)
        )
        assertEquals(0f, pannedTop.translateY, 0.001f)

        val pannedBottom = WallpaperAlignmentRenderer.computeTransformParams(
            1000f, 1000f, 1000f, 2000f,
            PictureAlignment(verticalBias = 1f, scaleMode = ScaleMode.CENTER)
        )
        assertEquals(1000f, pannedBottom.translateY, 0.001f)

        val reset = PictureAlignment(
            horizontalBias = 0.5f,
            verticalBias = -0.4f,
            zoom = 2.2f,
            scaleMode = ScaleMode.CENTER
        ).resetToCenter()
        assertEquals(ScaleMode.CENTER, reset.scaleMode)
        assertEquals(0f, reset.effectiveBiasX, 0.001f)
        assertEquals(0f, reset.effectiveBiasY, 0.001f)
        assertEquals(1f, reset.clampedZoom, 0.001f)
    }

    @Test
    fun wallpaperItem_alignmentFor_respectsSeparateFoldFlag() {
        val coverAlign = PictureAlignment(
            horizontalBias = -0.6f,
            verticalBias = -0.2f,
            zoom = 1.4f,
            scaleMode = ScaleMode.FILL
        )
        val mainAlign = PictureAlignment(
            horizontalBias = 0.3f,
            verticalBias = 0.4f,
            zoom = 1.0f,
            scaleMode = ScaleMode.CENTER
        )

        val separateItem = WallpaperItem(
            id = "1",
            uriString = "file:///a.jpg",
            title = "Test",
            addedAtEpochMillis = 0L,
            orderIndex = 0,
            separateFoldAlignments = true,
            coverAlignment = coverAlign,
            mainAlignment = mainAlign
        )
        assertEquals(coverAlign, separateItem.alignmentFor(FoldDisplayTarget.COVER_SCREEN))
        assertEquals(mainAlign, separateItem.alignmentFor(FoldDisplayTarget.MAIN_UNFOLDED))

        val unifiedItem = separateItem.copy(separateFoldAlignments = false)
        assertEquals(coverAlign, unifiedItem.alignmentFor(FoldDisplayTarget.COVER_SCREEN))
        assertEquals(coverAlign, unifiedItem.alignmentFor(FoldDisplayTarget.MAIN_UNFOLDED))
    }

    @Test
    fun selectNextWallpaper_rotatesSequentiallySkipsDisabledAndWraps() {
        val items = listOf(
            WallpaperItem("a", "file:///a", "A", 1L, 0, enabled = true),
            WallpaperItem("b", "file:///b", "B", 2L, 1, enabled = false),
            WallpaperItem("c", "file:///c", "C", 3L, 2, enabled = true)
        )

        assertEquals("a", WallpaperRepository.selectNextWallpaper(null, items, shuffle = false)?.id)
        assertEquals("c", WallpaperRepository.selectNextWallpaper("a", items, shuffle = false)?.id)
        assertEquals("a", WallpaperRepository.selectNextWallpaper("c", items, shuffle = false)?.id)

        val allDisabled = items.map { it.copy(enabled = false) }
        assertNull(WallpaperRepository.selectNextWallpaper("a", allDisabled, shuffle = false))
    }

    @Test
    fun selectNextWallpaper_shuffleAvoidsCurrentWhenMultipleEnabled() {
        val items = listOf(
            WallpaperItem("a", "file:///a", "A", 1L, 0, enabled = true),
            WallpaperItem("b", "file:///b", "B", 2L, 1, enabled = true),
            WallpaperItem("c", "file:///c", "C", 3L, 2, enabled = true)
        )
        val rng = Random(42)
        repeat(10) {
            val next = WallpaperRepository.selectNextWallpaper("a", items, shuffle = true, random = rng)
            assertTrue(next != null && next.enabled)
            assertNotEquals("a", next?.id)
        }
    }

    @Test
    fun foldPostureMonitor_classifiesZFold8Resolutions() {
        assertEquals(
            FoldDisplayTarget.COVER_SCREEN,
            FoldPostureMonitor.classifyAspectRatio(1080, 2520)
        )
        assertEquals(
            FoldDisplayTarget.COVER_SCREEN,
            FoldPostureMonitor.classifyAspectRatio(968, 2376)
        )
        assertEquals(
            FoldDisplayTarget.MAIN_UNFOLDED,
            FoldPostureMonitor.classifyAspectRatio(1968, 2184)
        )
        assertEquals(
            FoldDisplayTarget.MAIN_UNFOLDED,
            FoldPostureMonitor.classifyAspectRatio(2184, 1968)
        )
    }

    @Test
    fun isImageDocument_detectsMimeTypesAndCloudExtensions() {
        assertTrue(WallpaperRepository.isImageDocument("image/jpeg", "photo"))
        assertTrue(WallpaperRepository.isImageDocument("image/png", "image.png"))
        assertTrue(WallpaperRepository.isImageDocument("application/octet-stream", "sunset.jpg"))
        assertTrue(WallpaperRepository.isImageDocument("application/octet-stream", "fold_art.PNG"))
        assertTrue(WallpaperRepository.isImageDocument(null, "aurora.webp"))
        assertTrue(WallpaperRepository.isImageDocument(null, "portrait.heic"))
        assertTrue(
            WallpaperRepository.isImageDocument(
                "application/octet-stream",
                "Wallpaper 01",
                "pcloud:Wallpapers/Wallpaper 01.jpg"
            )
        )

        assertFalse(WallpaperRepository.isImageDocument("application/pdf", "manual.pdf"))
        assertFalse(WallpaperRepository.isImageDocument("text/plain", "notes.txt"))
        assertFalse(WallpaperRepository.isImageDocument(null, "jpg"))
        assertFalse(
            WallpaperRepository.isImageDocument(
                "application/octet-stream",
                "readme",
                "pcloud:Docs/readme.pdf"
            )
        )
    }

    @Test
    fun rotationScheduleConfig_dimensionsFor_respectsProfileAndDetectedScreens() {
        val fallbackAuto = RotationScheduleConfig(
            dimensionProfile = DeviceDimensionProfile.AUTO_DETECT
        )
        assertEquals(
            ScreenDimensions(1080, 2520),
            fallbackAuto.dimensionsFor(FoldDisplayTarget.COVER_SCREEN)
        )
        assertEquals(
            ScreenDimensions(2184, 1968),
            fallbackAuto.dimensionsFor(FoldDisplayTarget.MAIN_UNFOLDED)
        )

        val detectedAuto = RotationScheduleConfig(
            dimensionProfile = DeviceDimensionProfile.AUTO_DETECT,
            detectedCoverWidth = 968,
            detectedCoverHeight = 2376,
            detectedMainWidth = 1856,
            detectedMainHeight = 2160
        )
        assertEquals(
            ScreenDimensions(968, 2376),
            detectedAuto.dimensionsFor(FoldDisplayTarget.COVER_SCREEN)
        )
        assertEquals(
            ScreenDimensions(2160, 1856),
            detectedAuto.dimensionsFor(FoldDisplayTarget.MAIN_UNFOLDED)
        )

        val zFold8Override = detectedAuto.copy(dimensionProfile = DeviceDimensionProfile.Z_FOLD_8)
        assertEquals(
            ScreenDimensions(1080, 2520),
            zFold8Override.dimensionsFor(FoldDisplayTarget.COVER_SCREEN)
        )
        assertEquals(
            ScreenDimensions(2184, 1968),
            zFold8Override.dimensionsFor(FoldDisplayTarget.MAIN_UNFOLDED)
        )
        assertEquals("9:21", ScreenDimensions(1080, 2520).aspectLabel)
        assertEquals("10:9", ScreenDimensions(2184, 1968).aspectLabel)
    }

    @Test
    fun navigateAdjacentWallpaper_stepsForwardBackwardAndWrapsAround() {
        val items = listOf(
            WallpaperItem("a", "file:///a", "A", 1L, 0),
            WallpaperItem("b", "file:///b", "B", 2L, 1),
            WallpaperItem("c", "file:///c", "C", 3L, 2)
        )

        assertEquals("b", navigateAdjacentWallpaper(items, "a", 1)?.id)
        assertEquals("c", navigateAdjacentWallpaper(items, "b", 1)?.id)
        assertEquals("a", navigateAdjacentWallpaper(items, "c", 1)?.id)

        assertEquals("c", navigateAdjacentWallpaper(items, "a", -1)?.id)
        assertEquals("b", navigateAdjacentWallpaper(items, "c", -1)?.id)
        assertEquals("a", navigateAdjacentWallpaper(items, "b", -1)?.id)

        assertEquals("a", navigateAdjacentWallpaper(items, null, 1)?.id)
        assertEquals("a", navigateAdjacentWallpaper(items, "missing", -1)?.id)
        assertNull(navigateAdjacentWallpaper(emptyList(), "a", 1))
    }

    @Test
    fun collectionManagement_switchesAndMaintainsIndependentItems() {
        val defaultItems = listOf(
            WallpaperItem("d1", "file:///d1.jpg", "Default 1", 1L, 0),
            WallpaperItem("d2", "file:///d2.jpg", "Default 2", 2L, 1)
        )
        val pcloudItems = listOf(
            WallpaperItem("p1", "file:///p1.jpg", "pCloud Sunrise", 3L, 0)
        )

        val defaultCol = WallpaperCollection(
            id = DEFAULT_COLLECTION_ID,
            name = "Default Collection",
            createdAtEpochMillis = 100L,
            items = defaultItems,
            currentWallpaperId = "d1"
        )
        val pcloudCol = WallpaperCollection(
            id = "col_pcloud",
            name = "pCloud Favorites",
            createdAtEpochMillis = 200L,
            items = pcloudItems,
            connectedFolderUri = "content://pcloud/folder",
            connectedFolderName = "Wallpapers",
            currentWallpaperId = "p1"
        )

        val allCollections = listOf(defaultCol, pcloudCol)

        val resolvedDefault = WallpaperRepository.resolveActiveCollection(allCollections, DEFAULT_COLLECTION_ID)
        assertEquals(DEFAULT_COLLECTION_ID, resolvedDefault?.id)
        assertEquals(2, resolvedDefault?.items?.size)
        assertNull(resolvedDefault?.connectedFolderName)

        val resolvedPcloud = WallpaperRepository.resolveActiveCollection(allCollections, "col_pcloud")
        assertEquals("col_pcloud", resolvedPcloud?.id)
        assertEquals(1, resolvedPcloud?.items?.size)
        assertEquals("pCloud Sunrise", resolvedPcloud?.items?.first()?.title)
        assertEquals("Wallpapers", resolvedPcloud?.connectedFolderName)

        val fallback = WallpaperRepository.resolveActiveCollection(allCollections, "non_existent")
        assertEquals(DEFAULT_COLLECTION_ID, fallback?.id)
        assertNull(WallpaperRepository.resolveActiveCollection(emptyList(), DEFAULT_COLLECTION_ID))
    }

    @Test
    fun gitHubOtaUpdater_compareVersions_handlesSemverPrefixesAndTags() {
        assertTrue(GitHubOtaUpdater.compareVersions("1.0.0", "v1.0.1") > 0)
        assertTrue(GitHubOtaUpdater.compareVersions("1.0.0", "v1.1.0") > 0)
        assertTrue(GitHubOtaUpdater.compareVersions("1.9.0", "V2.0") > 0)
        assertEquals(0, GitHubOtaUpdater.compareVersions("1.0.0", "v1.0.0"))
        assertEquals(0, GitHubOtaUpdater.compareVersions("1.0", "v1.0.0-rc1"))
        assertTrue(GitHubOtaUpdater.compareVersions("1.2.0", "v1.1.9") < 0)
        assertEquals(listOf(2, 10, 3), GitHubOtaUpdater.normalizeVersionParts(" v2.10.3-beta1+42 "))
    }

    @Test
    fun gitHubOtaUpdater_shouldPromptForUpdate_respectsSkippedTagAndManualFlag() {
        val newerRelease = GitHubReleaseInfo(
            tagName = "v1.1.0",
            title = "Release 1.1.0",
            releaseNotes = "OTA release notes",
            htmlUrl = "https://github.com/InnerKobold/FoldWallpaperStudio/releases/tag/v1.1.0",
            publishedAt = "2026-11-18T12:00:00Z",
            isPrerelease = false,
            apkAsset = null
        )

        assertTrue(
            GitHubOtaUpdater.shouldPromptForUpdate(
                installedVersion = "1.0.0",
                release = newerRelease,
                skippedTag = null,
                isManualCheck = false
            )
        )
        assertFalse(
            GitHubOtaUpdater.shouldPromptForUpdate(
                installedVersion = "1.0.0",
                release = newerRelease,
                skippedTag = "v1.1.0",
                isManualCheck = false
            )
        )
        assertTrue(
            GitHubOtaUpdater.shouldPromptForUpdate(
                installedVersion = "1.0.0",
                release = newerRelease,
                skippedTag = "v1.1.0",
                isManualCheck = true
            )
        )
        assertFalse(
            GitHubOtaUpdater.shouldPromptForUpdate(
                installedVersion = "1.1.0",
                release = newerRelease,
                skippedTag = null,
                isManualCheck = true
            )
        )
    }

    @Test
    fun gitHubOtaUpdater_selectBestApkAsset_prefersApkAndFormatsSize() {
        val readme = GitHubReleaseAsset("checksums.txt", "https://example.com/checksums.txt", 512L, "text/plain")
        val debugApk = GitHubReleaseAsset("FoldScapeStudio-v1.1.0-debug.apk", "https://example.com/debug.apk", 18_500_000L, "application/vnd.android.package-archive")
        val releaseApk = GitHubReleaseAsset("FoldScapeStudio-v1.1.0.apk", "https://example.com/release.apk", 16_000_000L, "application/vnd.android.package-archive")

        assertEquals(
            releaseApk,
            GitHubOtaUpdater.selectBestApkAsset(listOf(readme, debugApk, releaseApk))
        )
        assertEquals(
            debugApk,
            GitHubOtaUpdater.selectBestApkAsset(listOf(readme, debugApk))
        )
        assertNull(GitHubOtaUpdater.selectBestApkAsset(listOf(readme)))

        assertEquals("0 KB", GitHubOtaUpdater.formatBytes(0L))
        assertEquals("500 KB", GitHubOtaUpdater.formatBytes(512_000L))
        assertEquals("1.5 MB", GitHubOtaUpdater.formatBytes(1_572_864L))
    }

    @Test
    fun screenLockWallpaperMonitor_shouldTriggerLockRotation_respectsToggleAndDebounce() {
        assertFalse(
            ScreenLockWallpaperMonitor.shouldTriggerLockRotation(
                rotateOnScreenLock = false,
                nowMillis = 5_000L,
                lastLockRotationMillis = 0L
            )
        )
        assertTrue(
            ScreenLockWallpaperMonitor.shouldTriggerLockRotation(
                rotateOnScreenLock = true,
                nowMillis = 5_000L,
                lastLockRotationMillis = 0L
            )
        )
        assertFalse(
            ScreenLockWallpaperMonitor.shouldTriggerLockRotation(
                rotateOnScreenLock = true,
                nowMillis = 6_000L,
                lastLockRotationMillis = 5_000L
            )
        )
        assertTrue(
            ScreenLockWallpaperMonitor.shouldTriggerLockRotation(
                rotateOnScreenLock = true,
                nowMillis = 6_500L,
                lastLockRotationMillis = 5_000L
            )
        )
    }

    @Test
    fun selectNextWallpaperWithQueue_shufflesCollectionStepsThroughAllBeforeReshuffling() {
        val items = listOf(
            WallpaperItem("a", "file:///a", "A", 1L, 0, enabled = true),
            WallpaperItem("b", "file:///b", "B", 2L, 1, enabled = true),
            WallpaperItem("c", "file:///c", "C", 3L, 2, enabled = true),
            WallpaperItem("d", "file:///d", "D", 4L, 3, enabled = true),
            WallpaperItem("e", "file:///e", "E", 5L, 4, enabled = true),
            WallpaperItem("disabled", "file:///dis", "Disabled", 6L, 5, enabled = false)
        )
        val expectedIds = setOf("a", "b", "c", "d", "e")
        val rng = Random(1234)

        var currentId: String? = "a"
        var queue = emptyList<String>()
        var previousCycleLastId: String? = null

        repeat(3) { cycleIdx ->
            val visitedInCycle = mutableListOf<String>()
            repeat(expectedIds.size) { stepIdx ->
                val selection = WallpaperRepository.selectNextWallpaperWithQueue(
                    currentId = currentId,
                    items = items,
                    shuffle = true,
                    currentShuffleQueueIds = queue,
                    random = rng
                )!!
                assertEquals(expectedIds.size - 1 - stepIdx, selection.remainingShuffleQueueIds.size)
                assertNotEquals(currentId, selection.item.id)
                visitedInCycle.add(selection.item.id)
                currentId = selection.item.id
                queue = selection.remainingShuffleQueueIds
            }

            assertEquals(expectedIds.size, visitedInCycle.size)
            assertEquals(expectedIds, visitedInCycle.toSet())
            assertTrue(queue.isEmpty())

            if (cycleIdx > 0 && previousCycleLastId != null) {
                assertFalse(previousCycleLastId in visitedInCycle.take(expectedIds.size / 2))
            }
            previousCycleLastId = visitedInCycle.last()
        }
    }
}
