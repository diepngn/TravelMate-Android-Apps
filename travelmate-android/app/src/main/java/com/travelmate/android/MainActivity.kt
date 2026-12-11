package com.travelmate.android

import android.content.Intent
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
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.ui.zIndex
import com.travelmate.android.ui.components.ChatbotFloatingButton
import com.travelmate.android.ui.components.StartupIntroVideoOverlay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.travelmate.android.ui.screens.TourBookingScreen
import com.travelmate.android.ui.screens.TourDetailScreen
import com.travelmate.android.ui.screens.ToursScreen
import com.travelmate.android.ui.screens.TravelScreen
import com.travelmate.android.ui.screens.TripOrderDetailScreen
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
                var showStartupIntro by rememberSaveable { mutableStateOf(true) }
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
                val currentRoute = backStack?.destination?.route ?: "login"
                val showBottomBar = CustomerNavigationPolicy.shouldShowBottomBar(currentRoute)
                val isViewingDetail = currentRoute.startsWith("detail/")
                val showFloatingActions = CustomerNavigationPolicy.shouldShowFloatingActions(currentRoute)
                val activelyViewingCurrentDetail = isViewingDetail &&
                    backStack?.arguments?.getLong("id") == lastViewedAccommodation?.id

                fun navigateBottomTab(tab: CustomerBottomTabSpec) {
                    val alreadySelected = CustomerNavigationPolicy.isTabSelected(tab.id, currentRoute)
                    if (alreadySelected) {
                        if (currentRoute != tab.baseRoutePattern) {
                            navController.popBackStack(tab.baseRoutePattern, inclusive = false)
                        }
                        return
                    }
                    navController.navigate(tab.defaultRoute) {
                        popUpTo("home") {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                fun tabIcon(tabId: String) = when (tabId) {
                    "home" -> Icons.Default.Home
                    "stays" -> Icons.Default.Hotel
                    "tours" -> Icons.Default.Map
                    "travel" -> Icons.Default.Explore
                    else -> Icons.Default.Luggage
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    WorkspaceModalHost {
                        Scaffold(
                        bottomBar = {
                            if (showBottomBar) {
                                NavigationBar(containerColor = Color.White) {
                                    CustomerNavigationPolicy.bottomTabs.forEach { tab ->
                                        NavigationBarItem(
                                            selected = CustomerNavigationPolicy.isTabSelected(tab.id, currentRoute),
                                            onClick = { navigateBottomTab(tab) },
                                            icon = { Icon(tabIcon(tab.id), null) },
                                            label = { Text(tab.label, fontSize = 10.sp, maxLines = 1) }
                                        )
                                    }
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
                                        modifier = Modifier.zIndex(1f),
                                        containerColor = Color.White,
                                        contentColor = TmBlue
                                    ) {
                                        Icon(Icons.Default.Map, contentDescription = "Chỉ đường AR")
                                    }
                                    ChatbotFloatingButton(
                                        onClick = { showChatbot = true },
                                        showChatbot = showChatbot,
                                        isArActive = activeArDestination != null
                                    )
                                }
                            }
                        }
                    ) { padding ->
                        Box(modifier = Modifier.padding(padding)) {
                            NavHost(navController = navController, startDestination = "login") {
                                composable("login") {
                                    LoginScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onLoginSuccess = {
                                            if (!navController.popBackStack()) {
                                                navController.navigate("home") {
                                                    popUpTo("login") { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            }
                                        },
                                        onSkip = {
                                            if (!navController.popBackStack()) {
                                                navController.navigate("home") {
                                                    popUpTo("login") { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            }
                                        },
                                        onServerChanged = { apiVersion++ }
                                    )
                                }

                                composable("home") {
                                    HomeScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onSearch = { type, kw ->
                                            navController.navigate("search?type=${Uri.encode(type)}&keyword=${Uri.encode(kw)}") {
                                                popUpTo("home") { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenDetail = { id -> navController.navigate("detail/$id") },
                                        onOpenVouchers = { navController.navigate("profile") { launchSingleTop = true } },
                                        onOpenLogin = { navController.navigate("login") { launchSingleTop = true } },
                                        onOpenProfile = { navController.navigate("profile") { launchSingleTop = true } },
                                        onServerChanged = { apiVersion++ },
                                        onOpenTours = { kw ->
                                            navController.navigate("tours?keyword=${Uri.encode(kw)}&tourType=ALL") {
                                                popUpTo("home") { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenTourDetail = { tourId -> navController.navigate("tour/$tourId") }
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
                                            navController.navigate("search?type=HOTEL&keyword=${Uri.encode(dest)}") {
                                                popUpTo("home") { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenTours = { kw ->
                                            navController.navigate("tours?keyword=${Uri.encode(kw)}&tourType=ALL") {
                                                popUpTo("home") { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenTourDetail = { tourId -> navController.navigate("tour/$tourId") }
                                    )
                                }

                                composable("my-bookings") {
                                    MyBookingsScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onOpenLogin = { navController.navigate("login") { launchSingleTop = true } },
                                        onOpenTripOrder = { tripOrderId -> navController.navigate("trip-order/$tripOrderId") },
                                        onBookSuggestedTour = { tId, depId, bookingId ->
                                            navController.navigate("tour-booking/$tId?departureId=$depId&linkedBookingId=$bookingId")
                                        },
                                        onOpenTours = { kw ->
                                            navController.navigate("tours?keyword=${Uri.encode(kw)}&tourType=ALL") {
                                                popUpTo("home") { saveState = true }
                                                launchSingleTop = true
                                            }
                                        }
                                    )
                                }

                                composable("profile") {
                                    ProfileScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onOpenLogin = { navController.navigate("login") { launchSingleTop = true } },
                                        onLoggedOut = {
                                            navController.navigate("home") {
                                                popUpTo("home") { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onServerChanged = { apiVersion++ },
                                        onBack = { navController.popBackStack() }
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
                                        onOpenTourDetail = { tourId -> navController.navigate("tour/$tourId") },
                                        onBookRoom = { room, accName, propertyType, checkIn, checkOut ->
                                            if (sessionManager.getToken() == null) {
                                                navController.navigate("login") { launchSingleTop = true }
                                            } else {
                                                navController.navigate(
                                                    "booking/${room.id}/${Uri.encode(room.roomName)}/${Uri.encode(accName)}/${Uri.encode(propertyType)}/${room.pricePerNight.toLong()}/${Uri.encode(checkIn)}/${Uri.encode(checkOut)}"
                                                )
                                            }
                                        }
                                    )
                                }

                                composable(
                                    route = "tours?keyword={keyword}&tourType={tourType}",
                                    arguments = listOf(
                                        navArgument("keyword") { defaultValue = "" },
                                        navArgument("tourType") { defaultValue = "ALL" }
                                    )
                                ) { backStackEntry ->
                                    val kw = backStackEntry.arguments?.getString("keyword") ?: ""
                                    val tt = backStackEntry.arguments?.getString("tourType") ?: "ALL"
                                    ToursScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        initialKeyword = kw,
                                        initialTourType = tt,
                                        onBack = if (kw.isNotBlank() || tt != "ALL") {
                                            { navController.popBackStack() }
                                        } else null,
                                        onOpenTourDetail = { tourId -> navController.navigate("tour/$tourId") }
                                    )
                                }

                                composable(
                                    route = "tour/{tourId}",
                                    arguments = listOf(navArgument("tourId") { type = NavType.LongType })
                                ) { backStackEntry ->
                                    val id = backStackEntry.arguments?.getLong("tourId") ?: 0L
                                    TourDetailScreen(
                                        tourId = id,
                                        api = api,
                                        sessionManager = sessionManager,
                                        onBack = { navController.popBackStack() },
                                        onBookTour = { tId, depId ->
                                            if (sessionManager.getToken() == null) {
                                                navController.navigate("login")
                                            } else {
                                                navController.navigate("tour-booking/$tId?departureId=$depId&linkedBookingId=0")
                                            }
                                        },
                                        onOpenArDestination = { dest -> activeArDestination = dest }
                                    )
                                }

                                composable(
                                    route = "tour-booking/{tourId}?departureId={departureId}&linkedBookingId={linkedBookingId}",
                                    arguments = listOf(
                                        navArgument("tourId") { type = NavType.LongType },
                                        navArgument("departureId") {
                                            type = NavType.LongType
                                            defaultValue = 0L
                                        },
                                        navArgument("linkedBookingId") {
                                            type = NavType.LongType
                                            defaultValue = 0L
                                        }
                                    )
                                ) { backStackEntry ->
                                    val id = backStackEntry.arguments?.getLong("tourId") ?: 0L
                                    val depId = backStackEntry.arguments?.getLong("departureId")?.takeIf { it > 0L }
                                    val linkedId = backStackEntry.arguments?.getLong("linkedBookingId")?.takeIf { it > 0L }
                                    TourBookingScreen(
                                        tourId = id,
                                        initialDepartureId = depId,
                                        linkedExistingBookingId = linkedId,
                                        api = api,
                                        onBack = { navController.popBackStack() },
                                        onOpenVnpay = { url ->
                                            this@MainActivity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        },
                                        onTripOrderCreated = { orderId ->
                                            navController.navigate("trip-order/$orderId") {
                                                popUpTo("tour/$id")
                                            }
                                        }
                                    )
                                }

                                composable(
                                    route = "trip-order/{tripOrderId}",
                                    arguments = listOf(navArgument("tripOrderId") { type = NavType.LongType })
                                ) { backStackEntry ->
                                    val orderId = backStackEntry.arguments?.getLong("tripOrderId") ?: 0L
                                    TripOrderDetailScreen(
                                        tripOrderId = orderId,
                                        api = api,
                                        onBack = { navController.popBackStack() },
                                        onOpenVnpay = { url ->
                                            this@MainActivity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        },
                                        onOpenArDestination = { dest -> activeArDestination = dest }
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
