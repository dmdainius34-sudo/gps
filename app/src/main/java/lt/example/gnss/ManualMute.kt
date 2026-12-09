package lt.example.gnss

import android.content.Context

/**
 * Rankinis palydovo užtildymas (C/N0 grafike – jungikliai pagal sistemą, palydovo kortelėje – mygtukas): užtildytas palydovas
 * neįtraukiamas į programos padėtį, kol vėl įjungiamas. Raktas – kaip palydovų sąraše („GPS12“, „BDS37“); C/N0 grafike tildoma
 * ir atskira juosta („GPS12/L5“, „BDS37/B1C“) – tada kita to palydovo juosta lieka naudojama. Išsaugoma.
 */
object ManualMute {
    @Volatile var keys: Set<String> = emptySet()
        private set
    private var ctx: Context? = null

    fun load(c: Context) {
        ctx = c.applicationContext
        keys = c.getSharedPreferences("manual_mute", Context.MODE_PRIVATE).getStringSet("keys", emptySet())?.toSet() ?: emptySet()
    }

    /** Juostos: L1 (L1 / E1 / B1I / G1), L5 (L5 / E5a / B2a), B1C (BeiDou). */
    val BANDS = listOf("L1", "L5", "B1C")

    /** Juostos raktas: „GPS12/L1“, „GPS12/L5“, „BDS37/B1C“. */
    fun bandKey(key: String, band: String) = "$key/$band"

    /** Visas palydovas užtildytas (palydovo kortelės mygtukas). */
    fun has(key: String) = key in keys

    /** Viena juosta užtildyta (pati arba visas palydovas). */
    fun hasBand(key: String, band: String) = key in keys || bandKey(key, band) in keys

    /** Visas palydovas (palydovo kortelė): juostų raktai išvalomi, kad liktų viena būsena. */
    @Synchronized fun set(key: String, muted: Boolean) {
        keys = (keys - key - BANDS.map { bandKey(key, it) }.toSet()).let { if (muted) it + key else it }
        save()
    }

    /** Viena juosta (C/N0 grafiko jungikliai): senas viso palydovo raktas išskaidomas į visas juostas, tada keičiama tik ši. */
    @Synchronized fun setBand(key: String, band: String, muted: Boolean) {
        var k = keys
        if (key in k) k = k - key + BANDS.map { bandKey(key, it) }
        k = if (muted) k + bandKey(key, band) else k - bandKey(key, band)
        keys = k
        save()
    }

    private fun save() {
        ctx?.getSharedPreferences("manual_mute", Context.MODE_PRIVATE)?.edit()?.putStringSet("keys", keys)?.apply()
    }
}
