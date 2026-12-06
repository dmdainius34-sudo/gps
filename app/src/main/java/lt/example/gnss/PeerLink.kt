package lt.example.gnss

import android.content.Context
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Dviejų prietaisų suliejimas (bandymas): vienas prietaisas (pvz. telefonas – stipresni signalai, L1+L5) kas sekundę transliuoja savo
 * Vault vietą vietiniame tinkle (UDP), kitas (planšetė) ją priima, įrašo į peer_log.csv ir, jei pažymėta, rodo žymeklį pagal ją.
 * Abu prietaisai turi būti tame pačiame Wi-Fi tinkle arba planšetė prisijungusi prie telefono viešosios interneto prieigos taško.
 */
object PeerLink {
    private const val PORT = 47610
    private const val TAG = "VAULT1"
    @Volatile var send = false
    @Volatile var recv = false
    /** Žymeklį rodyti pagal kito prietaiso vietą (kai ji šviežia). */
    @Volatile var use = false
    private val id = (Math.random() * 1e9).toLong()
    private val exec = Executors.newSingleThreadExecutor()
    private var out: DatagramSocket? = null
    @Volatile private var rxThread: Thread? = null
    private var mLock: android.net.wifi.WifiManager.MulticastLock? = null
    private var logW: java.io.BufferedWriter? = null
    /** Atsiliepę priėmėjai (adresas → kada paskutinį kartą atsiliepė). */
    private val rcv = java.util.concurrent.ConcurrentHashMap<InetAddress, Long>()
    private var sweepMs = 0L
    private var app: Context? = null

    class Peer(val rxMs: Long, val ms: Long, val lat: Double, val lon: Double, val h: Double, val hacc: Double, val sats: Int, val name: String)
    @Volatile var peer: Peer? = null; private set
    @Volatile var sent = 0L; private set
    @Volatile var got = 0L; private set
    @Volatile var err = ""; private set

    fun init(ctx: Context) { app = ctx.applicationContext; if (recv || send) startRx() }

    /** Kito prietaiso vieta (lat, lon, tikslumas), jei gauta per paskutines 5 s. */
    fun pos(now: Long = System.currentTimeMillis()): DoubleArray? = peer?.takeIf { now - it.rxMs < 5_000L }?.let { doubleArrayOf(it.lat, it.lon, it.hacc) }

    /** Kas epochą: sava vieta – siunčiama (jei įjungta) ir įrašoma šalia kito prietaiso vietos. */
    fun onOwn(ms: Long, lat: Double, lon: Double, h: Double, hacc: Double, sats: Int) {
        if ((recv || send) && rxThread == null) startRx()
        if (send) exec.execute {
            try {
                val s = out ?: DatagramSocket().also { it.broadcast = true; out = it }
                val b = String.format(Locale.US, "%s,%d,%d,%.8f,%.8f,%.2f,%.2f,%d,%s", TAG, id, ms, lat, lon, h, hacc, sats, android.os.Build.MODEL.replace(',', ' ')).toByteArray()
                val targets = LinkedHashSet<InetAddress>()
                try { for (ni in NetworkInterface.getNetworkInterfaces()) if (ni.isUp && !ni.isLoopback) for (ia in ni.interfaceAddresses) ia.broadcast?.let { targets.add(it) } } catch (_: Exception) {}
                targets.add(InetAddress.getByName("255.255.255.255"))
                // transliacijų maršrutizatorius gali nepraleisti (2026-12-06 namų Wi-Fi: tiesioginis paketas praėjo, transliacija – ne):
                // priėmėjai surandami apklausa (kas 20 s, o kol nė vieno nėra – kas 4 s) ir jiems siunčiama tiesiogiai
                val nowMs = System.currentTimeMillis()
                rcv.entries.removeIf { nowMs - it.value > 90_000L }
                if (nowMs - sweepMs > (if (rcv.isEmpty()) 4_000L else 20_000L)) { sweepMs = nowMs
                    val q = "VAULTQ,$id".toByteArray()
                    try { for (ni in NetworkInterface.getNetworkInterfaces()) if (ni.isUp && !ni.isLoopback) for (ia in ni.interfaceAddresses) {
                        val ad = ia.address as? java.net.Inet4Address ?: continue
                        if (!ad.isSiteLocalAddress) continue                      // tik vietinis tinklas (Wi-Fi, prieigos taškas), ne mobilusis ryšys
                        val o = ad.address
                        for (h in 1..254) { if (h == (o[3].toInt() and 255)) continue
                            try { s.send(DatagramPacket(q, q.size, InetAddress.getByAddress(byteArrayOf(o[0], o[1], o[2], h.toByte())), PORT)) } catch (_: Exception) {} }
                    } } catch (_: Exception) {}
                }
                for (t in targets + rcv.keys) try { s.send(DatagramPacket(b, b.size, t, PORT)); } catch (_: Exception) {}
                sent++; err = ""
            } catch (e: Exception) { err = "siuntimas: ${e.javaClass.simpleName}"; try { out?.close() } catch (_: Exception) {}; out = null }
        }
        if (recv) exec.execute { log(ms, lat, lon, hacc) }
    }

