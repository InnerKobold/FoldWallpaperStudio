package com.foldstudio.wallpaper.engine

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.foldstudio.wallpaper.data.WallpaperRepository
import com.foldstudio.wallpaper.foldable.FoldPostureMonitor
import com.foldstudio.wallpaper.model.DeviceDimensionProfile
import com.foldstudio.wallpaper.model.FoldDisplayTarget
import com.foldstudio.wallpaper.model.WallpaperDestination
import com.foldstudio.wallpaper.model.WallpaperItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WallpaperApplier {

    fun isLiveWallpaperActive(context: Context): Boolean = runCatching {
        val info = WallpaperManager.getInstance(context).wallpaperInfo ?: return false
        info.packageName == context.packageName &&
            info.serviceName == FoldWallpaperService::class.java.name
    }.getOrDefault(false)

    suspend fun applyWallpaper(
        context: Context,
        item: WallpaperItem,
        destination: WallpaperDestination,
        overrideTarget: FoldDisplayTarget? = null
    ): Result<FoldDisplayTarget> = withContext(Dispatchers.IO) {
        runCatching {
            val repo = WallpaperRepository.getInstance(context)
            val config = repo.scheduleConfig.value
            val detectedTarget = FoldPostureMonitor.detectCurrentDisplayTarget(context)
            val target = overrideTarget ?: detectedTarget

            if (isLiveWallpaperActive(context)) {
                repo.markWallpaperApplied(item.id)
                return@runCatching target
            }

            val profileDims = config.dimensionsFor(target)
            val (dstW, dstH) = if (
                config.dimensionProfile == DeviceDimensionProfile.AUTO_DETECT &&
                (overrideTarget == null || overrideTarget == detectedTarget)
            ) {
                val (pxW, pxH) = FoldPostureMonitor.getDisplayPixelSize(context)
                if (pxW > 0 && pxH > 0) pxW to pxH else profileDims.widthPx to profileDims.heightPx
            } else {
                profileDims.widthPx to profileDims.heightPx
            }

            val source = WallpaperRepository.loadBitmapFromUri(context, item.uriString, maxDimension = 3072)
                ?: error("Could not decode image: ${item.title}")

            val rendered = try {
                WallpaperAlignmentRenderer.renderAlignedBitmap(
                    source = source,
                    targetWidth = dstW,
                    targetHeight = dstH,
                    alignment = item.alignmentFor(target)
                )
            } finally {
                source.recycle()
            }

            try {
                val wm = WallpaperManager.getInstance(context)
                val flags = when (destination) {
                    WallpaperDestination.HOME_ONLY -> WallpaperManager.FLAG_SYSTEM
                    WallpaperDestination.LOCK_ONLY -> WallpaperManager.FLAG_LOCK
                    WallpaperDestination.HOME_AND_LOCK ->
                        WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                }
                wm.setBitmap(rendered, null, true, flags)
            } finally {
                rendered.recycle()
            }

            repo.markWallpaperApplied(item.id)
            target
        }
    }

    fun openLiveWallpaperChooser(context: Context) {
        val component = ComponentName(context, FoldWallpaperService::class.java)
        val specificIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(specificIntent)
        }.onFailure {
            val fallbackIntent = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallbackIntent) }
        }
    }
}
