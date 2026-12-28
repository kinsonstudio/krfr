package com.github.krfr.manager

/** Unknown (null) must never confirm a reset. A partial OEM dump can omit the whole section. */
internal object CarrierReadback {
    const val RESOLVER = "enable_carrier_display_name_resolver_bool"
    const val DISPLAY_CONDITION = "spn_display_condition_override_int"
    // IccRecords.CARRIER_NAME_DISPLAY_CONDITION_BITMASK_SPN, not the legacy SST display bit.
    const val SHOW_SPN = 2

    fun supportsResolver(api: Int, keys: Set<String>) =
        api >= 34 && RESOLVER in keys && DISPLAY_CONDITION in keys

    private val phone = Regex("""^Phone Id\s*=\s*(\d+)""")
    private val name = Regex("""\bcarrierName=(.*?)(?=\s+\w+=|]|$)""")
    private val display = Regex("""\bdisplayName=(.*?)(?=\s+\w+=|]|$)""")

    fun subscriptionName(line: String): String? =
        sequenceOf(name, display).mapNotNull { it.find(line)?.groupValues?.get(1)?.trim() }
            .firstOrNull { it.isNotEmpty() && it != "null" }

    fun normalize(values: Map<String, String>) = values.filterValues { it.isNotBlank() }
        .mapValues { (key, value) -> if (key == "国家码") value.trim().lowercase() else value.trim() }

    fun merged(values: Map<String, String>, savedName: String?): Map<String, String> =
        normalize(values).filter { (key, value) -> key != "运营商名称" || savedName == value }

    fun matches(actual: Map<String, String>?, expected: Map<String, String>) =
        actual != null && normalize(actual) == normalize(expected)

    fun overrides(output: String): Map<Int, Map<String, String>> {
        val result = mutableMapOf<Int, Map<String, String>>()
        var slot: Int? = null
        var reading = false
        val fields = mutableMapOf<String, String>()
        var emptyHeader = false
        fun finish(boundary: Boolean = false) {
            // AOSP overrideConfig(null) leaves an empty PersistableBundle. Its dump has
            // no keys at all. Require a following section (never accept a truncated EOF).
            if (reading && emptyHeader && boundary && fields.isEmpty()) {
                slot?.let { result[it] = emptyMap() }
            }
            emptyHeader = false
            val id = slot ?: return
            if (reading && fields.isNotEmpty()) {
                val values = mutableMapOf<String, String>()
                fields["sim_country_iso_override_string"]?.let { values["国家码"] = it }
                if (fields["carrier_name_override_bool"] == "true") {
                    fields["carrier_name_string"]?.let { values["运营商名称"] = it }
                }
                if (fields["carrier_name_override_bool"] != "true" || "运营商名称" in values) {
                    result[id] = normalize(values)
                }
            }
            reading = false
            fields.clear()
        }
        for (raw in output.lineSequence()) {
            val line = raw.trim()
            val header = phone.find(line)
            if (header != null) {
                finish(boundary = true)
                slot = header.groupValues[1].toIntOrNull()
            } else if (line.startsWith("mOverrideConfigs")) {
                finish()
                if (line.endsWith("null") || line.endsWith("{}")) {
                    slot?.let { result[it] = emptyMap() }
                } else {
                    reading = true
                    emptyHeader = line.substringAfter(":", "?").isBlank()
                }
            } else if (reading) {
                when {
                    line.isEmpty() -> continue
                    " = " in raw -> fields[raw.substringBefore(" = ").trim()] = raw.substringAfter(" = ").trim()
                    line.startsWith("mNoSimConfig") || line.startsWith("mNumPhones=") ||
                        line.startsWith("mPersistentOverrideConfigs") -> finish(boundary = true)
                    else -> finish()
                }
            }
        }
        finish()
        return result
    }
}

internal data class SystemNames(
    val carrier: String?,
    val display: String?,
    val spn: String?,
    val brand: String?,
    val network: String?
) {
    // Network operator (PLMN) may legitimately differ while roaming.
    fun matches(expected: String) = carrier == expected && display == expected &&
        spn == expected && (brand == null || brand == expected)

    fun cleared(previous: String) = carrier != null && display != null && spn != null &&
        previous !in listOf(carrier, display, spn, brand)
}

/** An empty user label is normally replaced with the default SPN or a slot name. */
internal fun labelWasReset(before: String?, current: String?, carrier: String?, spn: String?): Boolean {
    if (current == null) return false
    return current.isBlank() || current == carrier || current == spn ||
        (!before.isNullOrBlank() && current != before)
}
