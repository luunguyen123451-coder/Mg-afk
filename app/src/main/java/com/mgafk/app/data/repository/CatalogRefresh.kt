package com.mgafk.app.data.repository

/**
 * When to fetch the MG API catalogue again during a session. Pure logic, no Android, no network:
 * the caller does the reload when [tryAcquire] lets it.
 *
 * The limit holds for every cause together (game version change, unknown id, empty category),
 * so two sessions on rooms of different versions cannot make the app reload in a loop.
 */
class CatalogRefresh(private val minIntervalMs: Long = 5 * 60_000L) {

    private var lastVersion: String? = null
    private var lastReloadMs: Long? = null

    /**
     * Remembers the game [version] seen at a connection. The first one is only remembered,
     * since the catalogue loaded at launch is fresh; a version different from the previous one
     * returns true.
     */
    @Synchronized
    fun onGameVersion(version: String): Boolean {
        if (version.isBlank()) return false
        val previous = lastVersion
        lastVersion = version
        return previous != null && previous != version
    }

    /** The ids of [ids] the catalogue does not know, in order and without duplicates. */
    fun unknownIds(ids: Collection<String>, isKnown: (String) -> Boolean): List<String> =
        ids.filter { it.isNotBlank() && !isKnown(it) }.distinct()

    /** True at most once every [minIntervalMs]: the caller may reload now. */
    @Synchronized
    fun tryAcquire(nowMs: Long): Boolean {
        val last = lastReloadMs
        if (last != null && nowMs - last < minIntervalMs) return false
        lastReloadMs = nowMs
        return true
    }
}
