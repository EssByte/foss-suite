package org.fosssuite.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.fosssuite.model.AppEntry

/**
 * Resolves F-Droid apps from the verified index. The index is loaded once, for every catalog
 * package at the same time, and every result carries a hash and the expected signer.
 */
class FDroidResolver(
    private val repo: FDroidRepoClient,
    private val baseUrl: String,
    private val wanted: Set<String>,
) : SourceResolver {
    private val mutex = Mutex()
    private var data: IndexData? = null

    override suspend fun resolve(app: AppEntry): ResolvedApk = withContext(Dispatchers.IO) {
        val index = mutex.withLock { data ?: repo.load(wanted).also { data = it } }
        val pkg = app.source.packageName ?: app.packageName
        val v = index.latestStable(pkg) ?: error("$pkg is not in the verified F-Droid index")
        check(v.signers.isNotEmpty()) { "The index lists no signer for $pkg, refusing to install" }
        ResolvedApk(
            url = baseUrl + v.fileName,
            fileName = v.fileName.removePrefix("/"),
            sha256 = v.sha256,
            size = v.size,
            signers = v.signers,
        )
    }
}
