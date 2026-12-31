package com.github.krfr.ui.screens

import com.github.krfr.model.SimCardInfo
import org.junit.Assert.*
import org.junit.Test

class CarrierDraftTest {
    private fun sim(id: Int, name: String, slot: Int = 1) =
        SimCardInfo(slot, id, "Old", mapOf("国家码" to "jp", "运营商名称" to name))

    private fun SlotFormDraft.value() = carrierValue(carrier, customCarrierName)

    @Test fun customAndLocalizedAliasesRoundTrip() {
        for (name in listOf("My SIM 2", "au", "自定义", "測試網絡", "au by KDDI")) {
            val draft = draftFromSimConfig(sim(7, name))
            assertEquals(name, draft.value())
            assertEquals("JP", draft.countryCode)
            assertEquals(if (name == "au by KDDI") "au" else "自定义", draft.carrier?.name)
        }
    }

    @Test fun refreshAndSwapFollowSubscriptionNotSlot() {
        val edits = mutableMapOf(7 to draftFromSimConfig(sim(7, "Draft")))
        assertEquals("Draft", draftFor(sim(7, "Live", 2), edits).value())
        assertEquals("Other", draftFor(sim(8, "Other"), edits).value())
        edits.remove(7)
        assertEquals("New", draftFor(sim(7, "New"), edits).value())
        assertEquals("", draftFor(SimCardInfo(1, 7, "Base"), edits).value())
    }

    @Test fun blankCustomNeverBecomesPresetLabel() {
        assertEquals("", draftFromSimConfig(sim(1, "")).value())
        assertEquals("", draftFromSimConfig(sim(1, "X")).copy(customCarrierName = "  ").value())
    }

    @Test fun switchingRegionsDropsStalePresets() {
        val jp = draftFromSimConfig(sim(7, "NTT docomo"))
        assertEquals("44010", jp.carrier?.numeric)
        assertNull(jp.changeRegion("US", false).carrier)
        assertNull(jp.changeRegion("US", true).carrier)
        assertEquals("44010", jp.changeRegion("JP", true).carrier?.numeric)
        assertEquals("Label", draftFromSimConfig(sim(2, "Label")).changeRegion("US", false).value())
    }
}
