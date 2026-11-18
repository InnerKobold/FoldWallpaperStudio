package com.foldstudio.wallpaper.foldable

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import androidx.window.layout.WindowMetricsCalculator
import com.foldstudio.wallpaper.model.FoldDisplayTarget
import com.foldstudio.wallpaper.model.ScreenDimensions
import kotlinx.coroutines.flow.catch
import kotlin.math.max
import kotlin.math.min

enum class FoldPosture(val label: String) {
    COVER_COMPACT("Cover Screen"),
    MAIN_FLAT("Unfolded Main"),
    TABLETOP_HALF_OPENED("Flex Tabletop"),
    BOOK_HALF_OPENED("Book Posture")
}

data class DetectedDeviceScreens(
    val cover: ScreenDimensions?,
    val main: ScreenDimensions?,
    val activeScreen: ScreenDimensions
)

data class FoldUiState(
    val activeDisplayTarget: FoldDisplayTarget = FoldDisplayTarget.COVER_SCREEN,
    val posture: FoldPosture = FoldPosture.COVER_COMPACT,
    val hingeBoundsDp: Rect? = null,
    val windowWidthDp: Float = 412f,
    val windowHeightDp: Float = 915f,
    val activeScreenDimensions: ScreenDimensions = ScreenDimensions(
        FoldDisplayTarget.COVER_SCREEN.defaultWidth,
        FoldDisplayTarget.COVER_SCREEN.defaultHeight
    )
)

object FoldPostureMonitor {

    private const val FOLD_ASPECT_THRESHOLD = 0.65f
    private const val DISPLAY_CATEGORY_ALL_INCLUDING_DISABLED =
        "android.hardware.display.category.ALL_INCLUDING_DISABLED"

    fun classifyAspectRatio(width: Int, height: Int): FoldDisplayTarget {
        if (width <= 0 || height <= 0) return FoldDisplayTarget.COVER_SCREEN
        val ratio = min(width, height).toFloat() / max(width, height).toFloat()
        return if (ratio < FOLD_ASPECT_THRESHOLD) {
            FoldDisplayTarget.COVER_SCREEN
        } else {
            FoldDisplayTarget.MAIN_UNFOLDED
        }
    }

    fun detectCurrentDisplayTarget(context: Context): FoldDisplayTarget {
        val (w, h) = getDisplayPixelSize(context)
        return classifyAspectRatio(w, h)
    }

