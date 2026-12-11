package com.scrollstop.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.scrollstop.app.R
import com.scrollstop.app.detection.AppId
import com.scrollstop.app.security.ScrollStopDeviceAdminReceiver
import com.scrollstop.app.ui.appdetail.AppDetailScreen
import com.scrollstop.app.ui.components.ConfirmDialog
import com.scrollstop.app.ui.components.ForgotPinDialog
import com.scrollstop.app.ui.components.PinEntryDialog
import com.scrollstop.app.ui.home.HomeScreen
import com.scrollstop.app.ui.home.fixProtection
import com.scrollstop.app.ui.onboarding.OnboardingScreen
import com.scrollstop.app.ui.permission.PermissionScreen
import com.scrollstop.app.ui.settings.InfoPage
import com.scrollstop.app.ui.settings.InfoScreen
import com.scrollstop.app.ui.settings.PinSetupScreen
import com.scrollstop.app.ui.settings.ScheduleScreen
import com.scrollstop.app.ui.settings.SettingsScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val PERMISSION = "permission"
    const val HOME = "home"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val APP = "app/{id}"
    const val PIN_SETUP = "pin_setup"
    const val SCHEDULE = "schedule"
    const val INFO = "info/{page}"

    fun app(id: AppId) = "app/${id.name}"
    fun info(page: InfoPage) = "info/${page.name}"
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, R.string.nav_home, Icons.Rounded.Home),
    Tab(Routes.STATS, R.string.nav_stats, Icons.Rounded.BarChart),
    Tab(Routes.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrollStopRoot(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val dialog by vm.dialog.collectAsStateWithLifecycle()
    if (!state.loaded) {
        Box(Modifier.fillMaxSize())
        return
    }

    val nav = rememberNavController()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }
    val adminLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        vm.onDeviceAdminResult()
    }

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                is UiEvent.Message -> snackbar.showSnackbar(resources.getString(e.res))
                UiEvent.OpenPinSetup -> nav.navigate(Routes.PIN_SETUP) { launchSingleTop = true }
                UiEvent.OpenPermission -> nav.navigate(Routes.PERMISSION) { launchSingleTop = true }
                UiEvent.RequestDeviceAdmin -> runCatching {
                    adminLauncher.launch(ScrollStopDeviceAdminReceiver.activationIntent(context))
                }
            }
        }
    }

    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val isTab = tabs.any { it.route == route }
    val isFullScreen = route == Routes.ONBOARDING || route == Routes.PERMISSION

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            if (!isFullScreen) {
                TopAppBar(
                    title = {
                        Text(
                            stringResource(R.string.app_name),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    navigationIcon = {
                        if (!isTab) {
                            IconButton(onClick = { nav.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.btn_back))
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            }
        },
        bottomBar = {
            if (isTab) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, null) },
                            label = { Text(stringResource(tab.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = if (state.prefs.onboardingDone) Routes.HOME else Routes.ONBOARDING,
            modifier = Modifier.padding(if (isFullScreen) androidx.compose.foundation.layout.PaddingValues() else padding),
            enterTransition = { fadeIn() + slideInHorizontally { it / 8 } },
            exitTransition = { fadeOut() },
            popEnterTransition = { fadeIn() },
            popExitTransition = { fadeOut() + slideOutHorizontally { it / 8 } },
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    language = state.prefs.language,
                    onLanguage = vm::setLanguage,
                    onFinish = { nav.navigate(Routes.PERMISSION) },
                )
            }
            composable(Routes.PERMISSION) {
                val finish: () -> Unit = {
                    vm.finishOnboarding()
                    nav.goHome()
                }
                PermissionScreen(
                    disclosureAccepted = state.prefs.disclosureAccepted,
                    serviceEnabled = state.serviceEnabled,
                    onAgree = { vm.acceptDisclosure() },
                    onNotNow = finish,
                    onRefresh = vm::refreshSystemState,
                    onDone = finish,
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    state = state,
                    onMainSwitch = vm::onMainSwitch,
                    onCancelCountdown = { vm.cancelCountdown() },
                    onAppToggle = vm::setAppEnabled,
                    onOpenApp = { nav.navigate(Routes.app(it)) },
                    onOpenStats = {
                        nav.navigate(Routes.STATS) {
                            popUpTo(Routes.HOME) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                    onFixProtection = {
                        if (state.prefs.disclosureAccepted) fixProtection(context) else nav.navigate(Routes.PERMISSION)
                    },
                    onFixBattery = { com.scrollstop.app.util.ProtectionStatus.requestIgnoreBatteryOptimizations(context) },
                )
            }
            composable(Routes.STATS) { com.scrollstop.app.ui.stats.StatsScreen(state) }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    state = state,
                    onLanguage = vm::setLanguage,
                    onUnlock = vm::requestUnlock,
                    onPin = vm::openPinSetup,
                    onRemovePin = vm::removePin,
                    onSelfControl = vm::setSelfControl,
                    onSchedule = { nav.navigate(Routes.SCHEDULE) },
                    onUninstall = vm::onUninstallToggle,
                    onHideIcon = vm::onHideIconToggle,
                    onHideFeeds = vm::setHideShortsInFeeds,
                    onSilent = vm::setSilentMode,
                    onInfo = { nav.navigate(Routes.info(it)) },
                )
            }
            composable(Routes.APP, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                val app = runCatching { AppId.valueOf(entry.arguments?.getString("id").orEmpty()) }.getOrNull()
                if (app == null) {
                    LaunchedEffect(Unit) { nav.popBackStack() }
                } else {
                    AppDetailScreen(
                        app = app,
                        state = state,
                        onMode = { vm.setAppMode(app, it) },
                        onLimit = { vm.setAppLimit(app, it) },
                        onInterval = { on, off -> vm.setAppInterval(app, on, off) },
                        onDone = { nav.popBackStack() },
                    )
                }
            }
            composable(Routes.PIN_SETUP) {
                PinSetupScreen(onSave = { pin, q, a ->
                    vm.savePin(pin, q, a)
                    nav.popBackStack()
                })
            }
            composable(Routes.SCHEDULE) {
                ScheduleScreen(state, onNight = vm::setNightSchedule, onStudy = vm::setStudySchedule, onDone = { nav.popBackStack() })
            }
            composable(Routes.INFO, arguments = listOf(navArgument("page") { type = NavType.StringType })) { entry ->
                val page = runCatching { InfoPage.valueOf(entry.arguments?.getString("page").orEmpty()) }.getOrDefault(InfoPage.ABOUT)
                InfoScreen(page)
            }
        }
    }

    // ---------------------------------------------------------------- Dialogs
    when (val d = dialog) {
        is AppDialog.PinEntry -> PinEntryDialog(
            message = if (d.purpose == PinPurpose.TAMPER) stringResource(R.string.tamper_message) else null,
            onSubmit = { vm.submitPin(it) },
            onForgot = vm::forgotPin,
            onDismiss = vm::dismissDialog,
            pinLength = state.prefs.pinLength,
        )
        AppDialog.ForgotPin -> ForgotPinDialog(
            questionIndex = vm.securityQuestionIndex(),
            onSubmit = { vm.submitSecurityAnswer(it) },
            onDismiss = vm::dismissDialog,
        )
        AppDialog.SelfControlConfirm -> ConfirmDialog(
            title = stringResource(R.string.sc_confirm_title),
            body = stringResource(R.string.sc_confirm_body),
            confirm = stringResource(R.string.btn_start_timer),
            dismiss = stringResource(R.string.btn_cancel),
            onConfirm = vm::startSelfControlTimer,
            onDismiss = vm::dismissDialog,
        )
        AppDialog.SelfControlBlocked -> ConfirmDialog(
            title = stringResource(R.string.sc_blocked_title),
            body = stringResource(R.string.sc_blocked_body),
            confirm = stringResource(R.string.btn_ok),
            onConfirm = vm::dismissDialog,
            onDismiss = vm::dismissDialog,
        )
        AppDialog.UninstallInfo -> ConfirmDialog(
            title = stringResource(R.string.uninstall_dialog_title),
            body = stringResource(R.string.uninstall_dialog_body),
            confirm = stringResource(R.string.btn_continue),
            dismiss = stringResource(R.string.btn_cancel),
            onConfirm = vm::confirmUninstallProtection,
            onDismiss = vm::dismissDialog,
        )
        AppDialog.HideIconInfo -> ConfirmDialog(
            title = stringResource(R.string.hide_icon_dialog_title),
            body = stringResource(R.string.hide_icon_dialog_body, com.scrollstop.app.util.AppIconHider.SECRET_CODE),
            confirm = stringResource(R.string.btn_continue),
            dismiss = stringResource(R.string.btn_cancel),
            onConfirm = vm::confirmHideIcon,
            onDismiss = vm::dismissDialog,
        )
        null -> Unit
    }
}

private fun NavHostController.goHome() {
    navigate(Routes.HOME) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}
