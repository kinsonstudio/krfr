package com.github.krfr.ui.screens

import com.github.krfr.data.CountryPresets
import com.github.krfr.data.PresetCarriers
import com.github.krfr.model.SimCardInfo

internal data class SlotFormDraft(
    val countryCode: String,
    val customCountryCode: String,
    val isCustomCountryCode: Boolean,
    val carrier: PresetCarriers.CarrierPreset?,
    val customCarrierName: String
)

internal fun draftFromSimConfig(sim: SimCardInfo): SlotFormDraft {
    val countryCode = sim.currentConfig["国家码"]?.trim()?.uppercase().orEmpty()
    val carrierName = sim.currentConfig["运营商名称"]?.trim().orEmpty()
    if (countryCode.isEmpty() && carrierName.isEmpty()) {
        return SlotFormDraft("", "", false, null, "")
    }
    val knownCountry = CountryPresets.countries.any { it.code.equals(countryCode, ignoreCase = true) }
    val matched = PresetCarriers.presets.firstOrNull { preset ->
        carrierName.isNotEmpty() && preset.displayName == carrierName &&
            (countryCode.isEmpty() || preset.region == countryCode)
    }
    val customPreset = PresetCarriers.presets.firstOrNull { it.name == "自定义" }
    return SlotFormDraft(
        countryCode = countryCode,
        customCountryCode = if (countryCode.isNotEmpty() && !knownCountry) countryCode else "",
        isCustomCountryCode = countryCode.isNotEmpty() && !knownCountry,
        carrier = matched ?: if (carrierName.isNotEmpty()) customPreset else null,
        customCarrierName = if (matched == null) carrierName else ""
    )
}

internal fun carrierValue(preset: PresetCarriers.CarrierPreset?, custom: String): String =
    preset?.let { it.displayName.ifEmpty { custom.trim() } }.orEmpty()

// Only edited subscriptions have a draft. Clean fields always follow fresh system data.
internal fun draftFor(sim: SimCardInfo, edits: Map<Int, SlotFormDraft>) =
    edits[sim.subId] ?: draftFromSimConfig(sim)

internal fun SlotFormDraft.changeRegion(code: String, custom: Boolean) = copy(
    countryCode = code,
    isCustomCountryCode = custom,
    customCountryCode = if (custom) code else customCountryCode,
    carrier = carrier?.takeIf { it.region.isEmpty() || it.region == code }
)
