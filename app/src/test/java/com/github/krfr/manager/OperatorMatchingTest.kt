package com.github.krfr.manager

import com.github.krfr.data.CountryPresets
import com.github.krfr.data.PresetCarriers
import com.github.krfr.data.QuickPresets
import org.junit.Assert.*
import org.junit.Test

class OperatorMatchingTest {
    @Test fun usUsesBrandSpecificCodes() {
        assertEquals("310260", AutoTarget.resolve("", "")?.numeric)
        assertEquals("310260", AutoTarget.resolve("us", "")?.numeric)
        assertEquals("310260", AutoTarget.resolve("US", " T-Mobile ")?.numeric)
        assertEquals("310410", AutoTarget.resolve("US", "at&t")?.numeric)
        assertEquals("311480", AutoTarget.resolve("US", "Verizon")?.numeric)
    }

    @Test fun preserveLeadingZeroesAndInferUnambiguousRegion() {
        assertEquals("44010", AutoTarget.resolve("", "NTT docomo")?.numeric)
        assertEquals("45005", AutoTarget.resolve("kr", "")?.numeric)
        assertEquals("334020", AutoTarget.resolve("MX", "")?.numeric)
        assertEquals("45403", AutoTarget.resolve("hk", "3 香港")?.numeric)
        assertEquals("52501", AutoTarget.resolve("SG", "")?.numeric)
    }

    @Test fun repeatedBrandNamesAreRegionScoped() {
        assertEquals("26202", AutoTarget.resolve("DE", "Vodafone")?.numeric)
        assertEquals("23415", AutoTarget.resolve("GB", "Vodafone")?.numeric)
        assertNull(PresetCarriers.match("", "Vodafone"))
        assertNull(AutoTarget.resolve("JP", "T-Mobile USA")?.numeric)
        assertNull(AutoTarget.resolve("us", "Example Wireless")?.numeric)
        assertNull(AutoTarget.resolve("zz", "Verizon")?.numeric)
        assertNull(AutoTarget.resolve("us", "", true))
    }

    @Test fun everySelectableRegionAndQuickPresetHasACode() {
        for (region in CountryPresets.countries) {
            if (region.code == "CN") continue
            val goal = checkNotNull(AutoTarget.resolve(region.code, ""))
            assertEquals(region.code, goal.country)
            assertTrue(region.code, validNumeric(checkNotNull(goal.numeric)))
        }
        for (preset in QuickPresets.presets) {
            assertNotNull(preset.name, AutoTarget.resolve(preset.countryCode, preset.carrierName)?.numeric)
        }
    }

    @Test fun localizedAliasesMapToTheSameCode() {
        for (p in PresetCarriers.presets.filter { it.region.isNotEmpty() }) {
            assertTrue(validNumeric(checkNotNull(p.numeric)))
            for (name in listOf(p.displayName, p.name, p.twName, p.enName)) {
                assertEquals(p.displayName, p.numeric, PresetCarriers.match(p.region, name)?.numeric)
            }
        }
    }
}
