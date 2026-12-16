package com.travelmate.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.TourDepartureDto
import com.travelmate.android.data.model.TourDepartureSelectionPolicy
import com.travelmate.android.data.model.TourDetailDto
import com.travelmate.android.data.model.TourItineraryDayDto
import com.travelmate.android.data.model.TourReviewDto
import com.travelmate.android.data.model.TourStaySegmentDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.tour.TourBookingBottomBar
import com.travelmate.android.ui.components.tour.TourCategoryRow
import com.travelmate.android.ui.components.tour.TourDepartureCard
import com.travelmate.android.ui.components.tour.TourDetailHeroGallery
import com.travelmate.android.ui.components.tour.TourDetailPolicy
import com.travelmate.android.ui.components.tour.TourDetailTopBar
import com.travelmate.android.ui.components.tour.TourItineraryTimeline
import com.travelmate.android.ui.components.tour.TourOverviewSection
import com.travelmate.android.ui.components.tour.TourReviewsSection
import com.travelmate.android.ui.components.tour.TourServicePolicyAccordion
import com.travelmate.android.ui.components.tour.TourStaySegmentCard
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TravelMateTheme
import com.travelmate.arnav.domain.model.ArDestination
import com.travelmate.arnav.domain.model.ArDestinationCategory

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
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(tourId, reloadTrigger) {
        loading = true
        errorMsg = null
        runCatching { api.getTourDetail(tourId) }
            .onSuccess { res ->
                val data = res.data
                if (res.success && data != null) {
                    detail = data
                    val currentStillExists = selectedDepartureId != null &&
                        data.departures.any {
                            it.id == selectedDepartureId &&
                                TourDepartureSelectionPolicy.isDepartureBookableLocally(it)
                        }
                    if (!currentStillExists) {
                        selectedDepartureId = TourDepartureSelectionPolicy.pickDefaultBookableDepartureId(
                            data.departures
                        )
                    }
                } else {
                    errorMsg = res.message ?: "Không tải được thông tin Tour"
                }
            }
            .onFailure { ex ->
                errorMsg = ApiClient.extractErrorMessage(ex, "Không tải được thông tin Tour")
            }

        runCatching { api.getTourReviews(tourId) }
            .onSuccess { res ->
                if (res.success && res.data != null) {
                    reviews = res.data
                }
            }
        loading = false
    }

    val currentTour = detail
    if (loading && currentTour == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TmPageBg)
        ) {
            TourDetailTopBar(onBack = onBack)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = TmHeroBlue)
            }
        }
        return
    }

    if (currentTour == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TmPageBg)
        ) {
            TourDetailTopBar(onBack = onBack)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = errorMsg ?: "Không tìm thấy thông tin Tour",
                        fontSize = 14.sp,
                        color = TmError
                    )
                    Button(
                        onClick = { reloadTrigger++ },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TmHeroBlue),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Thử lại", fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                }
            }
        }
        return
    }

    TourDetailContent(
        tour = currentTour,
        reviews = reviews,
        selectedDepartureId = selectedDepartureId,
        sessionManager = sessionManager,
        onBack = onBack,
        onSelectDeparture = { selectedDepartureId = it },
        onBookTour = { dep -> onBookTour(currentTour.id, dep.id) },
        onOpenMeetingPointAr = { dep ->
            onOpenArDestination(
                ArDestination(
                    destinationType = "TOUR_MEETING_POINT",
                    destinationId = dep.id,
                    name = "${currentTour.tourCode}: ${dep.meetingPoint ?: currentTour.name}",
                    subtitle = dep.departureDate,
                    city = currentTour.departureLocation ?: currentTour.primaryDestinationName,
                    address = dep.meetingPoint,
                    thumbnailPath = currentTour.thumbnailUrl
                        ?: TourDetailPolicy.resolveTourGalleryPaths(currentTour).firstOrNull(),
                    latitude = dep.meetingLatitude,
                    longitude = dep.meetingLongitude,
                    isEntrancePin = true,
                    coordinateVerified = true,
                    category = ArDestinationCategory.TOUR_MEETING_POINT,
                    badgeLabel = "Điểm đón Tour"
                )
            )
        }
    )
}

