package lt.example.gnss

import android.os.SystemClock

/**
 * Kadrų dažnio ribojimas (2026-12-09: telefone 3D vaizdas piešė 120 kadr./s be pertraukos – GL gija 87 % branduolio,
 * GPU 49 %, ekrano kompozicija ~30 %, srovė 1,2–1,6 A, baterija iki 41 °C). Judant (lietimas, prietaiso sukimas,
 * skrydis, laiko eiga) – ACTIVE_FPS, ramybėje (po IDLE_AFTER_MS) – IDLE_FPS. Lėtinama miegant GL gijoje (CPU ir GPU ilsisi).
 */
object FramePace {
    const val ACTIVE_FPS = 60.0
    const val IDLE_FPS = 20.0
    const val IDLE_AFTER_MS = 3_000L
    @Volatile private var lastActiveMs = 0L

    /** Vaizdas juda (lietimas, prietaiso pasukimas) – kelias sekundes piešiama pilnu dažniu. */
    fun poke() { lastActiveMs = SystemClock.uptimeMillis() }

    fun active() = SystemClock.uptimeMillis() - lastActiveMs < IDLE_AFTER_MS

    /** Vienai GL gijai (kiekvienam vaizdui savas). */
    class Limiter(private val fixedFps: Double = 0.0) {
        private var lastNs = 0L
        /** Kviečiama kadro pradžioje; animating – vaizdas pats juda (skrydis, laiko eiga). */
        fun pace(animating: Boolean = false) {
            val fps = if (fixedFps > 0.0) fixedFps else if (animating || active()) ACTIVE_FPS else IDLE_FPS
            val target = (1e9 / fps).toLong()
            val wait = lastNs + target - System.nanoTime()
            if (lastNs != 0L && wait in 1_000_000L..200_000_000L) try { Thread.sleep(wait / 1_000_000L, (wait % 1_000_000L).toInt()) } catch (_: InterruptedException) {}
            lastNs = System.nanoTime()
        }
    }
}
