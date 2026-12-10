package lt.example.gnss

import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lusto padėtis Vault skaičiavime (2026-12-09): lusto vieta jau turi jo vidinį atspindžių mažinimą ir filtrą (kabinoje
 * ji 3,5–7 m nuo krano ašies, Vault žymeklis 12–14 m), todėl ji įtraukiama į programos padėtį kaip papildomas matavimas –
 * dvi eilutės (rytai, šiaurė) su σ, kaip „žinoma vieta“ (KnownPos; ji, jei įvesta, turi pirmenybę).
 * Šaltiniai: NMEA GGA (+GST, jei lustas siunčia) – tiesiai iš lusto, ir kai Vault perduoda savo vietą kitoms programoms
 * (tada Android GPS vieta – pačios Vault); Android GPS vieta – kai ji ne bandomoji. Prop „chip.fuse“, „chip.sig“, „chip.k“ – pakartojimui.
 */
object ChipFix {
    @Volatile var enabled = (System.getProperty("chip.fuse") ?: "true") == "true"
    /** Mažiausia σ (m) ir daugiklis lusto skelbiamam tikslumui (lustas kabinoje savo tikslumą skelbia per optimistiškai, ~1,5 m). */
    val SIG_MIN = System.getProperty("chip.sig")?.toDoubleOrNull() ?: 4.0
    val K = System.getProperty("chip.k")?.toDoubleOrNull() ?: 2.0
    private const val MAX_AGE_MS = 2_500L

    @Volatile private var lat = Double.NaN; @Volatile private var lon = Double.NaN; @Volatile private var h = Double.NaN
    @Volatile private var acc = Double.NaN; @Volatile private var ms = 0L
    @Volatile private var gstAcc = Double.NaN; @Volatile private var gstMs = 0L
    /** Kiek epochų lusto padėtis įtraukta (ataskaitai) ir paskutinė σ. */
    @Volatile var used = 0L; private set
    @Volatile var lastSigma = Double.NaN; private set
    @Volatile var source = ""; private set

    /** t – laikas ms (programoje – dabar, pakartojime – įrašo laikas); hEll – elipsoidinis aukštis arba NaN. */
    fun set(t: Long, la: Double, lo: Double, hEll: Double, a: Double, src: String) {
        // ar lustas pajudino savo vietą (> 2 cm) – stovint jis „užšąla“ ir nereaguoja net sukantis kranui
        // pradžia po pertraukos (> 30 s): pirmas ~2 min. lustas dar „įsibėgėja“ (12-09 17:43: 76 → 14 m nuo ašies, skelbė ±1,4 m)
        if (ms == 0L || t - ms > 30_000L || t < ms) startMs = t
        if (!lat.isNaN()) {
            val dn = (la - lat) * 111_320.0; val de = (lo - lon) * 111_320.0 * cos(Math.toRadians(la))
            val d2 = dn * dn + de * de
            if (d2 > 0.02 * 0.02) movedMs = t
            // staigus lusto šuolis (užšalęs lustas „atsibunda“) – programos žymeklio vidurkis perstatomas (žr. jumpPending)
            if (d2 > JUMP_M * JUMP_M && t - ms <= 3_000L && t - kickMs > KICK_SETTLE_MS) jumpMs = t   // po žadinimo šuolis laukiamas
        }
        lat = la; lon = lo; h = hEll; acc = a; ms = t; source = src
    }

    // ---- „miegantis“ lustas: po judesio (kranas sukasi, planšetė nešama / padedama) lusto vieta pasenusi, kol jis pats nepajuda ----
    /** Kada lustas paskutinį kartą pajudino savo vietą; kada prietaisas paskutinį kartą judėjo (giroskopas ar judesio jutiklis). */
    @Volatile private var movedMs = 0L
    @Volatile private var motionMs = 0L
    private var yawPrev = Double.NaN; private var yawPrevMs = 0L
    /** Ramybė po judesio (ms), kol lusto vieta vėl laikoma tinkama, ir ilgiausias laukimas, kol lustas „atsibus“ (ms). */
    val CALM_MS = System.getProperty("chip.calm")?.toLongOrNull() ?: 3_000L
    val WAKE_MS = System.getProperty("chip.wake")?.toLongOrNull() ?: 20_000L
    /** Giroskopo sukimosi riba, °/s (kranas sukasi ~2–10 °/s). */
    private const val YAW_RATE = 1.5
    /**
     * Ar krano sukimasis (giroskopas) laikomas judesiu. Numatyta – ne: replay 2026-12-09 (D2, rytas, 15:03) – lusto vietą sukantis atmetus
     * |atstumas nuo ašies − 3,5 m| p90 1,2 / 2,2 / 2,4 → 2,1 / 2,9 / 7,7 m, stovint Vault šokinėja 0,3 → 1,3 m per 10 s:
     * kabinos posūkis perstumia planšetę tik keliais m, o be lusto Vault triukšmas didesnis. Prop „chip.yaw“ – bandymui.
     */
    private val USE_YAW = System.getProperty("chip.yaw") == "true"
    @Volatile var skipped = 0L; private set

