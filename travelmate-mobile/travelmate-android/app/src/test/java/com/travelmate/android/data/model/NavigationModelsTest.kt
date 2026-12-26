package com.travelmate.android.data.model

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationModelsTest {

    private val gson = Gson()

    @Test
    fun `accommodation summary defaults to unverified when json omits coordinate fields`() {
        val json = """
            {
              "id": 1,
              "name": "LATA Hotel",
              "address": "Da Lat",
              "city": "Da Lat",
              "description": "Nice",
              "propertyType": "HOTEL",
              "thumbnailUrl": "/img.jpg",
              "rating": 9.2,
              "reviewCount": 12,
              "minPrice": 850000
            }
        """.trimIndent()

        val parsed = gson.fromJson(json, AccommodationSummary::class.java)
        assertNull(parsed.latitude)
        assertNull(parsed.longitude)
        assertFalse(parsed.coordinateVerified)
        assertFalse(parsed.hasVerifiedCoordinates())
    }

    @Test
    fun `ar destination prefers entrance coordinates when verified`() {
        val dest = ArDestinationItemDto(
            destinationType = "ACCOMMODATION",
            destinationId = 8L,
            name = "Vinpearl Resort",
            latitude = 12.2165,
            longitude = 109.2421,
            entranceLatitude = 12.2150,
            entranceLongitude = 109.2398,
            coordinateVerified = true
        )

        assertTrue(dest.hasVerifiedCoordinates())
        assertEquals(12.2150, dest.resolveNavigationLatitude()!!, 1e-6)
        assertEquals(109.2398, dest.resolveNavigationLongitude()!!, 1e-6)
    }

    @Test
    fun `rejects zero-zero null island or unverified coordinates`() {
        val unverified = AccommodationSummary(
            id = 2L,
            name = "Test Hotel",
            address = null,
            city = "Da Lat",
            description = null,
            propertyType = "HOTEL",
            thumbnailUrl = null,
            rating = null,
            reviewCount = null,
            minPrice = null,
            latitude = 11.94,
            longitude = 108.45,
            coordinateVerified = false
        )
        assertFalse(unverified.hasVerifiedCoordinates())

        val nullIsland = BookingSummary(
            id = 5L,
            bookingCode = "BK-05",
            accommodationId = 2L,
            accommodationName = "Test Hotel",
            accommodationCity = "Da Lat",
            roomId = 10L,
            roomName = "Deluxe",
            checkIn = "2026-12-20",
            checkOut = "2026-12-21",
            adults = 2,
            children = 0,
            roomQuantity = 1,
            totalAmount = 1000000.0,
            paidAmount = 300000.0,
            remainingAmount = 700000.0,
            paymentOption = "DEPOSIT_30",
            bookingStatus = "CONFIRMED",
            paymentStatus = "PAID",
            reviewed = false,
            accommodationLatitude = 0.0,
            accommodationLongitude = 0.0,
            accommodationCoordinateVerified = true
        )
        assertFalse(nullIsland.hasVerifiedAccommodationCoordinates())
    }

    @Test
    fun `parses normalized provider-agnostic walking route response without google polyline`() {
        val json = """
            {
              "destinationType": "ACCOMMODATION",
              "destinationId": 66,
              "destinationName": "MyHome DiAn Hotel",
              "destinationLatitude": 10.903438,
              "destinationLongitude": 106.755435,
              "distanceMeters": 236,
              "durationSeconds": 169,
              "ascentMeters": 1.6,
              "descentMeters": 0.0,
              "coordinates": [
                { "latitude": 10.902000, "longitude": 106.754000, "elevationMeters": 18.5 },
                { "latitude": 10.903438, "longitude": 106.755435, "elevationMeters": 20.1 }
              ],
              "warnings": ["Chú ý quan sát thực tế"],
              "steps": [
                {
                  "distanceMeters": 236,
                  "durationSeconds": 169,
                  "instruction": "Turn right onto Nguyễn Trãi",
                  "maneuver": "TURN_RIGHT",
                  "streetName": "Nguyễn Trãi",
                  "startLatitude": 10.902000,
                  "startLongitude": 106.754000,
                  "endLatitude": 10.903438,
                  "endLongitude": 106.755435,
                  "wayPointStartIndex": 0,
                  "wayPointEndIndex": 1
                }
              ],
              "provider": "OPENROUTESERVICE",
              "attribution": "openrouteservice.org | OpenStreetMap contributors",
              "cached": false
            }
        """.trimIndent()

        val route = gson.fromJson(json, WalkingRouteResponse::class.java)
        assertTrue(route.hasValidRouteGeometry())
        assertEquals("OPENROUTESERVICE", route.provider)
        assertEquals(236, route.distanceMeters)
        assertEquals(2, route.coordinates.size)
        assertEquals(18.5, route.coordinates[0].elevationMeters!!, 1e-4)
        assertEquals("TURN_RIGHT", route.steps[0].maneuver)
        assertEquals("Nguyễn Trãi", route.steps[0].streetName)
        assertEquals(1, route.steps[0].wayPointEndIndex)
        assertTrue(route.attribution!!.contains("OpenStreetMap"))
    }
}
