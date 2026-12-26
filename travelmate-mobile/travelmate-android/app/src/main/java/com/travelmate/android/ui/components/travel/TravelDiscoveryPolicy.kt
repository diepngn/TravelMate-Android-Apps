package com.travelmate.android.ui.components.travel

import com.travelmate.android.data.model.DestinationDto
import com.travelmate.android.data.model.HomeResponse
import com.travelmate.android.data.model.TourSummaryDto
import com.travelmate.android.data.model.TravelPageResponse
import com.travelmate.android.data.model.TravelPostDto
import java.text.Normalizer
import java.util.Locale

data class TravelCategoryChipSpec(
    val code: String,
    val label: String,
    val fullLabel: String
)

data class PopularDestinationSpec(
    val slug: String,
    val name: String,
    val imagePath: String?,
    val postCount: Int
)

data class CleanArticleContent(
    val summary: String?,
    val paragraphs: List<String>
)

/**
 * Logic thuần cho phân hệ Khám phá & Cẩm nang du lịch:
 * - Chỉ tạo bộ lọc danh mục dựa trên metadata thực tế của Backend (không gắn nhãn/bộ lọc giả).
 * - Lựa chọn bài khám phá nổi bật nhất quán theo dữ liệu thực khi Backend chưa có cờ featured.
 * - Ghép danh sách điểm đến hợp lệ với ảnh đúng điểm đến (tránh lệch ảnh Hue cho Hội An, VT cho Phú Quốc).
 * - Tách bỏ câu giải thích kỹ thuật về bản tóm tắt khỏi nội dung chính để thay bằng hàng Nguồn tham khảo.
 */
object TravelDiscoveryPolicy {

    private val viLocale = Locale("vi", "VN")
    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val technicalDisclaimerRegex = Regex(
        """TravelMate\s+lưu\s+bản\s+tóm\s+tắt\s+tự\s+biên\s+soạn\s+và\s+dẫn\s+link\s+nguồn\s+thật\s+để\s+người\s+dùng\s+đọc\s+thêm\.?""",
        RegexOption.IGNORE_CASE
    )

    private val destinationAliasMap: Map<String, List<String>> = mapOf(
        "quang-ninh" to listOf("ha long", "bai tu long", "quangninh"),
        "ho-chi-minh" to listOf("sai gon", "saigon", "tphcm", "tp hcm", "hcm"),
        "da-lat" to listOf("dalat", "lam dong"),
        "phu-quoc" to listOf("phuquoc", "dao ngoc", "kien giang"),
        "nha-trang" to listOf("nhatrang", "khanh hoa"),
        "da-nang" to listOf("danang"),
        "hoi-an" to listOf("hoian", "quang nam"),
        "sa-pa" to listOf("sapa", "fansipan"),
        "ha-giang" to listOf("hagiang"),
        "mui-ne" to listOf("muine", "phan thiet", "binh thuan"),
        "vung-tau" to listOf("vungtau", "ba ria"),
        "ha-noi" to listOf("hanoi"),
        "ninh-binh" to listOf("ninhbinh", "trang an", "tam coc"),
        "can-tho" to listOf("cantho", "cai rang"),
        "son-la" to listOf("sonla", "moc chau", "ta xua"),
        "yen-bai" to listOf("yenbai", "thac ba"),
        "lao-cai" to listOf("laocai")
    )

    // Các ảnh destination bị dùng chéo vùng trong TravelContentInitializer cần ưu tiên thay bằng ảnh đúng từ TravelPost
    private val mismatchedDestinationAssetBySlug: Map<String, String> = mapOf(
        "hoi-an" to "/media/destinations/demo/mientrung-hue.jpg",
        "phu-quoc" to "/media/destinations/demo/miennam-vt.jpg"
    )

    fun mergeUniquePosts(page: TravelPageResponse?): List<TravelPostDto> {
        if (page == null) return emptyList()
        val combined = if (page.destinationMode && page.destinationPosts.isNotEmpty()) {
            page.destinationPosts
        } else {
            page.guidePosts + page.attractionPosts + page.essentialPosts + page.destinationPosts
        }
        val byId = LinkedHashMap<Long, TravelPostDto>()
        combined.forEach { post ->
            if (!byId.containsKey(post.id)) {
                byId[post.id] = post
            }
        }
        return byId.values.sortedWith(
            compareByDescending<TravelPostDto> { it.createdAt.orEmpty() }
                .thenByDescending { it.id }
        )
    }

