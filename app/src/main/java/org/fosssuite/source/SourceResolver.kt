package org.fosssuite.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.OkHttpClient
import okhttp3.Request
import org.fosssuite.model.AppEntry

/**
 * A downloadable APK together with everything needed to verify it.
 * Hash, size and signers are mandatory: a resolver that cannot supply them must fail instead.
 */
data class ResolvedApk(
    val url: String,
    val fileName: String,
    val sha256: String,
    val size: Long,
    /** SHA-256 fingerprints of the signing certificates the APK must carry. */
    val signers: Set<String>,
)

interface SourceResolver {
    suspend fun resolve(app: AppEntry): ResolvedApk
}

/**
 * Resolves the latest GitHub release asset whose name matches the entry's assetPattern.
 * GitHub supplies the asset digest; the signer must be pinned in the catalog entry.
 */
class GitHubResolver(private val client: OkHttpClient) : SourceResolver {
    override suspend fun resolve(app: AppEntry): ResolvedApk = withContext(Dispatchers.IO) {
        val signers = app.signer.map(::normalizeHex).toSet()
        check(signers.isNotEmpty()) { "${app.id}: no pinned signer in the catalog, refusing to install" }
        val pattern = Regex(requireNotNull(app.source.assetPattern) { "${app.id}: missing assetPattern" })

        val req = Request.Builder()
            .url("https://api.github.com/repos/${app.source.repo}/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .build()
        val body = client.newCall(req).execute().use { resp ->
            check(resp.isSuccessful) { "HTTP ${resp.code} from GitHub for ${app.source.repo}" }
            resp.body!!.string()
        }
        val release = Json.parseToJsonElement(body).jsonObject
        val asset = release["assets"]!!.jsonArray
            .map { it.jsonObject }
            .first { pattern.containsMatchIn(it["name"]!!.jsonPrimitive.content) }
        val digest = asset["digest"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")
            ?: error("${app.id}: GitHub published no sha256 digest for the asset, refusing to install")
        ResolvedApk(
            url = asset["browser_download_url"]!!.jsonPrimitive.content,
            fileName = asset["name"]!!.jsonPrimitive.content,
            sha256 = normalizeHex(digest),
            size = asset["size"]!!.jsonPrimitive.long,
            signers = signers,
        )
    }
}
