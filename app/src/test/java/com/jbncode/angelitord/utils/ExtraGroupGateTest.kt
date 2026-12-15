package com.jbncode.angelitord.utils

import com.jbncode.angelitord.utils.ExtraGroupGate.Decision
import org.junit.Assert.assertEquals
import org.junit.Test

/** Un video por cada grupo extra [R-47]. */
class ExtraGroupGateTest {

    @Test
    fun `hasta 3 activos que organizo, gratis`() {
        assertEquals(Decision.FREE, ExtraGroupGate.decide(activeOrganized = 0, free = 3, credits = 0))
        assertEquals(Decision.FREE, ExtraGroupGate.decide(activeOrganized = 2, free = 3, credits = 0))
    }

    @Test
    fun `el cuarto y el quinto piden cada uno su video`() {
        assertEquals(Decision.ASK_VIDEO, ExtraGroupGate.decide(activeOrganized = 3, free = 3, credits = 0))
        assertEquals(Decision.ASK_VIDEO, ExtraGroupGate.decide(activeOrganized = 4, free = 3, credits = 0))
    }

    @Test
    fun `video ganado sin crear el grupo sirve para el proximo`() {
        assertEquals(Decision.USE_CREDIT, ExtraGroupGate.decide(activeOrganized = 3, free = 3, credits = 1))
    }

    @Test
    fun `Remote Config raro usa 3`() {
        assertEquals(3, ExtraGroupGate.parseFree(-1))
        assertEquals(3, ExtraGroupGate.parseFree(5000))
        assertEquals(5, ExtraGroupGate.parseFree(5))
        assertEquals(0, ExtraGroupGate.parseFree(0))
    }
}
