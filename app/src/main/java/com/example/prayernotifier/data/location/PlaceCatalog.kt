package com.example.prayernotifier.data.location

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.roundToInt

/** One place from the bundled city list (GeoNames, CC BY 4.0). */
data class CityPlace(
    val name: String,
    val asciiName: String,
    /** Arabic-script alternate name from GeoNames, when it has one. */
    val arabicName: String = "",
    val latitude: Double,
    val longitude: Double,
    val countryCode: String?,
    val timeZone: String?,
    val population: Long = 0,
) {
    /** The name to show: Arabic when the app is Arabic and one is known. */
    fun displayName(arabic: Boolean): String =
        if (arabic && arabicName.isNotBlank()) arabicName else name
}

/**
 * Offline place knowledge: the nearest named place to coordinates, and
 * search by name. No network, no Google — the data ships in the app
 * (`assets/cities5000.tsv.gz`, GeoNames cities5000 trimmed).
 */
interface PlaceCatalog {
    suspend fun nearest(latitude: Double, longitude: Double): CityPlace?
    suspend fun search(query: String, limit: Int = 8): List<CityPlace>
}

/** In-memory city list with nearest/search. Pure, so it is unit-testable. */
class CityIndex(private val cities: List<CityPlace>) {

    /** Closest city (equirectangular approximation — exact enough to pick). */
    fun nearest(latitude: Double, longitude: Double): CityPlace? {
        if (cities.isEmpty()) return null
        val cosLat = cos(Math.toRadians(latitude))
        return cities.minByOrNull { city ->
            val dx = (city.longitude - longitude) * cosLat
            val dy = city.latitude - latitude
            dx * dx + dy * dy
        }
    }

    /**
     * Name search over the English, ASCII and Arabic names: exact matches
     * first, then prefixes, then substrings; population breaks ties.
     */
    fun search(query: String, limit: Int = 8): List<CityPlace> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty() || limit <= 0) return emptyList()
        fun rank(city: CityPlace): Int? {
            val names = listOf(city.name, city.asciiName, city.arabicName)
                .filter { it.isNotBlank() }
                .map { it.lowercase(Locale.ROOT) }
            return when {
                names.any { it == q } -> 0
                names.any { it.startsWith(q) } -> 1
                names.any { it.contains(q) } -> 2
                else -> null
            }
        }
        return cities
            .mapNotNull { city -> rank(city)?.let { it to city } }
            .sortedWith(compareBy({ it.first }, { -it.second.population }))
            .take(limit)
            .map { it.second }
    }
}

/** [PlaceCatalog] backed by the bundled gzipped city list. Loaded once, lazily. */
class BundledPlaceCatalog(context: Context) : PlaceCatalog {
    private val app = context.applicationContext

    @Volatile
    private var index: CityIndex? = null

    private suspend fun index(): CityIndex {
        index?.let { return it }
        return withContext(Dispatchers.IO) {
            synchronized(this@BundledPlaceCatalog) {
                index ?: load().also { index = it }
            }
        }
    }

    private fun load(): CityIndex {
        val cities = mutableListOf<CityPlace>()
        openCityList().use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                reader.forEachLine { line ->
                    val p = line.split('\t')
                    if (p.size < 8) return@forEachLine
                    val lat = p[0].toDoubleOrNull() ?: return@forEachLine
                    val lng = p[1].toDoubleOrNull() ?: return@forEachLine
                    cities += CityPlace(
                        name = p[5],
                        asciiName = p[6],
                        arabicName = p[7],
                        latitude = lat,
                        longitude = lng,
                        countryCode = p[2].takeIf { it.isNotBlank() },
                        timeZone = p[3].takeIf { it.isNotBlank() },
                        population = p[4].toLongOrNull() ?: 0L,
                    )
                }
            }
        }
        return CityIndex(cities)
    }

    /**
     * Opens the bundled list. AAPT strips a trailing `.gz` from asset names
     * and stores the file uncompressed, so the APK holds `cities5000.tsv`;
     * handle both names and both encodings (detected by the gzip magic).
     */
    private fun openCityList(): java.io.InputStream {
        val raw = try {
            app.assets.open(ASSET_GZ)
        } catch (e: java.io.IOException) {
            app.assets.open(ASSET_PLAIN)
        }
        val pushback = java.io.PushbackInputStream(raw, 2)
        val magic = ByteArray(2)
        val read = pushback.read(magic)
        if (read == 2) pushback.unread(magic)
        return if (read == 2 && magic[0] == 0x1f.toByte() && magic[1] == 0x8b.toByte()) {
            GZIPInputStream(pushback)
        } else {
            pushback
        }
    }

    override suspend fun nearest(latitude: Double, longitude: Double): CityPlace? =
        index().nearest(latitude, longitude)

    override suspend fun search(query: String, limit: Int): List<CityPlace> =
        index().search(query, limit)

    private companion object {
        const val ASSET_GZ = "cities5000.tsv.gz"
        const val ASSET_PLAIN = "cities5000.tsv"
    }
}

/** Solar time zone id for a longitude ("+03:00") — last resort for far-off manual places. */
fun offsetZoneId(longitude: Double): String {
    val hours = (longitude / 15.0).roundToInt().coerceIn(-12, 14)
    return java.time.ZoneOffset.ofTotalSeconds(hours * 3600).id
}
