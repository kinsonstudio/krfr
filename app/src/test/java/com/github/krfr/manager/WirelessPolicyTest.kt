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

class WirelessFailureTest {
    @Test fun oldAndroid16HandshakeErrorIsNotACodeError() {
        val error = javax.net.ssl.SSLHandshakeException("TLS handshake failed")
        error.initCause(javax.net.ssl.SSLProtocolException("RSA provider error"))
        assertEquals(PairFailure.TLS, PairFailure.from(error))
    }

    @Test fun expiredPortAndTimeoutAreDifferent() {
        assertEquals(PairFailure.PORT, PairFailure.from(java.io.IOException(java.net.ConnectException())))
        assertEquals(PairFailure.TIMEOUT, PairFailure.from(java.net.SocketTimeoutException()))
    }

    @Test fun keystoreFailureIsNotACodeError() {
        assertEquals(PairFailure.IDENTITY, PairFailure.from(java.security.KeyStoreException()))
        assertEquals(PairFailure.IDENTITY, PairFailure.from(java.security.ProviderException()))
    }

    @Test fun unexpectedDisconnectIsNotEvidenceOfAnIncorrectCode() {
        assertEquals(PairFailure.PROTOCOL, PairFailure.from(java.io.EOFException()))
    }
}

class ReconnectAttemptsTest {
    @Test fun existingPairResumesOnlyWithLocalIdentity() {
        assertTrue(WirelessPolicy.resume(true, true, false, false))
        assertFalse(WirelessPolicy.resume(false, true, false, false))
        assertFalse(WirelessPolicy.resume(true, false, false, false))
    }

    @Test fun disconnectAndActiveSearchPreventAutomaticRestart() {
        assertFalse(WirelessPolicy.resume(true, true, true, false))
        assertFalse(WirelessPolicy.resume(true, true, false, true))
    }

    @Test fun changedPortIsAvailableAfterPreviousConnectionFinishes() {
        val attempts = ReconnectAttempts()
        assertEquals(31337, attempts.next(31337, false))
        assertNull(attempts.next(31337, false))
        assertNull(attempts.next(40404, true))
        assertEquals(40404, attempts.next(40404, false))
    }

    @Test fun retriesAreBoundedWithinOneSearch() {
        val attempts = ReconnectAttempts()
        for (port in listOf(null, 1023, 65536)) assertNull(attempts.next(port, false))
        attempts.manual(33001)
        assertNull(attempts.next(33001, false))
        assertEquals(33002, attempts.next(33002, false))
        assertEquals(33003, attempts.next(33003, false))
        assertNull(attempts.next(33004, false))
        assertEquals(33001, ReconnectAttempts().next(33001, false))
    }
}
