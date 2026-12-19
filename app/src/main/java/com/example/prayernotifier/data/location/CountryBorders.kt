package com.example.prayernotifier.data.location

import android.content.Context
import java.io.DataInputStream

/**
 * Which country a point is in, from bundled borders — so a manually
 * entered place near a border gets its own country's calculation method,
 * not its nearest city's. No network, no Google.
 */
interface CountryBorders {
    fun countryAt(latitude: Double, longitude: Double): String?
}

/** No borders available (tests, load failure): callers fall back to the city list. */
object NoCountryBorders : CountryBorders {
    override fun countryAt(latitude: Double, longitude: Double): String? = null
}

/** One country's polygons: rings of (longitude, latitude) pairs, bbox for a fast reject. */
class CountryPoly(
    val code: String,
    val minLongitude: Double,
    val minLatitude: Double,
    val maxLongitude: Double,
    val maxLatitude: Double,
    val rings: List<List<Pair<Double, Double>>>,
) {
    fun contains(latitude: Double, longitude: Double): Boolean {
        if (longitude < minLongitude || longitude > maxLongitude ||
            latitude < minLatitude || latitude > maxLatitude
        ) {
            return false
        }
        // Even-odd across all rings: exterior rings fill, holes (listed
        // after their exterior) cancel back out.
        var inside = false
        for (ring in rings) {
            var i = 0
            var j = ring.lastIndex
            while (i < ring.size) {
                val (xi, yi) = ring[i]
                val (xj, yj) = ring[j]
                if ((yi > latitude) != (yj > latitude) &&
                    longitude < (xj - xi) * (latitude - yi) / (yj - yi) + xi
                ) {
                    inside = !inside
                }
                j = i
                i++
            }
        }
        return inside
    }
}

/** Point-in-country over the bundled polygons. Pure, so it is unit-testable. */
class CountryIndex(private val countries: List<CountryPoly>) : CountryBorders {
    override fun countryAt(latitude: Double, longitude: Double): String? =
        countries.firstOrNull { it.contains(latitude, longitude) }?.code

    companion object {
        /** Parses the packed `countries.bin` asset written by the build-time script. */
        fun fromAsset(context: Context): CountryIndex {
            val app = context.applicationContext
            val countries = mutableListOf<CountryPoly>()
            app.assets.open(ASSET).use { raw ->
                val input = DataInputStream(raw)
                repeat(input.readInt()) {
                    val codeBytes = ByteArray(input.readUnsignedShort())
                    input.readFully(codeBytes)
                    val code = String(codeBytes, Charsets.UTF_8)
                    val minLng = input.readFloat().toDouble()
                    val minLat = input.readFloat().toDouble()
                    val maxLng = input.readFloat().toDouble()
                    val maxLat = input.readFloat().toDouble()
                    val rings = mutableListOf<List<Pair<Double, Double>>>()
                    repeat(input.readInt()) {
                        val ring = mutableListOf<Pair<Double, Double>>()
                        repeat(input.readInt()) {
                            // Stored as thousandths of a degree.
                            val lng = input.readInt() / 1000.0
                            val lat = input.readInt() / 1000.0
                            ring += lng to lat
                        }
                        rings += ring
                    }
                    countries += CountryPoly(code, minLng, minLat, maxLng, maxLat, rings)
                }
            }
            return CountryIndex(countries)
        }

        private const val ASSET = "countries.bin"
    }
}

/** [CountryBorders] backed by the bundled Natural Earth-derived polygons, loaded once. */
class BundledCountryBorders(context: Context) : CountryBorders {
    private val app = context.applicationContext

    @Volatile
    private var index: CountryIndex? = null

    override fun countryAt(latitude: Double, longitude: Double): String? {
        val loaded = index ?: synchronized(this) {
            index ?: runCatching { CountryIndex.fromAsset(app) }.getOrNull().also { index = it }
        }
        return loaded?.countryAt(latitude, longitude)
    }
}
