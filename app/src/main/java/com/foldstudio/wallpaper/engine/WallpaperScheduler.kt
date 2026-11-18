package com.foldstudio.wallpaper.engine

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.foldstudio.wallpaper.data.WallpaperRepository
import com.foldstudio.wallpaper.model.RotationScheduleConfig
import com.foldstudio.wallpaper.model.WallpaperItem
import java.util.concurrent.TimeUnit

object WallpaperScheduler {

    private const val UNIQUE_WORK_NAME = "foldscape_wallpaper_rotation"

    fun syncSchedule(context: Context, config: RotationScheduleConfig) {
        ScreenLockWallpaperMonitor.ensureRegistered(context.applicationContext)
        val workManager = WorkManager.getInstance(context)
        if (!config.isAutoRotateEnabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val minutes = config.cadence.minutes.toLong().coerceAtLeast(15L)
        val request = PeriodicWorkRequestBuilder<WallpaperRotationWorker>(minutes, TimeUnit.MINUTES)
            .setInitialDelay(minutes, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    suspend fun rotateNow(context: Context): Result<WallpaperItem> {
        val repo = WallpaperRepository.getInstance(context)
        val config = repo.scheduleConfig.value
        val nextItem = WallpaperRepository.selectNextWallpaper(
            currentId = config.currentWallpaperId,
            items = repo.items.value,
            shuffle = config.shuffleOrder
        ) ?: return Result.failure(IllegalStateException("No enabled wallpapers in collection"))

        val applyResult = WallpaperApplier.applyWallpaper(
            context = context,
            item = nextItem,
            destination = config.destination
        )
        return applyResult.map { nextItem }
    }
}
