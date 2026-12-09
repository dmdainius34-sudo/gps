package lt.example.gnss

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.view.View
import androidx.core.graphics.ColorUtils
import kotlin.math.cos
import kotlin.math.sin

/**
 * Signalo kokybės spalvos (pagal vidutinį C/N0): juoda + raudona – labai blogai, tamsiai mėlyna – blogai,
 * šviesiai mėlyna + geltona – geriau, geltona – puiku. Grąžina dvi sodrias spalvas.
 */
/**
 * NLO lango fono spalvos pagal ryšio kokybę (dB-Hz): blogas – šviesiai mėlyna, geras – geltona, tarp jų – sklandžiai.
 * Be juodos ir raudonos (2026-12-09: tamsus fonas esant blogam ryšiui uždengdavo tekstą – nieko nesimatydavo).
 */
fun qualityColors(db: Float?): Pair<Int, Int> {
    if (db == null) return 0xFFCBD5E1.toInt() to 0xFFE2E8F0.toInt()
    val k = ((db - 20f) / 18f).coerceIn(0f, 1f)                 // 20 dB-Hz ir mažiau – mėlyna, 38 ir daugiau – geltona
    return ColorUtils.blendARGB(0xFF7DB8F5.toInt(), 0xFFFDE047.toInt(), k) to ColorUtils.blendARGB(0xFFBFDBFE.toInt(), 0xFFFACC15.toInt(), k)
}

/** NLO meniu fonas: sodrios spalvotos dėmės lėtai plaukia ir mirga (kaip pagrindinis fonas), kraštas pulsuoja. */
class ShimmerDrawable(private val density: Float) : Drawable() {
    var t = 0f
    private var c1 = 0xFF64748B.toInt(); private var c2 = 0xFF94A3B8.toInt()
    private var tc1 = c1; private var tc2 = c2
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val clip = Path()

    fun setSignal(db: Float?) { val (a, b) = qualityColors(db); tc1 = a; tc2 = b }

    override fun draw(c: Canvas) {
        c1 = ColorUtils.blendARGB(c1, tc1, 0.05f); c2 = ColorUtils.blendARGB(c2, tc2, 0.05f)
        val b = bounds; val w = b.width().toFloat(); val h = b.height().toFloat(); if (w <= 0f || h <= 0f) return
        val r = 16f * density
        clip.reset(); clip.addRoundRect(RectF(b), r, r, Path.Direction.CW)
        c.save(); c.clipPath(clip)
        c.drawColor(0xFFFFFFFF.toInt())
        val ang = t * 2 * Math.PI
        val cols = intArrayOf(c1, c2, ColorUtils.blendARGB(c1, c2, 0.5f))
        for (i in cols.indices) {
            val ph = ang + i * 2 * Math.PI / cols.size
            val cx = b.left + w * (0.5f + 0.42f * cos(ph).toFloat()); val cy = b.top + h * (0.5f + 0.38f * sin(ph * 1.3).toFloat())
            // mirgėjimas: kiekviena dėmė savo ritmu ryškėja ir blėsta
            val fl = (0.55f + 0.25f * sin(ph * 3.0 + i).toFloat()).coerceIn(0.2f, 0.85f)
            paint.shader = RadialGradient(cx, cy, maxOf(w, h) * 0.7f, (cols[i] and 0x00FFFFFF) or ((fl * 255).toInt() shl 24), cols[i] and 0x00FFFFFF, Shader.TileMode.CLAMP)
            c.drawRect(RectF(b), paint)
        }
        paint.shader = null
        c.restore()
        border.strokeWidth = 4f * density
        val pulse = (0.6f + 0.4f * sin(ang * 2).toFloat())
        border.color = (ColorUtils.blendARGB(c1, c2, 0.5f + 0.5f * sin(ang).toFloat()) and 0x00FFFFFF) or ((pulse * 255).toInt() shl 24)
        val inset = border.strokeWidth / 2
        c.drawRoundRect(RectF(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset), r, r, border)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * C/N0 „krioklys“: kiekvieną sekundę viršuje nauja eilutė – kiekvienas palydovas taškas pagal signalo stiprumą
 * (kairėje silpni, dešinėje stiprūs), senesnės eilutės leidžiasi žemyn ir blėsta.
 */
class CnoFallView(ctx: Context) : View(ctx) {
    private val dp = ctx.resources.displayMetrics.density
    /** Taškas: C/N0, spalva, juostos būsena (0 – naudojama / nežinoma, 1 – programos atmesta, 2 – užtildyta ranka,
     *  3 – tinkama, bet naudojama kita to palydovo juosta). */
    private class Pt(val db: Float, val col: Int, val cls: Int)
    /** Eilutės (naujausia – pirma): juosta („GPS12/L1“) -> taškas. */
    private val rows = ArrayDeque<Map<String, Pt>>()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f * ctx.resources.displayMetrics.density; color = 0xFF111827.toInt() }
    private val grid = Paint().apply { color = 0x33000000; strokeWidth = 1f }
    // automatinė skalė (jautriau): rodomas dabartinių signalų intervalas ±2 dB, keičiamas sklandžiai
    private var lo = 15f; private var hi = 48f
    /** Programos signalo slenkstis (dB-Hz): juoda vertikali riba, kairėje – išmetami signalai (pilkai pritemdyta). */
    var threshold = 20f
    private val shade = Paint().apply { color = 0x33000000 }
    private val thr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF000000.toInt() }

