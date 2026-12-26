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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.AccommodationSummary
import com.travelmate.android.data.model.OrderFilterKey
import com.travelmate.android.data.model.TravelPostDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.ui.ar.ArDestinationPickerSheet
import com.travelmate.android.ui.ar.ArNavigationOverlay
import com.travelmate.android.ui.components.ChatbotDialog
import com.travelmate.android.ui.components.WorkspaceModalHost
import com.travelmate.android.ui.components.home.HomeSearchCriteria
import com.travelmate.arnav.domain.model.ArCapabilityReport
import com.travelmate.arnav.domain.model.ArDestination
import com.travelmate.android.ui.screens.AccommodationDetailScreen
import com.travelmate.android.ui.screens.AccommodationsScreen
import com.travelmate.android.ui.screens.BookingDetailScreen
import com.travelmate.android.ui.screens.BookingScreen
import com.travelmate.android.ui.screens.HomeScreen
import com.travelmate.android.ui.screens.LoginScreen
import com.travelmate.android.ui.screens.MyBookingsScreen
import com.travelmate.android.ui.screens.PaymentResultScreen
import com.travelmate.android.ui.screens.ProfileScreen
import com.travelmate.android.ui.screens.TourBookingScreen
import com.travelmate.android.ui.screens.TourDetailScreen
import com.travelmate.android.ui.screens.ToursScreen
import com.travelmate.android.ui.screens.TravelArticleDetailScreen
import com.travelmate.android.ui.screens.TravelScreen
import com.travelmate.android.ui.screens.TravelDiscoveryFeedState
import com.travelmate.android.ui.screens.TripOrderDetailScreen
import com.travelmate.android.ui.screens.account.ChangePasswordScreen
import com.travelmate.android.ui.screens.account.CustomerSupportScreen
import com.travelmate.android.ui.screens.account.DeleteAccountScreen
import com.travelmate.android.ui.screens.account.PersonalProfileScreen
import com.travelmate.android.ui.screens.account.PolicyCenterScreen
import com.travelmate.android.ui.screens.account.PolicyDetailScreen
import com.travelmate.android.ui.screens.account.SecurityScreen
import com.travelmate.android.ui.screens.account.TravelPreferencesScreen
import com.travelmate.android.ui.screens.account.VoucherWalletScreen
import com.travelmate.android.ui.screens.auth.ForgotPasswordScreen
import com.travelmate.android.ui.components.auth.LoginSuccessTransitionOverlay
import com.travelmate.android.ui.components.auth.rememberReducedMotionEnabled
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TravelMateTheme

private data class PendingVnpayAttempt(
    val txnRef: String,
    val orderType: String,
    val bookingId: Long? = null,
    val tripOrderId: Long? = null
)

class MainActivity : ComponentActivity() {
    private var latestPaymentResultUri by mutableStateOf<Uri?>(null)

