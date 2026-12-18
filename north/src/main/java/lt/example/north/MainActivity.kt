package lt.example.north

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * „Šiaurė“: telefono krypties nustatymas pagal pastatų sienas. Pastatai – iš OpenStreetMap (aplink vietą) arba importuotas
 * GeoJSON (WGS84 ar LKS-94). Bakstelėjus sieną ir pridėjus telefoną prie jos (palei ar statmenai) – kryptis kalibruojama,
 * toliau ją seka giroskopas. Paleidus iš naujo kryptis atkuriama pagal kompasą (jei jis toje vietoje nesutrikęs).
 */
class MainActivity : Activity(), SensorEventListener {
    private lateinit var map: MapView
    private lateinit var info: TextView
    private lateinit var hint: TextView
    private lateinit var sm: SensorManager
    private lateinit var lm: LocationManager
    private val main = Handler(Looper.getMainLooper())
    private val rGame = FloatArray(9); private val rMag = FloatArray(9)
    private var decl = Double.NaN
    private var perpMode: Boolean? = null
    private val dp get() = resources.displayMetrics.density

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.BLACK
        Buildings.load(filesDir)
        sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val sp = getPreferences(Context.MODE_PRIVATE)

        val root = FrameLayout(this)
        map = MapView(this).apply {
            cLat = sp.getFloat("lat", 54.6872f).toDouble(); cLon = sp.getFloat("lon", 25.2797f).toDouble(); mpp = sp.getFloat("mpp", 0.5f).toDouble()
            onTap = { la, lo -> tap(la, lo) }
            onLong = { la, lo -> meLat = la; meLon = lo; meAcc = 2.0; Toast.makeText(this@MainActivity, "Mano vieta nustatyta ranka", Toast.LENGTH_SHORT).show(); tryRestore() }
        }
        root.addView(map, FrameLayout.LayoutParams(-1, -1))
        info = TextView(this).apply { textSize = 22f; setTextColor(Color.WHITE); setShadowLayer(6f, 0f, 0f, Color.BLACK); gravity = Gravity.CENTER
            setPadding((12 * dp).toInt(), (28 * dp).toInt(), (12 * dp).toInt(), 0) }
        root.addView(info, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        hint = TextView(this).apply { textSize = 14f; setTextColor(0xFFD4FF1A.toInt()); setShadowLayer(5f, 0f, 0f, Color.BLACK); gravity = Gravity.CENTER }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        col.addView(hint)
        fun btn(t: String, f: () -> Unit) = TextView(this).apply { text = t; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            val p = (10 * dp).toInt(); setPadding(p, p / 2, p, p / 2)
            background = GradientDrawable().apply { cornerRadius = 18 * dp; setColor(0xCC000000.toInt()) }; setOnClickListener { f() } }
        fun row(vararg v: TextView) = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            v.forEachIndexed { i, x -> addView(x, LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) marginStart = (6 * dp).toInt(); topMargin = (6 * dp).toInt() }) } }
        col.addView(row(btn("Palei sieną") { side(false) }, btn("Statmenai") { side(true) }, btn("Žurnalas") { journal() }))
        col.addView(row(btn("Pastatai (OSM)") { osm() }, btn("Importuoti") { import() }, btn("◎") { centreMe() }))
        root.addView(col, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { bottomMargin = (24 * dp).toInt() })
        // didinimas – dešiniame krašte
        val zc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL
            addView(btn("+") { map.zoom(1.5) }, LinearLayout.LayoutParams((48 * dp).toInt(), (48 * dp).toInt()))
            addView(btn("−") { map.zoom(1 / 1.5) }, LinearLayout.LayoutParams((48 * dp).toInt(), (48 * dp).toInt()).apply { topMargin = (8 * dp).toInt() }) }
        root.addView(zc, FrameLayout.LayoutParams(-2, -2, Gravity.END or Gravity.CENTER_VERTICAL).apply { marginEnd = (8 * dp).toInt() })
        setContentView(root)
        // iškviesta iš „Projektai“: kalibravus pagal sieną – siunčiama tikroji telefono kryptis atgal
        if (intent?.action == "lt.example.north.PICK_HEADING") {
            val send = btn("Siųsti kryptį į „Projektai“") {
                val h = Heading.trueHeading()
                if (h == null) Toast.makeText(this, "Pirma sukalibruokite pagal sieną (bakstelėkite sieną žemėlapyje)", Toast.LENGTH_LONG).show()
                else { setResult(RESULT_OK, android.content.Intent().putExtra("heading", h).putExtra("flat", Heading.flat)); finish() }
            }.apply { textSize = 18f; setTextColor(0xFF000000.toInt()); background = GradientDrawable().apply { cornerRadius = 24 * dp; setColor(0xFFD4FF1A.toInt()) } }
            root.addView(send, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { topMargin = (110 * dp).toInt(); marginStart = (24 * dp).toInt(); marginEnd = (24 * dp).toInt() })
        }

        sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
            ?: Toast.makeText(this, "Telefone nėra giroskopo – kryptis bus netiksli", Toast.LENGTH_LONG).show()
        sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 1)
        else startLoc()
        hint.text = if (intent?.action == "lt.example.north.PICK_HEADING") "Kalibruokite telefoną: bakstelėkite ESAMO pastato sieną (siunčiami OSM pastatai), „Palei sieną“ / „Statmenai“, rodyklę. Kai viršuje atsiras kryptis – spauskite žalią mygtuką." else "Bakstelėkite pastato sieną žemėlapyje"
        main.post(tick)
    }

    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) { startLoc() }

    private val locL = LocationListener { l -> onLoc(l) }
    private fun startLoc() {
        try {
            for (pr in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) if (lm.isProviderEnabled(pr)) {
                lm.requestLocationUpdates(pr, 2000L, 0f, locL); lm.getLastKnownLocation(pr)?.let { onLoc(it) } }
        } catch (_: SecurityException) {}
    }
    private var firstLoc = true
    private fun onLoc(l: Location) {
        // ranka nustatytos vietos (ilgas paspaudimas) netikslus palydovų fiksas nekeičia
        if (map.meAcc == 2.0 && l.accuracy > 10f) return
        map.meLat = l.latitude; map.meLon = l.longitude; map.meAcc = l.accuracy.toDouble()
        decl = GeomagneticField(l.latitude.toFloat(), l.longitude.toFloat(), l.altitude.toFloat(), System.currentTimeMillis()).declination.toDouble()
        if (firstLoc) { firstLoc = false; if (Buildings.list.isEmpty()) { centreMe(); if (intent?.action == "lt.example.north.PICK_HEADING") osm() }; tryRestore() }
    }

    override fun onSensorChanged(e: SensorEvent) {
        when (e.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR -> { SensorManager.getRotationMatrixFromVector(rGame, e.values); val (a, f) = Heading.pointing(rGame); Heading.rel = a; Heading.flat = f }
            Sensor.TYPE_ROTATION_VECTOR -> { SensorManager.getRotationMatrixFromVector(rMag, e.values); Heading.mag = Heading.pointing(rMag).first }
            Sensor.TYPE_MAGNETIC_FIELD -> Heading.fieldUt = Math.sqrt((e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]).toDouble())
        }
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    /** Paleidus: kryptis atkuriama pagal kompasą ir artimiausią kalibravimą (kompaso klaida toje vietoje). */
    private fun tryRestore() {
        if (!Heading.offset.isNaN() || map.meLat.isNaN() || decl.isNaN()) return
        val r = CalLog.nearestMag(filesDir, map.meLat, map.meLon) ?: return
        if (!Heading.magOk()) return
        if (Heading.restoreFromMag(r.magErr, decl)) Toast.makeText(this, "Kryptis atkurta pagal kompasą (kalibravimas %s)".format(Locale.US, fmt(r.ms)), Toast.LENGTH_LONG).show()
    }

    private val tick = object : Runnable { override fun run() {
        val h = Heading.trueHeading()
        info.text = if (h == null) "Kryptis nežinoma – kalibruokite pagal sieną" else
            "%.0f° %s\n%s".format(Locale.US, h, Geo.compassName(h), (if (Heading.flat) "ekrano viršus" else "kamera") + " · " + Heading.source +
                " · prieš " + ago(Heading.calMs) + if (!Heading.magOk()) " · kompasas sutrikęs" else "")
        if (Heading.offset.isNaN() && !firstLoc) tryRestore()
        main.postDelayed(this, 250)
    } }

    private fun ago(ms: Long): String { val s = (System.currentTimeMillis() - ms) / 1000; return if (s < 60) "$s s" else if (s < 3600) "${s / 60} min" else "${s / 3600} val" }
    private fun fmt(ms: Long) = SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date(ms))

    /** Bakstelėjimas: kai rodomos pusės rodyklės – parenkama pusė; kitaip – artimiausia siena. */
    private fun tap(la: Double, lo: Double) {
        val e = map.edge; val ar = map.arrows; val perp = perpMode
        if (e != null && ar != null && perp != null) {
            val tAz = Geo.azimuth(e.midLat, e.midLon, la, lo)
            val az = ar.minByOrNull { kotlin.math.abs(Geo.wrap(it - tAz)) }!!
            map.arrows = null; perpMode = null
            confirm(az, if (perp) "siena statmenai" else "siena palei")
            return
        }
        val ne = Buildings.nearestEdge(la, lo, maxOf(3.0, 30.0 * dp * map.mpp))
        map.edge = ne; map.arrows = null; perpMode = null
        hint.text = if (ne == null) (if (Buildings.list.isEmpty()) "Pastatų nėra – spauskite „Pastatai (OSM)“ arba „Importuoti“" else "Bakstelėkite arčiau sienos krašto")
            else "Siena %.1f° / %.1f° (%.0f m) – spauskite „Palei sieną“ arba „Statmenai“".format(Locale.US, ne.axis, ne.axis + 180, ne.len)
    }

    private fun side(perp: Boolean) {
        val e = map.edge ?: run { hint.text = "Pirmiausia bakstelėkite sieną žemėlapyje"; return }
        val a = if (perp) (e.axis + 90.0) % 180.0 else e.axis
        map.arrows = doubleArrayOf(a, (a + 180.0) % 360.0); perpMode = perp
        hint.text = "Bakstelėkite rodyklę (1 ar 2), į kurią pusę žiūri telefono kamera\n(gulinčio telefono – ekrano viršus)"
    }

    private fun confirm(az: Double, how: String) {
        AlertDialog.Builder(this).setTitle("Telefonas žiūri %.1f° (%s)?".format(Locale.US, az, Geo.compassName(az)))
            .setMessage(if (how.contains("statmenai")) "Stačias telefonas – nugarėlė (kamera) prigludusi prie sienos; arba gulinčio viršus atremtas į sieną."
                else "Gulintis telefonas – šonu prie sienos; arba stačias – šonu prigludęs, kamera žiūri išilgai sienos.")
            .setPositiveButton("Kalibruoti") { _, _ ->
                if (Heading.rel.isNaN()) { Toast.makeText(this, "Giroskopas dar neparuoštas", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                val corr = Heading.calibrate(az, how)
                val magErr = if (Heading.magOk() && !Heading.mag.isNaN() && !decl.isNaN()) Geo.wrap(Heading.mag + decl - az) else Double.NaN
                val e = map.edge
                CalLog.add(filesDir, CalLog.Rec(System.currentTimeMillis(), if (map.meLat.isNaN()) e?.midLat ?: Double.NaN else map.meLat,
                    if (map.meLat.isNaN()) e?.midLon ?: Double.NaN else map.meLon, az, corr, magErr, how))
                hint.text = "Kalibruota: %.1f°%s".format(Locale.US, az, if (corr.isNaN()) "" else ", pataisa %+.1f°".format(Locale.US, corr))
            }.setNegativeButton("Atgal") { _, _ -> hint.text = "Bakstelėkite pastato sieną žemėlapyje" }.show()
    }

    private fun journal() {
        val rs = CalLog.all(filesDir).sortedByDescending { it.ms }
        if (rs.isEmpty()) { Toast.makeText(this, "Kalibravimų dar nėra", Toast.LENGTH_SHORT).show(); return }
        val names = rs.map { "%s  %s  %.0f°%s".format(Locale.US, fmt(it.ms), it.how, it.trueAz,
            if (it.magErr.isNaN()) " · be kompaso" else " · kompaso klaida %+.0f°".format(Locale.US, it.magErr)) }.toTypedArray()
        val sel = BooleanArray(rs.size)
        AlertDialog.Builder(this).setTitle("Kalibravimų žurnalas – pažymėkite trinti")
            .setMultiChoiceItems(names, sel) { _, i, on -> sel[i] = on }
            .setPositiveButton("Ištrinti pažymėtus") { _, _ -> CalLog.write(filesDir, rs.filterIndexed { i, _ -> !sel[i] }.sortedBy { it.ms }) }
            .setNegativeButton("Uždaryti", null).show()
    }

    private fun centreMe() {
        if (map.meLat.isNaN()) { Toast.makeText(this, "Vieta dar nežinoma (ilgai palaikius žemėlapį – nustatyti ranka)", Toast.LENGTH_LONG).show(); return }
        map.cLat = map.meLat; map.cLon = map.meLon; map.mpp = 0.4; map.invalidate()
    }

    /** OSM pastatai aplink žemėlapio centrą (400 m). */
    private fun osm() {
        val la = map.cLat; val lo = map.cLon
        hint.text = "Siunčiami pastatai iš OpenStreetMap…"
        thread {
            // pagrindinis Overpass serveris dažnai atsako 429 (per daug užklausų) – bandomi atsarginiai
            val servers = listOf("https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter",
                "https://overpass.private.coffee/api/interpreter", "https://maps.mail.ru/osm/tools/overpass/api/interpreter")
            val body = ("data=" + URLEncoder.encode(Buildings.overpassQuery(la, lo, 400), "UTF-8")).toByteArray()
            var res = "Nepavyko gauti pastatų"
            for ((i, u) in servers.withIndex()) {
                main.post { hint.text = "Siunčiami pastatai iš OpenStreetMap (serveris ${i + 1}/${servers.size})…" }
                val r = try {
                    val c = URL(u).openConnection() as HttpURLConnection
                    c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15_000; c.readTimeout = 60_000
                    c.setRequestProperty("User-Agent", "SiaureApp/1.0")
                    c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    c.outputStream.use { it.write(body) }
                    if (c.responseCode != 200) { res = "Serveriai užimti (HTTP ${c.responseCode}) – pabandykite po minutės"; null } else {
                        val n = Buildings.add(Buildings.parseOverpass(c.inputStream.bufferedReader().readText())); Buildings.save(filesDir)
                        "Pastatų pridėta: $n (iš viso ${Buildings.list.size})"
                    }
                } catch (e: Exception) { res = "Nepavyko: ${e.message}"; null }
                if (r != null) { res = r; break }
            }
            main.post { hint.text = res; map.invalidate() }
        }
    }

    private fun import() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }, 7)
    }

    @Deprecated("Activity API")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        val u = data?.data ?: return
        if (req != 7 || res != RESULT_OK) return
        thread {
            val msg = try {
                val txt = contentResolver.openInputStream(u)!!.bufferedReader().readText()
                val xs = if (txt.contains("\"elements\"")) Buildings.parseOverpass(txt) else Buildings.parseGeoJson(txt)
                val n = Buildings.add(xs); Buildings.save(filesDir)
                xs.firstOrNull()?.let { main.post { map.cLat = it[0]; map.cLon = it[1]; map.invalidate() } }
                "Importuota kontūrų: $n (iš viso ${Buildings.list.size})"
            } catch (e: Exception) { "Importuoti nepavyko: ${e.message}" }
            main.post { hint.text = msg }
        }
    }

    override fun onPause() {
        super.onPause()
        getPreferences(Context.MODE_PRIVATE).edit().putFloat("lat", map.cLat.toFloat()).putFloat("lon", map.cLon.toFloat()).putFloat("mpp", map.mpp.toFloat()).apply()
    }

    override fun onDestroy() {
        sm.unregisterListener(this); try { lm.removeUpdates(locL) } catch (_: Exception) {}
        main.removeCallbacks(tick); super.onDestroy()
    }

}