    /** Juostos būsena iš programos padėties (LiveRtk.bandStatus): 0 – naudojama / nežinoma, 1 – atmesta automatiškai, 2 – užtildyta ranka. */
    private fun cls(key: String): Int {
        if (ManualMute.hasBand(key.substringBefore('/'), key.substringAfter('/', "L1"))) return 2
        if (System.currentTimeMillis() - LiveRtk.bandStatusMs > 5_000L) return 0
        val w = LiveRtk.bandStatus[key] ?: return 0
        // „naudojama kita juosta“ – signalas geras, ne atmestas (anksčiau piešta blyškiai, BeiDou B1C ties stipriais signalais atrodė kaip atmesta)
        return if (w == SatStats.USED) 0 else if (w == SatStats.ALT_BAND) 3 else 1
    }

    /** Linijos be lusto C/N0 triukšmo (tas pats glodinimas kaip programos padėtyje). */
    private val smooth = CnoSmooth(CnoSmooth.CHART_TAU)

    fun addSample(sats: List<Sat>) {
        val tS = System.currentTimeMillis() / 1000.0
        // kiekviena juosta – atskira linija (raktas „GPS12/L1“, „GPS12/L5“, „BDS37/B1C“), kad būtų matoma ir tildoma atskirai;
        // vienoje juostoje kelis signalus (GPS L1 C/A ir L1C) sujungia stipriausias – kitaip linija šokinėdavo („košė“)
        val m = sats.filter { it.cn0 > 0f }.groupBy { it.const + it.svid + "/" + it.band }
            .mapValues { (k, l) -> val b = l.maxByOrNull { it.cn0 }!!; Pt(smooth.of(k, b.cn0.toDouble(), tS).toFloat(), when (b.band) {
                "L5" -> ColorUtils.blendARGB(constColor(b.const), android.graphics.Color.WHITE, 0.45f)
                "B1C" -> ColorUtils.blendARGB(constColor(b.const), android.graphics.Color.BLACK, 0.4f)
                else -> constColor(b.const) }, cls(k)) }
        rows.addFirst(m)
        while (rows.size > 60) rows.removeLast()
        if (m.isNotEmpty()) {
            val mn = m.values.minOf { it.db } - 2f; val mx = m.values.maxOf { it.db } + 2f
            lo += (minOf(mn, mx - 8f) - lo) * 0.2f; hi += (maxOf(mx, mn + 8f) - hi) * 0.2f
        }
        invalidate()
    }

