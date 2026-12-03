package org.fosssuite.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexReaderTest {
    private val signer = "ab".repeat(32)
    private val hash = "cd".repeat(32)

    private fun version(code: Int, file: String = "/org.example.app_$code.apk", channels: String = "", signerJson: String = """"signer": {"sha256": ["${signer.uppercase()}"]},""") =
        """"v$code": {
          "added": 1,
          "file": {"name": "$file", "sha256": "$hash", "size": 1000},
          "manifest": {"versionName": "1.$code", "versionCode": $code, $signerJson "usesSdk": {"minSdkVersion": 21}},
          $channels "src": {"name": "src.zip"}
        }"""

    private fun index(vararg versions: String, other: String = "") = """{
      "repo": {"timestamp": 1700000000000, "name": {"en-US": "F-Droid"}},
      "packages": {
        "org.example.app": {"metadata": {"added": 1}, "versions": {${versions.joinToString(",")}}}
        ${if (other.isEmpty()) "" else ",$other"}
      }
    }"""

    private fun read(json: String, wanted: Set<String> = setOf("org.example.app")) =
        IndexReader.read(json.byteInputStream(), wanted, 1700000000000)

    @Test fun readsHashSizeAndSigner() {
        val v = read(index(version(3))).latestStable("org.example.app")!!
        assertEquals(3, v.versionCode)
        assertEquals("1.3", v.versionName)
        assertEquals("/org.example.app_3.apk", v.fileName)
        assertEquals(hash, v.sha256)
        assertEquals(1000, v.size)
        assertEquals(setOf(signer), v.signers)
    }

    @Test fun picksHighestStableVersion() {
        val data = read(index(version(3), version(5), version(4)))
        assertEquals(5, data.latestStable("org.example.app")!!.versionCode)
    }

    @Test fun skipsBetaChannelVersions() {
        val beta = version(9, channels = """"releaseChannels": ["Beta"],""")
        val data = read(index(version(3), beta))
        assertEquals(3, data.latestStable("org.example.app")!!.versionCode)
        assertTrue(data.packages["org.example.app"]!!.any { !it.stable })
    }

    @Test fun ignoresPackagesWeDidNotAskFor() {
        val other = """"org.other": {"versions": {${version(1)}}}"""
        val data = read(index(version(1), other = other), wanted = setOf("org.example.app"))
        assertFalse(data.packages.containsKey("org.other"))
    }

    @Test fun dropsVersionsWithUnsafeFileNames() {
        val data = read(index(version(7, file = "/../../evil.apk"), version(2, file = "/sub/dir.apk")))
        assertNull(data.latestStable("org.example.app"))
    }

    @Test fun versionWithoutSignerHasEmptySigners() {
        val v = read(index(version(3, signerJson = ""))).latestStable("org.example.app")!!
        assertTrue(v.signers.isEmpty())
    }

    @Test fun missingPackageGivesNull() {
        assertNull(read(index(version(1)), wanted = setOf("org.missing")).latestStable("org.missing"))
    }
}
