package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Masks
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.data.ItemCatalog
import com.example.game.model.EquipSlot
import com.example.game.model.GameUiState
import com.example.game.model.InventoryItem
import com.example.game.model.ItemCategory
import com.example.game.model.MaxStatus
import com.example.ui.theme.EnergyCyan
import com.example.ui.theme.FoodOrange
import com.example.ui.theme.GeigerAmber
import com.example.ui.theme.GeigerGreen
import com.example.ui.theme.GeigerRed
import com.example.ui.theme.WaterBlue
import java.util.Locale

// Palette faithful to the user's "INVENTARIO - MOCHILA DE SUPERVIVENCIA" reference (photo 2)
private val InvOuterFrame = Color(0xFF1A2226)
private val InvPanelBg = Color(0xFF232E33)
private val InvPanelBorder = Color(0xFF4C5F66)
private val InvCanvasBg = Color(0xFF393E36)
private val InvCanvasSlot = Color(0xFF292E28)
private val InvStrapLeather = Color(0xFF634D38)
private val InvStrapDark = Color(0xFF3D2E20)
private val InvSelectGlow = Color(0xFF8CF08A)
private val InvText = Color(0xFFEBE8DF)
private val InvMuted = Color(0xFFA0ADB3)

/**
 * Full tactical 3-column survival backpack UI matching the user's reference photo #2:
 * - Top bar: Title, status icons, live load/capacity meter
 * - Left column: Interactive equip slots (Cabeza/Torso/Piernas/Calzado/Arma/Mano) around art_hero_max + vitals
 * - Center column: Compact category filter chips + strapped leather/canvas 5-column item grid
 * - Right column: Live item inspector card with enlarged art, stat deltas, Usar/Equipar & Soltar buttons
 * - Bottom strip: Max companion status & Cerrar button
 */
@Composable
fun SurvivalBackpackOverlay(
    state: GameUiState,
    onUseOrEquip: (String) -> Unit,
    onDrop: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedCategory by remember { mutableStateOf<ItemCategory?>(null) }
    val filtered = state.inventory.filter { inst ->
        selectedCategory == null || ItemCatalog.get(inst.itemId).category == selectedCategory
    }

    var selectedUid by remember { mutableStateOf(filtered.firstOrNull()?.uid) }
    LaunchedEffect(filtered.map { it.uid }) {
        if (selectedUid == null || filtered.none { it.uid == selectedUid }) {
            selectedUid = filtered.firstOrNull()?.uid
        }
    }
    val selectedItem = state.inventory.find { it.uid == selectedUid } ?: filtered.firstOrNull()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC90D1214))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = InvOuterFrame,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp)
                .border(2.dp, InvPanelBorder, RoundedCornerShape(10.dp))
                .clickable(enabled = false) {}
                .testTag("backpack_overlay"),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // ===== TOP HEADER BAR =====
                TopBackpackBar(state)

                // ===== 3-COLUMN MAIN CONTENT =====
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // LEFT: Character showcase + 6 interactive equip slots + vitals
                    CharacterEquipColumn(
                        state = state,
                        onSlotTap = { slotItem, fallbackCat ->
                            if (slotItem != null) {
                                // Select & quick-unequip toggle if already selected!
                                if (selectedUid == slotItem.uid) {
                                    onUseOrEquip(slotItem.uid)
                                } else {
                                    selectedUid = slotItem.uid
                                }
                            } else {
                                selectedCategory = fallbackCat
                            }
                        },
                        modifier = Modifier.weight(0.30f).fillMaxHeight(),
                    )

                    // CENTER: Compact filter chips + strapped leather/canvas 5-column grid
                    StrappedGridColumn(
                        state = state,
                        filtered = filtered,
                        selectedCategory = selectedCategory,
                        selectedUid = selectedItem?.uid,
                        onSelectCategory = { selectedCategory = it },
                        onSelectItem = { selectedUid = it.uid },
                        modifier = Modifier.weight(0.41f).fillMaxHeight(),
                    )

                    // RIGHT: Live item inspector card
                    ItemInspectorColumn(
                        state = state,
                        item = selectedItem,
                        onUseOrEquip = onUseOrEquip,
                        onDrop = onDrop,
                        modifier = Modifier.weight(0.29f).fillMaxHeight(),
                    )
                }

                // ===== BOTTOM MAX BAR & CLOSE =====
                BottomMaxStrip(state = state, onDismiss = onDismiss)
            }
        }
    }
}

