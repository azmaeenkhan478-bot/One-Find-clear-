package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.ui.theme.DustbinAuroraMint
import com.example.ui.theme.DustbinCyanEdge
import com.example.ui.theme.DustbinDeepMidnight
import com.example.ui.theme.DustbinVioletGlow
import com.example.ui.theme.OneFindClearTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.firebase.configureAppCheck
import com.example.ui.MainViewModel
import com.example.ui.screens.AnimatedSplashScreen
import com.example.ui.screens.AppGroupsScreen
import com.example.ui.screens.BoostFocus
import com.example.ui.screens.DefaultsCleanerScreen
import com.example.ui.screens.HelpGuideScreen
import com.example.ui.screens.HomeHubScreen
import com.example.ui.screens.OneTapScanScreen
import com.example.ui.screens.PhoneCacheCleanerScreen
import com.example.ui.screens.ProSubTab
import com.example.ui.screens.ProSuiteScreen
import com.example.ui.screens.RamAndBatteryScreen
import com.example.ui.screens.ToolboxScreen
import com.example.ui.screens.ToolboxSubTab

object AppRoutes {
    const val HOME = "home"
    const val CLEANER = "cleaner"
    const val BOOST = "boost"
    const val TOOLBOX = "toolbox"
    const val PRO = "pro"
    const val SCAN_DETAILS = "scan_details"
    const val DEFAULTS = "defaults"
    const val APP_GROUPS = "app_groups"
    const val HELP = "help"
}

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        // STEP 2: Initialize Compose UI with Animated Splash Entry
        setContent {
            OneFindClearTheme {
                var showSplash by rememberSaveable { mutableStateOf(true) }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = DustbinDeepMidnight
                ) {
                    AnimatedContent(
                        targetState = showSplash,
                        transitionSpec = {
                            (fadeIn(tween(520, easing = FastOutSlowInEasing)) +
                                scaleIn(initialScale = 0.93f, animationSpec = tween(520, easing = FastOutSlowInEasing)))
                                .togetherWith(
                                    fadeOut(tween(380, easing = FastOutSlowInEasing)) +
                                        scaleOut(targetScale = 1.07f, animationSpec = tween(380))
                                )
                        },
                        label = "splash_to_home"
                    ) { isSplashVisible ->
                        if (isSplashVisible) {
                            AnimatedSplashScreen(
                                onSplashFinished = { showSplash = false }
                            )
                        } else {
                            OneFindClearApp(animateEntryAura = true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OneFindClearApp(
    animateEntryAura: Boolean = false,
    viewModel: MainViewModel = viewModel()
) {
    val entryAuraProgress = remember { Animatable(if (animateEntryAura) 1f else 0f) }
    LaunchedEffect(animateEntryAura) {
        if (animateEntryAura) {
            entryAuraProgress.animateTo(0f, tween(760, easing = FastOutSlowInEasing))
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppRoutes.HOME
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var proSubTab by rememberSaveable { mutableStateOf(ProSubTab.ASSISTANT) }
    var boostFocus by rememberSaveable { mutableStateOf(BoostFocus.STORAGE_ANALYZER) }
    var toolboxTab by rememberSaveable { mutableStateOf(ToolboxSubTab.JUNK) }

    val navItems = listOf(
        NavDestinationItem(
            route = AppRoutes.HOME,
            labelRes = R.string.nav_home,
            selectedIcon = Icons.Filled.GridView,
            unselectedIcon = Icons.Outlined.GridView,
            testTag = "nav_tab_home"
        ),
        NavDestinationItem(
            route = AppRoutes.CLEANER,
            labelRes = R.string.nav_cleaner,
            selectedIcon = Icons.Filled.CleaningServices,
            unselectedIcon = Icons.Outlined.CleaningServices,
            testTag = "nav_tab_cleaner"
        ),
        NavDestinationItem(
            route = AppRoutes.BOOST,
            labelRes = R.string.nav_boost,
            selectedIcon = Icons.Filled.SdStorage,
            unselectedIcon = Icons.Outlined.SdStorage,
            testTag = "nav_tab_boost"
        ),
        NavDestinationItem(
            route = AppRoutes.TOOLBOX,
            labelRes = R.string.nav_toolbox,
            selectedIcon = Icons.Filled.Build,
            unselectedIcon = Icons.Outlined.Build,
            testTag = "nav_tab_toolbox"
        ),
        NavDestinationItem(
            route = AppRoutes.PRO,
            labelRes = R.string.nav_pro,
            selectedIcon = Icons.Filled.AutoAwesome,
            unselectedIcon = Icons.Outlined.AutoAwesome,
            testTag = "nav_tab_pro"
        )
    )

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val homeSubRoutes = setOf(
        AppRoutes.SCAN_DETAILS,
        AppRoutes.DEFAULTS,
        AppRoutes.APP_GROUPS,
        AppRoutes.HELP
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_ultra_bg_1796391034547),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.38f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC080C18),
                                Color(0xE6080C18),
                                Color(0xF5070D19)
                            )
                        )
                    )
            )
            if (entryAuraProgress.value > 0.01f) {
                val aura = entryAuraProgress.value
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                DustbinCyanEdge.copy(alpha = 0.24f * aura),
                                DustbinVioletGlow.copy(alpha = 0.20f * aura),
                                DustbinAuroraMint.copy(alpha = 0.10f * aura),
                                Color.Transparent
                            ),
                            center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.22f),
                            radius = size.maxDimension * (0.55f + (1f - aura) * 0.45f)
                        ),
                        radius = size.maxDimension,
                        center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * 0.22f)
                    )
                }
            }

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route ||
                                    (item.route == AppRoutes.HOME && currentRoute in homeSubRoutes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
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
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route ||
                                    (item.route == AppRoutes.HOME && currentRoute in homeSubRoutes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.HOME,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(AppRoutes.HOME) {
                            HomeHubScreen(
                                uiState = uiState,
                                onOpenCacheCleaner = { navigateToTab(AppRoutes.CLEANER) },
                                onOpenRamStorage = {
                                    boostFocus = BoostFocus.RAM_STORAGE
                                    navigateToTab(AppRoutes.BOOST)
                                },
                                onOpenBattery = {
                                    boostFocus = BoostFocus.BATTERY
                                    navigateToTab(AppRoutes.BOOST)
                                },
                                onRunOneTapScan = viewModel::runOneTapScan,
                                onOpenScanDetails = { navController.navigate(AppRoutes.SCAN_DETAILS) },
                                onOpenSdCleaner = {
                                    boostFocus = BoostFocus.STORAGE_ANALYZER
                                    navigateToTab(AppRoutes.BOOST)
                                },
                                onOpenDefaultsCleaner = { navController.navigate(AppRoutes.DEFAULTS) },
                                onOpenAppGroups = { navController.navigate(AppRoutes.APP_GROUPS) },
                                onOpenUpgradePro = {
                                    proSubTab = ProSubTab.UPGRADE
                                    navigateToTab(AppRoutes.PRO)
                                },
                                onOpenHelp = { navController.navigate(AppRoutes.HELP) },
                                onOpenWeeklyReport = {
                                    toolboxTab = ToolboxSubTab.WEEKLY_REPORT
                                    navigateToTab(AppRoutes.TOOLBOX)
                                }
                            )
                        }

                        composable(AppRoutes.CLEANER) {
                            PhoneCacheCleanerScreen(
                                uiState = uiState,
                                onRefreshApps = viewModel::refreshInstalledApps,
                                onRefreshPermissions = viewModel::refreshPermissionsStatus,
                                onToggleApp = viewModel::toggleAppSelection,
                                onSelectAll = viewModel::selectAllMatchingApps,
                                onUnselectAll = viewModel::unselectAllApps,
                                onSetShowOnlyCached = viewModel::setShowOnlyCachedApps,
                                onSetLargeCacheOnly = viewModel::setLargeCacheOnly,
                                onOpenModeOptions = viewModel::openCleaningModeOptions,
                                onRequestClearCache = viewModel::requestStartCacheCleaning,
                                onConfirmCleaningDialog = viewModel::confirmCleaningModeDialog,
                                onDismissCleaningDialog = viewModel::dismissCleaningModeDialog,
                                onDismissAccessibilityConsent = viewModel::dismissAccessibilityConsentDialog,
                                onFallbackManualMode = viewModel::startManualFallbackFromConsent,
                                onAdvanceManualStep = viewModel::advanceManualCleaningStep,
                                onCancelSession = viewModel::cancelCleaningSession,
                                onDismissProgressWindow = viewModel::dismissCleaningProgressWindow
                            )
                        }

                        composable(AppRoutes.BOOST) {
                            RamAndBatteryScreen(
                                uiState = uiState,
                                selectedFocus = boostFocus,
                                onSelectFocus = { boostFocus = it },
                                onOptimizeRam = viewModel::optimizeRam,
                                onRefreshMetrics = viewModel::refreshAllMetrics,
                                onScanSdFolder = viewModel::scanSafFolder,
                                onOpenCacheCleaner = { navigateToTab(AppRoutes.CLEANER) },
                                onOpenScannedFiles = {
                                    toolboxTab = ToolboxSubTab.LARGE_FILES
                                    navigateToTab(AppRoutes.TOOLBOX)
                                },
                                onRefreshBackgroundApps = viewModel::refreshBackgroundApps,
                                onStopBackgroundApp = viewModel::stopBackgroundApp,
                                onRequestRestartPhone = viewModel::requestRestartPhone,
                                onConfirmRestartAndOptimize = viewModel::confirmRestartAndOptimize,
                                onCancelRestartDialog = viewModel::cancelRestartDialog,
                                onCancelPendingRestart = viewModel::cancelPendingRestart,
                                onDismissRestartNotice = viewModel::dismissRestartNotice
                            )
                        }

                        composable(AppRoutes.TOOLBOX) {
                            ToolboxScreen(
                                uiState = uiState,
                                selectedTab = toolboxTab,
                                onSelectTab = { toolboxTab = it },
                                onToggleJunkCategory = viewModel::toggleCacheCategory,
                                onCleanJunk = viewModel::cleanSelectedCaches,
                                onScanSafFolder = viewModel::scanSafFolder,
                                onToggleSafFile = viewModel::toggleSafFile,
                                onDeleteSelectedSafFiles = viewModel::deleteSelectedSafFiles,
                                onDeleteSpecificSafUris = viewModel::deleteSpecificSafUris,
                                onInspectPickedPhotos = viewModel::inspectPickedPhotos
                            )
                        }

                        composable(AppRoutes.PRO) {
                            ProSuiteScreen(
                                uiState = uiState,
                                selectedSubTab = proSubTab,
                                onSelectSubTab = { proSubTab = it },
                                onSwitchAiMode = viewModel::switchAiMode,
                                onToggleWebSearch = viewModel::setOnlineWebSearchEnabled,
                                onToggleVoiceReplies = viewModel::toggleVoiceReplies,
                                onStartVoiceInput = { viewModel.startVoiceInput() },
                                onStopVoiceInput = viewModel::stopVoiceInput,
                                onAttachImageUri = viewModel::attachImageUri,
                                onAttachDocumentUri = viewModel::attachDocumentUri,
                                onClearAttachment = viewModel::clearAttachment,
                                onClearChat = viewModel::clearCurrentChat,
                                onSendMessage = viewModel::sendAssistantMessage,
                                onGenerateStorageAudit = viewModel::generateStorageHealthAudit,
                                onNavigateToDeepCleaner = {
                                    toolboxTab = ToolboxSubTab.LARGE_FILES
                                    navigateToTab(AppRoutes.TOOLBOX)
                                },
                                onToggleProUnlocked = viewModel::setProUnlocked
                            )
                        }

                        composable(AppRoutes.SCAN_DETAILS) {
                            OneTapScanScreen(
                                uiState = uiState,
                                onRunOneTapScan = viewModel::runOneTapScan,
                                onNavigateToCleaner = { navigateToTab(AppRoutes.CLEANER) },
                                onNavigateToBoost = {
                                    boostFocus = BoostFocus.RAM_STORAGE
                                    navigateToTab(AppRoutes.BOOST)
                                },
                                onNavigateToProReport = {
                                    proSubTab = ProSubTab.STORAGE_REPORT
                                    navigateToTab(AppRoutes.PRO)
                                },
                                onNavigateToProAssistant = {
                                    proSubTab = ProSubTab.ASSISTANT
                                    navigateToTab(AppRoutes.PRO)
                                }
                            )
                        }

                        composable(AppRoutes.DEFAULTS) {
                            DefaultsCleanerScreen(
                                uiState = uiState,
                                onRefreshDefaults = viewModel::refreshDefaultHandlers,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(AppRoutes.APP_GROUPS) {
                            AppGroupsScreen(
                                uiState = uiState,
                                onOpenGroupInCleaner = { groupPackages ->
                                    viewModel.selectOnlyPackages(groupPackages)
                                    navigateToTab(AppRoutes.CLEANER)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(AppRoutes.HELP) {
                            HelpGuideScreen(
                                uiState = uiState,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
