package com.github.krfr.manager

internal object RootBackend {
    fun open(context: android.content.Context): PhoneSession = throw UnsupportedOperationException()
    fun numeric(id: Int, slot: Int, expected: String, value: String): Unit = throw UnsupportedOperationException()
}
