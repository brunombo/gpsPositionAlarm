package fr.brunomenon.alarmeproximite

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Bouton « Couper » de la notification d'alarme (et effacement de la notification). */
class CouperReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Sonnerie.arreter()
        context.getSystemService(NotificationManager::class.java)?.cancel(ProximityService.NOTIF_ALARME)
    }
}
