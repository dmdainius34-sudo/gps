package lt.example.gnss

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dangaus kliūčių žemėlapis: langeliai 5° (azimutas) × 5° (aukštis); azimutas – prietaiso arba pasaulio atžvilgiu.
 * Vaizdui – clsSmooth: langelis be pakankamų duomenų klasifikuojamas pagal 3×3 kaimynų sumą (tarpai užsipildo, sienos ištisinės).
 */
class SkyMap(val file: String) {
    private class Cell {
        var n = 0; var cn0 = 0.0; var nRes = 0; var nlos = 0; var absRes = 0.0; var slips = 0; var nPh = 0
        /** Signalo trūkumas iki laukiamo (dB): suma ir kiekis. */
        var sDef = 0.0; var nDef = 0
        /** Kodo–fazės (Doplerio) paklaida: |suma|, kiekis, kiek didelių (> 8 m). */
        var sMp = 0.0; var nMp = 0; var nMpBig = 0
        /** Senų duomenų užmiršimas: daug sukaupus, visos sumos perpus – nauji duomenys sveria daugiau. */
        fun halve() { n /= 2; cn0 /= 2; nRes /= 2; nlos /= 2; absRes /= 2; slips /= 2; nPh /= 2; sDef /= 2; nDef /= 2; sMp /= 2; nMp /= 2; nMpBig /= 2 }
    }
    private var cells = Array(CabinMap.AZ * CabinMap.EL) { Cell() }
    /** Daugiausia mėginių langelyje – toliau senesni perpus nusveriami (žemėlapis prisitaiko prie pokyčių). */
    private val MAXN = 3000
    var samples = 0L
        private set

    private fun ia(az: Double) = (((az % 360) + 360) % 360 / CabinMap.STEP).toInt().coerceIn(0, CabinMap.AZ - 1)
    private fun ie(el: Double) = (el / CabinMap.STEP).toInt().coerceIn(0, CabinMap.EL - 1)
    private fun idx(az: Double, el: Double): Int? = if (el < 0 || el > 90) null else ie(el) * CabinMap.AZ + ia(az)

    /**
     * Pasukti žemėlapį azimutu (°): po šiaurės kalibravimo kabinos žemėlapis (kryptys prietaiso atžvilgiu) buvo mokytas
     * su ankstesne, klaidinga kryptimi – jis perstumiamas tiek, kiek pataisyta, užuot ištrynus (išmokta nedingsta).
     */
    @Synchronized fun rotateAz(deg: Double) {
        val k = Math.round(deg / CabinMap.STEP).toInt()
        if (k % CabinMap.AZ == 0) return
        val old = cells.copyOf()
        for (e in 0 until CabinMap.EL) for (a in 0 until CabinMap.AZ) {
            val na = ((a + k) % CabinMap.AZ + CabinMap.AZ) % CabinMap.AZ
            cells[e * CabinMap.AZ + na] = old[e * CabinMap.AZ + a]
        }
    }

    @Synchronized fun load(d: File) {
        val f = File(d, file); if (!f.exists()) return
        try {
            val lines = f.readLines()
            val head = lines.firstOrNull() ?: ""
            val v2 = head.contains("v2")                         // v1 liekanos kauptos ir nesuartėjus RTK – atmetamos
            val g5 = head.contains("g5")                         // 5° tinklelis; senas 10° – išskaidomas į 4 langelius
            lines.drop(1).forEach { l ->
                val v = l.split(','); if (v.size < 8) return@forEach
                val i = v[0].toInt()
                val parts = if (g5) listOf(i) else {
                    val e = i / 36; val a = i % 36
                    listOf((2 * e) * CabinMap.AZ + 2 * a, (2 * e) * CabinMap.AZ + 2 * a + 1, (2 * e + 1) * CabinMap.AZ + 2 * a, (2 * e + 1) * CabinMap.AZ + 2 * a + 1)
                }
                val k = parts.size
                for (j in parts) {
                    if (j !in cells.indices) continue
                    val c = cells[j]
                    c.n += (v[1].toInt() + k - 1) / k; c.cn0 += v[2].toDouble() / k
                    if (v2) { c.nRes += (v[3].toInt() + k - 1) / k; c.nlos += (v[4].toInt() + k - 1) / k; c.absRes += v[5].toDouble() / k }
                    c.slips += v[6].toInt() / k; c.nPh += v[7].toInt() / k
                    if (v.size >= 13) { c.sDef += v[8].toDouble() / k; c.nDef += v[9].toInt() / k; c.sMp += v[10].toDouble() / k; c.nMp += v[11].toInt() / k; c.nMpBig += v[12].toInt() / k }
                    samples += c.n
                }
            }
        } catch (_: Exception) {}
    }

    @Synchronized fun save(d: File) {
        try {
            File(d, file).bufferedWriter().use { w ->
                w.write("langelis,n,cn0_suma,n_liekanu,n_atspindziu,abs_liekanu_suma,fazes_truikiai,n_fazes,trukumo_suma,n_trukumo,mp_suma,n_mp,n_mp_dideliu,v2,g5\n")
                for ((i, c) in cells.withIndex()) if (c.n > 0 || c.nRes > 0 || c.nDef > 0 || c.nMp > 0)
                    w.write(String.format(Locale.US, "%d,%d,%.1f,%d,%d,%.1f,%d,%d,%.1f,%d,%.1f,%d,%d\n", i, c.n, c.cn0, c.nRes, c.nlos, c.absRes, c.slips, c.nPh,
                        c.sDef, c.nDef, c.sMp, c.nMp, c.nMpBig))
            }
        } catch (_: Exception) {}
    }

