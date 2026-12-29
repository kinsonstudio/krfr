package com.github.krfr.manager

/** Only an explicit failure of the setter permits a second route. Transport errors are ambiguous. */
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
