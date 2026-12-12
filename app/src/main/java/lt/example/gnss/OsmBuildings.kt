package lt.example.gnss

import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * OpenStreetMap pastatų kontūrai (kaip programoje „Šiaurė“): sienos kalibravime siena parenkama bakstelėjus – jos galai
 * žinomi tiksliai, tempti A ir B nebereikia. Kontūrai – taškų masyvai [lat0, lon0, lat1, lon1, ...], saugomi programos aplanke.
 */
object OsmBuildings {
    const val FILE = "osm_pastatai.txt"
    val list = ArrayList<DoubleArray>()
    @Volatile var loading = false
    /** Kontūrai ekrano taškais (x0, y0, x1, y1, ...) – skaičiuojami GL kadre; null – nerodoma. */
    @Volatile var screen: List<FloatArray>? = null
    /** Pastatų kontūrai žemėlapyje (žydri) – rodyti / ne (meniu „Žemėlapiai“). */
    @Volatile var outlines = true
    private var loaded = false

    fun parseOverpass(text: String): List<DoubleArray> {
        val out = ArrayList<DoubleArray>()
        val els = JSONObject(text).optJSONArray("elements") ?: return out
        fun geo(g: org.json.JSONArray) { if (g.length() < 2) return
            val r = DoubleArray(g.length() * 2)
            for (k in 0 until g.length()) { val p = g.getJSONObject(k); r[2 * k] = p.getDouble("lat"); r[2 * k + 1] = p.getDouble("lon") }
            out.add(r) }
        for (i in 0 until els.length()) {
            val e = els.getJSONObject(i)
            e.optJSONArray("geometry")?.let { geo(it) }
            e.optJSONArray("members")?.let { ms -> for (k in 0 until ms.length()) ms.getJSONObject(k).optJSONArray("geometry")?.let { geo(it) } }
        }
        return out
    }

    @Synchronized fun add(xs: List<DoubleArray>): Int {
        val seen = list.map { key(it) }.toHashSet(); var n = 0
        for (x in xs) if (seen.add(key(x))) { list.add(x); n++ }
        return n
    }
    private fun key(r: DoubleArray) = "%.7f,%.7f,%d".format(Locale.US, r[0], r[1], r.size)

    @Synchronized fun save(dir: File) {
        try { File(dir, FILE).bufferedWriter().use { w -> for (r in list) { w.write(r.joinToString(",") { "%.8f".format(Locale.US, it) }); w.write("\n") } } } catch (_: Exception) {}
    }

    @Synchronized fun load(dir: File) {
        if (loaded) return; loaded = true
        try { val f = File(dir, FILE); if (!f.exists()) return
            f.forEachLine { l -> val v = l.split(',').mapNotNull { it.toDoubleOrNull() }; if (v.size >= 4 && v.size % 2 == 0) list.add(v.toDoubleArray()) }
        } catch (_: Exception) {}
    }

    private fun dist(a: Double, b: Double, c: Double, d: Double) = kotlin.math.hypot((c - a) * 111_320.0, (d - b) * 111_320.0 * kotlin.math.cos(Math.toRadians(a)))

    /** Ar aplink tašką (r m) jau yra pastatų. */
    @Synchronized fun hasNear(lat: Double, lon: Double, r: Double) = list.any { dist(lat, lon, it[0], it[1]) < r }

    /** Kontūrai iki r m nuo taško (piešimui). */
    @Synchronized fun near(lat: Double, lon: Double, r: Double): List<DoubleArray> = list.filter { dist(lat, lon, it[0], it[1]) < r }

    /** Artimiausia siena (≥ 0,5 m) iki maxM metrų: [lat1, lon1, lat2, lon2] arba null. */
    @Synchronized fun nearestEdge(lat: Double, lon: Double, maxM: Double): DoubleArray? {
        var best: DoubleArray? = null; var bd = maxM
        val kx = 111_320.0 * kotlin.math.cos(Math.toRadians(lat)); val ky = 111_320.0
        for (r in list) { if (dist(lat, lon, r[0], r[1]) > 500.0) continue
            for (i in 0 until r.size / 2 - 1) {
                val ax = (r[2 * i + 1] - lon) * kx; val ay = (r[2 * i] - lat) * ky
                val bx = (r[2 * i + 3] - lon) * kx; val by = (r[2 * i + 2] - lat) * ky
                val dx = bx - ax; val dy = by - ay; val l2 = dx * dx + dy * dy
                if (l2 < 0.25) continue                         // trumpesnės nei 0,5 m – kontūro triukšmas
                val t = (-(ax * dx + ay * dy) / l2).coerceIn(0.0, 1.0)
                val d = kotlin.math.hypot(ax + t * dx, ay + t * dy)
                if (d < bd) { bd = d; best = doubleArrayOf(r[2 * i], r[2 * i + 1], r[2 * i + 2], r[2 * i + 3]) }
            } }
        return best
    }

    /** Atsisiųsti pastatus aplink tašką (400 m) iš Overpass (keli serveriai – pagrindinis dažnai atsako 429). Grąžina pranešimą. */
    fun download(dir: File, lat: Double, lon: Double): String {
        loading = true
        try {
            val q = "[out:json][timeout:25];(way[\"building\"](around:400,%.6f,%.6f);relation[\"building\"](around:400,%.6f,%.6f););out geom;".format(Locale.US, lat, lon, lat, lon)
            val body = ("data=" + URLEncoder.encode(q, "UTF-8")).toByteArray()
            var res = "OSM pastatų gauti nepavyko"
            for (u in listOf("https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter",
                    "https://overpass.private.coffee/api/interpreter", "https://maps.mail.ru/osm/tools/overpass/api/interpreter")) {
                try {
                    val c = URL(u).openConnection() as HttpURLConnection
                    c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15_000; c.readTimeout = 60_000
                    c.setRequestProperty("User-Agent", "VaultApp/1.0"); c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                    c.outputStream.use { it.write(body) }
                    if (c.responseCode != 200) { res = "OSM serveriai užimti (HTTP ${c.responseCode})"; continue }
                    val n = add(parseOverpass(c.inputStream.bufferedReader().readText())); save(dir)
                    return "OSM pastatų: +$n (bakstelėkite sieną)"
                } catch (e: Exception) { res = "OSM: ${e.message}" }
            }
            return res
        } finally { loading = false }
    }
}
