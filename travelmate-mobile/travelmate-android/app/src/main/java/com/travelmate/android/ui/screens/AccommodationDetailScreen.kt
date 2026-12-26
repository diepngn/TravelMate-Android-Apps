package com.travelmate.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.AccommodationDetail
import com.travelmate.android.data.model.AccommodationSummary
import com.travelmate.android.data.model.RoomDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.WorkspaceModal
import com.travelmate.android.ui.components.formatRating5
import com.travelmate.android.ui.components.formatVnd
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmGreen
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmOrange
import com.travelmate.android.ui.theme.TmYellow
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccommodationDetailScreen(
    accommodationId: Long,
    api: TravelMateApi,
    sessionManager: SessionManager,
    onBack: () -> Unit,
    onBookRoom: (RoomDto, String, String, String, String) -> Unit,
    onAccommodationLoaded: (AccommodationSummary) -> Unit = {},
    onOpenTourDetail: (Long) -> Unit = {},
    initialCheckIn: String = LocalDate.now().plusDays(1).toString(),
    initialCheckOut: String = LocalDate.now().plusDays(2).toString()
) {
    var detail by remember { mutableStateOf<AccommodationDetail?>(null) }
    var checkIn by remember { mutableStateOf(initialCheckIn) }
    var checkOut by remember { mutableStateOf(initialCheckOut) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var roomModal by remember { mutableStateOf<RoomDto?>(null) }
    var roomModalPhotoIdx by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                val res = api.getAccommodationDetail(accommodationId, checkIn.trim(), checkOut.trim())
                if (res.success) {
                    detail = res.data
                    res.data?.accommodation?.let(onAccommodationLoaded)
                } else {
                    error = res.message
                }
            } catch (e: Exception) {
                error = "Không tải được chi tiết: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(accommodationId) { load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(detail?.accommodation?.name ?: "Chi tiết lưu trú", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                }
            )
        }
    ) { padding ->
        if (loading) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TmBlue)
            }
            return@Scaffold
        }

        val current = detail
        if (current == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                Text(error ?: "Không tìm thấy nơi lưu trú", color = MaterialTheme.colorScheme.error)
            }
            return@Scaffold
        }

        val acc = current.accommodation
        val gallery = current.galleryImages.ifEmpty {
            listOfNotNull(acc.thumbnailUrl).map { com.travelmate.android.data.model.GalleryImageDto(it, acc.name) }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC)).padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 5-Photo Gallery Strip
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(gallery) { img ->
                        AsyncImage(
                            model = ApiClient.resolveImageUrl(sessionManager, img.src),
                            contentDescription = img.alt,
                            modifier = Modifier
                                .width(280.dp)
                                .height(190.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }

            // Accommodation Info Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(color = Color(0xFFEFF6FF), shape = RoundedCornerShape(50)) {
                                Text(
                                    acc.propertyType ?: "HOTEL",
                                    color = TmBlue,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            acc.rating?.takeIf { it > 0.0 }?.let { r ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, null, tint = TmYellow, modifier = Modifier.size(16.dp))
                                    Text(" ${formatRating5(r)}/5.0", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    if ((acc.reviewCount ?: 0) > 0) {
                                        Text(" (${acc.reviewCount})", color = TmMuted, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(acc.name, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            Icon(Icons.Default.LocationOn, null, tint = TmMuted, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${acc.address ?: ""}, ${acc.city ?: ""}", color = TmMuted, fontSize = 13.sp)
                        }
                        acc.description?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(it, fontSize = 13.sp, color = Color(0xFF475569))
                        }
                    }
                }
            }

            // Date Availability Check Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Kiểm tra phòng trống theo ngày", fontWeight = FontWeight.Bold, color = TmBlue)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = checkIn,
                                onValueChange = { checkIn = it },
                                label = { Text("Nhận phòng") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = checkOut,
                                onValueChange = { checkOut = it },
                                label = { Text("Trả phòng") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                        Button(
                            onClick = { load() },
                            colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Cập nhật tình trạng phòng") }
                    }
                }
            }

            // Rooms Header
            item {
                Text(
                    "Danh sách phòng (${current.rooms.size})",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Rooms list
            items(current.rooms) { room ->
                val avail = room.availableInRange ?: room.availableQuantity ?: 0
                val isFull = avail <= 0
                val cover = room.images.firstOrNull()?.imageUrl ?: room.imageUrl
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Box(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                            AsyncImage(
                                model = ApiClient.resolveImageUrl(sessionManager, cover),
                                contentDescription = room.roomName,
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                                    .clickable {
                                        roomModal = room
                                        roomModalPhotoIdx = 0
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Xem ảnh chi tiết", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(room.roomName, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            Surface(
                                color = if (isFull) Color(0xFFFEE2E2) else Color(0xFFDCFCE7),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    if (isFull) "Hết phòng" else "Còn $avail phòng",
                                    color = if (isFull) Color(0xFFB91C1C) else TmGreen,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text("Tối đa ${room.capacity ?: 2} khách · ${room.bedType ?: ""}", color = TmMuted, fontSize = 12.sp)

                        room.childPolicy?.policySummary?.takeIf { it.isNotBlank() }?.let { summary ->
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                color = if (room.childPolicy.policyNeedsSetup) Color(0xFFFFFBEB) else Color(0xFFEAF4FF),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = summary,
                                    color = if (room.childPolicy.policyNeedsSetup) Color(0xFFB45309) else Color(0xFF0F3D75),
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (room.amenities.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                room.amenities.take(5).forEach { a ->
                                    AssistChip(onClick = {}, label = { Text("${a.icon ?: ""} ${a.name}", fontSize = 11.sp) })
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${formatVnd(room.pricePerNight)} / đêm",
                                color = TmOrange,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                            Button(
                                onClick = { onBookRoom(room, acc.name, acc.propertyType ?: "HOTEL", checkIn, checkOut) },
                                enabled = room.availableForBooking && !isFull,
                                colors = ButtonDefaults.buttonColors(containerColor = TmBlue)
                            ) {
                                Text("Đặt ngay", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Reviews
            item {
                var recommendedTours by remember {
                    mutableStateOf<List<com.travelmate.android.data.model.RecommendedTourSuggestionDto>>(emptyList())
                }
                LaunchedEffect(accommodationId) {
                    runCatching { api.getRecommendedToursForAccommodation(accommodationId) }.onSuccess { res ->
                        if (res.success) recommendedTours = res.data ?: emptyList()
                    }
                }
                if (recommendedTours.isNotEmpty()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Text(
                            "Gói Tour & Combo kết hợp tại cơ sở này",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = com.travelmate.android.ui.theme.TmSlate
                        )
                        Spacer(Modifier.height(8.dp))
                        recommendedTours.forEach { t ->
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable {
                                    onOpenTourDetail(t.tourId)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F9FF))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${t.tourCode} • ${t.tourTypeLabel ?: t.tourType}", fontSize = 11.sp, color = TmBlue, fontWeight = FontWeight.Bold)
                                        Text(t.name, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = com.travelmate.android.ui.theme.TmSlate)
                                        if (!t.relationReason.isNullOrBlank()) {
                                            Text(t.relationReason, fontSize = 11.5.sp, color = TmMuted)
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(formatVnd(t.startingAdultPrice), fontWeight = FontWeight.ExtraBold, color = TmOrange, fontSize = 13.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            item {
                Text(
                    "Đánh giá từ khách hàng (${current.reviews.size})",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            items(current.reviews) { rev ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(rev.authorName, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Star, null, tint = TmYellow, modifier = Modifier.size(16.dp))
                                Text(" ${formatRating5(rev.rating)}/5.0", fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(rev.comment ?: "", fontSize = 13.sp, color = Color(0xFF475569))
                    }
                }
            }
        }
    }

    // 3-Photo Room Detail Modal (với WorkspaceModal + Backdrop Blur)
    var lastRoomModal by remember { mutableStateOf<RoomDto?>(null) }
    roomModal?.let { lastRoomModal = it }
    lastRoomModal?.let { room ->
        val photos = room.images.take(3).map { it.imageUrl }.ifEmpty {
            listOfNotNull(room.imageUrl)
        }
        WorkspaceModal(
            visible = roomModal != null,
            title = room.roomName,
            subtitle = "Hình ảnh & thông tin chi tiết phòng",
            onDismissRequest = { roomModal = null },
            footer = {
                TextButton(onClick = { roomModal = null }) { Text("Đóng") }
            }
        ) {
            if (photos.isNotEmpty()) {
                AsyncImage(
                    model = ApiClient.resolveImageUrl(sessionManager, photos.getOrNull(roomModalPhotoIdx)),
                    contentDescription = room.roomName,
                    modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    photos.forEachIndexed { idx, p ->
                        AsyncImage(
                            model = ApiClient.resolveImageUrl(sessionManager, p),
                            contentDescription = null,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { roomModalPhotoIdx = idx },
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
            Text(room.description ?: "", fontSize = 13.sp, color = TmMuted)
        }
    }
}
