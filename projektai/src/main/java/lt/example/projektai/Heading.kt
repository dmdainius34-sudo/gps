package lt.example.projektai

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Telefono / planšetės kryptis (kaip Vault ir „Šiaurė“): giroskopas (žaidimų sukimo vektorius, be kompaso) seka pasisukimus,
 * kalibravimas pagal plano sieną duoda pataisą: tikroji kryptis = santykinė + pataisa.
 * Gulintis prietaisas – kryptis ekrano viršus, stačias – nugarėlė (kamera). Po programos paleidimo kryptis nežinoma, kol nekalibruota.
 */
object Heading : SensorEventListener {
    /** Santykinė (giroskopo) kryptis, ° – NaN, kol nėra duomenų. */
    @Volatile var rel = Double.NaN
    @Volatile var flat = false
    /** Pataisa, °: NaN – nekalibruota. */
    @Volatile var offset = Double.NaN
    @Volatile var calMs = 0L
    @Volatile var source = ""
    private val r = FloatArray(9)
    private var sm: SensorManager? = null
    private var started = false

    /** Paleidžia jutiklį (kartojant – nieko nedaro); kol programa gyva, jutiklis veikia, kad giroskopo atskaita nepasimestų. */
    @Synchronized fun start(ctx: Context) {
        if (started) return
        val m = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val s = m.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) ?: m.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: return
        m.registerListener(this, s, SensorManager.SENSOR_DELAY_GAME)
        sm = m; started = true
    }

    @Synchronized fun stop() { sm?.unregisterListener(this); started = false }

    override fun onSensorChanged(e: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(r, e.values)
        val isFlat = abs(r[8]) > 0.8f
        val ee: Double; val nn: Double
        if (isFlat) { ee = r[1].toDouble(); nn = r[4].toDouble() } else { ee = -r[2].toDouble(); nn = -r[5].toDouble() }
        flat = isFlat
        rel = if (hypot(ee, nn) < 1e-6) Double.NaN else (Math.toDegrees(atan2(ee, nn)) + 360.0) % 360.0
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    /** Tikroji kryptis (°, 0–360) arba null, jei nekalibruota. */
    fun trueHeading(): Double? = if (offset.isNaN() || rel.isNaN()) null else (((rel + offset) % 360.0) + 360.0) % 360.0

    /** Kalibravimas: prietaisas dabar žiūri tikruoju azimutu az. */
    fun calibrate(az: Double, src: String) {
        if (rel.isNaN()) return
        offset = Geo.wrap(az - rel); source = src; calMs = System.currentTimeMillis()
    }
}
