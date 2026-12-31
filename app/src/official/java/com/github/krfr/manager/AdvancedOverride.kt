package com.github.krfr.manager

import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.util.AtomicFile
import com.github.krfr.R
import com.github.krfr.data.LanguageManager
import org.json.JSONObject
import java.io.File

/** A per-subscription recovery journal, excluded from device transfer and cloud backup. */
internal object AdvancedOverride {
    val carrierTestAvailable: Boolean by lazy {
        Build.VERSION.SDK_INT >= 30 && runCatching {
            Class.forName("android.os.SystemProperties")
                .getMethod("getBoolean", String::class.java, Boolean::class.javaPrimitiveType)
                .invoke(null, "ro.debuggable", false) == true
        }.getOrDefault(false)
    }

    private fun file(ctx: Context, id: Int) = AtomicFile(File(ctx.noBackupFilesDir, "advanced-$id.json"))
    fun pending(ctx: Context, id: Int) = file(ctx, id).baseFile.exists()

    private fun checkCard(id: Int, slot: Int) {
        if (OperationState.wasCancelled() || Thread.currentThread().isInterrupted) throw InterruptedException()
        check(id >= 0 && slot in 0..1 && SubscriptionManager.getSlotIndex(id) == slot)
    }

    // Capture before standard coverage changes the reported SIM name. Each SIM has its own snapshot.
    fun capture(ctx: Context, id: Int, slot: Int, plan: AdvancedPlan): OriginalOperator {
        checkCard(id, slot)
        val tm = ctx.getSystemService(TelephonyManager::class.java).createForSubscriptionId(id)
        val original = OriginalOperator(tm.simOperator.orEmpty(), tm.simOperatorName.orEmpty())
        check(Build.VERSION.SDK_INT >= 29 && validNumeric(original.numeric) &&
            (if (plan.useRoot) WirelessLink.root.value else DeviceAccess.ready()) &&
            (plan.useRoot || original.spn.length <= 256)) {
            LanguageManager.applyLocale(ctx).getString(R.string.adv_unavailable)
        }
        return original
    }

    // Called either through the existing Shizuku binder wrapper or inside the local ADB worker.
    fun testNumeric(id: Int, slot: Int, expected: String, value: String, spn: String) {
        require(validNumeric(expected) && validNumeric(value) && spn.length <= 256)
        check(DeviceAccess.inWorker() || ShizukuHelper.hasPermission())
        checkCard(id, slot)
        val phone = checkNotNull(SubscriptionHiddenApi.getITelephony())
        val type = Class.forName("com.android.internal.telephony.ITelephony")
        val setter = type.methods.filter { it.name == "setCarrierTestOverride" &&
            it.parameterCount in 9..10 && it.parameterTypes.first() == Int::class.javaPrimitiveType &&
            it.parameterTypes.drop(1).all { arg -> arg == String::class.java }
        }.maxByOrNull { it.parameterCount } ?: throw NoSuchMethodException("setCarrierTestOverride")
        val tm = TelephonyManager::class.java
        val manager = tm.getMethod("getDefault").invoke(null)
        check(tm.getMethod("getSimOperatorNumericForPhone", Int::class.javaPrimitiveType)
            .invoke(manager, slot) == expected)
        checkCard(id, slot)
        setter.invoke(phone, *carrierTestArguments(setter.parameterCount, id, value, spn))
    }

    private fun numeric(id: Int, slot: Int, from: String, to: String, root: Boolean, spn: String) {
        checkCard(id, slot)
        if (!root && !WirelessLink.active) {
            testNumeric(id, slot, from, to, spn)
            return
        }
        if (root) check(WirelessLink.root.value)
        WirelessProtocol.call(if (root) PhoneOp.NUMERIC else PhoneOp.CARRIER_TEST, id, {
            writeInt(slot)
            writeString(from)
            writeString(to)
            if (!root) writeString(spn)
        }) { Unit }
    }

    // AOSP registers this receiver only on debuggable system builds.
    private fun carrier(ctx: Context, id: Int, slot: Int, cid: Int, name: String) {
        checkCard(id, slot)
        check(carrierTestAvailable && cid > 0 && name.isNotBlank())
        ctx.sendBroadcast(Intent("com.android.internal.telephony.ACTION_TEST_OVERRIDE_CARRIER_ID")
            .setPackage("com.android.phone").putExtra("sub_id", id)
            .putExtra("override_carrier_id", cid).putExtra("override_carrier_name", name)
            .putExtra("override_specific_carrier_name", name))
    }

    private fun confirmed(id: Int, slot: Int, read: () -> Boolean): Boolean {
        var previous = false
        repeat(10) {
            checkCard(id, slot)
            val match = read()
            if (previous && match) return true
            previous = match
            Thread.sleep(220)
        }
        return false
    }

    private fun save(ctx: Context, id: Int, data: JSONObject) {
        val journal = file(ctx, id)
        val stream = journal.startWrite()
        try {
            stream.write(data.toString().toByteArray())
            journal.finishWrite(stream)
        } catch (error: Throwable) {
            journal.failWrite(stream)
            throw error
        }
        check(JSONObject(String(journal.readFully())).getInt("id") == id)
    }

