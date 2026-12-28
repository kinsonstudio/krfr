package com.github.krfr.manager

import com.github.krfr.model.SimCardInfo
import org.junit.Assert.*
import org.junit.Test

class CoverageAndResetTest {
    private val target = mapOf("国家码" to "jp", "运营商名称" to "au by KDDI")
    private val name = "au by KDDI"
    private val card = SimCardInfo(1, 4, name, target, name, name, name, "JP", target, true, true)

    @Test fun androidEmptyBundleIsAnExplicitClear() {
        val result = CarrierReadback.overrides("""
            Phone Id = 0
                mOverrideConfigs :

            Phone Id = 1
                mOverrideConfigs :

                mNoSimConfig :
                     carrier_name_string = factory
        """.trimIndent())
        assertEquals(emptyMap<String,String>(), result[0])
        assertEquals(emptyMap<String,String>(), result[1])
    }

    @Test fun partialSectionsAndMissingDumpsAreUnknown() {
        for (body in listOf("", "mOverrideConfigs :", "mOverrideConfigs :\n\n",
            "mOverrideConfigs :\n  carrier_name_override_bool = true\nmNoSimConfig :",
            "mOverrideConfigs :\n  access denied\nmNoSimConfig :")) {
            assertNull(CarrierReadback.overrides("Phone Id = 0\n$body")[0])
        }
    }

    @Test fun staleOverrideOnOtherSlotIsNotAClear() {
        val result = CarrierReadback.overrides("""
            Phone Id = 0
              mOverrideConfigs :
                sim_country_iso_override_string = jp
            Phone Id = 1
              mOverrideConfigs :
              mNoSimConfig :
        """.trimIndent())
        assertFalse(CarrierReadback.matches(result[0], emptyMap()))
        assertTrue(CarrierReadback.matches(result[1], emptyMap()))
    }

    @Test fun fallbackDefaultNameCountsAsLabelReset() {
        assertTrue(labelWasReset("Personal", "SIM 1", null, null))
        assertTrue(labelWasReset("Telecom", "Telecom", null, "Telecom"))
        assertTrue(labelWasReset("Home", "", null, null))
        assertFalse(labelWasReset("Home", null, "Telecom", "SPN"))
        assertFalse(labelWasReset("Home", "Home", "Telecom", "SPN"))
    }

    @Test fun partialEvidenceDoesNotClaimFullCoverage() {
        assertEquals(100, Coverage.score(card))
        assertEquals(85, Coverage.score(card.copy(systemCarrier = "Other")))
        assertEquals(35, Coverage.score(card.copy(systemCarrier = null, systemDisplay = null,
            systemSpn = null, systemIso = null)))
        assertEquals(0, Coverage.score(SimCardInfo(2,5,"Default")))
    }

    @Test fun eightyIsNotBelowThreshold() {
        val boundary = card.copy(systemIso = "us")
        assertEquals(80, Coverage.score(boundary))
        assertFalse(Coverage.eligible(boundary))
        val low = card.copy(systemCarrier = "Other", systemSpn = null)
        assertEquals(70, Coverage.score(low))
        assertTrue(Coverage.eligible(low))
    }

    @Test fun doNotRepairUnconfirmedOrConflictingCards() {
        val low = card.copy(systemSpn = "Other", systemDisplay = "Nickname")
        assertFalse(Coverage.eligible(low.copy(confirmedTable = false)))
        assertFalse(Coverage.eligible(low.copy(subId = -1)))
        assertFalse(Coverage.eligible(low.copy(currentConfig = mapOf("国家码" to "gb"))))
        assertFalse(Coverage.eligible(low.copy(repairPending = false)))
        assertFalse(Coverage.eligible(low.copy(savedTarget = emptyMap())))
    }

    @Test fun resetAndDomesticTargetsNeverAutoApply() {
        assertFalse(Coverage.eligible(card.copy(currentConfig = emptyMap(), savedTarget = emptyMap())))
        val cn = mapOf("国家码" to "cn")
        assertEquals(0, Coverage.score(card.copy(currentConfig = cn, savedTarget = cn)))
        assertFalse(Coverage.eligible(card.copy(currentConfig = cn, savedTarget = cn)))
    }

    @Test fun onlyConfiguredFieldsAreScored() {
        val iso = mapOf("国家码" to "jp")
        assertEquals(100, Coverage.score(card.copy(currentConfig = iso, savedTarget = iso)))
        val label = mapOf("运营商名称" to name)
        val only = card.copy(currentConfig = label, savedTarget = label, systemSpn = null)
        assertEquals(75, Coverage.score(only))
        assertFalse(Coverage.eligible(only))
    }
}