    // dvigubai aukštesnis (sekundė – 4 taškai); kiekviena sistema – savo stulpelyje (GPS | Galileo | GLONASS | BeiDou), kad nesimaišytų
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (280 * dp).toInt())

    private val bands = listOf(listOf("GPS", "QZS") to "GPS", listOf("GAL") to "Galileo", listOf("GLO") to "GLONASS", listOf("BDS") to "BeiDou")
    private val sep = Paint().apply { color = 0x66000000; strokeWidth = 2f }
    /** Bakstelėjus stulpelį: (sistemos pavadinimas, jos juostos) – rankinio užtildymo jungikliams. */
    var onBandTap: ((String, List<String>) -> Unit)? = null
    private val mutedLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x99888888.toInt()
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(6f, 6f), 0f) }
    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        if (e.actionMasked == android.view.MotionEvent.ACTION_UP && width > 0) {
            val bi = (e.x / (width.toFloat() / bands.size)).toInt().coerceIn(0, bands.size - 1)
            val keys = rows.flatMap { it.keys }.distinct().filter { k -> bands[bi].first.any { k.startsWith(it) } }
                .sortedWith(compareBy({ k -> k.substringBefore('/').dropWhile { !it.isDigit() }.toIntOrNull() ?: 0 }, { it }))
            onBandTap?.invoke(bands[bi].second, keys)
        }
        return true
    }

    /** Tekstas per visą plotį: jei netelpa – mažinamas šriftas (antraštė persidengdavo su „silpni“ / „stiprūs“). */
    private fun fitText(c: Canvas, s: String, x: Float, y: Float, maxW: Float) {
        val ts = txt.textSize
        val w0 = txt.measureText(s)
        if (w0 > maxW && w0 > 0f) txt.textSize = ts * (maxW / w0)
        c.drawText(s, x, y, txt)
        txt.textSize = ts
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val top = 46 * dp; val rowH = 4 * dp
        // 1 eilutė – skalė, 2–3 – legenda (atskirai, kad nepersidengtų)
        c.drawText("silpni %.0f".format(java.util.Locale.US, lo), 2 * dp, 10 * dp, txt)
        txt.textAlign = Paint.Align.RIGHT; c.drawText("%.0f stiprūs".format(java.util.Locale.US, hi), w - 2 * dp, 10 * dp, txt)
        txt.textAlign = Paint.Align.CENTER
        txt.color = 0xFF374151.toInt()
        fitText(c, "stora – naudojama · plona – tinka, naudojama kita juosta · blyški – atmesta · brūkšninė – užtildyta", w / 2, 21 * dp, w - 4 * dp)
        fitText(c, "šviesesnė – L5 · tamsesnė – B1C · viršuje – dabar", w / 2, 31 * dp, w - 4 * dp)
        txt.color = 0xFF111827.toInt(); txt.textAlign = Paint.Align.LEFT
        val bw = w / bands.size
        val keys = rows.firstOrNull()?.keys ?: emptySet()
        for ((bi, band) in bands.withIndex()) {
            val x0 = bi * bw
            fun xOf(db: Float) = x0 + ((db - lo) / (hi - lo)).coerceIn(0f, 1f) * bw
            var g = (kotlin.math.ceil(lo / 5f) * 5f); while (g < hi) { val x = xOf(g); c.drawLine(x, top, x, h, grid); g += 5f }
            // slenkstis: kairėje išmetami signalai
            val tx = xOf(threshold)
            if (threshold > lo) { c.drawRect(x0, top, minOf(tx, x0 + bw), h, shade); thr.strokeWidth = 2f * dp; c.drawLine(tx, top, tx, h, thr) }
            val bk = keys.filter { k -> band.first.any { k.startsWith(it) } }
            txt.color = constColor(band.first[0]); txt.isFakeBoldText = true
            fitText(c, "${band.second} (${bk.map { it.substringBefore('/') }.distinct().size})", x0 + 3 * dp, top - 4 * dp, bw - 5 * dp)
            txt.color = 0xFF111827.toInt(); txt.isFakeBoldText = false
            if (bi > 0) c.drawLine(x0, top - 12 * dp, x0, h, sep)
            for (k in bk) {
                // atkarpos (be pertraukų); kiekvienos pradžia (seniausi taškai – apačioje) nupjaunama, kol signalas dar „kyla“ iš nulio;
                // kiekviena atkarpa tarp dviejų taškų piešiama pagal naujesnio taško būseną – matosi, kada juosta naudota, kada atmesta
                val seg = ArrayList<Pair<Pt, Float>>()                          // (taškas, y)
                fun flush() {
                    if (seg.isEmpty()) return
                    val med = seg.map { it.first.db }.sorted()[seg.size / 2]
                    var end = seg.size
                    while (end > 1 && seg[end - 1].first.db < med - 4f) end--
                    for (j in 1 until end) {
                        val a = seg[j - 1]; val b = seg[j]; val pt = a.first
                        val x1 = xOf(a.first.db); val x2 = xOf(b.first.db)
                        when (pt.cls) {
                            2 -> { mutedLine.strokeWidth = 1.2f * dp; c.drawLine(x1, a.second, x2, b.second, mutedLine) }
                            1 -> { line.color = pt.col; line.strokeWidth = 1.0f * dp; line.alpha = 70; c.drawLine(x1, a.second, x2, b.second, line) }
                            3 -> { line.color = pt.col; line.strokeWidth = 0.9f * dp; line.alpha = 230; c.drawLine(x1, a.second, x2, b.second, line) }
                            else -> { line.color = pt.col; line.strokeWidth = 1.6f * dp; line.alpha = 230; c.drawLine(x1, a.second, x2, b.second, line) }
                        }
                    }
                    seg.clear()
                }
                for ((i, row) in rows.withIndex()) {
                    val y = top + i * rowH; if (y > h) break
                    val v = row[k]
                    if (v == null) { flush(); continue }
                    seg.add(v to y)
                }
                flush()
            }
        }
    }
}

