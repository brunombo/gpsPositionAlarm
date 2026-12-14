package fr.brunomenon.alarmeproximite

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings

/**
 * Sonnerie sur le flux « Alarme » d'Android : elle reste audible en mode silencieux
 * ou vibreur, selon le volume « Alarme » du téléphone. Arrêt automatique après 3 minutes.
 */
object Sonnerie {
    private const val DUREE_MAX_MS = 3 * 60 * 1000L
    private val principal = Handler(Looper.getMainLooper())
    private var lecteur: MediaPlayer? = null
    private var tonalite: ToneGenerator? = null
    private var vibreur: Vibrator? = null
    private val arretAuto = Runnable { arreter() }

    val active: Boolean get() = lecteur != null || tonalite != null

    fun demarrer(ctx: Context) {
        arreter()
        val app = ctx.applicationContext
        val attributs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        // URI système : lisible sans permission d'accès aux médias.
        val uri = Settings.System.DEFAULT_ALARM_ALERT_URI
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        try {
            lecteur = MediaPlayer().apply {
                setAudioAttributes(attributs)
                setDataSource(app, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            lecteur?.release()
            lecteur = null
            // Repli : bip généré, sans fichier de sonnerie.
            tonalite = try {
                ToneGenerator(AudioManager.STREAM_ALARM, ToneGenerator.MAX_VOLUME).also {
                    it.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, DUREE_MAX_MS.toInt())
                }
            } catch (e2: Exception) {
                null
            }
        }
        vibreur = if (Build.VERSION.SDK_INT >= 31) {
            app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Vibrator::class.java)
        }
        @Suppress("DEPRECATION") // la variante VibrationAttributes n'existe qu'à partir d'Android 13
        vibreur?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 500), 0), attributs)
        principal.postDelayed(arretAuto, DUREE_MAX_MS)
    }

    fun arreter() {
        principal.removeCallbacks(arretAuto)
        lecteur?.let {
            try { it.stop() } catch (_: Exception) {}
            it.release()
        }
        lecteur = null
        tonalite?.let {
            it.stopTone()
            it.release()
        }
        tonalite = null
        vibreur?.cancel()
        vibreur = null
    }
}
