package org.fosssuite.catalog

import android.content.Context
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.fosssuite.model.AppEntry
import org.fosssuite.model.Bundle
import org.fosssuite.model.Catalog
import org.fosssuite.model.Category
import org.fosssuite.model.RomProfile

/** Loads the catalog snapshot bundled in assets, so the wizard works before any network call. */
class CatalogRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): Catalog {
        val categories = json.decodeFromString(
            ListSerializer(Category.serializer()), read("catalog/categories.json"),
        ).sortedBy { it.order }
        val apps = list("catalog/apps").flatMap {
            json.decodeFromString(ListSerializer(AppEntry.serializer()), read("catalog/apps/$it"))
        }
        val bundles = list("catalog/bundles").map {
            json.decodeFromString(Bundle.serializer(), read("catalog/bundles/$it"))
        }
        val roms = json.decodeFromString(
            ListSerializer(RomProfile.serializer()), read("catalog/roms.json"),
        )
        return Catalog(categories, apps, bundles, roms)
    }

    private fun list(dir: String): List<String> =
        (context.assets.list(dir) ?: emptyArray()).filter { it.endsWith(".json") }.sorted()

    private fun read(path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }
}
