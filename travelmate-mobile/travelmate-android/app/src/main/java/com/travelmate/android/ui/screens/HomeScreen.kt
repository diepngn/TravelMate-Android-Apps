package com.travelmate.android.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.HomeResponse
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.formatRating5
import com.travelmate.android.ui.components.formatVnd
import com.travelmate.android.ui.components.home.DatePickerBottomSheet
import com.travelmate.android.ui.components.home.FeaturedTourSection
import com.travelmate.android.ui.components.home.GuestRoomBottomSheet
import com.travelmate.android.ui.components.home.HomeHeroHeader
import com.travelmate.android.ui.components.home.HomeSearchCriteria
import com.travelmate.android.ui.components.home.VoucherDetailBottomSheet
import com.travelmate.android.ui.components.home.VoucherSection
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmBlueDark
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmOrange
import com.travelmate.android.ui.theme.TmYellow
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    onSearch: (type: String, keyword: String) -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenVouchers: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenProfile: () -> Unit = {},
    userRefreshKey: Int = 0,
    onOpenTours: (String) -> Unit = {},
    onOpenTourDetail: (Long) -> Unit = {},
    initialSearchCriteria: HomeSearchCriteria = HomeSearchCriteria(),
    onSearchCriteriaChange: (HomeSearchCriteria) -> Unit = {},
    onSearchSubmit: ((HomeSearchCriteria) -> Unit)? = null
) {
    var homeData by remember { mutableStateOf<HomeResponse?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var searchCriteria by remember { mutableStateOf(initialSearchCriteria) }
    var regionIndex by remember { mutableIntStateOf(0) }
    var showDateSheet by remember { mutableStateOf(false) }
    var showGuestSheet by remember { mutableStateOf(false) }
    var selectedVoucherDetail by remember { mutableStateOf<com.travelmate.android.data.model.VoucherDto?>(null) }

    fun updateCriteria(next: HomeSearchCriteria) {
        searchCriteria = next
        onSearchCriteriaChange(next)
    }

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user = remember(userRefreshKey) { sessionManager.getUser() }

    fun loadHome() {
        scope.launch {
            loading = true
            error = null
            try {
                val res = api.getHome()
                if (res.success) {
                    homeData = res.data
                } else {
                    error = res.message
                }
            } catch (e: Exception) {
                error = "Không thể kết nối máy chủ TravelMate. Vui lòng thử lại."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadHome() }

    var featuredTours by remember { mutableStateOf<List<com.travelmate.android.data.model.TourSummaryDto>>(emptyList()) }
    LaunchedEffect(Unit) {
        runCatching { api.searchTours() }.onSuccess { res ->
            if (res.success) featuredTours = (res.data ?: emptyList()).take(6)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC)),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Header + 5 loại dịch vụ + Search Stack theo bố cục IVIVU / TravelMate
        item {
            HomeHeroHeader(
                sessionManager = sessionManager,
                user = user,
                criteria = searchCriteria,
                onCategorySelected = { category ->
                    updateCriteria(searchCriteria.copy(category = category))
                },
                onKeywordChanged = { kw ->
                    updateCriteria(searchCriteria.copy(keyword = kw))
                },
                onOpenDatePicker = { showDateSheet = true },
                onOpenGuestRoomPicker = { showGuestSheet = true },
                onSearchClick = {
                    val trimmedCriteria = searchCriteria.copy(keyword = searchCriteria.keyword.trim())
                    updateCriteria(trimmedCriteria)
                    if (onSearchSubmit != null) {
                        onSearchSubmit(trimmedCriteria)
                    } else if (trimmedCriteria.category.isTour) {
                        onOpenTours(trimmedCriteria.keyword)
                    } else {
                        onSearch(trimmedCriteria.category.typeCode, trimmedCriteria.keyword)
                    }
                },
                onOpenLogin = onOpenLogin,
                onOpenProfile = onOpenProfile
            )
        }

        // Error banner with 1-tap retry
        error?.let { err ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(err, color = Color(0xFFDC2626), fontSize = 13.sp)
                        Button(onClick = { loadHome() }) { Text("Thử lại") }
                    }
                }
            }
        }

        if (loading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = TmBlue)
                }
            }
        }

        // Promo Voucher Banner
        homeData?.heroVoucher?.let { hv ->
            item {
                val heroBannerUrl = ApiClient.resolveImageUrl(sessionManager, hv.imageUrl)
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = TmBlueDark),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onOpenVouchers() }
                ) {
                    Column {
                        if (!heroBannerUrl.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFFFCF8EE)),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = heroBannerUrl,
                                    contentDescription = hv.code,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2.84f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("DEAL CÓ HẠN", color = TmYellow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(hv.name ?: "Ưu đãi TravelMate", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Nhập mã: ${hv.code}", color = Color(0xFFBAE6FD), fontSize = 12.5.sp)
                            }
                            Surface(color = TmYellow, shape = RoundedCornerShape(12.dp)) {
                                Text(
                                    "Nhận deal",
                                    color = Color(0xFF0F172A),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Featured Tour & Combo Carousel (card ảnh 16:9, badge, tên <=2 dòng, meta <=1 dòng, giá cam)
        if (featuredTours.isNotEmpty()) {
            item {
                FeaturedTourSection(
                    tours = featuredTours,
                    sessionManager = sessionManager,
                    onSeeAllClick = { onOpenTours("") },
                    onTourClick = onOpenTourDetail
                )
            }
        }

        // Vouchers horizontal carousel (visual banner + mã nổi bật + meta ngắn + Sao chép mã + chi tiết khi nhấn)
        val vouchers = homeData?.vouchers ?: emptyList()
        if (vouchers.isNotEmpty()) {
            item {
                VoucherSection(
                    vouchers = vouchers,
                    sessionManager = sessionManager,
                    onSeeAllClick = onOpenVouchers,
                    onCopyCode = { v ->
                        clipboard.setText(AnnotatedString(v.code))
                        Toast.makeText(context, "Đã copy mã ${v.code}", Toast.LENGTH_SHORT).show()
                    },
                    onVoucherClick = { v -> selectedVoucherDetail = v }
                )
            }
        }

        // 3-Region Destinations Tabs (Miền Bắc / Miền Trung / Miền Nam)
        item {
            Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                Text("ĐIỂM ĐẾN YÊU THÍCH", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                TabRow(selectedTabIndex = regionIndex) {
                    Tab(selected = regionIndex == 0, onClick = { regionIndex = 0 }, text = { Text("Miền Bắc") })
                    Tab(selected = regionIndex == 1, onClick = { regionIndex = 1 }, text = { Text("Miền Trung") })
                    Tab(selected = regionIndex == 2, onClick = { regionIndex = 2 }, text = { Text("Miền Nam") })
                }
                Spacer(Modifier.height(10.dp))
                val destinations = when (regionIndex) {
                    0 -> homeData?.northDestinations ?: emptyList()
                    1 -> homeData?.centralDestinations ?: emptyList()
                    else -> homeData?.southDestinations ?: emptyList()
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(destinations) { dest ->
                        Box(
                            modifier = Modifier
                                .width(150.dp)
                                .height(110.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSearch("HOTEL", dest.name) }
                        ) {
                            AsyncImage(
                                model = ApiClient.resolveImageUrl(sessionManager, dest.imageUrl ?: "/media/accommodations/demo/resort.jpg"),
                                contentDescription = dest.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBA0F172A))))
                            )
                            Text(
                                dest.name,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Featured Accommodations
        val featured = homeData?.featuredAccommodations ?: emptyList()
        if (featured.isNotEmpty()) {
            item {
                Text(
                    "NƠI LƯU TRÚ NỔI BẬT",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            items(featured) { acc ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clickable { onOpenDetail(acc.id) }
                ) {
                    Column {
                        Box(modifier = Modifier.fillMaxWidth().height(175.dp)) {
                            AsyncImage(
                                model = ApiClient.resolveImageUrl(sessionManager, acc.thumbnailUrl),
                                contentDescription = acc.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Surface(
                                color = TmBlue,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                            ) {
                                Text(
                                    acc.propertyType ?: "HOTEL",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            acc.rating?.takeIf { it > 0.0 }?.let { r ->
                                Surface(
                                    color = Color(0xFF0F172A).copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Star, null, tint = TmYellow, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("${formatRating5(r)}/5.0", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(acc.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${acc.address ?: ""}, ${acc.city ?: ""}",
                                color = TmMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if ((acc.minPrice ?: 0.0) > 0) "${formatVnd(acc.minPrice)} / đêm" else "Liên hệ giá",
                                    color = TmOrange,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                                Text("Xem phòng →", color = TmBlue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    DatePickerBottomSheet(
        visible = showDateSheet,
        initialCheckIn = searchCriteria.checkIn,
        initialCheckOut = searchCriteria.checkOut,
        onDismiss = { showDateSheet = false },
        onApply = { newCheckIn, newCheckOut ->
            updateCriteria(searchCriteria.copy(checkIn = newCheckIn, checkOut = newCheckOut))
            showDateSheet = false
        }
    )

    GuestRoomBottomSheet(
        visible = showGuestSheet,
        initialRooms = searchCriteria.rooms,
        initialAdults = searchCriteria.adults,
        initialChildren = searchCriteria.children,
        initialChildAges = searchCriteria.childAges,
        onDismiss = { showGuestSheet = false },
        onApply = { newRooms, newAdults, newChildren ->
            updateCriteria(
                searchCriteria.copy(
                    rooms = newRooms,
                    adults = newAdults,
                    children = newChildren
                )
            )
            showGuestSheet = false
        },
        onApplyWithAges = { newRooms, newAdults, newChildren, newAges ->
            updateCriteria(
                searchCriteria.copy(
                    rooms = newRooms,
                    adults = newAdults,
                    children = newChildren,
                    childAges = newAges
                )
            )
            showGuestSheet = false
        }
    )

    VoucherDetailBottomSheet(
        voucher = selectedVoucherDetail,
        sessionManager = sessionManager,
        onDismiss = { selectedVoucherDetail = null },
        onCopyCode = { v ->
            clipboard.setText(AnnotatedString(v.code))
            Toast.makeText(context, "Đã copy mã ${v.code}", Toast.LENGTH_SHORT).show()
        }
    )
}