@Composable
private fun TopBackpackBar(state: GameUiState) {
    val loadPct = if (state.maxSlots > 0) (state.usedSlots.toFloat() / state.maxSlots).coerceIn(0f, 1f) else 0f
    val loadCol = when {
        loadPct > 0.85f -> GeigerRed
        loadPct > 0.65f -> GeigerAmber
        else -> GeigerGreen
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(InvPanelBg)
            .border(1.dp, InvPanelBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Backpack, null, tint = InvText, modifier = Modifier.size(18.dp))
            Text(
                "INVENTARIO - MOCHILA DE SUPERVIVENCIA",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, letterSpacing = 0.6.sp),
                color = InvText,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.Radar, null, tint = if (state.geigerUnlocked) GeigerGreen else InvMuted, modifier = Modifier.size(16.dp))
            Icon(Icons.Default.Shield, null, tint = if (state.radProtectionPct > 0) WaterBlue else InvMuted, modifier = Modifier.size(16.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "CARGA: ${state.usedSlots} / ${state.maxSlots} esp. · Equipo (arma/traje/máscara/mochila) libre",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = InvText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .width(88.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF141B1E)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(loadPct)
                            .height(6.dp)
                            .background(loadCol),
                    )
                }
            }
        }
    }
}

@Composable
private fun CharacterEquipColumn(
    state: GameUiState,
    onSlotTap: (InventoryItem?, ItemCategory?) -> Unit,
    modifier: Modifier = Modifier,
) {
    fun eqItem(slot: EquipSlot): InventoryItem? =
        state.equipped[slot]?.let { uid -> state.inventory.find { it.uid == uid } }

    val mask = eqItem(EquipSlot.MASK)
    val suit = eqItem(EquipSlot.SUIT)
    val boots = eqItem(EquipSlot.BOOTS)
    val weapon = eqItem(EquipSlot.WEAPON)
    val flashlight = eqItem(EquipSlot.FLASHLIGHT)
    val backpack = eqItem(EquipSlot.BACKPACK)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(InvPanelBg)
            .border(1.dp, InvPanelBorder, RoundedCornerShape(8.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // Left equip stack: CABEZA, TORSO, CALZADO
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EquipSlotTile("CABEZA", mask, Icons.Default.Masks, "Gorro negro") { onSlotTap(mask, ItemCategory.EXPLORACION) }
                EquipSlotTile("TORSO", suit, Icons.Default.Checkroom, "Chaqueta") { onSlotTap(suit, ItemCategory.EXPLORACION) }
                EquipSlotTile("CALZADO", boots, Icons.Default.Shield, "Tenis B/N") { onSlotTap(boots, ItemCategory.EXPLORACION) }
            }

            // Center full-body protagonist + Max pixel artwork!
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF1D262B), Color(0xFF283438), Color(0xFF1F272B))
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.art_hero_max),
                    contentDescription = "Protagonista y Max",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(2.dp),
                )
            }

            // Right equip stack: ARMA, MANO, MOCHILA
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EquipSlotTile("ARMA", weapon, Icons.Default.Warning, "Vacío") { onSlotTap(weapon, ItemCategory.ARMAS) }
                EquipSlotTile("MANO", flashlight, Icons.Default.FlashlightOn, "Vacío") { onSlotTap(flashlight, ItemCategory.EXPLORACION) }
                EquipSlotTile("MOCHILA", backpack, Icons.Default.Backpack, "Base") { onSlotTap(backpack, ItemCategory.EXPLORACION) }
            }
        }

        Spacer(Modifier.height(4.dp))
        // Vitals summary matching photo 2!
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1A2226))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MiniStat(Icons.Default.Favorite, "SALUD", "${state.health.toInt()}%", GeigerRed)
                MiniStat(Icons.Default.FlashlightOn, "ENERG", "${state.energy.toInt()}%", EnergyCyan)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MiniStat(Icons.Default.WaterDrop, "SED", "${state.thirst.toInt()}%", WaterBlue)
                MiniStat(
                    Icons.Default.Warning,
                    "RAD",
                    String.format(Locale.US, "%.0f mSv", state.radTotalMSv),
                    if (state.currentRadMicroSv >= 5f) GeigerRed else GeigerAmber,
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MiniStat(Icons.Default.LocalFireDepartment, "COMIDA", "${state.food.toInt()}%", FoodOrange)
                Text("PROT -${state.radProtectionPct}%", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = WaterBlue)
            }
        }
    }
}

