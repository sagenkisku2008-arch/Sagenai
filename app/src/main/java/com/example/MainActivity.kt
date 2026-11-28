package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.AppDatabase
import com.example.data.local.LocalVideoStorageManager
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.DynamicBackendClient
import com.example.data.repository.VideoGenerationRepository
import com.example.ui.navigation.SagenAppShell
import com.example.ui.theme.SagenAIVideoTheme
import com.example.ui.viewmodel.StudioUiEvent
import com.example.ui.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {

    private val repository: VideoGenerationRepository by lazy {
        val db = AppDatabase.getInstance(applicationContext)
        VideoGenerationRepository(
            dao = db.videoCreationDao(),
            preferences = UserPreferencesRepository(applicationContext),
            backendClient = DynamicBackendClient(),
            storageManager = LocalVideoStorageManager(applicationContext)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            SagenAIVideoTheme {
                val studioViewModel: StudioViewModel = viewModel(
                    factory = StudioViewModel.Factory(repository)
                )
                val snackbarHostState = remember { SnackbarHostState() }
                val context = LocalContext.current

                LaunchedEffect(Unit) {
                    studioViewModel.events.collect { event ->
                        when (event) {
                            is StudioUiEvent.ShowMessage -> {
                                snackbarHostState.showSnackbar(
                                    message = event.message,
                                    duration = if (event.isError) SnackbarDuration.Long else SnackbarDuration.Short
                                )
                            }
                            is StudioUiEvent.LaunchShareIntent -> {
                                val chooser = Intent.createChooser(event.intent, "Share AI Video")
                                context.startActivity(chooser)
                            }
                            is StudioUiEvent.OpenVideoPlayer -> Unit
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    SagenAppShell(
                        viewModel = studioViewModel,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }
    }
}
