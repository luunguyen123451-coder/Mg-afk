package com.mgafk.app.data.model

import kotlinx.serialization.Serializable

/**
 * One tracked shop item: when its shop restocks, the app buys every unit left in stock.
 *
 * Ported from the secondary repo's Python watchlist (`_do_check_watchlist`).
 */
@Serializable
data class WatchlistItem(
    /** Shop key: "seed", "tool", "egg", "decor", "dawn", "snow", "thunder", "amber", "rain", "spooky". */
    val shopType: String,
    /** Game item id, e.g. "Carrot", "WateringCan", "ThunderEgg". */
    val itemId: String,
)
