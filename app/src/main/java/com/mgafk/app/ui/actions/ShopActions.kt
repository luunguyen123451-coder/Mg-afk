package com.mgafk.app.ui.actions

import com.mgafk.app.data.AppLog
import com.mgafk.app.data.model.ShopSnapshot
import com.mgafk.app.data.model.WatchlistItem
import com.mgafk.app.data.model.WsLog
import com.mgafk.app.data.repository.ShopStock
import com.mgafk.app.data.repository.WatchlistManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Pause between two purchase commands so the server is not flooded. */
private const val WATCHLIST_BUY_DELAY_MS = 150L

/** Same rollback window as a manual buy: the server confirms within this, else stock is restored. */
private const val PURCHASE_ROLLBACK_MS = 5_000L

/** Buying from the shops. */
class ShopActions(private val ctx: SessionContext) {
    // Optimistic purchase: decrement stock locally, send to server, rollback if no confirmation
    private val pendingPurchaseJobs = mutableMapOf<String, Job>()

    /** How many of an item each pending rollback puts back, keyed like [pendingPurchaseJobs]. */
    private val pendingCounts = mutableMapOf<String, Int>()

    /** One auto-buy engine per live session. */
    private val watchlistManagers = mutableMapOf<String, WatchlistManager>()

    fun purchaseShopItem(sessionId: String, shopType: String, itemName: String) {
        buy(sessionId, shopType, itemName, all = false)
    }

    fun purchaseAllShopItem(sessionId: String, shopType: String, itemName: String) {
        buy(sessionId, shopType, itemName, all = true)
    }

    /** Buys one [itemName], or every one left when [all], and takes them off the stock right away. */
    private fun buy(sessionId: String, shopType: String, itemName: String, all: Boolean) {
        val actions = ctx.actions(sessionId) ?: return
        val session = ctx.session(sessionId) ?: return
        val shop = session.shops.find { it.type == shopType } ?: return
        val currentStock = shop.itemStocks[itemName] ?: 0
        if (currentStock <= 0) return
        val count = if (all) currentStock else 1

        ctx.updateSession(sessionId) { s -> s.copy(shops = ShopStock.take(s.shops, shopType, itemName, count)) }
        // The game's own itemType for the entry: buying does not need the MG API catalogue.
        val itemType = shop.itemTypes[itemName]
        repeat(count) { actions.purchaseShopItem(shopType, itemName, itemType) }

        // Rollback after 5s if server hasn't confirmed (ShopsChanged would cancel this first).
        // Only this purchase is put back, so any bought since stays bought.
        val key = "$sessionId:$shopType:$itemName"
        // A purchase of the same item still waiting folds into this one's rollback.
        val unconfirmed = count + (if (pendingPurchaseJobs[key]?.isActive == true) pendingCounts[key] ?: 0 else 0)
        pendingCounts[key] = unconfirmed
        pendingPurchaseJobs[key]?.cancel()
        pendingPurchaseJobs[key] = ctx.scope.launch {
            delay(PURCHASE_ROLLBACK_MS)
            ctx.updateSession(sessionId) { s -> s.copy(shops = ShopStock.giveBack(s.shops, shopType, itemName, unconfirmed)) }
            pendingPurchaseJobs.remove(key)
            pendingCounts.remove(key)
            ctx.state.update { it.copy(purchaseError = "Purchase failed: $itemName") }
            delay(3000)
            ctx.state.update { if (it.purchaseError == "Purchase failed: $itemName") it.copy(purchaseError = "") else it }
        }
    }

    // ── Watchlist auto-buy ──────────────────────────────────────────────────

    /**
     * Evaluates the watchlist against fresh [shops]. [restockedTypes] are shops whose stock
     * rolled over, so their bought cache clears before the new cycle buys.
     */
    internal fun runWatchlistAutoBuy(
        sessionId: String,
        shops: List<ShopSnapshot>,
        restockedTypes: Set<String>,
    ) {
        val items: List<WatchlistItem> = ctx.state.value.watchlist
        if (items.isEmpty()) return
        val manager = watchlistManagers.getOrPut(sessionId) {
            WatchlistManager(
                sessionId = sessionId,
                onLog = { message ->
                    ctx.updateSessionInMemory(sessionId) { s ->
                        val entry = WsLog(
                            timestamp = System.currentTimeMillis(),
                            level = "info",
                            event = "Watchlist",
                            detail = message,
                        )
                        s.copy(wsLogs = (listOf(entry) + s.wsLogs).take(100))
                    }
                },
                buy = { shopType, itemId, itemType, quantity ->
                    purchaseWatchlistAll(sessionId, shopType, itemId, itemType, quantity)
                },
            )
        }
        manager.setItems(items)
        ctx.scope.launch { manager.onShopsUpdated(shops, restockedTypes) }
    }

    /** Drops a session's watchlist cycle after disconnect/reconnect. */
    internal fun resetWatchlist(sessionId: String) {
        watchlistManagers.remove(sessionId)?.reset()
    }

    /**
     * Auto-buy path: optimistic stock decrement like a manual buy-all, but the purchase
     * commands go out [WATCHLIST_BUY_DELAY_MS] apart. No failure banner on timeout — the
     * watchlist retries on the next restock.
     */
    private fun purchaseWatchlistAll(
        sessionId: String,
        shopType: String,
        itemName: String,
        itemType: String?,
        count: Int,
    ) {
        val actions = ctx.actions(sessionId) ?: return
        val session = ctx.session(sessionId) ?: return
        val shop = session.shops.find { it.type == shopType } ?: return
        val available = shop.itemStocks[itemName] ?: 0
        if (available <= 0) return
        val qty = minOf(count, available)

        ctx.updateSession(sessionId) { s -> s.copy(shops = ShopStock.take(s.shops, shopType, itemName, qty)) }

        val key = "$sessionId:$shopType:$itemName"
        pendingPurchaseJobs[key]?.cancel()
        pendingCounts[key] = qty
        pendingPurchaseJobs[key] = ctx.scope.launch {
            repeat(qty) { i ->
                actions.purchaseShopItem(shopType, itemName, itemType)
                if (i < qty - 1) delay(WATCHLIST_BUY_DELAY_MS)
            }
            delay(PURCHASE_ROLLBACK_MS)
            ctx.updateSession(sessionId) { s -> s.copy(shops = ShopStock.giveBack(s.shops, shopType, itemName, qty)) }
            pendingPurchaseJobs.remove(key)
            pendingCounts.remove(key)
            AppLog.d("ShopActions", "[$sessionId] Watchlist buy of $itemName unconfirmed, stock restored")
        }
    }

    /** The server confirmed the shops: this session's purchases need no rollback any more. */
    internal fun cancelPendingPurchases(sessionId: String) {
        pendingPurchaseJobs.cancelForSession(sessionId)
        pendingCounts.keys.removeAll { it.startsWith("$sessionId:") }
    }
}
