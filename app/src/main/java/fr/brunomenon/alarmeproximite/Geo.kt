package fr.brunomenon.alarmeproximite

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Distance et géocodage (API de géocodage de la Géoplateforme IGN, Base Adresse Nationale). */
object Geo {
    private const val GEOCODAGE = "https://data.geopf.fr/geocodage"

    data class Adresse(val libelle: String, val lat: Double, val lon: Double)

    /** Distance haversine en mètres (rayon terrestre moyen). */
    fun distance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371008.8
        val rad = Math.PI / 180
        val dLat = (lat2 - lat1) * rad
        val dLon = (lon2 - lon1) * rad
        val s = sin(dLat / 2).let { it * it } +
            cos(lat1 * rad) * cos(lat2 * rad) * sin(dLon / 2).let { it * it }
        return 2 * r * asin(min(1.0, sqrt(s)))
    }

    fun formater(m: Double): String =
        if (m >= 1000) String.format(java.util.Locale.FRANCE, "%.2f km", m / 1000) else "${m.roundToInt()} m"

    /** Appel bloquant : à lancer hors du fil principal. */
    fun rechercher(q: String): List<Adresse> {
        val j = getJson("$GEOCODAGE/search?q=${URLEncoder.encode(q, "UTF-8")}&limit=5")
        val f = j.optJSONArray("features") ?: return emptyList()
        return (0 until f.length()).mapNotNull { i ->
            val feat = f.optJSONObject(i) ?: return@mapNotNull null
            val c = feat.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
            val lib = feat.optJSONObject("properties")?.optString("label").orEmpty()
            Adresse(lib, lat = c.getDouble(1), lon = c.getDouble(0)) // GeoJSON : [lon, lat]
        }
    }

    /** Appel bloquant ; renvoie null en cas d'échec. */
    fun inverse(lat: Double, lon: Double): String? = try {
        val j = getJson("$GEOCODAGE/reverse?lat=$lat&lon=$lon&limit=1")
        j.optJSONArray("features")?.optJSONObject(0)?.optJSONObject("properties")?.optString("label")
            ?.takeIf { it.isNotBlank() }
    } catch (e: Exception) {
        null
    }

    private fun getJson(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        c.setRequestProperty("User-Agent", "AlarmeProximite/1.1 (Android; fr.brunomenon.alarmeproximite)")
        try {
            if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }
}
