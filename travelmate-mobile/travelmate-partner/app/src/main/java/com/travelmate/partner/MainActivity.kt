package com.travelmate.partner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.travelmate.partner.data.local.SessionManager
import com.travelmate.partner.data.remote.ApiClient
import com.travelmate.partner.ui.components.StartupIntroVideoOverlay
import com.travelmate.partner.ui.screens.*
import com.travelmate.partner.ui.theme.PartnerTheme
import com.travelmate.partner.ui.theme.TmBlue
import com.travelmate.partner.ui.theme.TmBlueDark
import com.travelmate.partner.ui.theme.TmMuted

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ApiClient.installCoilImageLoader(applicationContext, SessionManager(applicationContext))
        setContent {
            PartnerTheme {
                val navController = rememberNavController()
                val sessionManager = remember { SessionManager(applicationContext) }
                var apiVersion by remember { mutableIntStateOf(0) }
                val api = remember(apiVersion) { ApiClient.create(sessionManager) }
                var showStartupIntro by rememberSaveable { mutableStateOf(true) }

                val initialRoute = remember {
                    if (sessionManager.hasActivePartnerSession()) "dashboard" else "login"
                }

                LaunchedEffect(apiVersion) {
                    if (sessionManager.getToken() != null) {
                        runCatching { api.getMe() }
                            .onSuccess { res ->
                                if (res.success && res.data != null && res.data.role.uppercase() == "PARTNER") {
                                    sessionManager.updateUser(res.data)
                                } else {
                                    sessionManager.clearAuth()
                                    navController.navigate("login") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            }
                            .onFailure { ex ->
                                if (ex is retrofit2.HttpException && (ex.code() == 401 || ex.code() == 403)) {
                                    sessionManager.clearAuth()
                                    navController.navigate("login") {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            }
                    }
                }

                val backStack by navController.currentBackStackEntryAsState()
                val currentRoute = backStack?.destination?.route ?: initialRoute
                val showBottomBar = currentRoute in listOf(
                    "dashboard", "properties", "bookings", "finance", "account"
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = Color.White,
                                tonalElevation = 8.dp
                            ) {
                                NavigationBarItem(
                                    selected = currentRoute == "dashboard",
                                    onClick = { navController.navigate("dashboard") { launchSingleTop = true } },
                                    icon = { Icon(Icons.Default.Dashboard, null) },
                                    label = { Text("Tổng quan", fontSize = 10.sp, fontWeight = if (currentRoute == "dashboard") FontWeight.Bold else FontWeight.Normal) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = TmBlue,
                                        selectedTextColor = TmBlueDark,
                                        indicatorColor = Color(0xFFE0F2FE),
                                        unselectedIconColor = TmMuted,
                                        unselectedTextColor = TmMuted
                                    )
                                )
                                NavigationBarItem(
                                    selected = currentRoute == "properties",
                                    onClick = { navController.navigate("properties") { launchSingleTop = true } },
                                    icon = { Icon(Icons.Default.Apartment, null) },
                                    label = { Text("Cơ sở", fontSize = 10.sp, fontWeight = if (currentRoute == "properties") FontWeight.Bold else FontWeight.Normal) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = TmBlue,
                                        selectedTextColor = TmBlueDark,
                                        indicatorColor = Color(0xFFE0F2FE),
                                        unselectedIconColor = TmMuted,
                                        unselectedTextColor = TmMuted
                                    )
                                )
                                NavigationBarItem(
                                    selected = currentRoute == "bookings",
                                    onClick = { navController.navigate("bookings") { launchSingleTop = true } },
                                    icon = { Icon(Icons.AutoMirrored.Filled.EventNote, null) },
                                    label = { Text("Đơn đặt", fontSize = 10.sp, fontWeight = if (currentRoute == "bookings") FontWeight.Bold else FontWeight.Normal) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = TmBlue,
                                        selectedTextColor = TmBlueDark,
                                        indicatorColor = Color(0xFFE0F2FE),
                                        unselectedIconColor = TmMuted,
                                        unselectedTextColor = TmMuted
                                    )
                                )
                                NavigationBarItem(
                                    selected = currentRoute == "finance",
                                    onClick = { navController.navigate("finance") { launchSingleTop = true } },
                                    icon = { Icon(Icons.Default.AccountBalanceWallet, null) },
                                    label = { Text("Tiền & Ví", fontSize = 10.sp, fontWeight = if (currentRoute == "finance") FontWeight.Bold else FontWeight.Normal) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = TmBlue,
                                        selectedTextColor = TmBlueDark,
                                        indicatorColor = Color(0xFFE0F2FE),
                                        unselectedIconColor = TmMuted,
                                        unselectedTextColor = TmMuted
                                    )
                                )
                                NavigationBarItem(
                                    selected = currentRoute == "account",
                                    onClick = { navController.navigate("account") { launchSingleTop = true } },
                                    icon = { Icon(Icons.Default.Person, null) },
                                    label = { Text("Tài khoản", fontSize = 10.sp, fontWeight = if (currentRoute == "account") FontWeight.Bold else FontWeight.Normal) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = TmBlue,
                                        selectedTextColor = TmBlueDark,
                                        indicatorColor = Color(0xFFE0F2FE),
                                        unselectedIconColor = TmMuted,
                                        unselectedTextColor = TmMuted
                                    )
                                )
                            }
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.padding(padding)) {
                        NavHost(
                            navController = navController,
                            startDestination = initialRoute,
                            enterTransition = { fadeIn(tween(250)) + slideInHorizontally(tween(250)) { it / 5 } },
                            exitTransition = { fadeOut(tween(200)) },
                            popEnterTransition = { fadeIn(tween(250)) + slideInHorizontally(tween(250)) { -it / 5 } },
                            popExitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { it / 5 } }
                        ) {
                            composable("login") {
                                PartnerLoginScreen(
                                    api = api,
                                    sessionManager = sessionManager,
                                    onLoginSuccess = {
                                        navController.navigate("dashboard") {
                                            popUpTo("login") { inclusive = true }
                                        }
                                    },
                                    onServerChanged = { apiVersion++ }
                                )
                            }

                            composable("dashboard") {
                                DashboardScreen(
                                    api = api,
                                    sessionManager = sessionManager,
                                    onNavigateProperties = { navController.navigate("properties") { launchSingleTop = true } },
                                    onNavigateBookings = { navController.navigate("bookings") { launchSingleTop = true } },
                                    onNavigateFinance = { navController.navigate("finance") { launchSingleTop = true } },
                                    onNavigateAccount = { navController.navigate("account") { launchSingleTop = true } },
                                    onServerChanged = { apiVersion++ }
                                )
                            }

                            composable("properties") {
                                PropertiesScreen(
                                    api = api,
                                    sessionManager = sessionManager,
                                    onOpenPropertyDetail = { id -> navController.navigate("property/$id") }
                                )
                            }

                            composable(
                                route = "property/{id}",
                                arguments = listOf(navArgument("id") { type = NavType.LongType })
                            ) { backStackEntry ->
                                val id = backStackEntry.arguments?.getLong("id") ?: 0L
                                PropertyDetailScreen(
                                    accommodationId = id,
                                    api = api,
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable("bookings") {
                                PartnerBookingsScreen(api = api)
                            }

                            composable("finance") {
                                FinanceScreen(api = api)
                            }

                            composable("account") {
                                PartnerAccountScreen(
                                    api = api,
                                    sessionManager = sessionManager,
                                    onLoggedOut = {
                                        navController.navigate("login") {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    },
                                    onServerChanged = { apiVersion++ }
                                )
                            }
                        }
                    }
                }

                    if (showStartupIntro) {
                        StartupIntroVideoOverlay(
                            onFinished = { showStartupIntro = false }
                        )
                    }
                }
            }
        }
    }
}
