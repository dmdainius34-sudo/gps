package lt.example.projektai

/** Vault GNSS pozicijos pakaitalai: čia GNSS nėra – vieta niekada nežinoma, „geltonas taškas“ nenaudojamas. */
object PosFilter {
    @Volatile var yLat = Double.NaN
    @Volatile var yLon = Double.NaN
    @Volatile var yFrom = 0L
    @Volatile var yTo = 0L
    @Volatile var settled = false
}

object LiveRtk {
    /** Vieta kranų „planšetė prie bokšto“ logikai (Crane3D): tik kai kryptis žinoma – kitaip aktyvus kranas šoktų į šiaurę. */
    fun ownPos(): DoubleArray? = if (Heading.trueHeading() == null) null else OwnPos.get()
}

/** Planšetės vieta: Android GNSS (reikia vietos leidimo) arba ranka nustatyta (bandymui prie stalo – „Aš prie šio bokšto“). */
object OwnPos {
    @Volatile var manual: DoubleArray? = null
    @Volatile private var fix: DoubleArray? = null
    @Volatile private var fixMs = 0L
    private var started = false
    private val listener = android.location.LocationListener { l -> fix = doubleArrayOf(l.latitude, l.longitude, l.accuracy.toDouble()); fixMs = System.currentTimeMillis() }

    fun granted(ctx: android.content.Context) = ctx.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED

    @Synchronized fun start(ctx: android.content.Context) {
        if (started || !granted(ctx)) return
        try {
            val lm = ctx.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
            if (lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(android.location.LocationManager.GPS_PROVIDER, 1000L, 0f, listener, android.os.Looper.getMainLooper()); started = true }
        } catch (_: SecurityException) {}
    }

    /** (lat, lon, tikslumas m) arba null, jei vietos nėra (GNSS fiksas senesnis nei 5 s). */
    fun get(): DoubleArray? {
        manual?.let { return doubleArrayOf(it[0], it[1], 2.0) }
        val f = fix ?: return null
        return if (System.currentTimeMillis() - fixMs < 5_000L) f else null
    }
}

/** Iššokančių paaiškinimų nereikia (vartotojas): rodomos tik klaidos. Pakeičia android.widget.Toast šiame pakete. */
class ToastShim(private val c: android.content.Context, private val t: CharSequence) {
    fun show() {
        val s = t.toString()
        if (listOf("neįkeltas", "epavyko", "neatsidar", "nepasiekiamas", "neperskaitytas", "Neteisingos", "Taškai", "Importas").any { s.contains(it) })
            android.widget.Toast.makeText(c, s, android.widget.Toast.LENGTH_LONG).show()
    }
}
object Toast {
    const val LENGTH_SHORT = 0
    const val LENGTH_LONG = 1
    fun makeText(c: android.content.Context, t: CharSequence, d: Int) = ToastShim(c, t)
}
