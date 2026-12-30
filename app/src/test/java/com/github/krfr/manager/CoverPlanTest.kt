package com.github.krfr.manager

import com.github.krfr.model.SimCardInfo
import org.junit.Assert.*
import org.junit.Test

class CoverPlanTest {
    private val sim1 = SimCardInfo(1, 4, "One")
    private val sim2 = SimCardInfo(2, 1, "Two")
    private val pair = listOf(sim1, sim2)

    @Test fun fallbackAndExplicitChoice() {
        assertEquals(AutoTarget("US","T-Mobile USA"), AutoTarget.resolve("", ""))
        assertEquals(AutoTarget("US","AT&T"), AutoTarget.resolve("US","AT&T"))
        assertEquals(AutoTarget("JP","NTT docomo"), AutoTarget.resolve("JP",""))
        assertNull(AutoTarget.resolve("", "", true))
    }
    @Test fun batchUsesSlotsAndUniqueSubscriptions() {
        assertEquals(pair, batchCards(pair.reversed(), pair))
        assertEquals(listOf(sim2), batchCards(listOf(sim2), pair))
        assertThrows(IllegalArgumentException::class.java) { batchCards(listOf(sim1, sim1), pair) }
        assertThrows(IllegalArgumentException::class.java) { batchCards(listOf(sim1, sim2.copy(subId = 4)), pair) }
    }
    @Test fun staleOrMissingSecondSimBlocksFirstWrite() {
        for (live in listOf(listOf(sim1), listOf(sim1, sim2.copy(subId = 5)),
            listOf(sim1, sim2.copy(currentConfig = mapOf("国家码" to "jp"))))) {
            assertThrows(IllegalStateException::class.java) { batchCards(pair, live) }
        }
    }
    @Test fun validCodesKeepLeadingZeros() {
        assertEquals("00101", AdvancedPlan("00101", null).numeric)
        assertEquals(1, AdvancedPlan("310260", 1).carrierId)
        for (bad in listOf("00000","31","310-26","3102600","٣١٠٢٦٠","3102a")) assertFalse(validNumeric(bad))
        assertThrows(IllegalArgumentException::class.java) { AdvancedPlan("310260", -1) }
    }
    @Test fun restoreOnlyOwnedValues() {
        assertEquals(RestoreStep.RESTORE, restoreStep("310260","00101","310260"))
        assertEquals(RestoreStep.DONE, restoreStep("00101","00101","310260"))
        assertEquals(RestoreStep.CONFLICT, restoreStep("00102","00101","310260"))
        assertEquals(RestoreStep.CONFLICT, restoreStep(null,2,1))
        assertEquals(RestoreStep.DONE, restoreStep(1,1,1))
    }
}
