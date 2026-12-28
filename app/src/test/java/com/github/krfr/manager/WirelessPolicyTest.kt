package com.github.krfr.manager

import org.junit.Assert.*
import org.junit.Test
import java.net.InetAddress

class WirelessPolicyTest {
    @Test fun grantedShizukuHasPriorityOverDecline() {
        assertEquals(AccessRoute.READY, WirelessPolicy.route(35, true, true, false, true, true))
    }

    @Test fun installedManagerGetsFirstAttemptEvenWhenStopped() {
        assertEquals(AccessRoute.SHIZUKU, WirelessPolicy.route(35, true, false, false, false, false))
    }

    @Test fun absentOrDeclinedGoesDirectlyToPairing() {
        for (sdk in 30..37) {
            assertEquals(AccessRoute.WIRELESS, WirelessPolicy.route(sdk, false, false, false, false, false))
            assertEquals(AccessRoute.WIRELESS, WirelessPolicy.route(sdk, true, false, false, true, false))
            assertEquals(AccessRoute.WIRELESS, WirelessPolicy.route(sdk, true, false, false, false, true))
        }
    }

    @Test fun olderPhonesRetainOriginalFlow() {
        for (sdk in 26..29) {
            assertEquals(AccessRoute.SHIZUKU, WirelessPolicy.route(sdk, false, false, false, true, true))
        }
    }

    @Test fun losingWirelessConnectionReturnsToPairing() {
        assertEquals(AccessRoute.READY, WirelessPolicy.route(34, false, false, true, false, false))
        assertEquals(AccessRoute.WIRELESS, WirelessPolicy.route(34, false, false, false, false, false))
    }

    @Test fun pairingCodeIsExactlySixAsciiDigits() {
        assertTrue(WirelessPolicy.code("000012"))
        for (value in listOf("12345", "+12345", "1234567", "１２３４５６", "123 45", "12345\n"))
            assertFalse(WirelessPolicy.code(value))
    }

    @Test fun portCannotContainHostOrCommand() {
        for (value in listOf("0", "1023", "-1234", "127.0.0.1:34421", "12345;", "65536", "123456", ""))
            assertNull(WirelessPolicy.port(value))
        assertEquals(1024, WirelessPolicy.port("1024"))
        assertEquals(65535, WirelessPolicy.port("65535"))
    }

    @Test fun discoveryOnlyAcceptsThisDevice() {
        assertTrue(WirelessPolicy.local(InetAddress.getLoopbackAddress()))
        assertFalse(WirelessPolicy.local(InetAddress.getByName("0.0.0.0")))
        assertFalse(WirelessPolicy.local(InetAddress.getByName("192.0.2.99")))
    }
}
