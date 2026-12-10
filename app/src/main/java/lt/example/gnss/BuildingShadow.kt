package lt.example.gnss

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

/**
 * Pastatų šešėlis (3D žemėlapio pagalba): pagal OSM pastatų kontūrus ir numatytą aukštį apskaičiuojama, kurių palydovų tiesioginį
 * signalą nuo dabartinės (išlygintos) vietos užstoja pastatas – tokie palydovai girdimi tik per atspindį, jų atstumai per ilgi
 * (pastato kampo įrašas 2026-12-06: +24…+61 m), todėl jie nustumia vietą nuo pastato. Užstotų svoris mažinamas.
 * Saugikliai: jei vieta pastato viduje arba užstota per daug palydovų – netaikoma (geometrija svarbiau).
 */
object BuildingShadow {
    @Volatile var enabled = System.getProperty("shadow") == "true"
    /** Numatytas pastato aukštis m (OSM aukščių dažnai nėra; 5 aukštų namas ≈ 15 m). */
    val H = System.getProperty("shadow.h")?.toDoubleOrNull() ?: 15.0
    /** Užstoto palydovo svorio daugiklis. */
    val W = System.getProperty("shadow.w")?.toDoubleOrNull() ?: 0.0      // kampo įrašas: ×0,05 – 2,2 m, nenaudojami (0) – 1,9 m
    /** Kiek metrų siena turi būti toliau už stebėtoją, kad būtų laikoma kliūtimi (vietos paklaidos atsarga). */
    private const val MIN_D = 0.5
    private const val R = 150.0
    private const val M = 111_320.0

    private var polys: List<DoubleArray> = emptyList()      // x0, y0, x1, y1, … metrais nuo (cLat, cLon)
    private var cLat = Double.NaN; private var cLon = Double.NaN; private var cacheMs = 0L
    private var ox = 0.0; private var oy = 0.0; private var ant = 1.2
    @Volatile var inside = false; private set
    @Volatile var ready = false; private set
    @Volatile var lastBlocked = 0; private set
    @Volatile var lastTotal = 0; private set

    /** Kartą per epochą: stebėtojo vieta (išlyginta) ir antenos aukštis virš žemės. */
    @Synchronized fun prepare(lat: Double, lon: Double, antAgl: Double) {
        ready = false; if (!enabled) return
        val now = System.currentTimeMillis()
        if (cLat.isNaN() || now - cacheMs > 60_000L || hypot((lat - cLat) * M, (lon - cLon) * M * cos(Math.toRadians(lat))) > 30.0) {
            cLat = lat; cLon = lon; cacheMs = now                    // kas minutę iš naujo – gal pastatai ką tik atsisiųsti
            val k = M * cos(Math.toRadians(lat))
            polys = OsmBuildings.near(lat, lon, R).map { p -> DoubleArray(p.size) { i -> if (i % 2 == 0) (p[i + 1] - cLon) * k else (p[i - 1] - cLat) * M } }
        }
        if (polys.isEmpty()) return
        ox = (lon - cLon) * M * cos(Math.toRadians(cLat)); oy = (lat - cLat) * M; ant = antAgl
        inside = polys.any { within(it, ox, oy) }
        ready = !inside
    }

    private fun within(p: DoubleArray, x: Double, y: Double): Boolean {
        var c = false; val n = p.size / 2; var j = n - 1
        for (i in 0 until n) {
            val xi = p[2 * i]; val yi = p[2 * i + 1]; val xj = p[2 * j]; val yj = p[2 * j + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c
            j = i
        }
        return c
    }

    /** Ar palydovo (azimutas, aukštis °) tiesioginį spindulį užstoja pastatas. */
    @Synchronized fun blocked(azDeg: Double, elDeg: Double): Boolean {
        if (!ready || elDeg >= 85.0) return false
        val dx = sin(Math.toRadians(azDeg)); val dy = cos(Math.toRadians(azDeg)); val te = tan(Math.toRadians(elDeg))
        for (p in polys) {
            val n = p.size / 2
            for (i in 0 until n) {
                val x1 = p[2 * i] - ox; val y1 = p[2 * i + 1] - oy
                val j = (i + 1) % n; val ex = p[2 * j] - ox - x1; val ey = p[2 * j + 1] - oy - y1
                val den = dx * ey - dy * ex; if (kotlin.math.abs(den) < 1e-9) continue
                val t = (x1 * ey - y1 * ex) / den; val u = (x1 * dy - y1 * dx) / den
                if (t > MIN_D && t < R && u in 0.0..1.0 && ant + t * te < H) return true
            }
        }
        return false
    }

    fun note(blockedN: Int, total: Int) { lastBlocked = blockedN; lastTotal = total }
    fun text(): String = if (!enabled) "išjungtas" else if (inside) "netaikomas – vieta pastato kontūro viduje" else if (!ready) "nėra pastatų duomenų šalia"
        // saugiklis (LiveRtk.shadowed): užstota daugiau nei pusė – netaikoma (anksčiau ataskaita vis tiek rašė „nenaudojami“)
        else if (lastBlocked > lastTotal / 2) "NETAIKOMAS – užstotų palydovų $lastBlocked iš $lastTotal (daugiau nei pusė; visi naudojami, pastatų aukštis spėjamas $H m)"
        else "užstotų palydovų $lastBlocked iš $lastTotal (" + (if (W == 0.0) "nenaudojami" else "svoris ×$W") + ", pastato aukštis $H m)"
}