    /**
     * Chỉ sinh chip danh mục dựa trên `category` thực tế từ Backend (`GUIDE`, `ATTRACTION`, `ESSENTIAL`).
     */
    fun extractAvailableCategories(posts: List<TravelPostDto>): List<TravelCategoryChipSpec> {
        val result = mutableListOf(
            TravelCategoryChipSpec(code = "ALL", label = "Tất cả", fullLabel = "Tất cả")
        )
        val presentCodes = posts.mapNotNull { it.category?.trim()?.uppercase(Locale.US)?.takeIf { c -> c.isNotEmpty() } }
            .distinct()
        val orderedKnown = listOf("GUIDE", "ATTRACTION", "ESSENTIAL")
        val sortedCodes = orderedKnown.filter { it in presentCodes } +
            presentCodes.filter { it !in orderedKnown }

        for (code in sortedCodes) {
            val rawDisplay = posts.firstOrNull {
                it.category.equals(code, ignoreCase = true)
            }?.categoryDisplay?.trim()?.takeIf { it.isNotEmpty() }

            val spec = when (code) {
                "GUIDE" -> TravelCategoryChipSpec(code, "Cẩm nang", rawDisplay ?: "Cẩm nang")
                "ATTRACTION" -> TravelCategoryChipSpec(code, "Tham quan", rawDisplay ?: "Địa điểm tham quan")
                "ESSENTIAL" -> TravelCategoryChipSpec(code, "Cần thiết", rawDisplay ?: "Cần thiết")
                else -> TravelCategoryChipSpec(code, rawDisplay ?: code, rawDisplay ?: code)
            }
            result += spec
        }
        return result
    }

    /**
     * Quy tắc chọn bài viết Khám phá nổi bật nhất quán khi Backend chưa có cờ featured:
     * ưu tiên bài có ảnh hợp lệ, thuộc nhóm GUIDE/ATTRACTION và mới nhất (createdAt desc, id desc).
     */
    fun pickFeaturedPost(posts: List<TravelPostDto>): TravelPostDto? {
        if (posts.isEmpty()) return null
        return posts.sortedWith(
            compareByDescending<TravelPostDto> { !it.thumbnailUrl.isNullOrBlank() }
                .thenByDescending {
                    val cat = it.category?.uppercase(Locale.US)
                    cat == "GUIDE" || cat == "ATTRACTION"
                }
                .thenByDescending { it.createdAt.orEmpty() }
                .thenByDescending { it.id }
        ).firstOrNull()
    }

