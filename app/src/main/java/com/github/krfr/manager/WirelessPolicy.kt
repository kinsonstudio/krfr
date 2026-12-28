package com.github.krfr.manager

internal enum class AccessRoute { READY, SHIZUKU, WIRELESS }

internal object WirelessPolicy {
    fun route(sdk: Int, installed: Boolean, shizukuGranted: Boolean, connected: Boolean,
              declined: Boolean, manual: Boolean): AccessRoute = when {
        shizukuGranted || connected -> AccessRoute.READY
        sdk >= 30 && (!installed || declined || manual) -> AccessRoute.WIRELESS
        else -> AccessRoute.SHIZUKU
    }

    fun code(value: String) = value.length == 6 && value.all { it in '0'..'9' }
    fun port(value: String): Int? = value.takeIf { it.length in 4..5 && it.all { c -> c in '0'..'9' } }
        ?.toIntOrNull()?.takeIf { it in 1024..65535 }

    fun local(address: java.net.InetAddress) = !address.isAnyLocalAddress &&
        (address.isLoopbackAddress || java.net.NetworkInterface.getByInetAddress(address) != null)
}