    @Synchronized fun clear() { for (i in cells.indices) cells[i] = Cell(); samples = 0 }

    /** Vidutinis C/N0 langelyje (jei mažai mėginių – 3×3 kaimynų vidurkis) arba null. */
    @Synchronized fun meanCn0(az: Double, el: Double, minN: Int = 8): Double? {
        val i = idx(az, el) ?: return null
        val c = cells[i]; if (c.n >= minN) return c.cn0 / c.n
        val a0 = ia(az); val e0 = ie(el); var n = 0; var sum = 0.0
        for (de in -1..1) for (da in -1..1) {
            val e = e0 + de; if (e < 0 || e >= CabinMap.EL) continue
            val cc = cells[e * CabinMap.AZ + (a0 + da + CabinMap.AZ) % CabinMap.AZ]; n += cc.n; sum += cc.cn0
        }
        return if (n >= minN) sum / n else null
    }

    @Synchronized fun addCn0(az: Double, el: Double, cn0: Double) { val i = idx(az, el) ?: return; if (cells[i].n >= MAXN) cells[i].halve(); cells[i].n++; cells[i].cn0 += cn0; samples++ }

    /** Signalo trūkumas iki laukiamo (dB) ir kodo–fazės paklaida (m, NaN – nėra). */
    @Synchronized fun addQuality(az: Double, el: Double, def: Double, mp: Double) {
        val i = idx(az, el) ?: return; val c = cells[i]
        if (c.nDef >= MAXN || c.nMp >= MAXN) c.halve()
        c.sDef += def; c.nDef++
        if (!mp.isNaN()) { c.sMp += abs(mp); c.nMp++; if (abs(mp) > 8.0) c.nMpBig++ }
    }

    /** Kiek langelio išvada patikima (0…1): kuo daugiau įrodymų, tuo arčiau 1. */
    @Synchronized fun confidence(az: Double, el: Double): Double {
        val c = cells[idx(az, el) ?: return 0.0]
        val ev = c.nRes * 2.0 + c.nMp + c.nDef * 0.5 + c.n * 0.25
        return 1.0 - kotlin.math.exp(-ev / 40.0)
    }

    @Synchronized fun addRtk(az: Double, el: Double, res: Double, slip: Boolean) {
        val i = idx(az, el) ?: return
        if (cells[i].nRes >= MAXN || cells[i].nPh >= MAXN) cells[i].halve()
        if (!res.isNaN()) { cells[i].nRes++; cells[i].absRes += abs(res); if (abs(res) > 10.0) cells[i].nlos++ }
        cells[i].nPh++; if (slip) cells[i].slips++
    }

    private fun classify(n: Int, cn0: Double, nRes: Int, nlos: Int, absRes: Double, sDef: Double = 0.0, nDef: Int = 0,
                         sMp: Double = 0.0, nMp: Int = 0, nMpBig: Int = 0): Int {
        // atspindžiai: dauguma liekanų > 10 m ir vidutinė > 8 m (kabinoje vien kodo triukšmas siekia ~5–10 m)
        if (nRes >= 12 && nlos.toDouble() / nRes > 0.5 && absRes / nRes > 8.0) return CabinMap.REFLECT
        // be RTK: kodo–fazės paklaida dažnai didelė – atspindžiai
        if (nMp >= 30 && sMp / nMp > 6.0 && nMpBig.toDouble() / nMp > 0.3) return CabinMap.REFLECT
        // užstota: signalas gerokai silpnesnis už laukiamą tam aukščiui (be modelio – grubus slenkstis)
        if (nDef >= 20) { if (sDef / nDef > 7.0) return CabinMap.WEAK }
        else if (n >= 20 && cn0 / n < 24.0) return CabinMap.WEAK
        if (n >= 20 || nRes >= 12 || nMp >= 30 || nDef >= 20) return CabinMap.CLEAN
        return CabinMap.UNKNOWN
    }

    /** Langelio klasė tik iš jo paties duomenų (filtrams). */
    @Synchronized fun cls(az: Double, el: Double): Int {
        val c = cells[idx(az, el) ?: return CabinMap.UNKNOWN]
        return classify(c.n, c.cn0, c.nRes, c.nlos, c.absRes, c.sDef, c.nDef, c.sMp, c.nMp, c.nMpBig)
    }

    /** Vaizdui: savas langelis, o jei duomenų mažai – 3×3 kaimynų suma. */
    @Synchronized fun clsSmooth(az: Double, el: Double): Int {
        if (el < 0 || el > 90) return CabinMap.UNKNOWN
        val own = cls(az, el); if (own != CabinMap.UNKNOWN) return own
        val a0 = ia(az); val e0 = ie(el)
        var n = 0; var cn = 0.0; var nr = 0; var nl = 0; var ar = 0.0; var sd = 0.0; var nd = 0; var sm = 0.0; var nm = 0; var nb = 0
        for (de in -1..1) for (da in -1..1) {
            val e = e0 + de; if (e < 0 || e >= CabinMap.EL) continue
            val c = cells[e * CabinMap.AZ + (a0 + da + CabinMap.AZ) % CabinMap.AZ]
            n += c.n; cn += c.cn0; nr += c.nRes; nl += c.nlos; ar += c.absRes; sd += c.sDef; nd += c.nDef; sm += c.sMp; nm += c.nMp; nb += c.nMpBig
        }
        return classify(n, cn, nr, nl, ar, sd, nd, sm, nm, nb)
    }

