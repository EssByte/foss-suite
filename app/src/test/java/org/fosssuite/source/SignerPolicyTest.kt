package org.fosssuite.source

import org.junit.Assert.assertTrue
import org.junit.Test

class SignerPolicyTest {
    private val a = "aa".repeat(32)
    private val b = "bb".repeat(32)

    private fun fails(actual: Set<String>, expected: Set<String>, contains: String) {
        try {
            SignerPolicy.verify(actual, expected)
            throw AssertionError("expected refusal")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message, e.message!!.contains(contains))
        }
    }

    @Test fun acceptsMatchingSigner() = SignerPolicy.verify(setOf(a), setOf(a))

    @Test fun ignoresCaseAndColons() = SignerPolicy.verify(setOf(a.uppercase()), setOf(a))

    @Test fun refusesUnexpectedSigner() = fails(setOf(b), setOf(a), "does not match")

    @Test fun refusesWhenAnyOneSignerIsUnexpected() = fails(setOf(a, b), setOf(a), "does not match")

    @Test fun refusesWhenNoSignerIsPinned() = fails(setOf(a), emptySet(), "No trusted signer")

    @Test fun refusesUnsignedApk() = fails(emptySet(), setOf(a), "no readable signing")
}
