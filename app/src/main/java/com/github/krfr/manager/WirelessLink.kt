package com.github.krfr.manager

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.Closeable
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.Certificate
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.security.auth.x500.X500Principal

internal object DeviceAccess {
    fun ready() = ShizukuHelper.hasPermission() || WirelessLink.active
}

internal class LocalAdb : AbsAdbConnectionManager() {
    private val entry = loadKey()
    override fun getPrivateKey(): PrivateKey = entry.privateKey
    override fun getCertificate(): Certificate = entry.certificate
    override fun getDeviceName() = "krfr"

    init {
        setApi(Build.VERSION.SDK_INT)
        setThrowOnUnauthorised(true)
        setTimeout(8, TimeUnit.SECONDS)
    }

    companion object {
        private const val ALIAS = "krfr.wireless.v1"
        const val HOST = "127.0.0.1"

        @Synchronized
        private fun loadKey(): KeyStore.PrivateKeyEntry {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (!store.containsAlias(ALIAS)) {
                val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                    .setKeySize(2048)
                    .setCertificateSubject(X500Principal("CN=krfr"))
                    .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1, KeyProperties.SIGNATURE_PADDING_RSA_PSS)
                    .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256,
                        KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                    .build()
                KeyPairGenerator.getInstance("RSA", "AndroidKeyStore").apply { initialize(spec) }.generateKeyPair()
            }
            return store.getEntry(ALIAS, null) as KeyStore.PrivateKeyEntry
        }
    }
}

internal class WirelessSession private constructor(private val adb: LocalAdb, private val stream: AdbStream) : Closeable {
    private val input = stream.openInputStream().bufferedReader()
    private val output = stream.openOutputStream()
    private val queue = Executors.newSingleThreadExecutor { Thread(it, "krfr-phone").apply { isDaemon = true } }
    val closed get() = stream.isClosed || !adb.isConnected

    @Synchronized
    fun exchange(line: String): String {
        val response = queue.submit<String> {
            output.write((line + "\n").toByteArray())
            output.flush()
            // Some app_process versions print a runtime warning at startup.
            var reply = checkNotNull(input.readLine())
            repeat(12) {
                if (reply.startsWith(WirelessProtocol.PREFIX)) return@submit reply
                reply = checkNotNull(input.readLine())
            }
            error("Unexpected worker response")
        }
        return response.get(12, TimeUnit.SECONDS)
    }

    override fun close() {
        queue.shutdownNow()
        runCatching { stream.close() }
        runCatching { adb.disconnect() }
    }

    companion object {
        fun open(context: Context, port: Int): WirelessSession {
            require(port in 1024..65535)
            val apk = context.applicationInfo.sourceDir
            require(apk.startsWith("/") && apk.matches(Regex("[A-Za-z0-9_./=+~-]+")))
            val adb = LocalAdb()
            var session: WirelessSession? = null
            try {
                check(adb.connect(LocalAdb.HOST, port))
                val stream = adb.openStream("exec:CLASSPATH='$apk' /system/bin/app_process /system/bin com.github.krfr.manager.WirelessWorker")
                session = WirelessSession(adb, stream)
                val ping = WirelessProtocol.encode { writeInt(PhoneOp.CHECK.ordinal); writeInt(0) }
                WirelessProtocol.decode(session.exchange(ping)) { check(readInt() == 1 && readInt() == 2000) }
                return session
            } catch (e: Throwable) {
                session?.close() ?: runCatching { adb.disconnect() }
                throw e
            }
        }
    }
}

internal object WirelessLink {
    @Volatile private var current: WirelessSession? = null
    private val connectedState = MutableStateFlow(false)
    val connected = connectedState.asStateFlow()
    val active get() = current != null && !ShizukuHelper.hasPermission()

    @Synchronized
    fun install(session: WirelessSession) {
        disconnect()
        current = session
        CarrierConfigManager.invalidateReadCaches()
        SimStatusReader.resetServiceCache()
        connectedState.value = true
        Thread({
            while (current === session && !session.closed) Thread.sleep(2500)
            disconnect(session)
        }, "krfr-watch").apply { isDaemon = true }.start()
    }

    @Synchronized
    fun disconnect(expected: WirelessSession? = current) {
        val session = current ?: return
        if (expected !== session) return
        current = null
        connectedState.value = false
        CarrierConfigManager.invalidateReadCaches()
        SimStatusReader.resetServiceCache()
        Thread({ session.close() }, "krfr-disconnect").start()
    }

    fun exchange(line: String): String {
        val session = checkNotNull(current)
        return try {
            session.exchange(line)
        } catch (e: Exception) {
            disconnect(session)
            throw e
        }
    }
}
