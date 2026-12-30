package com.github.krfr.manager

internal object AdvancedOverride {
    const val carrierTestAvailable = false
    fun pending(ctx: android.content.Context, id: Int) = false
    fun apply(ctx: android.content.Context, id: Int, slot: Int, plan: AdvancedPlan, name: String): String =
        throw UnsupportedOperationException()
    fun restore(ctx: android.content.Context, id: Int) = Unit
}
