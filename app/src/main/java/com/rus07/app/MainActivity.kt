package com.rus07.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.rus07.app.audio.AudioEngine
import com.rus07.app.data.UserProgressRepository
import com.rus07.app.ui.Rus07App
import com.rus07.app.ui.theme.Rus07Theme
import com.rus07.app.ui.theme.shouldUseDarkTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var progressRepo: UserProgressRepository

    @Inject
    lateinit var audioEngine: AudioEngine

    override fun onResume() {
        super.onResume()
        audioEngine.refreshVoiceStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val progress by progressRepo.progress.collectAsState()
            val darkTheme = shouldUseDarkTheme(progress.themeMode)

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            Rus07Theme(darkTheme = darkTheme) {
                Rus07App()
            }
        }
    }
}