/** Piktograma „pasukite prietaisą į šiaurę“: prietaiso stačiakampis, aplink jį lenkta rodyklė ir raudona N viršuje. */
class DeviceTurnIcon(ctx: Context) : View(ctx) {
    private val dp = ctx.resources.displayMetrics.density
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44000000 }
    private val ln = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFFFFFFFF.toInt(); strokeCap = Paint.Cap.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val nTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFEF4444.toInt(); textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val cx = w / 2; val cy = h / 2; val r = minOf(w, h) / 2
        c.drawCircle(cx, cy, r, bg)
        ln.strokeWidth = 1.6f * dp
        // prietaisas
        val pw = r * 0.42f; val ph = r * 0.72f
        c.drawRoundRect(RectF(cx - pw / 2, cy - ph / 2 + r * 0.08f, cx + pw / 2, cy + ph / 2 + r * 0.08f), r * 0.1f, r * 0.1f, ln)
        // lenkta rodyklė aplink
        val ar = r * 0.68f
        c.drawArc(RectF(cx - ar, cy - ar + r * 0.08f, cx + ar, cy + ar + r * 0.08f), 200f, 230f, false, ln)
        val ang = Math.toRadians(70.0); val tx = cx + ar * cos(ang).toFloat(); val ty = cy + r * 0.08f + ar * sin(ang).toFloat()
        val head = Path().apply { moveTo(tx, ty); lineTo(tx + r * 0.2f, ty - r * 0.02f); lineTo(tx + r * 0.05f, ty - r * 0.2f); close() }
        c.drawPath(head, fill)
        // N viršuje
        nTxt.textSize = r * 0.42f
        c.drawText("N", cx, cy - r * 0.48f, nTxt)
    }
}

/** „Čia žemė“: įžeminimo ženklas permatomame skritulyje; matuojant – geltonas eigos lankas, išmatavus – žalias taškelis. */
class GroundIcon(ctx: Context) : View(ctx) {
    private val dp = ctx.resources.displayMetrics.density
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44000000 }
    private val ln = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFFFFFFFF.toInt(); strokeCap = Paint.Cap.ROUND }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFFFACC15.toInt(); strokeCap = Paint.Cap.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF22C55E.toInt() }
    /** < 0 – nematuojama; 0..1 – matavimo eiga. */
    var progress = -1f
        set(v) { if (field != v) { field = v; invalidate() } }
    var hasGround = false
        set(v) { if (field != v) { field = v; invalidate() } }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val cx = w / 2; val cy = h / 2; val r = minOf(w, h) / 2
        c.drawCircle(cx, cy, r, bg)
        ln.strokeWidth = 1.8f * dp
        // įžeminimo ženklas: stulpelis ir trys mažėjantys brūkšniai
        c.drawLine(cx, cy - r * 0.5f, cx, cy, ln)
        c.drawLine(cx - r * 0.48f, cy, cx + r * 0.48f, cy, ln)
        c.drawLine(cx - r * 0.3f, cy + r * 0.2f, cx + r * 0.3f, cy + r * 0.2f, ln)
        c.drawLine(cx - r * 0.12f, cy + r * 0.4f, cx + r * 0.12f, cy + r * 0.4f, ln)
        if (progress >= 0f) {
            arc.strokeWidth = 2.6f * dp
            val m = arc.strokeWidth
            c.drawArc(RectF(m, m, w - m, h - m), -90f, 360f * progress.coerceIn(0.02f, 1f), false, arc)
        } else if (hasGround) c.drawCircle(cx + r * 0.62f, cy - r * 0.62f, r * 0.17f, dot)
    }
}
