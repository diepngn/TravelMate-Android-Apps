package com.travelmate.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.TourCategoryDto
import com.travelmate.android.data.model.TourSummaryDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.formatVnd
import com.travelmate.android.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToursScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    initialKeyword: String = "",
    initialTourType: String = "ALL",
    onBack: (() -> Unit)? = null,
    onOpenTourDetail: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    var keyword by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialKeyword) }
    var selectedType by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialTourType) }
    var selectedCategoryCode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var sortBy by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var categories by remember { mutableStateOf<List<TourCategoryDto>>(emptyList()) }
    var tours by remember { mutableStateOf<List<TourSummaryDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun loadTours() {
        scope.launch {
            loading = true
            error = null
            try {
                if (categories.isEmpty()) {
                    val catRes = api.getTourCategories()
                    if (catRes.success) categories = catRes.data ?: emptyList()
                }
                val res = api.searchTours(
                    keyword = keyword.trim().ifBlank { null },
                    tourType = if (selectedType == "ALL") null else selectedType,
                    categoryCode = selectedCategoryCode,
                    sortBy = sortBy
                )
                if (res.success) {
                    tours = res.data ?: emptyList()
                } else {
                    error = res.message ?: "Không tải được danh sách Tour."
                }
            } catch (e: Exception) {
                error = "Lỗi kết nối Tour: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(initialKeyword, initialTourType) {
        loadTours()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Khám phá Tour & Combo", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = TmBg
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Surface(color = Color.White, shadowElevation = 1.dp) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    OutlinedTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        placeholder = { Text("Tìm Tour Đà Lạt, Nha Trang, Phú Quốc...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TmBlue) },
                        trailingIcon = {
                            TextButton(onClick = { loadTours() }) { Text("Tìm") }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val typeItems = listOf(
                            "ALL" to "Tất cả",
                            "COMBO_TOUR_STAY" to "Combo + Phòng",
                            "MULTI_DAY_STAY" to "Tour nhiều ngày",
                            "DAY_TOUR" to "Trong ngày"
                        )
                        items(typeItems) { (code, label) ->
                            FilterChip(
                                selected = selectedType == code,
                                onClick = {
                                    selectedType = code
                                    loadTours()
                                },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }
                    if (categories.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCategoryCode == null,
                                    onClick = {
                                        selectedCategoryCode = null
                                        loadTours()
                                    },
                                    label = { Text("Mọi danh mục", fontSize = 11.sp) }
                                )
                            }
                            items(categories) { cat ->
                                FilterChip(
                                    selected = selectedCategoryCode == cat.code,
                                    onClick = {
                                        selectedCategoryCode = if (selectedCategoryCode == cat.code) null else cat.code
                                        loadTours()
                                    },
                                    label = { Text(cat.name, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }

            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = TmBlue)
                }
            } else if (error != null) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error ?: "", color = Color(0xFFDC2626))
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { loadTours() }) { Text("Thử lại") }
                    }
                }
            } else if (tours.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("Không có tour phù hợp bộ lọc hiện tại.", color = TmMuted)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(tours, key = { it.id }) { tour ->
                        TourSummaryCard(
                            tour = tour,
                            sessionManager = sessionManager,
                            onClick = { onOpenTourDetail(tour.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TourSummaryCard(
    tour: TourSummaryDto,
    sessionManager: SessionManager,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Box {
                AsyncImage(
                    model = ApiClient.resolveImageUrl(sessionManager, tour.thumbnailUrl),
                    contentDescription = tour.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(155.dp).background(Color(0xFFE2E8F0))
                )
                Surface(
                    color = TmBlueDark.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(10.dp).align(Alignment.TopStart)
                ) {
                    Text(
                        text = tour.tourTypeLabel ?: tour.tourType,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (tour.rating != null && tour.rating > 0.0) {
                    Surface(
                        color = Color.White.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(10.dp).align(Alignment.TopEnd)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Icon(Icons.Default.Star, null, tint = TmYellow, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(
                                "${tour.rating} (${tour.reviewCount ?: 0})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TmSlate
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        tour.tourCode,
                        fontSize = 11.sp,
                        color = TmBlue,
                        fontWeight = FontWeight.Bold
                    )
                    if (!tour.categoryName.isNullOrBlank()) {
                        Text("• ${tour.categoryName}", fontSize = 11.sp, color = TmMuted)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    tour.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = TmSlate
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${tour.durationLabel ?: "${tour.days}N${tour.nights}Đ"} • ${tour.departureLocation ?: ""} → ${tour.destinationSummary ?: ""}",
                    fontSize = 12.sp,
                    color = TmMuted
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Giá từ", fontSize = 11.sp, color = TmMuted)
                        Text(
                            formatVnd(tour.startingAdultPrice),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TmOrange
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            if (tour.nextDepartureDate != null) "Khởi hành gần: ${tour.nextDepartureDate}"
                            else "Chưa có đợt mở",
                            fontSize = 11.sp,
                            color = TmSlate
                        )
                        Text(
                            "Còn ${tour.totalRemainingSlots} chỗ (${tour.availableDeparturesCount} đợt)",
                            fontSize = 11.sp,
                            color = if (tour.totalRemainingSlots > 0) TmGreen else Color(0xFFDC2626),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
