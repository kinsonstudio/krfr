package com.github.krfr.manager

import org.junit.Assert.*
import org.junit.Test
import java.io.EOFException
import java.net.SocketTimeoutException

class WirelessWriteTest {
    private val goal = mapOf("国家码" to "us", "运营商名称" to "T-Mobile USA")
    private val empty = emptyMap<String, String>()

    @Test fun permissionFailureDoesNotBecomeAnUnstructuredError() {
        assertEquals(WirelessWrite.SUBMITTED, WirelessWrite.attempt {})
        assertEquals(WirelessWrite.DENIED, WirelessWrite.attempt { throw SecurityException() })
        assertEquals(WirelessWrite.NO_METHOD, WirelessWrite.attempt { throw NoSuchMethodException() })
    }

    @Test fun networkAndValidationErrorsDoNotStartAnotherWrite() {
        assertThrows(SocketTimeoutException::class.java) { WirelessWrite.attempt { throw SocketTimeoutException() } }
        assertThrows(EOFException::class.java) { WirelessWrite.attempt { throw EOFException() } }
        assertThrows(IllegalArgumentException::class.java) { WirelessWrite.attempt { throw IllegalArgumentException() } }
    }

    @Test fun emptyAndPreviouslyConfiguredSimCanBothUseFallback() {
        assertEquals(WriteDecision.ASSIST, decideWirelessWrite(0, 0, empty, empty, goal))
        val old = mapOf("国家码" to "jp")
        assertEquals(WriteDecision.ASSIST, decideWirelessWrite(1, 1, old, old, goal))
    }

    @Test fun neverWriteTwiceOnLateSuccess() {
        assertEquals(WriteDecision.VERIFY, decideWirelessWrite(0, 0, empty, goal, goal))
    }

    @Test fun changeOfSlotOrMissingTableBlocksFallback() {
        assertEquals(WriteDecision.STOP, decideWirelessWrite(0, 1, empty, empty, goal))
        assertEquals(WriteDecision.STOP, decideWirelessWrite(1, null, empty, empty, goal))
        assertEquals(WriteDecision.STOP, decideWirelessWrite(0, 0, empty, null, goal))
        assertEquals(WriteDecision.STOP, decideWirelessWrite(0, 0, null, empty, goal))
        assertEquals(WriteDecision.STOP, decideWirelessWrite(0, 0, empty, empty, empty))
    }

    @Test fun otherEditsAreNotOverwritten() {
        assertEquals(WriteDecision.STOP, decideWirelessWrite(1, 1, empty, goal - "国家码", goal))
    }

    @Test fun onlyConsecutiveCompleteReadbacksSucceed() {
        val check = WriteConfirmation(goal)
        assertFalse(check.accept(goal))
        assertFalse(check.accept(null))
        assertFalse(check.accept(goal))
        assertFalse(check.accept(goal - "运营商名称"))
        assertFalse(check.accept(goal))
        assertTrue(check.accept(goal + ("国家码" to "US")))
    }
}
