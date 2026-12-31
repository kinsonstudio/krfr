package com.github.krfr.manager

import org.junit.Assert.*
import org.junit.Test

class CarrierTestArgumentsTest {
    @Test fun onlyTouchesNumberAndNameOnKnownSignatures() {
        for (size in 9..10) {
            val args = carrierTestArguments(size, 4, "45005", "SK Telecom")
            assertEquals(size, args.size)
            assertEquals(4, args[0])
            assertEquals("45005", args[1])
            assertEquals("SK Telecom", args[7])
            for (i in args.indices - setOf(0, 1, 7)) assertNull(args[i])
        }
    }

    @Test fun rejectsUnknownLayoutsAndMalformedTargets() {
        assertThrows(IllegalArgumentException::class.java) { carrierTestArguments(11, 4, "45005", "") }
        assertThrows(IllegalArgumentException::class.java) { carrierTestArguments(10, -1, "45005", "") }
        assertThrows(IllegalArgumentException::class.java) { carrierTestArguments(10, 1, "US", "") }
    }
}
