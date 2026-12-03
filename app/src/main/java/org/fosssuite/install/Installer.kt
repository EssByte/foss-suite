package org.fosssuite.install

import java.io.File

sealed interface InstallOutcome {
    data object Success : InstallOutcome
    data object Cancelled : InstallOutcome
    data class Failure(val message: String) : InstallOutcome
}

/**
 * Backend seam. v1 ships [PackageInstallerBackend] (one system prompt per app).
 * A Shizuku backend can implement this later for one-tap bundle installs without touching the UI.
 */
interface Installer {
    suspend fun install(apk: File, packageName: String): InstallOutcome
}
