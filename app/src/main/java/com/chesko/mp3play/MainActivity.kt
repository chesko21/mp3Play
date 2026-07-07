package com.chesko.mp3play

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.*
import com.chesko.mp3play.ui.IntroScreen
import com.chesko.mp3play.ui.CustomSplashScreen
import androidx.compose.ui.graphics.toArgb
import com.chesko.mp3play.data.YoutubeDataSource
import com.chesko.mp3play.repository.SongRepository
import com.chesko.mp3play.repository.SettingsRepository
import com.chesko.mp3play.repository.YoutubeRepository
import com.chesko.mp3play.ui.MusicPlayerApp
import com.chesko.mp3play.ui.MusicViewModel
import com.chesko.mp3play.ui.theme.VibeMusicTheme
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.ffmpeg.FFmpeg
import android.util.Log

class MainActivity : ComponentActivity() {
    private var shouldOpenPlayer = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        checkIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )

        val settingsRepository = SettingsRepository(applicationContext)
        val repository = SongRepository(applicationContext, settingsRepository)
        val youtubeDataSource = YoutubeDataSource()

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                YoutubeDL.getInstance().init(applicationContext)
                FFmpeg.getInstance().init(applicationContext)
                youtubeDataSource.updateBinary(applicationContext)
            } catch (e: Exception) {
                Log.e("MainActivity", "Failed to initialize background services", e)
            }
        }

        val youtubeRepository = YoutubeRepository(youtubeDataSource)
        val viewModel: MusicViewModel by viewModels { 
            MusicViewModel.Factory(application, repository, settingsRepository, youtubeRepository)
        }

        setContent {
            val isFromNotification = remember { 
                mutableStateOf(intent?.getStringExtra("NAV_TARGET") == "PLAYER") 
            }
            var showSplash by remember { mutableStateOf(!isFromNotification.value) }
            var showIntro by remember { 
                mutableStateOf(!settingsRepository.isIntroCompleted() && !isFromNotification.value) 
            }
            val isDarkMode by viewModel.isDarkMode
            val isDynamicColor = true

            VibeMusicTheme(darkTheme = isDarkMode, dynamicColor = isDynamicColor) {
                if (showSplash) {
                    CustomSplashScreen(onSplashScreenFinished = { showSplash = false })
                } else if (showIntro) {
                    IntroScreen(onGetStarted = { 
                        settingsRepository.setIntroCompleted(true)
                        showIntro = false 
                    })
                } else {
                    val permissionToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.READ_MEDIA_AUDIO
                } else {
                    Manifest.permission.READ_EXTERNAL_STORAGE
                }

                val launcher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { isGranted ->
                    if (isGranted) {
                        viewModel.initController(this)
                        viewModel.loadSongs()
                    }
                }

                LaunchedEffect(Unit) {
                    launcher.launch(permissionToRequest)
                }

                MusicPlayerApp(
                    viewModel = viewModel,
                    initialShowPlayer = shouldOpenPlayer.value,
                    onPlayerOpened = { shouldOpenPlayer.value = false }
                )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        checkIntent(intent)
    }

    private fun checkIntent(intent: android.content.Intent?) {
        if (intent?.getStringExtra("NAV_TARGET") == "PLAYER") {
            shouldOpenPlayer.value = true
        }
    }
}
