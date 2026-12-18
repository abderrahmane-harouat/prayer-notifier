package com.example.prayernotifier.data.location

/** Provides a one-shot device position. Implementations must not touch the UI thread. */
interface PositionProvider {
    suspend fun currentFix(): PositionOutcome
}

/**
 * Where the phone itself is, known without the internet: the country of
 * the mobile network or, failing that, of the time zone. Valid for a fresh
 * GPS fix only, since the phone is then at the place.
 */
interface DeviceRegion {
    fun countryCode(): String?
    fun timeZone(): String
}

private val COORDINATES_REGEX = Regex("""(-?\d+(?:\.\d+)?)\s*[, ]\s*(-?\d+(?:\.\d+)?)""")

/**
 * Parses manually entered coordinates: "36.75, 3.06", "36.75,3.06" or
 * "36.75 3.06". Returns null outside the valid ranges.
 */
fun parseCoordinates(text: String): LatLng? {
    val match = COORDINATES_REGEX.matchEntire(text.trim()) ?: return null
    val latitude = match.groupValues[1].toDoubleOrNull() ?: return null
    val longitude = match.groupValues[2].toDoubleOrNull() ?: return null
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    return LatLng(latitude, longitude)
}
