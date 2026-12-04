package org.fosssuite.catalog

import org.fosssuite.model.Catalog
import org.fosssuite.model.RomProfile

/** Pure selection logic, kept free of Android types so it can be unit-tested on the JVM. */
object SelectionPlanner {

    /** Categories touched by the chosen bundles, in catalog display order. */
    fun candidateCategories(catalog: Catalog, bundleIds: Set<String>): List<String> {
        val used = bundleAppIds(catalog, bundleIds)
            .mapNotNull { catalog.appsById[it]?.category }
            .toSet()
        return catalog.categories.map { it.id }.filter { it in used }
    }

    /**
     * Default pick per category (category id -> app id).
     * Skipped: apps already installed, and (when [skipShipped] is true) categories the ROM already ships.
     * The first bundle app in a category wins; the user can change it in the review step.
     */
    fun defaults(
        catalog: Catalog,
        bundleIds: Set<String>,
        rom: RomProfile,
        installedPackages: Set<String>,
        skipShipped: Boolean = true,
    ): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (id in bundleAppIds(catalog, bundleIds)) {
            val app = catalog.appsById[id] ?: continue
            if (app.packageName in installedPackages) continue
            if (skipShipped && app.category in rom.ships) continue
            out.putIfAbsent(app.category, app.id)
        }
        return out
    }

    private fun bundleAppIds(catalog: Catalog, bundleIds: Set<String>): List<String> =
        catalog.bundles.filter { it.id in bundleIds }.flatMap { it.apps }
}
