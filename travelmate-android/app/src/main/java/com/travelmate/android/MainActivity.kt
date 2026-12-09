package com.travelmate.android

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.AccommodationSummary
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.ui.ar.ArDestinationPickerSheet
import com.travelmate.android.ui.ar.ArNavigationOverlay
import com.travelmate.android.ui.components.ChatbotDialog
import com.travelmate.android.ui.components.WorkspaceModalHost
import com.travelmate.arnav.domain.model.ArCapabilityReport
import com.travelmate.arnav.domain.model.ArDestination
import com.travelmate.android.ui.screens.AccommodationDetailScreen
import com.travelmate.android.ui.screens.AccommodationsScreen
import com.travelmate.android.ui.screens.BookingScreen
import com.travelmate.android.ui.screens.HomeScreen
import com.travelmate.android.ui.screens.LoginScreen
import com.travelmate.android.ui.screens.MyBookingsScreen
import com.travelmate.android.ui.screens.ProfileScreen
import com.travelmate.android.ui.screens.TravelScreen
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TravelMateTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TravelMateTheme {
                val navController = rememberNavController()
                val sessionManager = remember { SessionManager(applicationContext) }
                var apiVersion by remember { mutableIntStateOf(0) }
                val api = remember(apiVersion) { ApiClient.create(sessionManager) }
                var showChatbot by remember { mutableStateOf(false) }
                var showArDestinationSheet by remember { mutableStateOf(false) }
                var lastViewedAccommodation by remember { mutableStateOf<AccommodationSummary?>(null) }
                var activeArDestination by remember { mutableStateOf<ArDestination?>(null) }
                var activeArCapabilities by remember { mutableStateOf<ArCapabilityReport?>(null) }

                LaunchedEffect(apiVersion) {
                    if (sessionManager.getToken() != null) {
                        runCatching { api.getMe() }
                            .onSuccess { res ->
                                if (res.success && res.data != null && res.data.role.uppercase() == "USER") {
                                    sessionManager.updateUser(res.data)
                                } else {
                                    sessionManager.clearAuth()
                                }
                            }
                            .onFailure { ex ->
                                if (ex is retrofit2.HttpException && ex.code() == 401) {
                                    sessionManager.clearAuth()
                                }
                            }
                    }
                }

                val backStack by navController.currentBackStackEntryAsState()
                val currentRoute = backStack?.destination?.route ?: "home"
                val showBottomBar = currentRoute in listOf(
                    "home", "search?type={type}&keyword={keyword}", "travel", "my-bookings", "profile"
                )
                val isViewingDetail = currentRoute.startsWith("detail/")
                val showFloatingActions = showBottomBar || isViewingDetail
                val activelyViewingCurrentDetail = isViewingDetail &&
                    backStack?.arguments?.getLong("id") == lastViewedAccommodation?.id

                Box(modifier = Modifier.fillMaxSize()) {
                    WorkspaceModalHost {
                        Scaffold(
                        bottomBar = {
                            if (showBottomBar) {
                                NavigationBar(containerColor = Color.White) {
                                    NavigationBarItem(
                                        selected = currentRoute == "home",
                                        onClick = { navController.navigate("home") { launchSingleTop = true } },
                                        icon = { Icon(Icons.Default.Home, null) },
                                        label = { Text("Trang chủ", fontSize = 10.sp) }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute.startsWith("search"),
                                        onClick = { navController.navigate("search?type=ALL&keyword=") { launchSingleTop = true } },
                                        icon = { Icon(Icons.Default.Hotel, null) },
                                        label = { Text("Lưu trú", fontSize = 10.sp) }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == "travel",
                                        onClick = { navController.navigate("travel") { launchSingleTop = true } },
                                        icon = { Icon(Icons.Default.Explore, null) },
                                        label = { Text("Cẩm nang", fontSize = 10.sp) }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == "my-bookings",
                                        onClick = { navController.navigate("my-bookings") { launchSingleTop = true } },
                                        icon = { Icon(Icons.Default.Luggage, null) },
                                        label = { Text("Đơn đặt", fontSize = 10.sp) }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == "profile",
                                        onClick = { navController.navigate("profile") { launchSingleTop = true } },
                                        icon = { Icon(Icons.Default.Person, null) },
                                        label = { Text("Tài khoản", fontSize = 10.sp) }
                                    )
                                }
                            }
                        },
                        floatingActionButton = {
                            if (showFloatingActions) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SmallFloatingActionButton(
                                        onClick = { showArDestinationSheet = true },
                                        containerColor = Color.White,
                                        contentColor = TmBlue
                                    ) {
                                        Icon(Icons.Default.Map, contentDescription = "Chỉ đường AR")
                                    }
                                    FloatingActionButton(
                                        onClick = { showChatbot = true },
                                        containerColor = TmBlue,
                                        contentColor = Color.White
                                    ) {
                                        Icon(Icons.Default.SmartToy, contentDescription = "TravelMate AI")
                                    }
                                }
                            }
                        }
                    ) { padding ->
                        Box(modifier = Modifier.padding(padding)) {
                            NavHost(navController = navController, startDestination = "home") {
                                composable("login") {
                                    LoginScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onLoginSuccess = {
                                            navController.navigate("home") {
                                                popUpTo("login") { inclusive = true }
                                            }
                                        },
                                        onSkip = { navController.navigate("home") },
                                        onServerChanged = { apiVersion++ }
                                    )
                                }

                                composable("home") {
                                    HomeScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onSearch = { type, kw ->
                                            navController.navigate("search?type=${Uri.encode(type)}&keyword=${Uri.encode(kw)}")
                                        },
                                        onOpenDetail = { id -> navController.navigate("detail/$id") },
                                        onOpenVouchers = { navController.navigate("profile") },
                                        onOpenLogin = { navController.navigate("login") },
                                        onServerChanged = { apiVersion++ }
                                    )
                                }

                                composable(
                                    route = "search?type={type}&keyword={keyword}",
                                    arguments = listOf(
                                        navArgument("type") { defaultValue = "ALL" },
                                        navArgument("keyword") { defaultValue = "" }
                                    )
                                ) { backStackEntry ->
                                    val t = backStackEntry.arguments?.getString("type") ?: "ALL"
                                    val kw = backStackEntry.arguments?.getString("keyword") ?: ""
                                    AccommodationsScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        initialType = t,
                                        initialKeyword = kw,
                                        onOpenDetail = { id -> navController.navigate("detail/$id") }
                                    )
                                }

                                composable("travel") {
                                    TravelScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onSearchDestination = { dest ->
                                            navController.navigate("search?type=HOTEL&keyword=${Uri.encode(dest)}")
                                        }
                                    )
                                }

                                composable("my-bookings") {
                                    MyBookingsScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onOpenLogin = { navController.navigate("login") }
                                    )
                                }

                                composable("profile") {
                                    ProfileScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onOpenLogin = { navController.navigate("login") },
                                        onLoggedOut = { navController.navigate("home") },
                                        onServerChanged = { apiVersion++ }
                                    )
                                }

                                composable(
                                    route = "detail/{id}",
                                    arguments = listOf(navArgument("id") { type = NavType.LongType })
                                ) { backStackEntry ->
                                    val id = backStackEntry.arguments?.getLong("id") ?: 0L
                                    AccommodationDetailScreen(
                                        accommodationId = id,
                                        api = api,
                                        sessionManager = sessionManager,
                                        onBack = { navController.popBackStack() },
                                        onAccommodationLoaded = { loaded -> lastViewedAccommodation = loaded },
                                        onBookRoom = { room, accName, propertyType, checkIn, checkOut ->
                                            if (sessionManager.getToken() == null) {
                                                navController.navigate("login")
                                            } else {
                                                navController.navigate(
                                                    "booking/${room.id}/${Uri.encode(room.roomName)}/${Uri.encode(accName)}/${Uri.encode(propertyType)}/${room.pricePerNight.toLong()}/${Uri.encode(checkIn)}/${Uri.encode(checkOut)}"
                                                )
                                            }
                                        }
                                    )
                                }

                                composable(
                                    route = "booking/{roomId}/{roomName}/{accName}/{propertyType}/{price}/{checkIn}/{checkOut}",
                                    arguments = listOf(
                                        navArgument("roomId") { type = NavType.LongType },
                                        navArgument("roomName") { type = NavType.StringType },
                                        navArgument("accName") { type = NavType.StringType },
                                        navArgument("propertyType") { type = NavType.StringType },
                                        navArgument("price") { type = NavType.LongType },
                                        navArgument("checkIn") { type = NavType.StringType },
                                        navArgument("checkOut") { type = NavType.StringType }
                                    )
                                ) { backStackEntry ->
                                    val roomId = backStackEntry.arguments?.getLong("roomId") ?: 0L
                                    val roomName = backStackEntry.arguments?.getString("roomName") ?: ""
                                    val accName = backStackEntry.arguments?.getString("accName") ?: ""
                                    val propertyType = backStackEntry.arguments?.getString("propertyType") ?: "HOTEL"
                                    val price = (backStackEntry.arguments?.getLong("price") ?: 0L).toDouble()
                                    val checkIn = backStackEntry.arguments?.getString("checkIn") ?: ""
                                    val checkOut = backStackEntry.arguments?.getString("checkOut") ?: ""
                                    BookingScreen(
                                        roomId = roomId,
                                        roomName = roomName,
                                        accommodationName = accName,
                                        accommodationPropertyType = propertyType,
                                        pricePerNight = price,
                                        initialCheckIn = checkIn,
                                        initialCheckOut = checkOut,
                                        api = api,
                                        sessionManager = sessionManager,
                                        onBack = { navController.popBackStack() },
                                        onOpenProfile = { navController.navigate("profile") },
                                        onBooked = {
                                            navController.navigate("my-bookings") {
                                                popUpTo("home")
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    ChatbotDialog(
                        visible = showChatbot,
                        api = api,
                        onDismiss = { showChatbot = false }
                    )

                    ArDestinationPickerSheet(
                        visible = showArDestinationSheet,
                        api = api,
                        sessionManager = sessionManager,
                        viewedAccommodation = lastViewedAccommodation,
                        activelyViewingDetail = activelyViewingCurrentDetail,
                        onDismiss = { showArDestinationSheet = false },
                        onStartArNavigation = { dest, report ->
                            activeArDestination = dest
                            activeArCapabilities = report
                        }
                    )
                }

                    val currentArDestination = activeArDestination
                    if (currentArDestination != null) {
                        ArNavigationOverlay(
                            destination = currentArDestination,
                            capabilityReport = activeArCapabilities,
                            api = api,
                            onChangeDestination = {
                                activeArDestination = null
                                showArDestinationSheet = true
                            },
                            onDismiss = {
                                activeArDestination = null
                                activeArCapabilities = null
                            }
                        )
                    }
                }
            }
        }
    }
}