    // ---- pradžia ir šuoliai ----
    @Volatile private var startMs = 0L
    @Volatile private var jumpMs = 0L
    @Volatile private var jumpSeen = 0L
    @Volatile private var lastUsedMs = 0L
    /** Kiek ms po GNSS pradžios lusto vieta nenaudojama; koks lusto šuolis (m) perstato žymeklio vidurkį. */
    val WARM_MS = System.getProperty("chip.warm")?.toLongOrNull() ?: 120_000L
    val JUMP_M = System.getProperty("chip.jump")?.toDoubleOrNull() ?: 8.0
    @Volatile var warmSkipped = 0L; private set
    /** σ (m) pirmas WARM_MS po paleidimo. */
    val WARM_SIG = System.getProperty("chip.warmsig")?.toDoubleOrNull() ?: 10.0
    @Volatile private var wasWarm = false
    @Volatile var jumps = 0L; private set

    /** Ar ką tik (šioje epochoje naudotas) lustas pašoko – tada programos žymeklio stovėjimo vidurkis perstatomas, kad nevėluotų minutėmis. */
    fun jumpPending(now: Long): Boolean {
        if (jumpMs == 0L || jumpMs == jumpSeen || now - lastUsedMs > 2_000L) return false
        jumpSeen = jumpMs; jumps++
        return true
    }

    /** Judesio požymiai kiekvienai epochai: moving – judesio jutiklis / žingsniai; yaw – planšetės pasisukimas iš giroskopo (°). */
    fun noteMotion(now: Long, moving: Boolean, yaw: Double?) {
        if (moving) motionMs = now
        if (yaw != null && USE_YAW) {
            if (!yawPrev.isNaN() && now > yawPrevMs && now - yawPrevMs <= 3_000L) {
                val d = abs(((yaw - yawPrev + 540.0) % 360.0) - 180.0)
                if (d / ((now - yawPrevMs) / 1000.0) > YAW_RATE) motionMs = now
            }
            yawPrev = yaw; yawPrevMs = now
        }
    }

    /**
     * Lusto vieta pasenusi: prietaisas judėjo (nešamas / padedamas), o lustas jau CALM_MS nepajudino savo vietos – kol jis pajudės
     * (ne ilgiau kaip WAKE_MS nuo judesio). Jei lustas judant pats juda – jo vieta naudojama ir toliau.
     */
    fun stale(now: Long): Boolean = motionMs > 0L && now - motionMs < WAKE_MS && movedMs < motionMs && now - movedMs > CALM_MS

    // ---- sustingusio lusto „žadinimas“: stovint planšetės lustas laiko vieną vietą minutėmis (12-10 13:34–13:40 – 10 m nuo tikrosios).
    // Atmesti jos negalima (replay: dažniausiai ji gera, Vault be jos kabinoje klysta 4–6 m), bet galima priversti lustą ją perskaičiuoti:
    // 12-10 bandymas (vietos nustatymas išjungtas / įjungtas, kranas nesisuko) – lustas kaskart „atsibudo“ ir per ~30 s sustojo naujoje
    // vietoje (r 2,7–3,3 m nuo ašies, tarpusavyje ~2 m). Čia – ištrinama tik lusto padėtis (efemeridės lieka), kai vieta nekito ≥ KICK_FROZEN_MS.
    @Volatile var kickOn = (System.getProperty("chip.kick") ?: "true") == "true"
    val KICK_FROZEN_MS = System.getProperty("chip.kickfrozen")?.toLongOrNull() ?: 90_000L
    private const val KICK_EVERY_MS = 120_000L
    private const val KICK_SETTLE_MS = 30_000L
    @Volatile private var kickMs = 0L
    @Volatile var kicks = 0L; private set
    @Volatile var kickSettled = 0L; private set
    /** Ar laikas „pažadinti“ lustą (iškviečia paslauga, turinti LocationManager). */
    fun kickDue(now: Long): Boolean = enabled && kickOn && movedMs > 0L && now - movedMs >= KICK_FROZEN_MS && now - kickMs >= KICK_EVERY_MS
    fun kick(m: android.location.LocationManager, now: Long): Boolean {
        kickMs = now
        val ok = try {
            m.sendExtraCommand(android.location.LocationManager.GPS_PROVIDER, "delete_aiding_data", android.os.Bundle().apply { putBoolean("position", true) })
        } catch (_: Exception) { false }
        if (ok) kicks++
        return ok
    }

    /** Android GPS vieta (ne bandomoji). */
    fun onLocation(loc: android.location.Location) {
        @Suppress("DEPRECATION") if (loc.isFromMockProvider) return
        set(System.currentTimeMillis(), loc.latitude, loc.longitude, if (loc.hasAltitude()) loc.altitude else Double.NaN,
            if (loc.hasAccuracy()) loc.accuracy.toDouble() else Double.NaN, "Android GPS")
    }

    /** NMEA: GGA (vieta, aukštis) ir GST (platumos / ilgumos σ). */
    val nmea = android.location.OnNmeaMessageListener { msg, _ -> try { onNmea(msg, System.currentTimeMillis()) } catch (_: Exception) {} }

