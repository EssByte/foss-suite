package org.fosssuite.source

import android.content.Context

/** Stores the newest repository index timestamp seen. Backups are off, so it is never restored. */
class SharedPrefsFreshnessStore(context: Context) : FreshnessStore {
    private val prefs = context.getSharedPreferences("fdroid_index", Context.MODE_PRIVATE)

    override fun lastSeen(): Long = prefs.getLong("last_seen", 0L)

    override fun record(timestamp: Long) {
        // Only ever move forward.
        if (timestamp > lastSeen()) prefs.edit().putLong("last_seen", timestamp).apply()
    }
}
