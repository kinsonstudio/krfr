package com.github.krfr.manager

import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper

/** Discover both ports. Android 11 only allows one unresolved NSD request at a time. */
@Suppress("DEPRECATION")
internal class AdbDiscovery(private val nsd: NsdManager, private val found: (pairing: Boolean, port: Int?) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private val pending = linkedMapOf<String, NsdServiceInfo>()
    private val available = mutableMapOf<String, NsdServiceInfo>()
    private val selected = mutableMapOf<Boolean, String>()
    private var busy = false
    private var stopped = false
    private val listeners = mutableListOf<NsdManager.DiscoveryListener>()

    fun start() {
        for (pairing in listOf(true, false)) {
            val type = if (pairing) "_adb-tls-pairing._tcp" else "_adb-tls-connect._tcp"
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(type: String) = Unit
                override fun onDiscoveryStopped(type: String) = Unit
                override fun onStopDiscoveryFailed(type: String, error: Int) = Unit
                override fun onStartDiscoveryFailed(type: String, error: Int) = Unit
                override fun onServiceFound(info: NsdServiceInfo) {
                    main.post {
                        if (stopped || pending.size >= 32) return@post
                        val key = "$pairing/${info.serviceName}"
                        available[key] = info
                        pending[key] = info
                        next()
                    }
                }
                override fun onServiceLost(info: NsdServiceInfo) {
                    main.post {
                        val key = "$pairing/${info.serviceName}"
                        pending.remove(key)
                        available.remove(key)
                        if (!stopped && selected[pairing] == key) {
                            selected.remove(pairing)
                            found(pairing, null)
                        }
                    }
                }
            }
            runCatching {
                nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
                listeners.add(listener)
            }
        }
    }

    private fun next() {
        if (busy || stopped) return
        val key = pending.keys.firstOrNull() ?: return
        val info = pending.remove(key) ?: return
        busy = true
        val listener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(service: NsdServiceInfo, error: Int) {
                main.post { busy = false; next() }
            }
            override fun onServiceResolved(service: NsdServiceInfo) {
                val local = runCatching { service.host?.let(WirelessPolicy::local) == true }.getOrDefault(false)
                main.post {
                    if (!stopped && local && available[key] === info && service.port in 1024..65535) {
                        val pairing = key.startsWith("true/")
                        selected[pairing] = key
                        found(pairing, service.port)
                    }
                    busy = false
                    next()
                }
            }
        }
        runCatching { nsd.resolveService(info, listener) }.onFailure { listener.onResolveFailed(info, -1) }
    }

    fun stop() {
        stopped = true
        listeners.forEach { runCatching { nsd.stopServiceDiscovery(it) } }
        main.removeCallbacksAndMessages(null)
    }
}
