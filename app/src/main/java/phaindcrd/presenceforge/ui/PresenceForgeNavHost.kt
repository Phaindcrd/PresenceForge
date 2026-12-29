package phaindcrd.presenceforge.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.domain.AppUpdateMonitor
import phaindcrd.presenceforge.domain.UpdateChecker
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.PresenceKeeperService
import phaindcrd.presenceforge.ui.auto.AutoScreen
import phaindcrd.presenceforge.ui.library.LibraryScreen
import phaindcrd.presenceforge.ui.quests.QuestsScreen
import phaindcrd.presenceforge.ui.settings.SettingsScreen
import phaindcrd.presenceforge.ui.studio.StudioScreen
import phaindcrd.presenceforge.ui.studio.StudioViewModel
import phaindcrd.presenceforge.ui.theme.LocalPresenceColors
import phaindcrd.presenceforge.ui.theme.LocalReducedMotion
import phaindcrd.presenceforge.ui.theme.PresenceEmphasizedEasing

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

private const val NAV_ANIM_MS = 200

@Composable
fun PresenceForgeNavHost(studioViewModel: StudioViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val semantic = LocalPresenceColors.current
    val activeMarkers by remember(studioViewModel) {
        studioViewModel.uiState
            .map { it.activeTemplateId to it.activePresetId }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null to null)
    val isLiveHud by remember {
        PresenceKeeperService.snapshot
            .map { it.status == KeeperPublishStatus.LIVE }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)
    val hasUpdateBadge by remember {
        AppUpdateMonitor.state
            .map { UpdateChecker.hasUpdateAvailable(it) }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)

    LaunchedEffect(Unit) {
        delay(1_500L)
        AppUpdateMonitor.checkOnStartupIfNeeded(BuildConfig.VERSION_NAME)
    }

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: CoreTab.STUDIO.route
    val reducedMotion = LocalReducedMotion.current

    val navigateToTab: (CoreTab) -> Unit = remember(navController) {
        { tab ->
            navController.navigate(tab.route) {
                popUpTo(CoreTab.STUDIO.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 0.5.dp, color = semantic.border.copy(alpha = 0.7f))
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    CoreTab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route ||
                            (tab == CoreTab.SETTINGS && (currentRoute == "auto" || currentRoute == "quests"))
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (tab == CoreTab.SETTINGS && (currentRoute == "auto" || currentRoute == "quests")) {
                                    navController.popBackStack(CoreTab.SETTINGS.route, inclusive = false)
                                } else if (currentRoute != tab.route) {
                                    navigateToTab(tab)
                                }
                            },
                            icon = {
                                Box {
                                    Icon(tab.icon, contentDescription = stringResource(tab.labelRes))
                                    val dotColor = when {
                                        tab == CoreTab.STUDIO && isLiveHud -> semantic.success
                                        tab == CoreTab.SETTINGS && hasUpdateBadge -> semantic.warning
                                        else -> null
                                    }
                                    if (dotColor != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .align(Alignment.TopEnd)
                                                .offset(x = 3.dp, y = (-2).dp)
                                                .background(MaterialTheme.colorScheme.surface, CircleShape)
                                                .padding(1.5.dp)
                                                .background(dotColor, CircleShape)
                                        )
                                    }
                                }
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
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
                    fadeIn(tween(NAV_ANIM_MS, easing = PresenceEmphasizedEasing)) +
                        slideInHorizontally(tween(NAV_ANIM_MS, easing = PresenceEmphasizedEasing)) { fullWidth ->
                            (fullWidth * 0.06f * dir).toInt()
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
                    fadeOut(tween(NAV_ANIM_MS - 50, easing = PresenceEmphasizedEasing)) +
                        slideOutHorizontally(tween(NAV_ANIM_MS, easing = PresenceEmphasizedEasing)) { fullWidth ->
                            (fullWidth * 0.04f * dir).toInt()
                        }
                }
            },
            popEnterTransition = {
                if (reducedMotion) {
                    EnterTransition.None
                } else {
                    fadeIn(tween(NAV_ANIM_MS, easing = PresenceEmphasizedEasing)) +
                        slideInHorizontally(tween(NAV_ANIM_MS, easing = PresenceEmphasizedEasing)) { fullWidth ->
                            -(fullWidth * 0.06f).toInt()
                        }
                }
            },
            popExitTransition = {
                if (reducedMotion) {
                    ExitTransition.None
                } else {
                    fadeOut(tween(NAV_ANIM_MS - 50, easing = PresenceEmphasizedEasing)) +
                        slideOutHorizontally(tween(NAV_ANIM_MS, easing = PresenceEmphasizedEasing)) { fullWidth ->
                            (fullWidth * 0.06f).toInt()
                        }
                }
            },
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(CoreTab.STUDIO.route) {
                StudioScreen(
                    viewModel = studioViewModel,
                    onNavigateToSettings = { navigateToTab(CoreTab.SETTINGS) }
                )
            }
            composable(CoreTab.LIBRARY.route) {
                LibraryScreen(
                    onLoadPreset = { e ->
                        studioViewModel.loadPreset(e)
                        navigateToTab(CoreTab.STUDIO)
                    },
                    onApplyPreset = { e ->
                        studioViewModel.applyPreset(e)
                        navigateToTab(CoreTab.STUDIO)
                    },
                    onLoadTemplate = { id, a, apply ->
                        studioViewModel.loadTemplate(id, a, apply)
                        navigateToTab(CoreTab.STUDIO)
                    },
                    activeTemplateId = activeMarkers.first,
                    activePresetId = activeMarkers.second
                )
            }
            composable(CoreTab.SETTINGS.route) {
                SettingsScreen()
            }
            composable("auto") { AutoScreen() }
            composable("quests") { QuestsScreen() }
        }
    }
}
