package com.github.krfr.manager

import android.Manifest
import android.app.Instrumentation
import android.app.UiAutomation
import android.os.Build
import android.os.PersistableBundle
import android.os.SystemClock
import android.telephony.SubscriptionManager
import com.github.krfr.BuildConfig
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** The reset and write paths share one in-process ticket. The external intent only carries a nonce. */
internal object WirelessResetBridge {
    const val ARG = "krfr_reset_ticket"
    private data class Pending(val ticket: ResetTicket, val config: PersistableBundle?)
    private val pending = AtomicReference<Pending?>()

    fun submit(id: Int, slot: Int, persistent: Boolean, send: (String) -> Boolean,
               config: PersistableBundle? = null): Boolean {
        // Only reset can request persistent cleanup. Changes always remain session-only.
        require(config == null || !persistent)
        val snapshot = config?.let { PersistableBundle(it).also(WirelessWorker::validateWrite) }
        val ticket = ResetTicket(id, slot, persistent, SystemClock.elapsedRealtime())
        val request = Pending(ticket, snapshot)
        check(pending.compareAndSet(null, request))
        return try {
            send(ticket.token) && ticket.submitted
        } finally {
            pending.compareAndSet(request, null)
        }
    }

    // Runs in the already-authorized local ADB worker. No generic commands or external components.
    fun launch(token: String): Boolean {
        require(token.length == 36 && java.util.UUID.fromString(token).toString() == token)
        val component = BuildConfig.APPLICATION_ID + "/" + PrivilegedCarrierConfigInstrumentation::class.java.name
        val process = ProcessBuilder("/system/bin/am", "instrument", "-w", "--no-restart", "--user", "current",
            "-e", ARG, token, component).redirectErrorStream(true).start()
        return try {
            process.waitFor(9, TimeUnit.SECONDS) && process.exitValue() == 0
        } finally {
            if (process.isAlive) process.destroyForcibly()
            process.inputStream.close()
        }
    }

    fun perform(instrumentation: Instrumentation, token: String?): Boolean {
        val request = pending.get() ?: return false
        val ticket = request.ticket
        if (Build.VERSION.SDK_INT < 30 || token != ticket.token) return false
        val flags = if (Build.VERSION.SDK_INT >= 31) UiAutomation.FLAG_DONT_USE_ACCESSIBILITY
            else UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES
        val automation = instrumentation.getUiAutomation(flags) ?: return false
        try {
            automation.adoptShellPermissionIdentity(Manifest.permission.MODIFY_PHONE_STATE)
            if (pending.get() !== request || !WirelessLink.active || !ticket.claim(token, SystemClock.elapsedRealtime(),
                    SubscriptionManager.getSlotIndex(ticket.subId), OperationState.wasCancelled())) return false
            DelegatedCarrierConfigOverride.applyWithAdoptedPermission(
                instrumentation.targetContext, ticket.subId, request.config, ticket.persistent)
            ticket.submitted = true
            return true
        } finally {
            automation.dropShellPermissionIdentity()
        }
    }
}
