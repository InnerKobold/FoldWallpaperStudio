package com.foldstudio.wallpaper.engine

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.foldstudio.wallpaper.data.WallpaperRepository

class WallpaperRotationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = WallpaperRepository.getInstance(applicationContext)
        val config = repo.scheduleConfig.value
        if (!config.isAutoRotateEnabled) {
            return Result.success()
        }

        val nextItem = WallpaperRepository.selectNextWallpaper(
            currentId = config.currentWallpaperId,
            items = repo.items.value,
            shuffle = config.shuffleOrder
        ) ?: return Result.success()

        val result = WallpaperApplier.applyWallpaper(
            context = applicationContext,
            item = nextItem,
            destination = config.destination
        )
        return if (result.isSuccess) Result.success() else Result.retry()
    }
}
