package com.example.prayernotifier.data.qibla

/**
 * The Kaaba, in the Sacred Mosque in Makkah: the point every qibla
 * direction is measured toward.
 */
const val KAABA_LATITUDE = 21.422487
const val KAABA_LONGITUDE = 39.826206

/** The eight compass points, clockwise from north. */
enum class CardinalDirection {
    NORTH, NORTHEAST, EAST, SOUTHEAST, SOUTH, SOUTHWEST, WEST, NORTHWEST
}

/**
 * Qibla geometry: the direction of the Kaaba from a place, and the
 * heading arithmetic the compass dial needs.
 *
 * The bearing is the *initial bearing* on the great circle through the
 * place and the Kaaba — the shortest path on Earth (the direction used by
 * qibla tables for centuries). It is measured clockwise from true north,
 * so a compass heading must already be corrected from magnetic north by
 * the local declination before the two can be compared (see the compass
 * sensor code in `ui/qibla`).
 */
object Qibla {

    private const val EARTH_RADIUS_KM = 6371.0088

    /** Degrees clockwise from true north, in 0..<360. */
    fun bearingDegrees(latitude: Double, longitude: Double): Double {
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(KAABA_LATITUDE)
        val deltaLng = Math.toRadians(KAABA_LONGITUDE - longitude)
        val y = Math.sin(deltaLng) * Math.cos(lat2)
        val x = Math.cos(lat1) * Math.sin(lat2) -
            Math.sin(lat1) * Math.cos(lat2) * Math.cos(deltaLng)
        // atan2, not atan: the bearing's quadrant comes from the signs of
        // both parts (e.g. Yogyakarta is 295°, not the 115° atan suggests).
        return normalizeDegrees(Math.toDegrees(Math.atan2(y, x)))
    }

    /** Great-circle distance to the Kaaba, in kilometres. */
    fun distanceKm(latitude: Double, longitude: Double): Double {
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(KAABA_LATITUDE)
        val deltaLat = lat2 - lat1
        val deltaLng = Math.toRadians(KAABA_LONGITUDE - longitude)
        val sinLat = Math.sin(deltaLat / 2)
        val sinLng = Math.sin(deltaLng / 2)
        val a = sinLat * sinLat + Math.cos(lat1) * Math.cos(lat2) * sinLng * sinLng
        return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
    }

    /** Wraps any angle into 0..<360. */
    fun normalizeDegrees(degrees: Double): Double =
        ((degrees % 360.0) + 360.0) % 360.0

    /**
     * The signed shortest turn from [fromDegrees] to [toDegrees], in
     * (-180, 180]: positive turns clockwise (to the right, compass-wise).
     */
    fun shortestDeltaDegrees(fromDegrees: Double, toDegrees: Double): Double {
        var delta = normalizeDegrees(toDegrees) - normalizeDegrees(fromDegrees)
        if (delta > 180.0) delta -= 360.0
        if (delta <= -180.0) delta += 360.0
        return delta
    }

    /** The eight-point compass name of a bearing. */
    fun cardinalDirection(bearingDegrees: Double): CardinalDirection {
        val index = ((normalizeDegrees(bearingDegrees) + 22.5) / 45.0).toInt() % 8
        return CardinalDirection.entries[index]
    }

    /**
     * One step of circular smoothing: moves [currentDegrees] a fraction
     * [alpha] of the shortest arc toward [newDegrees], so a heading
     * crossing 360°/0° never spins the long way round. Null starts fresh.
     */
    fun smoothHeading(
        currentDegrees: Double?,
        newDegrees: Double,
        alpha: Double = 0.2,
    ): Double {
        val target = normalizeDegrees(newDegrees)
        if (currentDegrees == null) return target
        return normalizeDegrees(currentDegrees + shortestDeltaDegrees(currentDegrees, target) * alpha)
    }

    /** True when [headingDegrees] faces [bearingDegrees] within [toleranceDegrees]. */
    fun isAligned(
        headingDegrees: Double,
        bearingDegrees: Double,
        toleranceDegrees: Double = ALIGNED_TOLERANCE_DEGREES,
    ): Boolean = Math.abs(shortestDeltaDegrees(headingDegrees, bearingDegrees)) <= toleranceDegrees

    const val ALIGNED_TOLERANCE_DEGREES = 2.0
}
