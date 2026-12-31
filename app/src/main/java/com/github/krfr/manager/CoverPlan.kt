package com.github.krfr.manager

import com.github.krfr.model.SimCardInfo

internal fun validNumeric(value: String) = value.length in 5..6 &&
    value.all { it in '0'..'9' } && !value.startsWith("000")

internal data class OriginalOperator(val numeric: String, val spn: String)

internal data class AdvancedPlan(val numeric: String, val carrierId: Int?, val useRoot: Boolean = false) {
    init {
        require(validNumeric(numeric))
        require(carrierId == null || carrierId > 0)
    }
}

internal enum class RestoreStep { DONE, RESTORE, CONFLICT }
internal fun <T> restoreStep(live: T?, original: T, applied: T) = when (live) {
    original -> RestoreStep.DONE
    applied -> RestoreStep.RESTORE
    else -> RestoreStep.CONFLICT
}

internal fun batchCards(cards: List<SimCardInfo>, live: List<SimCardInfo>): List<SimCardInfo> {
    require(cards.size in 1..2 && cards.map { it.slot }.distinct().size == cards.size &&
        cards.map { it.subId }.distinct().size == cards.size)
    return cards.sortedBy { it.slot }.onEach { expected ->
        val now = live.singleOrNull { it.slot == expected.slot }
        check(expected.slot in 1..2 && expected.subId >= 0 && now?.subId == expected.subId &&
            now.currentConfig == expected.currentConfig && now.savedTarget == expected.savedTarget) {
            "SIM changed"
        }
    }
}
