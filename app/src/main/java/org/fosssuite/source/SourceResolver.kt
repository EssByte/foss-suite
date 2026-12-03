package org.fosssuite.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.fosssuite.model.AppEntry

data class ResolvedApk(val url: String, val fileName: String, val sha256: String?)

interface SourceResolver {
    suspend fun resolve(app: AppEntry): ResolvedApk
}

private fun OkHttpClient.getJson(url: String): kotlinx.serialization.json.JsonElement {
    val req = Request.Builder().url(url).header("Accept", "application/json").build()
    newCall(req).execute().use { resp ->
        check(resp.isSuccessful) { "HTTP ${resp.code} for $url" }
        return Json.parseToJsonElement(resp.body!!.string())
    }
}

/**
 * Resolves the suggested APK from the F-Droid package API.
 *
 * KNOWN GAP (must be closed before a public release): this API does not return an APK hash,
 * so sha256 is null here. The real fix is to read hashes from the signed index-v2 (verified
 * against the pinned repo fingerprint) and pin each app's expected signing certificate.
 */
class FDroidResolver(private val client: OkHttpClient) : SourceResolver {
    override suspend fun resolve(app: AppEntry): ResolvedApk = withContext(Dispatchers.IO) {
        val pkg = app.source.packageName ?: app.packageName
        val root = client.getJson("https://f-droid.org/api/v1/packages/$pkg").jsonObject
        val code = root["suggestedVersionCode"]?.jsonPrimitive?.int
            ?: (root["packages"] as JsonArray).first().jsonObject["versionCode"]!!.jsonPrimitive.int
        ResolvedApk("https://f-droid.org/repo/${pkg}_$code.apk", "${pkg}_$code.apk", null)
    }
}

/** Resolves the latest GitHub release asset whose name matches the entry's assetPattern. */
class GitHubResolver(private val client: OkHttpClient) : SourceResolver {
    override suspend fun resolve(app: AppEntry): ResolvedApk = withContext(Dispatchers.IO) {
        val pattern = Regex(requireNotNull(app.source.assetPattern) { "${app.id}: missing assetPattern" })
        val release = client.getJson("https://api.github.com/repos/${app.source.repo}/releases/latest").jsonObject
        val asset = release["assets"]!!.jsonArray
            .map { it.jsonObject }
            .first { pattern.containsMatchIn(it["name"]!!.jsonPrimitive.content) }
        val digest = asset["digest"]?.jsonPrimitive?.contentOrNull?.removePrefix("sha256:")
        ResolvedApk(
            asset["browser_download_url"]!!.jsonPrimitive.content,
            asset["name"]!!.jsonPrimitive.content,
            digest,
        )
    }
}
