package com.spriteforge.studio.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.spriteforge.studio.ui.baker3d.Baker3DScreen
import com.spriteforge.studio.ui.editor2d.Editor2DScreen
import com.spriteforge.studio.ui.home.HomeHubScreen
import com.spriteforge.studio.ui.model3d.ModelEditor3DScreen
import com.spriteforge.studio.ui.tilemap.TilemapScreen
import com.spriteforge.studio.ui.uikit.FontUiScreen

object StudioRoutes {
    const val HOME = "home_hub"
    const val EDITOR_2D = "editor_2d"
    const val MODEL_3D = "model_3d"
    const val BAKER_3D = "baker_3d"
    const val TILEMAP = "tilemap"
    const val UI_KIT = "ui_kit"
}

@Composable
fun StudioNavGraph() {
    val navController = rememberNavController()

    val switchMode: (String) -> Unit = { route ->
        if (navController.currentDestination?.route != route) {
            navController.navigate(route) {
                popUpTo(navController.graph.startDestinationId) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = StudioRoutes.HOME
    ) {
        composable(StudioRoutes.HOME) {
            HomeHubScreen(onSwitchMode = switchMode)
        }
        composable(StudioRoutes.EDITOR_2D) {
            Editor2DScreen(onSwitchMode = switchMode)
        }
        composable(StudioRoutes.MODEL_3D) {
            ModelEditor3DScreen(onSwitchMode = switchMode)
        }
        composable(StudioRoutes.BAKER_3D) {
            Baker3DScreen(onSwitchMode = switchMode)
        }
        composable(StudioRoutes.TILEMAP) {
            TilemapScreen(onSwitchMode = switchMode)
        }
        composable(StudioRoutes.UI_KIT) {
            FontUiScreen(onSwitchMode = switchMode)
        }
    }
}
