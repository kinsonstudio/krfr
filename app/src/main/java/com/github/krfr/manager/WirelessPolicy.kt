package com.github.krfr.manager

internal enum class AccessRoute { READY, SHIZUKU, WIRELESS }

internal object WirelessPolicy {
    fun route(sdk: Int, installed: Boolean, shizukuGranted: Boolean, connected: Boolean,
              declined: Boolean, manual: Boolean): AccessRoute = when {
        shizukuGranted || connected -> AccessRoute.READY
        sdk >= 30 && (!installed || declined || manual) -> AccessRoute.WIRELESS
        else -> AccessRoute.SHIZUKU
    }

    fun resume(paired: Boolean, hasIdentity: Boolean, paused: Boolean, searching: Boolean) =
        paired && hasIdentity && !paused && !searching

    fun code(value: String) = value.length == 6 && value.all { it in '0'..'9' }
    fun port(value: String): Int? = value.takeIf { it.length in 4..5 && it.all { c -> c in '0'..'9' } }
        ?.toIntOrNull()?.takeIf { it in 1024..65535 }

    fun local(address: java.net.InetAddress) = !address.isAnyLocalAddress &&
        (address.isLoopbackAddress || java.net.NetworkInterface.getByInetAddress(address) != null)
}

internal enum class PairFailure {
    PORT, TLS, IDENTITY, TIMEOUT, PROTOCOL;

    companion object {
        fun from(error: Throwable): PairFailure {
            val causes = generateSequence(error) { it.cause }.take(8).toList()
            return when {
                causes.any { it is java.net.SocketTimeoutException || it is java.util.concurrent.TimeoutException } -> TIMEOUT
                causes.any { it is java.net.ConnectException || it is java.net.NoRouteToHostException } -> PORT
                causes.any { it is javax.net.ssl.SSLException || it is ReflectiveOperationException } -> TLS
                causes.any { it is java.security.GeneralSecurityException || it is java.security.ProviderException } -> IDENTITY
                else -> PROTOCOL
            }
        }
    }
}

/** Only the current discovery session may supply a port. Do not loop on duplicate mDNS events. */
internal class ReconnectAttempts {
    private val attempted = mutableSetOf<Int>()

    fun next(port: Int?, busy: Boolean): Int? {
        if (busy || port == null || port !in 1024..65535 || attempted.size >= 3) return null
        return port.takeIf { attempted.add(it) }
    }

    fun manual(port: Int) { attempted.add(port) }
}
