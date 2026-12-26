package com.travelmate.android.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.AccommodationSummary
import com.travelmate.android.data.model.TourSummaryDto
import com.travelmate.android.data.model.TravelEcosystemResponse
import com.travelmate.android.data.model.TravelPostDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.formatRating5
import com.travelmate.android.ui.components.home.HomeFeedPolicy
import com.travelmate.android.ui.components.tour.TourDetailPolicy
import com.travelmate.android.ui.components.travel.TravelDiscoveryPolicy
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmIceBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmNavy
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmPrice
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TmYellow
import com.travelmate.android.ui.theme.TravelMateTheme

@Composable
fun TravelArticleDetailScreen(
    postId: Long,
    initialPost: TravelPostDto?,
    api: TravelMateApi,
    sessionManager: SessionManager,
    onBack: () -> Unit,
    onFindAccommodations: (destination: String) -> Unit,
    onExploreTours: (destination: String) -> Unit,
    onOpenAccommodation: (Long) -> Unit,
    onOpenTourDetail: (Long) -> Unit
) {
    val context = LocalContext.current
    var post by remember(postId) { mutableStateOf(initialPost?.takeIf { it.id == postId }) }
    var loadingPost by remember(postId) { mutableStateOf(post == null) }
    var errorMsg by remember(postId) { mutableStateOf<String?>(null) }
    var ecosystem by remember(postId) { mutableStateOf<TravelEcosystemResponse?>(null) }
    var loadingEcosystem by remember(postId) { mutableStateOf(false) }
    var reloadTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(postId, reloadTrigger) {
        if (post == null) {
            loadingPost = true
            errorMsg = null
            runCatching { api.getTravelPostDetail(postId) }
                .onSuccess { fetched -> post = fetched }
                .onFailure { ex ->
                    errorMsg = ApiClient.extractErrorMessage(ex, "Không tải được bài viết cẩm nang")
                }
            loadingPost = false
        }

        val resolvedPost = post
        if (resolvedPost != null) {
            val destParam = resolvedPost.destinationSlug?.takeIf { it.isNotBlank() }
                ?: resolvedPost.destinationName?.takeIf { it.isNotBlank() }
                ?: ""
            loadingEcosystem = true
            runCatching { api.getTravelEcosystem(destination = destParam) }
                .onSuccess { res ->
                    if (res.success && res.data != null) {
                        ecosystem = res.data
                    }
                }
            loadingEcosystem = false
        }
    }

    val currentPost = post
    if (loadingPost && currentPost == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TmPageBg)
        ) {
            TravelArticleTopBar(
                title = "Chi tiết cẩm nang",
                shareUrl = null,
                onBack = onBack,
                onShare = {}
            )
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = TmHeroBlue)
            }
        }
        return
    }

    if (currentPost == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TmPageBg)
        ) {
            TravelArticleTopBar(
                title = "Chi tiết cẩm nang",
                shareUrl = null,
                onBack = onBack,
                onShare = {}
            )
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
                        text = errorMsg ?: "Không tìm thấy bài viết",
                        fontSize = 14.sp,
                        color = TmError
                    )
                    Button(
                        onClick = { reloadTrigger++ },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TmHeroBlue),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Thử lại", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        return
    }

    val shareUrl = currentPost.sourceUrl?.takeIf { TravelDiscoveryPolicy.hasValidHttpUrl(it) }
    TravelArticleDetailContent(
        post = currentPost,
        ecosystem = ecosystem,
        loadingEcosystem = loadingEcosystem,
        sessionManager = sessionManager,
        onBack = onBack,
        onShare = {
            if (shareUrl != null) {
                runCatching {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, currentPost.title)
                        putExtra(Intent.EXTRA_TEXT, "${currentPost.title}\n$shareUrl")
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ bài viết"))
                }
            }
        },
        onOpenSource = { url ->
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        },
        onFindAccommodations = onFindAccommodations,
        onExploreTours = onExploreTours,
        onOpenAccommodation = onOpenAccommodation,
        onOpenTourDetail = onOpenTourDetail
    )
}

@Composable
private fun TravelArticleTopBar(
    title: String,
    shareUrl: String?,
    onBack: () -> Unit,
    onShare: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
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
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (shareUrl != null) {
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Chia sẻ bài viết",
                            tint = TmTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = TmBorder)
        }
    }
}

