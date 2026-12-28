package com.github.krfr.manager

import android.os.IBinder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

/** Read only the two telephony reports. Stream concurrently so a full pipe cannot deadlock Binder. */
internal object TelephonyDump {
    fun read(service: String): String {
        require(service == "carrier_config" || service == "isub")
        if (WirelessLink.active) return WirelessProtocol.dump(service)
        val raw = checkNotNull(SystemServiceHelper.getSystemService(service))
        val binder = if (android.os.Process.myUid() == 2000) raw else ShizukuBinderWrapper(raw)
        val (read, write) = ParcelFileDescriptor.createPipe()
        val input = ParcelFileDescriptor.AutoCloseInputStream(read)
        val reader = FutureTask { input.bufferedReader().use { it.readText() } }
        Thread(reader, "krfr-$service").apply { isDaemon = true }.start()
        try {
            write.use {
                val request = Parcel.obtain()
                val response = Parcel.obtain()
                try {
                    request.writeFileDescriptor(it.fileDescriptor)
                    request.writeStringArray(emptyArray())
                    check(binder.transact(IBinder.DUMP_TRANSACTION, request, response, 0))
                    response.readException()
                } finally {
                    request.recycle()
                    response.recycle()
                }
            }
            return reader.get(4, TimeUnit.SECONDS)
        } finally {
            input.close()
        }
    }
}
