package fr.brunomenon.alarmeproximite

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Service au premier plan (type « location ») : il suit le GPS écran éteint ou application
 * en arrière-plan, et déclenche la sonnerie à l'entrée dans la zone.
 * Démarré par un geste de l'utilisateur, il n'a besoin que de la permission de localisation
 * « pendant l'utilisation de l'appli » (pas d'ACCESS_BACKGROUND_LOCATION).
 */
class ProximityService : Service(), LocationListener {

    data class Etat(
        val lat: Double?, val lon: Double?, val distance: Double?, val precision: Float?,
        val dedans: Boolean?, val message: String,
    )

    companion object {
        const val ACTION_DEMARRER = "fr.brunomenon.alarmeproximite.DEMARRER"
        const val ACTION_ARRETER = "fr.brunomenon.alarmeproximite.ARRETER"
        const val NOTIF_SUIVI = 1
        const val NOTIF_ALARME = 2
        private const val CANAL_SUIVI = "suivi"
        private const val CANAL_ALARME = "alarme_v1"
        private const val GPS_RECENT_MS = 10_000L

        @Volatile var enCours = false
            private set

        /** Écouteur de l'écran principal, appelé sur le fil principal. */
        var ecouteur: ((Etat) -> Unit)? = null
        var dernierEtat: Etat? = null
            private set
    }

    private lateinit var lm: LocationManager
    private lateinit var nm: NotificationManager
    private var cible: Cible? = null
    private var rayon = 150
    private var dedans: Boolean? = null
    private var dernierGps = 0L
    private var verrou: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        lm = requireNotNull(getSystemService(LocationManager::class.java))
        nm = requireNotNull(getSystemService(NotificationManager::class.java))
        nm.createNotificationChannel(
            NotificationChannel(CANAL_SUIVI, "Surveillance en cours", NotificationManager.IMPORTANCE_LOW),
        )
        nm.createNotificationChannel(
            NotificationChannel(CANAL_ALARME, "Alarme d'arrivée", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null) // le son est joué par Sonnerie, sur le flux Alarme
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_ARRETER) {
            arreterTout("Surveillance arrêtée.")
            return START_NOT_STICKY
        }
        // startForeground d'abord : Android l'exige peu après startForegroundService().
        try {
            val n = notifSuivi("Recherche du signal GPS…")
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIF_SUIVI, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(NOTIF_SUIVI, n)
            }
        } catch (e: Exception) {
            // Par ex. redémarrage système en arrière-plan, interdit pour un service de localisation.
            arreterTout("Surveillance interrompue par le système. Relancez-la.")
            nm.notify(NOTIF_ALARME, Notification.Builder(this, CANAL_ALARME)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle("Surveillance interrompue")
                .setContentText("Android a arrêté le suivi : ouvrez l'application et relancez-le.")
                .setContentIntent(PendingIntent.getActivity(
                    this, 4, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                ))
                .setAutoCancel(true)
                .build())
            return START_NOT_STICKY
        }
        val nouvelleCible = Prefs.cible(this)
        if (nouvelleCible == null || !permissionLocalisation()) {
            arreterTout("Destination ou permission de localisation manquante.")
            return START_NOT_STICKY
        }
        if (nouvelleCible.lat != cible?.lat || nouvelleCible.lon != cible?.lon) {
            dedans = null // nouvelle destination : on réévalue sans sonner
        }
        cible = nouvelleCible
        rayon = Prefs.rayon(this)
        if (!enCours) {
            enCours = true
            demarrerGps()
            publier(Etat(null, null, null, null, null, "Surveillance démarrée. Recherche du GPS…"))
        }
        return START_STICKY
    }

    private fun permissionLocalisation() =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // vérifiée dans onStartCommand
    private fun demarrerGps() {
        verrou = getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "alarmeproximite:suivi")
            ?.apply {
                setReferenceCounted(false)
                acquire(12 * 60 * 60 * 1000L) // garde-fou : 12 h maximum
            }
        val boucle = Looper.getMainLooper()
        val fournisseurs = lm.allProviders
        if (LocationManager.GPS_PROVIDER in fournisseurs) {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2_000L, 0f, this, boucle)
        }
        if (LocationManager.NETWORK_PROVIDER in fournisseurs) {
            lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5_000L, 0f, this, boucle)
        }
    }

    override fun onLocationChanged(loc: Location) {
        val c = cible ?: return
        val maintenant = SystemClock.elapsedRealtime()
        if (loc.provider == LocationManager.GPS_PROVIDER) {
            dernierGps = maintenant
        } else if (maintenant - dernierGps < GPS_RECENT_MS) {
            return // un point GPS récent est plus fiable que le réseau
        }
        val d = Geo.distance(loc.latitude, loc.longitude, c.lat, c.lon)
        val prec = if (loc.hasAccuracy()) loc.accuracy else Float.MAX_VALUE
        val message: String
        if (prec > max(100.0, rayon * 0.5)) {
            // Une position imprécise ne déclenche ni ne réarme l'alarme.
            message = "Précision insuffisante (± ${if (prec == Float.MAX_VALUE) "?" else prec.roundToInt().toString()} m)"
        } else {
            val marge = max(20.0, rayon * 0.2) // hystérésis contre les sauts GPS en bordure
            if (d <= rayon) {
                message = when (dedans) {
                    false -> { declencher(d); "Entrée dans la zone : alarme déclenchée." }
                    null -> "Déjà dans la zone : l'alarme sonnera à la prochaine entrée."
                    true -> "Dans la zone."
                }
                dedans = true
            } else if (dedans != true) {
                // Hors du rayon sans y être entré : l'alarme est armée (la marge ne sert qu'au réarmement).
                dedans = false
                message = "Hors zone : surveillance armée."
            } else if (d - prec > rayon + marge) {
                // Réarmement après une sortie nette, précision comprise.
                dedans = false
                message = "Sorti de la zone : surveillance réarmée."
            } else {
                message = "Dans la zone (bordure)."
            }
        }
        publier(Etat(loc.latitude, loc.longitude, d, prec, dedans, message))
        nm.notify(NOTIF_SUIVI, notifSuivi("${Geo.formater(d)} : $message"))
    }

    // Implémentations explicites : sur Android 10 et moins, ces méthodes n'ont pas de version par défaut.
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {
        if (provider == LocationManager.GPS_PROVIDER) {
            publier(Etat(null, null, null, null, dedans, "GPS désactivé : réactivez la localisation."))
        }
    }
    @Deprecated("Requis avant Android 10")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    private fun declencher(d: Double) {
        val detail = "Vous êtes à ${Geo.formater(d)} de : ${cible?.libelle?.ifBlank { null } ?: "la destination"}."
        Sonnerie.demarrer(this)
        val ouvrir = Intent(this, AlarmActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(AlarmActivity.EXTRA_DETAIL, detail)
        val piEcran = PendingIntent.getActivity(
            this, 1, ouvrir, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val piCouper = PendingIntent.getBroadcast(
            this, 2, Intent(this, CouperReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(this, CANAL_ALARME)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("Destination proche")
            .setContentText(detail)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setFullScreenIntent(piEcran, true)
            .setContentIntent(piEcran)
            .setDeleteIntent(piCouper)
            .addAction(Notification.Action.Builder(null as Icon?, "Couper l'alarme", piCouper).build())
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ALARME, n)
    }

    private fun notifSuivi(texte: String): Notification {
        val ouvrir = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val arreter = PendingIntent.getService(
            this, 3, Intent(this, ProximityService::class.java).setAction(ACTION_ARRETER),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CANAL_SUIVI)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Alarme de proximité active")
            .setContentText(texte)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(ouvrir)
            .addAction(Notification.Action.Builder(null as Icon?, "Arrêter", arreter).build())
            .build()
    }

    private fun publier(e: Etat) {
        dernierEtat = e
        ecouteur?.invoke(e) // les rappels de localisation arrivent sur le fil principal
    }

    private fun arreterTout(message: String) {
        lm.removeUpdates(this)
        verrou?.let { if (it.isHeld) it.release() }
        verrou = null
        enCours = false
        dedans = null
        Sonnerie.arreter()
        nm.cancel(NOTIF_ALARME)
        publier(Etat(null, null, null, null, null, message))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        lm.removeUpdates(this)
        verrou?.let { if (it.isHeld) it.release() }
        enCours = false
        super.onDestroy()
    }
}
