package lt.example.gnss

import java.util.Locale

/**
 * 3D vaizdo sluoksnių kaina: kiek procesoriaus laiko (ms per kadrą, GL gijoje) užima kiekvienas sluoksnis – kad būtų aišku,
 * ką supaprastinti, kai telefonas kaista (2026-12-09: GL gija ~90 % branduolio). Matuojama GL komandų paruošimas (ne GPU laikas).
 * Vidurkis per ~2 s; ataskaitoje – eilutė „3D sluoksnių kaina“.
 */
class FrameProf {
    private var last = 0L
    private var frameStart = 0L
    private var sub = 0L
    private val acc = LinkedHashMap<String, Long>()
    private var frames = 0
    private var windowStart = 0L

    fun start() { val n = System.nanoTime(); frameStart = n; last = n; sub = 0L }

    /** Laikas nuo ankstesnės žymos (be jau atskirai suskaičiuotų dalių) – sluoksniui name. */
    fun mark(name: String) {
        val n = System.nanoTime()
        acc[name] = (acc[name] ?: 0L) + (n - last - sub)
        last = n; sub = 0L
    }

    /** Atskirai pamatuota dalis (pvz. visų palydovų spinduliai) – pridedama ir atimama iš artimiausios žymos. */
    fun add(name: String, ns: Long) { acc[name] = (acc[name] ?: 0L) + ns; sub += ns }

    fun end() {
        mark("kita")
        acc["• viso kadras"] = (acc["• viso kadras"] ?: 0L) + (System.nanoTime() - frameStart)
        frames++
        val n = System.nanoTime()
        if (windowStart == 0L) windowStart = n
        if (n - windowStart > 2_000_000_000L && frames > 0) {
            val sec = (n - windowStart) / 1e9
            val items = acc.entries.sortedByDescending { it.value }
            text = "3D sluoksnių kaina (ms per kadrą, CPU, %.0f kadr./s): ".format(Locale.US, frames / sec) +
                items.joinToString("; ") { "%s %.2f".format(Locale.US, it.key, it.value / 1e6 / frames) }
            acc.clear(); frames = 0; windowStart = n
        }
    }

    companion object {
        @Volatile var text = "3D sluoksnių kaina: dar nematuota (3D vaizdas nepiešiamas)"
    }
}
