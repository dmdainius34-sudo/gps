package lt.example.gnss

import android.app.Activity
import android.graphics.Color
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.Gravity
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Earth
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import java.io.File
import java.util.Locale
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Šiaurės kalibravimo pagal Google VPS perdavimas į pagrindinį langą.
 * k = tikrasis azimutas − žaidimo (giroskopo) rėmo azimutas tuo pačiu momentu (nugarėlės ašis −Z); el – nugarėlės aukštis.
 * Pagrindinis langas, grįžus ir atsinaujinus jutikliams, tikrąjį azimutą gauna kaip giroskopo rėmo azimutą + k.
 */
object VpsCal {
    const val MAX_YAW_ACC = 3.0                  // priimama tik tada, kai VPS kryptis ±3° ar tiksliau
    @Volatile var k: Double? = null
    @Volatile var el = 0.0
    @Volatile var acc = 0.0
    @Volatile var ms = 0L
    fun take(): Triple<Double, Double, Double>? {
        val v = k ?: return null; k = null
        return if (System.currentTimeMillis() - ms < 120_000L) Triple(v, el, acc) else null
    }
}

/**
 * ARCore bandymas: Google VPS (Geospatial) pagal kameros vaizdą ir Street View nustato vietą ir kryptį – nepriklausomai nuo GNSS atspindžių.
 * Rodoma ir lyginama su Vault padėtimi bei kryptimi; įrašoma į cache/arcore_log.csv.
 * Autorizacija – be rakto (keyless): Google Cloud projekte įjungtas ARCore API ir Android OAuth klientas (paketas + SHA-1).
 */
