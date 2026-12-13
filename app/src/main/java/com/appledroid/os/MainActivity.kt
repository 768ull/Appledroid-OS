package com.appledroid.os

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.View

class MainActivity : Activity() {
    private lateinit var shell: AppledroidShellView

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
        shell = AppledroidShellView(this)
        setContentView(shell)
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (::shell.isInitialized && shell.handleBack()) return
        super.onBackPressed()
    }
}
