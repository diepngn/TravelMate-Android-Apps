package com.travelmate.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var keyword by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialKeyword) }
    var selectedType by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialTourType) }
    var selectedCategoryCode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var sortBy by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var categories by remember { mutableStateOf<List<TourCategoryDto>>(emptyList()) }
    var tours by remember { mutableStateOf<List<TourSummaryDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showCategorySheet by remember { mutableStateOf(false) }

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

    val typeItems = remember {
        listOf(
            "ALL" to "Tất cả",
            "COMBO_TOUR_STAY" to "Combo + Phòng",
            "MULTI_DAY_STAY" to "Tour nhiều ngày",
            "DAY_TOUR" to "Trong ngày"
        )
    }

    Column(modifier = Modifier.fillMaxSize().background(TmBg)) {
        Surface(color = Color.White, shadowElevation = 1.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Quay lại",
                                tint = TmSlate,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = "Khám phá Tour & Combo",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TmSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!loading && error == null) {
                        Text(
                            text = "${tours.size} tour",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = TmMuted
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, TmBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = TmBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (keyword.isEmpty()) {
                                Text(
                                    text = "Tìm Đà Lạt, Phú Quốc, Hạ Long...",
                                    fontSize = 13.5.sp,
                                    color = TmMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = keyword,
                                onValueChange = { keyword = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = TmSlate,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(TmBlue),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboardController?.hide()
                                        focusManager.clearFocus()
                                        loadTours()
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (keyword.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    keyword = ""
                                    loadTours()
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Xóa từ khóa",
                                    tint = TmMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = "Tìm",
                            color = TmBlueDark,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    loadTours()
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                        if (categories.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(TmBorder)
                            )
                            Box(
                                modifier = Modifier
                                    .width(44.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showCategorySheet = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Lọc danh mục tour",
                                    tint = if (selectedCategoryCode != null) TmBlue else TmMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (selectedCategoryCode != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 9.dp, end = 9.dp)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(TmBlue)
                                    )
                                }
                            }
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(typeItems) { (code, label) ->
                        val active = selectedType == code
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) Color(0xFFEAF4FF) else Color.White,
                            border = BorderStroke(1.dp, if (active) TmBlue else TmBorder),
                            modifier = Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedType = code
                                    loadTours()
                                }
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (active) Color(0xFF086BB8) else TmMuted,
                                    maxLines = 1
                                )
                            }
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
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Không có tour phù hợp bộ lọc hiện tại.", color = TmMuted)
                    if (keyword.isNotBlank() || selectedType != "ALL" || selectedCategoryCode != null) {
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                keyword = ""
                                selectedType = "ALL"
                                selectedCategoryCode = null
                                loadTours()
                            }
                        ) {
                            Text("Xóa bộ lọc", color = TmBlueDark, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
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

    if (showCategorySheet && categories.isNotEmpty()) {
        ModalBottomSheet(
            onDismissRequest = { showCategorySheet = false },
            containerColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Danh mục Tour",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmSlate,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                TourCategoryFilterOption(
                    label = "Mọi danh mục",
                    selected = selectedCategoryCode == null,
                    onClick = {
                        selectedCategoryCode = null
                        showCategorySheet = false
                        loadTours()
                    }
                )
                categories.forEach { cat ->
                    TourCategoryFilterOption(
                        label = cat.name,
                        selected = selectedCategoryCode == cat.code,
                        onClick = {
                            selectedCategoryCode = if (selectedCategoryCode == cat.code) null else cat.code
                            showCategorySheet = false
                            loadTours()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TourCategoryFilterOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) Color(0xFFEAF4FF) else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, if (selected) TmBlue else TmBorder),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Color(0xFF086BB8) else TmSlate
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = TmBlue,
                    modifier = Modifier.size(18.dp)
                )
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
