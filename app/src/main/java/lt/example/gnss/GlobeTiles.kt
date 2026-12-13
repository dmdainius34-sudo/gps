package lt.example.gnss

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

/**
 * Palydovinės nuotraukos plytelės Žemės gaubliui: priartinus (žiupsneliu) gaublys pagal atstumą iki paviršiaus parenka
 * plytelių lygį (Web Mercator z), atsisiunčia matomas plyteles ir kaupia jas prietaiso atmintyje (filesDir/tiles/…) –
 * antrą kartą toje vietoje rodomos iš atminties, ir be interneto.
 *
 * Šaltinis – EOX „Sentinel-2 cloudless“ 2016 m. sluoksnis (Copernicus Sentinel-2, 10 m pikselis, be debesų; licencija CC BY 4.0 –
 * leidžiamas ir komercinis naudojimas su autorystės nuoroda, ji rodoma ekrane, kai plytelės matomos). Naujesni sluoksniai (2018+)
 * turi nekomercinę licenciją (CC BY-NC-SA), todėl parduodamoje programoje nenaudojami. Didžiausias lygis 14.
 */
object GlobeTiles {
    const val MAX_Z = 14
    /** NLO varnelė: rodyti palydovinę nuotrauką (išjungus – tik gaublio tekstūra, ortofoto ir planai). */
    @Volatile var enabled = true
    const val MIN_Z = 3
    /** Šaltinis Esri World Imagery (🗺 „Esri palydovinis“) vietoj Sentinel-2 – visam gaubliui, iki ~400 km aukščio. */
    @Volatile var esri = false
    /** Esri hibridas: ant nuotraukos – valstybių sienos, vietovių ir gatvių pavadinimai (sujungiama atsisiunčiant). */
    @Volatile var hybrid = false
    private const val S2_ATTR = "Sentinel-2 cloudless – s2maps.eu, EOX IT Services GmbH (modifikuoti Copernicus Sentinel 2016–2017 m. duomenys), CC BY 4.0"
    val ATTRIBUTION: String get() = if (esri) "Vaizdas – © Esri, Maxar, Earthstar Geographics" else S2_ATTR
    private val LAYERS = listOf("s2cloudless_3857")

    /** Plytelė: lygis z, stulpelis x (nuo −180°), eilutė y (nuo šiaurės). */
    /** plain – hibride fonui: nuotrauka be užrašų (stambesnio lygio užrašai būtų išdidinti). */
    data class Key(val z: Int, val x: Int, val y: Int, val plain: Boolean = false) {
        override fun toString() = "$z/$x/$y"
    }

    // ---- Web Mercator ----
    fun lonOf(x: Double, z: Int): Double = x / (1 shl z) * 360.0 - 180.0
    fun latOf(y: Double, z: Int): Double = Math.toDegrees(atan(sinh(PI * (1 - 2 * y / (1 shl z)))))
    /** (x, y) plytelių vienetais (trupmeninis). */
    fun xyOf(latDeg: Double, lonDeg: Double, z: Int): DoubleArray {
        val n = (1 shl z).toDouble()
        val la = Math.toRadians(latDeg.coerceIn(-85.05, 85.05))
        return doubleArrayOf((lonDeg + 180.0) / 360.0 * n, (1 - ln(tan(la) + 1 / cos(la)) / PI) / 2 * n)
    }

    /**
     * Lygis pagal ekrano raišką: mpp – kiek metrų ant žemės tenka vienam ekrano pikseliui. Parenkamas lygis, kurio plytelės
     * pikselis ne stambesnis už ekrano (256 px plytelė, pusiaujyje z=0 – 156 543 m/pikselis).
     */
    fun zoomFor(mpp: Double, latDeg: Double): Int {
        if (!(mpp > 0)) return MIN_Z
        val z = ln(156_543.03 * cos(Math.toRadians(latDeg)) / mpp) / ln(2.0)
        return floor(z + 0.3).toInt().coerceIn(MIN_Z, MAX_Z)
    }

    /** Plytelės aplink tašką: (2r+1)² tinklelis, artimiausios centrui – pirmos. */
    fun around(latDeg: Double, lonDeg: Double, z: Int, r: Int, plain: Boolean = false): List<Key> {
        val xy = xyOf(latDeg, lonDeg, z); val n = 1 shl z
        val cx = floor(xy[0]).toInt(); val cy = floor(xy[1]).toInt()
        val out = ArrayList<Key>()
        for (dy in -r..r) for (dx in -r..r) {
            val y = cy + dy; if (y < 0 || y >= n) continue
            out.add(Key(z, ((cx + dx) % n + n) % n, y, plain))
        }
        out.sortBy { (it.x + 0.5 - xy[0]).let { a -> a * a } + (it.y + 0.5 - xy[1]).let { b -> b * b } }
        return out
    }

