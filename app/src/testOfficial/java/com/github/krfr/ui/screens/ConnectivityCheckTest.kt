package com.github.krfr.ui.screens

import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

class ConnectivityCheckTest {
    @Test fun offlineDoesNotContactWebsite() {
        assertEquals(Verdict.OFFLINE, diagnose(false, false) { error("no network") }.verdict)
    }
    @Test fun portalDoesNotContactWebsite() {
        assertEquals(Verdict.PORTAL, diagnose(true, true) { error("login required") }.verdict)
    }
    @Test fun errorsRemainDistinct() {
        listOf(UnknownHostException() to Verdict.DNS, SocketTimeoutException() to Verdict.TIMEOUT,
            SSLHandshakeException("certificate") to Verdict.TLS, IOException() to Verdict.FAILED,
            SecurityException() to Verdict.FAILED).forEach { (cause, expected) ->
            assertEquals(expected, diagnose(true, false) { throw cause }.verdict)
        }
    }
    @Test fun responsesAreNotProofOfPlayback() {
        listOf(200 to Verdict.REPLIED, 302 to Verdict.REPLIED, 403 to Verdict.DECLINED,
            429 to Verdict.DECLINED, 503 to Verdict.SERVER).forEach { (code, expected) ->
            assertEquals(ProbeResult(expected, code), diagnose(true, false) { code })
        }
        assertEquals(ProbeResult(Verdict.FAILED), diagnose(true, false) { -1 })
    }
}
