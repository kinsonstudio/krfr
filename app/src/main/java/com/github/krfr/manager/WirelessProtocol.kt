package com.github.krfr.manager

import android.os.Parcel
import android.os.PersistableBundle
import android.os.Process
import android.telephony.CarrierConfigManager as Keys
import android.telephony.SubscriptionInfo
import android.util.Base64
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.io.FileDescriptor
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.system.exitProcess

/** Same APK, same device. The worker has no listening socket, Binder service or command interpreter. */
internal enum class PhoneOp {
    CHECK, ISUB, ISUB_FALLBACK, CARRIERS, OVERRIDES, CONFIG, OVERRIDE, SIM, LABEL, AUTO_LABEL, BRAND, SET_BRAND, NOTIFY, NETWORK, SIGNAL, RESET, RESET_ASSIST, APP_SUPPORT, NUMERIC, CARRIER_TEST
}

internal object WirelessProtocol {
    const val PREFIX = "krfr1 "
    const val MAX_LINE = 12 * 1024 * 1024

    fun encode(write: Parcel.() -> Unit): String {
        val parcel = Parcel.obtain()
        try {
            parcel.write()
            require(parcel.dataSize() <= 8 * 1024 * 1024)
            return PREFIX + Base64.encodeToString(parcel.marshall(), Base64.NO_WRAP)
        } finally {
            parcel.recycle()
        }
    }

    fun <T> decode(line: String, read: Parcel.() -> T): T {
        require(line.startsWith(PREFIX) && line.length <= MAX_LINE)
        val bytes = Base64.decode(line.substring(PREFIX.length), Base64.NO_WRAP)
        val parcel = Parcel.obtain()
        try {
            parcel.unmarshall(bytes, 0, bytes.size)
            parcel.setDataPosition(0)
            return parcel.read()
        } finally {
            parcel.recycle()
        }
    }

    fun <T> call(op: PhoneOp, id: Int, write: Parcel.() -> Unit = {}, read: Parcel.() -> T): T {
        val request = encode { writeInt(op.ordinal); writeInt(id); write() }
        return decode(WirelessLink.exchange(request)) {
            check(readInt() == 1) { "Wireless $op: ${readString()}" }
            read()
        }
    }

    fun dump(service: String, fallback: Boolean = false): String {
        val op = when (service) {
            "isub" -> if (fallback) PhoneOp.ISUB_FALLBACK else PhoneOp.ISUB
            "carrier_config" -> PhoneOp.CARRIERS
            else -> error("Unknown report")
        }
        return call(op, 0) { readString().orEmpty() }
    }

    // Keep multi-megabyte carrier reports in the worker, returning just the verified fields.
    fun overrides(): Map<Int, Map<String, String>> = call(PhoneOp.OVERRIDES, 0) {
        buildMap {
            repeat(readInt().also { require(it in 0..32) }) {
                val slot = readInt()
                put(slot, buildMap {
                    readString()?.let { put("国家码", it) }
                    readString()?.let { put("运营商名称", it) }
                })
            }
        }
    }

    fun reset(id: Int, slot: Int, target: Map<String, String>, retry: Boolean) = call(PhoneOp.RESET, id, {
        writeInt(slot)
        writeString(target["国家码"])
        writeString(target["运营商名称"])
        writeInt(if (retry) 1 else 0)
    }) { ResetWrite.entries[readInt()] }

    fun write(id: Int, config: PersistableBundle): WirelessWrite =
        call(PhoneOp.OVERRIDE, id, { writePersistableBundle(config) }) {
            check(dataAvail() >= 4)
            WirelessWrite.entries[readInt()]
        }

    fun assist(token: String) = call(PhoneOp.RESET_ASSIST, 0, { writeString(token) }) { readInt() == 1 }

    fun sim(id: Int): SubscriptionInfo? = call(PhoneOp.SIM, id) { readTypedObject(SubscriptionInfo.CREATOR) }
    fun brand(id: Int, name: String?) = call(PhoneOp.SET_BRAND, id, { writeString(name) }) { Unit }
}

internal object WirelessWorker {
    private val allowed = setOf(Keys.KEY_SIM_COUNTRY_ISO_OVERRIDE_STRING, Keys.KEY_CARRIER_NAME_OVERRIDE_BOOL,
        Keys.KEY_CARRIER_NAME_STRING, Keys.KEY_FORCE_HOME_NETWORK_BOOL, CarrierReadback.RESOLVER,
        CarrierReadback.DISPLAY_CONDITION)

    fun validateWrite(config: PersistableBundle) {
        require(!config.isEmpty && allowed.containsAll(config.keySet()))
        require(config.containsKey(Keys.KEY_SIM_COUNTRY_ISO_OVERRIDE_STRING) ||
            config.getBoolean(Keys.KEY_CARRIER_NAME_OVERRIDE_BOOL, false) &&
                !config.getString(Keys.KEY_CARRIER_NAME_STRING).isNullOrBlank())
    }

    @JvmStatic
    fun main(args: Array<String>) {
        check(DeviceAccess.inWorker())
        if (android.os.Looper.myLooper() == null) android.os.Looper.prepare()
        HiddenApiBypass.addHiddenApiExemptions("L")
        val input = FileInputStream(FileDescriptor.`in`).bufferedReader()
        val output = FileOutputStream(FileDescriptor.out).bufferedWriter()
        try {
            while (true) {
                val line = input.readLine() ?: break
                if (line.length > WirelessProtocol.MAX_LINE) break
                val response = runCatching { respond(line) }.getOrElse { failure ->
                    WirelessProtocol.encode {
                        writeInt(0)
                        writeString(TelephonyHiddenApi.unwrapCause(failure).javaClass.simpleName)
                    }
                }
                output.write(response)
                output.newLine()
                output.flush()
            }
        } finally {
            exitProcess(0)
        }
    }

