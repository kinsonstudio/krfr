package com.github.krfr.manager

/** Wireless reset must account for the persistent table even when the session table is empty. */
internal object WirelessReset {
    private val slotHeader = Regex("""^Phone Id\s*=\s*(\d+)\s*$""")
    private const val ISO = "sim_country_iso_override_string"
    private const val NAME = "carrier_name_string"
    private const val OVERRIDE = "carrier_name_override_bool"
    private const val HOME = "force_home_network_bool"
    private val ownedKeys = setOf(ISO, NAME, OVERRIDE, HOME, CarrierReadback.RESOLVER, CarrierReadback.DISPLAY_CONDITION)

    // Only a complete dump section ending at a known boundary can authorize persistent cleanup.
    private fun sections(output: String, section: String = "mPersistentOverrideConfigs"): Map<Int, Map<String, String>> {
        val result = mutableMapOf<Int, Map<String, String>>()
        var slot: Int? = null
        var fields: MutableMap<String, String>? = null
        fun finish() {
            val id = slot
            val values = fields
            if (id != null && values != null) result[id] = values
            fields = null
        }
        for (raw in output.lineSequence()) {
            val line = raw.trim()
            val header = slotHeader.matchEntire(line)
            when {
                header != null -> {
                    finish()
                    slot = header.groupValues[1].toIntOrNull()
                }
                line.startsWith(section) -> {
                    val tail = line.substringAfter(':', "?").trim()
                    fields = if (tail.isBlank()) linkedMapOf() else null
                    if (tail == "null" || tail == "{}") slot?.let { result[it] = emptyMap() }
                }
                fields == null || line.isEmpty() -> continue
                line.startsWith("mOverrideConfigs") || line.startsWith("mPersistentOverrideConfigs") ||
                    line.startsWith("mNoSimConfig") ||
                    line.startsWith("mNumPhones=") -> finish()
                " = " in line -> {
                    val key = line.substringBefore(" = ").trim()
                    if (fields?.put(key, line.substringAfter(" = ").trim()) != null) fields = null
                }
                else -> fields = null
            }
        }
        return result
    }

    private fun config(fields: Map<String, String>): Map<String, String> = CarrierReadback.normalize(buildMap {
        fields[ISO]?.let { put("国家码", it) }
        if (fields[OVERRIDE] == "true") fields[NAME]?.let { put("运营商名称", it) }
    })

    fun read(output: String): Map<Int, Map<String, String>> {
        val current = CarrierReadback.overrides(output).toMutableMap()
        for ((slot, fields) in sections(output)) {
            val stored = config(fields)
            if (stored.isNotEmpty()) current[slot] = stored + current[slot].orEmpty()
        }
        return current
    }

    fun clearPersistent(output: String, slot: Int, target: Map<String, String>, retry: Boolean = false): Boolean {
        val stored = sections(output)[slot] ?: return false
        val active = sections(output, "mOverrideConfigs")[slot] ?: return false
        if (!ownedKeys.containsAll(active.keys)) return false
        val raw = stored.ifEmpty { if (retry) active else return false }
        if (raw.isEmpty() || !ownedKeys.containsAll(raw.keys)) return false
        val goal = CarrierReadback.normalize(target)
        if (goal.isEmpty() || config(raw) != goal) return false
        if (NAME in raw || OVERRIDE in raw) {
            if (raw[OVERRIDE] != "true" || raw[HOME] != "true" || raw[NAME].isNullOrBlank()) return false
        }
        if (HOME in raw && (raw[HOME] != "true" || NAME !in raw)) return false
        if (CarrierReadback.RESOLVER in raw || CarrierReadback.DISPLAY_CONDITION in raw) {
            if (raw[CarrierReadback.RESOLVER] != "true" ||
                raw[CarrierReadback.DISPLAY_CONDITION] != CarrierReadback.SHOW_SPN.toString()) return false
        }
        val session = CarrierReadback.overrides(output)[slot] ?: return false
        return session.isEmpty() || session == goal
    }

    /** Never resend a reset against a changed subscription or a newer override. */
    fun mayRetry(slot: Int, liveSlot: Int?, previous: Map<String, String>, live: Map<String, String>?) =
        slot == liveSlot && previous.isNotEmpty() && CarrierReadback.matches(live, previous)
}

/** A denial from the write itself is different from failure to inspect a subscription. */
internal enum class ResetWrite(val persistent: Boolean, val denied: Boolean) {
    SESSION(false, false), PERSISTENT(true, false), DENIED_SESSION(false, true), DENIED_PERSISTENT(true, true);

    companion object {
        fun attempt(persistent: Boolean, write: () -> Unit): ResetWrite = try {
            write()
            if (persistent) PERSISTENT else SESSION
        } catch (_: SecurityException) {
            if (persistent) DENIED_PERSISTENT else DENIED_SESSION
        }
    }
}

/** Only an outstanding in-process reset can be consumed, once, by this APK's instrumentation. */
internal class ResetTicket(val subId: Int, val slot: Int, val persistent: Boolean, private val started: Long) {
    val token = java.util.UUID.randomUUID().toString()
    @Volatile var submitted = false
    private var used = false

    @Synchronized
    fun claim(value: String?, now: Long, currentSlot: Int, cancelled: Boolean): Boolean {
        if (used || value != token || now - started !in 0L..8000L || cancelled ||
            slot !in 0..1 || subId < 0 || slot != currentSlot) return false
        used = true
        return true
    }
}
