package com.mgafk.app.ui.screens.shops

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mgafk.app.data.model.ShopSnapshot
import com.mgafk.app.data.model.WatchlistItem
import com.mgafk.app.data.repository.MgApi
import com.mgafk.app.ui.components.AppCard
import com.mgafk.app.ui.components.SpriteImage
import com.mgafk.app.ui.theme.AppTheme

/**
 * Watchlist: tracked items are bought automatically every time their shop restocks.
 * Ported from the secondary repo, restyled with the main app's theme tokens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatchlistCard(
    watchlist: List<WatchlistItem>,
    shops: List<ShopSnapshot>,
    onAdd: (shopType: String, itemId: String) -> Unit,
    onRemove: (shopType: String, itemId: String) -> Unit,
    onExport: () -> String = { "" },
    onImport: (String) -> Boolean = { false },
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    val colors = AppTheme.colors

    AppCard(
        title = "Watchlist",
        persistKey = "watchlist",
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceHigh)
                        .border(1.dp, colors.outline, CircleShape)
                        .clickable { showImportDialog = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.FileUpload,
                        contentDescription = "Import watchlist",
                        tint = colors.textMuted,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceHigh)
                        .border(1.dp, colors.outline, CircleShape)
                        .clickable { showExportDialog = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.FileDownload,
                        contentDescription = "Export watchlist",
                        tint = colors.textMuted,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = 0.15f))
                        .clickable { showAddDialog = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add watchlist item",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        },
    ) {
        if (watchlist.isEmpty()) {
            Text(
                text = "No items — tap + to add. The app auto-buys them when the shop restocks.",
                color = colors.textMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                watchlist.forEach { item ->
                    WatchlistChip(
                        item = item,
                        onRemove = { onRemove(item.shopType, item.itemId) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Auto-buy all stock on restock",
                color = colors.textMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }

    if (showAddDialog) {
        AddWatchlistDialog(
            shops = shops,
            existingWatchlist = watchlist,
            onAdd = { shopType, itemId ->
                onAdd(shopType, itemId)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }

    if (showExportDialog) {
        ExportWatchlistDialog(
            json = onExport(),
            onDismiss = { showExportDialog = false },
        )
    }

    if (showImportDialog) {
        ImportWatchlistDialog(
            onImport = { text ->
                val ok = onImport(text)
                if (ok) showImportDialog = false
                ok
            },
            onDismiss = { showImportDialog = false },
        )
    }
}

@Composable
private fun ExportWatchlistDialog(json: String, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val colors = AppTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export watchlist", color = colors.textPrimary) },
        text = {
            Column {
                Text(
                    text = "Copy this and paste it back in on a new install:",
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .border(1.dp, colors.outline, RoundedCornerShape(8.dp))
                        .background(colors.surfaceHigh, RoundedCornerShape(8.dp))
                        .padding(8.dp),
                ) {
                    Text(text = json, color = colors.textPrimary, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(json))
                onDismiss()
            }) { Text("Copy & close") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun ImportWatchlistDialog(onImport: (String) -> Boolean, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    val colors = AppTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import watchlist", color = colors.textPrimary) },
        text = {
            Column {
                Text(
                    text = "Paste a watchlist export below. This replaces your current watchlist.",
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; failed = false },
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp),
                )
                if (failed) {
                    Text(
                        text = "Could not read that - check you copied the whole export.",
                        color = colors.bad,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!onImport(text)) failed = true
            }) { Text("Import") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun WatchlistChip(
    item: WatchlistItem,
    onRemove: () -> Unit,
) {
    val colors = AppTheme.colors
    val displayName = MgApi.itemDisplayName(item.itemId)
    val spriteCategory = when (item.shopType) {
        "seed" -> "plants"
        "tool" -> "items"
        "egg" -> "eggs"
        "dawn" -> "plants"
        "snow" -> "plants"
        "spooky" -> when {
            item.itemId.lowercase().contains("egg") -> "eggs"
            else -> "plants"
        }
        "thunder" -> when {
            item.itemId.lowercase().contains("egg") -> "eggs"
            item.itemId.lowercase().let { it.contains("ward") || it.contains("shard") } -> "items"
            else -> "plants"
        }
        "amber" -> when {
            item.itemId.lowercase().contains("egg") -> "eggs"
            item.itemId.lowercase().let {
                it.contains("shard") || it.contains("capsule") ||
                    it.contains("hunger") || it.contains("strength")
            } -> "items"
            else -> "plants"
        }
        "rain" -> if (item.itemId.lowercase().contains("ward")) "items" else "plants"
        else -> "items"
    }
    val spriteUrl = MgApi.findItem(item.itemId)?.sprite?.let {
        MgApi.spriteUrl(spriteCategory, it.removeSuffix(".png"))
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .border(1.dp, colors.outline, RoundedCornerShape(20.dp))
            .background(colors.surfaceHigh, RoundedCornerShape(20.dp))
            .padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
    ) {
        if (spriteUrl != null) {
            SpriteImage(
                url = spriteUrl,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = displayName,
            color = colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(2.dp))
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .clickable { onRemove() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove",
                tint = colors.textMuted,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}

@Composable
private fun AddWatchlistDialog(
    shops: List<ShopSnapshot>,
    existingWatchlist: List<WatchlistItem>,
    onAdd: (shopType: String, itemId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    val existing = existingWatchlist.map { it.shopType to it.itemId }.toSet()

    fun weatherItems(shopType: String): List<MgApi.GameEntry> {
        val liveItems = shops.find { it.type == shopType }?.itemNames
            ?.mapNotNull { MgApi.findItem(it) } ?: emptyList()
        val allKnown = MgApi.getPlants().values.filter { entry ->
            entry.id.contains(shopType, ignoreCase = true) ||
                liveItems.any { live -> live.id == entry.id }
        }
        return (liveItems + allKnown)
            .distinctBy { it.id }
            .filter { (shopType to it.id) !in existing }
            .sortedBy { it.name }
    }

    fun liveOrFallback(
        type: String,
        eggKeywords: List<String> = emptyList(),
        plantKeywords: List<String> = emptyList(),
        itemKeywords: List<String> = emptyList(),
    ): List<MgApi.GameEntry> {
        val live = shops.find { it.type == type }?.itemNames
            ?.mapNotNull { MgApi.findItem(it) } ?: emptyList()
        val liveFiltered = live.filter { (type to it.id) !in existing }
        if (liveFiltered.isNotEmpty()) return liveFiltered.sortedBy { it.name }
        val eggs = if (eggKeywords.isEmpty()) emptyList() else
            MgApi.getEggs().values.filter { e ->
                eggKeywords.any { k -> e.id.lowercase().contains(k) }
            }.filter { (type to it.id) !in existing }
        val plants = if (plantKeywords.isEmpty()) emptyList() else
            MgApi.getPlants().values.filter { p ->
                plantKeywords.any { k -> p.id.lowercase().contains(k) }
            }.filter { (type to it.id) !in existing }
        val items = if (itemKeywords.isEmpty()) emptyList() else
            MgApi.getItems().values.filter { i ->
                itemKeywords.any { k -> i.id.lowercase().contains(k) }
            }.filter { (type to it.id) !in existing }
        return (eggs + plants + items).distinctBy { it.id }.sortedBy { it.name }
    }

    val regularEggs = MgApi.getEggs().values
        .filter { e -> listOf("dawn", "snow", "thunder", "amber", "rain", "frost").none { k -> e.id.lowercase().contains(k) } }
        .filter { ("egg" to it.id) !in existing }
        .sortedBy { it.name }

    val groupedItems = remember(existingWatchlist, shops) {
        mapOf(
            "seed" to MgApi.getPlants().values
                .filter { ("seed" to it.id) !in existing }
                .sortedBy { it.name },
            "tool" to MgApi.getItems().values
                .filter { ("tool" to it.id) !in existing }
                .sortedBy { it.name },
            "egg" to regularEggs,
            "dawn" to liveOrFallback(
                type = "dawn",
                eggKeywords = listOf("dawn"),
                plantKeywords = listOf("dawn", "dawnbinder", "dawnbreaker", "moonbinder"),
            ),
            "snow" to liveOrFallback(
                type = "snow",
                eggKeywords = listOf("snow", "frost"),
                plantKeywords = listOf("snow", "frost", "ice", "frozen", "blizzard"),
                itemKeywords = listOf("snowward", "snow_ward", "snow ward"),
            ),
            "thunder" to liveOrFallback(
                type = "thunder",
                eggKeywords = listOf("thunder"),
                plantKeywords = listOf("thunder", "storm", "cattail", "cardoon", "prickly", "milkcap", "stormcap"),
                itemKeywords = listOf("thunderward", "thunder_ward", "thunder ward"),
            ),
            "amber" to liveOrFallback(
                type = "amber",
                eggKeywords = listOf("amber"),
                plantKeywords = listOf("ember", "amber", "persimmon", "habanero", "marigold", "moonbinder"),
                itemKeywords = listOf(
                    "hunger", "xp", "strength", "hungershard", "xpshard", "strengthshard",
                    "hunger_shard", "xp_shard", "strength_shard", "amber capsule", "ambercapsule",
                ),
            ),
            "rain" to liveOrFallback(
                type = "rain",
                plantKeywords = listOf("clover", "delphinium", "mushroom", "violet", "rain", "cort"),
                itemKeywords = listOf("rainward", "rain_ward", "rain ward"),
            ),
            "spooky" to liveOrFallback(
                type = "spooky",
                eggKeywords = listOf("spooky", "ghost"),
                plantKeywords = listOf("ghost", "foxfire", "spook", "pumpkin", "bat"),
                itemKeywords = listOf("carving", "haunt", "lantern", "candy", "web"),
            ),
        )
    }

    val tabLabels = listOf("Seed", "Tool", "Egg", "Dawn", "Snow", "Thunder", "Amber", "Rain", "Spooky")
    val tabTypes = listOf("seed", "tool", "egg", "dawn", "snow", "thunder", "amber", "rain", "spooky")
    var selectedTab by remember { mutableStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    AlertDialog(
        onDismissRequest = {
            focusManager.clearFocus()
            onDismiss()
        },
        title = { Text("Add to Watchlist", color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Pick an item — it is bought automatically when the shop restocks.",
                    color = colors.textMuted,
                    fontSize = 13.sp,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, colors.outline, RoundedCornerShape(8.dp))
                        .clip(RoundedCornerShape(8.dp)),
                ) {
                    tabLabels.forEachIndexed { index, label ->
                        val selected = selectedTab == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (selected) colors.accent.copy(alpha = 0.12f) else colors.surfaceHigh)
                                .clickable {
                                    selectedTab = index
                                    searchQuery = ""
                                    focusManager.clearFocus()
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (selected) colors.textPrimary else colors.textMuted,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search…", color = colors.textMuted, fontSize = 13.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(),
                )

                val shopType = tabTypes[selectedTab]
                val items = groupedItems[shopType]
                    ?.filter { searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true) }
                    ?: emptyList()

                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (items.isEmpty()) {
                        item {
                            Text(
                                "No items here",
                                color = colors.textMuted,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                    } else {
                        items(items.size) { index ->
                            val entry = items[index]
                            val spriteCategory = when (shopType) {
                                "seed" -> "plants"
                                "tool" -> "items"
                                "egg" -> "eggs"
                                "dawn" -> "plants"
                                "snow" -> "plants"
                                "thunder" -> when {
                                    entry.id.lowercase().contains("egg") -> "eggs"
                                    entry.id.lowercase().let { it.contains("ward") || it.contains("shard") } -> "items"
                                    else -> "plants"
                                }
                                "amber" -> when {
                                    entry.id.lowercase().contains("egg") -> "eggs"
                                    entry.id.lowercase().let {
                                        it.contains("shard") || it.contains("capsule") ||
                                            it.contains("hunger") || it.contains("strength")
                                    } -> "items"
                                    else -> "plants"
                                }
                                "snow" -> when {
                                    entry.id.lowercase().contains("egg") -> "eggs"
                                    entry.id.lowercase().contains("ward") -> "items"
                                    else -> "plants"
                                }
                                "rain" -> if (entry.id.lowercase().contains("ward")) "items" else "plants"
                                else -> "items"
                            }
                            val spriteUrl = entry.sprite?.let {
                                MgApi.spriteUrl(spriteCategory, it.removeSuffix(".png"))
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        focusManager.clearFocus()
                                        onAdd(shopType, entry.id)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                if (spriteUrl != null) {
                                    SpriteImage(
                                        url = spriteUrl,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = entry.name,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = {
                focusManager.clearFocus()
                onDismiss()
            }) {
                Text("Close", color = colors.textMuted)
            }
        },
    )
}
