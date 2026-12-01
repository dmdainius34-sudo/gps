package lt.example.gnss

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.StringReader

class RawPickTest {
    @Test fun caPreferredOverStrongerL1c() {
        assertTrue(RawPick.better("C", 22.0, "L", 30.0))
        assertFalse(RawPick.better("L", 30.0, "C", 22.0))
    }

    @Test fun weakCaLosesToStrongerOther() {
        assertTrue(RawPick.better("L", 25.0, "C", 15.0))
        assertFalse(RawPick.better("C", 15.0, "L", 25.0))
    }

    @Test fun withoutCodeStrongerWins() {
        assertTrue(RawPick.better("", 22.5, "", 12.3))
        assertFalse(RawPick.better("", 12.3, "", 22.5))
    }

    /** Tikra planšetės (MT6686) eilutė: GPS 18 du kartus toje pačioje epochoje (L1 C/A ir L1C). */
    private fun row(svid: Int, cn0: Double, svt: Long, code: String?): String {
        val base = "1796157511298,GPS,$svid,L1,1.57542E9,$cn0,8.25,25.0,82.0,1,150753000000,-1480192578248000000,0.0," +
            "49.01186032465453,-1523.1143119128687,0.0,47,$svt,208,124.89954947507053,0.14999,0.0,16,0.0,0,6.0,"
        return if (code != null) "$base,$code" else base
    }

    private fun header(withCode: Boolean) = SessionFiles.RAW_HEADER.trimEnd('\n').let {
        if (withCode) it else it.removeSuffix("," + RawPick.CODE_COL)
    }

    private fun pickedCn0(text: String): List<Double> {
        val out = ArrayList<Double>()
        Sp3V5.readRaw(BufferedReader(StringReader(text))) { ep -> ep.meas.filter { it.svid == 18 }.forEach { out.add(it.cn0) } }
        return out
    }

    @Test fun headerEndsWithCode() {
        assertTrue(SessionFiles.RAW_HEADER.trimEnd('\n').endsWith("," + RawPick.CODE_COL))
    }

    @Test fun readerKeepsCaEvenIfSecond() {
        val t = header(true) + "\n" + row(18, 30.0, 247128923264589, "L") + "\n" + row(18, 22.0, 247128923264569, "C") + "\n"
        assertEquals(listOf(22.0), pickedCn0(t))
    }

    @Test fun oldFileKeepsStronger() {
        val t = header(false) + "\n" + row(18, 12.0, 247128923264589, null) + "\n" + row(18, 22.5, 247128923264569, null) + "\n"
        assertEquals(listOf(22.5), pickedCn0(t))
    }
}
