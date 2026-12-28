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
        fun finish() {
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
                finish()
                slot = header.groupValues[1].toIntOrNull()
            } else if (line.startsWith("mOverrideConfigs")) {
                finish()
                if (line.endsWith("null") || line.endsWith("{}")) {
                    slot?.let { result[it] = emptyMap() }
                } else reading = true
            } else if (reading) {
                when {
                    line.isEmpty() -> continue
                    " = " in line -> fields[line.substringBefore(" = ")] = line.substringAfter(" = ")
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
