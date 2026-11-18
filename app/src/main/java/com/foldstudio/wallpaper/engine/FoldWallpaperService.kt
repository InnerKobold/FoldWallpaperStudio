package com.foldstudio.wallpaper.engine

import android.graphics.Bitmap
import android.graphics.Color
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import com.foldstudio.wallpaper.data.WallpaperRepository
import com.foldstudio.wallpaper.foldable.FoldPostureMonitor
import com.foldstudio.wallpaper.model.FoldDisplayTarget
import com.foldstudio.wallpaper.model.WallpaperItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FoldWallpaperService : WallpaperService() {

    override fun onCreate() {
        super.onCreate()
        ScreenLockWallpaperMonitor.ensureRegistered(applicationContext)
    }

    override fun onCreateEngine(): Engine = FoldEngine()

    inner class FoldEngine : Engine() {

        private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var observerJob: Job? = null
        private var renderJob: Job? = null
        private var cadenceLoopJob: Job? = null

        private var surfaceWidth: Int = 0
        private var surfaceHeight: Int = 0

        private var cachedItemId: String? = null
        private var cachedUriString: String? = null
        private var cachedBitmap: Bitmap? = null

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            val repo = WallpaperRepository.getInstance(applicationContext)
            observerJob = engineScope.launch {
                combine(repo.items, repo.scheduleConfig) { items, config ->
                    items to config
                }.collect {
                    if (surfaceWidth > 0 && surfaceHeight > 0) {
                        scheduleRender()
                    }
                }
            }
        }

        override fun onSurfaceChanged(
            holder: SurfaceHolder,
            format: Int,
            width: Int,
            height: Int
        ) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width
            surfaceHeight = height
            scheduleRender()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            cadenceLoopJob?.cancel()
            if (visible) {
                cadenceLoopJob = engineScope.launch {
                    while (isActive) {
                        advanceCadenceIfDue()
                        scheduleRender()
                        delay(CADENCE_POLL_INTERVAL_MS)
                    }
                }
            } else {
                cadenceLoopJob = null
            }
        }

        override fun onDestroy() {
            cadenceLoopJob?.cancel()
            observerJob?.cancel()
            renderJob?.cancel()
            engineScope.cancel()
            synchronized(this) {
                cachedBitmap?.recycle()
                cachedBitmap = null
                cachedItemId = null
                cachedUriString = null
            }
            super.onDestroy()
        }

        private fun advanceCadenceIfDue() {
            val repo = WallpaperRepository.getInstance(applicationContext)
            val config = repo.scheduleConfig.value
            if (!config.isAutoRotateEnabled) return

            val intervalMillis = config.cadence.minutes * 60_000L
            val lastUpdated = config.lastUpdatedEpochMillis ?: 0L
            val now = System.currentTimeMillis()
            if (now - lastUpdated >= intervalMillis) {
                val nextItem = WallpaperRepository.selectNextWallpaper(
                    currentId = config.currentWallpaperId,
                    items = repo.items.value,
                    shuffle = config.shuffleOrder
                )
                if (nextItem != null) {
                    repo.markWallpaperApplied(nextItem.id, now)
                }
            }
        }

        private fun scheduleRender() {
            val w = surfaceWidth
            val h = surfaceHeight
            if (w <= 0 || h <= 0) return

            renderJob?.cancel()
            renderJob = engineScope.launch {
                val repo = WallpaperRepository.getInstance(applicationContext)
                val config = repo.scheduleConfig.value
                val item = repo.getActiveOrFirstItem()
                val target: FoldDisplayTarget = if (config.autoSwitchOnFoldChange) {
                    FoldPostureMonitor.classifyAspectRatio(w, h)
                } else {
                    FoldDisplayTarget.COVER_SCREEN
                }
                drawItemToSurface(item, target, w, h)
            }
        }

        private fun drawItemToSurface(
            item: WallpaperItem?,
            target: FoldDisplayTarget,
            width: Int,
            height: Int
        ) {
            val holder = surfaceHolder ?: return
            if (!holder.surface.isValid) return

            val bitmap = if (item != null) getOrDecodeBitmap(item) else null

            var canvas: android.graphics.Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    if (item != null && bitmap != null && !bitmap.isRecycled) {
                        WallpaperAlignmentRenderer.drawAlignedToCanvas(
                            canvas = canvas,
                            source = bitmap,
                            targetWidth = width,
                            targetHeight = height,
                            alignment = item.alignmentFor(target)
                        )
                    } else {
                        canvas.drawColor(Color.BLACK)
                    }
                }
            } catch (_: Exception) {
                // Surface might be destroyed mid-fold transition
            } finally {
                if (canvas != null) {
                    runCatching { holder.unlockCanvasAndPost(canvas) }
                }
            }
        }

        @Synchronized
        private fun getOrDecodeBitmap(item: WallpaperItem): Bitmap? {
            if (item.id == cachedItemId &&
                item.uriString == cachedUriString &&
                cachedBitmap != null &&
                cachedBitmap?.isRecycled == false
            ) {
                return cachedBitmap
            }
            val decoded = WallpaperRepository.loadBitmapFromUri(
                context = applicationContext,
                uriString = item.uriString,
                maxDimension = 3072
            )
            if (decoded != null) {
                cachedBitmap?.recycle()
                cachedBitmap = decoded
                cachedItemId = item.id
                cachedUriString = item.uriString
            }
            return decoded
        }
    }

    companion object {
        private const val CADENCE_POLL_INTERVAL_MS = 30_000L
    }
}
