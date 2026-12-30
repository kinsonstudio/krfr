package com.github.krfr.manager

import com.github.krfr.data.PresetCarriers
import com.github.krfr.model.SimCardInfo

/** Fully specified target shown before the user initiates a one-tap write. */
internal data class AutoTarget(val country: String, val name: String) {
    val fields get() = mapOf("国家码" to country.lowercase(), "运营商名称" to name)

    fun score(card: SimCardInfo) = Coverage.score(card.copy(savedTarget = fields))

    fun matches(card: SimCardInfo) = card.confirmedTable &&
        CarrierReadback.matches(card.currentConfig, fields)

    companion object {
        fun resolve(region: String, name: String, incompleteCustom: Boolean = false): AutoTarget? {
            if (incompleteCustom) return null
            val country = region.trim().uppercase().ifEmpty { "US" }
            if (!country.matches(Regex("[A-Z]{2}")) || country == "CN") return null
            val carrier = name.trim().ifEmpty {
                if (country == "US") return AutoTarget("US", "T-Mobile USA")
                PresetCarriers.presets.firstOrNull { it.region == country }?.displayName ?: return null
            }
            return AutoTarget(country, carrier)
        }
    }
}

internal enum class CoverageStep { CONFIG, BRAND, LABEL, REGION }

/** Each channel is attempted at most once, always against fresh data for the same subscription. */
internal fun maximizeCoverage(
    selected: SimCardInfo,
    target: AutoTarget,
    read: () -> SimCardInfo?,
    apply: (CoverageStep, SimCardInfo) -> Unit
): SimCardInfo {
    fun checked(): SimCardInfo {
        val live = read()
        check(live != null && live.slot == selected.slot && live.subId == selected.subId &&
            live.subId >= 0) { "SIM changed" }
        return live
    }
    var card = checked()
    check(card.currentConfig == selected.currentConfig && card.savedTarget == selected.savedTarget) {
        "SIM configuration changed"
    }
    if (!target.matches(card) || card.savedTarget != target.fields) {
        apply(CoverageStep.CONFIG, card)
        card = checked()
    }
    for (step in listOf(CoverageStep.REGION, CoverageStep.BRAND, CoverageStep.LABEL)) {
        if (!target.matches(card) || card.savedTarget != target.fields || target.score(card) == 100) break
        val needed = when (step) {
            CoverageStep.REGION -> !target.country.equals(card.systemIso, true)
            CoverageStep.BRAND -> card.systemSpn != target.name || card.systemCarrier != target.name
            CoverageStep.LABEL -> card.systemDisplay != target.name
            else -> false
        }
        if (!needed) continue
        apply(step, card)
        card = checked()
    }
    return card
}
