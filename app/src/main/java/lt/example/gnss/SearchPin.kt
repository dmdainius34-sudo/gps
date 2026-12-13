package lt.example.gnss

/** 🔍 paieškos rasta vieta – smeigtukas žemėlapyje (ekrano taškas skaičiuojamas kiekvienam kadrui). */
object SearchPin {
    @Volatile var lat = Double.NaN
    @Volatile var lon = Double.NaN
    @Volatile var name = ""
    /** Ekrano taškas (x, y) arba null – nematomas. */
    @Volatile var screen: FloatArray? = null
    val active get() = !lat.isNaN()
    fun set(la: Double, lo: Double, n: String) { lat = la; lon = lo; name = n }
    fun clear() { lat = Double.NaN; lon = Double.NaN; name = ""; screen = null }
}
