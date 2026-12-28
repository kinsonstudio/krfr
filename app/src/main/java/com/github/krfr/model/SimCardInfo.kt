package com.github.krfr.model

data class SimCardInfo(
    val slot: Int,
    val subId: Int,
    val carrierName: String,
    val currentConfig: Map<String, String> = emptyMap(),
    val systemCarrier: String? = null,
    val systemDisplay: String? = null,
    val systemSpn: String? = null,
    val systemIso: String? = null,
    val savedTarget: Map<String, String> = emptyMap(),
    val confirmedTable: Boolean = false,
    val repairPending: Boolean = false
) 