package fr.brunomenon.alarmeproximite

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class MainActivity : Activity() {

    private companion object {
        const val REQ_PERMISSIONS = 10
        const val ARDOISE = 0xFF3A5169.toInt()
        const val VERMILLON = 0xFFB5462F.toInt()
        const val FOND = 0xFFFDFCF9.toInt()
        const val TEXTE = 0xFF222222.toInt()
        const val DISCRET = 0xFF555555.toInt()
        const val CURSEUR_MAX = 2000
    }

    private val reseau = Executors.newSingleThreadExecutor()
    private lateinit var carte: MapView
    private lateinit var champAdresse: EditText
    private lateinit var resultats: LinearLayout
    private lateinit var texteCible: TextView
    private lateinit var champRayon: EditText
    private lateinit var curseurRayon: SeekBar
    private lateinit var boutonDemarrer: Button
    private lateinit var boutonArreter: Button
    private lateinit var texteEtat: TextView
    private lateinit var reglages: LinearLayout

    private var marqueurCible: Marker? = null
    private var cercleCible: Polygon? = null
    private var marqueurMoi: Marker? = null

    private fun dp(v: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().apply {
            load(applicationContext, getSharedPreferences("osmdroid", MODE_PRIVATE))
            userAgentValue = packageName // exigé par la politique d'usage des tuiles OpenStreetMap
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tuiles")
        }
        setContentView(construireInterface())
        afficherCible()
        Prefs.cible(this)?.let {
            dessinerCible()
            carte.controller.setZoom(15.0)
            carte.controller.setCenter(GeoPoint(it.lat, it.lon))
        }
    }

    // ---------------------------------------------------------------- Interface

    private fun construireInterface(): View {
        val racine = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(FOND)
        }
        racine.setOnApplyWindowInsetsListener { v, insets ->
            // Android 15 affiche les applications bord à bord : on évite les barres système et le clavier.
            if (Build.VERSION.SDK_INT >= 30) {
                val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
                v.setPadding(b.left, b.top, b.right, b.bottom)
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            }
            insets
        }

        racine.addView(TextView(this).apply {
            text = "Alarme de proximité"
            setTextColor(Color.WHITE)
            setBackgroundColor(ARDOISE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.SERIF
            setPadding(dp(16), dp(12), dp(16), dp(12))
            isFocusable = false
        })

        val contenu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        racine.addView(contenu, LinearLayout.LayoutParams(-1, 0, 1f))

        // 1. Recherche d'adresse
        champAdresse = EditText(this).apply {
            hint = "Adresse, ex. 12 rue de la Mairie, Auch"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            isSingleLine = true
            setTextColor(TEXTE)
            minHeight = dp(48)
            contentDescription = "Adresse de destination"
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEARCH) { chercher(); true } else false
            }
        }
        val ligneRecherche = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(champAdresse, LinearLayout.LayoutParams(0, -2, 1f))
            addView(bouton("Chercher", primaire = true) { chercher() })
        }
        contenu.addView(ligneRecherche)
        resultats = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        contenu.addView(resultats)
        contenu.addView(petitTexte("Ou touchez la carte pour placer la destination."))

        // Carte
        carte = MapView(this).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(6.0)
            controller.setCenter(GeoPoint(46.6, 2.4))
            contentDescription = "Carte. Touchez un point pour en faire la destination."
            // Attribution OpenStreetMap exigée par la politique d'usage des tuiles.
            overlays.add(CopyrightOverlay(this@MainActivity).apply { setAlignBottom(true); setAlignRight(true) })
            overlays.add(0, MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                    choisirPoint(p.latitude, p.longitude)
                    return true
                }
                override fun longPressHelper(p: GeoPoint): Boolean = false
            }))
        }
        contenu.addView(carte, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(4) })

        texteCible = TextView(this).apply {
            setTextColor(TEXTE)
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(6), 0, dp(6))
        }
        contenu.addView(texteCible)

        // 2. Rayon
        champRayon = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            imeOptions = EditorInfo.IME_ACTION_DONE
            setText(Prefs.rayon(this@MainActivity).toString())
            setTextColor(TEXTE)
            minHeight = dp(48)
            minEms = 4
            contentDescription = "Rayon de déclenchement en mètres"
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_DONE) { appliquerRayon(text.toString().toIntOrNull()); masquerClavier(); true } else false
            }
            setOnFocusChangeListener { _, focus -> if (!focus) appliquerRayon(text.toString().toIntOrNull()) }
        }
        curseurRayon = SeekBar(this).apply {
            max = CURSEUR_MAX - Prefs.RAYON_MIN
            progress = Prefs.rayon(this@MainActivity).coerceAtMost(CURSEUR_MAX) - Prefs.RAYON_MIN
            progressTintList = ColorStateList.valueOf(ARDOISE)
            thumbTintList = ColorStateList.valueOf(ARDOISE)
            minimumHeight = dp(48)
            contentDescription = "Rayon de déclenchement, curseur"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, valeur: Int, parUtilisateur: Boolean) {
                    if (parUtilisateur) appliquerRayon(arrondir10(valeur + Prefs.RAYON_MIN), depuisCurseur = true)
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        }
        contenu.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@MainActivity).apply { text = "Rayon (m)"; setTextColor(TEXTE) })
            addView(champRayon)
            addView(curseurRayon, LinearLayout.LayoutParams(0, -2, 1f))
        })

        // 3. Commandes
        boutonDemarrer = bouton("Démarrer", primaire = true) { demarrer() }
        boutonArreter = bouton("Arrêter", primaire = false) { arreter() }
        contenu.addView(ligne(boutonDemarrer, boutonArreter))
        contenu.addView(ligne(
            bouton("Tester la sonnerie", primaire = false) { testerSonnerie() },
            bouton("Ma position", primaire = false) { centrerSurMoi() },
        ))

        texteEtat = TextView(this).apply {
            setTextColor(TEXTE)
            setPadding(0, dp(6), 0, dp(6))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            text = "Surveillance inactive."
        }
        contenu.addView(texteEtat)

        reglages = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        contenu.addView(reglages)
        return racine
    }

    private fun bouton(texte: String, primaire: Boolean, action: () -> Unit) = Button(this).apply {
        text = texte
        isAllCaps = false
        minHeight = dp(48)
        backgroundTintList = ColorStateList.valueOf(if (primaire) ARDOISE else Color.WHITE)
        setTextColor(if (primaire) Color.WHITE else ARDOISE)
        setOnClickListener { action() }
    }

    private fun ligne(a: View, b: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(a, LinearLayout.LayoutParams(0, -2, 1f))
        addView(b, LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun petitTexte(t: String) = TextView(this).apply {
        text = t
        setTextColor(DISCRET)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
    }

    private fun masquerClavier() {
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(window.decorView.windowToken, 0)
    }

    private fun message(t: String) {
        texteEtat.text = t
    }

    // ---------------------------------------------------------------- Destination

    private fun chercher() {
        val q = champAdresse.text.toString().trim()
        resultats.removeAllViews()
        if (q.length < 3) { message("Saisissez au moins trois caractères."); return }
        masquerClavier()
        message("Recherche en cours…")
        reseau.execute {
            val res = try { Result.success(Geo.rechercher(q)) } catch (e: Exception) { Result.failure(e) }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                res.onSuccess { liste ->
                    if (liste.isEmpty()) { message("Aucune adresse trouvée."); return@onSuccess }
                    message("${liste.size} adresse(s) trouvée(s). Choisissez-en une.")
                    liste.forEach { a ->
                        resultats.addView(Button(this).apply {
                            text = a.libelle
                            isAllCaps = false
                            gravity = Gravity.START or Gravity.CENTER_VERTICAL
                            minHeight = dp(48)
                            backgroundTintList = ColorStateList.valueOf(Color.WHITE)
                            setTextColor(TEXTE)
                            setOnClickListener {
                                definirCible(Cible(a.lat, a.lon, a.libelle))
                                carte.controller.setZoom(16.0)
                                carte.controller.setCenter(GeoPoint(a.lat, a.lon))
                                resultats.removeAllViews()
                            }
                        })
                    }
                }.onFailure { e ->
                    message("Recherche impossible (${e.message}). Touchez la carte pour placer le point.")
                }
            }
        }
    }

    private fun choisirPoint(lat: Double, lon: Double) {
        val c = Cible(lat, lon, "")
        definirCible(c)
        reseau.execute {
            val lib = Geo.inverse(lat, lon) ?: return@execute
            runOnUiThread {
                // n'écrase le libellé que si la destination n'a pas changé entre-temps
                if (Prefs.cible(this) == c) definirCible(c.copy(libelle = lib), annoncer = false, relancer = false)
            }
        }
    }

    private fun definirCible(c: Cible, annoncer: Boolean = true, relancer: Boolean = true) {
        Prefs.enregistrerCible(this, c)
        dessinerCible()
        afficherCible()
        if (annoncer) message("Destination enregistrée.")
        if (relancer && ProximityService.enCours) lancerService() // le service relit la destination
    }

    private fun afficherCible() {
        val c = Prefs.cible(this)
        texteCible.text = if (c == null) "Aucune destination choisie." else
            "Destination : ${c.libelle.ifBlank { "point choisi" }} (${"%.5f".format(java.util.Locale.US, c.lat)}, ${"%.5f".format(java.util.Locale.US, c.lon)})"
    }

    private fun dessinerCible() {
        val c = Prefs.cible(this) ?: return
        val centre = GeoPoint(c.lat, c.lon)
        val cercle = cercleCible ?: Polygon(carte).also {
            it.fillPaint.color = Color.argb(30, 181, 70, 47)
            it.outlinePaint.color = VERMILLON
            it.outlinePaint.strokeWidth = dp(2).toFloat()
            carte.overlays.add(it)
            cercleCible = it
        }
        cercle.points = Polygon.pointsAsCircle(centre, Prefs.rayon(this).toDouble())
        val m = marqueurCible ?: Marker(carte).also {
            it.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            carte.overlays.add(it)
            marqueurCible = it
        }
        m.position = centre
        m.title = c.libelle.ifBlank { "Destination" }
        carte.invalidate()
    }

    private fun arrondir10(v: Int) = ((v / 10.0).roundToInt() * 10)

    private fun appliquerRayon(valeur: Int?, depuisCurseur: Boolean = false) {
        val r = (valeur ?: return).coerceIn(Prefs.RAYON_MIN, Prefs.RAYON_MAX)
        if (r == Prefs.rayon(this) && !depuisCurseur) { champRayon.setText(r.toString()); return }
        Prefs.enregistrerRayon(this, r)
        if (champRayon.text.toString() != r.toString()) champRayon.setText(r.toString())
        if (!depuisCurseur) curseurRayon.progress = r.coerceAtMost(CURSEUR_MAX) - Prefs.RAYON_MIN
        dessinerCible()
        if (ProximityService.enCours) lancerService() // le service relit le rayon
    }

    // ---------------------------------------------------------------- Surveillance

    private fun permissionsManquantes(): Array<String> {
        val requises = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) requises += Manifest.permission.POST_NOTIFICATIONS
        return requises.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }.toTypedArray()
    }

    private fun demarrer() {
        appliquerRayon(champRayon.text.toString().toIntOrNull())
        if (Prefs.cible(this) == null) { message("Choisissez d'abord une destination."); return }
        val manquantes = permissionsManquantes()
        if (manquantes.isNotEmpty()) requestPermissions(manquantes, REQ_PERMISSIONS) else lancerService()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_PERMISSIONS) return
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            message("La localisation précise est nécessaire. Autorisez-la dans les réglages de l'application.")
            return
        }
        lancerService()
    }

    private fun lancerService() {
        try {
            startForegroundService(Intent(this, ProximityService::class.java).setAction(ProximityService.ACTION_DEMARRER))
        } catch (e: Exception) {
            // Android refuse ce démarrage si l'application n'est pas au premier plan.
            message("Impossible de démarrer la surveillance maintenant (${e.javaClass.simpleName}). Réessayez.")
            return
        }
        majBoutons(true)
        majReglages()
    }

    private fun arreter() {
        startService(Intent(this, ProximityService::class.java).setAction(ProximityService.ACTION_ARRETER))
        majBoutons(false)
    }

    private fun testerSonnerie() {
        Sonnerie.demarrer(this)
        startActivity(Intent(this, AlarmActivity::class.java).putExtra(
            AlarmActivity.EXTRA_DETAIL, "Test : la sonnerie utilise le volume « Alarme » du téléphone.",
        ))
    }

    @SuppressLint("MissingPermission") // vérifiée juste avant
    private fun centrerSurMoi() {
        ProximityService.dernierEtat?.let { e ->
            if (e.lat != null && e.lon != null) { centrer(e.lat, e.lon); return }
        }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), REQ_PERMISSIONS + 1)
            return
        }
        val lm = getSystemService(LocationManager::class.java) ?: return
        val derniere = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { it in lm.allProviders }
            .mapNotNull { lm.getLastKnownLocation(it) }
            .maxByOrNull { it.time }
        if (derniere == null) message("Position encore inconnue. Démarrez la surveillance ou attendez le GPS.")
        else centrer(derniere.latitude, derniere.longitude)
    }

    private fun centrer(lat: Double, lon: Double) {
        placerMoi(lat, lon)
        carte.controller.setZoom(16.0)
        carte.controller.setCenter(GeoPoint(lat, lon))
    }

    private fun placerMoi(lat: Double, lon: Double) {
        val m = marqueurMoi ?: Marker(carte).also {
            it.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            it.title = "Ma position"
            carte.overlays.add(it)
            marqueurMoi = it
        }
        m.position = GeoPoint(lat, lon)
        carte.invalidate()
    }

    private fun afficherEtat(e: ProximityService.Etat) {
        val lignes = mutableListOf<String>()
        e.distance?.let { lignes += "Distance : ${Geo.formater(it)}" }
        e.precision?.let { if (it != Float.MAX_VALUE) lignes += "Précision GPS : ± ${it.roundToInt()} m" }
        lignes += e.message
        texteEtat.text = lignes.joinToString("\n")
        if (e.lat != null && e.lon != null) placerMoi(e.lat, e.lon)
        majBoutons(ProximityService.enCours)
    }

    private fun majBoutons(actif: Boolean) {
        boutonDemarrer.isEnabled = !actif
        boutonArreter.isEnabled = actif
        boutonDemarrer.alpha = if (actif) 0.5f else 1f
        boutonArreter.alpha = if (actif) 1f else 0.5f
    }

    /** Réglages qui rendent l'alarme fiable écran éteint ; chaque bouton n'apparaît que si nécessaire. */
    private fun majReglages() {
        reglages.removeAllViews()
        val pm = getSystemService(PowerManager::class.java)
        if (pm != null && !pm.isIgnoringBatteryOptimizations(packageName)) {
            reglages.addView(bouton("Ne pas restreindre la batterie (recommandé)", primaire = false) {
                // Ouvre la liste des applis non optimisées (aucune permission spéciale, conforme à Google Play).
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            })
        }
        if (Build.VERSION.SDK_INT >= 34) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm != null && !nm.canUseFullScreenIntent()) {
                reglages.addView(bouton("Autoriser l'écran d'alarme plein écran", primaire = false) {
                    startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
                })
            }
        }
    }

    // ---------------------------------------------------------------- Cycle de vie

    override fun onResume() {
        super.onResume()
        carte.onResume()
        ProximityService.ecouteur = { afficherEtat(it) }
        ProximityService.dernierEtat?.let { afficherEtat(it) }
        majBoutons(ProximityService.enCours)
        majReglages()
    }

    override fun onPause() {
        ProximityService.ecouteur = null
        carte.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        reseau.shutdownNow()
        super.onDestroy()
    }
}
