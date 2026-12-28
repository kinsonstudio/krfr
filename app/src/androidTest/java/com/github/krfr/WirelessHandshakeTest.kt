package com.github.krfr

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.github.krfr.manager.LocalAdb
import com.github.krfr.manager.WirelessIdentity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.net.InetAddress
import java.security.KeyStore
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import javax.net.ssl.*

/** Local TLS fixture only. Never opens the system pairing dialog or changes SIM data. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 30)
class WirelessHandshakeTest {
    @Test fun identitySurvivesReloadAndReachesPairing() {
        HiddenApiBypass.addHiddenApiExemptions("L")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val identity = WirelessIdentity.load(context)
        assertArrayEquals(identity.certificate.encoded, WirelessIdentity.load(context).certificate.encoded)
        val password = "fixture".toCharArray()
        val keys = KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setKeyEntry("local", identity.privateKey, password, identity.certificateChain)
        }
        val managers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(keys, password) }
        val trusted = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            setCertificateEntry("client", identity.certificate)
        }
        val trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(trusted) }
        val tls = SSLContext.getInstance("TLSv1.3").apply { init(managers.keyManagers, trust.trustManagers, null) }
        val server = tls.serverSocketFactory.createServerSocket(0, 1, InetAddress.getByName("127.0.0.1")) as SSLServerSocket
        server.use {
            server.needClientAuth = true
            server.enabledProtocols = arrayOf("TLSv1.3")
            server.soTimeout = 10000
            val message = FutureTask {
                (server.accept() as SSLSocket).use { socket ->
                    socket.soTimeout = 8000
                    socket.startHandshake()
                    assertEquals("TLSv1.3", socket.session.protocol)
                    assertArrayEquals(identity.certificate.encoded, socket.session.peerCertificates.first().encoded)
                    socket.inputStream.read()
                }
            }
            Thread(message, "krfr-tls-test").start()
            // The fixture intentionally closes after receiving the first pairing byte.
            val result = runCatching { LocalAdb(context).pair(LocalAdb.HOST, server.localPort, "000012") }
            assertFalse(result.isSuccess)
            assertTrue(message.get(12, TimeUnit.SECONDS) >= 0)
        }
    }
}
