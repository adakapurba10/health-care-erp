package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

import androidx.room.Room
import com.example.data.db.AppDatabase
import com.example.data.repository.AppRepository
import com.example.service.sync.DatabaseSyncScheduler
import com.example.ui.MainViewModel
import com.example.ui.MainViewModelFactory
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.util.NotificationHelper

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.auth.AuthManager

class MainActivity : FragmentActivity() {
    private lateinit var database: AppDatabase
    private lateinit var repository: AppRepository

    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        android.util.Log.d("MainActivity", "Notification permission granted: $isGranted")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        NotificationHelper.createNotificationChannel(applicationContext)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        database = AppDatabase.getInstance(applicationContext)
        repository = AppRepository(database.appDao())

        // Initialize background WorkManager synchronization if enabled in preferences
        DatabaseSyncScheduler.initDefaultSyncIfEnabled(applicationContext)

        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModelFactory(repository))
            val isDarkModeState by viewModel.isDarkMode.collectAsStateWithLifecycle()
            val isSystemDark = isSystemInDarkTheme()
            val darkTheme = isDarkModeState ?: isSystemDark

            LaunchedEffect(Unit) {
                viewModel.startRealtimeCloudStockWatcher(applicationContext)
                viewModel.checkFirestoreLowStock(applicationContext, triggerPush = false)
            }

            val currentDensity = androidx.compose.ui.platform.LocalDensity.current
            val customDensity = androidx.compose.ui.unit.Density(
                density = currentDensity.density * 0.85f,
                fontScale = currentDensity.fontScale * 0.85f
            )

            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides customDensity) {
                MyApplicationTheme(darkTheme = darkTheme) {
                    HealthCareApp(viewModel)
                }
            }
        }
    }
}

@Composable
fun HealthCareApp(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isLoginScreen = currentDestination?.hierarchy?.any { it.route?.contains("LoginScreen") == true } == true

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (!isLoginScreen) {
                NavigationBar {
                    val screens = listOf(
                        Triple("Dashboard", DashboardScreen, Icons.Default.Dashboard),
                        Triple("Inventory", InventoryScreen, Icons.Default.Inventory),
                        Triple("Assistant", AiAssistantScreen, Icons.Default.SmartToy),
                        Triple("Parties & CRM", RetailersScreen, Icons.Default.Business),
                        Triple("Billing", BillingScreen, Icons.Default.Receipt)
                    )

                    screens.forEach { (title, screen, icon) ->
                        NavigationBarItem(
                            icon = { Icon(icon, contentDescription = title) },
                            label = { Text(title) },
                            selected = currentDestination?.hierarchy?.any { it.route?.contains(screen::class.simpleName!!) == true } == true,
                            onClick = {
                                navController.navigate(screen) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val startScreen = remember {
            if (AuthManager.currentUser.value != null || AuthManager.activeSession.value != null) DashboardScreen else LoginScreen
        }

        NavHost(
            navController = navController,
            startDestination = startScreen,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable<LoginScreen> {
                LoginScreen(
                    onLoginSuccess = {
                        navController.navigate(DashboardScreen) {
                            popUpTo(LoginScreen) { inclusive = true }
                        }
                    },
                    onContinueOffline = {
                        navController.navigate(DashboardScreen) {
                            popUpTo(LoginScreen) { inclusive = true }
                        }
                    }
                )
            }
            composable<DashboardScreen> {
                DashboardScreen(
                    viewModel = viewModel,
                    onNavigateToLogin = {
                        AuthManager.signOut()
                        navController.navigate(LoginScreen) {
                            popUpTo(DashboardScreen) { inclusive = true }
                        }
                    },
                    onNavigateToAdmin = {
                        navController.navigate(AdminPanelRoute)
                    }
                )
            }
            composable<InventoryScreen> { InventoryScreen(viewModel) }
            composable<AiAssistantScreen> { AiAssistantScreen(viewModel) }
            composable<SearchScreen> { SearchScreen(viewModel) }
            composable<RetailersScreen> { RetailersScreen(viewModel) }
            composable<SupplierCrmRoute> {
                SupplierCrmScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable<AdminPanelRoute> {
                AdminPanelScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable<BillingScreen> { BillingScreen(viewModel) }
            composable<BarcodePurchaseScannerScreen> {
                DedicatedBarcodeScannerScreen(
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}

