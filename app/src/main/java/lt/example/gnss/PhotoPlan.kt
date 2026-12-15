package lt.example.gnss

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import java.io.File
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * Plano nuotrauka (telefonu nufotografuotas planas arba PDF puslapis) – vietinė erdvė metrais be koordinačių.
 * Ištiesinama pagal 4 rėmelio kampus (perspektyva → stačiakampis), mastelis – iš krano apskritimo (3 taškai + spindulys m).
 * Kranams ji „pririšama“ prie žemėlapio tariamai: plano centras – (lat0, lon0) (įkėlimo metu žemėlapio kryželis), šiaurė – plano viršus.
 */
object PhotoPlan : PlanGeo {
    @Volatile var w = 0; @Volatile var h = 0
    /** Metrų viename vaizdo taške; NaN – mastelis dar nenustatytas (tada laikinai 2 cm). */
    @Volatile var mpp = Double.NaN
    @Volatile var lat0 = 0.0; @Volatile var lon0 = 0.0
    @Volatile var name = ""
    /** PDF: popieriaus milimetrų viename vaizdo taške (iš lapo dydžio); NaN – nuotrauka (mastelis 1:N netinka). */
    @Volatile var paperMmPx = Double.NaN
    /** Plano „viršaus“ azimutas, ° (0 – plano viršus į šiaurę); nustatomas pririšant prie dviejų kranų. */
    @Volatile var rot = 0.0
    /** Pririšta prie tikrų koordinačių (1 ar 2 kranais). */
    @Volatile var anchored = 0
    private const val M = 111_320.0
    fun mppOr() = if (mpp.isNaN()) 0.02 else mpp
    private fun file(ctx: Context) = File(ctx.filesDir, "photoplan.png")
    private fun prev(ctx: Context) = File(ctx.filesDir, "photoplan_prev.png")
    fun canUndo(ctx: Context) = prev(ctx).exists()
    /** Atšaukti paskutinį ištiesinimą (grąžinamas ankstesnis vaizdas ir mastelis). */
    fun undoRectify(ctx: Context): Boolean {
        val pf = prev(ctx); if (!pf.exists()) return false
        pf.copyTo(file(ctx), overwrite = true); pf.delete()
        val p = ctx.getSharedPreferences("photoplan", Context.MODE_PRIVATE)
        w = p.getInt("pw", w); h = p.getInt("ph", h); mpp = p.getFloat("pmpp", Float.NaN).toDouble(); paperMmPx = p.getFloat("ppaper", Float.NaN).toDouble()
        save(ctx); return true
    }
    fun exists(ctx: Context) = file(ctx).exists()

    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences("photoplan", Context.MODE_PRIVATE)
        w = p.getInt("w", 0); h = p.getInt("h", 0); mpp = p.getFloat("mpp", Float.NaN).toDouble()
        lat0 = java.lang.Double.longBitsToDouble(p.getLong("lat0", 0L)); lon0 = java.lang.Double.longBitsToDouble(p.getLong("lon0", 0L))
        name = p.getString("name", "") ?: ""
        paperMmPx = p.getFloat("paper_mm_px", Float.NaN).toDouble()
        rot = p.getFloat("rot", 0f).toDouble(); anchored = p.getInt("anchored", 0)
    }
    private fun save(ctx: Context) {
        ctx.getSharedPreferences("photoplan", Context.MODE_PRIVATE).edit().putInt("w", w).putInt("h", h).putFloat("mpp", mpp.toFloat())
            .putLong("lat0", java.lang.Double.doubleToRawLongBits(lat0)).putLong("lon0", java.lang.Double.doubleToRawLongBits(lon0))
            .putString("name", name).putFloat("paper_mm_px", paperMmPx.toFloat())
            .putFloat("rot", rot.toFloat()).putInt("anchored", anchored).apply()
        // žemėlapyje rodoma ši nuotrauka – kampai kartu (mastelis, pririšimas)
        if (PgdOverlay.isPhoto && w > 0) try { PgdOverlay.setCorners(cornersLL()) } catch (_: Exception) {}
    }
    fun bitmap(ctx: Context): Bitmap? = try { BitmapFactory.decodeFile(file(ctx).path) } catch (_: Throwable) { null }

    /** Įkelti JPEG / PNG arba PDF (pirmas puslapis); ilgiausia kraštinė ≤ 4096 px. */
    fun import(ctx: Context, uri: Uri, lat: Double, lon: Double, nm: String): String? {
        val mime = ctx.contentResolver.getType(uri) ?: ""
        var pmm = Double.NaN
        val bmp: Bitmap = if (mime.contains("pdf") || nm.lowercase().endsWith(".pdf")) {
            val fd = ctx.contentResolver.openFileDescriptor(uri, "r") ?: return "PDF neatsidaro"
            fd.use { pfd ->
                val r = android.graphics.pdf.PdfRenderer(pfd)
                r.use { rr ->
                    if (rr.pageCount < 1) return "PDF tuščias"
                    rr.openPage(0).use { pg ->
                        val k = 4096.0 / maxOf(pg.width, pg.height)
                        val b = Bitmap.createBitmap((pg.width * k).toInt(), (pg.height * k).toInt(), Bitmap.Config.ARGB_8888)
                        b.eraseColor(Color.WHITE); pmm = 25.4 / 72.0 / k   // PDF taškas = 1/72 colio
                        pg.render(b, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); b
                    }
                }
            }
        } else {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var ss = 1; while (maxOf(o.outWidth, o.outHeight) / ss > 4096) ss *= 2
            val b = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = ss }) }
                ?: return "Paveikslo nepavyko perskaityti"
            rotateExif(ctx, uri, b)
        }
        prev(ctx).delete()
        store(ctx, bmp); mpp = Double.NaN; lat0 = lat; lon0 = lon; name = nm; paperMmPx = pmm; rot = 0.0; anchored = 0; save(ctx)
        return null
    }
    private fun rotateExif(ctx: Context, uri: Uri, b: Bitmap): Bitmap = try {
        val deg = ctx.contentResolver.openInputStream(uri)?.use { s ->
            when (android.media.ExifInterface(s).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f } } ?: 0f
        if (deg == 0f) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(deg) }, true)
    } catch (_: Throwable) { b }
    private fun store(ctx: Context, b: Bitmap) {
        file(ctx).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        w = b.width; h = b.height
        if (PgdOverlay.isPhoto) try { PgdOverlay.loadPhoto(ctx, b, cornersLL(), name) } catch (_: Exception) {}
    }

    /**
     * Ištiesinti: 4 rėmelio kampai (vaizdo px, bet kuria tvarka) → stačiakampis. Kraštinių santykis – iš vidutinių kraštinių ilgių
     * (tikslus tik žiūrint beveik statmenai; kitaip pataiso mastelis iš apskritimo). Grąžina naują dydį arba null.
     */
    fun rectify(ctx: Context, pts: List<FloatArray>): IntArray? {
        val src = bitmap(ctx) ?: return null
        if (pts.size != 4) return null
        // tvarka: viršus kairė, viršus dešinė, apačia dešinė, apačia kairė (pagal sumą / skirtumą)
        val tl = pts.minByOrNull { it[0] + it[1] }!!; val br = pts.maxByOrNull { it[0] + it[1] }!!
        val tr = pts.maxByOrNull { it[0] - it[1] }!!; val bl = pts.minByOrNull { it[0] - it[1] }!!
        fun d(a: FloatArray, b: FloatArray) = hypot((a[0] - b[0]).toDouble(), (a[1] - b[1]).toDouble())
        val ow = ((d(tl, tr) + d(bl, br)) / 2).toInt().coerceIn(200, 6000)
        val oh = ((d(tl, bl) + d(tr, br)) / 2).toInt().coerceIn(200, 6000)
        val k = minOf(1.0, 4096.0 / maxOf(ow, oh)); val W = (ow * k).toInt(); val H = (oh * k).toInt()
        val m = Matrix()
        if (!m.setPolyToPoly(floatArrayOf(tl[0], tl[1], tr[0], tr[1], br[0], br[1], bl[0], bl[1]), 0,
                floatArrayOf(0f, 0f, W.toFloat(), 0f, W.toFloat(), H.toFloat(), 0f, H.toFloat()), 0, 4)) return null
        file(ctx).copyTo(prev(ctx), overwrite = true)
        ctx.getSharedPreferences("photoplan", Context.MODE_PRIVATE).edit().putInt("pw", w).putInt("ph", h).putFloat("pmpp", mpp.toFloat()).putFloat("ppaper", paperMmPx.toFloat()).apply()
        val out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        Canvas(out).apply { drawColor(Color.WHITE); drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG)) }
        store(ctx, out); mpp = Double.NaN; paperMmPx = Double.NaN; save(ctx)
        return intArrayOf(W, H)
    }

    /** Apskritimas per 3 taškus (px): centras x, y ir spindulys; null – taškai vienoje tiesėje. */
    fun circle(p: List<FloatArray>): DoubleArray? {
        if (p.size < 3) return null
        val ax = p[0][0].toDouble(); val ay = p[0][1].toDouble(); val bx = p[1][0].toDouble(); val by = p[1][1].toDouble()
        val cx = p[2][0].toDouble(); val cy = p[2][1].toDouble()
        val d = 2 * (ax * (by - cy) + bx * (cy - ay) + cx * (ay - by)); if (kotlin.math.abs(d) < 1e-6) return null
        val a2 = ax * ax + ay * ay; val b2 = bx * bx + by * by; val c2 = cx * cx + cy * cy
        val ux = (a2 * (by - cy) + b2 * (cy - ay) + c2 * (ay - by)) / d
        val uy = (a2 * (cx - bx) + b2 * (ax - cx) + c2 * (bx - ax)) / d
        return doubleArrayOf(ux, uy, hypot(ax - ux, ay - uy))
    }

    /** Apskritimas per ≥ 3 taškus mažiausių kvadratų būdu (Kasa): x, y, r ir lanko aprėptis laipsniais; null – netinka. */
    fun circleLs(p: List<FloatArray>): DoubleArray? {
        if (p.size < 3) return null
        val n = p.size.toDouble(); val mx = p.sumOf { it[0].toDouble() } / n; val my = p.sumOf { it[1].toDouble() } / n
        var suu = 0.0; var svv = 0.0; var suv = 0.0; var suuu = 0.0; var svvv = 0.0; var suvv = 0.0; var svuu = 0.0
        for (q in p) { val u = q[0] - mx; val v = q[1] - my
            suu += u * u; svv += v * v; suv += u * v; suuu += u * u * u; svvv += v * v * v; suvv += u * v * v; svuu += v * u * u }
        val det = suu * svv - suv * suv; if (kotlin.math.abs(det) < 1e-9) return null
        val b1 = 0.5 * (suuu + suvv); val b2 = 0.5 * (svvv + svuu)
        val uc = (b1 * svv - b2 * suv) / det; val vc = (suu * b2 - suv * b1) / det
        val r = sqrt(uc * uc + vc * vc + (suu + svv) / n)
        val cx = uc + mx; val cy = vc + my
        val ang = p.map { Math.toDegrees(kotlin.math.atan2(it[1] - cy, it[0] - cx)).let { a -> (a + 360) % 360 } }.sorted()
        var gap = 360 - ang.last() + ang.first(); for (i in 1 until ang.size) gap = maxOf(gap, ang[i] - ang[i - 1])
        return doubleArrayOf(cx, cy, r, 360 - gap)
    }

    /** Nustatyti mastelį; ant plano esantys kranai lieka toje pačioje plano vietoje. */
    fun setScale(ctx: Context, newMpp: Double) {
        val keep = Crane3D.list.mapNotNull { c -> uvOf(c.lat, c.lon)?.takeIf { it[0] in -0.2..1.2 && it[1] in -0.2..1.2 }?.let { c to it } }
        mpp = newMpp; save(ctx)
        for ((c, uv) in keep) latLonOf(uv[0], uv[1])?.let { c.lat = it[0]; c.lon = it[1] }
        Crane3D.save(ctx)
    }

    /** Plano taškas (u, v) → metrai nuo plano centro plano ašimis (x – dešinėn, y – aukštyn). */
    private fun local(u: Double, v: Double): DoubleArray { val m = mppOr(); return doubleArrayOf((u * w - w / 2.0) * m, -(v * h - h / 2.0) * m) }

    /**
     * Pririšti prie vieno krano: (u, v) plane ↔ tikros koordinatės; pasukimas nekinta. Ant plano esantys kranai lieka savo plano vietose.
     */
    fun anchorOne(ctx: Context, uv: DoubleArray, lat: Double, lon: Double) {
        val keep = cranesOnPlan()
        val p = local(uv[0], uv[1]); val r = Math.toRadians(rot)
        val e = p[0] * kotlin.math.cos(r) + p[1] * kotlin.math.sin(r); val n = -p[0] * kotlin.math.sin(r) + p[1] * kotlin.math.cos(r)
        lat0 = lat - n / M; lon0 = lon - e / (M * cos(Math.toRadians(lat)))
        anchored = maxOf(anchored, 1); save(ctx); restore(ctx, keep)
    }
    /** Pririšti prie dviejų kranų: poslinkis ir pasukimas; grąžina tikro ir plano atstumų santykį (mastelio patikrai). */
    fun anchorTwo(ctx: Context, a: DoubleArray, la: DoubleArray, b: DoubleArray, lb: DoubleArray): Double {
        val pa = local(a[0], a[1]); val pb = local(b[0], b[1])
        val k = M * cos(Math.toRadians((la[0] + lb[0]) / 2))
        val de = (lb[1] - la[1]) * k; val dn = (lb[0] - la[0]) * M
        val angPlan = Math.toDegrees(kotlin.math.atan2(pb[0] - pa[0], pb[1] - pa[1]))   // nuo plano „viršaus“
        val angReal = Math.toDegrees(kotlin.math.atan2(de, dn))                          // nuo šiaurės
        val keep = cranesOnPlan(); val oldRot = rot
        rot = ((angReal - angPlan) % 360 + 360) % 360
        val ratio = hypot(de, dn) / hypot(pb[0] - pa[0], pb[1] - pa[1])
        // kranų strėlių ir bokštų kryptys sukasi kartu su planu
        val d = rot - oldRot
        for ((c, _) in keep) { c.az = ((c.az + d) % 360 + 360) % 360; c.trot = ((c.trot + d) % 90 + 90) % 90 }
        restore(ctx, keep)
        anchorOne(ctx, a, la[0], la[1]); anchored = 2; save(ctx)
        return ratio
    }
    /** Ranka priderinimas žemėlapyje: planas (su kranais) pastumiamas dE (rytai) / dN (šiaurė) metrais; saugoma commit(). */
    fun shift(dE: Double, dN: Double) {
        val keep = cranesOnPlan()
        lat0 += dN / M; lon0 += dE / (M * cos(Math.toRadians(lat0)))
        if (anchored < 1) anchored = 1
        for ((c, uv) in keep) latLonOf(uv[0], uv[1])?.let { c.lat = it[0]; c.lon = it[1] }
    }
    /** Planas (su kranais) pasukamas dDeg° pagal laikrodžio rodyklę apie tašką (latC, lonC) – pvz. žemėlapio kryželį. */
    fun rotateAbout(latC: Double, lonC: Double, dDeg: Double) {
        val keep = cranesOnPlan()
        val k = M * cos(Math.toRadians(lat0))
        val e = (lon0 - lonC) * k; val n = (lat0 - latC) * M
        val a = Math.toRadians(dDeg); val e2 = e * cos(a) + n * kotlin.math.sin(a); val n2 = -e * kotlin.math.sin(a) + n * cos(a)
        lat0 = latC + n2 / M; lon0 = lonC + e2 / k
        rot = ((rot + dDeg) % 360 + 360) % 360
        if (anchored < 1) anchored = 1
        for ((c, _) in keep) { c.az = ((c.az + dDeg) % 360 + 360) % 360; c.trot = ((c.trot + dDeg) % 90 + 90) % 90 }
        for ((c, uv) in keep) latLonOf(uv[0], uv[1])?.let { c.lat = it[0]; c.lon = it[1] }
    }
    fun commit(ctx: Context) { save(ctx); Crane3D.save(ctx) }
    /** Plano kampai (lat, lon): kairė viršus, dešinė viršus, dešinė apačia, kairė apačia. */
    fun cornersLL(): Array<DoubleArray> = arrayOf(latLonOf(0.0, 0.0)!!, latLonOf(1.0, 0.0)!!, latLonOf(1.0, 1.0)!!, latLonOf(0.0, 1.0)!!)
    fun cranesOnPlan() = Crane3D.list.mapNotNull { c -> uvOf(c.lat, c.lon)?.takeIf { it[0] in -0.3..1.3 && it[1] in -0.3..1.3 }?.let { c to it } }
    private fun restore(ctx: Context, keep: List<Pair<Crane3D.C, DoubleArray>>) {
        for ((c, uv) in keep) latLonOf(uv[0], uv[1])?.let { c.lat = it[0]; c.lon = it[1] }
        Crane3D.save(ctx)
    }

    // ---- PlanGeo: vaizdo (u, v) ↔ koordinatės (plano centras – lat0, lon0; plano viršus – azimutu rot) ----
    override fun uvOf(lat: Double, lon: Double): DoubleArray? {
        if (w == 0 || h == 0) return null
        val e = (lon - lon0) * M * cos(Math.toRadians(lat0)); val n = (lat - lat0) * M
        val r = Math.toRadians(rot); val x = e * kotlin.math.cos(r) - n * kotlin.math.sin(r); val y = e * kotlin.math.sin(r) + n * kotlin.math.cos(r)
        val m = mppOr()
        return doubleArrayOf((x / m + w / 2.0) / w, (-y / m + h / 2.0) / h)
    }
    override fun latLonOf(u: Double, v: Double): DoubleArray? {
        if (w == 0 || h == 0) return null
        val p = local(u, v); val r = Math.toRadians(rot)
        val e = p[0] * kotlin.math.cos(r) + p[1] * kotlin.math.sin(r); val n = -p[0] * kotlin.math.sin(r) + p[1] * kotlin.math.cos(r)
        return doubleArrayOf(lat0 + n / M, lon0 + e / (M * cos(Math.toRadians(lat0))))
    }
    override fun widthM(): Double? = if (w == 0) null else w * mppOr()
    override val isPgd = false
}
