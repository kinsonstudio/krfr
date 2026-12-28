package com.github.krfr.manager

import org.junit.Assert.*
import org.junit.Test

class CarrierReadbackTest {
    @Test fun explicitNullIsDifferentFromMissingOrPartialDump() {
        val cards = CarrierReadback.overrides("""
            Phone Id = 0
              mOverrideConfigs : null
              mNoSimConfig :
                carrier_name_override_bool = true
                carrier_name_string = Ignored
            Phone Id = 1
              mPersistentOverrideConfigs : null
            Phone Id = 2
              mOverrideConfigs :
                carrier_name_override_bool = true
        """.trimIndent())
        assertTrue(CarrierReadback.matches(cards[0], emptyMap()))
        assertFalse(CarrierReadback.matches(cards[1], emptyMap()))
        assertFalse(CarrierReadback.matches(cards[2], emptyMap()))
    }

    @Test fun isolatesSlotsPreservesNamesAndIgnoresMergedDefaults() {
        val cards = CarrierReadback.overrides("""
            Phone Id = 0
              mOverrideConfigs :
                carrier_name_string = Kinson Lab = 2
                carrier_name_override_bool = true
                sim_country_iso_override_string = JP
              mNoSimConfig :
                carrier_name_string = Wrong
            Phone Id = 1
              mOverrideConfigs :
                carrier_name_override_bool = false
                carrier_name_string = Not active
                sim_country_iso_override_string = us
        """.trimIndent())
        assertEquals(mapOf("运营商名称" to "Kinson Lab = 2", "国家码" to "jp"), cards[0])
        assertEquals(mapOf("国家码" to "us"), cards[1])
        assertFalse(CarrierReadback.matches(cards[0], mapOf("国家码" to "jp")))
        assertTrue(CarrierReadback.matches(cards[1], mapOf("国家码" to "US")))
    }

    @Test fun realSubscriptionNamesCanContainWhitespaceAndDigits() {
        assertEquals("au by KDDI 2", CarrierReadback.subscriptionName(
            "displayName=Work 3 carrierName=au by KDDI 2 isOpportunistic=0"))
        assertEquals("Work 3", CarrierReadback.subscriptionName("displayName=Work 3 carrierName=null mcc=310"))
    }

    @Test fun onlyRequestResolverWhenBothKeysAreSupported() {
        val keys = setOf("enable_carrier_display_name_resolver_bool", "spn_display_condition_override_int")
        for (api in 34..37) assertTrue(CarrierReadback.supportsResolver(api, keys))
        assertFalse(CarrierReadback.supportsResolver(33, keys))
        assertFalse(CarrierReadback.supportsResolver(36, keys - CarrierReadback.RESOLVER))
        assertFalse(CarrierReadback.supportsResolver(37, keys - CarrierReadback.DISPLAY_CONDITION))
        assertEquals(2, CarrierReadback.SHOW_SPN)
    }

    @Test fun factoryBrandIsNotALocalOverride() {
        val merged = mapOf("国家码" to "", "运营商名称" to "T-Mobile")
        assertTrue(CarrierReadback.merged(merged, null).isEmpty())
        assertTrue(CarrierReadback.merged(merged, "Other").isEmpty())
        assertEquals("T-Mobile", CarrierReadback.merged(merged, "T-Mobile")["运营商名称"])
    }

    @Test fun confirmedConfigOrBrandAloneDoesNotProveDisplay() {
        val names = SystemNames("Test", "Test", "Test", null, "Roaming partner")
        assertTrue(names.matches("Test"))
        assertFalse(names.copy(display = "Personal").matches("Test"))
        assertFalse(names.copy(spn = null).matches("Test"))
        assertFalse(names.copy(brand = "Old").matches("Test"))
        assertFalse(names.copy(carrier = null).cleared("Old"))
        assertFalse(names.copy(brand = "Old").cleared("Old"))
        assertTrue(names.cleared("Old"))
    }
}