@Composable
internal fun TravelArticleDetailContent(
    post: TravelPostDto,
    ecosystem: TravelEcosystemResponse?,
    loadingEcosystem: Boolean,
    sessionManager: SessionManager?,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onOpenSource: (String) -> Unit,
    onFindAccommodations: (String) -> Unit,
    onExploreTours: (String) -> Unit,
    onOpenAccommodation: (Long) -> Unit,
    onOpenTourDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val destLabel = post.destinationName?.trim()?.takeIf { it.isNotEmpty() } ?: "Việt Nam"
    val topTitle = if (post.destinationName.isNullOrBlank()) "Chi tiết cẩm nang" else "Khám phá $destLabel"
    val validSourceUrl = post.sourceUrl?.trim()?.takeIf { TravelDiscoveryPolicy.hasValidHttpUrl(it) }
    val articleContent = remember(post.id, post.summary, post.content) {
        TravelDiscoveryPolicy.buildCleanArticleContent(post)
    }
    val coverUrl = remember(post.thumbnailUrl, sessionManager) {
        val raw = post.thumbnailUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (raw == null) null
        else if (sessionManager != null) ApiClient.resolveImageUrl(sessionManager, raw)
        else raw
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TmPageBg)
    ) {
        TravelArticleTopBar(
            title = topTitle,
            shareUrl = validSourceUrl,
            onBack = onBack,
            onShare = onShare
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "cover") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .heightIn(min = 176.dp, max = 232.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(TmIceBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Landscape,
                        contentDescription = null,
                        tint = TmHeroBlue.copy(alpha = 0.55f),
                        modifier = Modifier.size(44.dp)
                    )
                    if (coverUrl != null) {
                        AsyncImage(
                            model = coverUrl,
                            contentDescription = post.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            item(key = "article_body") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = TmHeroBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = destLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TmHeroBlue
                            )
                        }

                        val catDisplay = post.categoryDisplay?.trim()?.takeIf { it.isNotEmpty() }
                        if (catDisplay != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = TmIceBlue
                            ) {
                                Text(
                                    text = catDisplay,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TmNavy,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = post.title,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmTextPrimary,
                        lineHeight = 28.sp
                    )

                    if (!articleContent.summary.isNullOrBlank()) {
                        Text(
                            text = articleContent.summary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = TmNavy,
                            lineHeight = 23.sp
                        )
                    }

                    if (articleContent.paragraphs.isNotEmpty()) {
                        HorizontalDivider(color = TmBorder)
                        articleContent.paragraphs.forEach { paragraph ->
                            Text(
                                text = paragraph,
                                fontSize = 15.sp,
                                color = TmTextPrimary,
                                lineHeight = 23.sp
                            )
                        }
                    }
                }
            }

            if (post.destinationName != null) {
                item(key = "related_services") {
                    RelatedTravelServices(
                        destinationLabel = destLabel,
                        ecosystem = ecosystem,
                        loading = loadingEcosystem,
                        sessionManager = sessionManager,
                        onOpenAccommodation = onOpenAccommodation,
                        onOpenTourDetail = onOpenTourDetail
                    )
                }
            }

            if (validSourceUrl != null) {
                item(key = "source_reference") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenSource(validSourceUrl) },
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, TmBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                tint = TmHeroBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Nguồn tham khảo",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TmTextPrimary
                                )
                                Text(
                                    text = TravelDiscoveryPolicy.formatSourceLabel(post.sourceName, validSourceUrl),
                                    fontSize = 12.sp,
                                    color = TmMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Đọc nguồn",
                                tint = TmMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        val actionQuery = post.destinationName?.trim()?.takeIf { it.isNotEmpty() } ?: ""
        TravelArticleBottomCtaBar(
            onFindAccommodations = { onFindAccommodations(actionQuery) },
            onExploreTours = { onExploreTours(actionQuery) }
        )
    }
}

@Composable
fun RelatedTravelServices(
    destinationLabel: String,
    ecosystem: TravelEcosystemResponse?,
    loading: Boolean,
    sessionManager: SessionManager?,
    onOpenAccommodation: (Long) -> Unit,
    onOpenTourDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (loading && ecosystem == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    color = TmHeroBlue,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Đang tải lưu trú và Tour tại $destinationLabel...",
                    fontSize = 13.sp,
                    color = TmMuted
                )
            }
            return@Column
        }

        val accommodations = ecosystem?.accommodations.orEmpty()
        val displayTours = remember(ecosystem?.tours) {
            TravelDiscoveryPolicy.filterDisplayableTours(ecosystem?.tours.orEmpty(), limit = 6)
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Lưu trú tại $destinationLabel",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TmTextPrimary,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            if (accommodations.isEmpty()) {
                RelatedServiceEmptyNote("Hiện chưa có cơ sở lưu trú phù hợp tại $destinationLabel.")
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(accommodations.take(6), key = { "acc_${it.id}" }) { acc ->
                        RelatedAccommodationMiniCard(
                            acc = acc,
                            sessionManager = sessionManager,
                            onClick = { onOpenAccommodation(acc.id) }
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Tour tại $destinationLabel",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TmTextPrimary,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            if (displayTours.isEmpty()) {
                RelatedServiceEmptyNote("Hiện chưa có Tour khởi hành tại $destinationLabel.")
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayTours, key = { "tour_${it.id}" }) { tour ->
                        RelatedTourMiniCard(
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
private fun RelatedServiceEmptyNote(text: String) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, TmBorder)
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = TmMuted,
            modifier = Modifier.padding(14.dp)
        )
    }
}

