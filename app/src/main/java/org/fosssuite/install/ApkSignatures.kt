package org.fosssuite.install

import android.content.pm.PackageManager
import android.os.Build
import org.fosssuite.source.sha256Hex
import java.io.File

/** Reads the signing certificates from a downloaded APK, as SHA-256 fingerprints. */
class ApkSignatures(private val pm: PackageManager) {

    @Suppress("DEPRECATION")
    fun signerSha256s(apk: File): Set<String> {
        val path = apk.absolutePath
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNING_CERTIFICATES)
            info?.signingInfo?.apkContentsSigners
        } else {
            pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES)?.signatures
        }
        return certs?.map { it.toByteArray().sha256Hex() }?.toSet() ?: emptySet()
    }
}