@Composable
private fun EquipSlotTile(
    label: String,
    item: InventoryItem?,
    emptyIcon: ImageVector,
    emptyText: String,
    onClick: () -> Unit,
) {
    val def = item?.let { ItemCatalog.get(it.itemId) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp), color = InvMuted, maxLines = 1)
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF192125))
                .border(1.2.dp, def?.rarity?.color ?: InvPanelBorder, RoundedCornerShape(6.dp))
                .clickable(onClick = onClick)
                .testTag("equip_slot_${label.lowercase()}"),
            contentAlignment = Alignment.Center,
        ) {
            if (def != null) {
                PixelItemIcon(def, modifier = Modifier.fillMaxSize().padding(3.dp))
            } else {
                Icon(emptyIcon, emptyText, tint = InvMuted.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun MiniStat(icon: ImageVector, label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(10.dp))
        Text("$label:", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = InvMuted)
        Text(value, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StrappedGridColumn(
    state: GameUiState,
    filtered: List<InventoryItem>,
    selectedCategory: ItemCategory?,
    selectedUid: String?,
    onSelectCategory: (ItemCategory?) -> Unit,
    onSelectItem: (InventoryItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Compact category chips above the strapped backpack grid
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CompactFilterPill("Todo", selectedCategory == null) { onSelectCategory(null) }
            CompactFilterPill("Comida", selectedCategory == ItemCategory.COMIDA_AGUA) { onSelectCategory(ItemCategory.COMIDA_AGUA) }
            CompactFilterPill("Médico", selectedCategory == ItemCategory.MEDICO) { onSelectCategory(ItemCategory.MEDICO) }
            CompactFilterPill("Expl.", selectedCategory == ItemCategory.EXPLORACION) { onSelectCategory(ItemCategory.EXPLORACION) }
            CompactFilterPill("Armas", selectedCategory == ItemCategory.ARMAS) { onSelectCategory(ItemCategory.ARMAS) }
            CompactFilterPill("Llaves", selectedCategory == ItemCategory.LLAVES) { onSelectCategory(ItemCategory.LLAVES) }
        }

        // Leather-strapped canvas backpack container matching photo 2!
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(InvCanvasBg)
                .border(2.5.dp, InvStrapDark, RoundedCornerShape(8.dp)),
        ) {
            // Top & bottom decorative leather straps with dark stitch lines
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(InvStrapLeather)
                    .border(1.dp, InvStrapDark),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(InvStrapLeather)
                    .border(1.dp, InvStrapDark),
            )

            val minSlots = maxOf(20, ((filtered.size + 4) / 5) * 5)
            val displayList: List<InventoryItem?> = List(minSlots) { idx -> filtered.getOrNull(idx) }

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(displayList) { inst ->
                    if (inst != null) {
                        val def = ItemCatalog.get(inst.itemId)
                        val isSelected = inst.uid == selectedUid
                        val isEquipped = state.equipped.values.contains(inst.uid)
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(5.dp))
                                .background(InvCanvasSlot)
                                .border(
                                    width = if (isSelected) 2.2.dp else 1.2.dp,
                                    color = if (isSelected) InvSelectGlow else def.rarity.color.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(5.dp),
                                )
                                .clickable { onSelectItem(inst) }
                                .testTag("grid_item_${def.id}"),
                        ) {
                            PixelItemIcon(def, modifier = Modifier.fillMaxSize().padding(3.dp))
                            if (isEquipped) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(2.dp)
                                        .size(8.dp)
                                        .background(InvSelectGlow, CircleShape)
                                        .border(1.dp, Color(0xFF141B14), CircleShape),
                                )
                            }
                            val badgeText = when {
                                def.maxUses > 1 -> "${inst.usesRemaining}/${def.maxUses}"
                                inst.quantity > 1 -> "x${inst.quantity}"
                                else -> null
                            }
                            if (badgeText != null) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                    color = InvText,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .background(Color(0xCC121716), RoundedCornerShape(2.dp))
                                        .padding(horizontal = 2.dp),
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(5.dp))
                                .background(InvCanvasSlot.copy(alpha = 0.65f))
                                .border(1.dp, Color(0xFF4F544B).copy(alpha = 0.5f), RoundedCornerShape(5.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactFilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = if (selected) InvSelectGlow.copy(alpha = 0.22f) else InvPanelBg,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .height(48.dp)
            .border(1.dp, if (selected) InvSelectGlow else InvPanelBorder, RoundedCornerShape(6.dp)),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (selected) InvSelectGlow else InvMuted,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ItemInspectorColumn(
    state: GameUiState,
    item: InventoryItem?,
    onUseOrEquip: (String) -> Unit,
    onDrop: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(InvPanelBg)
            .border(1.dp, InvPanelBorder, RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        if (item == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "Selecciona un objeto de la mochila.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InvMuted,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            val def = ItemCatalog.get(item.itemId)
            val isEquipped = state.equipped.values.contains(item.uid)

            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    def.name.uppercase(),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp),
                    color = InvText,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                // Enlarged preview frame
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.radialGradient(listOf(def.rarity.color.copy(alpha = 0.18f), Color(0xFF182024)))
                        )
                        .border(1.dp, def.rarity.color.copy(alpha = 0.7f), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    PixelItemIcon(def, modifier = Modifier.size(66.dp))
                }

                // Rarity pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(def.rarity.color.copy(alpha = 0.2f))
                        .border(1.dp, def.rarity.color, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        "${def.rarity.dot} ${def.rarity.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        color = def.rarity.color,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Text(
                    def.description,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                    color = InvText.copy(alpha = 0.9f),
                )

                // Exact stat delta badges matching photo 2!
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Efecto:", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = InvMuted)
                    Text(def.shortEffect, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = InvSelectGlow, fontWeight = FontWeight.Bold)
                }
                if (def.maxUses > 1) {
                    Text(
                        "USOS: ${item.usesRemaining}/${def.maxUses}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = WaterBlue,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Action buttons row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = { onUseOrEquip(item.uid) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isEquipped) GeigerAmber else Color(0xFF3E6B47),
                        contentColor = InvText,
                    ),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("use_item_${def.id}"),
                ) {
                    Text(
                        text = when {
                            def.equipSlot != null && def.id != "cantimplora_militar" -> if (isEquipped) "QUITAR" else "EQUIPAR"
                            else -> "USAR"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(
                    onClick = { onDrop(item.uid) },
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(48.dp).testTag("drop_item_${def.id}"),
                ) {
                    Icon(Icons.Default.Delete, "Soltar", tint = GeigerRed, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun BottomMaxStrip(state: GameUiState, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(InvPanelBg)
            .border(1.dp, InvPanelBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(
                painter = painterResource(id = R.drawable.portrait_max),
                contentDescription = "Max",
                modifier = Modifier.size(30.dp).clip(CircleShape).border(1.dp, Color(0xFFFFD447), CircleShape),
            )
            Text(
                text = when (state.maxStatus) {
                    MaxStatus.FOLLOWING -> "MAX (Acompañante) · Estado: ${state.maxAlertText ?: "Alerta y fiel"}"
                    MaxStatus.IN_DANGER -> "MAX · ¡Atrapado en la casa (12,12)!"
                    MaxStatus.UNFOUND -> "MAX · Aún no encontrado"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = InvText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            onClick = onDismiss,
            color = Color(0xFF2D3A40),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .height(48.dp)
                .border(1.dp, InvPanelBorder, RoundedCornerShape(6.dp))
                .testTag("close_overlay_button"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                Icon(Icons.Default.Close, "Cerrar", tint = InvText, modifier = Modifier.size(16.dp))
                Text("Cerrar", style = MaterialTheme.typography.labelSmall, color = InvText, fontWeight = FontWeight.Bold)
            }
        }
    }
}
