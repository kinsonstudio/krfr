package com.github.krfr.ui.screens

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

internal enum class Verdict { OFFLINE, PORTAL, DNS, TIMEOUT, TLS, REPLIED, DECLINED, SERVER, FAILED, CHANGED }

internal data class ProbeResult(val verdict: Verdict, val code: Int? = null)

internal fun diagnose(connected: Boolean, portal: Boolean, request: () -> Int): ProbeResult {
    if (!connected) return ProbeResult(Verdict.OFFLINE)
    if (portal) return ProbeResult(Verdict.PORTAL)
    return try {
        val status = request()
        ProbeResult(when (status) {
            in 200..399 -> Verdict.REPLIED
            in 400..499 -> Verdict.DECLINED
            in 500..599 -> Verdict.SERVER
            else -> Verdict.FAILED
        }, status.takeIf { it in 200..599 })
    } catch (_: UnknownHostException) { ProbeResult(Verdict.DNS) }
      catch (_: SocketTimeoutException) { ProbeResult(Verdict.TIMEOUT) }
      catch (_: SSLException) { ProbeResult(Verdict.TLS) }
      catch (_: IOException) { ProbeResult(Verdict.FAILED) }
      catch (_: SecurityException) { ProbeResult(Verdict.FAILED) }
}
