package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.di.AppContainer
import com.example.di.OsamaTranslateApplication
import com.example.ui.navigation.ModelsRoute
import com.example.ui.navigation.PlayerRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.StudioRoute
import com.example.ui.screens.ModelsScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.strings.AppCopy
import com.example.ui.theme.OsamaTranslateTheme
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as? OsamaTranslateApplication)?.container
            ?: AppContainer(applicationContext)

        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(appContainer)
            )
            OsamaTranslateRoot(viewModel = viewModel)
        }
    }
}

private data class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun OsamaTranslateRoot(viewModel: MainViewModel) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val modelStates by viewModel.modelStates.collectAsStateWithLifecycle()
    val translationPacks by viewModel.translationPacks.collectAsStateWithLifecycle()
    val downloadingPack by viewModel.downloadingPack.collectAsStateWithLifecycle()
    val diskUsageMb by viewModel.diskUsageMb.collectAsStateWithLifecycle()
    val pipelineState by viewModel.pipelineState.collectAsStateWithLifecycle()

    val copy = remember(preferences.uiArabicRtl) { AppCopy.of(preferences.uiArabicRtl) }
    val layoutDirection = if (preferences.uiArabicRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    OsamaTranslateTheme(darkTheme = preferences.darkTheme) {
        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = backStackEntry?.destination
            val isInPlayer = currentDestination?.hasRoute<PlayerRoute>() == true

            val topDestinations = listOf(
                TopLevelDestination(
                    route = StudioRoute,
                    label = copy.navStudio,
                    selectedIcon = Icons.Filled.VideoLibrary,
                    unselectedIcon = Icons.Outlined.VideoLibrary,
                    testTag = "nav_studio"
                ),
                TopLevelDestination(
                    route = ModelsRoute,
                    label = copy.navModels,
                    selectedIcon = Icons.Filled.DownloadForOffline,
                    unselectedIcon = Icons.Outlined.DownloadForOffline,
                    testTag = "nav_models"
                ),
                TopLevelDestination(
                    route = SettingsRoute,
                    label = copy.navSettings,
                    selectedIcon = Icons.Filled.Settings,
                    unselectedIcon = Icons.Outlined.Settings,
                    testTag = "nav_settings"
                )
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp && !isInPlayer

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (!isInPlayer && !useNavigationRail) {
                            NavigationBar {
                                topDestinations.forEach { dest ->
                                    val selected = when (dest.route) {
                                        is StudioRoute -> currentDestination?.hasRoute<StudioRoute>() == true
                                        is ModelsRoute -> currentDestination?.hasRoute<ModelsRoute>() == true
                                        is SettingsRoute -> currentDestination?.hasRoute<SettingsRoute>() == true
                                        else -> false
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(dest.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag(dest.testTag)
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
                        if (useNavigationRail) {
                            NavigationRail {
                                topDestinations.forEach { dest ->
                                    val selected = when (dest.route) {
                                        is StudioRoute -> currentDestination?.hasRoute<StudioRoute>() == true
                                        is ModelsRoute -> currentDestination?.hasRoute<ModelsRoute>() == true
                                        is SettingsRoute -> currentDestination?.hasRoute<SettingsRoute>() == true
                                        else -> false
                                    }
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(dest.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = StudioRoute,
                            modifier = Modifier.weight(1f)
                        ) {
                            composable<StudioRoute> {
                                StudioScreen(
                                    videos = videos,
                                    isWhisperReady = viewModel.isAnyWhisperInstalled(),
                                    downloadedPacks = translationPacks,
                                    copy = copy,
                                    isArabicUi = preferences.uiArabicRtl,
                                    onOpenVideo = { videoId ->
                                        navController.navigate(PlayerRoute(videoId))
                                    },
                                    onOpenModelsTab = {
                                        navController.navigate(ModelsRoute) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onCreateOrOpenUri = { uri, title, isRemote ->
                                        viewModel.openOrCreateVideo(uri, title, isRemote)
                                    },
                                    onDeleteVideo = { id -> viewModel.deleteVideo(id) }
                                )
                            }

                            composable<ModelsRoute> {
                                ModelsScreen(
                                    modelStates = modelStates,
                                    translationPacks = translationPacks,
                                    downloadingPack = downloadingPack,
                                    diskUsageMb = diskUsageMb,
                                    preferredWhisperId = preferences.preferredWhisperModelId,
                                    copy = copy,
                                    isArabicUi = preferences.uiArabicRtl,
                                    onDownloadModel = viewModel::downloadModel,
                                    onCancelDownload = viewModel::cancelModelDownload,
                                    onDeleteModel = viewModel::deleteModel,
                                    onSelectWhisperModel = viewModel::setPreferredWhisperModel,
                                    onDownloadPack = viewModel::downloadTranslationPack,
                                    onDeletePack = viewModel::deleteTranslationPack,
                                    onClearCaches = viewModel::clearAllCaches
                                )
                            }

                            composable<SettingsRoute> {
                                SettingsScreen(
                                    preferences = preferences,
                                    copy = copy,
                                    onSetUiArabicRtl = viewModel::setUiArabicRtl,
                                    onSetDarkTheme = viewModel::setDarkTheme,
                                    onSetWhisperModel = viewModel::setPreferredWhisperModel,
                                    onSetThreads = viewModel::setInferenceThreads
                                )
                            }

                            composable<PlayerRoute> { entry ->
                                val route = entry.toRoute<PlayerRoute>()
                                val video by viewModel.observeVideo(route.videoId)
                                    .collectAsStateWithLifecycle(initialValue = null)
                                val cues by viewModel.observeCues(route.videoId)
                                    .collectAsStateWithLifecycle(initialValue = emptyList())
                                val dubStatus = remember(preferences.targetLanguage, preferences.voiceGender, modelStates) {
                                    viewModel.inspectDubbingStatus(preferences.targetLanguage, preferences.voiceGender)
                                }

                                PlayerScreen(
                                    video = video,
                                    cues = cues,
                                    preferences = preferences,
                                    pipelineState = pipelineState,
                                    dubEngineStatus = dubStatus,
                                    copy = copy,
                                    isArabicUi = preferences.uiArabicRtl,
                                    onBack = { navController.popBackStack() },
                                    onStartPipeline = viewModel::startTranslationPipeline,
                                    onStopPipeline = viewModel::stopTranslationPipeline,
                                    onSaveProgress = viewModel::savePlaybackProgress,
                                    onSpeakCue = viewModel::speakCue,
                                    onStopDubbing = viewModel::stopDubbingAudio,
                                    onSetSourceLang = viewModel::setSourceLanguage,
                                    onSetTargetLang = viewModel::setTargetLanguage,
                                    onSwapLanguages = viewModel::swapLanguages,
                                    onSetOriginalVolume = viewModel::setOriginalAudioVolume,
                                    onSetDubbingEnabled = viewModel::setDubbingEnabled,
                                    onSetVoiceGender = viewModel::setVoiceGender,
                                    onSetDubbingSpeed = viewModel::setDubbingSpeed,
                                    onUpdateSubtitleStyle = viewModel::updateSubtitleStyle,
                                    onBuildSrt = viewModel::buildSrtContent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
