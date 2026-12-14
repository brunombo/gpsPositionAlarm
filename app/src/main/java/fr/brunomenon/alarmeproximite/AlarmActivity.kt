package fr.brunomenon.alarmeproximite

import android.app.Activity
import android.app.NotificationManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.window.OnBackInvokedDispatcher
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Écran plein, y compris par-dessus l'écran verrouillé, pour couper l'alarme. */
class AlarmActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val dp = { v: Int -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt() }
        val titre = TextView(this).apply {
            text = "Destination proche"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            gravity = Gravity.CENTER
        }
        val detail = TextView(this).apply {
            text = intent.getStringExtra(EXTRA_DETAIL).orEmpty()
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(32))
        }
        val couper = Button(this).apply {
            text = "Couper l'alarme"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTextColor(Color.parseColor(VERMILLON))
            setBackgroundColor(Color.WHITE)
            minHeight = dp(72)
            setPadding(dp(32), 0, dp(32), 0)
            setOnClickListener { couperEtFermer() }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor(VERMILLON))
            setPadding(dp(24), dp(24), dp(24), dp(24))
            addView(titre)
            addView(detail)
            addView(couper)
        })
        couper.requestFocus()

        // Retour : coupe aussi l'alarme. Sous Android 13+, le retour prédictif
        // n'appelle plus onBackPressed (obligatoire avec targetSdk 36).
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) {
                couperEtFermer()
            }
        }
    }

    // Android 8 à 12 : le retour passe encore par onBackPressed.
    @Deprecated("Conservé pour Android < 13")
    override fun onBackPressed() {
        couperEtFermer()
    }

    private fun couperEtFermer() {
        Sonnerie.arreter()
        getSystemService(NotificationManager::class.java)?.cancel(ProximityService.NOTIF_ALARME)
        finish()
    }

    companion object {
        const val EXTRA_DETAIL = "detail"
        private const val VERMILLON = "#B5462F"
    }
}
