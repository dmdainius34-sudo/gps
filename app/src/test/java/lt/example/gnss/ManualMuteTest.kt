package lt.example.gnss

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualMuteTest {
    @Test fun juostosTildomosAtskirai() {
        ManualMute.set("GPS12", false)
        ManualMute.setBand("GPS12", "L1", true)
        assertTrue(ManualMute.hasBand("GPS12", "L1"))
        assertFalse(ManualMute.hasBand("GPS12", "L5"))
        assertFalse(ManualMute.has("GPS12"))
        ManualMute.set("GPS12", false)
        assertFalse(ManualMute.hasBand("GPS12", "L1"))
    }

    @Test fun senasVisoPalydovoRaktasIsskaidomas() {
        ManualMute.set("BDS37", true)
        assertTrue(ManualMute.hasBand("BDS37", "L1") && ManualMute.hasBand("BDS37", "B1C"))
        ManualMute.setBand("BDS37", "B1C", false)
        assertTrue(ManualMute.hasBand("BDS37", "L1"))
        assertTrue(ManualMute.hasBand("BDS37", "L5"))
        assertFalse(ManualMute.hasBand("BDS37", "B1C"))
        assertFalse(ManualMute.has("BDS37"))
        ManualMute.set("BDS37", false)
        assertFalse(ManualMute.hasBand("BDS37", "L5"))
    }
}
