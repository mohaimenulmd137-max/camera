package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.CameraStudioScreen
import com.example.ui.screens.CombineStudioScreen
import com.example.ui.theme.CineToonTheme
import com.example.viewmodel.CineToonViewModel
import kotlinx.serialization.Serializable

@Serializable
object CameraStudioRoute

@Serializable
object CombineStudioRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            CineToonTheme {
                val navController = rememberNavController()
                val cineToonViewModel: CineToonViewModel = viewModel()

                NavHost(
                    navController = navController,
                    startDestination = CameraStudioRoute
                ) {
                    composable<CameraStudioRoute> {
                        CameraStudioScreen(
                            viewModel = cineToonViewModel,
                            onNavigateToCombineStudio = {
                                navController.navigate(CombineStudioRoute)
                            }
                        )
                    }
                    composable<CombineStudioRoute> {
                        CombineStudioScreen(
                            viewModel = cineToonViewModel,
                            onNavigateBack = {
                                navController.popBackStack()
                            }
                        )
                    }
                }
            }
        }
    }
}
