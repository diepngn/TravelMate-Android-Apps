package com.travelmate.arnav.geo

import com.travelmate.arnav.domain.model.EnuVector
import com.travelmate.arnav.domain.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GeoMathTest {

    // Khu vực thực tế Dĩ An quanh MyHome DiAn Hotel (#66)
    private val origin = GeoPoint(10.901828, 106.753268, elevationMeters = 31.0)
    private val destination = GeoPoint(10.903438, 106.755435, elevationMeters = 31.5)

    @Test
    fun `toLocalEnu matches haversine horizontal distance accurately within 500m`() {
        val enu = GeoMath.toLocalEnu(origin, destination)
        val haversine = GeoMath.haversineDistanceMeters(origin, destination)

        assertTrue("Dest phải ở hướng Đông (+E)", enu.eastMeters > 200.0)
        assertTrue("Dest phải ở hướng Bắc (+N)", enu.northMeters > 150.0)
        assertEquals(0.5, enu.upMeters, 0.05)

        val enuDist = enu.horizontalDistanceMeters()
        assertEquals(haversine, enuDist, 1.5)
    }

    @Test
    fun `toLocalEnu and enuToGeoPoint roundtrip within millimeters`() {
        val enu = EnuVector(eastMeters = 125.4, northMeters = -84.2, upMeters = 1.8)
        val shifted = GeoMath.enuToGeoPoint(origin, enu)
        val back = GeoMath.toLocalEnu(origin, shifted)

        assertEquals(125.4, back.eastMeters, 0.02)
        assertEquals(-84.2, back.northMeters, 0.02)
        assertEquals(1.8, back.upMeters, 0.02)

        val eus = back.toArCoreEus()
        assertEquals(125.4f, eus.first, 0.05f)
        assertEquals(1.8f, eus.second, 0.05f)
        assertEquals(84.2f, eus.third, 0.05f) // ARCore Z+ = Nam = -Bắc
    }

    @Test
    fun `bearing and shortestAngleDelta follow clockwise north convention`() {
        val north = GeoMath.enuToGeoPoint(origin, EnuVector(0.0, 100.0))
        val east = GeoMath.enuToGeoPoint(origin, EnuVector(100.0, 0.0))
        val south = GeoMath.enuToGeoPoint(origin, EnuVector(0.0, -100.0))
        val west = GeoMath.enuToGeoPoint(origin, EnuVector(-100.0, 0.0))

        assertEquals(0.0, GeoMath.bearingDegrees(origin, north), 0.5)
        assertEquals(90.0, GeoMath.bearingDegrees(origin, east), 0.5)
        assertEquals(180.0, GeoMath.bearingDegrees(origin, south), 0.5)
        assertEquals(270.0, GeoMath.bearingDegrees(origin, west), 0.5)

        assertEquals(20.0, GeoMath.shortestAngleDeltaDegrees(350.0, 10.0), 1e-6)
        assertEquals(-20.0, GeoMath.shortestAngleDeltaDegrees(10.0, 350.0), 1e-6)
        assertEquals(180.0, abs(GeoMath.shortestAngleDeltaDegrees(0.0, 180.0)), 1e-6)
    }

    @Test
    fun `segment projection snaps orthogonally and clamps endpoints`() {
        val a = EnuVector(0.0, 0.0)
        val b = EnuVector(100.0, 0.0)

        val mid = GeoMath.projectPointOntoSegmentEnu(EnuVector(40.0, 12.0), a, b)
        assertEquals(0.4, mid.fractionT, 1e-6)
        assertEquals(12.0, mid.horizontalDistanceMeters, 1e-6)
        assertEquals(40.0, mid.closestPoint.eastMeters, 1e-6)

        val pastEnd = GeoMath.projectPointOntoSegmentEnu(EnuVector(120.0, 0.0), a, b)
        assertEquals(1.0, pastEnd.fractionT, 1e-6)
        assertEquals(20.0, pastEnd.horizontalDistanceMeters, 1e-6)
    }
}
