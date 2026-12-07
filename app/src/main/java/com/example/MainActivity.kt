package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.localization.LocalAppStrings
import com.example.localization.LocalizationCatalog
import com.example.ui.AlfaUdmViewModel
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MediaDownloaderScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.AlfaUdmTheme
import com.example.ui.theme.ThemeMode

const val ROUTE_HOME = "home"
const val ROUTE_DOWNLOADS = "downloads"
const val ROUTE_MEDIA = "media"
const val ROUTE_PLAYER = "player"
const val ROUTE_TOOLS = "tools"
const val ROUTE_SETTINGS = "settings"

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    private var pendingSharedText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        pendingSharedText = extractIncomingLink(intent)

        setContent {
            val viewModel: AlfaUdmViewModel = viewModel()

            LaunchedEffect(pendingSharedText) {
                pendingSharedText?.let { shared ->
                    viewModel.handleIncomingSharedText(shared)
                    pendingSharedText = null
                }
            }

            AlfaUdmApp(
                viewModel = viewModel,
                onEnterPipMode = { enterPipIfSupported() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingSharedText = extractIncomingLink(intent)
    }

    private fun extractIncomingLink(intent: Intent?): String? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        }
    }

    private fun enterPipIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlfaUdmApp(
    viewModel: AlfaUdmViewModel,
    onEnterPipMode: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allDownloads by viewModel.allDownloads.collectAsStateWithLifecycle()
    val queueDownloads by viewModel.queueDownloads.collectAsStateWithLifecycle()
    val completedDownloads by viewModel.completedDownloads.collectAsStateWithLifecycle()
    val savedSubtitles by viewModel.savedSubtitles.collectAsStateWithLifecycle()
    val totalSpeedBps by viewModel.totalSpeedBps.collectAsStateWithLifecycle()
    val urlInput by viewModel.urlInput.collectAsStateWithLifecycle()
    val probeState by viewModel.probeState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val clipboardSuggestion by viewModel.clipboardDetectedUrl.collectAsStateWithLifecycle()
    val isExtractingAudio by viewModel.isExtractingAudio.collectAsStateWithLifecycle()
    val storageVolumes by viewModel.storageVolumes.collectAsStateWithLifecycle()
    val windowsTargetPath = remember(settings.windowsPcDisk, settings.windowsPcDownloadFolder) {
        "${settings.windowsPcDisk.trimEnd('\\', '/')}\\${settings.windowsPcDownloadFolder}"
    }

    val appStrings = remember(settings.languageCode) {
        LocalizationCatalog.stringsFor(settings.languageCode)
    }
    val layoutDirection = remember(settings.languageCode, settings.forceRtl) {
        LocalizationCatalog.layoutDirectionFor(settings.languageCode, settings.forceRtl)
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (!granted) viewModel.setNotifications(false)
        }
    )

    LaunchedEffect(settings.notificationsEnabled) {
        if (settings.notificationsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val perm = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            if (perm != PackageManager.PERMISSION_GRANTED) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.checkClipboardForUrl(forcePopulate = false)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    var toolsMediaTitle by remember { mutableStateOf("Alfa Media") }

    val navItems = remember(appStrings) {
        listOf(
            NavDestinationItem(ROUTE_HOME, appStrings.navHome, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            NavDestinationItem(ROUTE_DOWNLOADS, appStrings.navDownloads, Icons.Filled.Download, Icons.Outlined.Download, "nav_downloads"),
            NavDestinationItem(ROUTE_MEDIA, appStrings.navDownloader, Icons.Filled.Movie, Icons.Outlined.Movie, "nav_media"),
            NavDestinationItem(ROUTE_PLAYER, appStrings.navPlayer, Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle, "nav_player"),
            NavDestinationItem(ROUTE_TOOLS, appStrings.navTools, Icons.Filled.Build, Icons.Outlined.Build, "nav_tools"),
            NavDestinationItem(ROUTE_SETTINGS, appStrings.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
        )
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    AlfaUdmTheme(themeMode = settings.themeMode) {
        CompositionLocalProvider(
            LocalLayoutDirection provides layoutDirection,
            LocalAppStrings provides appStrings
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = appStrings.appTitle,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                            },
                            actions = {
                                IconButton(
                                    onClick = {
                                        val nextMode = when (settings.themeMode) {
                                            ThemeMode.DARK -> ThemeMode.LIGHT
                                            ThemeMode.LIGHT -> ThemeMode.DARK
                                            ThemeMode.SYSTEM -> ThemeMode.DARK
                                        }
                                        viewModel.setThemeMode(nextMode)
                                    },
                                    modifier = Modifier.testTag("top_theme_toggle")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = "Quick Settings",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar {
                                navItems.forEach { item ->
                                    val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(item.route) },
                                        icon = {
                                            Icon(
                                                if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label, maxLines = 1) },
                                        modifier = Modifier.testTag(item.testTag)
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
                        if (useNavRail) {
                            NavigationRail {
                                navItems.forEach { item ->
                                    val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(item.route) },
                                        icon = {
                                            Icon(
                                                if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label) },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = ROUTE_HOME,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 960.dp)
                                    .align(Alignment.CenterVertically)
                            ) {
                                composable(ROUTE_HOME) {
                                    HomeScreen(
                                        urlInput = urlInput,
                                        onUrlChange = viewModel::updateUrlInput,
                                        clipboardSuggestion = clipboardSuggestion,
                                        onDismissClipboard = viewModel::dismissClipboardSuggestion,
                                        onGrabClipboard = { viewModel.checkClipboardForUrl(forcePopulate = true) },
                                        onStartDownload = { url, delayMins ->
                                            viewModel.startDirectDownload(url = url, delayMinutes = delayMins)
                                        },
                                        onBatchEnqueue = viewModel::enqueueBatchUrls,
                                        onInspectUrl = { url ->
                                            viewModel.inspectMediaUrl(url)
                                            navigateTopLevel(ROUTE_MEDIA)
                                        },
                                        onSelectPreset = { preset ->
                                            viewModel.loadAuthorizedPreset(preset)
                                            navigateTopLevel(ROUTE_MEDIA)
                                        },
                                        presets = viewModel.authorizedPresets,
                                        allDownloads = allDownloads,
                                        totalSpeedBps = totalSpeedBps,
                                        settings = settings,
                                        onPauseTask = viewModel::pauseDownload,
                                        onResumeTask = viewModel::resumeDownload,
                                        onPauseAll = viewModel::pauseAll,
                                        onResumeAll = viewModel::resumeAll,
                                        onOpenDownloadsTab = { navigateTopLevel(ROUTE_DOWNLOADS) }
                                    )
                                }

                                composable(ROUTE_DOWNLOADS) {
                                    DownloadsScreen(
                                        allDownloads = allDownloads,
                                        queueDownloads = queueDownloads,
                                        completedDownloads = completedDownloads,
                                        observeSegments = viewModel::observeSegments,
                                        onPause = viewModel::pauseDownload,
                                        onResume = viewModel::resumeDownload,
                                        onRetry = viewModel::retryDownload,
                                        onDelete = viewModel::deleteDownload,
                                        onBoostPriority = viewModel::boostPriority,
                                        onPlay = { task ->
                                            viewModel.playTaskInIntegratedPlayer(task)
                                            navigateTopLevel(ROUTE_PLAYER)
                                        },
                                        onExport = viewModel::exportToPublicDownloads,
                                        onShare = viewModel::shareTask,
                                        onShareUrl = { task -> viewModel.shareLinkUrl(task.title, task.url) },
                                        onShareDetails = viewModel::shareTaskDetails,
                                        onCopyUrl = { task -> viewModel.copyLinkToClipboard(task.url) },
                                        onSendToWindowsPc = { task ->
                                            viewModel.shareTransferToWindowsPc(task, task.url, task.title)
                                        },
                                        windowsTargetPath = windowsTargetPath,
                                        onOpenExternal = viewModel::openExternal,
                                        onClearHistory = viewModel::clearCompletedHistory
                                    )
                                }

                                composable(ROUTE_MEDIA) {
                                    MediaDownloaderScreen(
                                        urlInput = urlInput,
                                        onUrlChange = viewModel::updateUrlInput,
                                        probeState = probeState,
                                        presets = viewModel.authorizedPresets,
                                        defaultVideoQuality = settings.defaultVideoQuality,
                                        defaultAudioFormat = settings.defaultAudioFormat,
                                        onInspectUrl = viewModel::inspectMediaUrl,
                                        onSelectPreset = viewModel::loadAuthorizedPreset,
                                        onDownloadVideo = viewModel::downloadVideoVariant,
                                        onDownloadAudio = viewModel::downloadAudioTrack,
                                        onDownloadSubtitle = viewModel::downloadSubtitleTrack,
                                        onPlayStream = { url, title, subtitle, isVideo ->
                                            viewModel.playerController.playStreamUrl(url, title, subtitle, isVideo)
                                            navigateTopLevel(ROUTE_PLAYER)
                                        },
                                        onOpenAiSubtitleGenerator = { title ->
                                            toolsMediaTitle = title
                                            navigateTopLevel(ROUTE_TOOLS)
                                        },
                                        onShareUrl = viewModel::shareLinkUrl,
                                        onCopyUrl = viewModel::copyLinkToClipboard,
                                        onSendToWindowsPc = { url, title ->
                                            viewModel.shareTransferToWindowsPc(null, url, title)
                                        },
                                        windowsTargetPath = windowsTargetPath
                                    )
                                }

                                composable(ROUTE_PLAYER) {
                                    PlayerScreen(
                                        playerController = viewModel.playerController,
                                        playerState = playerState,
                                        completedDownloads = completedDownloads,
                                        onEnterPipMode = onEnterPipMode
                                    )
                                }

                                composable(ROUTE_TOOLS) {
                                    ToolsScreen(
                                        initialMediaTitle = toolsMediaTitle,
                                        aiState = aiState,
                                        savedSubtitles = savedSubtitles,
                                        completedDownloads = completedDownloads,
                                        isExtractingAudio = isExtractingAudio,
                                        onGenerateAiSubtitles = viewModel::generateAiSubtitles,
                                        onTranslateAiSubtitles = viewModel::translateAiSubtitles,
                                        onGenerateAiAudioScript = viewModel::generateAiAudioScript,
                                        onSaveSubtitle = viewModel::saveSubtitleToLibrary,
                                        onDeleteSubtitle = viewModel::deleteSubtitle,
                                        onShareSubtitle = viewModel::shareSubtitleContent,
                                        onExtractAudio = viewModel::extractAudioFromVideoTask
                                    )
                                }

                                composable(ROUTE_SETTINGS) {
                                    SettingsScreen(
                                        settings = settings,
                                        storageVolumes = storageVolumes,
                                        onSetThemeMode = viewModel::setThemeMode,
                                        onSetCountry = viewModel::setCountry,
                                        onSetLanguage = viewModel::setLanguage,
                                        onSetAutoDetectLanguage = viewModel::setAutoDetectLanguage,
                                        onSetLayoutDirection = viewModel::setLayoutDirectionMode,
                                        onSetStorageLocationType = viewModel::setStorageLocationType,
                                        onPickCustomFolder = viewModel::setCustomDownloadFolder,
                                        onResetCustomFolder = viewModel::resetCustomDownloadFolder,
                                        onClearAppCache = viewModel::clearAppCache,
                                        onRefreshStorage = viewModel::refreshStorageVolumes,
                                        onSetDownloadDir = viewModel::setDownloadDir,
                                        onSetWindowsPcDisk = viewModel::setWindowsPcDisk,
                                        onSetWindowsPcDownloadFolder = viewModel::setWindowsPcDownloadFolder,
                                        onExportWindowsPcProfile = viewModel::exportAndShareWindowsPcProfile,
                                        onSetDefaultVideoQuality = viewModel::setDefaultVideoQuality,
                                        onSetDefaultAudioFormat = viewModel::setDefaultAudioFormat,
                                        onSetDefaultSubtitleLang = viewModel::setDefaultSubtitleLang,
                                        onSetMaxSimultaneous = viewModel::setMaxSimultaneous,
                                        onSetConnectionsPerDownload = viewModel::setConnectionsPerDownload,
                                        onSetBandwidthLimitKbps = viewModel::setBandwidthLimitKbps,
                                        onSetClipboardMonitor = viewModel::setClipboardMonitor,
                                        onSetBrowserIntegration = viewModel::setBrowserIntegration,
                                        onSetNotifications = viewModel::setNotifications,
                                        onSetAutoCategorize = viewModel::setAutoCategorize,
                                        onSetDuplicateDetection = viewModel::setDuplicateDetection,
                                        onSetAutoRetry = viewModel::setAutoRetry,
                                        onSetHttpsOnly = viewModel::setHttpsOnly,
                                        onSetAutoUpdates = viewModel::setAutoUpdates,
                                        onSetPrivacyRedact = viewModel::setPrivacyRedact
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
