package com.haqinpro.app.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.haqinpro.app.build.BuildService
import com.haqinpro.app.data.ProjectEntity
import com.haqinpro.app.engine.EngineFacade
import com.haqinpro.app.ui.AnalysisViewModel
import com.haqinpro.app.ui.BatchViewModel
import com.haqinpro.app.ui.BuildViewModel
import com.haqinpro.app.ui.HomeViewModel
import com.haqinpro.app.ui.PickerViewModel
import com.haqinpro.app.ui.ProjectsViewModel
import com.haqinpro.app.ui.ResultViewModel
import com.haqinpro.app.ui.SettingsViewModel
import com.haqinpro.app.ui.StudioViewModel
import com.haqinpro.app.ui.collectAsStateSafe
import com.haqinpro.app.ui.components.FloatingNavBar
import com.haqinpro.app.ui.components.NavItem
import com.haqinpro.app.ui.screens.AnalysisScreen
import com.haqinpro.app.ui.screens.BatchScreen
import com.haqinpro.app.ui.screens.BuildScreen
import com.haqinpro.app.ui.screens.ConsentScreen
import com.haqinpro.app.ui.screens.HelpScreen
import com.haqinpro.app.ui.screens.HomeScreen
import com.haqinpro.app.ui.screens.PickerScreen
import com.haqinpro.app.ui.screens.ProjectsScreen
import com.haqinpro.app.ui.screens.ResultScreen
import com.haqinpro.app.ui.screens.SettingsScreen
import com.haqinpro.app.ui.security.SecurityBlockScreen
import com.haqinpro.app.ui.security.SecurityCenterScreen
import com.haqinpro.app.ui.security.SecurityCenterViewModel
import com.haqinpro.security.model.Verdict
import com.haqinpro.app.ui.screens.StudioScreen
import com.haqinpro.app.ui.ultimate.CloneScreen
import com.haqinpro.app.ui.ultimate.DexScreen
import com.haqinpro.app.ui.ultimate.InspectorScreen
import com.haqinpro.app.ui.ultimate.ManifestScreen
import com.haqinpro.app.ui.ultimate.ProtectionScreen
import com.haqinpro.app.ui.ultimate.SignatureScreen
import com.haqinpro.app.ui.ultimate.UltimateHubScreen
import com.haqinpro.app.ui.locale.ProvideAppLanguage
import com.haqinpro.app.ui.theme.HaqinTheme
import com.haqinpro.app.R
import com.haqinpro.core.model.Stage

object Routes {
    const val HOME = "home"
    const val PICKER = "picker"
    const val PROJECTS = "projects"
    const val SETTINGS = "settings"
    const val HELP = "help"
    const val SECURITY = "security"
    const val ANALYSIS = "analysis/{projectId}"
    const val STUDIO = "studio/{projectId}"
    const val BUILD = "build/{projectId}"
    const val RESULT = "result/{projectId}"
    const val BATCH = "batch/{ids}"
    const val ULTIMATE = "ultimate"
    const val ULTIMATE_INSPECTOR = "ultimate/inspector"
    const val ULTIMATE_MANIFEST = "ultimate/manifest"
    const val ULTIMATE_DEX = "ultimate/dex"
    const val ULTIMATE_CLONE = "ultimate/clone"
    const val ULTIMATE_SIGNATURE = "ultimate/signature"
    const val ULTIMATE_PROTECTION = "ultimate/protection"

    fun analysis(id: String) = "analysis/$id"
    fun studio(id: String) = "studio/$id"
    fun build(id: String) = "build/$id"
    fun result(id: String) = "result/$id"
    fun batch(ids: List<String>) = "batch/${ids.joinToString(",")}"
}

private val topLevelRoutes = setOf(Routes.HOME, Routes.PROJECTS, Routes.SETTINGS, Routes.HELP)

