package com.github.krfr.manager

import com.github.krfr.model.SimCardInfo
import org.junit.Assert.*
import org.junit.Test

class AutoCoverageTest {
    private val goal = AutoTarget("JP", "NTT docomo")
    private val empty = SimCardInfo(1, 5, "Carrier", confirmedTable = true)
    private val full = empty.copy(currentConfig = goal.fields, savedTarget = goal.fields, systemIso = "jp",
        systemSpn = goal.name, systemDisplay = goal.name, systemCarrier = goal.name)

    @Test fun chooseVisibleTarget() {
        assertEquals(AutoTarget("US", "T-Mobile USA"), AutoTarget.resolve("", ""))
        assertEquals(AutoTarget("US", "T-Mobile USA"), AutoTarget.resolve("us", ""))
        assertEquals(AutoTarget("JP", "Lab 42"), AutoTarget.resolve("jp", " Lab 42 "))
    }

    @Test fun neverDiscardAnIncompleteDraft() {
        assertNull(AutoTarget.resolve("", "", true))
        assertNull(AutoTarget.resolve("jp", "", true))
        assertNull(AutoTarget.resolve("1!", "Carrier"))
        assertNull(AutoTarget.resolve("CN", "Home"))
        assertNull(AutoTarget.resolve("ZZ", ""))
    }

    @Test fun avoidUnnecessaryWrites() {
        val result = maximizeCoverage(full, goal, { full }) { _, _ -> fail("already covered") }
        assertEquals(100, goal.score(result))
    }

    @Test fun progressWithSeparateReadbacks() {
        var live = empty
        val steps = mutableListOf<CoverageStep>()
        val result = maximizeCoverage(empty, goal, { live }) { step, _ ->
            steps += step
            live = when (step) {
                CoverageStep.CONFIG -> live.copy(currentConfig = goal.fields, savedTarget = goal.fields)
                CoverageStep.REGION -> live.copy(systemIso = "jp")
                CoverageStep.BRAND -> live.copy(systemCarrier = goal.name, systemSpn = goal.name)
                CoverageStep.LABEL -> live.copy(systemDisplay = goal.name)
            }
        }
        assertEquals(listOf(CoverageStep.CONFIG, CoverageStep.REGION, CoverageStep.BRAND, CoverageStep.LABEL), steps)
        assertEquals(100, goal.score(result))
    }

    @Test fun manualAttemptCanImproveEightyFive() {
        var live = full.copy(systemDisplay = "old")
        assertEquals(85, goal.score(live))
        val result = maximizeCoverage(live, goal, { live }) { step, _ ->
            assertEquals(CoverageStep.LABEL, step)
            live = full
        }
        assertEquals(100, goal.score(result))
    }

    @Test fun unreachableFieldsKeepActualScore() {
        val partial = full.copy(systemIso = null, systemCarrier = null)
        val steps = mutableListOf<CoverageStep>()
        val result = maximizeCoverage(partial, goal, { partial }) { step, _ -> steps += step }
        assertEquals(listOf(CoverageStep.REGION, CoverageStep.BRAND), steps)
        assertEquals(65, goal.score(result))
    }

    @Test fun stopIfCardChangedBetweenSteps() {
        var live = empty
        val writes = mutableListOf<CoverageStep>()
        assertThrows(IllegalStateException::class.java) {
            maximizeCoverage(empty, goal, { live }) { step, _ ->
                writes += step
                live = full.copy(subId = 7)
            }
        }
        assertEquals(listOf(CoverageStep.CONFIG), writes)
    }

    @Test fun rejectMovedOrStaleSubscriptions() {
        for (other in listOf(empty.copy(slot = 2), full, null)) {
            assertThrows(IllegalStateException::class.java) {
                maximizeCoverage(empty, goal, { other }) { _, _ -> fail("unexpected write") }
            }
        }
    }

    @Test fun stopOnConflictOrMissingTable() {
        for (changed in listOf(full.copy(confirmedTable = false), full.copy(currentConfig = mapOf("国家码" to "us")),
            full.copy(savedTarget = emptyMap()))) {
            var live = empty
            val steps = mutableListOf<CoverageStep>()
            maximizeCoverage(empty, goal, { live }) { step, _ ->
                steps += step
                live = changed.copy(systemDisplay = null)
            }
            assertEquals(listOf(CoverageStep.CONFIG), steps)
        }
    }

    @Test fun skipChannelsAfterSystemCatchesUp() {
        var live = full.copy(systemIso = null, systemDisplay = null, systemSpn = null)
        maximizeCoverage(live, goal, { live }) { step, _ ->
            assertEquals(CoverageStep.REGION, step)
            live = full
        }
    }
}
