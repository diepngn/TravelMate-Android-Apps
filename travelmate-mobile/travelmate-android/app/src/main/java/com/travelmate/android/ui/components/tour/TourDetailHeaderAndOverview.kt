package com.travelmate.android.ui.components.tour

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.TourDetailDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.ui.components.home.HomeFeedPolicy
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TmYellow

@Composable
fun TourDetailTopBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Quay lại",
                        tint = TmTextPrimary
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Chi tiết Tour",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(thickness = 1.dp, color = TmBorder)
        }
    }
}

@Composable
fun TourDetailHeroGallery(
    imagePaths: List<String>,
    tourName: String,
    sessionManager: SessionManager?,
    modifier: Modifier = Modifier
) {
    val safePaths = remember(imagePaths) { imagePaths.ifEmpty { listOf("") } }
    val pagerState = rememberPagerState(pageCount = { safePaths.size })

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .heightIn(min = 176.dp, max = 228.dp)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(TmIceBlue)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val rawPath = safePaths[page]
            val resolvedUrl = remember(rawPath, sessionManager) {
                if (rawPath.isBlank()) {
                    null
                } else if (sessionManager != null) {
                    ApiClient.resolveImageUrl(sessionManager, rawPath)
                } else {
                    rawPath
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TmIceBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Landscape,
                    contentDescription = null,
                    tint = TmHeroBlue.copy(alpha = 0.55f),
                    modifier = Modifier.size(42.dp)
                )
                if (resolvedUrl != null) {
                    AsyncImage(
                        model = resolvedUrl,
                        contentDescription = tourName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (safePaths.size > 1) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
                shape = RoundedCornerShape(10.dp),
                color = Color(0xAA0F172A)
            ) {
                Text(
                    text = "${pagerState.currentPage + 1}/${safePaths.size}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun TourCategoryRow(
    badges: List<DetailBadgeSpec>,
    modifier: Modifier = Modifier
) {
    if (badges.isEmpty()) return

    var showFullLabelsDialog by remember { mutableStateOf(false) }
    val hasShortenedLabel = remember(badges) {
        badges.any { !it.shortLabel.equals(it.fullLabel, ignoreCase = true) }
    }
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        val useSingleRow = badges.size >= 2 && maxWidth >= 320.dp && fontScale < 1.28f

        if (useSingleRow) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                badges.take(2).forEach { badge ->
                    UniformDetailBadge(
                        badge = badge,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onClick = if (hasShortenedLabel) {
                            { showFullLabelsDialog = true }
                        } else null
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                badges.take(2).forEach { badge ->
                    UniformDetailBadge(
                        badge = badge,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = if (hasShortenedLabel) {
                            { showFullLabelsDialog = true }
                        } else null
                    )
                }
            }
        }
    }

    if (showFullLabelsDialog) {
        AlertDialog(
            onDismissRequest = { showFullLabelsDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Phân loại Tour",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmTextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    badges.forEach { badge ->
                        Text(
                            text = badge.fullLabel,
                            fontSize = 14.sp,
                            color = TmTextPrimary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFullLabelsDialog = false }) {
                    Text("Đóng", color = TmHeroBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun UniformDetailBadge(
    badge: DetailBadgeSpec,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?
) {
    Surface(
        modifier = modifier
            .heightIn(min = 34.dp)
            .semantics { contentDescription = badge.fullLabel }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(10.dp),
        color = TmIceBlue,
        border = BorderStroke(1.dp, Color(0xFFD5E8FF))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = badge.shortLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = TmNavy,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TourOverviewSection(
    tour: TourDetailDto,
    modifier: Modifier = Modifier
) {
    val overviewText = remember(tour.shortDescription, tour.description) {
        TourDetailPolicy.buildFullAdminOverview(tour)
    }
    var expanded by rememberSaveable(tour.id) { mutableStateOf(false) }
    var hasVisualOverflow by remember(overviewText) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = tour.name,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            color = TmTextPrimary,
            lineHeight = 28.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val durationText = tour.durationLabel?.takeIf { it.isNotBlank() }
                ?: "${tour.days} ngày ${tour.nights} đêm"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = TmHeroBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = durationText,
                    fontSize = 14.sp,
                    color = TmTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!tour.departureLocation.isNullOrBlank()) {
                Spacer(Modifier.width(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = TmHeroBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = tour.departureLocation,
                        fontSize = 14.sp,
                        color = TmTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val ratingText = HomeFeedPolicy.formatTourRating(tour.rating ?: 5.0)
            val reviewCount = tour.reviewCount ?: 0
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = TmYellow,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "$ratingText ($reviewCount đánh giá)",
                    fontSize = 13.sp,
                    color = TmMuted,
                    maxLines = 1
                )
            }

            if (tour.tourCode.isNotBlank()) {
                Text(
                    text = "Mã: ${tour.tourCode}",
                    fontSize = 12.sp,
                    color = TmMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!tour.transportMode.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.DirectionsBus,
                    contentDescription = null,
                    tint = TmHeroBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = tour.transportMode,
                    fontSize = 13.sp,
                    color = TmMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (overviewText.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .animateContentSize(animationSpec = tween(durationMillis = 200))
            ) {
                Text(
                    text = overviewText,
                    fontSize = 14.sp,
                    color = TmTextPrimary,
                    lineHeight = 21.sp,
                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { layoutResult ->
                        if (!expanded) {
                            hasVisualOverflow = layoutResult.hasVisualOverflow
                        }
                    }
                )
                if (hasVisualOverflow || expanded) {
                    TextButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Text(
                            text = if (expanded) "Thu gọn" else "Xem thêm",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TmHeroBlue
                        )
                    }
                }
            }
        }
    }
}
