package lt.example.gnss

import org.junit.Assert.assertTrue
import org.junit.Test

class AgcCheckTest {
    @Test fun constantAgcFlagged() {
        AgcCheck.reset()
        val rnd = java.util.Random(1)
        repeat(1000) { val c = 20 + rnd.nextDouble() * 20; AgcCheck.add(if (it % 10 == 0) 4.0 else 6.0, c, c - (if (it % 2 == 0) 4.0 else 4.5)) }
        val t = AgcCheck.text()
        assertTrue(t, t.contains("pastovią") && t.contains("perskaičiuota"))
    }

    @Test fun varyingAgcOk() {
        AgcCheck.reset()
        val rnd = java.util.Random(2)
        repeat(1000) { val c = 20 + rnd.nextDouble() * 20; AgcCheck.add(rnd.nextDouble() * 20, c, c - rnd.nextDouble() * 6) }
        val t = AgcCheck.text()
        assertTrue(t, t.contains("kinta") && t.contains("atskiras"))
        AgcCheck.reset()
    }
}
