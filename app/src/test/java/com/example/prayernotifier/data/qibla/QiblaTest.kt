package com.example.prayernotifier.data.qibla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QiblaTest {

    //region bearingDegrees — known qibla bearings, clockwise from true north

    @Test fun `Algiers faces east-southeast`() {
        assertEquals(105.4, Qibla.bearingDegrees(36.75, 3.06), 0.15)
    }

    @Test fun `London faces east-southeast`() {
        assertEquals(119.0, Qibla.bearingDegrees(51.5074, -0.1278), 0.15)
    }

    @Test fun `New York faces northeast`() {
        assertEquals(58.5, Qibla.bearingDegrees(40.7128, -74.0060), 0.15)
    }

    @Test fun `Yogyakarta faces west-northwest, not its atan mirror`() {
        // atan of the same parts gives ~115°; the quadrant matters and
        // the true great-circle bearing is ~295°.
        assertEquals(294.7, Qibla.bearingDegrees(-7.801389, 110.364444), 0.15)
    }

    @Test fun `Sydney faces just north of west`() {
        assertEquals(277.5, Qibla.bearingDegrees(-33.8688, 151.2093), 0.15)
    }

    @Test fun `San Francisco faces north over the pole`() {
        assertEquals(18.8, Qibla.bearingDegrees(37.7749, -122.4194), 0.15)
    }

    @Test fun `bearing stays in 0 to 360 everywhere`() {
        for ((lat, lng) in listOf(
            0.0 to 0.0, -45.0 to 170.0, 80.0 to -150.0, -80.0 to 45.0, 21.0 to 39.0
        )) {
            val bearing = Qibla.bearingDegrees(lat, lng)
            assertTrue("$lat,$lng -> $bearing", bearing in 0.0..360.0)
        }
    }

    //endregion

    //region distanceKm

    @Test fun `London to the Kaaba is about 4,800 km`() {
        assertEquals(4794.0, Qibla.distanceKm(51.5074, -0.1278), 3.0)
    }

    @Test fun `Algiers to the Kaaba is about 3,900 km`() {
        assertEquals(3926.0, Qibla.distanceKm(36.75, 3.06), 3.0)
    }

    @Test fun `distance at home is zero`() {
        assertEquals(0.0, Qibla.distanceKm(KAABA_LATITUDE, KAABA_LONGITUDE), 0.001)
    }

    //endregion

    //region heading arithmetic

    @Test fun `normalize wraps negatives and overflows`() {
        assertEquals(350.0, Qibla.normalizeDegrees(-10.0), 1e-9)
        assertEquals(10.0, Qibla.normalizeDegrees(370.0), 1e-9)
        assertEquals(0.0, Qibla.normalizeDegrees(720.0), 1e-9)
    }

    @Test fun `shortest turn crosses 360 the short way`() {
        assertEquals(20.0, Qibla.shortestDeltaDegrees(350.0, 10.0), 1e-9)
        assertEquals(-20.0, Qibla.shortestDeltaDegrees(10.0, 350.0), 1e-9)
        assertEquals(180.0, Math.abs(Qibla.shortestDeltaDegrees(0.0, 180.0)), 1e-9)
    }

    @Test fun `smoothing crosses 360 without spinning back`() {
        // 359 stepping toward 1 must land just past 359, never near 180.
        val smoothed = Qibla.smoothHeading(359.0, 1.0, alpha = 0.5)
        assertEquals(0.0, smoothed, 1e-9)
        assertEquals(359.25, Qibla.smoothHeading(359.0, 0.0, alpha = 0.25), 1e-9)
    }

    @Test fun `smoothing from nothing takes the reading`() {
        assertEquals(42.0, Qibla.smoothHeading(null, 402.0), 1e-9)
    }

    @Test fun `aligned within tolerance, across the wrap`() {
        assertTrue(Qibla.isAligned(359.0, 1.0))
        assertTrue(Qibla.isAligned(117.0, 115.5))
    }

    @Test fun `cardinal points switch at the half-winds`() {
        assertEquals(CardinalDirection.NORTH, Qibla.cardinalDirection(22.4))
        assertEquals(CardinalDirection.NORTHEAST, Qibla.cardinalDirection(22.6))
        assertEquals(CardinalDirection.EAST, Qibla.cardinalDirection(105.4))
        assertEquals(CardinalDirection.WEST, Qibla.cardinalDirection(277.5))
        // 294.7° is past the 292.5° half-wind, so northwest.
        assertEquals(CardinalDirection.NORTHWEST, Qibla.cardinalDirection(294.7))
        assertEquals(CardinalDirection.NORTH, Qibla.cardinalDirection(359.0))
    }

    //endregion
}
