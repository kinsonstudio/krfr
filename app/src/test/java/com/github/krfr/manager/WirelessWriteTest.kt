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

    @Test fun allowOneLongerReadWindowForRepeatedConfirmedEmptyTable() {
        val watch = EmptyWriteWatch(WirelessWrite.SUBMITTED, empty)
        repeat(2) { watch.observe(empty) }
        assertFalse(watch.extendOnce(6000L))
        watch.observe(empty)
        assertTrue(watch.extendOnce(6000L))
        repeat(5) { watch.observe(empty) }
        assertFalse(watch.extendOnce(6000L))
    }

    @Test fun unknownPartialOrPreexistingStateKeepsNormalDeadline() {
        for (value in listOf(null, goal, goal - "国家码")) {
            val watch = EmptyWriteWatch(WirelessWrite.SUBMITTED, empty)
            watch.observe(value)
            repeat(4) { watch.observe(empty) }
            assertFalse(watch.extendOnce(6000L))
        }
        for (watch in listOf(EmptyWriteWatch(WirelessWrite.SUBMITTED, null),
                EmptyWriteWatch(WirelessWrite.SUBMITTED, goal), EmptyWriteWatch(WirelessWrite.DENIED, empty))) {
            repeat(5) { watch.observe(empty) }
            assertFalse(watch.extendOnce(6000L))
        }
    }

    @Test fun slowSystemAppliesAtSixteenSecondsWithoutAnotherSubmission() {
        var writes = 0
        val watch = EmptyWriteWatch(WirelessWrite.attempt { writes++ }, empty)
        val check = WriteConfirmation(goal)
        var timeout = 12000L
        for (second in 0L..15L) {
            val elapsed = second * 1000L
            assertTrue(elapsed < timeout)
            watch.observe(empty)
            assertFalse(check.accept(empty))
            if (watch.extendOnce(elapsed)) {
                assertEquals(6000L, elapsed)
                timeout = EmptyWriteWatch.SLOW_TIMEOUT_MS
            }
        }
        assertEquals(30000L, timeout)
        assertFalse(check.accept(goal))
        assertTrue(check.accept(goal))
        assertEquals(1, writes)
    }
}
