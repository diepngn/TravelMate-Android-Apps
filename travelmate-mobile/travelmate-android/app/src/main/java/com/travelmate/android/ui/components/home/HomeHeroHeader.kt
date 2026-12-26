package com.travelmate.android.ui.components.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.UserSummary
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.ui.components.TravelMateLogo
import com.travelmate.android.ui.theme.TmHeroBlue

@Composable
fun HomeHeroHeader(
    sessionManager: SessionManager,
    user: UserSummary?,
    criteria: HomeSearchCriteria,
    onCategorySelected: (HomeServiceCategory) -> Unit,
    onKeywordChanged: (String) -> Unit,
    onOpenDatePicker: () -> Unit,
    onOpenGuestRoomPicker: () -> Unit,
    onSearchClick: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxWidth()) {
        // Ảnh nền thiên nhiên / du lịch phía sau toàn bộ khối đầu trang
        AsyncImage(
            model = ApiClient.resolveImageUrl(sessionManager, "/media/destinations/demo/mienbac-nb.jpg"),
            contentDescription = "TravelMate Hero",
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )

        // Overlay gradient giúp chữ trắng trên ảnh nền luôn sắc nét, tương phản cao
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x9E071B34),
                            Color(0x6E0F3D75),
                            Color(0xAB071B34)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Hàng nhận diện thương hiệu + truy cập tài khoản gọn nhẹ
            HomeCompactTopBar(
                sessionManager = sessionManager,
                user = user,
                onOpenLogin = onOpenLogin,
                onOpenProfile = onOpenProfile
            )

            Spacer(Modifier.height(12.dp))

            // Thanh chọn 5 loại hình dịch vụ nổi bật (Khách sạn, Villa, Homestay, Resort, Tour)
            ServiceCategoryTabs(
                selectedCategory = criteria.category,
                onSelectCategory = onCategorySelected
            )

            Spacer(Modifier.height(14.dp))

            // Tiêu đề chính ngắn gọn, in hoa, không nhồi chữ phụ
            Text(
                text = "KHỞI ĐẦU MỌI HÀNH TRÌNH",
                style = TextStyle(
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                    shadow = Shadow(
                        color = Color(0x99000000),
                        offset = Offset(0f, 2f),
                        blurRadius = 8f
                    )
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(12.dp))

            // Khối tìm kiếm chính phong cách gọn, tối ưu 1 tay
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DestinationInputField(
                    keyword = criteria.keyword,
                    onKeywordChange = onKeywordChanged,
                    onSearchAction = onSearchClick
                )

                DateRangeSelectorField(
                    checkIn = criteria.checkIn,
                    checkOut = criteria.checkOut,
                    nights = criteria.nights,
                    onClick = onOpenDatePicker
                )

                GuestRoomSelectorField(
                    rooms = criteria.rooms,
                    adults = criteria.adults,
                    children = criteria.children,
                    onClick = onOpenGuestRoomPicker
                )

                Spacer(Modifier.height(2.dp))

                SearchActionButton(onClick = onSearchClick)
            }
        }
    }
}

@Composable
private fun HomeCompactTopBar(
    sessionManager: SessionManager,
    user: UserSummary?,
    onOpenLogin: () -> Unit,
    onOpenProfile: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TravelMateLogo(
            primaryTextColor = Color.White,
            iconContainerColor = TmHeroBlue,
            compact = true
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (user == null) {
                Surface(
                    onClick = onOpenLogin,
                    shape = RoundedCornerShape(50),
                    color = Color(0xCCFFFFFF)
                ) {
                    Text(
                        text = "Đăng nhập",
                        color = TmHeroBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            } else {
                val avatarResolved = ApiClient.resolveImageUrl(sessionManager, user.avatarUrl)
                Surface(
                    onClick = onOpenProfile,
                    shape = RoundedCornerShape(50),
                    color = Color(0xEEFFFFFF)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 5.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(TmHeroBlue),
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
                                    text = user.fullName.firstOrNull()?.uppercase() ?: "U",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Text(
                            text = user.fullName,
                            color = TmHeroBlue,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 120.dp)
                        )
                    }
                }
            }
        }
    }
}