@Composable
internal fun TourDetailContent(
    tour: TourDetailDto,
    reviews: List<TourReviewDto>,
    selectedDepartureId: Long?,
    sessionManager: SessionManager?,
    onBack: () -> Unit,
    onSelectDeparture: (Long) -> Unit,
    onBookTour: (TourDepartureDto) -> Unit,
    onOpenMeetingPointAr: (TourDepartureDto) -> Unit,
    modifier: Modifier = Modifier
) {
    val galleryPaths = remember(tour) { TourDetailPolicy.resolveTourGalleryPaths(tour) }
    val badges = remember(tour) { TourDetailPolicy.resolveDetailBadges(tour) }
    val selectedDep = remember(tour.departures, selectedDepartureId) {
        tour.departures.find { it.id == selectedDepartureId }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TmPageBg)
    ) {
        TourDetailTopBar(onBack = onBack)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "hero") {
                TourDetailHeroGallery(
                    imagePaths = galleryPaths,
                    tourName = tour.name,
                    sessionManager = sessionManager
                )
            }

            if (badges.isNotEmpty()) {
                item(key = "badges") {
                    TourCategoryRow(badges = badges)
                }
            }

            item(key = "overview") {
                TourOverviewSection(tour = tour)
            }

            item(key = "departures_header") {
                Text(
                    text = "Chọn lịch khởi hành",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmTextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            if (tour.departures.isEmpty()) {
                item(key = "departures_empty") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = androidx.compose.foundation.BorderStroke(1.dp, TmBorder)
                    ) {
                        Text(
                            text = "Hiện chưa có lịch khởi hành mở bán cho Tour này.",
                            fontSize = 14.sp,
                            color = TmMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(
                    items = tour.departures,
                    key = { dep -> "dep_${dep.id}" }
                ) { dep ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        TourDepartureCard(
                            dep = dep,
                            selected = dep.id == selectedDepartureId,
                            onSelect = { onSelectDeparture(dep.id) },
                            onOpenMeetingPointAr = onOpenMeetingPointAr
                        )
                    }
                }
            }

            if (tour.staySegments.isNotEmpty()) {
                item(key = "stays") {
                    TourStaySegmentCard(
                        segments = tour.staySegments,
                        sessionManager = sessionManager
                    )
                }
            }

            if (tour.itineraryDays.isNotEmpty()) {
                item(key = "itinerary") {
                    TourItineraryTimeline(itineraryDays = tour.itineraryDays)
                }
            }

            item(key = "services_policy") {
                TourServicePolicyAccordion(tour = tour)
            }

            item(key = "reviews") {
                TourReviewsSection(reviews = reviews)
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(4.dp))
            }
        }

        TourBookingBottomBar(
            tour = tour,
            selectedDeparture = selectedDep,
            onBookTour = onBookTour
        )
    }
}