    @Synchronized
    fun apply(ctx: Context, id: Int, slot: Int, plan: AdvancedPlan, name: String, original: OriginalOperator): String {
        val strings = LanguageManager.applyLocale(ctx)
        checkCard(id, slot)
        check(!pending(ctx, id)) { strings.getString(R.string.adv_reset_first) }
        val tm = ctx.getSystemService(TelephonyManager::class.java).createForSubscriptionId(id)
        val old = tm.simOperator.orEmpty()
        check(validNumeric(old) && old == original.numeric &&
            (if (plan.useRoot) WirelessLink.root.value else DeviceAccess.ready() && name.length <= 256)) { strings.getString(R.string.adv_unavailable) }
        val cid = plan.carrierId
        val data = JSONObject().put("id", id).put("slot", slot).put("original", old).put("target", plan.numeric)
            .put("root", plan.useRoot).put("spn", original.spn)
        if (cid != null) {
            check(carrierTestAvailable)
            val previous = tm.simCarrierId
            val originalName = tm.simCarrierIdName?.toString().orEmpty()
            // The test receiver also changes the specific and MNO identities. Avoid losing MVNO data.
            check(previous > 0 && originalName.isNotBlank() && tm.simSpecificCarrierId == previous &&
                tm.simSpecificCarrierIdName?.toString() == originalName &&
                tm.carrierIdFromSimMccMnc == previous) { strings.getString(R.string.adv_unavailable) }
            data.put("fromId", previous).put("toId", cid).put("fromName", originalName)
        }
        if (old != plan.numeric || (cid != null && cid != data.getInt("fromId"))) save(ctx, id, data)
        if (old != plan.numeric) {
            try {
                numeric(id, slot, old, plan.numeric, plan.useRoot, name)
            } catch (e: InterruptedException) {
                throw e
            } catch (e: Exception) {
                LogStore.w("SIM ${slot + 1} · MCC/MNC · ${TelephonyHiddenApi.unwrapCause(e).javaClass.simpleName}")
                // A lost acknowledgement can follow a successful write. Read it back before reporting.
            }
        }
        val numberOk = confirmed(id, slot) { tm.simOperator == plan.numeric }
        if (numberOk && cid != null && cid != data.getInt("fromId") && tm.simCarrierId == data.getInt("fromId")) {
            check(tm.simOperator == plan.numeric && tm.simSpecificCarrierId == data.getInt("fromId"))
            carrier(ctx, id, slot, cid, name)
        }
        val idOk = cid == null || confirmed(id, slot) { tm.simCarrierId == cid && tm.simSpecificCarrierId == cid }
        val live = tm.simOperator.orEmpty()
        val liveId = if (cid == null) null else tm.simCarrierId
        val cidText = if (cid == null) "" else " · Carrier ID " + liveId + if (idOk && liveId == cid) " ✓" else " ?"
        val warning = if (numberOk && live == plan.numeric && idOk && liveId == cid) ""
            else "\n" + strings.getString(if (!numberOk) R.string.adv_denied else R.string.adv_partial)
        LogStore.i("SIM ${slot + 1} · MCC/MNC verified=${numberOk && live == plan.numeric} · Carrier ID=${if (cid == null) "skip" else idOk}")
        return "MCC/MNC " + live.ifBlank { "?" } + (if (numberOk && live == plan.numeric) " ✓" else " ?") + cidText + warning
    }

    @Synchronized
    fun restore(ctx: Context, id: Int) {
        if (!pending(ctx, id)) return
        val journal = file(ctx, id)
        val data = JSONObject(String(journal.readFully()))
        val slot = data.getInt("slot")
        check(data.getInt("id") == id)
        checkCard(id, slot)
        val tm = ctx.getSystemService(TelephonyManager::class.java).createForSubscriptionId(id)
        val original = data.getString("original")
        val target = data.getString("target")
        val step = restoreStep(tm.simOperator, original, target)
        check(step != RestoreStep.CONFLICT)
        // 2.6.1 journals predate the test interface and always used the root property writer.
        if (step == RestoreStep.RESTORE) {
            val root = if (data.has("root")) data.getBoolean("root") else true
            val spn = if (root) "" else data.getString("spn")
            try {
                numeric(id, slot, target, original, root, spn)
            } catch (e: InterruptedException) {
                throw e
            } catch (e: Exception) {
                // A lost reply can follow a completed restore. Keep the journal unless verified.
                LogStore.w("SIM ${slot + 1} · MCC/MNC reset · ${TelephonyHiddenApi.unwrapCause(e).javaClass.simpleName}")
            }
        }
        check(confirmed(id, slot) { tm.simOperator == original })
        if (data.has("fromId")) {
            val from = data.getInt("fromId")
            val to = data.getInt("toId")
            when (restoreStep(tm.simCarrierId, from, to)) {
                RestoreStep.RESTORE -> {
                    check(tm.simSpecificCarrierId == to)
                    carrier(ctx, id, slot, from, data.getString("fromName"))
                }
                RestoreStep.DONE -> Unit
                RestoreStep.CONFLICT -> error("Carrier ID changed")
            }
            check(confirmed(id, slot) { tm.simCarrierId == from && tm.simSpecificCarrierId == from &&
                tm.simOperator == original })
        }
        journal.delete()
        check(!pending(ctx, id))
        LogStore.i("SIM ${slot + 1} · advanced restore verified")
    }
}
