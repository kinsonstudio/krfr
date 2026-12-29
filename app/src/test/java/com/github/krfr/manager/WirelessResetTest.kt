package com.github.krfr.manager

import org.junit.Assert.*
import org.junit.Test

class WirelessResetTest {
    private val goal = mapOf("国家码" to "jp", "运营商名称" to "TEST-KRFR")
    private val values = """
            carrier_name_override_bool = true
            carrier_name_string = TEST-KRFR
            force_home_network_bool = true
            sim_country_iso_override_string = jp
    """.trimIndent()
    private fun dump(stored: String, active: String) =
        "Phone Id = 0\nmPersistentOverrideConfigs : " + stored + "\nmOverrideConfigs : " + active + "\nmNoSimConfig :\n"

    @Test fun emptySessionCanStillHaveAnEffectivePersistentOverride() {
        val output = dump("\n" + values, "")
        assertEquals(emptyMap<String, String>(), CarrierReadback.overrides(output)[0])
        assertEquals(goal, WirelessReset.read(output)[0])
        assertTrue(WirelessReset.clearPersistent(output, 0, goal))
    }

    @Test fun temporaryWriteStaysTemporaryUnlessFirstResetDidNotClearIt() {
        val output = dump("null", "\n" + values)
        assertFalse(WirelessReset.clearPersistent(output, 0, goal))
        assertTrue(WirelessReset.clearPersistent(output, 0, goal, retry = true))
        assertFalse(WirelessReset.clearPersistent(output, 0, emptyMap(), retry = true))
    }

    @Test fun neverRemoveOtherSettingsOrChangedNames() {
        val extra = dump("\n" + values + "\nvoicemail_number_string = test", "")
        assertFalse(WirelessReset.clearPersistent(extra, 0, goal))
        val changed = dump("\n" + values, "\n" + values.replace("TEST-KRFR", "Different"))
        assertFalse(WirelessReset.clearPersistent(changed, 0, goal))
        assertFalse(WirelessReset.clearPersistent(dump("\n" + values, ""), 0, emptyMap()))
    }

    @Test fun noCrossSlotOrTruncatedDumpCleanup() {
        val partial = dump("\n" + values, "").substringBefore("mOverrideConfigs")
        assertFalse(WirelessReset.clearPersistent(partial, 0, goal))
        val output = dump("null", "null") + dump("\n" + values, "").replace("Id = 0","Id = 1")
        assertTrue(WirelessReset.read(output)[0]!!.isEmpty())
        assertEquals(goal, WirelessReset.read(output)[1])
        assertFalse(WirelessReset.clearPersistent(output, 0, goal))
        assertTrue(WirelessReset.clearPersistent(output, 1, goal))
    }

    @Test fun missingOrChangedDataStopsRetry() {
        assertTrue(WirelessReset.mayRetry(0, 0, goal, goal))
        assertFalse(WirelessReset.mayRetry(0, 1, goal, goal))
        assertFalse(WirelessReset.mayRetry(0, 0, goal, null))
        assertFalse(WirelessReset.mayRetry(0, 0, goal, goal - "国家码"))
        assertFalse(WirelessReset.mayRetry(0, 0, emptyMap(), emptyMap()))
    }

    @Test fun bothClearedMeansEmpty() {
        assertTrue(WirelessReset.read(dump("", ""))[0]!!.isEmpty())
        assertTrue(WirelessReset.read(dump("null", "null"))[0]!!.isEmpty())
    }
}

class WirelessPermissionResetTest {
    @Test fun onlyWriteDenialSelectsTheFallback() {
        assertEquals(ResetWrite.SESSION, ResetWrite.attempt(false) {})
        assertEquals(ResetWrite.PERSISTENT, ResetWrite.attempt(true) {})
        assertEquals(ResetWrite.DENIED_SESSION, ResetWrite.attempt(false) { throw SecurityException() })
        assertEquals(ResetWrite.DENIED_PERSISTENT, ResetWrite.attempt(true) { throw SecurityException() })
        assertThrows(IllegalStateException::class.java) { ResetWrite.attempt(false) { error("SIM changed") } }
    }

    @Test fun twoSimCardsCannotShareATicketEvenWithIdenticalNames() {
        val first = ResetTicket(4, 0, false, 100)
        val second = ResetTicket(1, 1, true, 100)
        assertFalse(first.claim(second.token, 120, 0, false))
        assertFalse(second.claim(first.token, 120, 1, false))
        assertTrue(first.claim(first.token, 120, 0, false))
        assertFalse(first.claim(first.token, 121, 0, false))
        assertTrue(second.claim(second.token, 122, 1, false))
    }

    @Test fun staleCancelledOrMovedSubscriptionCannotReset() {
        val ticket = ResetTicket(4, 0, false, 100)
        assertFalse(ticket.claim(null, 101, 0, false))
        assertFalse(ticket.claim(ticket.token, 101, 1, false))
        assertFalse(ticket.claim(ticket.token, 101, -1, false))
        assertFalse(ticket.claim(ticket.token, 101, 0, true))
        assertFalse(ticket.claim(ticket.token, 8101, 0, false))
    }

    @Test fun changingSlotOrTargetStopsTheFallback() {
        val before = mapOf("国家码" to "us", "运营商名称" to "T-Mobile USA")
        assertTrue(WirelessReset.mayRetry(0, 0, before, before))
        assertFalse(WirelessReset.mayRetry(0, 1, before, before))
        assertFalse(WirelessReset.mayRetry(1, 1, before, before + ("国家码" to "jp")))
        assertFalse(WirelessReset.mayRetry(1, 1, before, null))
    }
}
