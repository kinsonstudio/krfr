package com.github.krfr.manager

import com.github.krfr.BuildConfig
import com.github.krfr.data.QuickPresets
import com.github.krfr.data.nameFor
import com.github.krfr.data.descFor
import org.junit.Assert.*
import org.junit.Test

class ReleaseRegressionTest {
    @Test fun editionsHaveSeparateIds() {
        assertEquals(if (BuildConfig.OSS) "com.github.krfr.oss" else "com.github.krfr", BuildConfig.APPLICATION_ID)
    }

    @Test fun updateFromPreviousVersion() {
        assertTrue(AppUpdateManager.isNewerVersion(BuildConfig.VERSION_NAME, "2.4.1"))
        assertTrue(AppUpdateManager.isNewerVersion(BuildConfig.VERSION_NAME, "2.4.0"))
        assertTrue(AppUpdateManager.isNewerVersion(BuildConfig.VERSION_NAME, "2.3.0"))
        assertTrue(AppUpdateManager.isNewerVersion(BuildConfig.VERSION_NAME, "2.2.1"))
        assertTrue(AppUpdateManager.isNewerVersion(BuildConfig.VERSION_NAME, "2.2.0"))
        assertTrue(AppUpdateManager.isNewerVersion(BuildConfig.VERSION_NAME, "2.1.0"))
        assertFalse(AppUpdateManager.isNewerVersion(BuildConfig.VERSION_NAME, BuildConfig.VERSION_NAME))
        assertFalse(AppUpdateManager.isNewerVersion("2.1.0", BuildConfig.VERSION_NAME))
    }

    @Test fun presetFiltersAndTranslations() {
        val presets = QuickPresets.presets
        assertTrue(presets.isNotEmpty())
        assertEquals(presets.size, presets.map { it.id }.toSet().size)
        for (p in presets) {
            assertTrue(p.countryCode.matches(Regex("[A-Z]{2}")))
            assertTrue(p.carrierName.isNotBlank())
            for (lang in listOf("zh-CN", "zh-TW", "en")) {
                assertTrue(p.nameFor(lang).isNotBlank())
                assertTrue(p.descFor(lang).isNotBlank())
            }
        }
    }

    @Test fun cannotWriteTwoSubscriptionsAtOnce() {
        try {
            assertTrue(OperationState.begin())
            assertFalse(OperationState.begin())
            assertTrue(OperationState.isRunning())
            OperationState.end()
            assertFalse(OperationState.isRunning())
            assertTrue(OperationState.begin())
        } finally { OperationState.end() }
    }
}
