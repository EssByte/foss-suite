package org.fosssuite.rom

import android.content.pm.PackageManager
import org.fosssuite.model.RomProfile

object RomDetector {
    /** First profile with a detect package installed; falls back to the profile with no detect packages. */
    fun detect(roms: List<RomProfile>, pm: PackageManager): RomProfile =
        roms.firstOrNull { rom -> rom.detectPackages.any { isInstalled(pm, it) } }
            ?: roms.first { it.detectPackages.isEmpty() }

    fun isInstalled(pm: PackageManager, packageName: String): Boolean =
        try {
            pm.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
}
