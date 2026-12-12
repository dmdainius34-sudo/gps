package lt.example.gnss

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import java.io.File

/**
 * AlpineQuest PGD (kalibruotas vaizdas, pvz. statybvietės planas): failo viduje – 256 px WEBP plytelių piramidė
 * (ketvirtainis medis, plytelės išdėstytos „po vaikų“: kairė viršus, dešinė viršus, kairė apačia, dešinė apačia, tada tėvas)
 * ir 4 kampų koordinatės (ilguma, platuma: kairė viršus, dešinė viršus, dešinė apačia, kairė apačia).
 * Atidarytas planas išsaugomas programos aplanke ir piešiamas ant Žemės gaublio pagal kampų koordinates.
 */
object PgdOverlay {
    class Parsed(val w: Int, val h: Int, val corners: Array<DoubleArray>, val tiles: List<IntRange>, val name: String)

    /** Kampai (lat, lon): 0 – kairė viršus, 1 – dešinė viršus, 2 – dešinė apačia, 3 – kairė apačia. */
    @Volatile var corners: Array<DoubleArray>? = null; private set
    @Volatile var bitmap: Bitmap? = null; private set
    @Volatile var version = 0; private set
    @Volatile var name = ""; private set
    @Volatile var visible = true
    /** Tamsus (naktinis) režimas kaip AlpineQuest: šviesumas apverčiamas, spalvos (atspalviai) išlieka. */
    @Volatile var dark = false
    /** „Įsipaišo“ į žemėlapį (kaip AlpineQuest Darken): baltas lapas tampa permatomas, lieka linijos ir spalvos. */
    @Volatile var blend = true
    /** Spalva → permatomumas: kuo šviesesnis taškas, tuo permatomesnis (balta – visai), spalvos nepakinta. */
    val blendFilter: android.graphics.ColorMatrixColorFilter by lazy {
        val k = 1.5f
        android.graphics.ColorMatrixColorFilter(floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            -0.299f * k, -0.587f * k, -0.114f * k, 0f, 255f * k))
    }
    /** Plano nepermatomumas 0,1..1 (NLO šliaužiklis) – kad po planu matytųsi ortofoto ir būtų galima įvertinti plano poslinkį. */
    @Volatile var alpha = 1f
    /** Apversto šviesumo filtras: inversija + atspalvio pasukimas 180° (raudona lieka raudona, balta tampa juoda). */
    val darkFilter: android.graphics.ColorMatrixColorFilter by lazy {
        val inv = android.graphics.ColorMatrix(floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f))
        val hue = android.graphics.ColorMatrix(floatArrayOf(
            -0.574f, 1.430f, 0.144f, 0f, 0f,
            0.426f, 0.430f, 0.144f, 0f, 0f,
            0.426f, 1.430f, -0.856f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f))
        hue.preConcat(inv)
        android.graphics.ColorMatrixColorFilter(hue)
    }
    /** Plano kampai ekrane (x, y × 4: kairė viršus, dešinė viršus, dešinė apačia, kairė apačia), kai piešiama sluoksniu; null – ne. */
    @Volatile var screenCorners: FloatArray? = null
    /** Plano dalys ekrane [8 ekrano koord., u0, v0, u1, v1] (pasvirus – be už kameros esančių dalių). */
    @Volatile var screenQuads: List<FloatArray>? = null
    /** Kampamatis (kryželis, šiaurės kampas, centro koordinatės) paslėptas – ilgai palaikius; grąžinamas mygtuku po NLO. */
    @Volatile var gaugeHidden = false
    /** Mano (Vault sprendinio) vieta ekrane: x, y, tikslumo spindulys px – sluoksnyje arti žemės. */
    @Volatile var meScreen: FloatArray? = null
    /** Žymeklis – vieta iš žingsnių (be palydovų): piešiamas oranžinis. */
    @Volatile var meDr = false
    /** Planšetės krypties rodyklės kampas ekrane (° pagal laikrodžio rodyklę nuo viršaus) arba NaN. */
    @Volatile var meDirDeg = Double.NaN
    /** Šiaurės kampas ekrane (°) ir prietaiso kryptis (°) – kampo matuokliui centre; NaN – nerodoma. */
    @Volatile var northScr = Double.NaN
    @Volatile var devHead = Double.NaN

    /** Žemės taškas → plano taškas (0..1, 0..1) pagal kampus (afininis: planas – stačiakampis). */
    fun geoToUv(lat: Double, lon: Double): DoubleArray? {
        val c = corners ?: return null
        val k = 111_320.0 * kotlin.math.cos(Math.toRadians(c[0][0]))
        val ex = (c[1][1] - c[0][1]) * k; val ey = (c[1][0] - c[0][0]) * 111_320.0
        val fx = (c[3][1] - c[0][1]) * k; val fy = (c[3][0] - c[0][0]) * 111_320.0
        val px = (lon - c[0][1]) * k; val py = (lat - c[0][0]) * 111_320.0
        val det = ex * fy - fx * ey; if (kotlin.math.abs(det) < 1e-9) return null
        return doubleArrayOf((px * fy - fx * py) / det, (ex * py - px * ey) / det)
    }
    /** Plano taškas (0..1, 0..1) → žemės taškas (lat, lon). */
    fun uvToGeo(s: Double, t: Double): DoubleArray? {
        val c = corners ?: return null
        return doubleArrayOf(c[0][0] + s * (c[1][0] - c[0][0]) + t * (c[3][0] - c[0][0]), c[0][1] + s * (c[1][1] - c[0][1]) + t * (c[3][1] - c[0][1]))
    }

    /** Sienos linija plane prie žemės taško (bakstelėjimo): [lat1, lon1, lat2, lon2] arba null. tolM – paieškos spindulys (m). */
    fun wallAt(lat: Double, lon: Double, tolM: Double): DoubleArray? {
        val bmp = bitmap ?: return null; val c = corners ?: return null
        if (!visible) return null
        val uv = geoToUv(lat, lon) ?: return null
        if (uv[0] !in 0.0..1.0 || uv[1] !in 0.0..1.0) return null
        val wM = kotlin.math.hypot((c[1][0] - c[0][0]) * 111_320.0, (c[1][1] - c[0][1]) * 111_320.0 * kotlin.math.cos(Math.toRadians(c[0][0])))
        val r = (tolM / wM * bmp.width).toInt().coerceIn(3, 60)
        // tik langas aplink tašką (didelio plano visas paveikslėlis netilptų į atmintį)
        val u = uv[0] * bmp.width; val v = uv[1] * bmp.height
        val ww = minOf(bmp.width, 800); val wh = minOf(bmp.height, 800)
        val x0 = (u.toInt() - ww / 2).coerceIn(0, bmp.width - ww); val y0 = (v.toInt() - wh / 2).coerceIn(0, bmp.height - wh)
        val px = IntArray(ww * wh)
        try { bmp.getPixels(px, 0, ww, x0, y0, ww, wh) } catch (_: Exception) { return null }
        val ln = PgdEdge.detect(px, ww, wh, u - x0, v - y0, r) ?: return null
        val a = uvToGeo((ln.u1 + x0) / bmp.width, (ln.v1 + y0) / bmp.height) ?: return null
        val b = uvToGeo((ln.u2 + x0) / bmp.width, (ln.v2 + y0) / bmp.height) ?: return null
        return doubleArrayOf(a[0], a[1], b[0], b[1])
    }

    private const val FILE = "overlay.pgd"

    private fun ascii(b: ByteArray, s: String, from: Int = 0): Int {
        val p = s.toByteArray(Charsets.US_ASCII)
        outer@ for (i in from..b.size - p.size) { for (j in p.indices) if (b[i + j] != p[j]) continue@outer; return i }
        return -1
    }
    private fun be32(b: ByteArray, o: Int) = ((b[o].toInt() and 255) shl 24) or ((b[o + 1].toInt() and 255) shl 16) or ((b[o + 2].toInt() and 255) shl 8) or (b[o + 3].toInt() and 255)
    private fun le32(b: ByteArray, o: Int) = (b[o].toInt() and 255) or ((b[o + 1].toInt() and 255) shl 8) or ((b[o + 2].toInt() and 255) shl 16) or ((b[o + 3].toInt() and 255) shl 24)

    /** Skaitinė savybė: raktas, 0xFFFFFFFE, 8 baitų skaičius (BE). */
    private fun num(b: ByteArray, key: String): Long? {
        val p = ascii(b, key); if (p < 0) return null
        val o = p + key.length
        if (o + 12 > b.size || be32(b, o) != -2) return null
        return (be32(b, o + 4).toLong() shl 32) or (be32(b, o + 8).toLong() and 0xFFFFFFFFL)
    }

    fun parse(b: ByteArray, name: String = ""): Parsed? {
        if (b.size < 16 || ascii(b, "PGD") != 0) return null
        val w = num(b, "image_width_px")?.toInt() ?: return null
        val h = num(b, "image_height_px")?.toInt() ?: return null
        val co = ascii(b, "PGD_CO"); if (co < 0) return null
        val len = be32(b, co + 6); if (len <= 0 || co + 10 + len > b.size) return null
        val pts = String(b, co + 10, len, Charsets.US_ASCII).trim().split(Regex("\\s+")).mapNotNull { p ->
            val q = p.split(","); if (q.size < 2) null else { val lon = q[0].toDoubleOrNull(); val lat = q[1].toDoubleOrNull()
                if (lon == null || lat == null) null else doubleArrayOf(lat, lon) } }
        if (pts.size < 4) return null
        val tiles = ArrayList<IntRange>()
        var i = 0
        while (true) {
            val p = ascii(b, "RIFF", i); if (p < 0 || p + 12 > b.size) break
            if (b[p + 8] == 'W'.code.toByte() && b[p + 9] == 'E'.code.toByte() && b[p + 10] == 'B'.code.toByte() && b[p + 11] == 'P'.code.toByte()) {
                val n = le32(b, p + 4) + 8
                if (n <= 8 || p + n > b.size) break
                tiles.add(p until p + n); i = p + n
            } else i = p + 4
        }
        if (tiles.isEmpty()) return null
        return Parsed(w, h, arrayOf(pts[0], pts[1], pts[2], pts[3]), tiles, name)
    }

    /** Plytelių išdėstymas: (lygis – kiek pilnos raiškos plytelių šonu dengia mazgas, x, y) → plytelės nr. */
    fun layout(w: Int, h: Int): List<Triple<Int, Int, Int>> {
        val n = maxOf((w + 255) / 256, (h + 255) / 256)
        var s = 1; while (s < n) s *= 2
        val out = ArrayList<Triple<Int, Int, Int>>()
        fun rec(x: Int, y: Int, sz: Int) {
            if (x.toLong() * sz * 256 >= w || y.toLong() * sz * 256 >= h) return
            if (sz > 1) for ((dx, dy) in arrayOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)) rec(x * 2 + dx, y * 2 + dy, sz / 2)
            out.add(Triple(sz, x, y))
        }
        rec(0, 0, s)
        return out
    }

    /** Sujungia vaizdą iš plytelių: lygis parenkamas, kad šonas ≤ maxPx; grąžinama kvadratinė (2ⁿ) tekstūra. */
    fun compose(b: ByteArray, p: Parsed, maxPx: Int = 2048): Bitmap? {
        val lay = layout(p.w, p.h)
        if (lay.size != p.tiles.size) return null
        var sz = 1; while ((p.w + sz - 1) / sz > maxPx || (p.h + sz - 1) / sz > maxPx) sz *= 2
        val bw = (p.w + sz - 1) / sz; val bh = (p.h + sz - 1) / sz
        val img = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val c = Canvas(img)
        for ((k, t) in lay.withIndex()) {
            if (t.first != sz) continue
            val r = p.tiles[k]
            val tb = BitmapFactory.decodeByteArray(b, r.first, r.last - r.first + 1) ?: continue
            c.drawBitmap(tb, t.second * 256f, t.third * 256f, null); tb.recycle()
        }
        var pot = 256; while (pot < maxOf(bw, bh) && pot < maxPx) pot *= 2
        val out = Bitmap.createScaledBitmap(img, pot, pot, true)
        if (out !== img) img.recycle()
        return out
    }

    @Volatile private var rawBytes: ByteArray? = null
    @Volatile private var rawParsed: Parsed? = null
    @Volatile private var full: Bitmap? = null
    /** Plokščiai peržiūrai – pilnos raiškos vaizdas (iki 8192 px šono), tikrų proporcijų; kviesti fone. */
    fun fullImage(): Bitmap? {
        full?.let { if (!it.isRecycled) return it }
        val b = rawBytes ?: return null; val p = rawParsed ?: return null
        val lay = layout(p.w, p.h); if (lay.size != p.tiles.size) return null
        var sz = 1; while ((p.w + sz - 1) / sz > 8192 || (p.h + sz - 1) / sz > 8192) sz *= 2
        val img = Bitmap.createBitmap((p.w + sz - 1) / sz, (p.h + sz - 1) / sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(img)
        for ((k, t) in lay.withIndex()) {
            if (t.first != sz) continue
            val r = p.tiles[k]
            val tb = BitmapFactory.decodeByteArray(b, r.first, r.last - r.first + 1) ?: continue
            c.drawBitmap(tb, t.second * 256f, t.third * 256f, null); tb.recycle()
        }
        full = img
        return img
    }

    /**
     * Taško (lat, lon) vieta plane: (u, v) 0..1 nuo kairio viršutinio kampo (už plano – už 0..1 ribų) arba null.
     * Afininė pagal tris kampus vietinėje metrinėje sistemoje (planas mažas – iškraipymas nereikšmingas).
     */
    fun uvOf(lat: Double, lon: Double): DoubleArray? {
        val c = corners ?: return null
        // visi 4 kampai (dvitiesinis atvaizdis, kaip gaublyje): ne tik 3 – AlpineQuest kalibruotas planas gali būti ne lygiagretainis
        val k = 111_320.0 * kotlin.math.cos(Math.toRadians(c[0][0]))
        fun xy(p: DoubleArray) = doubleArrayOf((p[1] - c[0][1]) * k, (p[0] - c[0][0]) * 111_320.0)
        val p0 = xy(c[0]); val p1 = xy(c[1]); val p2 = xy(c[2]); val p3 = xy(c[3]); val q = xy(doubleArrayOf(lat, lon))
        var u = 0.5; var v = 0.5
        repeat(12) {
            val fx = (1 - v) * ((1 - u) * p0[0] + u * p1[0]) + v * ((1 - u) * p3[0] + u * p2[0]) - q[0]
            val fy = (1 - v) * ((1 - u) * p0[1] + u * p1[1]) + v * ((1 - u) * p3[1] + u * p2[1]) - q[1]
            val dxu = (1 - v) * (p1[0] - p0[0]) + v * (p2[0] - p3[0]); val dyu = (1 - v) * (p1[1] - p0[1]) + v * (p2[1] - p3[1])
            val dxv = (1 - u) * (p3[0] - p0[0]) + u * (p2[0] - p1[0]); val dyv = (1 - u) * (p3[1] - p0[1]) + u * (p2[1] - p1[1])
            val det = dxu * dyv - dxv * dyu; if (kotlin.math.abs(det) < 1e-9) return null
            u -= (fx * dyv - fy * dxv) / det; v -= (dxu * fy - dyu * fx) / det
        }
        return doubleArrayOf(u, v)
    }

    /** Plano taškas (u, v; 0..1 nuo kairio viršutinio kampo) → (lat, lon), dvitiesiškai pagal 4 kampus. */
    fun latLonOf(u: Double, v: Double): DoubleArray? {
        val c = corners ?: return null
        fun mix(k: Int) = (1 - v) * ((1 - u) * c[0][k] + u * c[1][k]) + v * ((1 - u) * c[3][k] + u * c[2][k])
        return doubleArrayOf(mix(0), mix(1))
    }

    /** Plano plotis ir aukštis metrais (pagal kampus). */
    fun sizeM(): DoubleArray? {
        val c = corners ?: return null
        val k = 111_320.0 * kotlin.math.cos(Math.toRadians(c[0][0]))
        fun d(p: DoubleArray, q: DoubleArray) = kotlin.math.hypot((q[1] - p[1]) * k, (q[0] - p[0]) * 111_320.0)
        return doubleArrayOf(d(c[0], c[1]), d(c[0], c[3]))
    }

    /** Įkelia failą (kviesti fone); ok – išsaugo kaip dabartinį planą. Grąžina klaidos tekstą arba null. */
    @Synchronized fun load(ctx: Context, bytes: ByteArray, srcName: String, save: Boolean = true): String? {
        val p = parse(bytes, srcName) ?: return "ne PGD failas arba nerasta kampų koordinačių"
        val bmp = compose(bytes, p) ?: return "nepavyko sudėti plytelių (${p.tiles.size} plytelių, laukta ${layout(p.w, p.h).size})"
        if (save) try { File(ctx.filesDir, FILE).writeBytes(bytes); ctx.getSharedPreferences("pgd", Context.MODE_PRIVATE).edit().putString("name", srcName).apply() } catch (_: Exception) {}
        full = null; rawBytes = bytes; rawParsed = p        // be recycle(): senąjį vaizdą dar gali piešti ekrano gija
        bitmap = bmp; corners = p.corners; name = srcName; visible = true; isPhoto = false; version++
        if (save) try { ctx.getSharedPreferences("pgd", Context.MODE_PRIVATE).edit().putString("src", "pgd").putBoolean("hidden", false).apply() } catch (_: Exception) {}
        // kalibravimas taškais: naujai importuotas failas – nauji pradiniai kampai (taškai lieka); paleidus – išsaugotas kalibravimas
        try { if (save) PgdCal.onImport(ctx) else PgdCal.load(ctx) } catch (_: Exception) {}
        return null
    }

    /** Žemėlapyje rodoma plano nuotrauka (PhotoPlan), ne PGD failas. */
    @Volatile var isPhoto = false; private set
    /** Rodyti plano nuotrauką žemėlapyje (kampai – iš jos pririšimo); PGD failas lieka diske. */
    @Synchronized fun loadPhoto(ctx: Context, img: Bitmap, c: Array<DoubleArray>, nm: String) {
        val k = minOf(1.0, 2048.0 / maxOf(img.width, img.height))
        val small = if (k < 1) Bitmap.createScaledBitmap(img, (img.width * k).toInt(), (img.height * k).toInt(), true) else img
        full = img; rawBytes = null; rawParsed = null
        bitmap = small; corners = c; name = nm; visible = true; isPhoto = true; version++
        ctx.getSharedPreferences("pgd", Context.MODE_PRIVATE).edit().putString("src", "photo").apply()
    }
    /** Planą žemėlapyje paslėpti / rodyti (išsaugoma). */
    fun setHidden(ctx: Context, h: Boolean) { visible = !h; version++; ctx.getSharedPreferences("pgd", Context.MODE_PRIVATE).edit().putBoolean("hidden", h).apply() }
    private fun applyHidden(ctx: Context) { if (ctx.getSharedPreferences("pgd", Context.MODE_PRIVATE).getBoolean("hidden", false)) visible = false }
    /** Grįžti prie PGD failo (jei jis yra). */
    @Synchronized fun backToPgd(ctx: Context): Boolean {
        val f = File(ctx.filesDir, FILE); if (!f.exists()) return false
        ctx.getSharedPreferences("pgd", Context.MODE_PRIVATE).edit().putString("src", "pgd").apply()
        return load(ctx, f.readBytes(), ctx.getSharedPreferences("pgd", Context.MODE_PRIVATE).getString("name", "") ?: "", save = false) == null
    }

    /** Plano kampai pakeičiami (PgdCal kalibravimas taškais). */
    @Synchronized fun setCorners(c: Array<DoubleArray>) { corners = c; version++ }

    /** Paleidus – anksčiau atidarytas planas. */
    @Synchronized fun restore(ctx: Context) {
        if (bitmap != null) return                              // jau įkeltas (paleidimo metu kviečiama kelis kartus)
        if (ctx.getSharedPreferences("pgd", Context.MODE_PRIVATE).getString("src", "pgd") == "photo") try {
            PhotoPlan.load(ctx)
            val img = PhotoPlan.bitmap(ctx)
            if (img != null && PhotoPlan.anchored > 0) { loadPhoto(ctx, img, PhotoPlan.cornersLL(), PhotoPlan.name); applyHidden(ctx); return }
        } catch (_: Exception) {}
        val f = File(ctx.filesDir, FILE); if (!f.exists()) return
        try { load(ctx, f.readBytes(), ctx.getSharedPreferences("pgd", Context.MODE_PRIVATE).getString("name", "") ?: "", save = false) } catch (_: Exception) {}
        applyHidden(ctx)
    }

    fun clear(ctx: Context) {
        try { File(ctx.filesDir, FILE).delete() } catch (_: Exception) {}
        full = null; rawBytes = null; rawParsed = null
        bitmap = null; corners = null; name = ""; version++
    }

    /** Plano centras (lat, lon) arba null. */
    fun centre(): DoubleArray? = corners?.let { c -> doubleArrayOf(c.sumOf { it[0] } / 4, c.sumOf { it[1] } / 4) }
}