@Composable
private fun RelatedAccommodationMiniCard(
    acc: AccommodationSummary,
    sessionManager: SessionManager?,
    onClick: () -> Unit
) {
    val imgPath = acc.thumbnailUrl ?: acc.cardImages.firstOrNull()
    val imgUrl = remember(imgPath, sessionManager) {
        if (imgPath.isNullOrBlank()) null
        else if (sessionManager != null) ApiClient.resolveImageUrl(sessionManager, imgPath)
        else imgPath
    }

    Surface(
        modifier = Modifier
            .width(196.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, TmBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(TmIceBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Apartment,
                    contentDescription = null,
                    tint = TmHeroBlue.copy(alpha = 0.55f),
                    modifier = Modifier.size(28.dp)
                )
                if (imgUrl != null) {
                    AsyncImage(
                        model = imgUrl,
                        contentDescription = acc.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = acc.propertyType?.takeIf { it.isNotBlank() } ?: "LƯU TRÚ",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmHeroBlue,
                    maxLines = 1
                )
                Text(
                    text = acc.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = TourDetailPolicy.formatTourPrice(acc.minPrice),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TmPrice,
                        maxLines = 1,
                        softWrap = false
                    )
                    if ((acc.rating ?: 0.0) > 0.0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = TmYellow,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = formatRating5(acc.rating),
                                fontSize = 12.sp,
                                color = TmMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelatedTourMiniCard(
    tour: TourSummaryDto,
    sessionManager: SessionManager?,
    onClick: () -> Unit
) {
    val coverPath = HomeFeedPolicy.resolveTourCoverPath(tour)
    val imgUrl = remember(coverPath, sessionManager) {
        if (sessionManager != null) ApiClient.resolveImageUrl(sessionManager, coverPath) else coverPath
    }

    Surface(
        modifier = Modifier
            .width(206.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, TmBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .background(TmIceBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Map,
                    contentDescription = null,
                    tint = TmHeroBlue.copy(alpha = 0.55f),
                    modifier = Modifier.size(28.dp)
                )
                if (imgUrl != null) {
                    AsyncImage(
                        model = imgUrl,
                        contentDescription = tour.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = HomeFeedPolicy.resolveTourBadgeText(tour),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmHeroBlue,
                    maxLines = 1
                )
                Text(
                    text = HomeFeedPolicy.formatConciseTourTitle(tour.name),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TmTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
                Text(
                    text = TourDetailPolicy.formatTourPrice(tour.startingAdultPrice),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmPrice,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun TravelArticleBottomCtaBar(
    onFindAccommodations: () -> Unit,
    onExploreTours: () -> Unit
) {
    val fontScale = LocalDensity.current.fontScale

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 6.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = TmBorder)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                val stackVertically = maxWidth < 330.dp && fontScale >= 1.3f
                if (stackVertically) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FindStayOutlinedButton(
                            onClick = onFindAccommodations,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ExploreTourPrimaryButton(
                            onClick = onExploreTours,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FindStayOutlinedButton(
                            onClick = onFindAccommodations,
                            modifier = Modifier.weight(1f)
                        )
                        ExploreTourPrimaryButton(
                            onClick = onExploreTours,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FindStayOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, TmHeroBlue),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Apartment,
            contentDescription = null,
            tint = TmHeroBlue,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Tìm lưu trú",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = TmNavy,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExploreTourPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = TmHeroBlue),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Map,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Khám phá Tour",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun sampleTravelPostPreview(): TravelPostDto = TravelPostDto(
    id = 23L,
    title = "Mũi Né — thiên đường kite surf và đồi cát",
    destinationName = "Mũi Né",
    destinationSlug = "mui-ne",
    summary = "Điểm đến biển nổi tiếng cho thể thao nước và kỳ nghỉ biển khác biệt.",
    thumbnailUrl = "/assets/images/travel-posts/mui-ne-must-do.jpg",
    sourceUrl = "https://vietnam.travel/node/708",
    sourceName = "Vietnam.travel",
    content = "Mũi Né nổi bật với đồi cát, làng chài, resort ven biển và điều kiện gió phù hợp cho kitesurfing.\n\nTravelMate lưu bản tóm tắt tự biên soạn và dẫn link nguồn thật để người dùng đọc thêm.",
    category = "GUIDE",
    categoryDisplay = "Cẩm nang",
    createdAt = "2026-11-11T16:50:41"
)

@Preview(name = "Detail 320dp", widthDp = 320, showBackground = true)
@Preview(name = "Detail 360dp", widthDp = 360, showBackground = true)
@Preview(name = "Detail 393dp", widthDp = 393, showBackground = true)
@Preview(name = "Detail 412dp", widthDp = 412, showBackground = true)
@Preview(name = "Detail 320dp LargeFont", widthDp = 320, fontScale = 1.4f, showBackground = true)
@Composable
private fun TravelArticleDetailResponsivePreview() {
    TravelMateTheme {
        TravelArticleDetailContent(
            post = sampleTravelPostPreview(),
            ecosystem = TravelEcosystemResponse(
                destinationSlug = "mui-ne",
                destinationLabel = "Mũi Né",
                accommodations = emptyList(),
                tours = emptyList()
            ),
            loadingEcosystem = false,
            sessionManager = null,
            onBack = {},
            onShare = {},
            onOpenSource = {},
            onFindAccommodations = {},
            onExploreTours = {},
            onOpenAccommodation = {},
            onOpenTourDetail = {}
        )
    }
}
