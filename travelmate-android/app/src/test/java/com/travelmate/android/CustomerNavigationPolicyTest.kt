package com.travelmate.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerNavigationPolicyTest {

    @Test
    fun `bottom navigation contains exact 5 tabs without account tab`() {
        val tabs = CustomerNavigationPolicy.bottomTabs
        assertEquals(5, tabs.size)
        assertEquals(
            listOf("Trang chủ", "Lưu trú", "Tour", "Cẩm nang", "Đơn đặt"),
            tabs.map { it.label }
        )
        assertFalse(tabs.any { it.label == "Tài khoản" || it.id == "profile" })
        assertEquals(2, tabs.indexOfFirst { it.id == "tours" })
    }

    @Test
    fun `tour bottom tab stays selected across tour sub-screens while keeping bottom bar visible`() {
        val tourRoutes = listOf(
            "tours?keyword=&tourType=ALL",
            "tours?keyword=%C4%90%C3%A0%20L%E1%BA%A1t",
            "tour/12",
            "tour-booking/12?departureId=5&linkedBookingId=0"
        )
        for (route in tourRoutes) {
            assertTrue("Expected Tour selected for $route", CustomerNavigationPolicy.isTabSelected("tours", route))
            assertTrue("Expected bottom bar visible for $route", CustomerNavigationPolicy.shouldShowBottomBar(route))
            assertFalse(CustomerNavigationPolicy.isTabSelected("home", route))
        }
    }

    @Test
    fun `profile login and detail screens hide bottom navigation bar cleanly`() {
        assertFalse(CustomerNavigationPolicy.shouldShowBottomBar("profile"))
        assertFalse(CustomerNavigationPolicy.shouldShowBottomBar("login"))
        assertFalse(CustomerNavigationPolicy.shouldShowBottomBar("detail/42"))
        assertFalse(CustomerNavigationPolicy.shouldShowBottomBar("travel/post/23"))
        assertFalse(CustomerNavigationPolicy.shouldShowBottomBar("trip-order/9"))

        // AR + Chatbot FABs stay on all 5 primary tabs and detail screen, without blocking Tour booking or article CTA buttons
        assertTrue(CustomerNavigationPolicy.shouldShowFloatingActions("tours?keyword=&tourType=ALL"))
        assertTrue(CustomerNavigationPolicy.shouldShowFloatingActions("travel"))
        assertTrue(CustomerNavigationPolicy.shouldShowFloatingActions("detail/42"))
        assertFalse(CustomerNavigationPolicy.shouldShowFloatingActions("travel/post/23"))
        assertFalse(CustomerNavigationPolicy.shouldShowFloatingActions("tour/12"))
        assertTrue(CustomerNavigationPolicy.isTabSelected("travel", "travel/post/23"))
        assertFalse(CustomerNavigationPolicy.shouldShowFloatingActions("tour-booking/12?departureId=5&linkedBookingId=0"))
        assertFalse(CustomerNavigationPolicy.shouldShowFloatingActions("profile"))
        assertFalse(CustomerNavigationPolicy.shouldShowFloatingActions("login"))
        assertFalse(CustomerNavigationPolicy.shouldShowBottomBar("forgot-password?email=test%40travelmate.vn"))
        assertFalse(CustomerNavigationPolicy.shouldShowFloatingActions("forgot-password?email=test%40travelmate.vn"))
    }

    @Test
    fun `transient payment and checkout routes never save tab back stack state`() {
        assertFalse(CustomerNavigationPolicy.canSaveTabStateFrom(null))
        assertFalse(CustomerNavigationPolicy.canSaveTabStateFrom(""))
        assertFalse(CustomerNavigationPolicy.canSaveTabStateFrom("payment-result?txnRef=TMTRP-9B49AB&orderType=TRIP_ORDER"))
        assertFalse(CustomerNavigationPolicy.canSaveTabStateFrom("tour-booking/12?departureId=5&linkedBookingId=0"))
        assertFalse(CustomerNavigationPolicy.canSaveTabStateFrom("booking/4/Deluxe/Hotel/HOTEL/1200000/2026-12-28/2026-12-29"))
        assertFalse(CustomerNavigationPolicy.canSaveTabStateFrom("trip-order/404"))
        assertFalse(CustomerNavigationPolicy.canSaveTabStateFrom("booking-detail/88"))
        assertFalse(CustomerNavigationPolicy.canSaveTabStateFrom("login"))

        assertTrue(CustomerNavigationPolicy.canSaveTabStateFrom("home"))
        assertTrue(CustomerNavigationPolicy.canSaveTabStateFrom("search?type=ALL&keyword="))
        assertTrue(CustomerNavigationPolicy.canSaveTabStateFrom("tours?keyword=&tourType=ALL"))
        assertTrue(CustomerNavigationPolicy.canSaveTabStateFrom("tour/12"))
        assertTrue(CustomerNavigationPolicy.canSaveTabStateFrom("travel"))
        assertTrue(CustomerNavigationPolicy.canSaveTabStateFrom("my-bookings"))
    }
}
