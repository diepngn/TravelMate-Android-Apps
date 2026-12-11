package com.travelmate.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.TourDepartureDto
import com.travelmate.android.data.model.TourDepartureSelectionPolicy
import com.travelmate.android.data.model.TourDetailDto
import com.travelmate.android.data.model.TourReviewDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.formatVnd
import com.travelmate.android.ui.theme.*
import com.travelmate.arnav.domain.model.ArDestination
import com.travelmate.arnav.domain.model.ArDestinationCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourDetailScreen(
    tourId: Long,
    api: TravelMateApi,
    sessionManager: SessionManager,
    onBack: () -> Unit,
    onBookTour: (tourId: Long, departureId: Long) -> Unit,
    onOpenArDestination: (ArDestination) -> Unit
) {
    var detail by remember { mutableStateOf<TourDetailDto?>(null) }
    var reviews by remember { mutableStateOf<List<TourReviewDto>>(emptyList()) }
    var selectedDepartureId by remember { mutableStateOf<Long?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(tourId) {
        loading = true
        error = null
        try {
            val res = api.getTourDetail(tourId)
            if (res.success && res.data != null) {
                detail = res.data
                selectedDepartureId = TourDepartureSelectionPolicy.pickDefaultBookableDepartureId(res.data.departures)
                val revRes = runCatching { api.getTourReviews(tourId) }.getOrNull()
                if (revRes?.success == true) reviews = revRes.data ?: emptyList()
            } else {
                error = res.message ?: "Không tìm thấy thông tin Tour."
            }
        } catch (e: Exception) {
            error = "Lỗi tải chi tiết Tour: ${e.message}"
        } finally {
            loading = false
        }
    }

    val currentDep: TourDepartureDto? = detail?.departures?.find { it.id == selectedDepartureId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(detail?.tourCode ?: "Chi tiết Tour", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        bottomBar = {
            val tour = detail
            if (tour != null) {
                Surface(shadowElevation = 8.dp, color = Color.White) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Giá người lớn", fontSize = 11.sp, color = TmMuted)
                            Text(
                                formatVnd(currentDep?.adultPrice ?: tour.startingAdultPrice),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TmOrange
                            )
                        }
                        Button(
                            enabled = currentDep != null && TourDepartureSelectionPolicy.isDepartureBookableLocally(currentDep),
                            onClick = { currentDep?.let { onBookTour(tour.id, it.id) } },
                            colors = ButtonDefaults.buttonColors(containerColor = TmBlue)
                        ) {
                            Text("Đặt Tour ngay", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        containerColor = TmBg
    ) { padding ->
        if (loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TmBlue)
            }
            return@Scaffold
        }
        val tour = detail
        if (error != null || tour == null) {
            Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                Text(error ?: "Không tìm thấy Tour", color = Color(0xFFDC2626))
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AsyncImage(
                    model = ApiClient.resolveImageUrl(sessionManager, tour.thumbnailUrl),
                    contentDescription = tour.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(210.dp).background(Color(0xFFE2E8F0))
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = {}, label = { Text(tour.tourTypeLabel ?: tour.tourType, fontSize = 11.sp) })
                            if (!tour.categoryName.isNullOrBlank()) {
                                AssistChip(onClick = {}, label = { Text(tour.categoryName, fontSize = 11.sp) })
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(tour.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = TmSlate)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${tour.durationLabel ?: ""} • Khởi hành: ${tour.departureLocation ?: ""} → ${tour.destinationSummary ?: ""}",
                            fontSize = 13.sp, color = TmMuted
                        )
                        if (tour.destinations.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Điểm đến: " + tour.destinations.joinToString(" → ") { it.name },
                                fontSize = 12.sp, color = TmBlueDark, fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (!tour.shortDescription.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(tour.shortDescription, fontSize = 13.sp, color = TmSlate)
                        }
                    }
                }
            }

            // Departures selector + AR Meeting point
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Chọn lịch khởi hành", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TmSlate)
                        Spacer(Modifier.height(10.dp))
                        val visibleDepartures = remember(tour.departures) {
                            tour.departures.filter {
                                val code = TourDepartureSelectionPolicy.evaluateCode(it)
                                code != "ENDED" && code != "BOOKING_DEADLINE_PASSED" && code != "CLOSED" && code != "CANCELLED"
                            }
                        }
                        if (visibleDepartures.isEmpty()) {
                            Text("Hiện chưa có lịch khởi hành mở bán.", color = TmMuted, fontSize = 13.sp)
                        } else {
                            visibleDepartures.forEach { dep ->
                                val isBookable = TourDepartureSelectionPolicy.isDepartureBookableLocally(dep)
                                val (badgeText, badgeOk) = TourDepartureSelectionPolicy.availabilityBadgeText(dep)
                                val isSel = dep.id == selectedDepartureId
                                Surface(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable(enabled = isBookable) {
                                        selectedDepartureId = dep.id
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) Color(0xFFE0F2FE) else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.5.dp, if (isSel) TmBlue else TmBorder)
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("${dep.departureDate} (${dep.departureTime ?: "07:00"})", fontWeight = FontWeight.Bold, color = TmSlate)
                                            Text(
                                                badgeText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (badgeOk) TmGreen else Color(0xFFDC2626)
                                            )
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            "Người lớn: ${formatVnd(dep.adultPrice)} • Trẻ em: ${formatVnd(dep.childPrice)}",
                                            fontSize = 12.sp, color = TmOrange, fontWeight = FontWeight.SemiBold
                                        )
                                        if (!dep.meetingPoint.isNullOrBlank()) {
                                            Spacer(Modifier.height(3.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.LocationOn, null, tint = TmBlue, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Tập trung: ${dep.meetingPoint}", fontSize = 11.5.sp, color = TmMuted)
                                            }
                                        }
                                        if (dep.hasVerifiedMeetingCoordinates()) {
                                            Spacer(Modifier.height(6.dp))
                                            OutlinedButton(
                                                onClick = {
                                                    onOpenArDestination(
                                                        ArDestination(
                                                            destinationType = "TOUR_MEETING_POINT",
                                                            destinationId = dep.id,
                                                            name = "${tour.tourCode}: ${dep.meetingPoint ?: tour.name}",
                                                            subtitle = "Điểm tập trung Tour • ${dep.departureDate}",
                                                            city = tour.departureLocation,
                                                            address = dep.meetingPoint,
                                                            thumbnailPath = tour.thumbnailUrl,
                                                            latitude = dep.meetingLatitude,
                                                            longitude = dep.meetingLongitude,
                                                            isEntrancePin = true,
                                                            coordinateVerified = true,
                                                            category = ArDestinationCategory.TOUR_MEETING_POINT,
                                                            badgeLabel = "Điểm đón Tour"
                                                        )
                                                    )
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Icon(Icons.Default.Explore, null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Dẫn đường AR tới điểm tập trung", fontSize = 11.5.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Stay segments preview
            if (tour.staySegments.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Các chặng lưu trú kết hợp", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TmSlate)
                            Spacer(Modifier.height(8.dp))
                            tour.staySegments.forEach { seg ->
                                Column(Modifier.padding(vertical = 4.dp)) {
                                    Text("• ${seg.title} (${seg.destinationCity} — ${seg.nights} đêm)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(
                                        if (seg.stayIncludedInTourPrice) "Đã bao gồm phòng tiêu chuẩn trong giá Tour"
                                        else "Khách chọn khách sạn/resort đối tác ở bước đặt chỗ",
                                        fontSize = 12.sp,
                                        color = if (seg.stayIncludedInTourPrice) TmGreen else TmBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Day by day itinerary
            if (tour.itineraryDays.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Lịch trình chi tiết theo ngày", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TmSlate)
                            Spacer(Modifier.height(8.dp))
                            tour.itineraryDays.forEach { day ->
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                                        .background(Color(0xFFF8FAFC), RoundedCornerShape(10.dp))
                                        .padding(10.dp)
                                ) {
                                    Text(day.title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = TmBlueDark)
                                    if (!day.attractions.isNullOrBlank()) {
                                        Text("Điểm tham quan: ${day.attractions}", fontSize = 12.sp, color = TmSlate)
                                    }
                                    if (!day.meals.isNullOrBlank()) {
                                        Text("Bữa ăn: ${day.meals}", fontSize = 12.sp, color = TmMuted)
                                    }
                                    if (!day.description.isNullOrBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(day.description, fontSize = 12.sp, color = TmMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Services & Policy
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Dịch vụ & Chính sách hủy", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TmSlate)
                        if (!tour.includedServices.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Bao gồm: ${tour.includedServices}", fontSize = 12.5.sp, color = TmGreen)
                        }
                        if (!tour.excludedServices.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Không bao gồm: ${tour.excludedServices}", fontSize = 12.5.sp, color = TmMuted)
                        }
                        if (!tour.cancellationPolicy.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Chính sách hủy: ${tour.cancellationPolicy}", fontSize = 12.5.sp, color = TmSlate)
                        }
                    }
                }
            }

            // Tour Reviews
            if (reviews.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Đánh giá từ khách đã đi Tour (${reviews.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Spacer(Modifier.height(8.dp))
                            reviews.forEach { r ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(r.authorName ?: "Khách hàng", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        if (!r.comment.isNullOrBlank()) {
                                            Text(r.comment, fontSize = 12.5.sp, color = TmSlate)
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Star, null, tint = TmYellow, modifier = Modifier.size(15.dp))
                                        Text(" ${r.rating}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