    private fun log(ms: Long, lat: Double, lon: Double, hacc: Double) {
        val p = peer ?: return; val c = app ?: return
        if (ms - p.rxMs > 5_000L) return
        try {
            if (logW == null) { val f = File(c.cacheDir, "peer_log.csv"); if (f.length() > 5_000_000L) f.delete(); val fresh = !f.exists()
                logW = java.io.BufferedWriter(java.io.FileWriter(f, true)).also { if (fresh) it.write("laikas_ms,kito_laikas_ms,kito_platuma,kito_ilguma,kito_hacc,kito_palydovu,kito_modelis,savo_platuma,savo_ilguma,savo_hacc,skirtumas_m\n") } }
            logW?.write(String.format(Locale.US, "%d,%d,%.8f,%.8f,%.2f,%d,%s,%.8f,%.8f,%.2f,%.2f\n", ms, p.ms, p.lat, p.lon, p.hacc, p.sats, p.name, lat, lon, hacc,
                PositionSolver.horizDist(lat, lon, p.lat, p.lon)))
            logW?.flush()
        } catch (_: Exception) {}
    }

    @Synchronized private fun startRx() {
        if (rxThread != null) return
        try { val wm = app?.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
            mLock = wm?.createMulticastLock("vault-peer")?.also { it.setReferenceCounted(false); it.acquire() } } catch (_: Exception) {}
        rxThread = Thread {
            var sock: DatagramSocket? = null
            try {
                sock = DatagramSocket(null).also { it.reuseAddress = true; it.broadcast = true; it.bind(InetSocketAddress(PORT)) }
                val buf = ByteArray(512)
                while (recv || send) {
                    val pk = DatagramPacket(buf, buf.size); sock.soTimeout = 2_000
                    try { sock.receive(pk) } catch (_: java.net.SocketTimeoutException) { continue }
                    val f = String(pk.data, 0, pk.length).split(',')
                    if (f.size >= 2 && f[1].toLongOrNull() == id) continue                       // savas paketas
                    if (f[0] == "VAULTQ") { if (recv) try { val r = "VAULTA,$id".toByteArray(); sock.send(DatagramPacket(r, r.size, pk.address, PORT)) } catch (_: Exception) {}; continue }
                    if (f[0] == "VAULTA") { if (send) rcv[pk.address] = System.currentTimeMillis(); continue }
                    if (!recv || f.size < 9 || f[0] != TAG) continue
                    val la = f[3].toDoubleOrNull() ?: continue; val lo = f[4].toDoubleOrNull() ?: continue
                    peer = Peer(System.currentTimeMillis(), f[2].toLongOrNull() ?: 0L, la, lo, f[5].toDoubleOrNull() ?: Double.NaN, f[6].toDoubleOrNull() ?: Double.NaN, f[7].toIntOrNull() ?: 0, f[8])
                    got++; err = ""
                }
            } catch (e: Exception) { err = "priėmimas: ${e.javaClass.simpleName}: ${e.message}" }
            finally { try { sock?.close() } catch (_: Exception) {}; rxThread = null }
        }.also { it.isDaemon = true; it.name = "vault-peer-rx"; it.start() }
    }

    fun text(own: DoubleArray? = null): String {
        val now = System.currentTimeMillis()
        val p = peer
        return "siunčiama: " + (if (send) "taip ($sent pak., priėmėjų ${rcv.size})" else "ne") + "; priimama: " + (if (recv) "taip ($got pak.)" else "ne") +
            (if (p != null) "; kitas prietaisas ${p.name}: ±%.1f m, %d palyd., prieš %d s".format(Locale.US, p.hacc, p.sats, (now - p.rxMs) / 1000) +
                (own?.let { "; skirtumas nuo savos vietos %.1f m".format(Locale.US, PositionSolver.horizDist(it[0], it[1], p.lat, p.lon)) } ?: "") else "") +
            (if (use) "; žymeklis – pagal kitą prietaisą" else "") + (if (err.isNotEmpty()) "; klaida: $err" else "")
    }
}
