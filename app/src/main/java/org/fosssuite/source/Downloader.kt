package org.fosssuite.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest

class Downloader(private val client: OkHttpClient, private val dir: File) {

    /**
     * Streams the APK into [dir], reporting 0..1 progress. The size and SHA-256 must match what the
     * verified source promised; on any failure the file is deleted and the error is thrown.
     */
    suspend fun download(apk: ResolvedApk, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        dir.mkdirs()
        // The name comes from a remote source; keep only its last path segment so it cannot escape [dir].
        val out = File(dir, File(apk.fileName).name)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            client.newCall(Request.Builder().url(apk.url).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} downloading ${apk.fileName}")
                var read = 0L
                resp.body!!.byteStream().use { input ->
                    out.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            read += n
                            // Never accept more than the verified source said the file contains.
                            if (read > apk.size) throw IOException("${apk.fileName} is larger than expected")
                            output.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            onProgress(read.toFloat() / apk.size)
                        }
                    }
                }
                check(read == apk.size) { "${apk.fileName} is smaller than expected" }
            }
            val actual = digest.digest().toHex()
            check(actual == normalizeHex(apk.sha256)) { "Checksum mismatch for ${apk.fileName}" }
            out
        } catch (e: Exception) {
            out.delete()
            throw e
        }
    }
}
