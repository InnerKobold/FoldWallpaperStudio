package com.foldstudio.wallpaper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.foldstudio.wallpaper.engine.ScreenLockWallpaperMonitor
import com.foldstudio.wallpaper.ui.FoldWallpaperApp
import com.foldstudio.wallpaper.ui.theme.FoldScapeWallpaperTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ScreenLockWallpaperMonitor.ensureRegistered(applicationContext)
        enableEdgeToEdge()
        setContent {
            FoldScapeWallpaperTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    FoldWallpaperApp(activity = this)
                }
            }
        }
    }
}
