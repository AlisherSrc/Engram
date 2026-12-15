package com.example.engram

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.engram.data.repository.InMemoryEngramRepository
import com.example.engram.notifications.NotificationHelper
import com.example.engram.ui.PresqueVuApp
import com.example.engram.ui.theme.EngramTheme
import com.example.engram.viewmodel.AuthViewModel
import com.example.engram.viewmodel.PresqueVuViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as EngramApplication

        setContent {
            EngramTheme {
                val viewModel: PresqueVuViewModel = viewModel(
                    factory = PresqueVuViewModel.provideFactory(
                        repository = app.repository,
                        quotesRepository = app.quotesRepository,
                        syncRepository = app.syncRepository,
                        onMasteryMilestone = { roomName, accuracyPercent ->
                            NotificationHelper.showMasteryAchievementNotification(
                                context = applicationContext,
                                roomName = roomName,
                                accuracyPercent = accuracyPercent
                            )
                        }
                    )
                )
                val authViewModel: AuthViewModel = viewModel(
                    factory = AuthViewModel.provideFactory(
                        authRepository = app.authRepository,
                        syncRepository = app.syncRepository,
                        workScheduler = app.workScheduler
                    )
                )
                PresqueVuApp(
                    viewModel = viewModel,
                    authViewModel = authViewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PresqueVuPreview() {
    EngramTheme {
        PresqueVuApp(
            viewModel = PresqueVuViewModel(InMemoryEngramRepository()),
            authViewModel = AuthViewModel(),
            modifier = Modifier.fillMaxSize()
        )
    }
}
