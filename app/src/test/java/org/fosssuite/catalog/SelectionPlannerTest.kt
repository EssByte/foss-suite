package org.fosssuite.catalog

import org.fosssuite.model.AppEntry
import org.fosssuite.model.Bundle
import org.fosssuite.model.Catalog
import org.fosssuite.model.Category
import org.fosssuite.model.RomProfile
import org.fosssuite.model.Source
import org.junit.Assert.assertEquals
import org.junit.Test

class SelectionPlannerTest {
    private fun app(id: String, cat: String) =
        AppEntry(id, id, cat, "GPL-3.0", "", "pkg.$id", Source("fdroid", "fdroid"))

    private val catalog = Catalog(
        categories = listOf(Category("camera", "Camera", 0), Category("maps", "Maps", 1)),
        apps = listOf(app("cam-a", "camera"), app("cam-b", "camera"), app("maps-a", "maps")),
        bundles = listOf(Bundle("base", "Base", "", listOf("cam-a", "cam-b", "maps-a"))),
        roms = emptyList(),
    )
    private val generic = RomProfile("generic", "Other", emptyList(), emptyList())

    @Test fun firstBundleAppWinsPerCategory() {
        val d = SelectionPlanner.defaults(catalog, setOf("base"), generic, emptySet())
        assertEquals(mapOf("camera" to "cam-a", "maps" to "maps-a"), d)
    }

    @Test fun skipsCategoriesTheRomShips() {
        val rom = generic.copy(ships = listOf("camera"))
        val d = SelectionPlanner.defaults(catalog, setOf("base"), rom, emptySet())
        assertEquals(mapOf("maps" to "maps-a"), d)
    }

    @Test fun keepsShippedCategoriesWhenSkipIsOff() {
        val rom = generic.copy(ships = listOf("camera"))
        val d = SelectionPlanner.defaults(catalog, setOf("base"), rom, emptySet(), skipShipped = false)
        assertEquals(mapOf("camera" to "cam-a", "maps" to "maps-a"), d)
    }

    @Test fun skipsInstalledAppsButFallsThroughToAlternative() {
        val d = SelectionPlanner.defaults(catalog, setOf("base"), generic, setOf("pkg.cam-a"))
        assertEquals("cam-b", d["camera"])
    }

    @Test fun candidateCategoriesFollowCatalogOrder() {
        assertEquals(listOf("camera", "maps"), SelectionPlanner.candidateCategories(catalog, setOf("base")))
    }
}
