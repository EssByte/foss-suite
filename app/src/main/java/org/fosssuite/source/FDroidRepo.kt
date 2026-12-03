package org.fosssuite.source

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.io.File
import java.security.cert.X509Certificate
import java.util.jar.JarFile

object FDroidRepo {
    const val BASE_URL = "https://f-droid.org/repo"

    /**
     * SHA-256 of the certificate that signs the f-droid.org repository metadata (entry.jar).
     * Checked against the live repository by LiveFDroidTest in CI.
     */
    val PINNED_SIGNERS: Set<String> = setOf(
        "43238d512c1e5eb2d6569f4a3afbf5523418b82e0a3ed1552770abb9a9c9ccab",
    )
}

/** Verifies the signed repository entry file and returns the bytes of the signed `entry.json`. */
interface EntryVerifier {
    /** @throws SecurityException when the jar is unsigned or not signed by a pinned key. */
    fun verify(jar: File): ByteArray
}

/** Remembers the newest index timestamp seen, so an older (replayed) index can be refused. */
interface FreshnessStore {
    fun lastSeen(): Long
    fun record(timestamp: Long)
}

class EntryJarVerifier(pinnedSha256: Set<String>) : EntryVerifier {
    private val pinned = pinnedSha256.map(::normalizeHex).toSet()

    override fun verify(jar: File): ByteArray {
        JarFile(jar, true).use { jf ->
            var entryJson: ByteArray? = null
            for (entry in jf.entries().asSequence()) {
                if (entry.isDirectory || entry.name.startsWith("META-INF/")) continue
                // Reading to the end is what makes the JDK/Android check the entry's signature.
                val bytes = jf.getInputStream(entry).use { it.readBytes() }
                val chain = entry.certificates ?: throw SecurityException("${entry.name} is not signed")
                val trusted = chain.any { cert ->
                    cert is X509Certificate && cert.encoded.sha256Hex() in pinned
                }
                if (!trusted) throw SecurityException("${entry.name} is not signed by the pinned repository key")
                if (entry.name == "entry.json") entryJson = bytes
            }
            return entryJson ?: throw SecurityException("entry.json is missing from the repository entry file")
        }
    }
}

data class IndexEntry(val timestamp: Long, val indexName: String, val sha256: String, val size: Long)

object EntryJson {
    private val INDEX_NAME = Regex("^/[A-Za-z0-9._-]+\\.json$")

    fun parse(bytes: ByteArray): IndexEntry {
        val root = Json.parseToJsonElement(bytes.decodeToString()).jsonObject
        val index = root["index"]?.jsonObject ?: error("entry.json has no index section")
        val name = index["name"]?.jsonPrimitive?.content ?: error("entry.json index has no name")
        require(INDEX_NAME.matches(name)) { "Unexpected index file name: $name" }
        val ts = root["timestamp"]?.jsonPrimitive?.long ?: error("entry.json has no timestamp")
        return IndexEntry(
            timestamp = toMillis(ts),
            indexName = name,
            sha256 = normalizeHex(index["sha256"]?.jsonPrimitive?.content ?: error("entry.json index has no sha256")),
            size = index["size"]?.jsonPrimitive?.long ?: error("entry.json index has no size"),
        )
    }

    /** Accepts seconds or milliseconds since the epoch. */
    fun toMillis(ts: Long): Long = if (ts < 10_000_000_000L) ts * 1000 else ts
}