    fun onNmea(msg: String, t: Long) {
        val s = msg.trim().substringBefore('*')
        if (s.length < 7 || s[0] != '$') return
        val f = s.split(',')
        when (f[0].takeLast(3)) {
            "GGA" -> {
                if (f.size < 12) return
                val q = f[6].toIntOrNull() ?: return
                if (q == 0) return
                val la = deg(f[2], 2) ?: return; val lo = deg(f[4], 3) ?: return
                val laS = if (f[3] == "S") -la else la; val loS = if (f[5] == "W") -lo else lo
                val alt = f[9].toDoubleOrNull(); val sep = f[11].toDoubleOrNull()
                val hEll = if (alt != null && sep != null) alt + sep else Double.NaN
                val a = if (t - gstMs < 2_000L) gstAcc else (f[8].toDoubleOrNull()?.let { it * 3.0 } ?: Double.NaN)   // be GST – HDOP × 3 m
                set(t, laS, loS, hEll, a, "NMEA")
            }
            "GST" -> {
                if (f.size < 8) return
                val sLa = f[6].toDoubleOrNull() ?: return; val sLo = f[7].toDoubleOrNull() ?: return
                gstAcc = kotlin.math.sqrt(sLa * sLa + sLo * sLo); gstMs = t
            }
        }
    }

    private fun deg(v: String, dd: Int): Double? {
        if (v.length < dd + 2) return null
        val d = v.substring(0, dd).toDoubleOrNull() ?: return null; val m = v.substring(dd).toDoubleOrNull() ?: return null
        return d + m / 60.0
    }

    /** Lusto padėtis kaip apribojimas (rytai, šiaurė) – jei žinoma vieta neįvesta ir lusto vieta šviežia; now – ms. */
    /** etrs – programos padėtis šią epochą skaičiuojama ETRS89 (DGNSS su NTRIP bazės koordinatėmis): lusto vieta (WGS84 / ITRF) perskaičiuojama. */
    fun sppConstraint(base: Sp3V5.HCon?, now: Long, hFallback: Double, etrs: Boolean = false): Sp3V5.HCon? {
        if (!enabled || lat.isNaN() || now - ms > MAX_AGE_MS || now < ms - 1_000L) return base
        if (base?.pos != null) return base
        if (stale(now)) { skipped++; return base }
        // pirmos 2 min. po paleidimo – lusto vieta naudojama silpnai (σ ≥ 10 m): ji gali klysti (12-09 17:43: 14 m, skelbė ±1,4 m), bet ir
        // be jos Vault paleidus klysta (17:58: iki 40 m); pasibaigus – žymeklio vidurkis perstatomas (kaip po šuolio), kad nevėluotų minutėmis
        // po žadinimo ~30 s lustas dar ieško vietos – naudojama silpnai
        // (žymeklio vidurkis po žadinimo neperstatomas – stovint jis ir turi kaupti vis naujas nepriklausomas lusto vietas)
        val warm = now - startMs < WARM_MS
        val settling = kickMs > 0L && now - kickMs < KICK_SETTLE_MS
        if (settling) kickSettled++
        if (warm) warmSkipped++
        else if (wasWarm) jumpMs = now
        wasWarm = warm
        lastUsedMs = now
        val hh = if (h.isNaN()) hFallback else h
        val ll = if (etrs && Etrs.enabled) Etrs.llh(Etrs.yearOf(ms), lat, lon, hh) else doubleArrayOf(lat, lon, hh)
        val la = Math.toRadians(ll[0]); val lo = Math.toRadians(ll[1])
        val p = PositionSolver.llhToEcef(la, lo, ll[2])
        val c = base ?: Sp3V5.HCon(Double.NaN, 0.0, p)
        c.pos = p
        c.east = doubleArrayOf(-sin(lo), cos(lo), 0.0)
        c.north = doubleArrayOf(-sin(la) * cos(lo), -sin(la) * sin(lo), cos(la))
        c.pSigma = maxOf(SIG_MIN, if (acc.isNaN()) SIG_MIN else K * acc, if (warm || settling) WARM_SIG else 0.0)
        lastSigma = c.pSigma; used++
        return c
    }

    fun text(): String = "Lusto padėtis Vault skaičiavime: " + (if (!enabled) "išjungta" else
        "įjungta (σ ≥ %.0f m, %.0f × lusto tikslumas); įtraukta epochų %d, praleista po judesio (lustas „miega“) %d, pirmas %d s po paleidimo (silpnai, σ ≥ 10 m) %d, šuolių (žymeklis perstatytas) %d, žadinta (vieta sustingusi ≥ %d s) %d k.%s; šaltinis %s".format(Locale.US, SIG_MIN, K, used, skipped, WARM_MS / 1000, warmSkipped, jumps, KICK_FROZEN_MS / 1000, kicks,
            if (lastSigma.isNaN()) "" else ", paskutinė σ %.1f m".format(Locale.US, lastSigma), source.ifEmpty { "—" }))
}
