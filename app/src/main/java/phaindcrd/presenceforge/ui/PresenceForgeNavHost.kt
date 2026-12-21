package phaindcrd.presenceforge.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.ui.auto.AutoScreen
import phaindcrd.presenceforge.ui.library.LibraryScreen
import phaindcrd.presenceforge.ui.quests.QuestsScreen
import phaindcrd.presenceforge.ui.settings.SettingsScreen
import phaindcrd.presenceforge.ui.studio.StudioScreen
import phaindcrd.presenceforge.ui.studio.StudioViewModel
import phaindcrd.presenceforge.ui.theme.LocalReducedMotion

private enum class CoreTab(val route: String, val index: Int, val labelRes: Int, val icon: ImageVector) {
    STUDIO("studio", 0, R.string.nav_studio, Icons.Rounded.Tune),
    LIBRARY("library", 1, R.string.nav_library, Icons.Rounded.Bookmarks),
    SETTINGS("settings", 2, R.string.nav_settings, Icons.Rounded.Settings);

    companion object {
        fun indexOfRoute(route: String?): Int = when (route) {
            STUDIO.route -> STUDIO.index
            LIBRARY.route -> LIBRARY.index
            SETTINGS.route -> SETTINGS.index
            "auto", "quests" -> 3
            else -> 0
        }
    }
}

private const val NAV_ANIM_MS = 210

@Composable
fun PresenceForgeNavHost(studioViewModel: StudioViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val activeMarkers by remember(studioViewModel) {
        studioViewModel.uiState
            .map { it.activeTemplateId to it.activePresetId }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null to null)
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: CoreTab.STUDIO.route
    val reducedMotion = LocalReducedMotion.current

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
                            if (tab == CoreTab.SETTINGS && (currentRoute == "auto" || currentRoute == "quests")) {
                                navController.popBackStack(CoreTab.SETTINGS.route, inclusive = false)
                            } else if (currentRoute != tab.route) {
                                navController.navigate(tab.route) {
                                    popUpTo(CoreTab.STUDIO.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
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
            enterTransition = {
                if (reducedMotion) {
                    EnterTransition.None
                } else {
                    val fromIdx = CoreTab.indexOfRoute(initialState.destination.route)
                    val toIdx = CoreTab.indexOfRoute(targetState.destination.route)
                    val dir = if (toIdx >= fromIdx) 1 else -1
                    fadeIn(tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)) { fullWidth ->
                            (fullWidth * 0.08f * dir).toInt()
                        }
                }
            },
            exitTransition = {
                if (reducedMotion) {
                    ExitTransition.None
                } else {
                    val fromIdx = CoreTab.indexOfRoute(initialState.destination.route)
                    val toIdx = CoreTab.indexOfRoute(targetState.destination.route)
                    val dir = if (toIdx >= fromIdx) -1 else 1
                    fadeOut(tween(NAV_ANIM_MS - 40, easing = FastOutSlowInEasing)) +
                        slideOutHorizontally(tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)) { fullWidth ->
                            (fullWidth * 0.06f * dir).toInt()
                        }
                }
            },
            popEnterTransition = {
                if (reducedMotion) {
                    EnterTransition.None
                } else {
                    fadeIn(tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)) { fullWidth ->
                            -(fullWidth * 0.08f).toInt()
                        }
                }
            },
            popExitTransition = {
                if (reducedMotion) {
                    ExitTransition.None
                } else {
                    fadeOut(tween(NAV_ANIM_MS - 40, easing = FastOutSlowInEasing)) +
                        slideOutHorizontally(tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)) { fullWidth ->
                            (fullWidth * 0.08f).toInt()
                        }
                }
            },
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
                    onLoadPreset = { e ->
                        studioViewModel.loadPreset(e)
                        navController.navigate(CoreTab.STUDIO.route) {
                            popUpTo(CoreTab.STUDIO.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onApplyPreset = { e ->
                        studioViewModel.applyPreset(e)
                        navController.navigate(CoreTab.STUDIO.route) {
                            popUpTo(CoreTab.STUDIO.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onLoadTemplate = { id, a, apply ->
                        studioViewModel.loadTemplate(id, a, apply)
                        navController.navigate(CoreTab.STUDIO.route) {
                            popUpTo(CoreTab.STUDIO.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    activeTemplateId = activeMarkers.first,
                    activePresetId = activeMarkers.second,
                    onApplyImageToStudio = { v, large ->
                        studioViewModel.updateActivity { if (large) it.copy(largeImage = v) else it.copy(smallImage = v) }
                        navController.navigate(CoreTab.STUDIO.route) {
                            popUpTo(CoreTab.STUDIO.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onApplyStyledTextToStudio = { styledText ->
                        studioViewModel.updateActivity { it.copy(name = styledText) }
                        navController.navigate(CoreTab.STUDIO.route) {
                            popUpTo(CoreTab.STUDIO.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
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