@Composable
fun HaqinRoot() {
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val settings by settingsViewModel.state.collectAsStateSafe()

    val dark = when (settings?.theme) {
        com.haqinpro.app.data.ThemeMode.DARK -> true
        com.haqinpro.app.data.ThemeMode.LIGHT -> false
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }

    HaqinTheme(darkTheme = dark) {
        val current = settings
        // The language wraps the whole tree, so every stringResource below reacts to a change
        // immediately and the layout direction flips with it.
        ProvideAppLanguage(tag = current?.language ?: "ar") {
            val securityViewModel: SecurityCenterViewModel = hiltViewModel()
            val securityReport by securityViewModel.report.collectAsStateSafe()
            val blocked = securityReport?.verdict == Verdict.BLOCKED
            when {
                current == null -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium) }
                // A repackaged build never reaches the project list: every feature behind it
                // writes files and installs packages on the user's behalf.
                blocked -> SecurityBlockScreen(
                    report = securityReport!!,
                    onRescan = securityViewModel::rescan,
                )
                !current.consentAccepted -> ConsentScreen(
                    onAccept = { settingsViewModel.acceptConsent() },
                )
                else -> MainScaffold()
            }
        }
    }
}

@Composable
private fun MainScaffold() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val context = LocalContext.current
    val facade: EngineFacade = androidx.hilt.navigation.compose.hiltViewModel<BuildViewModel>().facade

    val items = listOf(
        NavItem(Routes.HOME, stringResource(R.string.nav_home), Icons.Rounded.Home),
        NavItem(Routes.PROJECTS, stringResource(R.string.nav_projects), Icons.Rounded.Folder),
        NavItem(Routes.HELP, stringResource(R.string.nav_help), Icons.Rounded.HelpOutline),
        NavItem(Routes.SETTINGS, stringResource(R.string.nav_settings), Icons.Rounded.Settings),
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (currentRoute in topLevelRoutes) {
                FloatingNavBar(
                    items = items,
                    selectedRoute = currentRoute ?: Routes.HOME,
                    onSelect = { route ->
                        if (route != currentRoute) {
                            navController.navigate(route) {
                                popUpTo(Routes.HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            NavHost(navController = navController, startDestination = Routes.HOME) {
                composable(Routes.HOME) {
                    val viewModel: HomeViewModel = hiltViewModel()
                    val projects by viewModel.projects.collectAsStateSafe()
                    HomeScreen(
                        projects = projects,
                        onStart = { navController.navigate(Routes.PICKER) },
                        onProjects = { navController.navigate(Routes.PROJECTS) },
                        onOpenProject = { project -> openProject(navController, project) },
                        onUltimate = { navController.navigate(Routes.ULTIMATE) },
                    )
                }
                composable(Routes.PICKER) {
                    val viewModel: PickerViewModel = hiltViewModel()
                    PickerScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onReady = { id ->
                            navController.navigate(Routes.analysis(id)) {
                                popUpTo(Routes.PICKER) { inclusive = true }
                            }
                        },
                    )
                }
                composable(
                    Routes.ANALYSIS,
                    arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
                ) { entry ->
                    val id = entry.arguments?.getString("projectId").orEmpty()
                    val viewModel: AnalysisViewModel = hiltViewModel()
                    AnalysisScreen(
                        projectId = id,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onContinue = { navController.navigate(Routes.studio(id)) },
                    )
                }
                composable(
                    Routes.STUDIO,
                    arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
                ) { entry ->
                    val id = entry.arguments?.getString("projectId").orEmpty()
                    val viewModel: StudioViewModel = hiltViewModel()
                    StudioScreen(
                        projectId = id,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onBuild = {
                            BuildService.start(context, context.getString(R.string.notif_build_running))
                            navController.navigate(Routes.build(id))
                        },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenLog = { navController.navigate(Routes.HELP) },
                    )
                }
                composable(
                    Routes.BUILD,
                    arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
                ) { entry ->
                    val id = entry.arguments?.getString("projectId").orEmpty()
                    val viewModel: BuildViewModel = hiltViewModel()
                    // "إعادة المحاولة" restarts the same request in a fresh foreground service.
                    viewModel.rerun = { BuildService.start(context, context.getString(R.string.notif_build_retry)) }
                    BuildScreen(
                        viewModel = viewModel,
                        onFinished = {
                            val state = viewModel.state.value
                            if (state.error == null) {
                                navController.navigate(Routes.result(id)) {
                                    popUpTo(Routes.BUILD) { inclusive = true }
                                }
                            } else {
                                navController.popBackStack()
                            }
                        },
                        onCancel = { navController.popBackStack() },
                        onFix = { navController.popBackStack() },
                    )
                }
                composable(
                    Routes.RESULT,
                    arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
                ) { entry ->
                    val id = entry.arguments?.getString("projectId").orEmpty()
                    val viewModel: ResultViewModel = hiltViewModel()
                    ResultScreen(
                        projectId = id,
                        viewModel = viewModel,
                        onBack = {
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.HOME) { inclusive = true }
                            }
                        },
                        onOpenProjects = {
                            navController.navigate(Routes.PROJECTS) {
                                popUpTo(Routes.HOME)
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(Routes.PROJECTS) {
                    val viewModel: ProjectsViewModel = hiltViewModel()
                    ProjectsScreen(
                        viewModel = viewModel,
                        onOpen = { project -> openProject(navController, project) },
                        onNewProject = { navController.navigate(Routes.PICKER) },
                        onBatch = { ids ->
                            if (ids.size >= 2) navController.navigate(Routes.batch(ids))
                        },
                    )
                }
                composable(
                    Routes.BATCH,
                    arguments = listOf(navArgument("ids") { type = NavType.StringType }),
                ) { entry ->
                    val ids = entry.arguments?.getString("ids").orEmpty()
                        .split(",")
                        .filter { it.isNotBlank() }
                    val viewModel: BatchViewModel = hiltViewModel()
                    LaunchedEffect(ids) {
                        if (ids.isNotEmpty()) {
                            BuildService.start(context, context.getString(R.string.notif_batch_running))
                            viewModel.start(ids)
                        }
                    }
                    BatchScreen(
                        viewModel = viewModel,
                        projectIds = ids,
                        onBack = {
                            viewModel.reset()
                            navController.popBackStack()
                        },
                        onOpenResult = { id ->
                            navController.navigate(Routes.result(id)) {
                                popUpTo(Routes.PROJECTS)
                            }
                        },
                    )
                }
                composable(Routes.SETTINGS) {
                    val viewModel: SettingsViewModel = hiltViewModel()
                    SettingsScreen(
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onOpenSecurity = { navController.navigate(Routes.SECURITY) },
                    )
                }
                composable(Routes.SECURITY) {
                    SecurityCenterScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.ULTIMATE) {
                    UltimateHubScreen(
                        onBack = { navController.popBackStack() },
                        onOpen = { route -> navController.navigate(route) },
                    )
                }
                composable(Routes.ULTIMATE_INSPECTOR) {
                    InspectorScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.ULTIMATE_MANIFEST) {
                    ManifestScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.ULTIMATE_DEX) {
                    DexScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.ULTIMATE_CLONE) {
                    CloneScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.ULTIMATE_SIGNATURE) {
                    SignatureScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.ULTIMATE_PROTECTION) {
                    ProtectionScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.HELP) {
                    HelpScreen(facade = facade, onBack = { navController.popBackStack() })
                }
            }
        }
    }
}

private fun openProject(navController: androidx.navigation.NavController, project: ProjectEntity) {
    val stage = Stage.fromName(project.stage)
    val route = when {
        (stage == Stage.VERIFIED || stage == Stage.INSTALLED) && project.outputPath != null ->
            Routes.result(project.id)
        stage.order >= Stage.CONFIGURED.order -> Routes.studio(project.id)
        else -> Routes.analysis(project.id)
    }
    navController.navigate(route)
}
