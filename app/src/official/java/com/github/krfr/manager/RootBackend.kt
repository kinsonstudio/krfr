package com.github.krfr.manager

import android.content.Context
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Private pipes only. The su command contains only a validated installed APK path. */
internal object RootBackend {
    fun open(context: Context): PhoneSession {
        val apk = context.applicationInfo.sourceDir
        require(apk.matches(Regex("/[A-Za-z0-9_./=+~-]+")))
        val process = ProcessBuilder("su", "-c",
            "CLASSPATH='$apk' exec /system/bin/app_process /system/bin com.github.krfr.manager.WirelessWorker")
            .redirectErrorStream(true).start()
        val session = RootSession(process)
        try {
            val ping = WirelessProtocol.encode { writeInt(PhoneOp.CHECK.ordinal); writeInt(0) }
            WirelessProtocol.decode(session.exchange(ping)) { check(readInt() == 1 && readInt() == 0) }
            return session
        } catch (failure: Throwable) {
            session.close()
            throw failure
        }
    }

    fun numeric(id: Int, slot: Int, expected: String, value: String) {
        check(android.os.Process.myUid() == 0)
        require(validNumeric(value) && validNumeric(expected) && slot in 0..1 && id >= 0)
        check(SubscriptionManager.getSlotIndex(id) == slot)
        val cls = TelephonyManager::class.java
        val tm = cls.getMethod("getDefault").invoke(null) as TelephonyManager
        val current = cls.getMethod("getSimOperatorNumericForPhone", Int::class.javaPrimitiveType)
        check(current.invoke(tm, slot) == expected && SubscriptionManager.getSlotIndex(id) == slot)
        cls.getMethod("setSimOperatorNumericForPhone", Int::class.javaPrimitiveType, String::class.java)
            .invoke(tm, slot, value)
    }

    private class RootSession(val process: Process) : PhoneSession {
        private val reader = process.inputStream.bufferedReader()
        private val writer = process.outputStream.bufferedWriter()
        private val queue = Executors.newSingleThreadExecutor()
        override val root = true
        override val closed get() = !process.isAlive

        @Synchronized
        override fun exchange(line: String): String = queue.submit<String> {
            writer.write(line)
            writer.newLine()
            writer.flush()
            repeat(16) {
                val reply = checkNotNull(reader.readLine())
                if (reply.startsWith(WirelessProtocol.PREFIX)) return@submit reply
            }
            error("Root worker unavailable")
        }.get(20, TimeUnit.SECONDS)

        override fun close() {
            queue.shutdownNow()
            runCatching { process.outputStream.close() }
            if (process.isAlive) process.destroyForcibly()
            runCatching { process.inputStream.close() }
        }
    }
}
