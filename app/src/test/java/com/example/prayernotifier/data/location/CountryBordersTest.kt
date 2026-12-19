package com.example.prayernotifier.data.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CountryBordersTest {

    /** Square country: lng [minLng..maxLng], lat [40..50]. */
    private fun square(code: String, minLng: Double, maxLng: Double) = CountryPoly(
        code = code,
        minLongitude = minLng, minLatitude = 40.0,
        maxLongitude = maxLng, maxLatitude = 50.0,
        rings = listOf(
            listOf(
                minLng to 40.0, maxLng to 40.0, maxLng to 50.0, minLng to 50.0, minLng to 40.0,
            )
        ),
    )

    private val index = CountryIndex(listOf(square("AA", 0.0, 10.0), square("BB", 10.0, 20.0)))

    @Test
    fun `point inside a country resolves to it`() {
        assertEquals("AA", index.countryAt(45.0, 5.0))
        assertEquals("BB", index.countryAt(45.0, 15.0))
    }

    @Test
    fun `point outside every country at the border gap resolves to null`() {
        assertNull(index.countryAt(45.0, 25.0))
        assertNull(index.countryAt(55.0, 5.0))
        assertNull(index.countryAt(35.0, 5.0))
    }

    @Test
    fun `holes cancel out in even-odd filling`() {
        val withHole = CountryIndex(
            listOf(
                CountryPoly(
                    code = "CC",
                    minLongitude = 0.0, minLatitude = 40.0,
                    maxLongitude = 10.0, maxLatitude = 50.0,
                    rings = listOf(
                        listOf(0.0 to 40.0, 10.0 to 40.0, 10.0 to 50.0, 0.0 to 50.0, 0.0 to 40.0),
                        listOf(2.0 to 42.0, 4.0 to 42.0, 4.0 to 44.0, 2.0 to 44.0, 2.0 to 42.0),
                    ),
                )
            )
        )
        assertEquals("CC", withHole.countryAt(45.0, 5.0))
        assertNull(withHole.countryAt(43.0, 3.0))
    }
}
