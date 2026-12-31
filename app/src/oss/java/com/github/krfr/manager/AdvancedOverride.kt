package com.github.krfr.manager

internal object AdvancedOverride {
    const val carrierTestAvailable = false
    fun pending(ctx: android.content.Context, id: Int) = false
    fun capture(ctx: android.content.Context, id: Int, slot: Int, plan: AdvancedPlan): OriginalOperator =
        throw UnsupportedOperationException()
    fun testNumeric(id: Int, slot: Int, expected: String, value: String, spn: String): Unit =
        throw UnsupportedOperationException()
    fun apply(ctx: android.content.Context, id: Int, slot: Int, plan: AdvancedPlan, name: String, original: OriginalOperator): String =
        throw UnsupportedOperationException()
    fun restore(ctx: android.content.Context, id: Int) = Unit
}
