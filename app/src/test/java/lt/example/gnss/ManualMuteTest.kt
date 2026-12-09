package lt.example.gnss

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualMuteTest {
    @Test fun juostosTildomosAtskirai() {
        ManualMute.set("GPS12", false)
        ManualMute.setBand("GPS12", l5 = false, muted = true)
        assertTrue(ManualMute.hasBand("GPS12", false))
        assertFalse(ManualMute.hasBand("GPS12", true))
        assertFalse(ManualMute.has("GPS12"))
        ManualMute.setBand("GPS12", l5 = true, muted = true)
        assertTrue(ManualMute.has("GPS12"))
        ManualMute.set("GPS12", false)
        assertFalse(ManualMute.hasBand("GPS12", false))
        assertFalse(ManualMute.hasBand("GPS12", true))
    }

    @Test fun senasVisoPalydovoRaktasIsskaidomas() {
        ManualMute.set("BDS37", true)
        assertTrue(ManualMute.hasBand("BDS37", false) && ManualMute.hasBand("BDS37", true))
        ManualMute.setBand("BDS37", l5 = true, muted = false)
        assertTrue(ManualMute.hasBand("BDS37", false))
        assertFalse(ManualMute.hasBand("BDS37", true))
        ManualMute.set("BDS37", false)
    }
}
