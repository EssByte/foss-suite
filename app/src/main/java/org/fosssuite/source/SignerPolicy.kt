package org.fosssuite.source

/**
 * Decides whether an APK's signing certificates are acceptable.
 * Fails closed: no pinned signer, no readable signature, or any unexpected signer all refuse the install.
 */
object SignerPolicy {
    fun verify(actual: Set<String>, expected: Set<String>) {
        val want = expected.map(::normalizeHex).toSet()
        val have = actual.map(::normalizeHex).toSet()
        require(want.isNotEmpty()) { "No trusted signer is known for this app, refusing to install" }
        require(have.isNotEmpty()) { "The APK has no readable signing certificate, refusing to install" }
        require(want.containsAll(have)) { "The APK is signed by a key that does not match the expected signer" }
    }
}