    fun counts(): IntArray {
        val n = IntArray(4)
        for (e in 0 until CabinMap.EL) for (a in 0 until CabinMap.AZ) n[cls(CabinMap.center(a), CabinMap.center(e))]++
        return n
    }

    fun sectors(): String = (0 until 12).joinToString(" ") { s ->
        val per = (30.0 / CabinMap.STEP).toInt()
        val cs = (0 until CabinMap.EL).flatMap { e -> (s * per until s * per + per).map { a -> clsSmooth(CabinMap.center(a), CabinMap.center(e)) } }.filter { it != CabinMap.UNKNOWN }
        val lab = when { cs.isEmpty() -> "?"; cs.count { it == CabinMap.REFLECT } * 3 >= cs.size -> "A"; cs.count { it == CabinMap.WEAK } * 2 >= cs.size -> "U"; else -> "Š" }
        "%d°:%s".format(Locale.US, s * 30, lab)
    }
}

/**
 * Du dangaus kliūčių žemėlapiai: kabinos (azimutas prietaiso atžvilgiu – kas sukasi kartu su kabina) ir aplinkos
 * (azimutas nuo šiaurės – pastatai, kiti kranai). Kartu – „radaras“: atstumai iki atspindinčių paviršių iš papildomo signalo kelio.
 */
object CabinMap {
    const val STEP = 5.0
    const val AZ = 72; const val EL = 18
    /** Langelio (indeksas) centro kampas, °. */
    fun center(i: Int) = i * STEP + STEP / 2
    const val UNKNOWN = 0; const val CLEAN = 1; const val REFLECT = 2; const val WEAK = 3
    val cabin = SkyMap("cabin_map.csv")
    val world = SkyMap("world_map.csv")
    @Volatile var learn = true
    @Volatile var useInFilters = true
    private var dir: File? = null
    private var savedAt = 0L

    val samples get() = cabin.samples + world.samples

    @Synchronized fun load(ctx: Context) {
        val d = ctx.applicationContext.filesDir; if (dir == d) return
        dir = d
        val p = ctx.getSharedPreferences("cabin", Context.MODE_PRIVATE)
        learn = p.getBoolean("learn", true); useInFilters = p.getBoolean("use", true); useInSpp = p.getBoolean("use_spp", true)
        cabin.load(d); world.load(d); Radar.load(d); NlosModel.load(d); MagGrid.load(d); WifiFp.load(d)
    }

    @Synchronized fun save(force: Boolean = false) {
        val d = dir ?: return
        val now = System.currentTimeMillis(); if (!force && now - savedAt < 60_000) return
        savedAt = now
        cabin.save(d); world.save(d); Radar.save(d); NlosModel.save(d); MagGrid.save(d); WifiFp.save(d)
    }

    @Synchronized fun clear() { cabin.clear(); world.clear(); Radar.clear(); NlosModel.reset(); CnoModel.reset(); MpTrack.reset(); save(true) }

    /** Signalo stiprumas (kas sekundę). Aplinkos žemėlapiui kryptis nereikalinga; kabinos – reikia prietaiso krypties. */
    fun learnStatus(heading: Double?, sats: List<Sat>) {
        if (!learn) return
        for (s in sats) {
            if (s.elev < 5f || s.cn0 <= 0f) continue
            world.addCn0(s.az.toDouble(), s.elev.toDouble(), s.cn0.toDouble())
            if (heading != null) cabin.addCn0(s.az - heading, s.elev.toDouble(), s.cn0.toDouble())
        }
        save()
    }

    /** RTK epochos palydovai: [az, el, C/N0, kodo liekana, šuolis, kaukė]; sigH – RTK neapibrėžtumas (radarui). */
    fun learnRtk(heading: Double?, obs: Map<String, DoubleArray>, sigH: Double = Double.NaN) {
        if (!learn) return
        // liekanos prasmingos tik suartėjus RTK (kitaip jos – filtro, o ne aplinkos paklaida)
        if (sigH.isNaN() || sigH >= 1.0) return
        for (v in obs.values) {
            world.addRtk(v[0], v[1], v[3], v[4] > 0.5)
            if (heading != null) cabin.addRtk(v[0] - heading, v[1], v[3], v[4] > 0.5)
            Radar.add(v[0], v[1], v[3])
        }
    }

    /**
     * Tas pats kaip learnRtk, tik liekanos skaičiuotos ties žinoma kabinos vieta (krano ašis + spindulys + kabinos sekimas),
     * kai RTK kabinoje nesuartėja (σh 8–11 m). Kabinos vietos tikslumas ~1–3 m – radarui (dešimčių metrų atspindžiai) pakanka.
     */
    fun learnKnown(heading: Double?, obs: Map<String, DoubleArray>) {
        if (!learn) return
        for (v in obs.values) {
            world.addRtk(v[0], v[1], v[3], false)
            if (heading != null) cabin.addRtk(v[0] - heading, v[1], v[3], false)
            Radar.add(v[0], v[1], v[3])
        }
        knownEpochs++
    }
    @Volatile var knownEpochs = 0L

