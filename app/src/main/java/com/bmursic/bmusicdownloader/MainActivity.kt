package com.bmursic.bmusicdownloader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import com.bmursic.bmusicdownloader.ui.BMusicDownloaderApp
import com.bmursic.bmusicdownloader.ui.theme.BMusicDownloaderTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 顶部是深色松石绿封面，状态栏图标固定用浅色；滚动离开封面后 HomeScreen 会恢复深色图标。
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        setContent {
            BMusicDownloaderTheme {
                BMusicDownloaderApp()
            }
        }
    }
}

