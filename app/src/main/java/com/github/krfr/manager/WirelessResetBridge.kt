package com.github.krfr.manager

import android.Manifest
import android.app.Instrumentation
import android.app.UiAutomation
import android.os.Build
import android.os.SystemClock
import android.telephony.SubscriptionManager
import com.github.krfr.BuildConfig
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Same-process, no-restart fallback for a user-requested reset. Never accepts a config or a subId over am. */
internal object WirelessResetBridge {
    const val ARG = "krfr_reset_ticket"
    private val pending = AtomicReference<ResetTicket?>()

    fun submit(id: Int, slot: Int, persistent: Boolean, send: (String) -> Boolean): Boolean {
        val ticket = ResetTicket(id, slot, persistent, SystemClock.elapsedRealtime())
        check(pending.compareAndSet(null, ticket))
        return try {
            send(ticket.token) && ticket.submitted
        } finally {
            pending.compareAndSet(ticket, null)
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
        val ticket = pending.get() ?: return false
        if (Build.VERSION.SDK_INT < 30 || token != ticket.token) return false
        val flags = if (Build.VERSION.SDK_INT >= 31) UiAutomation.FLAG_DONT_USE_ACCESSIBILITY
            else UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES
        val automation = instrumentation.getUiAutomation(flags) ?: return false
        try {
            automation.adoptShellPermissionIdentity(Manifest.permission.MODIFY_PHONE_STATE)
            if (pending.get() !== ticket || !ticket.claim(token, SystemClock.elapsedRealtime(),
                    SubscriptionManager.getSlotIndex(ticket.subId), OperationState.wasCancelled())) return false
            DelegatedCarrierConfigOverride.resetWithAdoptedPermission(
                instrumentation.targetContext, ticket.subId, ticket.persistent)
            ticket.submitted = true
            return true
        } finally {
            automation.dropShellPermissionIdentity()
        }
    }
}
