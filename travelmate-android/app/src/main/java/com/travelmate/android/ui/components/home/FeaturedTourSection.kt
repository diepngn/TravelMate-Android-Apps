package com.travelmate.android.ui.components.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.TourSummaryDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmSubtleText
import com.travelmate.android.ui.theme.TmYellow

@Composable
fun FeaturedTourSection(
    tours: List<TourSummaryDto>,
    sessionManager: SessionManager,
    onSeeAllClick: () -> Unit,
    onTourClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tours.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        SectionHeader(
            title = "Tour & Combo nổi bật",
            actionText = "Xem tất cả →",
            onActionClick = onSeeAllClick
        )

        Spacer(Modifier.height(12.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(tours, key = { it.id }) { tour ->
                FeaturedTourCard(
                    tour = tour,
                    sessionManager = sessionManager,
                    onClick = { onTourClick(tour.id) }
                )
            }
        }
    }
}

@Composable
fun FeaturedTourCard(
    tour: TourSummaryDto,
    sessionManager: SessionManager,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coverUrl = ApiClient.resolveImageUrl(sessionManager, HomeFeedPolicy.resolveTourCoverPath(tour))
    val badgeText = HomeFeedPolicy.resolveTourBadgeText(tour)
    val isCombo = tour.tourType.equals("COMBO_TOUR_STAY", ignoreCase = true)

    Surface(
        modifier = modifier
            .width(260.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, Color(0xFFE6EEF7))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Ảnh cover nổi bật tỷ lệ ~16:9 kèm badge ngắn
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .background(Color(0xFFEAF4FF))
            ) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = tour.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x3D071B34), Color.Transparent, Color(0x52071B34))
                            )
                        )
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isCombo) Color(0xFFEA580C) else Color(0xF0FFFFFF),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = if (isCombo) Color.White else TmNavy,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                tour.rating?.takeIf { it > 0.0 }?.let { rawScore ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xCC0F172A),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = TmYellow,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = HomeFeedPolicy.formatTourRating(rawScore),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 2. Tên ngắn (<=2 dòng) + Meta (1 dòng) + Giá cam nổi bật + CTA ngắn
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Text(
                    text = HomeFeedPolicy.formatConciseTourTitle(tour.name),
                    color = TmNavy,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 19.sp,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = HomeFeedPolicy.formatConciseTourMeta(tour),
                    color = TmSubtleText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = HomeFeedPolicy.formatVndCompact(tour.startingAdultPrice),
                        color = Color(0xFFEA580C),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TmIceBlue
                    ) {
                        Text(
                            text = "Xem chi tiết",
                            color = TmHeroBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}
