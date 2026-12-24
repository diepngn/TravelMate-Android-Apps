package com.travelmate.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.AccommodationSummary
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.formatRating5
import com.travelmate.android.ui.components.formatVnd
import com.travelmate.android.ui.theme.TmBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmOrange
import com.travelmate.android.ui.theme.TmYellow
import kotlinx.coroutines.launch

@Composable
fun AccommodationsScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    initialType: String = "ALL",
    initialKeyword: String = "",
    onOpenDetail: (Long) -> Unit,
    initialAdults: Int = 2,
    initialChildren: Int = 0,
    initialRooms: Int = 1
) {
    var selectedType by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialType) }
    var keyword by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialKeyword) }
    var items by remember { mutableStateOf<List<AccommodationSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun search(type: String = selectedType, kw: String = keyword) {
        scope.launch {
            loading = true
            error = null
            try {
                val res = api.searchAccommodations(
                    type = if (type == "ALL") null else type,
                    keyword = kw.trim(),
                    adults = initialAdults,
                    children = initialChildren,
                    rooms = initialRooms
                )
                if (res.success) {
                    items = res.data ?: emptyList()
                } else {
                    error = res.message
                }
            } catch (e: Exception) {
                error = "Lỗi tải danh sách: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(initialType, initialKeyword) {
        selectedType = initialType
        keyword = initialKeyword
        search(initialType, initialKeyword)
    }

    val types = listOf(
        "ALL" to "Tất cả",
        "HOTEL" to "Khách sạn",
        "VILLA" to "Villa",
        "HOMESTAY" to "Homestay",
        "RESORT" to "Resort"
    )

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF8FAFC))) {
        Column(modifier = Modifier.background(Color.White).padding(16.dp)) {
            Text("Tìm kiếm nơi lưu trú", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    placeholder = { Text("Đà Lạt, Đà Nẵng...") },
                    leadingIcon = { Icon(Icons.Default.LocationOn, null, tint = TmBlue) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = { search() },
                    colors = ButtonDefaults.buttonColors(containerColor = TmBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(54.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = "Tìm")
                }
            }

            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(types) { (t, label) ->
                    FilterChip(
                        selected = selectedType == t,
                        onClick = {
                            selectedType = t
                            search(t, keyword)
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TmBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        error?.let {
            Text(it, color = Color(0xFFDC2626), modifier = Modifier.padding(16.dp))
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TmBlue)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("Tìm thấy ${items.size} kết quả", color = TmMuted, fontSize = 13.sp)
                }
                items(items) { acc ->
                    val cover = acc.cardImages.firstOrNull() ?: acc.thumbnailUrl
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth().clickable { onOpenDetail(acc.id) }
                    ) {
                        Column {
                            Box(modifier = Modifier.fillMaxWidth().height(165.dp)) {
                                AsyncImage(
                                    model = ApiClient.resolveImageUrl(sessionManager, cover),
                                    contentDescription = acc.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Surface(
                                    color = TmBlue,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                                ) {
                                    Text(
                                        acc.propertyType ?: "HOTEL",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(acc.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                                    acc.rating?.takeIf { it > 0.0 }?.let { r ->
                                        Spacer(Modifier.width(8.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Star, null, tint = TmYellow, modifier = Modifier.size(16.dp))
                                            Text(
                                                " ${formatRating5(r)}/5.0",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                                Text("${acc.address ?: ""}, ${acc.city ?: ""}", color = TmMuted, fontSize = 12.sp)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    if ((acc.minPrice ?: 0.0) > 0) "${formatVnd(acc.minPrice)} / đêm" else "Liên hệ giá",
                                    color = TmOrange,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
