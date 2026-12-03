package org.fosssuite.source

import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest

/**
 * Fetches and verifies the F-Droid repository metadata.
 *
 * Trust chain: pinned repo key -> signed entry.jar -> entry.json (index hash, size, timestamp)
 * -> index-v2.json -> per-APK hash and signer. Every link is checked before the next is used.
 * Blocking calls; run on an IO dispatcher.
 */
class FDroidRepoClient(
    private val http: OkHttpClient,
    private val baseUrl: String,
    private val workDir: File,
    private val verifier: EntryVerifier,
    private val freshness: FreshnessStore,
    private val now: () -> Long = { System.currentTimeMillis() },
    /** An index older than this is refused even if it is the newest we have seen. */
    private val maxAgeMs: Long = 30L * 24 * 60 * 60 * 1000,
    private val maxIndexBytes: Long = 300L * 1024 * 1024,
) {
    fun load(wanted: Set<String>): IndexData {
        workDir.mkdirs()

        val jar = File(workDir, "entry.jar")
        fetch("$baseUrl/entry.jar", jar, maxBytes = 5L * 1024 * 1024)
        val entry = EntryJson.parse(verifier.verify(jar))

        // Rollback and freeze protection.
        check(entry.timestamp >= freshness.lastSeen()) {
            "The repository index is older than one already seen, refusing a possible rollback"
        }
        check(now() - entry.timestamp <= maxAgeMs) {
            "The repository index is too old to trust"
        }
        check(entry.size in 1..maxIndexBytes) { "The repository index has an unreasonable size" }

        val indexFile = File(workDir, "index-v2.json")
        val cachedOk = indexFile.exists() && indexFile.length() == entry.size && indexFile.sha256Hex() == entry.sha256
        if (!cachedOk) {
            val tmp = File(workDir, "index-v2.json.part")
            fetch("$baseUrl${entry.indexName}", tmp, maxBytes = entry.size, expectedSize = entry.size, expectedSha256 = entry.sha256)
            check(tmp.renameTo(indexFile)) { "Could not store the verified index" }
        }

        val data = IndexReader.read(indexFile, wanted, entry.timestamp)
        freshness.record(entry.timestamp)
        return data
    }

    private fun fetch(url: String, dest: File, maxBytes: Long, expectedSize: Long? = null, expectedSha256: String? = null) {
        try {
            http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} for $url")
                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                resp.body!!.byteStream().use { input -> dest.outputStream().use { out ->
                    total = copyLimited(input, out, digest, maxBytes)
                } }
                if (expectedSize != null) check(total == expectedSize) { "Size mismatch for $url" }
                if (expectedSha256 != null) check(digest.digest().toHex() == expectedSha256) {
                    "Checksum mismatch for $url"
                }
            }
        } catch (e: Exception) {
            dest.delete()
            throw e
        }
    }

    private fun copyLimited(input: InputStream, out: java.io.OutputStream, digest: MessageDigest, maxBytes: Long): Long {
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) throw IOException("Download is larger than allowed")
            digest.update(buf, 0, n)
            out.write(buf, 0, n)
        }
        return total
    }
}
