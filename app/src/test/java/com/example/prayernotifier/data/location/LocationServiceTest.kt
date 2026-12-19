package com.example.prayernotifier.data.location

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class LocationServiceTest {

    private lateinit var positions: FakePositionProvider
    private lateinit var catalog: FakeCatalog
    private lateinit var storage: InMemoryLocationStorage
    private lateinit var service: LocationService

    @Before
    fun setUp() {
        positions = FakePositionProvider()
        catalog = FakeCatalog()
        storage = InMemoryLocationStorage()
        service = LocationService(positions, catalog, storage, FakeRegion())
    }

    @Test
    fun `refresh persists current, cached name and saved entry`() = runTest {
        positions.outcome = PositionOutcome.Fix(LatLng(21.4225, 39.8262))
        catalog.nearestCity = mecca

        val pos = service.refreshLocation(nowEpochMs = 1_000L)

        assertEquals(21.4225, pos.latitude, 0.0)
        assertEquals(
            CurrentLocation("Mecca", 21.4225, 39.8262, "XX", "Asia/Riyadh"),
            service.getCurrentSavedLocation()
        )
        assertEquals("Mecca", service.getCachedLocationName())
        assertEquals(
            listOf(SavedLocation("Mecca", 21.4225, 39.8262, 1_000L, "XX", "Asia/Riyadh")),
            service.getSavedLocations()
        )
    }

    @Test
    fun `refresh with no nearby city still persists, named by coordinates, country from the phone`() = runTest {
        positions.outcome = PositionOutcome.Fix(LatLng(21.4225, 39.8262))

        val current = service.refreshLocation(nowEpochMs = 1_000L)

        assertEquals(CurrentLocation("21.42°N, 39.83°E", 21.4225, 39.8262, "XX", "Asia/Riyadh"), current)
        assertEquals(current, service.getCurrentSavedLocation())
        assertEquals(1, service.getSavedLocations().size)
    }

    @Test
    fun `phone country wins over nearest city at a fresh fix`() = runTest {
        // The phone is at the place, so its network country is authoritative;
        // the city's country is only a fallback (see refresh without city).
        positions.outcome = PositionOutcome.Fix(LatLng(21.4225, 39.8262))
        catalog.nearestCity = mecca
        assertEquals("XX", service.refreshLocation().countryCode)
    }

    @Test
    fun `manual place takes country and zone from the nearest city, not the phone`() = runTest {
        catalog.nearestCity = CityPlace(
            name = "Algiers", asciiName = "Algiers", latitude = 36.75, longitude = 3.06,
            countryCode = "DZ", timeZone = "Africa/Algiers",
        )

        val current = service.addManualPlace(36.75, 3.06, nowEpochMs = 2_000L)

        assertEquals(CurrentLocation("Algiers", 36.75, 3.06, "DZ", "Africa/Algiers"), current)
        assertEquals(current, service.getCurrentSavedLocation())
        assertEquals(1, service.getSavedLocations().size)
    }

    @Test
    fun `manual place country comes from borders before the nearest city`() = runTest {
        val borders = object : CountryBorders {
            override fun countryAt(latitude: Double, longitude: Double): String? = "FR"
        }
        val withBorders = LocationService(positions, catalog, storage, FakeRegion(), borders)
        catalog.nearestCity = CityPlace(
            name = "Offenbach", asciiName = "Offenbach", latitude = 50.1, longitude = 8.77,
            countryCode = "DE", timeZone = "Europe/Berlin",
        )

        val current = withBorders.addManualPlace(48.58, 7.75)

        assertEquals("FR", current.countryCode)
    }

    @Test
    fun `manual place far from any city falls back to a solar zone`() = runTest {
        val current = service.addManualPlace(0.0, 45.0)
        assertEquals("+03:00", current.timeZone)
        assertEquals(null, current.countryCode)
    }

    @Test
    fun `select saved location enriches missing country and zone from the city list`() = runTest {
        catalog.nearestCity = mecca
        val place = SavedLocation("Riyadh", 24.7136, 46.6753, 5_000L)

        val current = service.selectSavedLocation(place)

        assertEquals("SA", current.countryCode)
        assertEquals("Asia/Riyadh", current.timeZone)
    }

    @Test
    fun `search delegates to the catalog`() = runTest {
        catalog.results = listOf(mecca)
        assertEquals(listOf(mecca), service.searchPlaces("makkah"))
    }

    @Test
    fun `coordinate label covers every hemisphere`() {
        assertEquals("33.87°S, 151.21°E", coordinateLabel(-33.8688, 151.2093))
        assertEquals("40.71°N, 74.01°W", coordinateLabel(40.7128, -74.0060))
    }

    @Test(expected = LocationException.PermissionDenied::class)
    fun `missing permission throws`() = runTest {
        positions.outcome = PositionOutcome.PermissionMissing
        service.determinePosition()
    }

    @Test(expected = LocationException.ServiceDisabled::class)
    fun `disabled service throws`() = runTest {
        positions.outcome = PositionOutcome.ServiceDisabled
        service.determinePosition()
    }

    @Test(expected = LocationException.NoFix::class)
    fun `no fix throws`() = runTest {
        positions.outcome = PositionOutcome.NoFix
        service.determinePosition()
    }

    @Test
    fun `second refresh in same area updates entry instead of duplicating`() = runTest {
        positions.outcome = PositionOutcome.Fix(LatLng(21.4225, 39.8262))
        catalog.nearestCity = mecca
        service.refreshLocation(nowEpochMs = 1_000L)

        positions.outcome = PositionOutcome.Fix(LatLng(21.4249, 39.8299))
        catalog.nearestCity = mecca.copy(name = "Makkah")
        service.refreshLocation(nowEpochMs = 2_000L)

        val saved = service.getSavedLocations()
        assertEquals(1, saved.size)
        assertEquals("Makkah", saved[0].name)
        assertEquals(2_000L, saved[0].savedAtEpochMs)
    }

    @Test
    fun `select saved location promotes it to current`() = runTest {
        val place = SavedLocation("Medina", 24.5247, 39.5692, 5_000L, "SA", "Asia/Riyadh")
        storage.saveLocation(place)

        val current = service.selectSavedLocation(place)

        assertEquals(CurrentLocation("Medina", 24.5247, 39.5692, "SA", "Asia/Riyadh"), current)
        assertEquals(current, service.getCurrentSavedLocation())
        assertEquals("Medina", service.getCachedLocationName())
    }

    @Test
    fun `delete removes same-area entry`() = runTest {
        storage.saveLocation(SavedLocation("Mecca", 21.4225, 39.8262, 1_000L))
        storage.saveLocation(SavedLocation("Medina", 24.5247, 39.5692, 1_000L))

        service.deleteLocation(21.4249, 39.8299)

        assertEquals(listOf("Medina"), service.getSavedLocations().map { it.name })
    }

    private val mecca = CityPlace(
        name = "Mecca", asciiName = "Mecca", arabicName = "مكة",
        latitude = 21.4225, longitude = 39.8262, countryCode = "SA", timeZone = "Asia/Riyadh",
    )

    private class FakePositionProvider(var outcome: PositionOutcome = PositionOutcome.NoFix) : PositionProvider {
        override suspend fun currentFix(): PositionOutcome = outcome
    }

    private class FakeCatalog : PlaceCatalog {
        var nearestCity: CityPlace? = null
        var results: List<CityPlace> = emptyList()

        override suspend fun nearest(latitude: Double, longitude: Double): CityPlace? = nearestCity
        override suspend fun search(query: String, limit: Int): List<CityPlace> = results
    }

    /** The phone: on a network of country "XX", in Riyadh's time zone. */
    private class FakeRegion : DeviceRegion {
        override fun countryCode(): String = "XX"
        override fun timeZone(): String = "Asia/Riyadh"
    }
}
