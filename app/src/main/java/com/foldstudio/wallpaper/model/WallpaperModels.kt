package com.foldstudio.wallpaper.model

import java.util.Locale

enum class FoldDisplayTarget(
    val displayName: String,
    val shortLabel: String,
    val aspectLabel: String,
    val defaultWidth: Int,
    val defaultHeight: Int
) {
    COVER_SCREEN(
        displayName = "Cover Screen",
        shortLabel = "Cover",
        aspectLabel = "9:21",
        defaultWidth = 1080,
        defaultHeight = 2520
    ),
    MAIN_UNFOLDED(
        displayName = "Main Screen (Unfolded)",
        shortLabel = "Main",
        aspectLabel = "10:9",
        defaultWidth = 2184,
        defaultHeight = 1968
    );

    val aspectRatio: Float
        get() = defaultWidth.toFloat() / defaultHeight.toFloat()
}

enum class DeviceDimensionProfile(
    val label: String,
    val shortLabel: String
) {
    AUTO_DETECT(
        label = "Auto-Detect Device",
        shortLabel = "Auto-Detect"
    ),
    Z_FOLD_8(
        label = "Galaxy Z Fold 8 (1080×2520 / 2184×1968)",
        shortLabel = "Z Fold 8"
    )
}

data class ScreenDimensions(
    val widthPx: Int,
    val heightPx: Int
) {
    val aspectRatio: Float
        get() = widthPx.toFloat().coerceAtLeast(1f) / heightPx.toFloat().coerceAtLeast(1f)

    val resolutionLabel: String
        get() = "${widthPx}×${heightPx}"

    val aspectLabel: String
        get() = when {
            widthPx == 1080 && heightPx == 2520 -> "9:21"
            widthPx == 2184 && heightPx == 1968 -> "10:9"
            widthPx == 1968 && heightPx == 2184 -> "9:10"
            else -> {
                val g = gcd(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1))
                val sw = widthPx / g
                val sh = heightPx / g
                if (sh <= 24) "$sw:$sh" else String.format(Locale.US, "%.2f:1", aspectRatio)
            }
        }

    private fun gcd(a: Int, b: Int): Int {
        var x = a
        var y = b
        while (y != 0) {
            val t = x % y
            x = y
            y = t
        }
        return x.coerceAtLeast(1)
    }
}

enum class ScaleMode(
    val label: String,
    val description: String
) {
    FILL(
        label = "Fill",
        description = "Fills the screen edge-to-edge with interactive pan & zoom crop"
    ),
    CENTER(
        label = "Center",
        description = "Centers the full image on screen with interactive pan & zoom"
    )
}

data class PictureAlignment(
    val horizontalBias: Float = 0f,
    val verticalBias: Float = 0f,
    val zoom: Float = 1f,
    val panOffsetX: Float = 0f,
    val panOffsetY: Float = 0f,
    val scaleMode: ScaleMode = ScaleMode.FILL,
    val dimOverlay: Float = 0f
) {
    val effectiveBiasX: Float
        get() = (horizontalBias + panOffsetX).coerceIn(-1f, 1f)

    val effectiveBiasY: Float
        get() = (verticalBias + panOffsetY).coerceIn(-1f, 1f)

    val clampedZoom: Float
        get() = zoom.coerceIn(0.5f, 4.0f)

    val clampedDim: Float
        get() = dimOverlay.coerceIn(0f, 0.6f)

    val isCustomized: Boolean
        get() = kotlin.math.abs(effectiveBiasX) > 0.005f ||
            kotlin.math.abs(effectiveBiasY) > 0.005f ||
            kotlin.math.abs(clampedZoom - 1f) > 0.005f ||
            scaleMode != ScaleMode.FILL ||
            clampedDim > 0.005f

    fun resetToCenter(mode: ScaleMode = this.scaleMode): PictureAlignment =
        PictureAlignment(scaleMode = mode)
}

data class WallpaperItem(
    val id: String,
    val uriString: String,
    val title: String,
    val addedAtEpochMillis: Long,
    val orderIndex: Int,
    val enabled: Boolean = true,
    val separateFoldAlignments: Boolean = true,
    val coverAlignment: PictureAlignment = PictureAlignment(),
    val mainAlignment: PictureAlignment = PictureAlignment(),
    val sourceUri: String? = null
) {
    val hasCustomAlignment: Boolean
        get() = coverAlignment.isCustomized || (separateFoldAlignments && mainAlignment.isCustomized)

    fun alignmentFor(target: FoldDisplayTarget): PictureAlignment {
        if (!separateFoldAlignments) {
            return coverAlignment
        }
        return when (target) {
            FoldDisplayTarget.COVER_SCREEN -> coverAlignment
            FoldDisplayTarget.MAIN_UNFOLDED -> mainAlignment
        }
    }

    fun withAlignmentFor(target: FoldDisplayTarget, alignment: PictureAlignment): WallpaperItem {
        if (!separateFoldAlignments) {
            return copy(coverAlignment = alignment, mainAlignment = alignment)
        }
        return when (target) {
            FoldDisplayTarget.COVER_SCREEN -> copy(coverAlignment = alignment)
            FoldDisplayTarget.MAIN_UNFOLDED -> copy(mainAlignment = alignment)
        }
    }
}

