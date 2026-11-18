package com.foldstudio.wallpaper.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.foldstudio.wallpaper.data.WallpaperRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Dynamically listens for [Intent.ACTION_SCREEN_OFF] broadcasts and advances the
 * active wallpaper whenever the phone is locked and [rotateOnScreenLock] is enabled.
 */
object ScreenLockWallpaperMonitor {

    const val MIN_LOCK_ROTATION_INTERVAL_MS = 1_500L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var isRegistered = false

    @Volatile
    private var lastLockRotationMillis = 0L

    fun shouldTriggerLockRotation(
        rotateOnScreenLock: Boolean,
        nowMillis: Long,
        lastLockRotationMillis: Long
    ): Boolean {
        if (!rotateOnScreenLock) return false
        if (lastLockRotationMillis <= 0L) return true
        return (nowMillis - lastLockRotationMillis) >= MIN_LOCK_ROTATION_INTERVAL_MS
    }

    fun ensureRegistered(context: Context) {
        if (isRegistered) return
        val appContext = context.applicationContext
        synchronized(this) {
            if (isRegistered) return
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    if (intent?.action != Intent.ACTION_SCREEN_OFF) return
                    val now = System.currentTimeMillis()
                    val repo = WallpaperRepository.getInstance(appContext)
                    val config = repo.scheduleConfig.value
                    val allowed = synchronized(this@ScreenLockWallpaperMonitor) {
                        if (shouldTriggerLockRotation(
                                rotateOnScreenLock = config.rotateOnScreenLock,
                                nowMillis = now,
                                lastLockRotationMillis = lastLockRotationMillis
                            )
                        ) {
                            lastLockRotationMillis = now
                            true
                        } else {
                            false
                        }
                    }
                    if (!allowed) return

                    val pendingResult = runCatching { goAsync() }.getOrNull()
                    scope.launch {
                        try {
                            WallpaperScheduler.rotateNow(appContext)
                        } finally {
                            pendingResult?.finish()
                        }
                    }
                }
            }
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            runCatching {
                ContextCompat.registerReceiver(
                    appContext,
                    receiver,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED
                )
                isRegistered = true
            }
        }
    }
}
