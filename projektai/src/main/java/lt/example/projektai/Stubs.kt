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
    /** Dabartinė vieta (lat, lon, tikslumas m) – čia visada nėra. */
    fun ownPos(): DoubleArray? = null
}
