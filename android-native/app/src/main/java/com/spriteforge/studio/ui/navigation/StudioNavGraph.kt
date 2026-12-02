package com.spriteforge.studio.ui.navigation

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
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
    val context = LocalContext.current
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    var showExitConfirmDialog by remember { mutableStateOf(false) }

    val homeVm: com.spriteforge.studio.ui.home.HomeHubViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val editor2DVm: com.spriteforge.studio.ui.editor2d.Editor2DViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val model3DVm: com.spriteforge.studio.ui.model3d.ModelEditor3DViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val baker3DVm: com.spriteforge.studio.ui.baker3d.Baker3DViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val tilemapVm: com.spriteforge.studio.ui.tilemap.TilemapViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val fontUiVm: com.spriteforge.studio.ui.uikit.FontUiViewModel = androidx.lifecycle.viewmodel.compose.viewModel()

    BackHandler(enabled = !showExitConfirmDialog && (currentRoute == null || currentRoute == StudioRoutes.HOME)) {
        showExitConfirmDialog = true
    }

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
            HomeHubScreen(onSwitchMode = switchMode, vm = homeVm)
        }
        composable(StudioRoutes.EDITOR_2D) {
            Editor2DScreen(onSwitchMode = switchMode, vm = editor2DVm)
        }
        composable(StudioRoutes.MODEL_3D) {
            ModelEditor3DScreen(onSwitchMode = switchMode, vm = model3DVm)
        }
        composable(StudioRoutes.BAKER_3D) {
            Baker3DScreen(onSwitchMode = switchMode, vm = baker3DVm)
        }
        composable(StudioRoutes.TILEMAP) {
            TilemapScreen(onSwitchMode = switchMode, vm = tilemapVm)
        }
        composable(StudioRoutes.UI_KIT) {
            FontUiScreen(onSwitchMode = switchMode, vm = fontUiVm)
        }
    }

    if (showExitConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showExitConfirmDialog = false },
            title = {
                Text(
                    text = "Exit ShilpyPix Studio?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text("Your 2D sprites, 3D models, and tilemaps remain saved on this device. Do you want to close the app?")
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirmDialog = false }) {
                    Text("Stay")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirmDialog = false
                        (context as? Activity)?.finish()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF4444),
                        contentColor = Color.White
                    )
                ) {
                    Text("Exit App")
                }
            }
        )
    }
}
