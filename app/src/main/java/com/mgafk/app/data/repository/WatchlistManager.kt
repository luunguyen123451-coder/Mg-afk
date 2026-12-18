package com.mgafk.app.data.repository

import com.mgafk.app.data.AppLog
import com.mgafk.app.data.model.ShopSnapshot
import com.mgafk.app.data.model.WatchlistItem
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Watchlist auto-buy.
 *
 * Ported from the secondary repo; the restock signal here comes from
 * [com.mgafk.app.ui.actions.ClientEventHandler], which already detects a roll from the shop
 * deadline jump ([restockedTypes]), so the manager only has to (a) clear the bought cache of
 * those shops and (b) send a purchase for every watchlist item that still has stock.
 *
 * Usage:
 *   1. [setItems] when the list changes.
 *   2. [onShopsUpdated] on every ShopsChanged event, with the restock set from the handler.
 *   3. [reset] on disconnect / reconnect.
 *
 * The actual purchase command is handed back through [buy] so [com.mgafk.app.ui.actions.ShopActions]
 * keeps ownership of the optimistic stock decrement and the 5-second rollback.
 */
class WatchlistManager(
    private val sessionId: String,
    private val onLog: (String) -> Unit,
    private val buy: (shopType: String, itemId: String, itemType: String?, quantity: Int) -> Unit,
) {
    companion object {
        private const val TAG = "WatchlistManager"
    }

    private val mutex = Mutex()

    /** Items being watched, refreshed from the ViewModel state before every cycle. */
    @Volatile
    var items: List<WatchlistItem> = emptyList()
        private set

    /** (shopType, itemId) already bought in the current restock cycle. */
    private val boughtThisCycle = mutableSetOf<Pair<String, String>>()

    fun setItems(newItems: List<WatchlistItem>) {
        items = newItems
        AppLog.d(TAG, "[$sessionId] Watchlist updated: ${newItems.size} items")
    }

    /**
     * Evaluates the fresh shop snapshots. [restockedTypes] are the shops whose stock rolled over;
     * their bought cache is cleared first so the new cycle can buy again.
     */
    suspend fun onShopsUpdated(shops: List<ShopSnapshot>, restockedTypes: Set<String>) {
        if (items.isEmpty()) return
        mutex.withLock {
            if (restockedTypes.isNotEmpty()) {
                val cleared = boughtThisCycle.count { it.first in restockedTypes }
                boughtThisCycle.removeAll { it.first in restockedTypes }
                if (cleared > 0) onLog("🔄 Shop restock — cleared $cleared watchlist hit(s)")
            }

            // (shopType, itemId) → (remaining stock, game itemType)
            val available = mutableMapOf<Pair<String, String>, Pair<Int, String?>>()
            for (shop in shops) {
                for ((itemId, stock) in shop.itemStocks) {
                    if (stock > 0) available[shop.type to itemId] = stock to shop.itemTypes[itemId]
                }
            }

            for (entry in items) {
                val key = entry.shopType to entry.itemId
                if (boughtThisCycle.contains(key)) continue
                val (stock, itemType) = available[key] ?: continue
                if (stock <= 0) continue

                onLog("🛒 Watchlist hit: ${entry.shopType}/${entry.itemId} (stock=$stock), buying…")
                AppLog.d(TAG, "[$sessionId] Buying ${entry.shopType}/${entry.itemId} x$stock")
                boughtThisCycle.add(key)
                buy(entry.shopType, entry.itemId, itemType, stock)
            }
        }
    }

    /** Fresh cycle after a disconnect/reconnect. */
    fun reset() {
        boughtThisCycle.clear()
        AppLog.d(TAG, "[$sessionId] Watchlist state reset")
    }
}
