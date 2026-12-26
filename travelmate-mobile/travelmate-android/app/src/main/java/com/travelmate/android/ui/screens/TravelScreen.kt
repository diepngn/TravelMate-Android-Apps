package com.travelmate.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelmate.android.data.local.SessionManager
import com.travelmate.android.data.model.HomeResponse
import com.travelmate.android.data.model.TravelPostDto
import com.travelmate.android.data.remote.ApiClient
import com.travelmate.android.data.remote.TravelMateApi
import com.travelmate.android.ui.components.home.SectionHeader
import com.travelmate.android.ui.components.travel.FeaturedTravelCard
import com.travelmate.android.ui.components.travel.PopularDestinationRow
import com.travelmate.android.ui.components.travel.PopularDestinationSpec
import com.travelmate.android.ui.components.travel.TravelArticleGridRow
import com.travelmate.android.ui.components.travel.TravelCategoryRow
import com.travelmate.android.ui.components.travel.TravelDiscoveryPolicy
import com.travelmate.android.ui.components.travel.TravelFilterBottomSheet
import com.travelmate.android.ui.components.travel.TravelSearchBar
import com.travelmate.android.ui.theme.TmBorder
import com.travelmate.android.ui.theme.TmError
import com.travelmate.android.ui.theme.TmHeroBlue
import com.travelmate.android.ui.theme.TmMuted
import com.travelmate.android.ui.theme.TmPageBg
import com.travelmate.android.ui.theme.TmTextPrimary
import com.travelmate.android.ui.theme.TravelMateTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

data class TravelDiscoveryFeedState(
    val posts: List<TravelPostDto> = emptyList(),
    val destinations: List<PopularDestinationSpec> = emptyList(),
    val loaded: Boolean = false
)