    /** Signalo trūkumas iki laukiamo ir kodo–fazės paklaida (kas sekundę, be RTK): į aplinkos ir (jei kryptis patikima) kabinos žemėlapį. */
    fun learnQuality(heading: Double?, az: Double, el: Double, def: Double, mp: Double) {
        if (!learn || el < 5.0) return
        world.addQuality(az, el, def, mp)
        if (heading != null) cabin.addQuality(az - heading, el, def, mp)
    }

    /** Kabinos žemėlapio klasė (santykinis azimutas). */
    fun cls(relAz: Double, el: Double): Int = cabin.cls(relAz, el)

    /** Kaukė filtrams: atspindžiai kabinos (prietaiso kryptimi) arba aplinkos (nuo šiaurės) žemėlapyje. */
    fun excluded(az: Double, el: Double, heading: Double?): Boolean {
        if (!useInFilters) return false
        if (world.cls(az, el) == REFLECT) return true
        return heading != null && cabin.cls(az - heading, el) == REFLECT
    }

    /** Ar išmoktas žemėlapis naudojamas programos padėtyje (svoriai). */
    @Volatile var useInSpp = true
    /** Svorio daugiklis palydovui (az, el – nuo šiaurės, °): kabinos žemėlapis (jei kryptis patikima), kitaip aplinkos. */
    fun sppWeight(az: Double, el: Double, heading: Double?): Double {
        val useCab = heading != null && cabin.cls(az - heading, el) != UNKNOWN
        val c = if (useCab) cabin.cls(az - heading!!, el) else world.cls(az, el)
        val k = when (c) { REFLECT -> 0.15; WEAK -> 0.4; else -> 1.0 }
        // kuo mažiau įrodymų langelyje, tuo švelniau sumažinamas svoris
        val conf = if (useCab) cabin.confidence(az - heading!!, el) else world.confidence(az, el)
        return 1.0 - (1.0 - k) * conf
    }

    fun text(): String {
        val c = cabin.counts(); val w = world.counts()
        return "Kabinos žemėlapis (0° – prietaiso kryptis): mėginių ${cabin.samples}; švarių ${c[CLEAN]}, atspindžių ${c[REFLECT]}, užstotų ${c[WEAK]}, nežinomų ${c[UNKNOWN]}\n" +
            "  Sektoriai (Š – švaru, A – atspindžiai, U – užstota, ? – nežinoma): ${cabin.sectors()}\n" +
            "Aplinkos žemėlapis (0° – šiaurė): mėginių ${world.samples}; švarių ${w[CLEAN]}, atspindžių ${w[REFLECT]}, užstotų ${w[WEAK]}, nežinomų ${w[UNKNOWN]}\n" +
            "  Sektoriai: ${world.sectors()}\n" +
            "Mokymasis ${if (learn) "įjungtas" else "išjungtas"}, filtruose ${if (useInFilters) "naudojama" else "nenaudojama"}\n" +
            "Mokymasis be RTK: kodo–fazės (Doplerio) paklaida ir signalo trūkumas iki laukiamo; klasifikatoriaus pavyzdžių iš žinomos vietos ${CabinLearn.labeled}\n" +
            NlosModel.text() + "\n" + Radar.text()
    }
}

/**
 * „Radaras“: atspindėto signalo papildomas kelias δ (RTK kodo liekana, m). Vertikalios sienos, statmenos palydovo krypčiai,
 * modelis: atspindys ateina iš priešingos pusės (azimutas + 180°), atstumas d ≈ δ / (2·cos(aukštis)).
 * Tai įvertis (sienos kryptis nežinoma – tikrasis atstumas gali būti didesnis).
 */
object Radar {
    const val FILE = "radar.csv"
    class P(val az: Double, val el: Double, val d: Double)
    private val pts = ArrayDeque<P>()

    @Synchronized fun add(satAz: Double, el: Double, res: Double) {
        if (res.isNaN() || res < 8.0 || res > 300.0 || el < 5 || el > 80) return
        val d = res / (2 * cos(Math.toRadians(el)))
        if (d > 200) return
        pts.addLast(P((satAz + 180) % 360, el, d)); while (pts.size > 20_000) pts.removeFirst()
    }

    @Synchronized fun points(): List<P> = pts.toList()
    @Synchronized fun clear() = pts.clear()

    @Synchronized fun load(d: File) {
        val f = File(d, FILE); if (!f.exists()) return
        try { f.readLines().drop(1).forEach { l -> val v = l.split(','); if (v.size >= 3) pts.addLast(P(v[0].toDouble(), v[1].toDouble(), v[2].toDouble())) } } catch (_: Exception) {}
    }

    @Synchronized fun save(d: File) {
        try { File(d, FILE).bufferedWriter().use { w -> w.write("azimutas_deg,aukstis_deg,atstumas_m\n"); pts.forEach { w.write(String.format(Locale.US, "%.1f,%.1f,%.1f\n", it.az, it.el, it.d)) } } } catch (_: Exception) {}
    }

    /** Atstumo mediana kiekviename 30° sektoriuje (nuo šiaurės). */
    @Synchronized fun text(): String {
        if (pts.isEmpty()) return "Radaras: atspindžių dar nėra (reikia gyvo RTK σh < 1 m arba kabinos sekimo; epochų iš kabinos vietos ${CabinMap.knownEpochs})"
        val s = (0 until 12).mapNotNull { k ->
            val d = pts.filter { (it.az / 30).toInt() == k }.map { it.d }.sorted()
            if (d.size < 5) null else "%d°: %.0f m (%d)".format(Locale.US, k * 30, d[d.size / 2], d.size)
        }
        return "Radaras (atspindinčių paviršių atstumai, 0° – šiaurė; mediana ir taškų skaičius): " + (if (s.isEmpty()) "per mažai taškų" else s.joinToString(", "))
    }
}