    /**
     * Xây dựng danh sách điểm đến nổi bật có bài viết hợp lệ trong hệ thống,
     * đảm bảo ảnh mỗi card khớp chính xác điểm đến.
     */
    fun buildPopularDestinations(
        home: HomeResponse?,
        posts: List<TravelPostDto>
    ): List<PopularDestinationSpec> {
        val postsBySlug = posts
            .filter { !it.destinationSlug.isNullOrBlank() || !it.destinationName.isNullOrBlank() }
            .groupBy { normalizeSlug(it.destinationSlug ?: it.destinationName.orEmpty()) }

        val orderedSlugs = LinkedHashSet<String>()
        val destDtoBySlug = LinkedHashMap<String, DestinationDto>()

        if (home != null) {
            val allHomeDests = home.centralDestinations + home.northDestinations + home.southDestinations
            allHomeDests.forEach { d ->
                val slug = normalizeSlug(d.slug ?: d.name)
                if (slug.isNotEmpty()) {
                    destDtoBySlug.putIfAbsent(slug, d)
                    if (postsBySlug[slug]?.isNotEmpty() == true) {
                        orderedSlugs += slug
                    }
                }
            }
        }
        postsBySlug.keys.forEach { slug ->
            if (slug.isNotEmpty()) orderedSlugs += slug
        }

        return orderedSlugs.mapNotNull { slug ->
            val matchingPosts = postsBySlug[slug].orEmpty()
            if (matchingPosts.isEmpty()) return@mapNotNull null

            val homeDest = destDtoBySlug[slug]
            val preferredPost = matchingPosts.firstOrNull {
                it.category.equals("GUIDE", ignoreCase = true) && !it.thumbnailUrl.isNullOrBlank()
            } ?: matchingPosts.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }

            val rawHomeImg = homeDest?.imageUrl?.trim()?.takeIf { it.isNotEmpty() }
            val knownBadHomeImg = mismatchedDestinationAssetBySlug[slug]
            val safeHomeImg = if (rawHomeImg != null && rawHomeImg.equals(knownBadHomeImg, ignoreCase = true)) {
                null
            } else {
                rawHomeImg
            }

            val resolvedImg = preferredPost?.thumbnailUrl?.trim()?.takeIf { it.isNotEmpty() } ?: safeHomeImg
            val name = homeDest?.name?.takeIf { it.isNotBlank() }
                ?: matchingPosts.firstNotNullOfOrNull { it.destinationName?.takeIf { n -> n.isNotBlank() } }
                ?: return@mapNotNull null

            PopularDestinationSpec(
                slug = slug,
                name = name,
                imagePath = resolvedImg,
                postCount = matchingPosts.size
            )
        }
    }

    fun filterPosts(
        posts: List<TravelPostDto>,
        keyword: String,
        selectedCategoryCode: String,
        selectedDestinationSlug: String?
    ): List<TravelPostDto> {
        val catCode = selectedCategoryCode.trim().uppercase(Locale.US)
        val destSlug = selectedDestinationSlug?.trim()?.takeIf { it.isNotEmpty() }?.let(::normalizeSlug)
        val queryNorm = normalizeText(keyword)

        return posts.filter { post ->
            val categoryMatch = catCode.isEmpty() || catCode == "ALL" ||
                post.category.equals(catCode, ignoreCase = true)

            val postSlug = normalizeSlug(post.destinationSlug ?: post.destinationName.orEmpty())
            val destinationMatch = destSlug == null || postSlug == destSlug

            val queryMatch = if (queryNorm.isEmpty()) {
                true
            } else {
                val searchable = listOfNotNull(
                    post.title,
                    post.destinationName,
                    post.destinationSlug,
                    post.summary,
                    post.categoryDisplay
                ).joinToString(" ").let(::normalizeText)
                val aliases = destinationAliasMap[postSlug].orEmpty()
                searchable.contains(queryNorm) ||
                    aliases.any { alias -> alias.contains(queryNorm) || queryNorm.contains(alias) }
            }

            categoryMatch && destinationMatch && queryMatch
        }
    }

    fun buildCleanArticleContent(post: TravelPostDto): CleanArticleContent {
        val rawSummary = post.summary?.trim()?.takeIf { it.isNotEmpty() }
        val rawContent = post.content?.trim().orEmpty()
        val strippedContent = technicalDisclaimerRegex.replace(rawContent, "").trim()

        val paragraphs = strippedContent
            .split(Regex("""\r?\n\s*\r?\n+"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val normSummary = rawSummary?.let(::normalizeText).orEmpty()
        val normBody = normalizeText(paragraphs.joinToString(" "))
        val deduplicatedSummary = when {
            rawSummary == null -> null
            normBody.isNotEmpty() && normSummary == normBody -> null
            else -> rawSummary
        }

        return CleanArticleContent(
            summary = deduplicatedSummary,
            paragraphs = paragraphs
        )
    }

    fun hasValidHttpUrl(rawUrl: String?): Boolean {
        val trimmed = rawUrl?.trim()?.lowercase(Locale.US) ?: return false
        return trimmed.startsWith("https://") || trimmed.startsWith("http://")
    }

    fun formatSourceLabel(sourceName: String?, sourceUrl: String?): String {
        val explicit = sourceName?.trim()?.takeIf { it.isNotEmpty() }
        if (explicit != null) return explicit
        val cleanUrl = sourceUrl?.trim().orEmpty()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
        val host = cleanUrl.substringBefore('/').trim()
        return host.ifEmpty { "Nguồn tham khảo" }
    }

    fun filterDisplayableTours(tours: List<TourSummaryDto>, limit: Int = 6): List<TourSummaryDto> {
        val activeBookable = tours.filter { it.availableDeparturesCount > 0 && it.totalRemainingSlots > 0 }
        val sorted = if (activeBookable.isNotEmpty()) {
            activeBookable
        } else {
            tours.filter { it.status.isNullOrBlank() || it.status.equals("ACTIVE", ignoreCase = true) }
        }
        return sorted.take(limit)
    }

    fun normalizeSlug(input: String): String =
        normalizeText(input).replace(Regex("""[^a-z0-9]+"""), "-").trim('-')

    fun normalizeText(input: String): String {
        val replacedD = input.replace('đ', 'd').replace('Đ', 'D')
        val decomposed = Normalizer.normalize(replacedD, Normalizer.Form.NFD)
        return diacriticsRegex.replace(decomposed, "")
            .lowercase(viLocale)
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
