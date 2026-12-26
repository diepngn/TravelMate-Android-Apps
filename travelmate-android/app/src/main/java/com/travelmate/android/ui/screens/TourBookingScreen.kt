package com.travelmate.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.data.model.*
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.formatVnd
import com.travelmate.android.ui.components.home.HomeGuestPolicy
import com.travelmate.android.ui.theme.*
import kotlinx.coroutines.launch
import java.util.UUID

data class SegmentSelectionState(
    val accommodationId: Long? = null,
    val roomId: Long? = null,
    val roomQuantity: Int = 1,
    val extraBedCount: Int = 0
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourBookingScreen(
    tourId: Long,
    initialDepartureId: Long? = null,
    linkedExistingBookingId: Long? = null,
    initialAdults: Int = 2,
    initialChildren: Int = 0,
    initialChildAges: List<Int> = emptyList(),
    api: TravelMateApi,
    onBack: () -> Unit,
    onOpenVnpay: (String) -> Unit,
    onTripOrderCreated: (Long) -> Unit,
    onLaunchTripVnpay: ((paymentUrl: String, txnRef: String, tripOrderId: Long) -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val idempotencyKey = remember(tourId, initialDepartureId) { UUID.randomUUID().toString() }

    var tour by remember { mutableStateOf<TourDetailDto?>(null) }
    var stayOptions by remember { mutableStateOf<TourStayOptionsResponse?>(null) }
    var selectedDepartureId by remember { mutableStateOf(initialDepartureId) }
    val safeInitialChildren = initialChildren.coerceAtLeast(0)
    var adults by remember { mutableStateOf(initialAdults.coerceAtLeast(1)) }
    var children by remember { mutableStateOf(safeInitialChildren) }
    var childAges by remember {
        mutableStateOf(HomeGuestPolicy.normalizedChildAges(safeInitialChildren, initialChildAges))
    }
    var paymentOption by remember { mutableStateOf("FULL_PAYMENT") }
    var voucherCode by remember { mutableStateOf("") }
    var availableVouchers by remember { mutableStateOf<List<TripOrderVoucherOptionDto>>(emptyList()) }
    var showVoucherSheet by remember { mutableStateOf(false) }

    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var customerEmail by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    // Map segmentId -> selected hotel/room/qty
    var segmentSelections by remember { mutableStateOf<Map<Long, SegmentSelectionState>>(emptyMap()) }
    // Track accommodation expanded in UI for viewing room availability even when all rooms are sold out
    var expandedAccBySegment by remember { mutableStateOf<Map<Long, Long>>(emptyMap()) }
    var soldOutRequiredSegmentIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var missingDataRequiredSegmentIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectionVersion by remember { mutableStateOf(0L) }
    var quoteGeneration by remember { mutableStateOf(0L) }
    var acceptedQuoteSignature by remember { mutableStateOf<String?>(null) }
    var quote by remember { mutableStateOf<TripOrderQuoteResponse?>(null) }
    var quoting by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun buildStayRequestList(
        options: TourStayOptionsResponse? = stayOptions,
        selections: Map<Long, SegmentSelectionState> = segmentSelections
    ): List<StaySelectionRequest> {
        val segs = options?.segments ?: return emptyList()
        return TourBookingSelectionPolicy.buildStayRequests(segs, selections, adults + children)
    }

    suspend fun refreshStayOptionsAndQuote(depId: Long?) {
        if (depId == null) return
        val generation = ++quoteGeneration
        acceptedQuoteSignature = null
        quoting = true
        error = null
        try {
            val optRes = api.getTourLinkedAccommodations(tourId, depId)
            if (generation != quoteGeneration) return
            val refreshedOptions = if (optRes.success && optRes.data != null) {
                TourBookingSelectionPolicy.sanitizeStayOptionsResponse(optRes.data)
            } else {
                stayOptions?.let { TourBookingSelectionPolicy.sanitizeStayOptionsResponse(it) }
            }
            if (refreshedOptions != null) {
                stayOptions = refreshedOptions
                val reconcile = TourBookingSelectionPolicy.reconcileSelections(
                    segments = refreshedOptions.segments,
                    currentSelections = segmentSelections,
                    totalGuests = adults + children
                )
                segmentSelections = reconcile.selections
                soldOutRequiredSegmentIds = reconcile.soldOutRequiredSegmentIds
                missingDataRequiredSegmentIds = reconcile.missingDataRequiredSegmentIds

                val expandedNext = mutableMapOf<Long, Long>()
                refreshedOptions.segments.forEach { segWrap ->
                    val segId = segWrap.segment.id
                    val selectedAccId = reconcile.selections[segId]?.accommodationId
                    val prevExpanded = expandedAccBySegment[segId]
                    val targetExpanded = when {
                        selectedAccId != null -> selectedAccId
                        prevExpanded != null && segWrap.accommodations.any { it.accommodationId == prevExpanded } -> prevExpanded
                        segWrap.accommodations.isNotEmpty() -> segWrap.accommodations.first().accommodationId
                        else -> null
                    }
                    if (targetExpanded != null) {
                        expandedNext[segId] = targetExpanded
                    }
                }
                expandedAccBySegment = expandedNext
            }

            if (missingDataRequiredSegmentIds.isNotEmpty()) {
                quote = null
                acceptedQuoteSignature = null
                error = "Dữ liệu giá hoặc tồn kho phòng từ hệ thống chưa đầy đủ. Vui lòng thử tải lại."
                return
            }
            if (soldOutRequiredSegmentIds.isNotEmpty()) {
                quote = null
                acceptedQuoteSignature = null
                error = "Chặng lưu trú bắt buộc hiện đã hết phòng hoặc không đủ sức chứa cho ${adults + children} khách."
                return
            }

            val stays = buildStayRequestList(refreshedOptions, segmentSelections)
            val normalizedAges = emptyList<Int>()
            val reqSignature = TourBookingSelectionPolicy.buildQuoteSignature(
                tourId = tourId,
                departureId = depId,
                adults = adults,
                children = children,
                paymentOption = paymentOption,
                voucherCode = voucherCode,
                stayRequests = stays,
                childrenAges = normalizedAges
            )
            val quoteRes = api.quoteTripOrder(
                TripOrderQuoteRequest(
                    tourId = tourId,
                    departureId = depId,
                    adults = adults,
                    children = children,
                    paymentOption = paymentOption,
                    linkedExistingBookingId = linkedExistingBookingId,
                    staySelections = stays,
                    voucherCode = voucherCode.trim().ifBlank { null },
                    childrenAges = normalizedAges,
                    requireExplicitAges = false
                )
            )
            if (generation != quoteGeneration) return
            val latestSignature = TourBookingSelectionPolicy.buildQuoteSignature(
                tourId = tourId,
                departureId = depId,
                adults = adults,
                children = children,
                paymentOption = paymentOption,
                voucherCode = voucherCode,
                stayRequests = buildStayRequestList(stayOptions, segmentSelections),
                childrenAges = emptyList()
            )
            if (reqSignature != latestSignature) return

            if (quoteRes.success && quoteRes.data != null) {
                quote = quoteRes.data
                acceptedQuoteSignature = reqSignature
            } else {
                quote = null
                acceptedQuoteSignature = null
                error = quoteRes.message ?: "Không lấy được báo giá từ hệ thống"
            }
        } catch (e: Exception) {
            if (generation == quoteGeneration) {
                quote = null
                acceptedQuoteSignature = null
                error = TourDepartureSelectionPolicy.extractApiErrorMessage(e, "Lỗi cập nhật báo giá")
            }
        } finally {
            if (generation == quoteGeneration) {
                quoting = false
            }
        }
    }

    fun refreshVouchers() {
        scope.launch {
            val amt = quote?.totalBeforeDiscount ?: 0.0
            val oType = if (buildStayRequestList().isEmpty()) "TOUR_ONLY" else "COMBO_TOUR_STAY"
            runCatching { api.getAvailableTripOrderVouchers(amt, oType) }.onSuccess { res ->
                if (res.success) {
                    availableVouchers = res.data ?: emptyList()
                    showVoucherSheet = true
                }
            }
        }
    }

    LaunchedEffect(tourId, initialDepartureId) {
        loading = true
        try {
            val res = api.getTourDetail(tourId)
            if (res.success && res.data != null) {
                tour = res.data
                val chosenDep = TourDepartureSelectionPolicy.pickDefaultBookableDepartureId(
                    departures = res.data.departures,
                    preferredDepartureId = initialDepartureId
                )
                selectedDepartureId = chosenDep

                runCatching { api.getMe() }.onSuccess { prof ->
                    if (prof.success && prof.data != null) {
                        if (customerName.isBlank()) customerName = prof.data.fullName ?: ""
                        if (customerPhone.isBlank()) customerPhone = prof.data.phone ?: ""
                        if (customerEmail.isBlank()) customerEmail = prof.data.email ?: ""
                    }
                }
                if (chosenDep != null) {
                    refreshStayOptionsAndQuote(chosenDep)
                } else {
                    error = "Tour hiện không có lịch khởi hành hợp lệ còn mở bán."
                }
            } else {
                error = res.message ?: "Không tải được thông tin Tour"
            }
        } catch (e: Exception) {
            error = "Lỗi khởi tạo đặt Tour: ${e.message}"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(selectedDepartureId, adults, children, childAges, paymentOption, selectionVersion, voucherCode) {
        if (!loading && selectedDepartureId != null) {
            acceptedQuoteSignature = null
            refreshStayOptionsAndQuote(selectedDepartureId)
        }
    }

    if (showVoucherSheet) {
        AlertDialog(
            onDismissRequest = { showVoucherSheet = false },
            title = { Text("Chọn Voucher Tour / Combo", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (availableVouchers.isEmpty()) {
                        Text("Không có voucher phù hợp trong kho hiện tại.", color = TmMuted, fontSize = 13.sp)
                    } else {
                        availableVouchers.forEach { v ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (v.eligible) Color(0xFFF0FDF4) else Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, if (v.code == voucherCode) TmBlue else TmBorder),
                                modifier = Modifier.fillMaxWidth().clickable(enabled = v.eligible) {
                                    voucherCode = v.code
                                    showVoucherSheet = false
                                }
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("${v.code} • ${v.name ?: ""}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(v.targetTypeLabel ?: "", fontSize = 11.sp, color = TmBlueDark)
                                    Text(
                                        if (v.eligible) "Tiết kiệm ước tính: -${formatVnd(v.estimatedDiscount.toDouble())}"
                                        else (v.ineligibleReason ?: "Chưa đủ điều kiện"),
                                        fontSize = 11.5.sp,
                                        color = if (v.eligible) TmGreen else Color(0xFFDC2626),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showVoucherSheet = false }) { Text("Đóng") }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Đặt Tour & Lưu trú",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier.height(56.dp)
            )
        },
        bottomBar = {
            val q = quote
            val currentStayRequests = buildStayRequestList(stayOptions, segmentSelections)
            val currentSig = TourBookingSelectionPolicy.buildQuoteSignature(
                tourId = tourId,
                departureId = selectedDepartureId,
                adults = adults,
                children = children,
                paymentOption = paymentOption,
                voucherCode = voucherCode,
                stayRequests = currentStayRequests,
                childrenAges = emptyList()
            )
            val canConfirm = TourBookingSelectionPolicy.canSubmitTripOrder(
                tour = tour,
                selectedDepartureId = selectedDepartureId,
                stayOptions = stayOptions,
                segmentSelections = segmentSelections,
                adults = adults,
                children = children,
                quote = q,
                acceptedQuoteSignature = acceptedQuoteSignature,
                currentSignature = currentSig,
                quoting = quoting,
                submitting = submitting,
                customerName = customerName,
                customerPhone = customerPhone,
                customerEmail = customerEmail
            )
            if (q != null || soldOutRequiredSegmentIds.isNotEmpty() || missingDataRequiredSegmentIds.isNotEmpty() || quoting) {
                Surface(shadowElevation = 8.dp, color = Color.White) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            when {
                                quoting -> {
                                    Text(
                                        "Đang cập nhật báo giá...",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TmBlue,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (q != null) formatVnd(q.paidAmount) else "Đang tính...",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (q != null) TmOrange.copy(alpha = 0.65f) else TmMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                q == null || acceptedQuoteSignature != currentSig -> {
                                    Text(
                                        "Chưa thể đặt chỗ",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDC2626),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (q != null) formatVnd(q.paidAmount) else "Kiểm tra lại thông tin",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TmMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                else -> {
                                    Text(
                                        if (q.paymentOption == "DEPOSIT_30") "Thanh toán hôm nay (Cọc 30%)" else "Thanh toán hôm nay",
                                        fontSize = 11.sp,
                                        color = TmMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val formattedPaid = formatVnd(q.paidAmount)
                                    Text(
                                        formattedPaid,
                                        fontSize = if (formattedPaid.length >= 13) 15.sp else 17.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = TmOrange,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (q.paymentOption == "DEPOSIT_30" || q.remainingAmount > 0.0) {
                                        Text(
                                            "Tổng: ${formatVnd(q.totalAmount)} • Sau: ${formatVnd(q.remainingAmount)}",
                                            fontSize = 11.sp,
                                            color = TmBlue,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        Button(
                            enabled = canConfirm,
                            onClick = {
                                if (!canConfirm) return@Button
                                scope.launch {
                                    submitting = true
                                    error = null
                                    try {
                                        val depId = selectedDepartureId ?: return@launch
                                        val currentQuote = quote
                                        val passengers = buildList {
                                            repeat(adults) { idx ->
                                                add(PassengerInput(fullName = if (idx == 0) customerName.trim() else "Hành khách người lớn ${idx + 1}", passengerType = "ADULT"))
                                            }
                                            repeat(children) { idx ->
                                                add(PassengerInput(fullName = "Trẻ em ${idx + 1}", passengerType = "CHILD", ageAtService = 7))
                                            }
                                        }
                                        val res = api.createTripOrder(
                                            TripOrderCreateRequest(
                                                tourId = tourId,
                                                departureId = depId,
                                                adults = adults,
                                                children = children,
                                                paymentOption = paymentOption,
                                                customerName = customerName.trim(),
                                                customerPhone = customerPhone.trim(),
                                                customerEmail = customerEmail.trim(),
                                                linkedExistingBookingId = linkedExistingBookingId,
                                                staySelections = buildStayRequestList(stayOptions, segmentSelections),
                                                passengers = passengers,
                                                voucherCode = voucherCode.trim().ifBlank { null },
                                                note = note.trim().ifBlank { null },
                                                idempotencyKey = idempotencyKey,
                                                expectedRemainingSlots = currentQuote?.remainingTourSlots,
                                                expectedAdultPrice = currentQuote?.unitAdultPrice,
                                                expectedChildPrice = currentQuote?.unitChildPrice,
                                                childrenAges = emptyList(),
                                                expectedTotalAmount = currentQuote?.totalAmount,
                                                quoteSignature = currentQuote?.quoteSignature,
                                                requireExplicitAges = false
                                            )
                                        )
                                        if (res.success && res.data != null) {
                                            val payUrl = res.data.vnpayUrl
                                            val txnRef = res.data.vnpTxnRef.orEmpty()
                                            onTripOrderCreated(res.data.id)
                                            if (!payUrl.isNullOrBlank()) {
                                                if (onLaunchTripVnpay != null) {
                                                    onLaunchTripVnpay(payUrl, txnRef, res.data.id)
                                                } else {
                                                    onOpenVnpay(payUrl)
                                                }
                                            }
                                        } else {
                                            val msg = res.message ?: "Đặt Tour thất bại"
                                            runCatching { api.getTourDetail(tourId) }.onSuccess { reloaded ->
                                                if (reloaded.success && reloaded.data != null) tour = reloaded.data
                                            }
                                            refreshStayOptionsAndQuote(depId)
                                            error = msg
                                        }
                                    } catch (e: Exception) {
                                        val msg = TourDepartureSelectionPolicy.extractApiErrorMessage(e, "Lỗi tạo đơn TripOrder")
                                        runCatching { api.getTourDetail(tourId) }.onSuccess { reloaded ->
                                            if (reloaded.success && reloaded.data != null) tour = reloaded.data
                                        }
                                        refreshStayOptionsAndQuote(selectedDepartureId)
                                        error = msg
                                    } finally {
                                        submitting = false
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            if (submitting) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Text(
                                    "Xác nhận & Thanh toán",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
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

        val currentTour = tour
        if (currentTour == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(error ?: "Không tìm thấy Tour", color = Color(0xFFDC2626))
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (error != null) {
                item {
                    Surface(color = Color(0xFFFEF2F2), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(error ?: "", color = Color(0xFF991B1B), fontSize = 12.5.sp, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            // 1. Tour + Departure info + Passenger counts
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(currentTour.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TmSlate)
                        if (linkedExistingBookingId != null) {
                            Surface(color = Color(0xFFECFEFF), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "Đang ghép Tour trong ngày với đơn phòng #$linkedExistingBookingId",
                                    color = TmBlueDark, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                        Text("Lịch khởi hành", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        val bookableDepartures = remember(currentTour.departures) {
                            TourDepartureSelectionPolicy.filterBookableDepartures(currentTour.departures, 1)
                        }
                        if (bookableDepartures.isEmpty()) {
                            Text(
                                "Không còn lịch khởi hành hợp lệ đang mở bán cho Tour này.",
                                color = Color(0xFFDC2626),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            bookableDepartures.forEach { dep ->
                                val active = dep.id == selectedDepartureId
                                val (badgeText, badgeOk) = TourDepartureSelectionPolicy.availabilityBadgeText(dep, adults + children)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) Color(0xFFE0F2FE) else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, if (active) TmBlue else TmBorder),
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        if (selectedDepartureId != dep.id) {
                                            acceptedQuoteSignature = null
                                            selectedDepartureId = dep.id
                                        }
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${dep.departureDate} (${dep.departureTime ?: ""})",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            badgeText,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (badgeOk) TmGreen else Color(0xFFDC2626),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider()
                        val tourAdultMin = currentTourPolicyAdultMin(quote, currentTour)
                        GuestStepperRow(
                            "Người lớn (từ $tourAdultMin tuổi)",
                            adults,
                            decEnabled = adults > 1,
                            onDec = {
                                if (adults > 1) {
                                    acceptedQuoteSignature = null
                                    adults--
                                }
                            },
                            onInc = {
                                acceptedQuoteSignature = null
                                adults++
                            }
                        )
                        GuestStepperRow(
                            "Trẻ em (dưới $tourAdultMin tuổi)",
                            children,
                            decEnabled = children > 0,
                            onDec = {
                                if (children > 0) {
                                    acceptedQuoteSignature = null
                                    children--
                                    childAges = emptyList()
                                }
                            },
                            onInc = {
                                if (children < 20) {
                                    acceptedQuoteSignature = null
                                    children++
                                    childAges = emptyList()
                                }
                            }
                        )
                        val policyNote = (quote?.tourChildPolicy?.policySummary ?: currentTour.childPolicy?.policySummary)?.takeIf { it.isNotBlank() }
                        if (policyNote != null) {
                            Surface(
                                color = Color(0xFFEAF4FF),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    policyNote,
                                    fontSize = 12.sp,
                                    color = Color(0xFF0F3D75),
                                    lineHeight = 17.sp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Stay segments & linked partner rooms
            val segList = stayOptions?.segments ?: emptyList()
            val totalGuests = (adults + children).coerceAtLeast(1)
            if (segList.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("Chọn phòng theo chặng", fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = TmTextPrimary)
                            segList.forEachIndexed { segIdx, segWrap ->
                                key(segWrap.segment.id) {
                                    val seg = segWrap.segment
                                    val sel = segmentSelections[seg.id] ?: SegmentSelectionState()
                                    val segAccommodations = remember(segWrap.accommodations) {
                                        TourBookingSelectionPolicy.deduplicateSegmentAccommodations(segWrap.accommodations)
                                    }
                                    val expandedAccId = TourBookingSelectionPolicy.resolveExpandedAccommodationId(
                                        selectedAccId = sel.accommodationId,
                                        explicitExpandedAccId = expandedAccBySegment[seg.id],
                                        accommodations = segAccommodations
                                    )
                                    val segMissingData = seg.id in missingDataRequiredSegmentIds
                                    val segSoldOut = seg.id in soldOutRequiredSegmentIds
                                    val dateRangeText = TourBookingSelectionPolicy.formatStayDateRange(
                                        seg.resolvedCheckIn,
                                        seg.resolvedCheckOut
                                    )

                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = TourBookingSelectionPolicy.formatConciseSegmentTitle(seg),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = TmNavy,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Surface(color = TmIceBlue, shape = RoundedCornerShape(8.dp)) {
                                                Text(
                                                    text = "${seg.nights} đêm",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = TmNavy,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        if (!dateRangeText.isNullOrBlank()) {
                                            Text(dateRangeText, fontSize = 12.sp, color = TmMuted)
                                        }
                                        if (seg.stayIncludedInTourPrice) {
                                            Surface(color = Color(0xFFDCFCE7), shape = RoundedCornerShape(8.dp)) {
                                                Text(
                                                    "Đã bao gồm chi phí phòng trong giá Tour (không tính thêm)",
                                                    color = TmSuccess,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        if (segMissingData) {
                                            Text("Dữ liệu giá hoặc tồn kho phòng chưa đầy đủ cho chặng này.", fontSize = 12.sp, color = TmError, fontWeight = FontWeight.SemiBold)
                                        } else if (segSoldOut) {
                                            Text("Tất cả cơ sở lưu trú ở chặng này đã hết phòng hoặc không đủ sức chứa cho $totalGuests khách.", fontSize = 12.sp, color = TmError, fontWeight = FontWeight.SemiBold)
                                        }
                                        if (segAccommodations.isEmpty()) {
                                            Text("Chưa có cơ sở lưu trú liên kết khả dụng cho chặng này.", fontSize = 12.sp, color = TmError)
                                        } else {
                                            segAccommodations.forEach { acc ->
                                                key(acc.accommodationId) {
                                                    val isAccSel = sel.accommodationId == acc.accommodationId
                                                    val isAccExpanded = expandedAccId == acc.accommodationId
                                                    val hasBookableRoom = TourBookingSelectionPolicy.accommodationHasBookableRoom(
                                                        acc = acc,
                                                        totalGuests = totalGuests,
                                                        stayIncludedInTourPrice = seg.stayIncludedInTourPrice
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = when {
                                                            isAccSel -> TmIceBlue
                                                            !hasBookableRoom -> Color(0xFFFEF2F2)
                                                            else -> TmPageBg
                                                        },
                                                        border = BorderStroke(
                                                            1.dp,
                                                            when {
                                                                isAccSel -> TmHeroBlue
                                                                !hasBookableRoom -> Color(0xFFFECACA)
                                                                else -> TmBorder
                                                            }
                                                        ),
                                                        modifier = Modifier.fillMaxWidth().clickable {
                                                            val nextExpanded = expandedAccBySegment.toMutableMap()
                                                            nextExpanded[seg.id] = acc.accommodationId
                                                            expandedAccBySegment = nextExpanded

                                                            if (hasBookableRoom) {
                                                                val picked = TourBookingSelectionPolicy.pickPreferredRoom(
                                                                    acc = acc,
                                                                    totalGuests = totalGuests,
                                                                    stayIncludedInTourPrice = seg.stayIncludedInTourPrice
                                                                )
                                                                if (picked != null) {
                                                                    val (room, eval) = picked
                                                                    val nextQty = if (isAccSel) {
                                                                        sel.roomQuantity.coerceIn(eval.minRoomsNeeded, eval.availableRooms)
                                                                    } else {
                                                                        eval.minRoomsNeeded
                                                                    }
                                                                    val mutable = segmentSelections.toMutableMap()
                                                                    mutable[seg.id] = SegmentSelectionState(
                                                                        accommodationId = acc.accommodationId,
                                                                        roomId = room.roomId,
                                                                        roomQuantity = nextQty
                                                                    )
                                                                    segmentSelections = mutable
                                                                    acceptedQuoteSignature = null
                                                                    selectionVersion++
                                                                }
                                                            }
                                                        }
                                                    ) {
                                                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            Row(
                                                                Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Text(
                                                                    acc.accommodationName,
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontSize = 13.5.sp,
                                                                    color = if (hasBookableRoom) TmTextPrimary else TmMuted,
                                                                    modifier = Modifier.weight(1f)
                                                                )
                                                                if (!acc.active) {
                                                                    Text("Ngừng phục vụ", fontSize = 11.5.sp, color = TmError, fontWeight = FontWeight.Bold)
                                                                } else if (!hasBookableRoom) {
                                                                    Text("Hết phòng", fontSize = 11.5.sp, color = TmError, fontWeight = FontWeight.Bold)
                                                                } else if (acc.comboDiscountPercent > 0.0 && !seg.stayIncludedInTourPrice) {
                                                                    Text("-${acc.comboDiscountPercent.toInt()}% Combo", fontSize = 11.5.sp, color = TmPrice, fontWeight = FontWeight.Bold)
                                                                }
                                                            }
                                                            if (isAccExpanded) {
                                                                if (acc.availableRooms.isEmpty()) {
                                                                    Text("Không có loại phòng mở bán trong khoảng ngày này", fontSize = 12.sp, color = TmError)
                                                                } else {
                                                                    acc.availableRooms.forEach { rm ->
                                                                        key(rm.roomId) {
                                                                            val eval = TourBookingSelectionPolicy.evaluateRoom(
                                                                                room = rm,
                                                                                totalGuests = totalGuests,
                                                                                stayIncludedInTourPrice = seg.stayIncludedInTourPrice
                                                                            )
                                                                            val isRoomSel = isAccSel && sel.roomId == rm.roomId && eval.canSelect
                                                                            val stockStatusLabel = when (eval.status) {
                                                                                RoomSelectabilityStatus.AVAILABLE -> "Còn ${eval.availableRooms} phòng"
                                                                                RoomSelectabilityStatus.SOLD_OUT -> "Hết phòng"
                                                                                RoomSelectabilityStatus.NOT_SELLING -> "Ngừng mở bán"
                                                                                RoomSelectabilityStatus.MISSING_DATA -> eval.reason ?: "Thiếu giá/tồn kho"
                                                                                RoomSelectabilityStatus.INSUFFICIENT_CAPACITY -> eval.reason ?: "Không đủ sức chứa"
                                                                            }
                                                                            Surface(
                                                                                shape = RoundedCornerShape(10.dp),
                                                                                color = when {
                                                                                    isRoomSel -> Color.White
                                                                                    !eval.canSelect -> Color(0xFFF8FAFC)
                                                                                    else -> Color.White.copy(alpha = 0.72f)
                                                                                },
                                                                                border = BorderStroke(
                                                                                    1.dp,
                                                                                    if (isRoomSel) TmHeroBlue else TmBorder
                                                                                ),
                                                                                modifier = Modifier.fillMaxWidth().clickable(enabled = eval.canSelect) {
                                                                                    val nextQty = if (isRoomSel) {
                                                                                        sel.roomQuantity.coerceIn(eval.minRoomsNeeded, eval.availableRooms)
                                                                                    } else {
                                                                                        eval.minRoomsNeeded
                                                                                    }
                                                                                    val mutable = segmentSelections.toMutableMap()
                                                                                    mutable[seg.id] = SegmentSelectionState(
                                                                                        accommodationId = acc.accommodationId,
                                                                                        roomId = rm.roomId,
                                                                                        roomQuantity = nextQty
                                                                                    )
                                                                                    segmentSelections = mutable
                                                                                    acceptedQuoteSignature = null
                                                                                    selectionVersion++
                                                                                }
                                                                            ) {
                                                                                Column(
                                                                                    modifier = Modifier.padding(10.dp),
                                                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                                                ) {
                                                                                    Text(
                                                                                        text = rm.roomName,
                                                                                        fontWeight = FontWeight.SemiBold,
                                                                                        fontSize = 13.sp,
                                                                                        color = if (eval.canSelect) TmTextPrimary else TmMuted,
                                                                                        maxLines = 2
                                                                                    )
                                                                                    Row(
                                                                                        modifier = Modifier.fillMaxWidth(),
                                                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                                                        verticalAlignment = Alignment.CenterVertically
                                                                                    ) {
                                                                                        Text(
                                                                                            text = "Tối đa ${rm.resolvedCapacity()} khách",
                                                                                            fontSize = 11.5.sp,
                                                                                            color = TmMuted
                                                                                        )
                                                                                        Text(
                                                                                            text = stockStatusLabel,
                                                                                            fontSize = 11.5.sp,
                                                                                            color = if (eval.canSelect) TmSuccess else TmError,
                                                                                            fontWeight = FontWeight.SemiBold
                                                                                        )
                                                                                    }
                                                                                    if (!rm.hasCompletePricingAndInventory()) {
                                                                                        Text(
                                                                                            text = "Thiếu giá",
                                                                                            fontSize = 12.sp,
                                                                                            fontWeight = FontWeight.Bold,
                                                                                            color = TmError
                                                                                        )
                                                                                    } else if (seg.stayIncludedInTourPrice) {
                                                                                        Row(
                                                                                            modifier = Modifier.fillMaxWidth(),
                                                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                                                            verticalAlignment = Alignment.CenterVertically
                                                                                        ) {
                                                                                            Text(
                                                                                                text = TourBookingSelectionPolicy.formatPricePerNight(rm.resolvedEffectiveNightlyPrice()),
                                                                                                fontSize = 11.5.sp,
                                                                                                color = TmMuted,
                                                                                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                                                                maxLines = 1,
                                                                                                overflow = TextOverflow.Ellipsis
                                                                                            )
                                                                                            Text(
                                                                                                text = "+0\u00A0đ (Gồm trong Tour)",
                                                                                                fontSize = 12.sp,
                                                                                                fontWeight = FontWeight.Bold,
                                                                                                color = TmSuccess,
                                                                                                maxLines = 1,
                                                                                                softWrap = false
                                                                                            )
                                                                                        }
                                                                                    } else {
                                                                                        Text(
                                                                                            text = TourBookingSelectionPolicy.formatPricePerNight(rm.resolvedEffectiveNightlyPrice()),
                                                                                            fontSize = 13.5.sp,
                                                                                            fontWeight = FontWeight.Bold,
                                                                                            color = if (eval.canSelect) TmPrice else TmMuted
                                                                                        )
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                    val selectedRoom = acc.availableRooms.firstOrNull { it.roomId == sel.roomId }
                                                                    val selectedEval = selectedRoom?.let {
                                                                        TourBookingSelectionPolicy.evaluateRoom(it, totalGuests, seg.stayIncludedInTourPrice)
                                                                    }
                                                                    if (isAccSel && selectedEval?.canSelect == true) {
                                                                        val minRooms = selectedEval.minRoomsNeeded
                                                                        val maxRooms = selectedEval.availableRooms
                                                                        GuestStepperRow(
                                                                            label = "Số phòng chặng này (tối đa $maxRooms)",
                                                                            value = sel.roomQuantity,
                                                                            decEnabled = sel.roomQuantity > minRooms,
                                                                            incEnabled = sel.roomQuantity < maxRooms,
                                                                            onDec = {
                                                                                if (sel.roomQuantity > minRooms) {
                                                                                    val mutable = segmentSelections.toMutableMap()
                                                                                    mutable[seg.id] = sel.copy(roomQuantity = sel.roomQuantity - 1)
                                                                                    segmentSelections = mutable
                                                                                    acceptedQuoteSignature = null
                                                                                    selectionVersion++
                                                                                }
                                                                            },
                                                                            onInc = {
                                                                                if (sel.roomQuantity < maxRooms) {
                                                                                    val mutable = segmentSelections.toMutableMap()
                                                                                    mutable[seg.id] = sel.copy(roomQuantity = sel.roomQuantity + 1)
                                                                                    segmentSelections = mutable
                                                                                    acceptedQuoteSignature = null
                                                                                    selectionVersion++
                                                                                }
                                                                            }
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (segIdx < segList.lastIndex) {
                                            HorizontalDivider(color = TmBorder)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Contact + Payment Option + Voucher + Live Quote Summary
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Thông tin liên hệ & Thanh toán", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TmSlate)
                        OutlinedTextField(value = customerName, onValueChange = { customerName = it }, label = { Text("Họ tên người đặt *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = customerPhone, onValueChange = { customerPhone = it }, label = { Text("Số điện thoại *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = customerEmail, onValueChange = { customerEmail = it }, label = { Text("Email nhận xác nhận *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Ghi chú đặc biệt (tuỳ chọn)") }, modifier = Modifier.fillMaxWidth())

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = paymentOption == "FULL_PAYMENT",
                                onClick = {
                                    if (paymentOption != "FULL_PAYMENT") {
                                        acceptedQuoteSignature = null
                                        paymentOption = "FULL_PAYMENT"
                                    }
                                },
                                label = { Text("Thanh toán 100%") },
                                leadingIcon = if (paymentOption == "FULL_PAYMENT") {{ Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(16.dp)) }} else null
                            )
                            FilterChip(
                                selected = paymentOption == "DEPOSIT_30",
                                onClick = {
                                    if (paymentOption != "DEPOSIT_30") {
                                        acceptedQuoteSignature = null
                                        paymentOption = "DEPOSIT_30"
                                    }
                                },
                                label = { Text("Cọc trước 30%") },
                                leadingIcon = if (paymentOption == "DEPOSIT_30") {{ Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(16.dp)) }} else null
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = voucherCode,
                                onValueChange = {
                                    acceptedQuoteSignature = null
                                    voucherCode = it.uppercase()
                                },
                                label = { Text("Mã voucher") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedButton(onClick = { refreshVouchers() }) {
                                Text("Chọn mã")
                            }
                        }

                        quote?.let { q ->
                            HorizontalDivider()
                            if (quoting) {
                                Text("Đang tính lại báo giá mới...", fontSize = 11.5.sp, color = TmBlue, fontWeight = FontWeight.SemiBold)
                            }
                            QuoteLine(
                                "Vé Tour (${q.effectiveAdults} NL, ${q.effectiveChildren + q.effectiveInfants} TE)",
                                formatVnd(q.tourSubtotal)
                            )
                            q.staySegments.forEach { segQuote ->
                                val segmentLabel = "${segQuote.accommodationName ?: "Lưu trú"} · ${segQuote.roomName ?: ""} (${segQuote.roomQuantity}p × ${segQuote.nights}đ)"
                                val stayValueText = if (segQuote.stayIncludedInTourPrice) {
                                    "0 đ (Gồm Tour)"
                                } else {
                                    formatVnd(segQuote.staySubtotal)
                                }
                                QuoteLine(
                                    label = segmentLabel,
                                    value = stayValueText
                                )
                            }
                            QuoteLine("Tổng lưu trú (${q.staySegments.size} chặng)", formatVnd(q.accommodationSubtotal))
                            if (q.discountAmount > 0.0) {
                                QuoteLine("Giảm voucher (${q.voucherCode ?: ""})", "-${formatVnd(q.discountAmount)}", Color(0xFF16A34A))
                            }
                            QuoteLine("Tổng giá trị TripOrder", formatVnd(q.totalAmount), TmSlate, bold = true)
                            QuoteLine(
                                if (q.paymentOption == "DEPOSIT_30") "Thanh toán hôm nay (Cọc 30%)" else "Thanh toán hôm nay (100%)",
                                formatVnd(q.paidAmount),
                                TmOrange,
                                bold = true
                            )
                            if (q.remainingAmount > 0.0) {
                                QuoteLine("Còn lại thanh toán sau", formatVnd(q.remainingAmount), TmBlue)
                            }
                            if (!q.availabilityMessage.isNullOrBlank()) {
                                Text(
                                    q.availabilityMessage,
                                    fontSize = 12.sp,
                                    color = if (q.bookable) TmGreen else Color(0xFFDC2626),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestStepperRow(
    label: String,
    value: Int,
    decEnabled: Boolean = true,
    incEnabled: Boolean = true,
    onDec: () -> Unit,
    onInc: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.5.sp, color = TmSlate, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDec, enabled = decEnabled, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Remove, null)
            }
            Text("$value", fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 10.dp))
            IconButton(onClick = onInc, enabled = incEnabled, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Add, null)
            }
        }
    }
}

@Composable
private fun QuoteLine(label: String, value: String, valueColor: Color = TmSlate, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = TmMuted,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontSize = if (bold) 15.sp else 13.sp,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = valueColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun currentTourPolicyAdultMin(quote: TripOrderQuoteResponse?, tour: TourDetailDto?): Int {
    val qMin = quote?.tourChildPolicy?.adultMinAge ?: 0
    if (qMin > 0) return qMin
    val tMin = tour?.childPolicy?.adultMinAge ?: 0
    return if (tMin > 0) tMin else 16
}