    fun getDisplayPixelSize(context: Context): Pair<Int, Int> {
        val wm = context.getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            val bounds = wm.maximumWindowMetrics.bounds
            if (bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width() to bounds.height()
            }
        }
        val dm = context.resources.displayMetrics
        return dm.widthPixels to dm.heightPixels
    }

    private fun orientForDisplayTarget(widthPx: Int, heightPx: Int): ScreenDimensions {
        val w = widthPx.coerceAtLeast(1)
        val h = heightPx.coerceAtLeast(1)
        return when (classifyAspectRatio(w, h)) {
            FoldDisplayTarget.COVER_SCREEN -> ScreenDimensions(widthPx = min(w, h), heightPx = max(w, h))
            FoldDisplayTarget.MAIN_UNFOLDED -> ScreenDimensions(widthPx = max(w, h), heightPx = min(w, h))
        }
    }

    fun detectDeviceScreens(context: Context): DetectedDeviceScreens {
        var cover: ScreenDimensions? = null
        var main: ScreenDimensions? = null

        val dm = context.getSystemService(DisplayManager::class.java)
        val allDisplays = buildList {
            if (dm != null) {
                runCatching {
                    addAll(dm.getDisplays(DISPLAY_CATEGORY_ALL_INCLUDING_DISABLED))
                }
                runCatching {
                    addAll(dm.displays)
                }
            }
        }.distinctBy { it.displayId }

        allDisplays.forEach { display ->
            val dims = extractDisplayDimensions(display) ?: return@forEach
            if (min(dims.widthPx, dims.heightPx) < 400) return@forEach
            when (classifyAspectRatio(dims.widthPx, dims.heightPx)) {
                FoldDisplayTarget.COVER_SCREEN -> if (cover == null) cover = dims
                FoldDisplayTarget.MAIN_UNFOLDED -> if (main == null) main = dims
            }
        }

        val (rawW, rawH) = getDisplayPixelSize(context)
        val activeScreen = orientForDisplayTarget(rawW, rawH)
        when (classifyAspectRatio(activeScreen.widthPx, activeScreen.heightPx)) {
            FoldDisplayTarget.COVER_SCREEN -> cover = activeScreen
            FoldDisplayTarget.MAIN_UNFOLDED -> main = activeScreen
        }

        return DetectedDeviceScreens(
            cover = cover,
            main = main,
            activeScreen = activeScreen
        )
    }

    @Suppress("DEPRECATION")
    private fun extractDisplayDimensions(display: Display): ScreenDimensions? {
        val rawPair = runCatching {
            val mode = display.mode
            if (mode != null && mode.physicalWidth > 0 && mode.physicalHeight > 0) {
                mode.physicalWidth to mode.physicalHeight
            } else {
                val outMetrics = DisplayMetrics()
                display.getRealMetrics(outMetrics)
                outMetrics.widthPixels to outMetrics.heightPixels
            }
        }.getOrNull() ?: return null

        val (w, h) = rawPair
        if (w <= 0 || h <= 0) return null
        return orientForDisplayTarget(w, h)
    }

    fun computeFoldUiState(
        activity: Activity,
        layoutInfo: WindowLayoutInfo?
    ): FoldUiState {
        val density = activity.resources.displayMetrics.density.coerceAtLeast(1f)
        val calculator = WindowMetricsCalculator.getOrCreate()
        val currentBounds = calculator.computeCurrentWindowMetrics(activity).bounds
        val maxBounds = calculator.computeMaximumWindowMetrics(activity).bounds

        val activeTarget = classifyAspectRatio(maxBounds.width(), maxBounds.height())
        val activeScreen = orientForDisplayTarget(maxBounds.width(), maxBounds.height())

        val foldingFeature = layoutInfo?.displayFeatures
            ?.filterIsInstance<FoldingFeature>()
            ?.firstOrNull()

        val posture = when {
            foldingFeature != null && foldingFeature.state == FoldingFeature.State.HALF_OPENED -> {
                if (foldingFeature.orientation == FoldingFeature.Orientation.HORIZONTAL) {
                    FoldPosture.TABLETOP_HALF_OPENED
                } else {
                    FoldPosture.BOOK_HALF_OPENED
                }
            }
            activeTarget == FoldDisplayTarget.MAIN_UNFOLDED -> FoldPosture.MAIN_FLAT
            else -> FoldPosture.COVER_COMPACT
        }

        val hingeRectDp = foldingFeature?.bounds?.let { r ->
            Rect(
                left = r.left / density,
                top = r.top / density,
                right = r.right / density,
                bottom = r.bottom / density
            )
        }

        return FoldUiState(
            activeDisplayTarget = activeTarget,
            posture = posture,
            hingeBoundsDp = hingeRectDp,
            windowWidthDp = currentBounds.width() / density,
            windowHeightDp = currentBounds.height() / density,
            activeScreenDimensions = activeScreen
        )
    }
}

@Composable
fun rememberFoldUiState(activity: Activity?): FoldUiState {
    if (activity == null) return FoldUiState()
    val configuration = LocalConfiguration.current
    val state by produceState(
        initialValue = FoldPostureMonitor.computeFoldUiState(activity, null),
        key1 = activity,
        key2 = configuration
    ) {
        value = FoldPostureMonitor.computeFoldUiState(activity, null)
        WindowInfoTracker.getOrCreate(activity)
            .windowLayoutInfo(activity)
            .catch { /* Keep current metrics if window layout info is unavailable */ }
            .collect { layoutInfo ->
                value = FoldPostureMonitor.computeFoldUiState(activity, layoutInfo)
            }
    }
    return state
}
