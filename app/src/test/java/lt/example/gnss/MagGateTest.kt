package lt.example.gnss

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MagGateTest {
    @Test fun cabinBlocksMagneticSources() {
        MagGate.inCabin = { true }
        assertNotNull(MagGate.block())
        assertTrue(MagGate.isMagnetic("automatinė pagal magnetinį žemėlapį"))
        assertTrue(MagGate.isMagnetic("automatinė pagal žurnalą+magnetometrą"))
        assertTrue(MagGate.isMagnetic("magnetinis žemėlapis (paleidus)"))
        org.junit.Assert.assertFalse(MagGate.isMagnetic("automatinė pagal palydovus"))
        MagGate.inCabin = { false }
        assertNull(MagGate.block())       // MagWatch be duomenų – trikdžio nėra
    }
}