private fun sampleTourPreviewDto(): TourDetailDto = TourDetailDto(
    id = 3L,
    tourCode = "TOUR-DLNT-4N3D",
    name = "Hành Trình Hoa & Biển: Đà Lạt – Nha Trang 4 Ngày 3 Đêm",
    tourType = "MULTI_DAY_STAY",
    tourTypeLabel = "Tour nhiều ngày có lưu trú",
    categoryCode = "MULTI_STOP_JOURNEY",
    categoryName = "Liên tuyến & Nghỉ dưỡng",
    departureLocation = "TP. Hồ Chí Minh",
    destinationSummary = "Đà Lạt - Nha Trang",
    durationLabel = "4 ngày 3 đêm",
    days = 4,
    nights = 3,
    requiresAccommodation = true,
    shortDescription = "Tour liên tuyến 2 điểm đến nổi bật: 2 đêm nghỉ tại Đà Lạt mát lành và 1 đêm nghỉ dưỡng resort/khách sạn ven biển Nha Trang.",
    description = "Thiết kế theo mô hình nhiều chặng lưu trú: Ngày 1-3 lưu trú Đà Lạt (2 đêm), Ngày 3-4 di chuyển qua đèo Khánh Lê lưu trú tại Nha Trang (1 đêm).",
    transportMode = "Xe du lịch Universe 29 chỗ suốt tuyến",
    includedServices = "Xe du lịch máy lạnh suốt tuyến; Hướng dẫn viên chuyên nghiệp; Vé tham quan theo lịch trình; 04 bữa ăn chính.",
    excludedServices = "Chi phí phòng tại chặng Đà Lạt & chặng Nha Trang theo hạng phòng khách chọn; Dịch vụ lặn biển.",
    cancellationPolicy = "Miễn phí hủy trước 5 ngày (120 giờ); hủy trước 48-120 giờ tính 30% phí.",
    freeCancelHoursBefore = 120,
    startingAdultPrice = 3290000.0,
    rating = 4.9,
    reviewCount = 8,
    staySegments = listOf(
        TourStaySegmentDto(
            id = 2L,
            segmentOrder = 1,
            title = "Chặng 1: 2 đêm nghỉ tại Đà Lạt",
            destinationCity = "Đà Lạt",
            destinationSlug = "da-lat",
            nights = 2,
            stayIncludedInTourPrice = false,
            note = "Check-in ngày 1, check-out sáng ngày 3 để di chuyển Nha Trang"
        ),
        TourStaySegmentDto(
            id = 3L,
            segmentOrder = 2,
            title = "Chặng 2: 1 đêm nghỉ tại Nha Trang",
            destinationCity = "Nha Trang",
            destinationSlug = "nha-trang",
            nights = 1,
            stayIncludedInTourPrice = false,
            note = "Check-in ngày 3 tại Nha Trang, check-out ngày 4"
        )
    ),
    itineraryDays = listOf(
        TourItineraryDayDto(
            id = 5L,
            dayNumber = 1,
            title = "Ngày 1: TP.HCM - Đà Lạt - Check-in Chặng 1",
            attractions = "Thác Datanla, Quảng trường Lâm Viên",
            meals = "Trưa, Tối",
            stayCity = "Đà Lạt",
            description = "Khởi hành đến Đà Lạt, nhận phòng chặng 1 tại Đà Lạt và tham quan thành phố về đêm."
        ),
        TourItineraryDayDto(
            id = 6L,
            dayNumber = 2,
            title = "Ngày 2: Khám Phá Đà Lạt - Làng Hoa & Cao Nguyên",
            attractions = "Đỉnh Langbiang, Vườn hoa Thành Phố, Crazy House",
            meals = "Sáng, Trưa",
            stayCity = "Đà Lạt",
            description = "Tham quan trọn ngày tại Đà Lạt, tiếp tục nghỉ đêm thứ 2 tại Đà Lạt."
        ),
        TourItineraryDayDto(
            id = 7L,
            dayNumber = 3,
            title = "Ngày 3: Trả Phòng Đà Lạt - Đèo Khánh Lê - Nha Trang",
            attractions = "Đèo Khánh Lê, Tháp Bà Ponagar, Bãi biển Trần Phú",
            meals = "Sáng, Trưa, Tối",
            stayCity = "Nha Trang",
            description = "Sáng check-out khách sạn Đà Lạt, di chuyển xuống phố biển Nha Trang."
        ),
        TourItineraryDayDto(
            id = 8L,
            dayNumber = 4,
            title = "Ngày 4: Du Ngoạn Vịnh Nha Trang - Kết Thúc",
            attractions = "Hòn Mun / Vịnh Nha Trang, Chợ Đầm",
            meals = "Sáng, Trưa",
            description = "Tham quan vịnh biển Nha Trang, trả phòng trước 12:00 và kết thúc hành trình."
        )
    ),
    departures = listOf(
        TourDepartureDto(
            id = 7L,
            departureCode = "DEP-DLNT-20261214",
            departureDate = "2026-12-14",
            departureTime = "05:30",
            meetingPoint = "Nhà Văn Hóa Thanh Niên, Quận 1, TP.HCM",
            adultPrice = 3290000.0,
            childPrice = 2190000.0,
            remainingSlots = 20,
            status = "OPEN",
            bookable = true,
            availabilityCode = "BOOKABLE",
            availabilityMessage = "Còn 20 suất"
        ),
        TourDepartureDto(
            id = 8L,
            departureCode = "DEP-DLNT-20261222",
            departureDate = "2026-12-22",
            departureTime = "05:30",
            meetingPoint = "Nhà Văn Hóa Thanh Niên, Quận 1, TP.HCM",
            adultPrice = 3550000.0,
            childPrice = 2350000.0,
            remainingSlots = 20,
            status = "OPEN",
            bookable = true,
            availabilityCode = "BOOKABLE",
            availabilityMessage = "Còn 20 suất"
        )
    )
)

@Preview(name = "320dp Compact", widthDp = 320, showBackground = true)
@Preview(name = "360dp Standard", widthDp = 360, showBackground = true)
@Preview(name = "393dp Pixel/Modern", widthDp = 393, showBackground = true)
@Preview(name = "412dp Large", widthDp = 412, showBackground = true)
@Preview(name = "320dp FontScale 1.4", widthDp = 320, fontScale = 1.4f, showBackground = true)
@Composable
private fun TourDetailContentResponsivePreview() {
    TravelMateTheme {
        TourDetailContent(
            tour = sampleTourPreviewDto(),
            reviews = emptyList(),
            selectedDepartureId = 7L,
            sessionManager = null,
            onBack = {},
            onSelectDeparture = {},
            onBookTour = {},
            onOpenMeetingPointAr = {}
        )
    }
}
