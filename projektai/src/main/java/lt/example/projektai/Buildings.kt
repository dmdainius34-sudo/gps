package lt.example.projektai

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Pastatų kontūrai (WGS84 taškų sąrašai). Šaltiniai: GeoJSON (Polygon, MultiPolygon, LineString; WGS84 arba LKS-94 –
 * atpažįstama pagal koordinačių dydį) ir OpenStreetMap Overpass atsakymas (way su geometry).
 */
object Buildings {
    const val FILE = "pastatai.txt"
    /** Kontūrai: kiekvienas – taškų masyvas [lat0, lon0, lat1, lon1, ...]. */
    val list = ArrayList<DoubleArray>()

    /** Taškas [x, y] iš GeoJSON: WGS84 (lon, lat) arba LKS-94 (E, N). */
    private fun pt(a: JSONArray): DoubleArray {
        val x = a.getDouble(0); val y = a.getDouble(1)
        return if (kotlin.math.abs(x) > 1000 || kotlin.math.abs(y) > 1000) Geo.fromLks(x, y) else doubleArrayOf(y, x)
    }

    private fun ring(a: JSONArray): DoubleArray? {
        if (a.length() < 2) return null
        val out = DoubleArray(a.length() * 2)
        for (i in 0 until a.length()) { val p = pt(a.getJSONArray(i)); out[2 * i] = p[0]; out[2 * i + 1] = p[1] }
        return out
    }

    private fun geometry(g: JSONObject?, out: MutableList<DoubleArray>) {
        g ?: return
        val c = g.optJSONArray("coordinates")
        when (g.optString("type")) {
            "Polygon" -> c?.let { for (i in 0 until it.length()) ring(it.getJSONArray(i))?.let(out::add) }
            "MultiPolygon" -> c?.let { for (i in 0 until it.length()) { val pg = it.getJSONArray(i); for (j in 0 until pg.length()) ring(pg.getJSONArray(j))?.let(out::add) } }
            "LineString" -> c?.let { ring(it)?.let(out::add) }
            "MultiLineString" -> c?.let { for (i in 0 until it.length()) ring(it.getJSONArray(i))?.let(out::add) }
            "GeometryCollection" -> g.optJSONArray("geometries")?.let { for (i in 0 until it.length()) geometry(it.getJSONObject(i), out) }
        }
    }

    /** GeoJSON tekstas → kontūrai. */
    fun parseGeoJson(text: String): List<DoubleArray> {
        val out = ArrayList<DoubleArray>()
        val o = JSONObject(text)
        when (o.optString("type")) {
            "FeatureCollection" -> o.optJSONArray("features")?.let { for (i in 0 until it.length()) geometry(it.getJSONObject(i).optJSONObject("geometry"), out) }
            "Feature" -> geometry(o.optJSONObject("geometry"), out)
            else -> geometry(o, out)
        }
        return out
    }

    /** Overpass JSON (out geom) → kontūrai. */
    fun parseOverpass(text: String): List<DoubleArray> {
        val out = ArrayList<DoubleArray>()
        val els = JSONObject(text).optJSONArray("elements") ?: return out
        for (i in 0 until els.length()) {
            val e = els.getJSONObject(i)
            e.optJSONArray("geometry")?.let { g -> if (g.length() >= 2) {
                val r = DoubleArray(g.length() * 2)
                for (k in 0 until g.length()) { val p = g.getJSONObject(k); r[2 * k] = p.getDouble("lat"); r[2 * k + 1] = p.getDouble("lon") }
                out.add(r) } }
            // daugiakampiai (relation): nariai su geometrija
            e.optJSONArray("members")?.let { ms -> for (k in 0 until ms.length()) ms.getJSONObject(k).optJSONArray("geometry")?.let { g -> if (g.length() >= 2) {
                val r = DoubleArray(g.length() * 2)
                for (q in 0 until g.length()) { val p = g.getJSONObject(q); r[2 * q] = p.getDouble("lat"); r[2 * q + 1] = p.getDouble("lon") }
                out.add(r) } } }
        }
        return out
    }

    /** Overpass užklausa: pastatai aplink tašką (r m). */
    fun overpassQuery(lat: Double, lon: Double, r: Int) =
        "[out:json][timeout:25];(way[\"building\"](around:$r,%.6f,%.6f);relation[\"building\"](around:$r,%.6f,%.6f););out geom;".format(Locale.US, lat, lon, lat, lon)

    /** Pridėti (be pasikartojimų pagal pirmą tašką ir ilgį). */
    fun add(xs: List<DoubleArray>): Int {
        val seen = list.map { key(it) }.toHashSet(); var n = 0
        for (x in xs) if (seen.add(key(x))) { list.add(x); n++ }
        return n
    }
    private fun key(r: DoubleArray) = "%.7f,%.7f,%d".format(Locale.US, r[0], r[1], r.size)

    fun save(dir: File) {
        try { File(dir, FILE).bufferedWriter().use { w -> for (r in list) { w.write(r.joinToString(",") { "%.8f".format(Locale.US, it) }); w.write("\n") } } } catch (_: Exception) {}
    }

    fun load(dir: File) {
        list.clear()
        try { val f = File(dir, FILE); if (!f.exists()) return
            f.forEachLine { l -> val v = l.split(',').mapNotNull { it.toDoubleOrNull() }; if (v.size >= 4 && v.size % 2 == 0) list.add(v.toDoubleArray()) }
        } catch (_: Exception) {}
    }

    /** Sienos atkarpa: kontūro indeksas ir taško indeksas (atkarpa i → i+1). */
    class Edge(val lat1: Double, val lon1: Double, val lat2: Double, val lon2: Double) {
        /** Sienos ašis (0–180°). */
        val axis get() = Geo.azimuth(lat1, lon1, lat2, lon2) % 180.0
        val len get() = Geo.dist(lat1, lon1, lat2, lon2)
        val midLat get() = (lat1 + lat2) / 2
        val midLon get() = (lon1 + lon2) / 2
    }

    /** Artimiausia siena taškui (iki maxM metrų), arba null. Trumpesnės nei 2 m atkarpos praleidžiamos. */
    fun nearestEdge(lat: Double, lon: Double, maxM: Double): Edge? {
        var best: Edge? = null; var bd = maxM
        val kx = 111_320.0 * kotlin.math.cos(Math.toRadians(lat)); val ky = 111_320.0
        for (r in list) for (i in 0 until r.size / 2 - 1) {
            val ax = (r[2 * i + 1] - lon) * kx; val ay = (r[2 * i] - lat) * ky
            val bx = (r[2 * i + 3] - lon) * kx; val by = (r[2 * i + 2] - lat) * ky
            val dx = bx - ax; val dy = by - ay; val l2 = dx * dx + dy * dy
            if (l2 < 4.0) continue
            val t = (-(ax * dx + ay * dy) / l2).coerceIn(0.0, 1.0)
            val d = kotlin.math.hypot(ax + t * dx, ay + t * dy)
            if (d < bd) { bd = d; best = Edge(r[2 * i], r[2 * i + 1], r[2 * i + 2], r[2 * i + 3]) }
        }
        return best
    }
}
