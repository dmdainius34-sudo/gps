package lt.example.gnss

import android.app.Activity
import android.graphics.Color
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.Gravity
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
 * ARCore bandymas: Google VPS (Geospatial) pagal kameros vaizdą ir Street View nustato vietą ir kryptį – nepriklausomai nuo GNSS atspindžių.
 * Rodoma ir lyginama su Vault padėtimi bei kryptimi; įrašoma į cache/arcore_log.csv.
 * Autorizacija – be rakto (keyless): Google Cloud projekte įjungtas ARCore API ir Android OAuth klientas (paketas + SHA-1).
 */
class ArTestActivity : Activity(), GLSurfaceView.Renderer {
    private var session: Session? = null
    private lateinit var gl: GLSurfaceView
    private lateinit var tv: TextView
    private var tex = 0
    private var installAsked = false
    private var logW: java.io.BufferedWriter? = null
    private var lastLog = 0L
    @Volatile private var vpsInfo = ""          // VPS aprėpties patikros rezultatas
    private var vpsAt: DoubleArray? = null      // kur paskutinį kartą tikrinta

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        gl = GLSurfaceView(this).apply { preserveEGLContextOnPause = true; setEGLContextClientVersion(2); setRenderer(this@ArTestActivity); renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY }
        tv = TextView(this).apply { setTextColor(Color.WHITE); setBackgroundColor(0xCC0B1020.toInt()); textSize = 16f; setPadding(32, 32, 32, 32); text = "ARCore paleidžiamas…" }
        setContentView(FrameLayout(this).apply {
            addView(gl, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))   // kameros vaizdas – kad matytumėte, kur nukreipta
            addView(tv, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP))
        })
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
                    val vh = LiveRtk.heading
                    log(p.latitude, p.longitude, p.altitude, p.horizontalAccuracy, az, p.orientationYawAccuracy, vp, vh)
                    (if (p.orientationYawAccuracy > 10.0) "⏳ VPS dar neatpažino vietos – kol kas GPS + kompasas.\nLėtai vedžiokite kamerą per pastatų fasadus 10–30 m atstumu…\n"
                     else "✅ Google VPS atpažino vietą pagal kamerą\n") +
                        "vieta: %.7f, %.7f  ±%.1f m\n".format(Locale.US, p.latitude, p.longitude, p.horizontalAccuracy) +
                        "kryptis (kamera): %.1f°  ±%.1f°\n".format(Locale.US, az, p.orientationYawAccuracy) +
                        (if (d != null) "Vault: %.7f, %.7f  ±%.1f m – skirtumas %.1f m\n".format(Locale.US, vp[0], vp[1], vp[2], d) else "Vault padėties nėra (įjunkite palydovus)\n") +
                        (if (vh != null) "Vault kryptis: %.1f° – skirtumas %+.1f°".format(Locale.US, (vh + 360) % 360, SunCal.wrap(az - vh)) else "")
                }
            }
        } catch (e: Exception) { "ARCore: ${e.javaClass.simpleName}: ${e.message}" }
        val full = if (vpsInfo.isNotEmpty()) "$vpsInfo\n$msg" else msg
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
