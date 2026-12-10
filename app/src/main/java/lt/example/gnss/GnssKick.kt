package lt.example.gnss

import android.os.Handler
import android.os.Looper

/**
 * Lusto „perkrovimas“ be sisteminių teisių: Vault trumpam (RESTART_MS) atsisako GPS vietos užklausų (lango ir fono įrašymo), lustas
 * išsijungia, tada užklausos atnaujinamos ir lustas iš naujo skaičiuoja vietą. „delete_aiding_data“ Android 14+ programoms ignoruoja
 * (2026-12-10: „sendExtraCommand from uid … ignored“); rankinis vietos nustatymo išjungimas / įjungimas lustą „pažadino“ kaskart.
 * Veikia tik kai GPS nenaudoja kita programa.
 */
object GnssKick {
    const val RESTART_MS = 6_000L
    private class Reg(val stop: () -> Unit, val start: () -> Unit)
    private val regs = LinkedHashMap<String, Reg>()
    private val main = Handler(Looper.getMainLooper())
    @Volatile var restarting = false; private set
    @Volatile var lastMs = 0L; private set

    @Synchronized fun register(key: String, stop: () -> Unit, start: () -> Unit) { regs[key] = Reg(stop, start) }
    @Synchronized fun unregister(key: String) { regs.remove(key) }

    /** Atsisakoma GPS užklausų ir po RESTART_MS jos atnaujinamos (pagrindinėje gijoje). */
    fun kick(now: Long): Boolean {
        if (restarting) return false
        val list = synchronized(this) { regs.values.toList() }
        if (list.isEmpty()) return false
        restarting = true; lastMs = now
        main.post {
            for (r in list) try { r.stop() } catch (_: Exception) {}
            main.postDelayed({
                val cur = synchronized(this) { regs.values.toList() }
                for (r in cur) try { r.start() } catch (_: Exception) {}
                restarting = false
            }, RESTART_MS)
        }
        return true
    }
}