    private fun capturePaymentIntent(incoming: Intent?) {
        val data = incoming?.data ?: return
        if (data.scheme.equals("travelmate", ignoreCase = true) &&
            data.host.equals("payment-result", ignoreCase = true)
        ) {
            latestPaymentResultUri = data
            incoming.data = null
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        capturePaymentIntent(intent)
        setIntent(Intent(intent).apply { data = null })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ApiClient.installCoilImageLoader(applicationContext, SessionManager(applicationContext))
        capturePaymentIntent(intent)
        setContent {
            TravelMateTheme {
                val navController = rememberNavController()
                val sessionManager = remember { SessionManager(applicationContext) }
                val api = remember { ApiClient.create(sessionManager) }
                val reducedMotion = rememberReducedMotionEnabled()
                var userRefreshKey by remember { mutableIntStateOf(0) }
                var showStartupIntro by rememberSaveable { mutableStateOf(true) }
                var showLoginSuccessTransition by remember { mutableStateOf(false) }
                var pendingAuthSuccessNav by rememberSaveable { mutableStateOf(false) }
                var showChatbot by remember { mutableStateOf(false) }
                var showArDestinationSheet by remember { mutableStateOf(false) }
                var lastViewedAccommodation by remember { mutableStateOf<AccommodationSummary?>(null) }
                var activeArDestination by remember { mutableStateOf<ArDestination?>(null) }
                var activeArCapabilities by remember { mutableStateOf<ArCapabilityReport?>(null) }
                var homeSearchCriteria by remember { mutableStateOf(HomeSearchCriteria()) }
                var travelFeedState by remember { mutableStateOf(TravelDiscoveryFeedState()) }
                var selectedTravelPost by remember { mutableStateOf<TravelPostDto?>(null) }
                var myBookingsTab by rememberSaveable { mutableIntStateOf(0) }
                var myBookingsFilter by rememberSaveable { mutableStateOf(OrderFilterKey.ALL) }
                val myBookingsStayListState: LazyListState = rememberLazyListState()
                val myBookingsTripListState: LazyListState = rememberLazyListState()
                var ordersRefreshSignal by remember { mutableIntStateOf(0) }
                var pendingVnpayAttempt by remember { mutableStateOf<PendingVnpayAttempt?>(null) }
                var pausedSinceVnpayLaunch by remember { mutableStateOf(false) }
                var latestSignedVnpParams by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

                fun navigateToPaymentResult(
                    txnRef: String,
                    orderType: String,
                    bookingId: Long?,
                    tripOrderId: Long?,
                    hintStatus: String = ""
                ) {
                    val bId = bookingId ?: 0L
                    val tId = tripOrderId ?: 0L
                    val currentDest = navController.currentDestination
                    val currentRoutePattern = currentDest?.route.orEmpty()
                    val shouldReplaceCurrent = currentRoutePattern.startsWith("payment-result") ||
                        currentRoutePattern.startsWith("tour-booking/") ||
                        currentRoutePattern.startsWith("booking/")
                    navController.navigate(
                        "payment-result?txnRef=${Uri.encode(txnRef)}&orderType=${Uri.encode(orderType)}&bookingId=$bId&tripOrderId=$tId&status=${Uri.encode(hintStatus)}"
                    ) {
                        if (shouldReplaceCurrent && currentDest != null) {
                            popUpTo(currentDest.id) {
                                inclusive = true
                                saveState = false
                            }
                        }
                        launchSingleTop = true
                        restoreState = false
                    }
                }

                fun resetToCleanHomeAndOrders(targetTab: Int) {
                    ordersRefreshSignal++
                    myBookingsTab = targetTab
                    val poppedToHome = navController.popBackStack("home", inclusive = false, saveState = false)
                    if (!poppedToHome) {
                        navController.navigate("home") {
                            popUpTo(navController.graph.id) {
                                inclusive = true
                                saveState = false
                            }
                            launchSingleTop = true
                            restoreState = false
                        }
                    }
                    navController.navigate("my-bookings") {
                        popUpTo("home") {
                            inclusive = false
                            saveState = false
                        }
                        launchSingleTop = true
                        restoreState = false
                    }
                }

                fun launchVnpayBrowser(
                    paymentUrl: String,
                    txnRef: String,
                    orderType: String,
                    bookingId: Long?,
                    tripOrderId: Long?
                ) {
                    latestSignedVnpParams = emptyMap()
                    pendingVnpayAttempt = PendingVnpayAttempt(
                        txnRef = txnRef,
                        orderType = orderType,
                        bookingId = bookingId,
                        tripOrderId = tripOrderId
                    )
                    pausedSinceVnpayLaunch = false
                    this@MainActivity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(paymentUrl)))
                }

                LaunchedEffect(latestPaymentResultUri) {
                    val uri = latestPaymentResultUri ?: return@LaunchedEffect
                    val vnpMap = buildMap<String, String> {
                        uri.queryParameterNames.forEach { key ->
                            if (key.startsWith("vnp_")) {
                                uri.getQueryParameter(key)?.let { put(key, it) }
                            }
                        }
                    }
                    latestSignedVnpParams = vnpMap
                    val attempt = pendingVnpayAttempt
                    val txnRef = uri.getQueryParameter("txnRef")?.ifBlank { null }
                        ?: uri.getQueryParameter("vnp_TxnRef")?.ifBlank { null }
                        ?: attempt?.txnRef.orEmpty()
                    val orderType = uri.getQueryParameter("orderType")?.ifBlank { null }
                        ?: attempt?.orderType
                        ?: "BOOKING"
                    val hintStatus = uri.getQueryParameter("status").orEmpty()
                    val bId = uri.getQueryParameter("bookingId")?.toLongOrNull() ?: attempt?.bookingId
                    val tId = uri.getQueryParameter("tripOrderId")?.toLongOrNull() ?: attempt?.tripOrderId
                    pendingVnpayAttempt = null
                    pausedSinceVnpayLaunch = false
                    latestPaymentResultUri = null
                    ordersRefreshSignal++
                    navigateToPaymentResult(
                        txnRef = txnRef,
                        orderType = orderType,
                        bookingId = bId,
                        tripOrderId = tId,
                        hintStatus = hintStatus
                    )
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_PAUSE -> {
                                if (pendingVnpayAttempt != null) {
                                    pausedSinceVnpayLaunch = true
                                }
                            }
                            Lifecycle.Event.ON_RESUME -> {
                                val attempt = pendingVnpayAttempt
                                if (pausedSinceVnpayLaunch && attempt != null && latestPaymentResultUri == null) {
                                    pendingVnpayAttempt = null
                                    pausedSinceVnpayLaunch = false
                                    ordersRefreshSignal++
                                    navigateToPaymentResult(
                                        txnRef = attempt.txnRef,
                                        orderType = attempt.orderType,
                                        bookingId = attempt.bookingId,
                                        tripOrderId = attempt.tripOrderId
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                val startDestination = remember {
                    if (sessionManager.hasActiveCustomerSession()) "home" else "login"
                }

                LaunchedEffect(Unit) {
                    if (sessionManager.getToken() != null) {
                        runCatching { api.getMe() }
                            .onSuccess { res ->
                                if (res.success && res.data != null && res.data.role.uppercase() == "USER") {
                                    sessionManager.updateUser(res.data)
                                    userRefreshKey++
                                } else {
                                    sessionManager.clearAuth()
                                    userRefreshKey++
                                    if (navController.currentDestination?.route != "login") {
                                        navController.navigate("login") {
                                            popUpTo(0) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                }
                            }
                            .onFailure { ex ->
                                if (ex is retrofit2.HttpException && (ex.code() == 401 || ex.code() == 403)) {
                                    sessionManager.clearAuth()
                                    userRefreshKey++
                                    if (navController.currentDestination?.route != "login") {
                                        navController.navigate("login") {
                                            popUpTo(0) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    }
                                }
                            }
                    }
                }

                val backStack by navController.currentBackStackEntryAsState()
                val currentRoute = backStack?.destination?.route ?: "login"
                LaunchedEffect(currentRoute) {
                    if (currentRoute == "home" || currentRoute == "profile") {
                        userRefreshKey++
                    }
                }
                val showBottomBar = CustomerNavigationPolicy.shouldShowBottomBar(currentRoute)
                val isViewingDetail = currentRoute.startsWith("detail/")
                val showFloatingActions = CustomerNavigationPolicy.shouldShowFloatingActions(currentRoute)
                val activelyViewingCurrentDetail = isViewingDetail &&
                    backStack?.arguments?.getLong("id") == lastViewedAccommodation?.id

                fun navigateBottomTab(tab: CustomerBottomTabSpec) {
                    val alreadySelected = CustomerNavigationPolicy.isTabSelected(tab.id, currentRoute)
                    if (alreadySelected) {
                        if (currentRoute != tab.baseRoutePattern) {
                            if (!navController.popBackStack(tab.baseRoutePattern, inclusive = false)) {
                                navController.navigate(tab.defaultRoute) {
                                    popUpTo("home") { saveState = false }
                                    launchSingleTop = true
                                    restoreState = false
                                }
                            }
                        }
                        return
                    }

                    val allowSaveState = CustomerNavigationPolicy.canSaveTabStateFrom(currentRoute)

                    if (tab.id == "home") {
                        val popped = navController.popBackStack("home", inclusive = false, saveState = allowSaveState)
                        if (!popped) {
                            navController.navigate("home") {
                                popUpTo(navController.graph.id) {
                                    inclusive = true
                                    saveState = false
                                }
                                launchSingleTop = true
                                restoreState = false
                            }
                        }
                        return
                    }

                    val hasHomeInStack = runCatching { navController.getBackStackEntry("home") }.isSuccess
                    if (!hasHomeInStack) {
                        navController.navigate("home") {
                            popUpTo(navController.graph.id) {
                                inclusive = true
                                saveState = false
                            }
                            launchSingleTop = true
                            restoreState = false
                        }
                    }

                    navController.navigate(tab.defaultRoute) {
                        popUpTo("home") {
                            inclusive = false
                            saveState = allowSaveState
                        }
                        launchSingleTop = true
                        restoreState = tab.id != "bookings"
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
                            NavHost(navController = navController, startDestination = startDestination) {
                                composable("login") {
                                    LoginScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        brandIntroReady = !showStartupIntro,
                                        onLoginSuccess = {
                                            pendingAuthSuccessNav = true
                                            showLoginSuccessTransition = true
                                        },
                                        onOpenForgotPassword = { prefillEmail ->
                                            navController.navigate("forgot-password?email=${Uri.encode(prefillEmail)}") {
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenTerms = {
                                            navController.navigate("account/policy/terms") {
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenPrivacyPolicy = {
                                            navController.navigate("account/policy/privacy_policy") {
                                                launchSingleTop = true
                                            }
                                        },
                                        onSkip = {
                                            if (!navController.popBackStack()) {
                                                navController.navigate("home") {
                                                    popUpTo("login") { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            }
                                        }
                                    )
                                }

                                composable(
                                    route = "forgot-password?email={email}",
                                    arguments = listOf(
                                        navArgument("email") {
                                            type = NavType.StringType
                                            defaultValue = ""
                                        }
                                    )
                                ) { backStackEntry ->
                                    val initialEmail = backStackEntry.arguments?.getString("email").orEmpty()
                                    ForgotPasswordScreen(
                                        api = api,
                                        initialEmail = initialEmail,
                                        onBack = { navController.popBackStack() }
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
                                        onOpenVouchers = { navController.navigate("account/vouchers") { launchSingleTop = true } },
                                        onOpenLogin = { navController.navigate("login") { launchSingleTop = true } },
                                        onOpenProfile = { navController.navigate("profile") { launchSingleTop = true } },
                                        userRefreshKey = userRefreshKey,
                                        onOpenTours = { kw ->
                                            navController.navigate("tours?keyword=${Uri.encode(kw)}&tourType=ALL") {
                                                popUpTo("home") { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenTourDetail = { tourId -> navController.navigate("tour/$tourId") },
                                        initialSearchCriteria = homeSearchCriteria,
                                        onSearchCriteriaChange = { homeSearchCriteria = it },
                                        onSearchSubmit = { criteria ->
                                            homeSearchCriteria = criteria
                                            if (criteria.category.isTour) {
                                                navController.navigate("tours?keyword=${Uri.encode(criteria.keyword)}&tourType=ALL") {
                                                    popUpTo("home") { saveState = true }
                                                    launchSingleTop = true
                                                }
                                            } else {
                                                navController.navigate(
                                                    "search?type=${Uri.encode(criteria.category.typeCode)}&keyword=${Uri.encode(criteria.keyword)}"
                                                ) {
                                                    popUpTo("home") { saveState = true }
                                                    launchSingleTop = true
                                                }
                                            }
                                        }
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
                                        onOpenDetail = { id -> navController.navigate("detail/$id") },
                                        initialAdults = homeSearchCriteria.adults,
                                        initialChildren = homeSearchCriteria.children,
                                        initialRooms = homeSearchCriteria.rooms
                                    )
                                }

                                composable("travel") {
                                    TravelScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        cachedFeed = travelFeedState,
                                        onFeedUpdated = { travelFeedState = it },
                                        onOpenPost = { post ->
                                            selectedTravelPost = post
                                            navController.navigate("travel/post/${post.id}")
                                        }
                                    )
                                }

                                composable(
                                    route = "travel/post/{postId}",
                                    arguments = listOf(navArgument("postId") { type = NavType.LongType })
                                ) { backStackEntry ->
                                    val postId = backStackEntry.arguments?.getLong("postId") ?: 0L
                                    TravelArticleDetailScreen(
                                        postId = postId,
                                        initialPost = selectedTravelPost?.takeIf { it.id == postId },
                                        api = api,
                                        sessionManager = sessionManager,
                                        onBack = { navController.popBackStack() },
                                        onFindAccommodations = { dest ->
                                            navController.navigate("search?type=ALL&keyword=${Uri.encode(dest)}") {
                                                popUpTo("home") { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onExploreTours = { kw ->
                                            navController.navigate("tours?keyword=${Uri.encode(kw)}&tourType=ALL") {
                                                popUpTo("home") { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenAccommodation = { accId -> navController.navigate("detail/$accId") },
                                        onOpenTourDetail = { tourId -> navController.navigate("tour/$tourId") }
                                    )
                                }

                                composable("my-bookings") {
                                    MyBookingsScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        selectedTab = myBookingsTab,
                                        onTabSelected = { myBookingsTab = it },
                                        selectedFilter = myBookingsFilter,
                                        onFilterSelected = { myBookingsFilter = it },
                                        stayListState = myBookingsStayListState,
                                        tripListState = myBookingsTripListState,
                                        refreshSignal = ordersRefreshSignal,
                                        onOpenLogin = { navController.navigate("login") { launchSingleTop = true } },
                                        onOpenBookingDetail = { bookingId ->
                                            navController.navigate("booking-detail/$bookingId")
                                        },
                                        onOpenTripOrder = { tripOrderId ->
                                            navController.navigate("trip-order/$tripOrderId")
                                        },
                                        onLaunchVnpayForBooking = { url, txnRef, bId ->
                                            launchVnpayBrowser(url, txnRef, "BOOKING", bId, null)
                                        },
                                        onLaunchVnpayForTripOrder = { url, txnRef, tId ->
                                            launchVnpayBrowser(url, txnRef, "TRIP_ORDER", null, tId)
                                        },
                                        onOpenSearch = {
                                            navController.navigate("search?type=&keyword=") {
                                                popUpTo("home") { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenTours = { kw ->
                                            navController.navigate("tours?keyword=${Uri.encode(kw)}&tourType=ALL") {
                                                popUpTo("home") { saveState = true }
                                                launchSingleTop = true
                                            }
                                        }
                                    )
                                }

                                composable(
                                    route = "booking-detail/{bookingId}",
                                    arguments = listOf(navArgument("bookingId") { type = NavType.LongType })
                                ) { backStackEntry ->
                                    val bookingId = backStackEntry.arguments?.getLong("bookingId") ?: 0L
                                    BookingDetailScreen(
                                        bookingId = bookingId,
                                        api = api,
                                        sessionManager = sessionManager,
                                        onBack = {
                                            ordersRefreshSignal++
                                            navController.popBackStack()
                                        },
                                        onLaunchVnpay = { url, txnRef, bId ->
                                            launchVnpayBrowser(url, txnRef, "BOOKING", bId, null)
                                        },
                                        onRebook = { b, draft ->
                                            val nights = (b.nights ?: 1).coerceAtLeast(1)
                                            val qty = (b.roomQuantity ?: 1).coerceAtLeast(1)
                                            val basePrice = (b.totalBeforeDiscount ?: b.totalAmount ?: 0.0) / nights / qty
                                            if (draft.roomId > 0L) {
                                                val agesQuery = draft.childrenAges.joinToString(",")
                                                navController.navigate(
                                                    "booking/${draft.roomId}/${Uri.encode(b.roomName ?: "Phòng tiêu chuẩn")}/${Uri.encode(b.accommodationName ?: "Cơ sở lưu trú")}/${Uri.encode("HOTEL")}/${basePrice.toLong()}/${Uri.encode(draft.checkIn)}/${Uri.encode(draft.checkOut)}?adults=${draft.adults}&children=${draft.children}&rooms=${draft.rooms}&childrenAges=${Uri.encode(agesQuery)}"
                                                )
                                            } else if (b.accommodationId != null) {
                                                navController.navigate("detail/${b.accommodationId}")
                                            }
                                        },
                                        onOpenArDestination = { dest -> activeArDestination = dest },
                                        onOpenTripOrder = { tId -> navController.navigate("trip-order/$tId") },
                                        onOpenSupport = {
                                            navController.navigate("account/support") { launchSingleTop = true }
                                        },
                                        onOpenChatbot = { showChatbot = true }
                                    )
                                }

                                composable(
                                    route = "payment-result?txnRef={txnRef}&orderType={orderType}&bookingId={bookingId}&tripOrderId={tripOrderId}&status={status}",
                                    arguments = listOf(
                                        navArgument("txnRef") { type = NavType.StringType; defaultValue = "" },
                                        navArgument("orderType") { type = NavType.StringType; defaultValue = "BOOKING" },
                                        navArgument("bookingId") { type = NavType.LongType; defaultValue = 0L },
                                        navArgument("tripOrderId") { type = NavType.LongType; defaultValue = 0L },
                                        navArgument("status") { type = NavType.StringType; defaultValue = "" }
                                    )
                                ) { backStackEntry ->
                                    val txnRef = backStackEntry.arguments?.getString("txnRef").orEmpty()
                                    val orderType = backStackEntry.arguments?.getString("orderType").orEmpty().ifBlank { "BOOKING" }
                                    val bId = backStackEntry.arguments?.getLong("bookingId")?.takeIf { it > 0L }
                                    val tId = backStackEntry.arguments?.getLong("tripOrderId")?.takeIf { it > 0L }
                                    val hintStatus = backStackEntry.arguments?.getString("status").orEmpty()
                                    PaymentResultScreen(
                                        txnRef = txnRef,
                                        orderType = orderType,
                                        bookingId = bId,
                                        tripOrderId = tId,
                                        initialHintStatus = hintStatus.ifBlank { null },
                                        signedVnpParams = latestSignedVnpParams,
                                        api = api,
                                        onRetryVnpayUrl = { url, newTxnRef, targetType, targetId ->
                                            launchVnpayBrowser(
                                                paymentUrl = url,
                                                txnRef = newTxnRef,
                                                orderType = targetType,
                                                bookingId = if (targetType == "BOOKING") targetId else null,
                                                tripOrderId = if (targetType == "TRIP_ORDER") targetId else null
                                            )
                                        },
                                        onOpenOrderDetail = { targetType, targetId ->
                                            val tab = if (targetType == "TRIP_ORDER") 1 else 0
                                            resetToCleanHomeAndOrders(tab)
                                            val detailRoute = if (targetType == "TRIP_ORDER") {
                                                "trip-order/$targetId"
                                            } else {
                                                "booking-detail/$targetId"
                                            }
                                            navController.navigate(detailRoute) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onBackToOrders = {
                                            resetToCleanHomeAndOrders(if (orderType == "TRIP_ORDER") 1 else 0)
                                        }
                                    )
                                }

                                composable("profile") {
                                    ProfileScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onOpenLogin = { navController.navigate("login") { launchSingleTop = true } },
                                        onLoggedOut = {
                                            userRefreshKey++
                                            navController.navigate("home") {
                                                popUpTo("home") { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        },
                                        onBack = { navController.popBackStack() },
                                        userRefreshKey = userRefreshKey,
                                        onOpenPersonalProfile = { navController.navigate("account/personal-profile") { launchSingleTop = true } },
                                        onOpenTravelPreferences = { navController.navigate("account/preferences") { launchSingleTop = true } },
                                        onOpenVoucherWallet = { navController.navigate("account/vouchers") { launchSingleTop = true } },
                                        onOpenSecurity = { navController.navigate("account/security") { launchSingleTop = true } },
                                        onOpenSupport = { navController.navigate("account/support") { launchSingleTop = true } },
                                        onOpenPolicies = { navController.navigate("account/policies") { launchSingleTop = true } },
                                        onOpenDeleteAccount = { navController.navigate("account/delete") { launchSingleTop = true } }
                                    )
                                }

                                composable("account/personal-profile") {
                                    PersonalProfileScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onBack = { navController.popBackStack() },
                                        onUserUpdated = { userRefreshKey++ },
                                        onOpenLogin = { navController.navigate("login") { launchSingleTop = true } },
                                        onOpenSupport = { navController.navigate("account/support") { launchSingleTop = true } }
                                    )
                                }

                                composable("account/preferences") {
                                    TravelPreferencesScreen(
                                        api = api,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable("account/vouchers") {
                                    VoucherWalletScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable("account/security") {
                                    SecurityScreen(
                                        onOpenChangePassword = { navController.navigate("account/change-password") { launchSingleTop = true } },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable("account/change-password") {
                                    ChangePasswordScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onPasswordChanged = { navController.popBackStack() },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable("account/support") {
                                    CustomerSupportScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable("account/policies") {
                                    PolicyCenterScreen(
                                        onOpenPolicy = { policyId ->
                                            navController.navigate("account/policy/${Uri.encode(policyId)}") {
                                                launchSingleTop = true
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(
                                    route = "account/policy/{policyId}",
                                    arguments = listOf(navArgument("policyId") { type = NavType.StringType })
                                ) { backStackEntry ->
                                    val policyId = backStackEntry.arguments?.getString("policyId") ?: "terms"
                                    PolicyDetailScreen(
                                        policyId = policyId,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable("account/delete") {
                                    DeleteAccountScreen(
                                        api = api,
                                        sessionManager = sessionManager,
                                        onOpenSupport = { navController.navigate("account/support") { launchSingleTop = true } },
                                        onAccountDeleted = {
                                            userRefreshKey++
                                            navController.navigate("login") {
                                                popUpTo(navController.graph.startDestinationId) { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        },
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
                                        initialCheckIn = homeSearchCriteria.checkIn.toString(),
                                        initialCheckOut = homeSearchCriteria.checkOut.toString(),
                                        onBookRoom = { room, accName, propertyType, checkIn, checkOut ->
                                            if (sessionManager.getToken() == null) {
                                                navController.navigate("login") { launchSingleTop = true }
                                            } else {
                                                val agesQuery = homeSearchCriteria.childAges.joinToString(",")
                                                navController.navigate(
                                                    "booking/${room.id}/${Uri.encode(room.roomName)}/${Uri.encode(accName)}/${Uri.encode(propertyType)}/${room.pricePerNight.toLong()}/${Uri.encode(checkIn)}/${Uri.encode(checkOut)}?adults=${homeSearchCriteria.adults}&children=${homeSearchCriteria.children}&rooms=${homeSearchCriteria.rooms}&childrenAges=${Uri.encode(agesQuery)}"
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
                                        initialAdults = homeSearchCriteria.adults,
                                        initialChildren = homeSearchCriteria.children,
                                        initialChildAges = homeSearchCriteria.childAges,
                                        api = api,
                                        onBack = { navController.popBackStack() },
                                        onOpenVnpay = { url ->
                                            this@MainActivity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        },
                                        onTripOrderCreated = { orderId ->
                                            myBookingsTab = 1
                                            ordersRefreshSignal++
                                            navController.navigate("trip-order/$orderId") {
                                                popUpTo("tour/$id")
                                            }
                                        },
                                        onLaunchTripVnpay = { url, txnRef, orderId ->
                                            launchVnpayBrowser(url, txnRef, "TRIP_ORDER", null, orderId)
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
                                        sessionManager = sessionManager,
                                        onBack = {
                                            ordersRefreshSignal++
                                            navController.popBackStack()
                                        },
                                        onLaunchVnpay = { url, txnRef, tId ->
                                            launchVnpayBrowser(url, txnRef, "TRIP_ORDER", null, tId)
                                        },
                                        onOpenArDestination = { dest -> activeArDestination = dest },
                                        onOpenSupport = {
                                            navController.navigate("account/support") { launchSingleTop = true }
                                        },
                                        onOpenChatbot = { showChatbot = true }
                                    )
                                }

                                composable(
                                    route = "booking/{roomId}/{roomName}/{accName}/{propertyType}/{price}/{checkIn}/{checkOut}?adults={adults}&children={children}&rooms={rooms}&childrenAges={childrenAges}",
                                    arguments = listOf(
                                        navArgument("roomId") { type = NavType.LongType },
                                        navArgument("roomName") { type = NavType.StringType },
                                        navArgument("accName") { type = NavType.StringType },
                                        navArgument("propertyType") { type = NavType.StringType },
                                        navArgument("price") { type = NavType.LongType },
                                        navArgument("checkIn") { type = NavType.StringType },
                                        navArgument("checkOut") { type = NavType.StringType },
                                        navArgument("adults") { type = NavType.IntType; defaultValue = 2 },
                                        navArgument("children") { type = NavType.IntType; defaultValue = 0 },
                                        navArgument("rooms") { type = NavType.IntType; defaultValue = 1 },
                                        navArgument("childrenAges") { type = NavType.StringType; defaultValue = "" }
                                    )
                                ) { backStackEntry ->
                                    val roomId = backStackEntry.arguments?.getLong("roomId") ?: 0L
                                    val roomName = backStackEntry.arguments?.getString("roomName") ?: ""
                                    val accName = backStackEntry.arguments?.getString("accName") ?: ""
                                    val propertyType = backStackEntry.arguments?.getString("propertyType") ?: "HOTEL"
                                    val price = (backStackEntry.arguments?.getLong("price") ?: 0L).toDouble()
                                    val checkIn = backStackEntry.arguments?.getString("checkIn") ?: ""
                                    val checkOut = backStackEntry.arguments?.getString("checkOut") ?: ""
                                    val argAdults = backStackEntry.arguments?.getInt("adults") ?: homeSearchCriteria.adults
                                    val argChildren = backStackEntry.arguments?.getInt("children") ?: homeSearchCriteria.children
                                    val argRooms = backStackEntry.arguments?.getInt("rooms") ?: homeSearchCriteria.rooms
                                    val argAges = backStackEntry.arguments?.getString("childrenAges")
                                        ?.split(',')
                                        ?.mapNotNull { it.trim().toIntOrNull() }
                                        .orEmpty()
                                    BookingScreen(
                                        roomId = roomId,
                                        roomName = roomName,
                                        accommodationName = accName,
                                        accommodationPropertyType = propertyType,
                                        pricePerNight = price,
                                        initialCheckIn = checkIn,
                                        initialCheckOut = checkOut,
                                        initialAdults = argAdults,
                                        initialChildren = argChildren,
                                        initialRooms = argRooms,
                                        initialChildAges = argAges,
                                        api = api,
                                        sessionManager = sessionManager,
                                        onBack = { navController.popBackStack() },
                                        onOpenProfile = { navController.navigate("profile") },
                                        onBooked = {
                                            resetToCleanHomeAndOrders(0)
                                        },
                                        onLaunchVnpay = { url, txnRef, bId ->
                                            launchVnpayBrowser(url, txnRef, "BOOKING", bId, null)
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

                    LaunchedEffect(pendingAuthSuccessNav, showLoginSuccessTransition) {
                        if (pendingAuthSuccessNav && !showLoginSuccessTransition) {
                            pendingAuthSuccessNav = false
                            userRefreshKey++
                            if (!navController.popBackStack()) {
                                navController.navigate("home") {
                                    popUpTo("login") { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                    }

                    LoginSuccessTransitionOverlay(
                        visible = showLoginSuccessTransition,
                        reducedMotion = reducedMotion,
                        onCoveredScreen = {
                            pendingAuthSuccessNav = false
                            userRefreshKey++
                            if (!navController.popBackStack()) {
                                navController.navigate("home") {
                                    popUpTo("login") { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        },
                        onTransitionFinished = {
                            showLoginSuccessTransition = false
                        }
                    )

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