/**
 * Žiedinis vaizdas, paspaudus keičiasi: kabina (viršus – prietaisas), aplinka (viršus – šiaurė), radaras (atstumai iki 60 m).
 * Taškai – dabartiniai palydovai.
 */
class CabinMapView(ctx: Context) : View(ctx) {
    var heading: Double? = null
    var sats: List<Sat> = emptyList()
    var mode = 0
        private set
    var onMode: ((Int) -> Unit)? = null
    /** 3D forma: 0 – kupolas 10 m, 1 – patalpa (dėžė pagal matmenis). */
    var shape = 0
    /** Patalpa planšetės sistemoje (x – dešinė, y – priekis, z – aukštyn), m: plotis, ilgis, aukštis, planšetės poslinkis nuo centro (dešinėn, pirmyn), aukštis nuo grindų. */
    var roomW = 2.0; var roomL = 2.0; var roomH = 2.2; var roomDx = 0.0; var roomDy = 0.0; var roomZ = 1.2

    fun loadRoom(ctx: Context) {
        val p = ctx.getSharedPreferences("room", Context.MODE_PRIVATE)
        shape = p.getInt("shape", 0)
        roomW = p.getFloat("w", 2f).toDouble(); roomL = p.getFloat("l", 2f).toDouble(); roomH = p.getFloat("h", 2.2f).toDouble()
        roomDx = p.getFloat("dx", 0f).toDouble(); roomDy = p.getFloat("dy", 0f).toDouble(); roomZ = p.getFloat("z", 1.2f).toDouble()
    }

    fun saveRoom(ctx: Context) {
        ctx.getSharedPreferences("room", Context.MODE_PRIVATE).edit().putInt("shape", shape)
            .putFloat("w", roomW.toFloat()).putFloat("l", roomL.toFloat()).putFloat("h", roomH.toFloat())
            .putFloat("dx", roomDx.toFloat()).putFloat("dy", roomDy.toFloat()).putFloat("z", roomZ.toFloat()).apply()
    }

    /** Spindulio iš planšetės (kryptis d) susikirtimas su patalpos sienomis/lubomis: atstumas, m. */
    private fun roomHit(dx: Double, dy: Double, dz: Double): Double {
        val xmin = -roomW / 2 - roomDx; val xmax = roomW / 2 - roomDx
        val ymin = -roomL / 2 - roomDy; val ymax = roomL / 2 - roomDy
        val zmin = -roomZ; val zmax = roomH - roomZ
        var t = 1e9
        if (dx > 1e-9) t = minOf(t, xmax / dx) else if (dx < -1e-9) t = minOf(t, xmin / dx)
        if (dy > 1e-9) t = minOf(t, ymax / dy) else if (dy < -1e-9) t = minOf(t, ymin / dy)
        if (dz > 1e-9) t = minOf(t, zmax / dz) else if (dz < -1e-9) t = minOf(t, zmin / dz)
        return t.coerceIn(0.05, 100.0)
    }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(w: Int, h: Int) { val s = MeasureSpec.getSize(w); setMeasuredDimension(s, s) }

