package ru.volgasgo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.volgasgo.app.model.SessionState
import ru.volgasgo.app.ui.screens.AnnouncementsScreen
import ru.volgasgo.app.ui.screens.AuthLandingScreen
import ru.volgasgo.app.ui.screens.DiaryScreen
import ru.volgasgo.app.ui.screens.EsiaLoginScreen
import ru.volgasgo.app.ui.screens.GradesScreen
import ru.volgasgo.app.ui.screens.HomeScreen
import ru.volgasgo.app.ui.screens.ReportsScreen
import ru.volgasgo.app.ui.screens.SettingsScreen
import ru.volgasgo.app.ui.theme.VolgaSgoTheme

private enum class NavTab(val label: String, val icon: ImageVector) {
    Home("Главная", Icons.Outlined.Home),
    Diary("Дневник", Icons.Outlined.Book),
    Grades("Оценки", Icons.Outlined.Grade),
    Reports("Отчёты", Icons.Outlined.Assessment),
    Announcements("Лента", Icons.Outlined.Campaign),
}

private enum class OverlayScreen {
    None,
    Settings,
    EsiaLogin,
}

private enum class RootStage {
    Auth,
    EsiaWebView,
    Main,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val state by vm.uiState.collectAsState()
            VolgaSgoTheme(themeMode = state.themeMode) {
                VolgaSgoApp(vm = vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VolgaSgoApp(vm: MainViewModel) {
    val state by vm.uiState.collectAsState()
    val schoolResults by vm.schoolResults.collectAsState()
    val isSearchingSchools by vm.isSearchingSchools.collectAsState()
    val authError by vm.authError.collectAsState()
    val availableUpdate by vm.availableUpdate.collectAsState()
    val updateProgress by vm.updateProgress.collectAsState()
    val isCheckingUpdate by vm.isCheckingUpdate.collectAsState()

    var currentTab by remember { mutableStateOf(NavTab.Home) }
    var overlay by remember { mutableStateOf(OverlayScreen.None) }
    var showEsiaFromAuth by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val isAuthenticated = state.sessionState == SessionState.ACTIVE ||
        state.sessionState == SessionState.OFFLINE_CACHED

    val rootStage = when {
        !isAuthenticated && showEsiaFromAuth -> RootStage.EsiaWebView
        !isAuthenticated -> RootStage.Auth
        else -> RootStage.Main
    }

    BackHandler(enabled = showEsiaFromAuth || overlay != OverlayScreen.None) {
        if (showEsiaFromAuth) {
            showEsiaFromAuth = false
        } else {
            overlay = OverlayScreen.None
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.consumeSnackbar()
        }
    }

    AnimatedContent(
        targetState = rootStage,
        transitionSpec = {
            (fadeIn(tween(340)) + scaleIn(tween(340), initialScale = 0.96f)) togetherWith
                fadeOut(tween(220))
        },
        modifier = Modifier.fillMaxSize(),
        label = "rootStage",
    ) { stage ->
        when (stage) {
            RootStage.Auth -> AuthLandingScreen(
                isLoading = state.isLoading,
                authError = authError,
                schools = schoolResults,
                isSearchingSchools = isSearchingSchools,
                onSearchSchools = vm::searchSchools,
                onLoginWithCredentials = vm::loginWithCredentials,
                onOpenGosuslugi = { showEsiaFromAuth = true },
                onClearError = vm::clearAuthError,
            )

            RootStage.EsiaWebView -> Scaffold(
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = { showEsiaFromAuth = false }) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "Назад",
                                )
                            }
                        },
                        title = { Text("Вход через Госуслуги") },
                    )
                },
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    EsiaLoginScreen(
                        baseUrl = state.baseUrl,
                        onRestoreCookies = vm::restoreCookiesIntoWebView,
                        onAuthCaptured = { token ->
                            showEsiaFromAuth = false
                            vm.onEsiaAuthCaptured(token)
                        },
                    )
                }
            }

            RootStage.Main -> Scaffold(
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            if (overlay != OverlayScreen.None) {
                                IconButton(onClick = { overlay = OverlayScreen.None }) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = "Назад",
                                    )
                                }
                            }
                        },
                        title = {
                            Text(
                                text = when (overlay) {
                                    OverlayScreen.Settings -> "Настройки"
                                    OverlayScreen.EsiaLogin -> "Вход через Госуслуги"
                                    OverlayScreen.None -> if (currentTab == NavTab.Home) "zyfe" else currentTab.label
                                },
                            )
                        },
                        actions = {
                            if (overlay == OverlayScreen.None) {
                                IconButton(onClick = { vm.refreshAll() }) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "Обновить")
                                }
                                IconButton(onClick = { overlay = OverlayScreen.Settings }) {
                                    Icon(Icons.Outlined.Settings, contentDescription = "Настройки")
                                }
                            }
                        },
                    )
                },
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (overlay == OverlayScreen.None) {
                        NavigationBar {
                            NavTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    if (state.isLoading && overlay == OverlayScreen.None) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    when (overlay) {
                        OverlayScreen.Settings -> SettingsScreen(
                            state = state,
                            isCheckingUpdate = isCheckingUpdate,
                            onCheckUpdates = { vm.checkForUpdates(manual = true) },
                            onSelectTheme = vm::setThemeMode,
                            onToggleKeepAlive = vm::toggleKeepAlive,
                            onSelectKeepAliveMinutes = vm::setKeepAliveMinutes,
                            onSaveBaseUrl = vm::saveBaseUrl,
                            onOpenLogin = { overlay = OverlayScreen.EsiaLogin },
                            onLogout = {
                                vm.logout()
                                overlay = OverlayScreen.None
                            },
                        )

                        OverlayScreen.EsiaLogin -> EsiaLoginScreen(
                            baseUrl = state.baseUrl,
                            onRestoreCookies = vm::restoreCookiesIntoWebView,
                            onAuthCaptured = { token ->
                                vm.onEsiaAuthCaptured(token)
                                overlay = OverlayScreen.None
                            },
                        )

                        OverlayScreen.None -> when (currentTab) {
                            NavTab.Home -> HomeScreen(
                                state = state,
                                onOpenLogin = { overlay = OverlayScreen.EsiaLogin },
                                onRefresh = vm::refreshAll,
                                onToggleKeepAlive = vm::toggleKeepAlive,
                                onNavigateDiary = { currentTab = NavTab.Diary },
                                onNavigateGrades = { currentTab = NavTab.Grades },
                                onNavigateAnnouncements = { currentTab = NavTab.Announcements },
                            )

                            NavTab.Diary -> DiaryScreen(
                                state = state,
                                onPrevWeek = { vm.shiftWeek(-1) },
                                onNextWeek = { vm.shiftWeek(1) },
                            )

                            NavTab.Grades -> GradesScreen(
                                state = state,
                                onSelectTerm = vm::selectTerm,
                            )

                            NavTab.Reports -> ReportsScreen(
                                state = state,
                                onSelectTerm = vm::selectTerm,
                            )

                            NavTab.Announcements -> AnnouncementsScreen(state = state)
                        }
                    }
                }
            }
        }
    }

    availableUpdate?.let { info ->
        AlertDialog(
            onDismissRequest = {
                if (updateProgress == null) vm.dismissUpdateDialog()
            },
            title = { Text("Доступно обновление ${info.tagName}") },
            text = {
                Column {
                    if (info.body.isNotBlank()) {
                        Text(info.body)
                    } else {
                        Text("Вышла новая версия zyfe на GitHub.")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (info.expectedSha256 != null) {
                            "SHA-256: ${info.expectedSha256.take(16)}… (будет проверен)"
                        } else {
                            "SHA-256 не указан — установка заблокирована"
                        },
                        style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                        color = if (info.expectedSha256 != null) {
                            androidx.compose.material3.MaterialTheme.colorScheme.primary
                        } else {
                            androidx.compose.material3.MaterialTheme.colorScheme.error
                        },
                    )
                    updateProgress?.let { p ->
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { p.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("Загрузка: ${(p * 100).toInt()}%")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = updateProgress == null,
                    onClick = { vm.downloadAndInstallUpdate(info) },
                ) {
                    Text(if (updateProgress == null) "Обновить" else "Загрузка...")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = updateProgress == null,
                    onClick = vm::dismissUpdateDialog,
                ) {
                    Text("Позже")
                }
            },
        )
    }
}
