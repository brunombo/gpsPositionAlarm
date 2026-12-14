package fr.brunomenon.alarmeproximite

import android.content.Context

data class Cible(val lat: Double, val lon: Double, val libelle: String)

/** Destination et rayon, partagés entre l'écran et le service. */
object Prefs {
    private const val NOM = "alarme_proximite"
    const val RAYON_MIN = 20
    const val RAYON_MAX = 5000
    private const val RAYON_DEFAUT = 150

    private fun p(ctx: Context) = ctx.getSharedPreferences(NOM, Context.MODE_PRIVATE)

    fun cible(ctx: Context): Cible? {
        val p = p(ctx)
        if (!p.contains("lat") || !p.contains("lon")) return null
        return Cible(
            java.lang.Double.longBitsToDouble(p.getLong("lat", 0L)),
            java.lang.Double.longBitsToDouble(p.getLong("lon", 0L)),
            p.getString("libelle", "") ?: "",
        )
    }

    fun enregistrerCible(ctx: Context, c: Cible) {
        p(ctx).edit()
            .putLong("lat", java.lang.Double.doubleToRawLongBits(c.lat))
            .putLong("lon", java.lang.Double.doubleToRawLongBits(c.lon))
            .putString("libelle", c.libelle)
            .apply()
    }

    fun rayon(ctx: Context): Int = p(ctx).getInt("rayon", RAYON_DEFAUT).coerceIn(RAYON_MIN, RAYON_MAX)

    fun enregistrerRayon(ctx: Context, r: Int) {
        p(ctx).edit().putInt("rayon", r.coerceIn(RAYON_MIN, RAYON_MAX)).apply()
    }
}
