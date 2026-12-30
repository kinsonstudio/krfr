package com.github.krfr.manager

/** Transport errors are ambiguous and must propagate without a retry. */
internal enum class WirelessWrite {
    SUBMITTED, DENIED, NO_METHOD;

    companion object {
        fun attempt(write: () -> Unit): WirelessWrite = try {
            write()
            SUBMITTED
        } catch (_: SecurityException) {
            DENIED
        } catch (_: NoSuchMethodException) {
            NO_METHOD
        }
    }
}

internal enum class WriteDecision { VERIFY, ASSIST, STOP }

/** A fresh SIM may have an empty override table. A missing table is different. */
internal fun decideWirelessWrite(
    slot: Int, liveSlot: Int?, previous: Map<String, String>?, current: Map<String, String>?,
    target: Map<String, String>
): WriteDecision = when {
    slot !in 0..1 || slot != liveSlot || current == null || target.isEmpty() -> WriteDecision.STOP
    CarrierReadback.matches(current, target) -> WriteDecision.VERIFY
    previous != null && CarrierReadback.matches(current, previous) -> WriteDecision.ASSIST
    else -> WriteDecision.STOP
}

internal class WriteConfirmation(private val target: Map<String, String>) {
    private var consecutive = 0
    fun accept(value: Map<String, String>?): Boolean {
        consecutive = if (target.isNotEmpty() && CarrierReadback.matches(value, target)) consecutive + 1 else 0
        return consecutive >= 2
    }
}

/** Extend polling once for a slow submission to a previously empty table. */
internal class EmptyWriteWatch(direct: WirelessWrite, previous: Map<String, String>?) {
    companion object { const val SLOW_TIMEOUT_MS = 30000L }
    private var allowed = direct == WirelessWrite.SUBMITTED && previous?.isEmpty() == true
    private var reads = 0
    fun observe(table: Map<String, String>?) {
        if (table == null || table.isNotEmpty()) allowed = false
        reads++
    }
    fun extendOnce(elapsedMs: Long): Boolean {
        if (!allowed || elapsedMs < 6000L || reads < 3) return false
        allowed = false
        return true
    }
}
