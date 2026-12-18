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
    /** Dabartinė vieta (lat, lon, tikslumas m) – čia visada nėra: kranas sukasi pagal varnelę (Crane3D.followMode), ne pagal vietą. */
    fun ownPos(): DoubleArray? = null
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
