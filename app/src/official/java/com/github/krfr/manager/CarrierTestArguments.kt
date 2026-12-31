package com.github.krfr.manager

/** ITelephony on Android 10+ takes a subscription, MCC/MNC, then SIM test fields.
 * Keep IMSI, ICCID, GIDs, PNN, privilege rules and APN unset. AOSP also writes the SPN property.
 */
internal fun carrierTestArguments(count: Int, subId: Int, numeric: String, spn: String): Array<Any?> {
    require(count in 9..10 && subId >= 0 && validNumeric(numeric) && spn.length <= 256)
    return arrayOfNulls<Any>(count).apply {
        this[0] = subId
        this[1] = numeric
        this[7] = spn
    }
}
