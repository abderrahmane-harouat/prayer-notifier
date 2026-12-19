package com.example.prayernotifier.data.location

import java.util.Locale

/**
 * Orchestrates position + offline place naming + persistence. No Google
 * anywhere: the fix comes from Android's GPS, the name/country/time zone
 * of a manually entered place from the bundled city list, and a fresh
 * fix's country/time zone from the phone itself (it is at the place).
 */
class LocationService(
    private val positions: PositionProvider,
    private val places: PlaceCatalog,
    private val storage: LocationStorage,
    private val region: DeviceRegion,
    private val borders: CountryBorders = NoCountryBorders,
    private val isArabic: () -> Boolean = { Locale.getDefault().language == "ar" },
) {
    /** One-shot fix, or throws [LocationException]. Never returns null. */
    suspend fun determinePosition(): LatLng = when (val outcome = positions.currentFix()) {
        is PositionOutcome.Fix -> outcome.value
        PositionOutcome.ServiceDisabled -> throw LocationException.ServiceDisabled
        PositionOutcome.PermissionMissing -> throw LocationException.PermissionDenied
        PositionOutcome.NoFix -> throw LocationException.NoFix
    }

    /**
     * Full refresh: GPS fix → nearest bundled place → persist current +
     * cached name + saved-list entry (same-area entries are updated, not
     * duplicated). The country comes from the phone (it is at the place),
     * else the nearest city; the time zone is the phone's.
     */
    suspend fun refreshLocation(nowEpochMs: Long = System.currentTimeMillis()): CurrentLocation {
        val pos = determinePosition()
        val nearest = runCatching { places.nearest(pos.latitude, pos.longitude) }.getOrNull()
        val name = nearest?.displayName(isArabic()) ?: coordinateLabel(pos.latitude, pos.longitude)
        val country = region.countryCode()
            ?: borderCountry(pos.latitude, pos.longitude)
            ?: nearest?.countryCode
        val zone = region.timeZone()
        return persist(CurrentLocation(name, pos.latitude, pos.longitude, country, zone), nowEpochMs)
    }

    /** Search the bundled city list by name (English, ASCII or Arabic). */
    suspend fun searchPlaces(query: String, limit: Int = 8): List<CityPlace> =
        places.search(query, limit)

    /**
     * A place entered by hand (city search or typed coordinates): named
     * by the nearest bundled city, with its country and time zone. Works
     * with no location permission and no internet.
     */
    suspend fun addManualPlace(latitude: Double, longitude: Double, nowEpochMs: Long = System.currentTimeMillis()): CurrentLocation {
        val nearest = runCatching { places.nearest(latitude, longitude) }.getOrNull()
        val name = nearest?.displayName(isArabic()) ?: coordinateLabel(latitude, longitude)
        val zone = nearest?.timeZone ?: offsetZoneId(longitude)
        val country = borderCountry(latitude, longitude) ?: nearest?.countryCode
        return persist(
            CurrentLocation(name, latitude, longitude, country, zone), nowEpochMs
        )
    }

    /** Switch to a previously saved place (persists it as current). */
    suspend fun selectSavedLocation(value: SavedLocation): CurrentLocation {
        // Places saved before country/time zone were recorded get them now
        // from the bundled city list, so their times use the right zone.
        val enriched = if (value.countryCode == null || value.timeZone == null) {
            val nearest = runCatching { places.nearest(value.latitude, value.longitude) }.getOrNull()
            value.copy(
                countryCode = value.countryCode
                    ?: borderCountry(value.latitude, value.longitude)
                    ?: nearest?.countryCode,
                timeZone = value.timeZone ?: nearest?.timeZone,
            )
        } else {
            value
        }
        val current = CurrentLocation(
            enriched.name, enriched.latitude, enriched.longitude,
            enriched.countryCode, enriched.timeZone,
        )
        storage.saveCurrentLocation(current)
        storage.cacheLocationName(current.name)
        return current
    }

    suspend fun getCurrentSavedLocation(): CurrentLocation? = storage.getCurrentLocation()
    suspend fun getSavedLocations(): List<SavedLocation> = storage.getSavedLocations()
    suspend fun deleteLocation(latitude: Double, longitude: Double) =
        storage.deleteLocation(latitude, longitude)
    suspend fun getCachedLocationName(): String? = storage.getCachedLocationName()

    /** Borders are best-effort: a load failure falls back to the city list. */
    private fun borderCountry(latitude: Double, longitude: Double): String? =
        runCatching { borders.countryAt(latitude, longitude) }.getOrNull()

    private suspend fun persist(current: CurrentLocation, nowEpochMs: Long): CurrentLocation {
        storage.saveCurrentLocation(current)
        storage.cacheLocationName(current.name)
        storage.saveLocation(
            SavedLocation(
                current.name, current.latitude, current.longitude, nowEpochMs,
                current.countryCode, current.timeZone,
            )
        )
        return current
    }
}

/** "36.75°N, 3.06°E" — a readable name for a fix no bundled city names. */
fun coordinateLabel(latitude: Double, longitude: Double): String {
    val lat = String.format(java.util.Locale.ROOT, "%.2f°%s", kotlin.math.abs(latitude), if (latitude >= 0) "N" else "S")
    val lng = String.format(java.util.Locale.ROOT, "%.2f°%s", kotlin.math.abs(longitude), if (longitude >= 0) "E" else "W")
    return "$lat, $lng"
}
