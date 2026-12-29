package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.core.PrefsStore
import com.example.data.LuzzAiEngine
import com.example.data.LuzzRepository
import com.example.services.DeviceOperator
import com.example.ui.auth.AuthScreen
import com.example.ui.components.LuzzConfirmationDialog
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AiProviderSettingsScreen
import com.example.ui.screens.AppControlScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GeneralSettingsScreen
import com.example.ui.screens.Mt5AssistantScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PermissionsDashboardScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TaskHistoryScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.screens.WhatsAppAssistantScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.LuzzViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class NavTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    NavTabItem(ROUTE_DASHBOARD, "Beranda", Icons.Filled.Dashboard),
    NavTabItem(ROUTE_CHAT, "Chat", Icons.AutoMirrored.Filled.Chat),
    NavTabItem(ROUTE_VOICE, "Suara", Icons.Filled.Mic),
    NavTabItem(ROUTE_CONTROL, "Kontrol", Icons.Filled.Apps),
    NavTabItem(ROUTE_SETTINGS, "Setelan", Icons.Filled.Settings)
)

@Composable
fun LuzzAppRoot() {
    val context = LocalContext.current
    val firebaseReady = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
    var showSplash by remember { mutableStateOf(true) }

    if (showSplash) {
        SplashScreen(onFinished = { showSplash = false })
        return
    }

    if (!firebaseReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "LUZZ AI",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ElectricCyan,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Konfigurasi Firebase belum terpasang di build ini",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "File app/google-services.json tidak disertakan saat sinkronisasi ke GitHub. Tambahkan isinya ke GitHub Secret bernama GOOGLE_SERVICES_JSON lalu jalankan ulang build APK untuk mengaktifkan login Google, cloud sync, dan Gemini AI.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val viewModel: LuzzViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val dbResId = app.resources.getIdentifier(
                            "firestore_database_id",
                            "string",
                            app.packageName
                        )
                        val databaseId = if (dbResId != 0) app.getString(dbResId) else "(default)"
                        val db = FirebaseFirestore.getInstance(databaseId)
                        LuzzViewModel(
                            repository = LuzzRepository(db),
                            aiEngine = LuzzAiEngine(),
                            prefsStore = PrefsStore(app),
                            deviceOperator = DeviceOperator(app),
                            appContext = app,
                            currentUserId = user.uid,
                            userDisplayName = user.displayName ?: "Pengguna LUZZ",
                            userEmail = user.email
                        )
                    }
                }
            )
            AuthenticatedLuzzShell(viewModel = viewModel)
        }
    }
}

@Composable
private fun AuthenticatedLuzzShell(viewModel: LuzzViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val showChrome = currentRoute in PRIMARY_NAV_ROUTES
    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    val confirmation = pendingConfirmation
    if (confirmation != null) {
        LuzzConfirmationDialog(
            confirmation = confirmation,
            onDismiss = { viewModel.dismissConfirmation() }
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = NavySurfaceHigh,
                        contentColor = TextPrimary
                    )
                }
            },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(containerColor = NavySurface) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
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
                if (showChrome && useRail) {
                    NavigationRail(
                        containerColor = NavySurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = if (localPrefs.onboardingSeen) ROUTE_DASHBOARD else ROUTE_ONBOARDING,
                        modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)
                    ) {
                        composable(ROUTE_ONBOARDING) {
                            OnboardingScreen(
                                onComplete = {
                                    viewModel.completeOnboarding()
                                    navController.navigate(ROUTE_DASHBOARD) {
                                        popUpTo(ROUTE_ONBOARDING) { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(viewModel = viewModel, onNavigate = navigateTo)
                        }
                        composable(ROUTE_VOICE) {
                            VoiceAssistantScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_CHAT) {
                            ChatScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_TASKS) {
                            TaskHistoryScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_CONTROL) {
                            AppControlScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_WHATSAPP) {
                            WhatsAppAssistantScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_MT5) {
                            Mt5AssistantScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_AI_PROVIDER) {
                            AiProviderSettingsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_PERMISSIONS) {
                            PermissionsDashboardScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_SETTINGS) {
                            GeneralSettingsScreen(
                                viewModel = viewModel,
                                onNavigate = navigateTo,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(ROUTE_ABOUT) {
                            AboutScreen(onBack = { navController.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}
