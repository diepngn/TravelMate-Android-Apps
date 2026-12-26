package com.travelmate.arnav.domain.model

import kotlin.math.abs

enum class ArDestinationCategory(val priorityRank: Int) {
    CURRENTLY_VIEWED(0),
    UPCOMING_BOOKING(1),
    ACCOMMODATION(2),
    TOUR_MEETING_POINT(3)
}

/**
 * Mô hình điểm đến AR chuẩn hóa độc lập UI, dùng chung cho Customer App và Partner App sau này.
 */
data class ArDestination(
    val destinationType: String,
    val destinationId: Long,
    val name: String,
    val subtitle: String? = null,
    val city: String? = null,
    val address: String? = null,
    val thumbnailPath: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isEntrancePin: Boolean = false,
    val coordinateVerified: Boolean = false,
    val category: ArDestinationCategory = ArDestinationCategory.ACCOMMODATION,
    val badgeLabel: String? = null
) {
    val stableKey: String
        get() = "${destinationType.uppercase()}:$destinationId"

    fun hasNavigableCoordinates(): Boolean {
        if (!coordinateVerified) return false
        val lat = latitude ?: return false
        val lng = longitude ?: return false
        if (!lat.isFinite() || !lng.isFinite()) return false
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return false
        if (abs(lat) < 1e-7 && abs(lng) < 1e-7) return false
        return true
    }
}

/**
 * Gộp trùng lặp, sắp xếp ưu tiên ngữ cảnh (đang xem -> đặt chỗ sắp tới -> danh sách hệ thống có tọa độ)
 * và lọc theo từ khóa hoặc trạng thái xác thực tọa độ. Pure Kotlin để Unit Test 100% trên JVM.
 */
object ArDestinationSorter {

    fun prioritizeAndFilter(
        rawItems: List<ArDestination>,
        keyword: String = "",
        onlyVerified: Boolean = false
    ): List<ArDestination> {
        val merged = linkedMapOf<String, ArDestination>()

        for (item in rawItems) {
            val existing = merged[item.stableKey]
            if (existing == null) {
                merged[item.stableKey] = item
            } else {
                merged[item.stableKey] = mergeDuplicate(existing, item)
            }
        }

        val cleanQuery = keyword.trim().lowercase()
        return merged.values
            .asSequence()
            .filter { dest ->
                !onlyVerified || dest.hasNavigableCoordinates()
            }
            .filter { dest ->
                if (cleanQuery.isEmpty()) {
                    true
                } else {
                    listOfNotNull(dest.name, dest.city, dest.address, dest.subtitle, dest.badgeLabel)
                        .any { it.lowercase().contains(cleanQuery) }
                }
            }
            .sortedWith(
                compareBy<ArDestination>(
                    { if (it.category == ArDestinationCategory.CURRENTLY_VIEWED) 0 else 1 },
                    { it.category.priorityRank },
                    { if (it.hasNavigableCoordinates()) 0 else 1 },
                    { it.name.lowercase() },
                    { it.destinationId }
                )
            )
            .toList()
    }

    private fun mergeDuplicate(first: ArDestination, second: ArDestination): ArDestination {
        val primary = if (first.category.priorityRank <= second.category.priorityRank) first else second
        val secondary = if (primary === first) second else first

        val preferredGeo = if (primary.hasNavigableCoordinates()) primary else secondary
        return primary.copy(
            latitude = preferredGeo.latitude ?: primary.latitude,
            longitude = preferredGeo.longitude ?: primary.longitude,
            isEntrancePin = preferredGeo.isEntrancePin,
            coordinateVerified = primary.coordinateVerified || secondary.coordinateVerified,
            subtitle = primary.subtitle ?: secondary.subtitle,
            city = primary.city ?: secondary.city,
            address = primary.address ?: secondary.address,
            thumbnailPath = primary.thumbnailPath ?: secondary.thumbnailPath
        )
    }
}
