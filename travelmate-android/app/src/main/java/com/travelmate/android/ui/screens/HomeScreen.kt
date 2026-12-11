package com.travelmate.android.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.travelmate.android.ui.components.ServerConfigDialog
import com.travelmate.android.ui.components.TravelMateLogo
import com.travelmate.android.ui.components.formatRating5
import com.travelmate.android.ui.components.formatVnd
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
    onServerChanged: () -> Unit,
    onOpenTours: (String) -> Unit = {},
    onOpenTourDetail: (Long) -> Unit = {}
) {
    var homeData by remember { mutableStateOf<HomeResponse?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedType by remember { mutableStateOf("HOTEL") }
    var keyword by remember { mutableStateOf("") }
    var regionIndex by remember { mutableIntStateOf(0) }
    var showServerDialog by remember { mutableStateOf(false) }

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user = sessionManager.getUser()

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
                error = "Không kết nối được ${sessionManager.getServerUrl()} (${e.message})"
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

    val propertyTabs = listOf(
        "HOTEL" to "Khách sạn",
        "VILLA" to "Villa",
        "HOMESTAY" to "Homestay",
        "RESORT" to "Resort"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC)),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TravelMateLogo()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showServerDialog = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Cài đặt server", tint = TmMuted)
                    }
                    if (user == null) {
                        Button(
                            onClick = onOpenLogin,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE0F2FE), contentColor = TmBlue),
                            shape = RoundedCornerShape(50)
                        ) { Text("Đăng nhập", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    } else {
                        val avatarResolved = ApiClient.resolveImageUrl(sessionManager, user.avatarUrl)
                        Surface(
                            onClick = onOpenProfile,
                            color = Color(0xFFEFF6FF),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(TmBlue),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!avatarResolved.isNullOrBlank()) {
                                        AsyncImage(
                                            model = avatarResolved,
                                            contentDescription = user.fullName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            user.fullName.firstOrNull()?.uppercase() ?: "U",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                Text(
                                    user.fullName,
                                    color = TmBlue,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 135.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hero + Search Card (giống index.html)
        item {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(22.dp))
                    ) {
                        AsyncImage(
                            model = ApiClient.resolveImageUrl(sessionManager, "/assets/images/MienBac/NB.jpg"),
                            contentDescription = "Hero",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x440F172A), Color(0xCC0F172A))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(18.dp)
                        ) {
                            Text(
                                "KHỞI ĐẦU MỌI HÀNH TRÌNH",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp
                            )
                            Text(
                                "KHÁM PHÁ VÀ TẬN HƯỞNG KỲ NGHỈ TRỌN VẸN",
                                color = TmYellow,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Search Card
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(propertyTabs) { (type, label) ->
                                    FilterChip(
                                        selected = selectedType == type,
                                        onClick = { selectedType = type },
                                        label = { Text(label, fontWeight = FontWeight.SemiBold, fontSize = 12.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = TmBlue,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = keyword,
                                onValueChange = { keyword = it },
                                placeholder = { Text("VD: Đà Lạt, Hội An...") },
                                leadingIcon = { Icon(Icons.Default.LocationOn, null, tint = TmBlue) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = TmBlue,
                                    unfocusedBorderColor = Color(0xFFE2E8F0)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { onSearch(selectedType, keyword.ifBlank { "Đà Lạt" }) },
                                colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(46.dp)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("TÌM KIẾM NGAY", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Error banner with 1-tap retry & server switcher
        error?.let { err ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(err, color = Color(0xFFDC2626), fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { loadHome() }) { Text("Thử lại") }
                            OutlinedButton(onClick = { showServerDialog = true }) { Text("Đổi IP Server") }
                        }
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

        // Featured Tour & Combo Carousel
        if (featuredTours.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tour & Combo nổi bật", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = com.travelmate.android.ui.theme.TmSlate)
                    Text(
                        "Xem tất cả →",
                        color = TmBlue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onOpenTours("") }
                    )
                }
                androidx.compose.foundation.lazy.LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(featuredTours, key = { it.id }) { tour ->
                        Card(
                            modifier = Modifier.width(245.dp).clickable { onOpenTourDetail(tour.id) },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(tour.tourTypeLabel ?: tour.tourType, fontSize = 10.5.sp, color = TmBlue, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(3.dp))
                                Text(tour.name, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Text("${tour.durationLabel ?: ""} • Còn ${tour.totalRemainingSlots} chỗ", fontSize = 11.5.sp, color = TmMuted)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    com.travelmate.android.ui.components.formatVnd(tour.startingAdultPrice),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = com.travelmate.android.ui.theme.TmOrange
                                )
                            }
                        }
                    }
                }
            }
        }

        // Vouchers horizontal carousel
        val vouchers = homeData?.vouchers ?: emptyList()
        if (vouchers.isNotEmpty()) {
            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Phiếu giảm giá đang áp dụng", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text(
                            "Xem tất cả",
                            color = TmBlue,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.clickable { onOpenVouchers() }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(vouchers) { v ->
                            val voucherImgUrl = ApiClient.resolveImageUrl(sessionManager, v.imageUrl)
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                modifier = Modifier
                                    .width(272.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp))
                            ) {
                                Column {
                                    if (!voucherImgUrl.isNullOrBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFFFCF8EE)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AsyncImage(
                                                model = voucherImgUrl,
                                                contentDescription = v.code,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(2.84f)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        if (voucherImgUrl.isNullOrBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.ConfirmationNumber, null, tint = TmYellow, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(v.code, fontWeight = FontWeight.ExtraBold, color = TmBlue)
                                            }
                                            Spacer(Modifier.height(6.dp))
                                        }
                                        Text(v.name ?: v.code, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(v.description ?: "", fontSize = 12.sp, color = TmMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(8.dp))
                                        OutlinedButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(v.code))
                                                Toast.makeText(context, "Đã copy mã ${v.code}", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("Copy mã ${v.code}", fontSize = 12.sp) }
                                    }
                                }
                            }
                        }
                    }
                }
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
                                model = ApiClient.resolveImageUrl(sessionManager, dest.imageUrl ?: "/assets/images/resort.jpg"),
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

    ServerConfigDialog(
        visible = showServerDialog,
        sessionManager = sessionManager,
        onDismiss = { showServerDialog = false },
        onSaved = {
            showServerDialog = false
            onServerChanged()
        }
    )
}