@Composable
fun TravelScreen(
    api: TravelMateApi,
    sessionManager: SessionManager,
    cachedFeed: TravelDiscoveryFeedState = TravelDiscoveryFeedState(),
    onFeedUpdated: (TravelDiscoveryFeedState) -> Unit = {},
    onOpenPost: (TravelPostDto) -> Unit
) {
    val scope = rememberCoroutineScope()
    var keyword by rememberSaveable { mutableStateOf("") }
    var selectedCategoryCode by rememberSaveable { mutableStateOf("ALL") }
    var selectedDestinationSlug by rememberSaveable { mutableStateOf<String?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }

    var allPosts by remember { mutableStateOf(cachedFeed.posts) }
    var destinations by remember { mutableStateOf(cachedFeed.destinations) }
    var loading by remember { mutableStateOf(!cachedFeed.loaded) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    LaunchedEffect(reloadTrigger) {
        if (allPosts.isEmpty() || reloadTrigger > 0) {
            if (allPosts.isEmpty()) loading = true
            errorMsg = null
            val travelDeferred = async { runCatching { api.getTravel("") } }
            val homeDeferred = async { runCatching { api.getHome() } }

            val travelRes = travelDeferred.await()
            val homeData = homeDeferred.await().getOrNull()?.data

            travelRes
                .onSuccess { res ->
                    if (res.success && res.data != null) {
                        val merged = TravelDiscoveryPolicy.mergeUniquePosts(res.data)
                        val destSpecs = TravelDiscoveryPolicy.buildPopularDestinations(homeData, merged)
                        allPosts = merged
                        destinations = destSpecs
                        onFeedUpdated(
                            TravelDiscoveryFeedState(
                                posts = merged,
                                destinations = destSpecs,
                                loaded = true
                            )
                        )
                    } else {
                        errorMsg = res.message ?: "Không tải được danh sách cẩm nang."
                    }
                }
                .onFailure { ex ->
                    errorMsg = ApiClient.extractErrorMessage(ex, "Không tải được danh sách cẩm nang.")
                }
            loading = false
        }
    }

    if (loading && allPosts.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TmPageBg),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = TmHeroBlue)
        }
        return
    }

    if (errorMsg != null && allPosts.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TmPageBg)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = errorMsg ?: "Lỗi tải cẩm nang du lịch",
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
        return
    }

    val categories = remember(allPosts) { TravelDiscoveryPolicy.extractAvailableCategories(allPosts) }
    val filteredPosts = remember(allPosts, keyword, selectedCategoryCode, selectedDestinationSlug) {
        TravelDiscoveryPolicy.filterPosts(
            posts = allPosts,
            keyword = keyword,
            selectedCategoryCode = selectedCategoryCode,
            selectedDestinationSlug = selectedDestinationSlug
        )
    }

    TravelDiscoveryContent(
        posts = filteredPosts,
        allPosts = allPosts,
        categories = categories,
        destinations = destinations,
        keyword = keyword,
        selectedCategoryCode = selectedCategoryCode,
        selectedDestinationSlug = selectedDestinationSlug,
        sessionManager = sessionManager,
        listState = listState,
        onQueryChange = { keyword = it },
        onClearQuery = { keyword = "" },
        onSearchSubmit = {
            val trimmed = keyword.trim()
            if (trimmed.length >= 2) {
                scope.launch {
                    runCatching { api.getTravel(trimmed) }
                        .onSuccess { res ->
                            val extra = res.data?.destinationPosts.orEmpty()
                            if (extra.isNotEmpty()) {
                                val combined = (extra + allPosts).distinctBy { it.id }
                                allPosts = combined
                            }
                        }
                }
            }
        },
        onSelectCategory = { code -> selectedCategoryCode = code },
        onSelectDestination = { spec ->
            selectedDestinationSlug = if (selectedDestinationSlug == spec.slug) null else spec.slug
        },
        onClearFilters = {
            keyword = ""
            selectedCategoryCode = "ALL"
            selectedDestinationSlug = null
        },
        onOpenFilterSheet = { showFilterSheet = true },
        onOpenPost = onOpenPost
    )

    if (showFilterSheet) {
        TravelFilterBottomSheet(
            categories = categories,
            selectedCategoryCode = selectedCategoryCode,
            destinations = destinations,
            selectedDestinationSlug = selectedDestinationSlug,
            onApplyFilter = { cat, slug ->
                selectedCategoryCode = cat
                selectedDestinationSlug = slug
            },
            onResetFilters = {
                keyword = ""
                selectedCategoryCode = "ALL"
                selectedDestinationSlug = null
            },
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
internal fun TravelDiscoveryContent(
    posts: List<TravelPostDto>,
    allPosts: List<TravelPostDto>,
    categories: List<com.travelmate.android.ui.components.travel.TravelCategoryChipSpec>,
    destinations: List<PopularDestinationSpec>,
    keyword: String,
    selectedCategoryCode: String,
    selectedDestinationSlug: String?,
    sessionManager: SessionManager?,
    listState: LazyListState = remember { LazyListState() },
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onSearchSubmit: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectDestination: (PopularDestinationSpec) -> Unit,
    onClearFilters: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onOpenPost: (TravelPostDto) -> Unit,
    modifier: Modifier = Modifier
) {
    val isFiltered = keyword.isNotBlank() ||
        selectedCategoryCode != "ALL" ||
        !selectedDestinationSlug.isNullOrBlank()
    val featuredPost = remember(allPosts, isFiltered) {
        if (isFiltered) null else TravelDiscoveryPolicy.pickFeaturedPost(allPosts)
    }
    val gridPosts = remember(posts, featuredPost) {
        if (featuredPost == null || posts.size <= 1) posts
        else posts.filterNot { it.id == featuredPost.id }
    }
    val selectedDestinationName = remember(destinations, selectedDestinationSlug) {
        destinations.firstOrNull { it.slug == selectedDestinationSlug }?.name
    }
    val gridTitle = if (selectedDestinationName != null) {
        "Cẩm nang • $selectedDestinationName"
    } else {
        "Cẩm nang du lịch"
    }

    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(TmPageBg)
    ) {
        val columns = if (maxWidth < 330.dp || fontScale >= 1.28f) 1 else 2
        val postRows = remember(gridPosts, columns) { gridPosts.chunked(columns) }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "title") {
                Text(
                    text = "Khám phá Việt Nam",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = TmTextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            item(key = "search_bar") {
                TravelSearchBar(
                    query = keyword,
                    onQueryChange = onQueryChange,
                    onClearQuery = onClearQuery,
                    onFilterClick = onOpenFilterSheet,
                    onSearchSubmit = onSearchSubmit,
                    hasActiveFilter = selectedCategoryCode != "ALL" || !selectedDestinationSlug.isNullOrBlank()
                )
            }

            if (categories.size > 1) {
                item(key = "category_row") {
                    TravelCategoryRow(
                        categories = categories,
                        selectedCategoryCode = selectedCategoryCode,
                        onSelectCategory = onSelectCategory
                    )
                }
            }

            if (featuredPost != null) {
                item(key = "featured_banner") {
                    FeaturedTravelCard(
                        post = featuredPost,
                        sessionManager = sessionManager,
                        onClick = { onOpenPost(featuredPost) }
                    )
                }
            }

            if (destinations.isNotEmpty()) {
                item(key = "popular_destinations") {
                    PopularDestinationRow(
                        destinations = destinations,
                        selectedSlug = selectedDestinationSlug,
                        sessionManager = sessionManager,
                        onSelectDestination = onSelectDestination,
                        onSeeAllClick = onOpenFilterSheet
                    )
                }
            }

            item(key = "grid_header") {
                SectionHeader(
                    title = gridTitle,
                    actionText = if (isFiltered) "Xóa lọc" else null,
                    onActionClick = if (isFiltered) onClearFilters else null
                )
            }

            if (postRows.isEmpty()) {
                item(key = "empty_state") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, TmBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Không tìm thấy bài viết phù hợp.",
                                fontSize = 14.sp,
                                color = TmMuted
                            )
                            Button(
                                onClick = onClearFilters,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TmHeroBlue),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Xem tất cả bài viết", color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = postRows,
                    key = { _, row -> row.joinToString("_") { it.id.toString() } }
                ) { _, rowPosts ->
                    TravelArticleGridRow(
                        posts = rowPosts,
                        columns = columns,
                        sessionManager = sessionManager,
                        onPostClick = onOpenPost
                    )
                }
            }

            item(key = "bottom_pad") {
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

private fun sampleTravelFeedPosts(): List<TravelPostDto> = listOf(
    TravelPostDto(
        id = 15L,
        title = "Cẩm nang du lịch Hà Giang",
        destinationName = "Hà Giang",
        destinationSlug = "ha-giang",
        summary = "Hành trình miền đá và cao nguyên xanh.",
        thumbnailUrl = "/assets/images/travel-posts/ha-giang-guide.jpg",
        sourceUrl = "https://vietnam.travel/places-to-go/northern-vietnam/ha-giang",
        sourceName = "Vietnam.travel",
        content = "Hà Giang nổi bật với đèo Mã Pí Lèng và cao nguyên đá Đồng Văn.",
        category = "GUIDE",
        categoryDisplay = "Cẩm nang",
        createdAt = "2026-11-12T10:00:00"
    ),
    TravelPostDto(
        id = 23L,
        title = "Mũi Né — thiên đường kite surf và đồi cát",
        destinationName = "Mũi Né",
        destinationSlug = "mui-ne",
        summary = "Điểm đến biển nổi tiếng cho thể thao nước.",
        thumbnailUrl = "/assets/images/travel-posts/mui-ne-must-do.jpg",
        sourceUrl = "https://vietnam.travel/node/708",
        sourceName = "Vietnam.travel",
        content = "Mũi Né nổi bật với đồi cát, làng chài và resort ven biển.",
        category = "GUIDE",
        categoryDisplay = "Cẩm nang",
        createdAt = "2026-11-11T10:00:00"
    ),
    TravelPostDto(
        id = 16L,
        title = "Gợi ý khám phá TP. Hồ Chí Minh",
        destinationName = "TP. Hồ Chí Minh",
        destinationSlug = "ho-chi-minh",
        summary = "Đô thị năng động miền Nam.",
        thumbnailUrl = "/assets/images/travel-posts/ho-chi-minh-city-guide.jpg",
        sourceUrl = "https://vietnam.travel/places-to-go/southern-vietnam/ho-chi-minh-city",
        sourceName = "Vietnam.travel",
        content = "Khám phá ẩm thực, kiến trúc và nhịp sống sôi động.",
        category = "GUIDE",
        categoryDisplay = "Cẩm nang",
        createdAt = "2026-11-03T10:00:00"
    ),
    TravelPostDto(
        id = 17L,
        title = "Cẩm nang Quảng Ninh và vịnh Hạ Long",
        destinationName = "Quảng Ninh",
        destinationSlug = "quang-ninh",
        summary = "Khám phá vịnh biển di sản.",
        thumbnailUrl = "/assets/images/travel-posts/ha-long-guide.jpg",
        sourceUrl = "https://vietnam.travel/places-to-go/northern-vietnam/ha-long",
        sourceName = "Vietnam.travel",
        content = "Vịnh Hạ Long và các trải nghiệm du thuyền.",
        category = "ATTRACTION",
        categoryDisplay = "Địa điểm tham quan",
        createdAt = "2026-11-02T10:00:00"
    )
)

@Preview(name = "Travel 320dp", widthDp = 320, showBackground = true)
@Preview(name = "Travel 360dp", widthDp = 360, showBackground = true)
@Preview(name = "Travel 393dp", widthDp = 393, showBackground = true)
@Preview(name = "Travel 412dp", widthDp = 412, showBackground = true)
@Preview(name = "Travel 320dp LargeFont", widthDp = 320, fontScale = 1.4f, showBackground = true)
@Composable
private fun TravelDiscoveryResponsivePreview() {
    val samplePosts = sampleTravelFeedPosts()
    val sampleDest = TravelDiscoveryPolicy.buildPopularDestinations(HomeResponse(), samplePosts)
    val sampleCats = TravelDiscoveryPolicy.extractAvailableCategories(samplePosts)
    TravelMateTheme {
        TravelDiscoveryContent(
            posts = samplePosts,
            allPosts = samplePosts,
            categories = sampleCats,
            destinations = sampleDest,
            keyword = "",
            selectedCategoryCode = "ALL",
            selectedDestinationSlug = null,
            sessionManager = null,
            onQueryChange = {},
            onClearQuery = {},
            onSearchSubmit = {},
            onSelectCategory = {},
            onSelectDestination = {},
            onClearFilters = {},
            onOpenFilterSheet = {},
            onOpenPost = {}
        )
    }
}
