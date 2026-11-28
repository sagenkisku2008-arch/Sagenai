package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ui.screens.CreationsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleBright
import com.example.ui.viewmodel.StudioViewModel

object NavRoutes {
    const val STUDIO = "studio"
    const val CREATIONS = "creations"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val PLAYER = "player/{jobId}"

    fun playerRoute(jobId: String): String = "player/$jobId"
}

private data class BottomNavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topLevelDestinations = listOf(
    BottomNavDestination(
        route = NavRoutes.STUDIO,
        labelRes = R.string.nav_studio,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome
    ),
    BottomNavDestination(
        route = NavRoutes.CREATIONS,
        labelRes = R.string.nav_creations,
        selectedIcon = Icons.Filled.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary
    ),
    BottomNavDestination(
        route = NavRoutes.HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History
    ),
    BottomNavDestination(
        route = NavRoutes.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )
)

@Composable
fun SagenAppShell(
    viewModel: StudioViewModel,
    snackbarHostState: SnackbarHostState
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val showChrome = topLevelDestinations.any { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    }

    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val backendHealth by viewModel.backendHealth.collectAsStateWithLifecycle()
    val activeJob by viewModel.activeTrackedJob.collectAsStateWithLifecycle()
    val completedCreations by viewModel.completedCreations.collectAsStateWithLifecycle()
    val allHistory by viewModel.allHistory.collectAsStateWithLifecycle()
    val userSettings by viewModel.userSettings.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        actionColor = NeonPurpleBright
                    )
                }
            },
            bottomBar = {
                if (showChrome && !useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        topLevelDestinations.forEach { destination ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.route == destination.route
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = stringResource(destination.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(destination.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonPurpleBright,
                                    selectedTextColor = NeonPurpleBright,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${destination.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        topLevelDestinations.forEach { destination ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.route == destination.route
                            } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(destination.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = stringResource(destination.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(destination.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = NeonPurple,
                                    selectedTextColor = NeonPurpleBright,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_${destination.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = NavRoutes.STUDIO,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(NavRoutes.STUDIO) {
                        StudioScreen(
                            formState = formState,
                            backendHealth = backendHealth,
                            activeJob = activeJob,
                            recentCreations = completedCreations,
                            onModeChange = viewModel::setGenerationMode,
                            onPromptChange = viewModel::updatePrompt,
                            onImageSelected = viewModel::setSelectedImageUri,
                            onStyleSelect = viewModel::selectStyle,
                            onDurationSelect = viewModel::selectDuration,
                            onResolutionSelect = viewModel::selectResolution,
                            onApplySuggestion = viewModel::applyPromptSuggestion,
                            onGenerateClick = viewModel::generateVideo,
                            onRefreshHealth = { viewModel.refreshBackendHealth() },
                            onOpenSettings = { navigateTopLevel(NavRoutes.SETTINGS) },
                            onOpenCreations = { navigateTopLevel(NavRoutes.CREATIONS) },
                            onWatchVideo = { jobId -> navController.navigate(NavRoutes.playerRoute(jobId)) },
                            onRetryJob = viewModel::retryJob,
                            onDismissActiveJob = viewModel::dismissTrackedJob,
                            onDownloadVideo = viewModel::downloadVideoToGallery,
                            onShareVideo = viewModel::shareVideo,
                            onDeleteVideo = viewModel::deleteCreation
                        )
                    }

                    composable(NavRoutes.CREATIONS) {
                        CreationsScreen(
                            creations = completedCreations,
                            downloadingJobIds = formState.downloadingJobIds,
                            onPlayVideo = { jobId -> navController.navigate(NavRoutes.playerRoute(jobId)) },
                            onDownloadVideo = viewModel::downloadVideoToGallery,
                            onShareVideo = viewModel::shareVideo,
                            onDeleteVideo = viewModel::deleteCreation
                        )
                    }

                    composable(NavRoutes.HISTORY) {
                        HistoryScreen(
                            historyItems = allHistory,
                            onPlayVideo = { jobId -> navController.navigate(NavRoutes.playerRoute(jobId)) },
                            onRetryJob = viewModel::retryJob,
                            onReusePrompt = { entity ->
                                viewModel.reuseHistoryItem(entity)
                                navigateTopLevel(NavRoutes.STUDIO)
                            },
                            onDeleteItem = viewModel::deleteCreation
                        )
                    }

                    composable(NavRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = userSettings,
                            backendHealth = backendHealth,
                            storageStats = storageStats,
                            onSaveBackendUrl = viewModel::saveBackendUrl,
                            onRefreshHealth = { viewModel.refreshBackendHealth() },
                            onUpdateDefaultStyle = viewModel::updateDefaultStyle,
                            onUpdateDefaultDuration = viewModel::updateDefaultDuration,
                            onUpdateDefaultResolution = viewModel::updateDefaultResolution,
                            onUpdateAutoDownload = viewModel::updateAutoDownload,
                            onClearFailedJobs = viewModel::clearFailedJobs
                        )
                    }

                    composable(
                        route = NavRoutes.PLAYER,
                        arguments = listOf(navArgument("jobId") { type = NavType.StringType })
                    ) { entry ->
                        val jobId = entry.arguments?.getString("jobId").orEmpty()
                        val creation by viewModel.observeJobById(jobId).collectAsStateWithLifecycle()
                        VideoPlayerScreen(
                            creation = creation,
                            isDownloading = jobId in formState.downloadingJobIds,
                            onBack = { navController.popBackStack() },
                            onDownload = viewModel::downloadVideoToGallery,
                            onShare = viewModel::shareVideo
                        )
                    }
                }
            }
        }
    }
}
