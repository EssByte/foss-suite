package org.fosssuite.source

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Runs against the real f-droid.org. Skipped unless FOSS_LIVE=1 (set by the "Live F-Droid check" CI job).
 * Proves, with real data, that: the pinned repo key really signs entry.jar, a wrong key is refused,
 * the signed index is accepted and parsed, and every F-Droid app in the catalog exists with a signer.
 */
class LiveFDroidTest {
    @get:Rule val tmp = TemporaryFolder()

    private class Memory : FreshnessStore {
        var seen = 0L
        override fun lastSeen() = seen
        override fun record(timestamp: Long) { seen = timestamp }
    }

    private fun catalogPackages(): Map<String, String> {
        val dir = File("src/main/assets/catalog/apps")
        val out = linkedMapOf<String, String>()
        for (f in dir.listFiles { x -> x.name.endsWith(".json") }!!.sorted()) {
            for (e in Json.parseToJsonElement(f.readText()).jsonArray) {
                val o = e.jsonObject
                if (o["source"]!!.jsonObject["type"]!!.jsonPrimitive.content != "fdroid") continue
                val pkg = o["source"]!!.jsonObject["packageName"]?.jsonPrimitive?.content ?: o["packageName"]!!.jsonPrimitive.content
                out[pkg] = o["id"]!!.jsonPrimitive.content
            }
        }
        return out
    }

    @Test fun realRepositoryVerifiesAndCatalogResolves() {
        assumeTrue("FOSS_LIVE not set", System.getenv("FOSS_LIVE") == "1")
        val http = OkHttpClient()

        // 1. The pinned key really signs the real entry.jar, and a different key is refused.
        val jar = tmp.newFile("entry.jar")
        http.newCall(Request.Builder().url("${FDroidRepo.BASE_URL}/entry.jar").build()).execute().use {
            jar.writeBytes(it.body!!.bytes())
        }
        val entryBytes = EntryJarVerifier(FDroidRepo.PINNED_SIGNERS).verify(jar)
        val entry = EntryJson.parse(entryBytes)
        println("LIVE entry.json: timestamp=${entry.timestamp} index=${entry.indexName} size=${entry.size}")
        try {
            EntryJarVerifier(setOf("00".repeat(32))).verify(jar)
            throw AssertionError("a wrong pinned key must be refused")
        } catch (e: SecurityException) {
            println("LIVE wrong key refused: ${e.message}")
        }

        // 2. Full pipeline for every F-Droid app in the catalog.
        val wanted = catalogPackages()
        val repo = FDroidRepoClient(http, FDroidRepo.BASE_URL, tmp.newFolder(), EntryJarVerifier(FDroidRepo.PINNED_SIGNERS), Memory())
        val data = repo.load(wanted.keys)
        val problems = mutableListOf<String>()
        for ((pkg, id) in wanted) {
            val v = data.latestStable(pkg)
            if (v == null) { problems += "$id ($pkg): not found as a stable version in the index"; println("LIVE MISSING $id $pkg"); continue }
            if (v.signers.isEmpty()) problems += "$id ($pkg): index lists no signer"
            println("LIVE OK $id $pkg v${v.versionName} (${v.versionCode}) ${v.size / 1024} KiB signer=${v.signers.joinToString(",")}")
        }
        assertTrue("Catalog problems:\n" + problems.joinToString("\n"), problems.isEmpty())
        assertEquals(wanted.size, wanted.keys.count { data.latestStable(it) != null })
    }

    /** Informational: reports which app-list candidates exist on main F-Droid. Never fails the build. */
    @Test fun candidatesProbe() {
        assumeTrue("FOSS_LIVE not set", System.getenv("FOSS_LIVE") == "1")
        val rows = File("../tools/candidates.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.split('\t') }.associate { it[1] to it[0] }
        val repo = FDroidRepoClient(OkHttpClient(), FDroidRepo.BASE_URL, tmp.newFolder(), EntryJarVerifier(FDroidRepo.PINNED_SIGNERS), Memory())
        val data = repo.load(rows.keys)
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd").apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
        for ((pkg, id) in rows) {
            val all = data.packages[pkg]
            val v = data.latestStable(pkg)
            when {
                all == null -> println("PROBE ABSENT $id $pkg")
                v == null -> println("PROBE NOSTABLE $id $pkg")
                else -> println("PROBE OK $id $pkg v${v.versionName} added=${if (v.added > 0) fmt.format(java.util.Date(v.added)) else "?"} signer=${v.signers.joinToString(",").take(16)}")
            }
        }
    }
}