fun navigateAdjacentWallpaper(
    items: List<WallpaperItem>,
    currentId: String?,
    step: Int
): WallpaperItem? {
    if (items.isEmpty()) return null
    val currentIndex = items.indexOfFirst { it.id == currentId }
    if (currentIndex == -1) return items.first()
    val nextIndex = ((currentIndex + step) % items.size + items.size) % items.size
    return items[nextIndex]
}

const val DEFAULT_COLLECTION_ID = "col_default"

data class WallpaperCollection(
    val id: String,
    val name: String,
    val createdAtEpochMillis: Long,
    val items: List<WallpaperItem> = emptyList(),
    val connectedFolderUri: String? = null,
    val connectedFolderName: String? = null,
    val currentWallpaperId: String? = null,
    val shuffleQueueIds: List<String> = emptyList()
)

data class NextWallpaperSelection(
    val item: WallpaperItem,
    val remainingShuffleQueueIds: List<String>
)

enum class CadenceInterval(
    val minutes: Int,
    val label: String,
    val shortLabel: String
) {
    EVERY_15_MIN(15, "Every 15 Min", "15m"),
    EVERY_30_MIN(30, "Every 30 Min", "30m"),
    EVERY_1_HOUR(60, "Every Hour", "1h"),
    EVERY_3_HOURS(180, "Every 3 Hours", "3h"),
    EVERY_6_HOURS(360, "Every 6 Hours", "6h"),
    EVERY_12_HOURS(720, "Every 12 Hours", "12h"),
    EVERY_DAY(1440, "Every Day (24h)", "Every Day")
}

enum class WallpaperDestination(
    val label: String,
    val shortLabel: String
) {
    HOME_ONLY("Home Screen", "Home"),
    LOCK_ONLY("Lock Screen", "Lock"),
    HOME_AND_LOCK("Home & Lock", "Home & Lock")
}

data class RotationScheduleConfig(
    val isAutoRotateEnabled: Boolean = false,
    val cadence: CadenceInterval = CadenceInterval.EVERY_1_HOUR,
    val shuffleOrder: Boolean = false,
    val destination: WallpaperDestination = WallpaperDestination.HOME_AND_LOCK,
    val autoSwitchOnFoldChange: Boolean = true,
    val currentWallpaperId: String? = null,
    val lastUpdatedEpochMillis: Long? = null,
    val connectedFolderUri: String? = null,
    val connectedFolderName: String? = null,
    val dimensionProfile: DeviceDimensionProfile = DeviceDimensionProfile.AUTO_DETECT,
    val detectedCoverWidth: Int? = null,
    val detectedCoverHeight: Int? = null,
    val detectedMainWidth: Int? = null,
    val detectedMainHeight: Int? = null,
    val activeCollectionId: String = DEFAULT_COLLECTION_ID,
    val checkUpdatesOnLaunch: Boolean = true,
    val skippedUpdateTag: String? = null,
    val rotateOnScreenLock: Boolean = false
) {
    fun dimensionsFor(target: FoldDisplayTarget): ScreenDimensions {
        if (dimensionProfile == DeviceDimensionProfile.Z_FOLD_8) {
            return ScreenDimensions(target.defaultWidth, target.defaultHeight)
        }
        return when (target) {
            FoldDisplayTarget.COVER_SCREEN -> {
                val w = detectedCoverWidth
                val h = detectedCoverHeight
                if (w != null && h != null && w > 0 && h > 0) {
                    ScreenDimensions(minOf(w, h), maxOf(w, h))
                } else {
                    ScreenDimensions(target.defaultWidth, target.defaultHeight)
                }
            }
            FoldDisplayTarget.MAIN_UNFOLDED -> {
                val w = detectedMainWidth
                val h = detectedMainHeight
                if (w != null && h != null && w > 0 && h > 0) {
                    ScreenDimensions(maxOf(w, h), minOf(w, h))
                } else {
                    ScreenDimensions(target.defaultWidth, target.defaultHeight)
                }
            }
        }
    }
}
