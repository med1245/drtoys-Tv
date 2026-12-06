package com.zamantv.tv

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.zamantv.tv.ui.ZamanTvApp
import com.zamantv.tv.ui.theme.ZamanTvTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TvViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()
        setContent {
            ZamanTvTheme {
                ZamanTvApp(viewModel)
            }
        }
    }

    /** Hardware remote media keys are handled at the activity level so they always work. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK -> viewModel.togglePlayPause()

            KeyEvent.KEYCODE_MEDIA_PLAY -> viewModel.resume()
            KeyEvent.KEYCODE_MEDIA_PAUSE -> viewModel.pause()
            KeyEvent.KEYCODE_MEDIA_NEXT -> viewModel.nextChannel()
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> viewModel.previousChannel()
            KeyEvent.KEYCODE_CHANNEL_UP -> viewModel.nextChannel()
            KeyEvent.KEYCODE_CHANNEL_DOWN -> viewModel.previousChannel()
            KeyEvent.KEYCODE_MUTE -> viewModel.toggleMute()
            KeyEvent.KEYCODE_VOLUME_UP -> viewModel.adjustVolume(0.05f)
            KeyEvent.KEYCODE_VOLUME_DOWN -> viewModel.adjustVolume(-0.05f)
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    override fun onBackPressed() {
        if (!viewModel.back()) {
            super.onBackPressed()
        }
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
