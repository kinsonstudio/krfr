package com.github.krfr.manager

import com.github.krfr.model.SimCardInfo

/** Evidence of the requested override only. Never infer a SIM identity from a display label. */
internal object Coverage {
    const val threshold = 80

    fun score(card: SimCardInfo): Int {
        val goal = card.savedTarget.ifEmpty { card.currentConfig }
        val country = goal["国家码"]?.trim()?.takeIf { it.length == 2 }
        val name = goal["运营商名称"]?.trim()?.takeIf { it.isNotEmpty() }
        if (country.equals("cn", true)) return 0
        var earned = 0
        var possible = 0
        fun check(weight: Int, match: Boolean) {
            possible += weight
            if (match) earned += weight
        }
        if (country != null) {
            check(20, card.currentConfig["国家码"].equals(country, true))
            check(20, card.systemIso.equals(country, true))
        }
        if (name != null) {
            check(15, card.currentConfig["运营商名称"] == name)
            check(15, card.systemSpn == name)
            check(15, card.systemDisplay == name)
            check(15, card.systemCarrier == name)
        }
        return if (possible == 0) 0 else earned * 100 / possible
    }

    fun eligible(card: SimCardInfo): Boolean {
        val region = card.savedTarget["国家码"] ?: return false
        return card.repairPending && card.confirmedTable && card.subId >= 0 &&
            region.length == 2 && region.all { it in 'a'..'z' || it in 'A'..'Z' } &&
            !region.equals("cn", true) && score(card) < threshold &&
            // A newer or externally changed value must never be overwritten by a queued retry.
            card.currentConfig.all { (key, value) -> card.savedTarget[key] == value }
    }
}
