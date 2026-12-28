package com.github.krfr.manager

import android.content.Context
import android.telephony.SubscriptionManager

/** Keep the original label and its source per subscription. Only a direct one-tap request can replace an existing user label. */
internal object SubscriptionLabel {
    data class Label(val text: String, val source: Int)

    fun read(subId: Int): Label? = runCatching {
        val info = SubscriptionHiddenApi.getActiveSubscriptionInfo(subId) ?: return null
        val text = info.javaClass.getMethod("getDisplayName").invoke(info)?.toString()
            ?.takeIf { it.isNotBlank() } ?: return null
        val getter = info.javaClass.methods.firstOrNull {
            it.name in listOf("getDisplayNameSource", "getNameSource") && it.parameterCount == 0
        } ?: return null
        Label(text, (getter.invoke(info) as Number).toInt())
    }.getOrNull()

    fun reconcile(context: Context, subId: Int, before: Label?, target: String?, explicit: Boolean = false) {
        val prefs = context.getSharedPreferences("krfr_labels", Context.MODE_PRIVATE)
        val key = "sub_$subId"
        val owned = prefs.getString(key, null)
        val current = read(subId) ?: return
        val original = if (owned == null) before ?: return else Label(
            prefs.getString("${key}_old", null) ?: return, prefs.getInt("${key}_src", -1)
        )
        val userSource = SubscriptionManager::class.java.getField("NAME_SOURCE_USER_INPUT").getInt(null)
        fun forget() {
            prefs.edit().remove(key).remove("${key}_old").remove("${key}_src").apply()
        }
        // A subsequent reset can restore a user label only if it still equals our saved value.
        if (current.source == userSource && owned == null && !explicit) return
        if (current.source != original.source ||
            current.text !in listOf(owned, original.text, target)) {
            if (owned != null) forget()
            return
        }
        if (target == null && owned == null) return
        val desired = target ?: original.text
        if (current.text != desired) {
            if (target != null) {
                check(prefs.edit().putString(key, target).putString("${key}_old", original.text)
                    .putInt("${key}_src", original.source).commit())
            }
            SubscriptionHiddenApi.writeAutomaticLabel(subId, desired, original.source)
        }
        if (target == null && read(subId)?.text == original.text) forget()
    }
}
