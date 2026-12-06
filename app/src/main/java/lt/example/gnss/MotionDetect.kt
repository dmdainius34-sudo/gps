package lt.example.gnss

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build

/**
 * Judėjimo požymis LiveRtk.moving (vidurkinimas stovint, sąžiningo tikslumo langas): tiesinis pagreitis ir žingsniai.
 * Anksčiau – tik veikloje: užgesus ekranui (onStop) jutikliai išregistruojami, o požymis „užšaldavo“ paskutinę reikšmę
 * (2026-12-02 kabinoje „juda“ 6,5 val. stovint). Dabar jutiklius laiko ir veikla, ir paslauga (skaitiklis); jei niekas –
 * požymis nuimamas (tikras judėjimas tada vis tiek matomas iš Doplerio greičio LiveRtk).
 * Kabinos linguojimas ir vibracija (kranas įjungtas, nedirba): lygis ≤ 0,36 m/s², riba 0,4 – tinka.
 */
object MotionDetect : SensorEventListener {
    const val LIMIT = 0.4                    // m/s², išlygintas tiesinio pagreičio lygis
    private const val ALPHA = 0.1
    private const val STEP_MS = 3_000L

    @Volatile var level = 0.0
        private set
    @Volatile private var lastStepMs = 0L
    private var users = 0
    private var sm: SensorManager? = null

    /** Vienas žingsnis: išlygintas lygis. */
    fun next(level: Double, a: Double) = level * (1 - ALPHA) + a * ALPHA
    fun isMoving(level: Double, walking: Boolean) = level > LIMIT || walking

    @Synchronized fun acquire(ctx: Context) {
        if (users++ > 0) return
        val m = ctx.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        sm = m
        level = 0.0
        m.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)?.let { m.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        val stepOk = Build.VERSION.SDK_INT < 29 ||
            ctx.checkSelfPermission("android.permission.ACTIVITY_RECOGNITION") == PackageManager.PERMISSION_GRANTED
        if (stepOk) m.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)?.let { m.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    @Synchronized fun release() {
        if (users == 0) return
        if (--users > 0) return
        try { sm?.unregisterListener(this) } catch (_: Exception) {}
        sm = null
        level = 0.0
        LiveRtk.moving = false               // jutiklių nėra – „užšaldyto“ požymio nepaliekame
    }

    /** Žingsniai: ≥ 2 per 3 s (vienas „žingsnis“ – dažnai tik prisilietimas prie ekrano ar stuktelėjimas). */
    private var prevStepMs = 0L
    private fun walking(now: Long) = (now - lastStepMs < STEP_MS && lastStepMs - prevStepMs < STEP_MS) || Steps.walking(now)
    /** Nuo kada lygis virš ribos – judėjimu laikoma tik ≥ [SUSTAIN_MS] (prisilietimai prie ekrano trumpi). */
    private var aboveSince = 0L
    private const val SUSTAIN_MS = 2_000L

    override fun onSensorChanged(e: SensorEvent) {
        val now = System.currentTimeMillis()
        when (e.sensor.type) {
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val a = kotlin.math.sqrt((e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]).toDouble())
                level = next(level, a)
            }
            Sensor.TYPE_STEP_DETECTOR -> { prevStepMs = lastStepMs; lastStepMs = now }
        }
        if (level > LIMIT) { if (aboveSince == 0L) aboveSince = now } else aboveSince = 0L
        val sustained = aboveSince != 0L && now - aboveSince >= SUSTAIN_MS
        LiveRtk.moving = sustained || walking(now)
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
}