class ArTestActivity : Activity(), GLSurfaceView.Renderer, SensorEventListener {
    private val calib by lazy { intent?.getBooleanExtra("calib", false) == true }
    private lateinit var btn: Button
    private val sm by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }
    private val rotM = FloatArray(9); @Volatile private var rotOk = false
    @Volatile private var lastAz = Double.NaN; @Volatile private var lastAcc = 99.0
    private var frames = 0L
    private var locMs = 0L; private var prevAcc = 99.0
    private val accHist = ArrayDeque<Pair<Long, Double>>()
    override fun onSensorChanged(e: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(rotM, e.values); rotOk = true
        if (vh0.isNaN()) LiveRtk.heading?.let { h -> vh0 = h; g0 = gameBack().first }
    }
    private var vh0 = Double.NaN; private var g0 = 0.0
    private fun liveVaultHeading(): Double? = if (vh0.isNaN() || !rotOk) null else ((vh0 + SunCal.wrap(gameBack().first - g0)) % 360.0 + 360.0) % 360.0
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    /** Nugarėlės (−Z) azimutas ir aukštis žaidimo (giroskopo) rėme – tas pats jutiklis kaip pagrindiniame lange. */
    private fun gameBack(): Pair<Double, Double> {
        val e = -rotM[2].toDouble(); val n = -rotM[5].toDouble(); val u = -rotM[8].toDouble()
        return ((Math.toDegrees(kotlin.math.atan2(e, n)) + 360.0) % 360.0) to Math.toDegrees(kotlin.math.asin(u.coerceIn(-1.0, 1.0)))
    }
    private var session: Session? = null
    private lateinit var gl: GLSurfaceView
    private lateinit var tv: TextView
    private var tex = 0
    private var installAsked = false
    private var logW: java.io.BufferedWriter? = null
    private var lastLog = 0L
    @Volatile private var trend = ""
    @Volatile private var vpsInfo = ""          // VPS aprėpties patikros rezultatas
    private var vpsAt: DoubleArray? = null      // kur paskutinį kartą tikrinta

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        gl = GLSurfaceView(this).apply { preserveEGLContextOnPause = true; setEGLContextClientVersion(2); setRenderer(this@ArTestActivity); renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY }
        tv = TextView(this).apply { setTextColor(Color.WHITE); setBackgroundColor(0xCC0B1020.toInt()); textSize = 16f; setPadding(32, 32, 32, 32); text = "ARCore paleidžiamas…" }
        setContentView(FrameLayout(this).apply {
            addView(gl, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))   // kameros vaizdas – kad matytumėte, kur nukreipta
            addView(tv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP))
            btn = Button(this@ArTestActivity).apply {
                textSize = 18f; isEnabled = false; text = "Laukiama ±%.0f° – priims automatiškai".format(Locale.US, VpsCal.MAX_YAW_ACC)
                visibility = if (calib) android.view.View.VISIBLE else android.view.View.GONE
                setOnClickListener { accept() }
            }
            addView(btn, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = (48 * resources.displayMetrics.density).toInt() })
        })
        (sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) ?: sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR))?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    /** Šiaurė pagal VPS: kameros (VPS) azimutas − giroskopo rėmo azimutas tuo pačiu momentu; pritaikoma grįžus į pagrindinį langą. */
    private fun accept() {
        val az = lastAz; val acc = lastAcc
        if (az.isNaN() || acc > VpsCal.MAX_YAW_ACC || !rotOk) return
        val (g, el) = gameBack()
        if (kotlin.math.abs(el) > 45.0) { android.widget.Toast.makeText(this, "Laikykite planšetę stačią (kamera – į pastatus)", android.widget.Toast.LENGTH_SHORT).show(); return }
        done(SunCal.wrap(az - g), el, acc)
    }

    /**
     * Automatinis priėmimas: kiekvienu kadru k = VPS azimutas − giroskopo azimutas (tą pačią akimirką), kai VPS ±3° ar geriau,
     * planšetė stačia ir nesisuka greitai. Surinkus ≥ AUTO_N reikšmių per ≤ 4 s su sklaida ≤ 1,5° – priimamas vidurkis.
     */
    private val kBuf = ArrayDeque<Pair<Long, Double>>()
    private var gPrev = Double.NaN
    @Volatile private var finished = false
    private val AUTO_N = 40
    private var calStartMs = 0L; private var bestAcc = 99.0
    /** Per 60 s VPS nepasiekė ±3° – kalibravimo nebus (per tamsu arba nėra atpažįstamų pastatų). */
    private fun hopeless(now: Long) = calib && calStartMs > 0 && now - calStartMs > 60_000L && bestAcc > VpsCal.MAX_YAW_ACC
    private val NO_CAL = "❌ Kalibravimo nebus: VPS neatpažįsta vietos (per tamsu arba nėra pastatų). Bandykite dieną"
    private fun autoSample(az: Double, acc: Double, now: Long): String {
        if (calStartMs == 0L) calStartMs = now
        bestAcc = minOf(bestAcc, acc)
        if (!calib || !rotOk || finished) return ""
        val (g, el) = gameBack()
        val dg = if (gPrev.isNaN()) 99.0 else kotlin.math.abs(SunCal.wrap(g - gPrev)); gPrev = g
        while (kBuf.isNotEmpty() && now - kBuf.first().first > 4_000L) kBuf.removeFirst()
        when {
            acc > VpsCal.MAX_YAW_ACC -> { kBuf.clear(); return "" }
            kotlin.math.abs(el) > 45.0 -> return "Laikykite planšetę stačią"
            dg > 1.0 -> return "Sukite lėčiau…"
        }
        kBuf.addLast(now to SunCal.wrap(az - g))
        // vidurkis apskritime ir didžiausias nuokrypis
        val sx = kBuf.sumOf { kotlin.math.sin(Math.toRadians(it.second)) }; val cx = kBuf.sumOf { kotlin.math.cos(Math.toRadians(it.second)) }
        val mean = Math.toDegrees(kotlin.math.atan2(sx, cx))
        val dev = kBuf.maxOf { kotlin.math.abs(SunCal.wrap(it.second - mean)) }
        if (dev > 1.5) { while (kBuf.size > 1 && kotlin.math.abs(SunCal.wrap(kBuf.first().second - kBuf.last().second)) > 1.5) kBuf.removeFirst(); return "Kalibruojama… (nestabilu, renkama iš naujo)" }
        if (kBuf.size >= AUTO_N) { finished = true; runOnUiThread { done(mean, el, acc) }; return "✅ Priimta" }
        return "Kalibruojama… %d%%".format(Locale.US, 100 * kBuf.size / AUTO_N)
    }

    private fun done(k: Double, el: Double, acc: Double) {
        finished = true
        VpsCal.k = k; VpsCal.el = el; VpsCal.acc = acc; VpsCal.ms = System.currentTimeMillis()
        try { (getSystemService(VIBRATOR_SERVICE) as? android.os.Vibrator)?.let { v ->
            if (android.os.Build.VERSION.SDK_INT >= 26) v.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 60, 60, 60), -1)) else @Suppress("DEPRECATION") v.vibrate(150) } } catch (_: Exception) {}
        finish()
    }

    override fun onResume() {
        super.onResume()
        try {
            if (session == null) {
                when (ArCoreApk.getInstance().requestInstall(this, !installAsked)) {
                    ArCoreApk.InstallStatus.INSTALL_REQUESTED -> { installAsked = true; return }
                    else -> {}
                }
                val s = Session(this)
                if (!s.isGeospatialModeSupported(Config.GeospatialMode.ENABLED)) { tv.text = "Šis prietaisas nepalaiko ARCore Geospatial"; return }
                s.configure(s.config.apply { geospatialMode = Config.GeospatialMode.ENABLED; focusMode = Config.FocusMode.AUTO })
                session = s
            }
            session?.resume(); gl.onResume()
        } catch (e: Exception) { tv.text = "ARCore klaida: ${e.javaClass.simpleName}: ${e.message}" }
    }

    override fun onPause() {
        super.onPause()
        try { gl.onPause(); session?.pause() } catch (_: Exception) {}
    }

    override fun onDestroy() {
        super.onDestroy()
        try { sm.unregisterListener(this) } catch (_: Exception) {}   // atjungiama tik dabar – pagrindinis langas jau klauso to paties jutiklio (rėmas nepasikeičia)
        try { session?.close() } catch (_: Exception) {}
        try { logW?.close() } catch (_: Exception) {}
    }

    private var prog = 0
    private val quad = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
    private val quadBuf = java.nio.ByteBuffer.allocateDirect(32).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer().apply { put(quad); position(0) }
    private val uvBuf = java.nio.ByteBuffer.allocateDirect(32).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()

    override fun onSurfaceCreated(g: GL10?, c: EGLConfig?) {
        val ids = IntArray(1); GLES20.glGenTextures(1, ids, 0); tex = ids[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        session?.setCameraTextureName(tex)
        fun sh(t: Int, src: String) = GLES20.glCreateShader(t).also { GLES20.glShaderSource(it, src); GLES20.glCompileShader(it) }
        prog = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, sh(GLES20.GL_VERTEX_SHADER, "attribute vec4 p; attribute vec2 t; varying vec2 v; void main(){ gl_Position = p; v = t; }"))
            GLES20.glAttachShader(it, sh(GLES20.GL_FRAGMENT_SHADER, "#extension GL_OES_EGL_image_external : require\nprecision mediump float; varying vec2 v; uniform samplerExternalOES s; void main(){ gl_FragColor = texture2D(s, v); }"))
            GLES20.glLinkProgram(it)
        }
    }

    private fun drawCamera(frame: com.google.ar.core.Frame) {
        if (prog == 0 || frame.timestamp == 0L) return
        quadBuf.position(0); uvBuf.position(0)
        frame.transformCoordinates2d(com.google.ar.core.Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES, quadBuf, com.google.ar.core.Coordinates2d.TEXTURE_NORMALIZED, uvBuf)
        quadBuf.position(0); uvBuf.position(0)
        GLES20.glUseProgram(prog)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex)
        val ap = GLES20.glGetAttribLocation(prog, "p"); val at = GLES20.glGetAttribLocation(prog, "t")
        GLES20.glVertexAttribPointer(ap, 2, GLES20.GL_FLOAT, false, 0, quadBuf); GLES20.glEnableVertexAttribArray(ap)
        GLES20.glVertexAttribPointer(at, 2, GLES20.GL_FLOAT, false, 0, uvBuf); GLES20.glEnableVertexAttribArray(at)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(ap); GLES20.glDisableVertexAttribArray(at)
    }

    override fun onSurfaceChanged(g: GL10?, w: Int, h: Int) { session?.setDisplayGeometry(windowManager.defaultDisplay.rotation, maxOf(w, 1), maxOf(h, 1)) }

    override fun onDrawFrame(g: GL10?) {
        val s = session ?: return
        if (tex != 0) s.setCameraTextureName(tex)
        val msg = try {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            val frame = s.update()
            drawCamera(frame)
            val earth = s.earth
            when {
                frame.camera.trackingState != TrackingState.TRACKING -> "Kamera: ${frame.camera.trackingState} – lėtai pajudinkite planšetę, kad kamera matytų aplinką"
                earth == null -> "Earth nepasiekiamas"
                earth.earthState != Earth.EarthState.ENABLED -> "Google VPS: ${earth.earthState}" + when (earth.earthState) {
                    Earth.EarthState.ERROR_NOT_AUTHORIZED -> "\nReikia Google Cloud projekto su ARCore API ir Android OAuth klientu (lt.example.gnss + SHA-1)"
                    else -> "" }
                earth.trackingState != TrackingState.TRACKING -> "Google VPS: ieškoma (nukreipkite kamerą į pastatus, gatvę)…"
                else -> {
                    val p = earth.cameraGeospatialPose
                    // kameros žiūrėjimo kryptis (−Z) Rytai–Viršus–Pietūs sistemoje -> azimutas nuo šiaurės
                    val q = p.eastUpSouthQuaternion
                    val (x, y, z, w) = listOf(q[0].toDouble(), q[1].toDouble(), q[2].toDouble(), q[3].toDouble())
                    val fx = -(2 * (x * z + w * y)); val fz = -(1 - 2 * (x * x + y * y))
                    val az = (Math.toDegrees(kotlin.math.atan2(fx, -fz)) + 360.0) % 360.0
                    checkVps(s, p.latitude, p.longitude)
                    val vp = LiveRtk.ownPos()
                    val d = vp?.let { PositionSolver.horizDist(it[0], it[1], p.latitude, p.longitude) }
                    // Vault kryptis: pagrindinis langas sustabdytas (LiveRtk.heading nebeatnaujinama) – tęsiama giroskopu nuo atidarymo akimirkos
                    val vh = liveVaultHeading()
                    log(p.latitude, p.longitude, p.altitude, p.horizontalAccuracy, az, p.orientationYawAccuracy, vp, vh)
                    lastAz = az; lastAcc = p.orientationYawAccuracy
                    val nowMs = System.currentTimeMillis()
                    if (p.orientationYawAccuracy < prevAcc - 3.0 || (p.orientationYawAccuracy < 20.0 && prevAcc >= 20.0)) locMs = nowMs   // staigus pagerėjimas – VPS atpažino
                    prevAcc = p.orientationYawAccuracy
                    accHist.addLast(nowMs to p.orientationYawAccuracy); while (accHist.size > 1 && nowMs - accHist.first().first > 5_000L) accHist.removeFirst()
                    val dAcc = p.orientationYawAccuracy - accHist.first().second
                    trend = when { dAcc < -0.3 -> "↓ gerėja"; dAcc > 0.3 -> "↑ blogėja"; else -> "→ pastovu" }
                    val auto = autoSample(az, p.orientationYawAccuracy, nowMs)
                    if (calib) runOnUiThread {
                        val ok = p.orientationYawAccuracy <= VpsCal.MAX_YAW_ACC
                        btn.isEnabled = ok
                        btn.text = when {
                            auto.isNotEmpty() -> auto
                            hopeless(nowMs) -> "Kalibravimo nebus – bandykite dieną"
                            ok -> "Priimti šiaurę (±%.1f°)".format(Locale.US, p.orientationYawAccuracy)
                            else -> "Laukiama ±%.1f° (dabar ±%.1f°) – priims automatiškai".format(Locale.US, VpsCal.MAX_YAW_ACC, p.orientationYawAccuracy)
                        }
                    }
                    (if (p.orientationYawAccuracy > 10.0) "⏳ VPS dar neatpažino vietos – kol kas GPS + kompasas.\nLėtai vedžiokite kamerą per pastatų fasadus 10–30 m atstumu…\n"
                     else "✅ Google VPS atpažino vietą pagal kamerą\n") +
                        "vieta: %.7f, %.7f  ±%.1f m\n".format(Locale.US, p.latitude, p.longitude, p.horizontalAccuracy) +
                        "kryptis (kamera): %.1f°  ±%.1f°\n".format(Locale.US, az, p.orientationYawAccuracy) +
                        (if (d != null) "Vault: %.7f, %.7f  ±%.1f m – skirtumas %.1f m\n".format(Locale.US, vp[0], vp[1], vp[2], d) else "Vault padėties nėra (įjunkite palydovus)\n") +
                        (if (vh != null) "Vault kryptis: %.1f° – skirtumas %+.1f°".format(Locale.US, (vh + 360) % 360, SunCal.wrap(az - vh)) else "")
                }
            }
        } catch (e: Exception) { "ARCore: ${e.javaClass.simpleName}: ${e.message}" }
        frames++
        val blink = if ((System.currentTimeMillis() / 500L) % 2L == 0L) "●" else "○"
        val fixTxt = if (locMs > 0) "📍 VPS atpažino " + java.text.SimpleDateFormat("HH:mm:ss", Locale.US).format(java.util.Date(locMs)) else "📍 VPS dar neatpažino"
        val head = "$blink veikia · kadrų $frames · $fixTxt" + (if (trend.isNotEmpty()) " · tikslumas $trend" else "")
        val full = listOf(head, if (hopeless(System.currentTimeMillis())) NO_CAL else "", vpsInfo, msg).filter { it.isNotEmpty() }.joinToString("\n")
        runOnUiThread { tv.text = full }
    }

    /** Google VPS aprėpties patikra: ar šioje vietoje Google turi duomenų vietai atpažinti pagal kamerą. Kartojama pasislinkus >50 m. */
    private fun checkVps(s: Session, lat: Double, lon: Double) {
        val a = vpsAt
        if (a != null && PositionSolver.horizDist(a[0], a[1], lat, lon) < 50.0) return
        vpsAt = doubleArrayOf(lat, lon); vpsInfo = "VPS aprėptis: tikrinama…"
        try {
            s.checkVpsAvailabilityAsync(lat, lon) { r ->
                vpsInfo = when (r) {
                    com.google.ar.core.VpsAvailability.AVAILABLE -> "✅ VPS aprėptis: šioje vietoje YRA"
                    com.google.ar.core.VpsAvailability.UNAVAILABLE -> "❌ VPS aprėptis: šioje vietoje NĖRA – eikite prie gatvės su Street View"
                    else -> { vpsAt = null; "VPS aprėptis: nepavyko patikrinti ($r)" }
                }
            }
        } catch (e: Exception) { vpsInfo = "VPS aprėptis: klaida ${e.javaClass.simpleName}"; }
    }

    private fun log(lat: Double, lon: Double, h: Double, acc: Double, az: Double, azAcc: Double, vp: DoubleArray?, vh: Double?) {
        val now = System.currentTimeMillis(); if (now - lastLog < 1_000L) return; lastLog = now
        try {
            if (logW == null) {
                val f = File(cacheDir, "arcore_log.csv"); val fresh = !f.exists()
                logW = java.io.BufferedWriter(java.io.FileWriter(f, true)).also { if (fresh) it.write("laikas_ms,vps_lat,vps_lon,vps_h,vps_hacc_m,vps_kryptis,vps_kryptis_acc,vault_lat,vault_lon,vault_hacc,vault_kryptis\n") }
            }
            logW?.write(String.format(Locale.US, "%d,%.8f,%.8f,%.2f,%.2f,%.2f,%.2f,%s,%s,%s,%s\n", now, lat, lon, h, acc, az, azAcc,
                vp?.let { "%.8f".format(Locale.US, it[0]) } ?: "", vp?.let { "%.8f".format(Locale.US, it[1]) } ?: "", vp?.let { "%.2f".format(Locale.US, it[2]) } ?: "",
                vh?.let { "%.2f".format(Locale.US, it) } ?: ""))
            logW?.flush()
        } catch (_: Exception) {}
    }
}
