package com.travelmate.android

/**
 * Quy tắc cấu trúc & chọn tab cho thanh điều hướng 5 mục của Customer App:
 *   Trang chủ | Lưu trú | Tour | Cẩm nang | Đơn đặt
 */
data class CustomerBottomTabSpec(
    val id: String,
    val label: String,
    val defaultRoute: String,
    val baseRoutePattern: String
)

object CustomerNavigationPolicy {
    val bottomTabs: List<CustomerBottomTabSpec> = listOf(
        CustomerBottomTabSpec(
            id = "home",
            label = "Trang chủ",
            defaultRoute = "home",
            baseRoutePattern = "home"
        ),
        CustomerBottomTabSpec(
            id = "stays",
            label = "Lưu trú",
            defaultRoute = "search?type=ALL&keyword=",
            baseRoutePattern = "search?type={type}&keyword={keyword}"
        ),
        CustomerBottomTabSpec(
            id = "tours",
            label = "Tour",
            defaultRoute = "tours?keyword=&tourType=ALL",
            baseRoutePattern = "tours?keyword={keyword}&tourType={tourType}"
        ),
        CustomerBottomTabSpec(
            id = "travel",
            label = "Cẩm nang",
            defaultRoute = "travel",
            baseRoutePattern = "travel"
        ),
        CustomerBottomTabSpec(
            id = "bookings",
            label = "Đơn đặt",
            defaultRoute = "my-bookings",
            baseRoutePattern = "my-bookings"
        )
    )

    fun isTourSectionRoute(route: String?): Boolean {
        if (route.isNullOrBlank()) return false
        return route.startsWith("tours") ||
            route.startsWith("tour/") ||
            route.startsWith("tour-booking/")
    }

    fun isTabSelected(tabId: String, currentRoute: String?): Boolean {
        val r = currentRoute ?: return tabId == "home"
        return when (tabId) {
            "home" -> r == "home"
            "stays" -> r.startsWith("search")
            "tours" -> isTourSectionRoute(r)
            "travel" -> r == "travel" || r.startsWith("travel/")
            "bookings" -> r == "my-bookings"
            else -> false
        }
    }

    fun shouldShowBottomBar(currentRoute: String?): Boolean {
        val r = currentRoute ?: return false
        return r == "home" ||
            r.startsWith("search") ||
            isTourSectionRoute(r) ||
            r == "travel" ||
            r == "my-bookings"
    }

    fun shouldShowFloatingActions(currentRoute: String?): Boolean {
        val r = currentRoute ?: return false
        return r == "home" ||
            r.startsWith("search") ||
            r.startsWith("tours") ||
            r == "travel" ||
            r == "my-bookings" ||
            r.startsWith("detail/")
    }
}
