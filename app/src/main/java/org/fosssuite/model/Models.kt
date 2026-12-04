package org.fosssuite.model

import kotlinx.serialization.Serializable

@Serializable
data class Category(
    val id: String,
    val name: String,
    val order: Int,
    /** Essential phone functions (dialer, SMS, contacts, camera, files, clock) that many ROMs already ship. */
    val core: Boolean = false,
)

/**
 * Where an APK comes from.
 * type = "fdroid": repo is a repo id ("fdroid"), packageName defaults to the app's package.
 * type = "github": repo is "owner/name", assetPattern is a regex matched against release asset names.
 */
@Serializable
data class Source(
    val type: String,
    val repo: String,
    val packageName: String? = null,
    val assetPattern: String? = null,
)

@Serializable
data class AppEntry(
    val id: String,
    val name: String,
    val category: String,
    val license: String,
    val summary: String,
    val packageName: String,
    val source: Source,
    /**
     * SHA-256 fingerprints of the certificate(s) allowed to sign this app. Required for sources that
     * do not publish signers themselves (GitHub). F-Droid apps take theirs from the verified index.
     */
    val signer: List<String> = emptyList(),
    /** False until a human has checked the package name and source against the live repo. */
    val verified: Boolean = false,
)

@Serializable
data class Bundle(
    val id: String,
    val name: String,
    val description: String,
    /** App ids. When several share a category, the first one is the bundle's default pick. */
    val apps: List<String>,
)

@Serializable
data class RomProfile(
    val id: String,
    val name: String,
    /** Packages whose presence identifies this ROM. */
    val detectPackages: List<String>,
    /** Category ids the ROM already ships a default for; these start unselected in the wizard. */
    val ships: List<String>,
    val verified: Boolean = false,
)

data class Catalog(
    val categories: List<Category>,
    val apps: List<AppEntry>,
    val bundles: List<Bundle>,
    val roms: List<RomProfile>,
) {
    val appsById: Map<String, AppEntry> = apps.associateBy { it.id }
    val categoriesById: Map<String, Category> = categories.associateBy { it.id }
}
