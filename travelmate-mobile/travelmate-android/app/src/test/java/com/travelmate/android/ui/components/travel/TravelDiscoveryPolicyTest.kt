package com.travelmate.android.ui.components.travel

import com.travelmate.android.data.model.DestinationDto
import com.travelmate.android.data.model.HomeResponse
import com.travelmate.android.data.model.TourSummaryDto
import com.travelmate.android.data.model.TravelPageResponse
import com.travelmate.android.data.model.TravelPostDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TravelDiscoveryPolicyTest {

    private fun samplePosts(): List<TravelPostDto> = listOf(
        TravelPostDto(
            id = 23L,
            title = "Mũi Né — thiên đường kite surf và đồi cát",
            destinationName = "Mũi Né",
            destinationSlug = "mui-ne",
            summary = "Điểm đến biển nổi tiếng cho thể thao nước.",
            thumbnailUrl = "/media/travel-posts/demo/mui-ne-must-do.jpg",
            sourceUrl = "https://vietnam.travel/node/708",
            sourceName = "Vietnam.travel",
            content = "Mũi Né nổi bật với đồi cát và resort ven biển.\n\nTravelMate lưu bản tóm tắt tự biên soạn và dẫn link nguồn thật để người dùng đọc thêm.",
            category = "GUIDE",
            categoryDisplay = "Cẩm nang",
            createdAt = "2026-11-11T16:50:41"
        ),
        TravelPostDto(
            id = 17L,
            title = "Cẩm nang Quảng Ninh và vịnh Hạ Long",
            destinationName = "Quảng Ninh",
            destinationSlug = "quang-ninh",
            summary = "Gợi ý tham quan Hạ Long.",
            thumbnailUrl = "/media/travel-posts/demo/ha-long-guide.jpg",
            sourceUrl = "https://vietnam.travel/places-to-go/northern-vietnam/ha-long",
            sourceName = "Vietnam.travel",
            content = "Vịnh Hạ Long thuộc Quảng Ninh.",
            category = "GUIDE",
            categoryDisplay = "Cẩm nang",
            createdAt = "2026-11-04T16:50:41"
        ),
        TravelPostDto(
            id = 5L,
            title = "Cẩm nang khám phá phố cổ Hội An",
            destinationName = "Hội An",
            destinationSlug = "hoi-an",
            summary = "Tóm tắt trải nghiệm phố cổ.",
            thumbnailUrl = "/media/travel-posts/demo/hoi-an-guide.jpg",
            sourceUrl = "https://vietnam.travel/places-to-go/central-vietnam/hoi-an",
            sourceName = "Vietnam.travel",
            content = "Phố cổ Hội An và ẩm thực địa phương.",
            category = "ATTRACTION",
            categoryDisplay = "Địa điểm tham quan",
            createdAt = "2026-10-23T16:50:41"
        ),
        TravelPostDto(
            id = 24L,
            title = "Sài Gòn về đêm — lịch trình ăn uống và khám phá",
            destinationName = "TP. Hồ Chí Minh",
            destinationSlug = "ho-chi-minh",
            summary = "Gợi ý buổi tối tại TP.HCM.",
            thumbnailUrl = "/media/travel-posts/demo/ho-chi-minh-nightlife.jpg",
            sourceUrl = "https://vietnam.travel/things-to-do/best-nightlife-ho-chi-minh-city",
            sourceName = "Vietnam.travel",
            content = "Gợi ý buổi tối tại TP.HCM.",
            category = "ESSENTIAL",
            categoryDisplay = "Cần thiết",
            createdAt = "2026-11-12T16:50:41"
        )
    )

    @Test
    fun `categories reflect real backend enum without fabricating unbacked tags`() {
        val posts = samplePosts()
        val cats = TravelDiscoveryPolicy.extractAvailableCategories(posts)
        assertEquals(listOf("ALL", "GUIDE", "ATTRACTION", "ESSENTIAL"), cats.map { it.code })
        assertEquals(listOf("Tất cả", "Cẩm nang", "Tham quan", "Cần thiết"), cats.map { it.label })
        assertFalse(cats.any { it.label == "Thiên nhiên" || it.label == "Ẩm thực" })
    }

    @Test
    fun `featured post selection is deterministic across newest guide or attraction with image`() {
        val posts = samplePosts()
        val featured = TravelDiscoveryPolicy.pickFeaturedPost(posts)
        assertEquals(23L, featured?.id)
    }

    @Test
    fun `popular destinations use accurate destination photo instead of mismatched home image`() {
        val home = HomeResponse(
            centralDestinations = listOf(
                DestinationDto(
                    id = 12L,
                    name = "Hội An",
                    slug = "hoi-an",
                    region = "CENTRAL",
                    imageUrl = "/media/destinations/demo/mientrung-hue.jpg",
                    shortDescription = "Phố cổ"
                )
            ),
            southDestinations = listOf(
                DestinationDto(
                    id = 17L,
                    name = "Mũi Né",
                    slug = "mui-ne",
                    region = "SOUTH",
                    imageUrl = "/media/travel-posts/demo/mui-ne-must-do.jpg",
                    shortDescription = "Đồi cát"
                ),
                DestinationDto(
                    id = 99L,
                    name = "Điểm rỗng",
                    slug = "diem-rong",
                    region = "SOUTH",
                    imageUrl = "/media/travel-posts/demo/empty.jpg",
                    shortDescription = "Chưa có bài"
                )
            )
        )
        val dests = TravelDiscoveryPolicy.buildPopularDestinations(home, samplePosts())
        val hoiAn = dests.first { it.slug == "hoi-an" }
        assertEquals("/media/travel-posts/demo/hoi-an-guide.jpg", hoiAn.imagePath)
        assertFalse(dests.any { it.slug == "diem-rong" })
    }

    @Test
    fun `search and filters match aliases, diacritics, category and destination slug`() {
        val posts = samplePosts()

        val haLongMatch = TravelDiscoveryPolicy.filterPosts(posts, "ha long", "ALL", null)
        assertEquals(listOf(17L), haLongMatch.map { it.id })

        val saiGonMatch = TravelDiscoveryPolicy.filterPosts(posts, "sai gon", "ESSENTIAL", null)
        assertEquals(listOf(24L), saiGonMatch.map { it.id })

        val destFiltered = TravelDiscoveryPolicy.filterPosts(posts, "", "ALL", "hoi-an")
        assertEquals(listOf(5L), destFiltered.map { it.id })
    }

    @Test
    fun `article cleaner strips technical disclaimer and deduplicates identical summary`() {
        val posts = samplePosts()
        val muiNe = posts.first { it.id == 23L }
        val cleanMuiNe = TravelDiscoveryPolicy.buildCleanArticleContent(muiNe)
        assertEquals("Điểm đến biển nổi tiếng cho thể thao nước.", cleanMuiNe.summary)
        assertEquals(listOf("Mũi Né nổi bật với đồi cát và resort ven biển."), cleanMuiNe.paragraphs)

        val hcm = posts.first { it.id == 24L }
        val cleanHcm = TravelDiscoveryPolicy.buildCleanArticleContent(hcm)
        assertNull(cleanHcm.summary)
        assertEquals(listOf("Gợi ý buổi tối tại TP.HCM."), cleanHcm.paragraphs)

        assertTrue(TravelDiscoveryPolicy.hasValidHttpUrl("https://vietnam.travel/node/708"))
        assertFalse(TravelDiscoveryPolicy.hasValidHttpUrl("javascript:alert(1)"))
        assertEquals("Vietnam.travel", TravelDiscoveryPolicy.formatSourceLabel(muiNe.sourceName, muiNe.sourceUrl))
    }

    @Test
    fun `related tours prioritize bookable departures over unbookable test entries`() {
        val expired = TourSummaryDto(
            id = 90L,
            tourCode = "TOUR-EXP",
            name = "Expired",
            tourType = "DAY_TOUR",
            availableDeparturesCount = 0,
            totalRemainingSlots = 0,
            status = "ACTIVE"
        )
        val valid = TourSummaryDto(
            id = 1L,
            tourCode = "TOUR-DL-1D",
            name = "Đà Lạt 1 Ngày",
            tourType = "DAY_TOUR",
            availableDeparturesCount = 2,
            totalRemainingSlots = 20,
            status = "ACTIVE"
        )
        val filtered = TravelDiscoveryPolicy.filterDisplayableTours(listOf(expired, valid))
        assertEquals(listOf(1L), filtered.map { it.id })
    }

    @Test
    fun `mergeUniquePosts deduplicates combined response cleanly`() {
        val p1 = samplePosts().first()
        val page = TravelPageResponse(
            destinationMode = false,
            destination = "",
            destinationLabel = "",
            guidePosts = listOf(p1),
            attractionPosts = listOf(p1),
            essentialPosts = emptyList()
        )
        assertEquals(1, TravelDiscoveryPolicy.mergeUniquePosts(page).size)
    }
}
