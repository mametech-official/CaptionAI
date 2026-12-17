package com.captionai.app.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.captionai.app.ui.editor.EditorScreen
import com.captionai.app.ui.editor.ExportProgressScreen
import com.captionai.app.ui.home.HomeScreen
import com.captionai.app.ui.settings.SettingsScreen
import com.captionai.app.ui.styles.StylesScreen

@Composable
fun AppNav(vm: EditorViewModel) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onVideoPicked = { uri ->
                    vm.setVideo(uri)
                    nav.navigate("editor")
                },
                onSettings = { nav.navigate("settings") }
            )
        }
        composable("editor") {
            EditorScreen(
                vm = vm,
                onBack = { nav.popBackStack() },
                onOpenStyles = { tab -> nav.navigate("styles/$tab") },
                onOpenSettings = { nav.navigate("settings") },
                onExportStarted = { nav.navigate("export") }
            )
        }
        composable(
            route = "styles/{tab}",
            arguments = listOf(navArgument("tab") { type = NavType.IntType })
        ) { entry ->
            StylesScreen(
                vm = vm,
                initialTab = entry.arguments?.getInt("tab") ?: 0,
                onBack = { nav.popBackStack() }
            )
        }
        composable("settings") {
            SettingsScreen(vm = vm, onBack = { nav.popBackStack() })
        }
        composable("export") {
            ExportProgressScreen(onBack = { nav.popBackStack() })
        }
    }
}
