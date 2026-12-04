package phaindcrd.presenceforge.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.ui.auto.AutoScreen
import phaindcrd.presenceforge.ui.library.LibraryScreen
import phaindcrd.presenceforge.ui.quests.QuestsScreen
import phaindcrd.presenceforge.ui.settings.SettingsScreen
import phaindcrd.presenceforge.ui.studio.StudioScreen
import phaindcrd.presenceforge.ui.studio.StudioViewModel

private enum class CoreTab(val route: String, val labelRes: Int, val icon: ImageVector) {
    STUDIO("studio", R.string.nav_studio, Icons.Rounded.Tune),
    LIBRARY("library", R.string.nav_library, Icons.Rounded.Bookmarks),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings)
}

@Composable
fun PresenceForgeNavHost(studioViewModel: StudioViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val studioUi by studioViewModel.uiState.collectAsStateWithLifecycle()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: CoreTab.STUDIO.route

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                CoreTab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route ||
                        (tab == CoreTab.SETTINGS && (currentRoute == "auto" || currentRoute == "quests"))
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(CoreTab.STUDIO.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                        label = { Text(stringResource(tab.labelRes)) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = CoreTab.STUDIO.route,
            enterTransition = { fadeIn(tween(150)) },
            exitTransition = { fadeOut(tween(150)) },
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(CoreTab.STUDIO.route) {
                StudioScreen(
                    viewModel = studioViewModel,
                    onNavigateToSettings = {
                        navController.navigate(CoreTab.SETTINGS.route) {
                            popUpTo(CoreTab.STUDIO.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            composable(CoreTab.LIBRARY.route) {
                LibraryScreen(
                    onLoadPreset = { e -> studioViewModel.loadPreset(e); navController.navigate(CoreTab.STUDIO.route) { launchSingleTop = true } },
                    onLoadTemplate = { id, a, apply -> studioViewModel.loadTemplate(id, a, apply); navController.navigate(CoreTab.STUDIO.route) { launchSingleTop = true } },
                    activeTemplateId = studioUi.activeTemplateId,
                    onApplyImageToStudio = { v, large ->
                        studioViewModel.updateActivity { if (large) it.copy(largeImage = v) else it.copy(smallImage = v) }
                        navController.navigate(CoreTab.STUDIO.route) { launchSingleTop = true }
                    },
                    onApplyStyledTextToStudio = { styledText ->
                        studioViewModel.updateActivity { it.copy(name = styledText) }
                        navController.navigate(CoreTab.STUDIO.route) { launchSingleTop = true }
                    }
                )
            }
            composable(CoreTab.SETTINGS.route) {
                SettingsScreen(
                    onOpenAutomations = { navController.navigate("auto") },
                    onOpenQuests = { navController.navigate("quests") }
                )
            }
            composable("auto") { AutoScreen() }
            composable("quests") { QuestsScreen() }
        }
    }
}