    // 3D vaizdo kamera: posūkis (yaw) ir pakilimas (pitch), keičiami vilkimu
    private var yaw = 0.0; private var pitch = 35.0
    private var dx0 = 0f; private var dy0 = 0f; private var lx = 0f; private var ly = 0f; private var dragged = false

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { dx0 = e.x; dy0 = e.y; lx = e.x; ly = e.y; dragged = false; parent?.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_MOVE -> {
                if (kotlin.math.abs(e.x - dx0) + kotlin.math.abs(e.y - dy0) > 12f) dragged = true
                if (dragged && mode == 3) {
                    yaw -= (e.x - lx) * 0.4; pitch = (pitch + (e.y - ly) * 0.3).coerceIn(-10.0, 89.0)
                    lx = e.x; ly = e.y; invalidate()
                }
            }
            MotionEvent.ACTION_UP -> { if (!dragged) { mode = (mode + 1) % 4; onMode?.invoke(mode); invalidate() } }
        }
        return true
    }

    override fun onDraw(c: Canvas) {
        if (mode == 3) { draw3d(c); return }
        val cx = width / 2f; val cy = height / 2f; val r = minOf(cx, cy) * 0.88f
        p.style = Paint.Style.FILL; p.color = 0xFF0B1020.toInt(); c.drawCircle(cx, cy, r, p)
        val h = heading
        // kiek pasukti: kabinoje viršus – prietaisas, aplinkoje ir radare – šiaurė
        if (mode == 2) drawRadar(c, cx, cy, r) else {
            val map = if (mode == 0) CabinMap.cabin else CabinMap.world
            val st = CabinMap.STEP.toFloat()
            for (e in 0 until CabinMap.EL) for (a in 0 until CabinMap.AZ) {
                val col = when (map.clsSmooth(CabinMap.center(a), CabinMap.center(e))) {
                    // švaru – neoninė geltona, kliūtis (užstota) – mėlyna, atspindžiai – raudona
                    CabinMap.CLEAN -> 0xDDE6FF00.toInt(); CabinMap.REFLECT -> 0xDDEF4444.toInt(); CabinMap.WEAK -> 0xDD2563EB.toInt(); else -> 0
                }
                if (col == 0) continue
                p.color = col
                val r1 = r * (90 - e * st) / 90f; val r0 = r * (90 - (e + 1) * st) / 90f
                val path = android.graphics.Path()
                val a0 = a * st - 90f
                path.arcTo(RectF(cx - r1, cy - r1, cx + r1, cy + r1), a0, st)
                path.arcTo(RectF(cx - r0, cy - r0, cx + r0, cy + r0), a0 + st, -st)
                path.close(); c.drawPath(path, p)
            }
        }
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = 0x66FFFFFF
        for (k in 1..3) c.drawCircle(cx, cy, r * k / 3f, p)
        c.drawLine(cx, cy - r, cx, cy + r, p); c.drawLine(cx - r, cy, cx + r, cy, p)
        p.style = Paint.Style.FILL; p.color = Color.WHITE; p.textSize = r * 0.11f; p.textAlign = Paint.Align.CENTER
        c.drawText(when (mode) { 0 -> "▲ prietaisas · KABINA"; 1 -> "Š · APLINKA"; else -> "Š · RADARAS (20/40/60 m) · KRYPTIS IŠ SIGNALŲ" }, cx, cy - r - 6, p)
        // prietaiso kryptis aplinkos ir radaro vaizde
        if (mode != 0 && h != null) {
            p.color = 0xFF38BDF8.toInt(); p.strokeWidth = 4f; p.style = Paint.Style.STROKE
            val a = Math.toRadians(h); c.drawLine(cx, cy, cx + (r * 0.95f * sin(a)).toFloat(), cy - (r * 0.95f * cos(a)).toFloat(), p)
            p.style = Paint.Style.FILL
        }
        if (mode == 2) return
        val rot = if (mode == 0) (h ?: return) else 0.0
        for (s in sats) {
            if (s.elev < 0f) continue
            val rel = Math.toRadians(s.az - rot); val rr = r * (90 - s.elev) / 90f
            p.color = if (s.used) Color.WHITE else 0x99FFFFFF.toInt()
            c.drawCircle(cx + (rr * sin(rel)).toFloat(), cy - (rr * cos(rel)).toFloat(), r * 0.035f, p)
        }
    }

    /**
     * 3D: stebėtojas centre (planšetės sistema: +y – planšetės kryptis, +z – aukštyn). Kiekvienam kliūties langeliui –
     * kubelis ta kryptimi (atstumas – radaro mediana tame sektoriuje arba 10 m): mėlyna – kliūtis, raudona – atspindžiai;
     * švarios kryptys – maži geltoni taškai. Permatoma kabinos dėžė ir žemės tinklelis; vilkite – sukasi vaizdas.
     */
    private fun draw3d(c: Canvas) {
        c.drawColor(0xFF0B1020.toInt())
        val w = width.toFloat(); val hgt = height.toFloat()
        val h = heading
        val cy = Math.toRadians(yaw); val cp = Math.toRadians(pitch)
        val room = shape == 1
        val sceneR = if (room) maxOf(roomW, roomL, roomH) else 10.0
        val camD = 3.4 * sceneR; val f = minOf(w, hgt) * 1.1
        // pasaulio (planšetės) taškas -> ekranas; grąžina (x, y, gylis)
        fun proj(x: Double, y: Double, z: Double): DoubleArray? {
            val x1 = x * cos(cy) - y * sin(cy); val y1 = x * sin(cy) + y * cos(cy)
            val y2 = y1 * cos(cp) + z * sin(cp); val z2 = -y1 * sin(cp) + z * cos(cp)
            val depth = camD + y2
            if (depth < 1.0) return null
            return doubleArrayOf(w / 2 + f * x1 / depth, hgt * 0.55 - f * z2 / depth, depth)
        }
        val eyeZ = if (room) 0.0 else 1.5                       // patalpoje – planšetė koordinačių pradžioje
        val gridH = if (room) -roomZ else 0.0; val gridS = sceneR / 2; val gridN = 4
        fun gridProj(x: Double, y: Double) = proj(x, y, gridH)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = 0x334ADE80
        for (k in -gridN..gridN) {                               // grindų / žemės tinklelis
            val a = gridProj(k * gridS, -gridN * gridS); val b = gridProj(k * gridS, gridN * gridS)
            if (a != null && b != null) c.drawLine(a[0].toFloat(), a[1].toFloat(), b[0].toFloat(), b[1].toFloat(), p)
            val a2 = gridProj(-gridN * gridS, k * gridS); val b2 = gridProj(gridN * gridS, k * gridS)
            if (a2 != null && b2 != null) c.drawLine(a2[0].toFloat(), a2[1].toFloat(), b2[0].toFloat(), b2[1].toFloat(), p)
        }
        // plytelės 10 m spinduliu (5°×5°), ištisinės; kontūras – kur keičiasi klasė (sienų kraštai)
        class Face(val pts: List<DoubleArray>, val depth: Double, val col: Int, val edges: BooleanArray)
        val faces = ArrayList<Face>()
        val D = 10.0
        val grid = Array(CabinMap.EL) { ei -> IntArray(CabinMap.AZ) { ai ->
            val rel = CabinMap.center(ai); val el = CabinMap.center(ei)
            val wc = if (h != null) CabinMap.world.clsSmooth(rel + h, el) else CabinMap.UNKNOWN
            val cc = CabinMap.cabin.clsSmooth(rel, el)
            when { wc == CabinMap.REFLECT || cc == CabinMap.REFLECT -> 2; wc == CabinMap.WEAK || cc == CabinMap.WEAK -> 1
                wc == CabinMap.CLEAN || cc == CabinMap.CLEAN -> 0; else -> -1 }
        } }
        fun pt(azD: Double, elD: Double): DoubleArray? {
            val a = Math.toRadians(azD); val e = Math.toRadians(elD)
            val dx = kotlin.math.cos(e) * sin(a); val dy = kotlin.math.cos(e) * cos(a); val dz = sin(e)
            val t = if (room) roomHit(dx, dy, dz) else D             // patalpoje – ten, kur kryptis kerta sieną ar lubas
            return proj(t * dx, t * dy, eyeZ + t * dz)
        }
        val st = CabinMap.STEP
        for (ei in 0 until CabinMap.EL) for (ai in 0 until CabinMap.AZ) {
            val cls = grid[ei][ai]; if (cls < 0) continue
            val a0 = ai * st; val a1 = a0 + st; val e0 = ei * st; val e1 = minOf(90.0, e0 + st)
            // patalpoje plytelė smulkinama 2×2, kad ties sienų kampais nesilankstytų
            val sub = if (room) 2 else 1
            for (sa in 0 until sub) for (se in 0 until sub) {
            val b0 = a0 + st * sa / sub; val b1 = a0 + st * (sa + 1) / sub; val f0 = e0 + (e1 - e0) * se / sub; val f1 = e0 + (e1 - e0) * (se + 1) / sub
            val q = listOf(pt(b0, f0), pt(b1, f0), pt(b1, f1), pt(b0, f1))
            if (q.any { it == null }) continue
            val col = when (cls) { 2 -> Color.argb(170, 239, 68, 68); 1 -> Color.argb(170, 37, 99, 235); else -> Color.argb(60, 230, 255, 0) }
            fun nb(de: Int, da: Int): Int { val e = ei + de; if (e < 0 || e >= CabinMap.EL) return -2; return grid[e][(ai + da + CabinMap.AZ) % CabinMap.AZ] }
            // kraštai: apačia, dešinė, viršus, kairė
            val edges = booleanArrayOf(se == 0 && nb(-1, 0) != cls, sa == sub - 1 && nb(0, 1) != cls, se == sub - 1 && nb(1, 0) != cls, sa == 0 && nb(0, -1) != cls)
            faces.add(Face(q.map { it!! }, q.sumOf { it!![2] } / 4, col, edges))
            }
        }
        // permatoma kabinos dėžė aplink stebėtoją
        val box = if (room) Array(8) { k -> proj(if (k and 1 != 0) roomW / 2 - roomDx else -roomW / 2 - roomDx,
                if (k and 2 != 0) roomL / 2 - roomDy else -roomL / 2 - roomDy, if (k and 4 != 0) roomH - roomZ else -roomZ) }
            else Array(8) { k -> proj(if (k and 1 != 0) 3.0 else -3.0, if (k and 2 != 0) 3.0 else -3.0, if (k and 4 != 0) 3.5 else 0.0) }
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = 0x88E6FF00.toInt()
        for ((i, j) in listOf(0 to 1, 1 to 3, 3 to 2, 2 to 0, 4 to 5, 5 to 7, 7 to 6, 6 to 4, 0 to 4, 1 to 5, 2 to 6, 3 to 7)) {
            val a = box[i]; val b = box[j]; if (a != null && b != null) c.drawLine(a[0].toFloat(), a[1].toFloat(), b[0].toFloat(), b[1].toFloat(), p)
        }
        // geltoni (švarūs) taškai, tada kubeliai nuo tolimiausių
        for (fc in faces.sortedByDescending { it.depth }) {
            val path = android.graphics.Path(); path.moveTo(fc.pts[0][0].toFloat(), fc.pts[0][1].toFloat())
            for (k in 1 until fc.pts.size) path.lineTo(fc.pts[k][0].toFloat(), fc.pts[k][1].toFloat()); path.close()
            p.style = Paint.Style.FILL; p.color = fc.col; c.drawPath(path, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f; p.color = 0xDDFFFFFF.toInt()
            for (k in 0..3) if (fc.edges[k]) { val u = fc.pts[k]; val v = fc.pts[(k + 1) % 4]; c.drawLine(u[0].toFloat(), u[1].toFloat(), v[0].toFloat(), v[1].toFloat(), p) }
        }
        // radaro atspindžių taškai (tikru atstumu) – raudoni taškai
        if (h != null) {
            p.style = Paint.Style.FILL; p.color = 0xCCFF6B6B.toInt()
            for (q in Radar.points().takeLast(800)) {
                val rel = Math.toRadians(q.az - h); val e = Math.toRadians(q.el); val d = q.d.coerceAtMost(sceneR * 3)
                proj(d * kotlin.math.cos(e) * sin(rel), d * kotlin.math.cos(e) * cos(rel), eyeZ + d * sin(e))?.let { c.drawCircle(it[0].toFloat(), it[1].toFloat(), 2.5f, p) }
            }
        }
        // stebėtojas ir planšetės kryptis
        p.style = Paint.Style.FILL; p.color = Color.WHITE
        proj(0.0, 0.0, eyeZ)?.let { c.drawCircle(it[0].toFloat(), it[1].toFloat(), 6f, p) }
        val a = proj(0.0, 0.0, gridH + 0.02); val b = proj(0.0, sceneR * 0.4, gridH + 0.02)
        if (a != null && b != null) { p.strokeWidth = 4f; p.style = Paint.Style.STROKE; p.color = 0xFF38BDF8.toInt(); c.drawLine(a[0].toFloat(), a[1].toFloat(), b[0].toFloat(), b[1].toFloat(), p) }
        p.style = Paint.Style.FILL; p.color = Color.WHITE; p.textSize = minOf(w, hgt) * 0.045f; p.textAlign = Paint.Align.CENTER
        c.drawText(if (room) "3D patalpa %.1f×%.1f×%.1f m · vilkite – sukasi; mėlyna – kliūtis, raudona – atspindžiai".format(Locale.US, roomW, roomL, roomH)
            else "3D kupolas 10 m · vilkite – sukasi; mėlyna – kliūtis, raudona – atspindžiai, geltona – švaru", w / 2, hgt * 0.06f, p)
        if (h == null) c.drawText("(planšetės kryptis nežinoma – rodomas tik kabinos žemėlapis)", w / 2, hgt * 0.97f, p)
    }

    private fun drawRadar(c: Canvas, cx: Float, cy: Float, r: Float) {
        val pts = Radar.points()
        for (q in pts.takeLast(3000)) {
            val rr = (q.d / 60.0).coerceAtMost(1.0) * r
            val a = Math.toRadians(q.az)
            p.color = when { q.el < 30 -> 0x99F97316.toInt(); q.el < 60 -> 0x99FACC15.toInt(); else -> 0x99A3E635.toInt() }
            c.drawCircle(cx + (rr * sin(a)).toFloat(), cy - (rr * cos(a)).toFloat(), r * 0.02f, p)
        }
        p.color = 0x88FFFFFF.toInt(); p.textSize = r * 0.08f; p.textAlign = Paint.Align.LEFT
        for (k in 1..3) c.drawText("${k * 20} m", cx + 4, cy - r * k / 3f + r * 0.09f, p)
        drawSignalHeading(c, cx, cy, r)
    }

    /**
     * Krypties iš signalų indikatorius (radaro vaizde, viršus – šiaurė): sutapimo kreivė per 360° (kuo toliau nuo centro –
     * tuo geriau kabinos žemėlapis sutampa su signalais, jei prietaisas atsuktas ta kryptimi), įverčių pėdsakas
     * (2 min., ryškėja – nauji) ir rodyklė: žalia – patikima, oranžinė – vidutinė, pilka – nepatikima. Mėlyna – vaizdo kryptis.
     */
    private fun drawSignalHeading(c: Canvas, cx: Float, cy: Float, r: Float) {
        val e = SignalHeading.last
        val sc = e?.scores
        if (sc != null && sc.size == 180) {
            val path = android.graphics.Path(); var first = true
            for (k in 0..180) {
                val v = sc[k % 180]; val rr = r * (0.15 + 0.8 * ((v.coerceIn(-1.0, 1.0) + 1) / 2)).toFloat()
                val a = Math.toRadians(k * 2.0)
                val x = cx + (rr * sin(a)).toFloat(); val y = cy - (rr * cos(a)).toFloat()
                if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
            }
            p.style = Paint.Style.FILL; p.color = 0x3322D3EE; c.drawPath(path, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 2.5f; p.color = 0xCC22D3EE.toInt(); c.drawPath(path, p)
        }
        // pėdsakas: paskutinių įverčių taškai ant išorinio žiedo
        val now = System.currentTimeMillis()
        p.style = Paint.Style.FILL
        for (q in SignalHeading.recent()) {
            val age = ((now - q.ms) / 120_000.0).coerceIn(0.0, 1.0)
            val a = Math.toRadians(q.deg); val rr = r * 0.97f
            p.color = (((1 - age) * 200 + 30).toInt() shl 24) or (if (q.corr >= 0.6) 0x22C55E else 0xF59E0B)
            c.drawCircle(cx + (rr * sin(a)).toFloat(), cy - (rr * cos(a)).toFloat(), r * 0.025f, p)
        }
        if (e != null) {
            val col = when { e.corr >= 0.6 && e.margin >= 0.15 -> 0xFF22C55E.toInt(); e.corr >= 0.4 -> 0xFFF59E0B.toInt(); else -> 0xFF9CA3AF.toInt() }
            val a = Math.toRadians(e.deg)
            p.color = col; p.strokeWidth = 6f; p.style = Paint.Style.STROKE
            c.drawLine(cx, cy, cx + (r * 0.9f * sin(a)).toFloat(), cy - (r * 0.9f * cos(a)).toFloat(), p)
            p.style = Paint.Style.FILL; p.textSize = r * 0.09f; p.textAlign = Paint.Align.CENTER
            c.drawText("signalai %.0f° · r %.2f".format(Locale.US, e.deg, e.corr), cx, cy + r + r * 0.12f, p)
        } else {
            p.style = Paint.Style.FILL; p.color = 0xAAFFFFFF.toInt(); p.textSize = r * 0.08f; p.textAlign = Paint.Align.CENTER
            c.drawText("kryptis iš signalų: mokomasi…", cx, cy + r + r * 0.12f, p)
        }
    }
}