    private fun report(service: String): String {
        require(service == "isub" || service == "carrier_config")
        val process = ProcessBuilder("/system/bin/dumpsys", "-t", "4", service).start()
        return try {
            process.inputStream.bufferedReader().use { it.readText() }.also { check(process.waitFor() == 0) }
        } finally {
            process.destroy()
        }
    }

    private fun carrierReport(): String {
        val direct = runCatching { TelephonyDump.read("carrier_config") }.getOrNull()
        return direct?.takeIf { "mOverrideConfigs" in it } ?: report("carrier_config")
    }

    private fun reset(id: Int, request: Parcel): ResetWrite {
        val slot = request.readInt()
        require(slot in 0..1)
        val target = mapOf("国家码" to request.readString().orEmpty(),
            "运营商名称" to request.readString().orEmpty())
        val retry = request.readInt() == 1
        val persistent = runCatching { WirelessReset.clearPersistent(carrierReport(), slot, target, retry) }
            .getOrDefault(false)
        val sim = runCatching { SubscriptionHiddenApi.getActiveSubscriptionInfo(id) as? SubscriptionInfo }.getOrNull()
        if (sim != null) {
            check(sim.simSlotIndex == slot && sim.subscriptionId == id) { "SIM changed" }
        } else if (persistent) {
            val mapping = report("isub").lineSequence().map { it.trim() }
            check(mapping.any { it == "Logical SIM slot $slot: subId=$id" }) { "SIM changed" }
        }
        // A reset is an explicit null, never an empty bundle (which merges with existing keys).
        return ResetWrite.attempt(persistent) { TelephonyHiddenApi.overrideConfig(id, null, persistent) }
    }

    internal fun respond(line: String) = WirelessProtocol.decode(line) {
        val request = this
        val op = PhoneOp.entries[readInt()]
        val id = readInt()
        require(id >= 0)
        WirelessProtocol.encode {
            writeInt(1)
            when (op) {
                PhoneOp.CHECK -> {
                    check(TelephonyHiddenApi.getCarrierConfigLoaderOrNull() != null)
                    writeInt(Process.myUid())
                }
                PhoneOp.ISUB -> writeString(TelephonyDump.read("isub"))
                PhoneOp.ISUB_FALLBACK -> writeString(report("isub"))
                PhoneOp.CARRIERS -> writeString(report("carrier_config"))
                PhoneOp.OVERRIDES -> {
                    val slots = WirelessReset.read(carrierReport()).takeIf { it.isNotEmpty() }
                        ?: WirelessReset.read(report("carrier_config"))
                    writeInt(slots.size)
                    slots.forEach { (slot, values) ->
                        writeInt(slot)
                        writeString(values["国家码"])
                        writeString(values["运营商名称"])
                    }
                }
                PhoneOp.SIM -> writeTypedObject(SubscriptionHiddenApi.getActiveSubscriptionInfo(id) as? SubscriptionInfo, 0)
                PhoneOp.CONFIG -> writePersistableBundle(TelephonyHiddenApi.getConfigForSubId(id))
                PhoneOp.RESET -> writeInt(reset(id, request).ordinal)
                PhoneOp.RESET_ASSIST -> writeInt(if (WirelessResetBridge.launch(requireNotNull(request.readString()))) 1 else 0)
                PhoneOp.CARRIER_TEST -> {
                    check(!com.github.krfr.BuildConfig.OSS && DeviceAccess.inWorker())
                    AdvancedOverride.testNumeric(id, request.readInt(), requireNotNull(request.readString()),
                        requireNotNull(request.readString()), requireNotNull(request.readString()))
                }
                PhoneOp.NUMERIC -> {
                    check(Process.myUid() == 0 && !com.github.krfr.BuildConfig.OSS)
                    RootBackend.numeric(id, request.readInt(), request.readString().orEmpty(), request.readString().orEmpty())
                }
                PhoneOp.APP_SUPPORT -> writeInt(AppSupport.run(id, request.readInt(), request.readInt()))
                PhoneOp.OVERRIDE -> {
                    val config = request.readPersistableBundle()
                    if (config != null) validateWrite(config)
                    writeInt(WirelessWrite.attempt { TelephonyHiddenApi.overrideConfig(id, config, false) }.ordinal)
                }
                PhoneOp.LABEL -> writeInt(if (SubscriptionHiddenApi.setSimDisplayName(id, request.readString())) 1 else 0)
                PhoneOp.AUTO_LABEL -> SubscriptionHiddenApi.writeAutomaticLabel(id, requireNotNull(request.readString()), request.readInt())
                PhoneOp.BRAND -> writeString(SubscriptionHiddenApi.readOperatorBrand(id))
                PhoneOp.SET_BRAND -> SubscriptionHiddenApi.applyWirelessBrand(id, request.readString())
                PhoneOp.NOTIFY -> SubscriptionHiddenApi.notifyConfigChangedForSubId(id)
                PhoneOp.NETWORK -> writeString(SimStatusReader.readNetworkType(id))
                PhoneOp.SIGNAL -> {
                    val (level, dbm) = SimStatusReader.readSignal(id)
                    writeInt(level)
                    writeInt(dbm)
                }
            }
        }
    }
}
