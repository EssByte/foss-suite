package org.fosssuite.source

import org.junit.Assert.assertEquals
import org.junit.Test

class HashingTest {
    @Test fun sha256KnownVector() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            "abc".toByteArray().sha256Hex(),
        )
    }

    @Test fun normalizeHexRemovesColonsAndCase() {
        assertEquals("abcd01", normalizeHex(" AB:CD:01 "))
    }
}
