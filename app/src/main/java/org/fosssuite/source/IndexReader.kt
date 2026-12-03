package org.fosssuite.source

import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader

data class FDroidVersion(
    val versionCode: Long,
    val versionName: String,
    /** Path inside the repo, always like "/org.example.app_12.apk". */
    val fileName: String,
    val sha256: String,
    val size: Long,
    /** SHA-256 fingerprints of the certificates that sign this APK, as published in the index. */
    val signers: Set<String>,
    /** False for versions in a release channel such as beta. */
    val stable: Boolean,
    /** When the repo added this version, in epoch milliseconds; 0 if the index does not say. */
    val added: Long = 0L,
)

data class IndexData(val timestamp: Long, val packages: Map<String, List<FDroidVersion>>) {
    fun latestStable(packageName: String): FDroidVersion? =
        packages[packageName]?.filter { it.stable }?.maxByOrNull { it.versionCode }
}

/**
 * Streams the (tens of MB) F-Droid index-v2 file and keeps only the packages we ask for,
 * so memory use stays small on a phone.
 */
object IndexReader {
    private val FILE_NAME = Regex("^/[A-Za-z0-9._-]+\\.apk$")

    fun read(file: File, wanted: Set<String>, timestamp: Long): IndexData =
        file.inputStream().buffered().use { read(it, wanted, timestamp) }

    fun read(input: InputStream, wanted: Set<String>, timestamp: Long): IndexData {
        val out = HashMap<String, List<FDroidVersion>>()
        JsonReader(InputStreamReader(input, Charsets.UTF_8)).use { r ->
            r.beginObject()
            while (r.hasNext()) {
                if (r.nextName() == "packages") readPackages(r, wanted, out) else r.skipValue()
            }
            r.endObject()
        }
        return IndexData(timestamp, out)
    }

    private fun readPackages(r: JsonReader, wanted: Set<String>, out: MutableMap<String, List<FDroidVersion>>) {
        r.beginObject()
        while (r.hasNext()) {
            val name = r.nextName()
            if (name in wanted) out[name] = readPackage(r) else r.skipValue()
        }
        r.endObject()
    }

    private fun readPackage(r: JsonReader): List<FDroidVersion> {
        val versions = ArrayList<FDroidVersion>()
        r.beginObject()
        while (r.hasNext()) {
            if (r.nextName() == "versions") {
                r.beginObject()
                while (r.hasNext()) {
                    r.nextName() // version key (a hash), not used
                    readVersion(r)?.let(versions::add)
                }
                r.endObject()
            } else {
                r.skipValue()
            }
        }
        r.endObject()
        return versions
    }

    private fun readVersion(r: JsonReader): FDroidVersion? {
        var fileName: String? = null
        var sha: String? = null
        var size = -1L
        var code = -1L
        var versionName = ""
        var signers: Set<String> = emptySet()
        var stable = true
        var added = 0L
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "file" -> {
                    r.beginObject()
                    while (r.hasNext()) {
                        when (r.nextName()) {
                            "name" -> fileName = string(r)
                            "sha256" -> sha = string(r)
                            "size" -> size = long(r)
                            else -> r.skipValue()
                        }
                    }
                    r.endObject()
                }
                "manifest" -> {
                    r.beginObject()
                    while (r.hasNext()) {
                        when (r.nextName()) {
                            "versionCode" -> code = long(r)
                            "versionName" -> versionName = string(r) ?: ""
                            "signer" -> signers = readSigner(r)
                            else -> r.skipValue()
                        }
                    }
                    r.endObject()
                }
                "releaseChannels" -> stable = isEmptyList(r)
                "added" -> added = long(r).coerceAtLeast(0L)
                else -> r.skipValue()
            }
        }
        r.endObject()

        val name = fileName
        val hash = sha
        if (name == null || hash == null || size <= 0 || code < 0) return null
        // The file name ends up in a URL and a file path: accept only plain repo-relative APK names.
        if (!FILE_NAME.matches(name)) return null
        return FDroidVersion(code, versionName, name, normalizeHex(hash), size, signers.map(::normalizeHex).toSet(), stable, added)
    }

    private fun readSigner(r: JsonReader): Set<String> {
        if (r.peek() == JsonToken.NULL) { r.nextNull(); return emptySet() }
        val out = LinkedHashSet<String>()
        r.beginObject()
        while (r.hasNext()) {
            if (r.nextName() == "sha256") {
                r.beginArray()
                while (r.hasNext()) string(r)?.let(out::add)
                r.endArray()
            } else {
                r.skipValue()
            }
        }
        r.endObject()
        return out
    }

    private fun isEmptyList(r: JsonReader): Boolean {
        if (r.peek() == JsonToken.NULL) { r.nextNull(); return true }
        var empty = true
        r.beginArray()
        while (r.hasNext()) { empty = false; r.skipValue() }
        r.endArray()
        return empty
    }

    private fun string(r: JsonReader): String? =
        if (r.peek() == JsonToken.NULL) { r.nextNull(); null } else r.nextString()

    private fun long(r: JsonReader): Long =
        if (r.peek() == JsonToken.NULL) { r.nextNull(); -1L } else r.nextLong()
}
