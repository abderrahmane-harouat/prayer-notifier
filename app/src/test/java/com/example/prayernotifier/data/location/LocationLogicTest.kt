package com.example.prayernotifier.data.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationListOpsTest {

    @Test
    fun `same area matches on 2-decimal rounding`() {
        assertTrue(LocationListOps.sameArea(21.4225, 39.8262, 21.4249, 39.8299))
        assertFalse(LocationListOps.sameArea(21.4225, 39.8262, 24.5247, 39.5692))
    }

    @Test
    fun `upsert appends new area`() {
        val list = listOf(SavedLocation("Mecca", 21.4225, 39.8262, 1L))
        val updated = LocationListOps.upsert(list, SavedLocation("Medina", 24.5247, 39.5692, 2L))
        assertEquals(listOf("Mecca", "Medina"), updated.map { it.name })
    }

    @Test
    fun `upsert replaces same-area entry`() {
        val list = listOf(SavedLocation("Mecca", 21.4225, 39.8262, 1L))
        val updated = LocationListOps.upsert(list, SavedLocation("Makkah", 21.4249, 39.8299, 2L))
        assertEquals(1, updated.size)
        assertEquals(SavedLocation("Makkah", 21.4249, 39.8299, 2L), updated[0])
    }

    @Test
    fun `remove drops same-area entries only`() {
        val list = listOf(
            SavedLocation("Mecca", 21.4225, 39.8262, 1L),
            SavedLocation("Medina", 24.5247, 39.5692, 2L)
        )
        val updated = LocationListOps.remove(list, 21.4249, 39.8299)
        assertEquals(listOf("Medina"), updated.map { it.name })
    }
}

class ParseCoordinatesTest {

    @Test
    fun `parses comma and space separated coordinates`() {
        assertEquals(LatLng(36.75, 3.06), parseCoordinates("36.75, 3.06"))
        assertEquals(LatLng(36.75, 3.06), parseCoordinates("36.75,3.06"))
        assertEquals(LatLng(-33.8688, 151.2093), parseCoordinates(" -33.8688 151.2093 "))
    }

    @Test
    fun `rejects out of range and malformed input`() {
        assertNull(parseCoordinates("91, 0"))
        assertNull(parseCoordinates("0, 181"))
        assertNull(parseCoordinates("Algiers"))
        assertNull(parseCoordinates(""))
        assertNull(parseCoordinates("36.75"))
    }
}

class CityIndexTest {

    private val cities = listOf(
        CityPlace("Algiers", "Algiers", "الجزائر", 36.75, 3.06, "DZ", "Africa/Algiers", population = 2_364_230),
        CityPlace("Algiersville", "Algiersville", "", 39.0, -85.0, "US", "America/Indiana/Indianapolis", population = 500),
        CityPlace("Makkah", "Makkah", "مكة", 21.42, 39.82, "SA", "Asia/Riyadh", population = 1_578_722),
        CityPlace("Sant Julià de Lòria", "Sant Julia de Loria", "", 42.55, 1.53, "AD", "Europe/Andorra", population = 9_000),
    )
    private val index = CityIndex(cities)

    @Test
    fun `nearest picks the closest city`() {
        assertEquals("Algiers", index.nearest(36.8, 3.1)?.name)
        assertEquals("Makkah", index.nearest(21.4, 39.8)?.name)
        assertNull(CityIndex(emptyList()).nearest(0.0, 0.0))
    }

    @Test
    fun `search ranks exact before prefix, population breaks ties`() {
        val results = index.search("algiers")
        assertEquals(listOf("Algiers", "Algiersville"), results.map { it.name })
    }

    @Test
    fun `search matches ASCII-folded and Arabic names`() {
        assertEquals("Sant Julià de Lòria", index.search("sant julia").single().name)
        assertEquals("Makkah", index.search("مكة").single().name)
        assertEquals("Algiers", index.search("الجزائر").single().name)
    }

    @Test
    fun `display name prefers Arabic only when asked and known`() {
        val algiers = cities[0]
        assertEquals("الجزائر", algiers.displayName(arabic = true))
        assertEquals("Algiers", algiers.displayName(arabic = false))
        assertEquals("Algiersville", cities[1].displayName(arabic = true))
    }
}

class GpsFreshnessTest {

    @Test
    fun `fresh within the window, stale beyond it`() {
        assertTrue(GpsPositionProvider.isFreshFix(1_000L, 1_000L + 59_999L))
        assertTrue(GpsPositionProvider.isFreshFix(1_000L, 1_000L + 60_000L))
        assertFalse(GpsPositionProvider.isFreshFix(1_000L, 1_000L + 60_001L))
    }

    @Test
    fun `solar zone offset follows longitude`() {
        assertEquals("+03:00", offsetZoneId(45.0))
        assertEquals("-05:00", offsetZoneId(-74.0))
        assertEquals("Z", offsetZoneId(0.0))
    }
}
