package org.fosssuite.source

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FDroidRepoClientTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var server: MockWebServer
    private val hits = mutableListOf<String>()

    private val ts = 1_700_000_000_000L
    private val apkHash = "cd".repeat(32)
    private val signer = "ab".repeat(32)
    private val indexJson = """{"repo": {"timestamp": $ts}, "packages": {"org.example.app": {"versions": {
        "v1": {"file": {"name": "/org.example.app_1.apk", "sha256": "$apkHash", "size": 10},
               "manifest": {"versionCode": 1, "versionName": "1", "signer": {"sha256": ["$signer"]}}}}}}}"""

    private class Memory(var seen: Long = 0) : FreshnessStore {
        override fun lastSeen() = seen
        override fun record(timestamp: Long) { seen = timestamp }
    }

    private val acceptAll = object : EntryVerifier {
        override fun verify(jar: File): ByteArray = jar.readBytes()
    }

    private fun entryJson(sha: String = indexJson.toByteArray().sha256Hex(), size: Long = indexJson.toByteArray().size.toLong(), t: Long = ts) =
        """{"timestamp": $t, "version": 20002, "index": {"name": "/index-v2.json", "sha256": "$sha", "size": $size, "numPackages": 1}}"""

    private fun serve(entry: String, index: String = indexJson) {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                hits += request.path!!
                return when (request.path) {
                    "/repo/entry.jar" -> MockResponse().setBody(entry)
                    "/repo/index-v2.json" -> MockResponse().setBody(index)
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
    }

    private fun client(store: FreshnessStore = Memory(), verifier: EntryVerifier = acceptAll, now: Long = ts + 1000) =
        FDroidRepoClient(
            http = OkHttpClient(), baseUrl = server.url("/repo").toString().trimEnd('/'),
            workDir = tmp.newFolder(), verifier = verifier, freshness = store, now = { now },
        )

    @Before fun setUp() { server = MockWebServer(); server.start() }
    @After fun tearDown() { server.shutdown() }

    private fun refused(block: () -> Unit, contains: String) {
        try { block(); throw AssertionError("expected refusal containing '$contains'") }
        catch (e: AssertionError) { throw e }
        catch (e: Exception) { assertTrue("${e::class.simpleName}: ${e.message}", e.message!!.contains(contains)) }
    }

    @Test fun loadsVerifiedIndex() {
        serve(entryJson())
        val store = Memory()
        val data = client(store).load(setOf("org.example.app"))
        val v = data.latestStable("org.example.app")!!
        assertEquals(apkHash, v.sha256)
        assertEquals(setOf(signer), v.signers)
        assertEquals(ts, store.seen)
    }

    @Test fun refusesIndexWithWrongChecksum() {
        serve(entryJson(sha = "00".repeat(32)))
        refused({ client().load(setOf("org.example.app")) }, "Checksum mismatch")
    }

    @Test fun refusesTamperedIndexContent() {
        serve(entryJson(), index = indexJson.replace(apkHash, "ee".repeat(32)))
        refused({ client().load(setOf("org.example.app")) }, "mismatch")
    }

    @Test fun refusesRolledBackIndex() {
        serve(entryJson())
        refused({ client(Memory(seen = ts + 5000)).load(setOf("org.example.app")) }, "rollback")
    }

    @Test fun refusesStaleIndex() {
        serve(entryJson())
        val fortyDays = 40L * 24 * 60 * 60 * 1000
        refused({ client(now = ts + fortyDays).load(setOf("org.example.app")) }, "too old")
    }

    @Test fun stopsWhenSignatureCheckFails() {
        serve(entryJson())
        val failing = object : EntryVerifier {
            override fun verify(jar: File): ByteArray = throw SecurityException("not signed by the pinned repository key")
        }
        refused({ client(verifier = failing).load(setOf("org.example.app")) }, "pinned repository key")
        assertEquals("the index must not even be downloaded", listOf("/repo/entry.jar"), hits)
    }

    @Test fun reusesVerifiedCachedIndex() {
        serve(entryJson())
        val c = client()
        c.load(setOf("org.example.app"))
        c.load(setOf("org.example.app"))
        assertEquals(1, hits.count { it == "/repo/index-v2.json" })
        assertEquals(2, hits.count { it == "/repo/entry.jar" })
    }

    @Test fun acceptsSecondsTimestamps() {
        assertEquals(ts, EntryJson.parse(entryJson(t = ts / 1000).toByteArray()).timestamp)
    }

    @Test fun refusesUnexpectedIndexName() {
        refused({ EntryJson.parse("""{"timestamp": 1, "index": {"name": "/../x.json", "sha256": "aa", "size": 1}}""".toByteArray()) }, "Unexpected index file name")
    }
}