    // ---- įkėlimas ir kaupimas ----
    @Volatile private var dir: File? = null
    private val pool = Executors.newFixedThreadPool(4) { r -> Thread(r, "plyteles").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }
    private val pending = ConcurrentHashMap.newKeySet<Key>()
    private val failed = ConcurrentHashMap<Key, Long>()
    /** Paruoštos (atsisiųstos ar iš atminties) plytelės – JPEG baitai; GL gija jas iškoduoja ir įkelia. */
    val ready = ConcurrentLinkedQueue<Pair<Key, ByteArray>>()
    /** Plytelės, kurių dabar reikia vaizdui – seni užklausimai praleidžiami. */
    @Volatile var wanted: Set<Key> = emptySet()
    @Volatile private var layer = 0
    @Volatile var downloaded = 0; private set
    @Volatile var fromDisk = 0; private set
    @Volatile var lastError = ""; private set
    /** Kada paskutinį kartą plytelės buvo matomos (autorystės užrašui ekrane). */
    @Volatile var shownMs = 0L

    fun init(filesDir: File) {
        if (dir != null) return
        // ankstesnės (nekomercinės licencijos) plytelės ištrinamos – kaupiamos tik CC BY 2016 m. sluoksnio
        try { File(filesDir, "tiles/s2").takeIf { it.exists() }?.deleteRecursively() } catch (_: Exception) {}
        dir = File(filesDir, "tiles/s2_2016"); esriDir = File(filesDir, "tiles/esri")
    }
    @Volatile private var esriDir: File? = null

    private fun file(k: Key): File? = (if (esri) (if (hybrid && !k.plain) esriDir?.let { File(it.parentFile, "esri_hyb") } else esriDir) else dir)?.let { File(it, "${k.z}/${k.x}/${k.y}.jpg") }

    /** Šaltinis pakeistas – laukiantys ir nepavykę užklausimai pamirštami. */
    fun sourceChanged() { ready.clear(); failed.clear() }

    /** Užklausti plytelę (jei dar nėra GL atmintyje). Grąžina iš karto; rezultatas – eilėje [ready]. */
    fun request(k: Key) {
        if (!pending.add(k)) return
        failed[k]?.let { if (System.currentTimeMillis() - it < 60_000L) { pending.remove(k); return } }
        pool.execute {
            try {
                if (k !in wanted) return@execute
                val f = file(k)
                if (f != null && f.isFile && f.length() > 0) { ready.add(k to f.readBytes()); fromDisk++; return@execute }
                val b = fetch(k) ?: run { failed[k] = System.currentTimeMillis(); return@execute }
                if (f != null) try { f.parentFile?.mkdirs(); val tmp = File(f.path + ".tmp"); tmp.writeBytes(b); tmp.renameTo(f) } catch (_: Exception) {}
                ready.add(k to b); downloaded++
            } catch (e: Exception) {
                failed[k] = System.currentTimeMillis(); lastError = "${e.javaClass.simpleName} ${e.message?.take(80) ?: ""}"
            } finally { pending.remove(k) }
        }
    }

    private fun fetch(k: Key): ByteArray? {
        if (esri) {
            val c = URL("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/${k.z}/${k.y}/${k.x}?blankTile=false").openConnection() as HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", "GnssApp/1.0 (Android)")
            val img = try { if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else { lastError = "Esri HTTP ${c.responseCode}"; null } }
            finally { c.disconnect() }
            if (img == null || !hybrid || k.plain) return img
            return try {
                val base = android.graphics.BitmapFactory.decodeByteArray(img, 0, img.size)?.copy(android.graphics.Bitmap.Config.ARGB_8888, true) ?: return img
                val cv = android.graphics.Canvas(base)
                for (ref in listOf("World_Transportation", "World_Boundaries_and_Places")) {
                    val r = URL("https://server.arcgisonline.com/ArcGIS/rest/services/Reference/$ref/MapServer/tile/${k.z}/${k.y}/${k.x}").openConnection() as HttpURLConnection
                    r.connectTimeout = 10_000; r.readTimeout = 20_000; r.setRequestProperty("User-Agent", "GnssApp/1.0 (Android)")
                    try { if (r.responseCode == 200) r.inputStream.use { it.readBytes() }.let { b -> android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size) }
                        ?.let { o -> cv.drawBitmap(o, null, android.graphics.Rect(0, 0, base.width, base.height), null) } } finally { r.disconnect() }
                }
                java.io.ByteArrayOutputStream().also { base.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
            } catch (_: Exception) { img }
        }
        for (i in layer until LAYERS.size) {
            val url = "https://tiles.maps.eox.at/wmts/1.0.0/${LAYERS[i]}/default/g/${k.z}/${k.y}/${k.x}.jpg"
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", "GnssApp/1.0 (Android)")
            try {
                when (c.responseCode) {
                    200 -> { layer = i; return c.inputStream.use { it.readBytes() } }
                    404 -> if (i == layer && k.z <= 6) continue else return null   // sluoksnio nėra – bandomas senesnis (tik mažame lygyje)
                    else -> { lastError = "HTTP ${c.responseCode}"; return null }
                }
            } finally { c.disconnect() }
        }
        return null
    }

    /** Užkaupta atmintyje (MB). */
    fun diskMb(): Double = dir?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() }?.div(1e6) ?: 0.0

    fun text(): String = "Palydovinės plytelės: atsisiųsta %d, iš atminties %d, sukaupta %.1f MB%s".format(Locale.US,
        downloaded, fromDisk, diskMb(), if (lastError.isNotEmpty()) "; paskutinė klaida: $lastError" else "")
}
