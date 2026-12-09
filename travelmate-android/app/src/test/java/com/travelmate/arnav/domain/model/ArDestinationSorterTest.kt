package com.travelmate.arnav.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArDestinationSorterTest {

    @Test
    fun `prioritizes currently viewed then upcoming booking then verified system items`() {
        val unverifiedHotel = ArDestination(
            destinationType = "ACCOMMODATION",
            destinationId = 1L,
            name = "A Unverified Hotel",
            coordinateVerified = false
        )
        val verifiedHotel = ArDestination(
            destinationType = "ACCOMMODATION",
            destinationId = 66L,
            name = "MyHome DiAn Hotel",
            city = "Dĩ An",
            latitude = 10.903438,
            longitude = 106.75543493804942,
            coordinateVerified = true,
            category = ArDestinationCategory.ACCOMMODATION
        )
        val bookingHotel = ArDestination(
            destinationType = "ACCOMMODATION",
            destinationId = 20L,
            name = "Booked Villa",
            latitude = 11.94,
            longitude = 108.44,
            coordinateVerified = true,
            category = ArDestinationCategory.UPCOMING_BOOKING,
            badgeLabel = "Đơn sắp tới • TM-20"
        )
        val viewingUnverified = ArDestination(
            destinationType = "ACCOMMODATION",
            destinationId = 2L,
            name = "Currently Viewing Hotel",
            coordinateVerified = false,
            category = ArDestinationCategory.CURRENTLY_VIEWED,
            badgeLabel = "Đang xem"
        )

        val sorted = ArDestinationSorter.prioritizeAndFilter(
            rawItems = listOf(unverifiedHotel, verifiedHotel, bookingHotel, viewingUnverified)
        )

        assertEquals(listOf(2L, 20L, 66L, 1L), sorted.map { it.destinationId })
    }

    @Test
    fun `merges duplicate destination preserving higher priority badge and valid coordinates`() {
        val viewedWithoutGeo = ArDestination(
            destinationType = "ACCOMMODATION",
            destinationId = 66L,
            name = "MyHome DiAn Hotel",
            coordinateVerified = false,
            category = ArDestinationCategory.CURRENTLY_VIEWED,
            badgeLabel = "Đang xem"
        )
        val catalogWithGeo = ArDestination(
            destinationType = "ACCOMMODATION",
            destinationId = 66L,
            name = "MyHome DiAn Hotel",
            city = "Dĩ An",
            latitude = 10.903438,
            longitude = 106.75543493804942,
            coordinateVerified = true,
            category = ArDestinationCategory.ACCOMMODATION
        )

        val merged = ArDestinationSorter.prioritizeAndFilter(listOf(viewedWithoutGeo, catalogWithGeo))

        assertEquals(1, merged.size)
        val item = merged.first()
        assertEquals("Đang xem", item.badgeLabel)
        assertEquals(ArDestinationCategory.CURRENTLY_VIEWED, item.category)
        assertTrue(item.hasNavigableCoordinates())
        assertEquals(10.903438, item.latitude ?: 0.0, 1e-6)
    }

    @Test
    fun `filters by keyword and verified flag while rejecting null island coordinates`() {
        val valid = ArDestination(
            destinationType = "ACCOMMODATION",
            destinationId = 66L,
            name = "MyHome DiAn Hotel",
            city = "Dĩ An",
            address = "172 Nguyễn Trãi",
            latitude = 10.903438,
            longitude = 106.75543493804942,
            coordinateVerified = true
        )
        val nullIsland = ArDestination(
            destinationType = "ACCOMMODATION",
            destinationId = 99L,
            name = "Zero DiAn Resort",
            city = "Dĩ An",
            latitude = 0.0,
            longitude = 0.0,
            coordinateVerified = true
        )

        assertFalse(nullIsland.hasNavigableCoordinates())
        val filtered = ArDestinationSorter.prioritizeAndFilter(
            rawItems = listOf(valid, nullIsland),
            keyword = "dĩ an",
            onlyVerified = true
        )
        assertEquals(listOf(66L), filtered.map { it.destinationId })
    }
}
