package lt.example.gnss

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest

/**
 * „Internetas per SIM“: visas programos srautas (NTRIP, SP3 / BRDC, plytelės ir kt.) – per planšetės mobilųjį tinklą,
 * net kai prijungtas Wi-Fi (pvz. telefono prieigos taškas tik ADB ryšiui). Android pagal nutylėjimą renkasi Wi-Fi.
 * Mobiliojo tinklo nėra arba jis dingo – procesas atrišamas ir naudojamas įprastas (numatytasis) tinklas.
 * Veikla ir paslauga – viename procese, todėl vienas susiejimas galioja abiem.
 */
object CellNet {
    private const val PREFS = "ntrip"
    private const val KEY = "sim_net"

    @Volatile var status: String = "neįjungta"
        private set
    @Volatile var bound: Network? = null
        private set
    private var cb: ConnectivityManager.NetworkCallback? = null

    fun enabled(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true)

    fun setEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
        apply(ctx)
    }

    /** Pagal nustatymą: prašo mobiliojo tinklo ir susieja procesą arba viską atšaukia. Kviesti galima kelis kartus. */
    @Synchronized fun apply(ctx: Context) {
        val app = ctx.applicationContext
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return
        if (!enabled(ctx)) { release(cm); status = "išjungta (numatytasis tinklas)"; return }
        if (cb != null) return
        val req = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val c = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (cm.bindProcessToNetwork(network)) { bound = network; status = "SIM (mobilusis tinklas)" }
                else status = "nepavyko susieti su SIM – numatytasis tinklas"
                try { GapLog.event(app, "INTERNETAS $status") } catch (_: Exception) {}
            }
            override fun onLost(network: Network) {
                if (bound == network) { cm.bindProcessToNetwork(null); bound = null }
                status = "SIM ryšys dingo – numatytasis tinklas"
                try { GapLog.event(app, "INTERNETAS $status") } catch (_: Exception) {}
            }
            override fun onUnavailable() { status = "SIM tinklo nėra – numatytasis tinklas" }
        }
        try {
            status = "laukiama SIM tinklo"                     // prieš užklausą: onAvailable gali ateiti iškart
            cb = c
            cm.requestNetwork(req, c)
        } catch (e: Exception) {
            cb = null
            status = "SIM užklausa nepavyko: ${e.javaClass.simpleName}"
        }
    }

    private fun release(cm: ConnectivityManager) {
        cb?.let { try { cm.unregisterNetworkCallback(it) } catch (_: Exception) {} }
        cb = null
        if (bound != null) { cm.bindProcessToNetwork(null); bound = null }
    }

    fun text(): String = "Internetas: $status"
}
