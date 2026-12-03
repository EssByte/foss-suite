package org.fosssuite.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

class Downloader(private val client: OkHttpClient, private val dir: File) {

    /** Streams the APK into [dir], reporting 0..1 progress, and verifies sha256 when one is known. */
    suspend fun download(apk: ResolvedApk, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        dir.mkdirs()
        // The name comes from a remote source; keep only its last path segment so it cannot escape [dir].
        val out = File(dir, File(apk.fileName).name)
        val digest = MessageDigest.getInstance("SHA-256")
        client.newCall(Request.Builder().url(apk.url).build()).execute().use { resp ->
            check(resp.isSuccessful) { "HTTP ${resp.code} downloading ${apk.fileName}" }
            val body = resp.body!!
            val total = body.contentLength()
            var read = 0L
            body.byteStream().use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        read += n
                        if (total > 0) onProgress(read.toFloat() / total)
                    }
                }
            }
        }
        apk.sha256?.let { expected ->
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(expected, ignoreCase = true)) {
                out.delete()
                error("Checksum mismatch for ${apk.fileName}")
            }
        }
        out
    }
}
