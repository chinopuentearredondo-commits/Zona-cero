package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.data.ItemCatalog
import com.example.game.data.WorldMapData
import com.example.game.model.DialogueLine
import com.example.game.model.GameUiState
import com.example.game.model.ItemCategory
import com.example.game.model.MaxStatus
import com.example.game.model.PortraitType
import com.example.game.model.Rarity
import com.example.game.model.RegionId
import com.example.game.model.TileType
import com.example.ui.theme.GeigerAmber
import com.example.ui.theme.GeigerGreen
import com.example.ui.theme.GeigerRed
import com.example.ui.theme.PaperDialogue
import com.example.ui.theme.PaperDialogueBorder
import com.example.ui.theme.PaperInk
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceVariant
import com.example.ui.theme.TacticalText
import com.example.ui.theme.TacticalTextMuted
import com.example.ui.theme.WaterBlue
import java.util.Locale
import kotlin.math.sin

// ==================== 1. GEIGER COUNTER MODAL (USER'S EXACT ART) ====================
@Composable
fun GeigerOverlay(
    state: GameUiState,
    onDismiss: () -> Unit,
) {
    val inf = rememberInfiniteTransition(label = "geiger_wave")
    val phase by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart), label = "phase")

    OverlayScrim(onDismiss = onDismiss) {
        Surface(
            color = TacticalSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .fillMaxHeight(0.88f)
                .border(1.5.dp, GeigerGreen.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
        ) {
            val radColor = when {
                state.currentRadMicroSv >= 5f -> GeigerRed
                state.currentRadMicroSv >= 1f -> GeigerAmber
                else -> GeigerGreen
            }
            Column(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                OverlayHeader("CONTADOR GEIGER", GeigerGreen, onDismiss)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // User's exact attached Geiger counter pixel art with live green telemetry overlay
                    Box(
                        modifier = Modifier
                            .size(196.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1F241D))
                            .border(1.dp, TacticalBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.art_geiger),
                            contentDescription = "Contador Geiger",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(4.dp),
                        )
                        Surface(
                            color = Color(0xE6101B12),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(6.dp)
                                .border(1.dp, radColor, RoundedCornerShape(6.dp)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Canvas(modifier = Modifier.width(68.dp).height(20.dp)) {
                                    val amp = (0.25f + (state.currentRadMicroSv / 8f).coerceAtMost(0.75f)) * size.height * 0.45f
                                    val freq = 4f + (state.currentRadMicroSv * 1.4f).coerceAtMost(12f)
                                    val path = Path()
                                    val steps = 32
                                    for (i in 0..steps) {
                                        val x = size.width * i / steps
                                        val y = size.height / 2f + sin(phase * 6.28f + i * freq / steps * 3.14f) * amp
                                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    }
                                    drawPath(path, radColor, style = Stroke(2.5f))
                                }
                                Text(
                                    String.format(Locale.US, "%.2f µSv", state.currentRadMicroSv),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = radColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column {
                            Text(
                                String.format(Locale.US, "%.2f µSv/h", state.currentRadMicroSv),
                                style = MaterialTheme.typography.headlineMedium,
                                color = radColor,
                            )
                            Text(
                                String.format(Locale.US, "Dosis acumulada: %.1f mSv", state.radTotalMSv),
                                style = MaterialTheme.typography.labelMedium,
                                color = TacticalText,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfoPill("Zona", state.currentRegion.zone.label, state.currentRegion.zone.color)
                            InfoPill("Protección", "-${state.radProtectionPct}%", WaterBlue)
                        }
                        if (state.hasRadLootNearby) {
                            Text(
                                "¡Geiger mejorado detecta radiación / botín cercano!",
                                style = MaterialTheme.typography.labelSmall,
                                color = GeigerAmber,
                            )
                        }
                        Text(
                            "Segura: verde · Amarilla: precaución · Roja: requiere Traje militar (-90%).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TacticalTextMuted,
                        )
                    }
                }
            }
        }
    }
}

// ==================== 2. WATER PURIFIER OVERLAY (USER'S EXACT ART) ====================
@Composable
fun WaterPurifierOverlay(
    state: GameUiState,
    onFillBottle: () -> Unit,
    onPurifyPortable: () -> Unit,
    onPurifyTablet: () -> Unit,
    onRefillCanteen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val filterItem = state.inventory.find { it.itemId == "purificador_portatil" }
    val emptyCount = state.inventory.count { it.itemId == "botella_vacia" }
    val dirtyCount = state.inventory.count { it.itemId == "agua_contaminada" }
    val tabletCount = state.inventory.filter { it.itemId == "tabletas_purificadoras" }.sumOf { it.usesRemaining }
    val hasCanteen = state.inventory.any { it.itemId == "cantimplora_militar" }

    OverlayScrim(onDismiss = onDismiss) {
        Surface(
            color = TacticalSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .fillMaxHeight(0.9f)
                .border(1.5.dp, WaterBlue, RoundedCornerShape(12.dp)),
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                OverlayHeader(state.waterSourceLabel.ifBlank { "Fuente de Agua" }, WaterBlue, onDismiss)
                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(0.45f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.art_water_purifier),
                            contentDescription = "Purificador de Agua Portátil",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(112.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1A2833))
                                .border(1.5.dp, WaterBlue, RoundedCornerShape(10.dp))
                                .padding(4.dp),
                        )
                        Text("🔵 Purificador Portátil (Raro)", style = MaterialTheme.typography.titleSmall, color = WaterBlue)
                        Text(
                            if (filterItem != null) "Filtro: ${filterItem.usesRemaining}/5 usos"
                            else "No lo llevas aún (campamentos, granjas y tiendas).",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalText,
                        )
                        Text("Vacías: $emptyCount · Contaminadas: $dirtyCount", style = MaterialTheme.typography.labelSmall, color = TacticalTextMuted)
                        if (filterItem != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(5) { i ->
                                    Box(
                                        modifier = Modifier
                                            .size(width = 20.dp, height = 7.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(if (i < filterItem.usesRemaining) WaterBlue else Color(0xFF28343D)),
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(0.55f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onFillBottle,
                            colors = ButtonDefaults.buttonColors(containerColor = if (state.waterSourceIsSafe) WaterBlue else GeigerAmber),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("fill_bottle_button"),
                        ) {
                            Icon(Icons.Default.WaterDrop, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.waterSourceIsSafe) "Llenar agua limpia" else "Llenar botella (contaminada)")
                        }
                        Button(
                            onClick = onPurifyPortable,
                            enabled = filterItem != null && (emptyCount > 0 || dirtyCount > 0),
                            colors = ButtonDefaults.buttonColors(containerColor = WaterBlue),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("purify_portable_button"),
                        ) {
                            Text("Purificar con filtro portátil (1 uso)")
                        }
                        OutlinedButton(
                            onClick = onPurifyTablet,
                            enabled = tabletCount > 0 && (emptyCount > 0 || dirtyCount > 0),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("purify_tablet_button"),
                        ) {
                            Text("Tableta Purificadora ($tabletCount disp.)")
                        }
                        if (hasCanteen) {
                            OutlinedButton(
                                onClick = onRefillCanteen,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Text("Rellenar Cantimplora Militar (2L)")
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== 3. BACKPACK / INVENTORY OVERLAY ====================
@Composable
fun InventoryOverlay(
    state: GameUiState,
    onUseOrEquip: (String) -> Unit,
    onDrop: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedCategory by remember { mutableStateOf<ItemCategory?>(null) }
    val filtered = state.inventory.filter { inst ->
        selectedCategory == null || ItemCatalog.get(inst.itemId).category == selectedCategory
    }

    OverlayScrim(onDismiss = onDismiss) {
        Surface(
            color = TacticalSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .widthIn(max = 640.dp)
                .border(1.5.dp, TacticalBorder, RoundedCornerShape(12.dp)),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                OverlayHeader("MOCHILA (${state.usedSlots}/${state.maxSlots})", Color(0xFFFF9B42), onDismiss)

                // Rarity legend matching user's exact 5 colors
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Rarity.entries.forEach { r ->
                        Text("${r.dot}${r.label}", style = MaterialTheme.typography.labelSmall, color = r.color)
                    }
                }

                // Active buffs & conditions summary
                if (state.buffs.isNotEmpty() || state.conditions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.buffs.forEach { b ->
                            InfoPill(b.type.label, "${b.remainingSec / 60}m${b.remainingSec % 60}s", GeigerGreen)
                        }
                        state.conditions.forEach { c ->
                            InfoPill(c.label, "!", GeigerRed)
                        }
                    }
                }

                // Category chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("Todo") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GeigerGreen, selectedLabelColor = Color(0xFF10161B)),
                    )
                    ItemCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = GeigerGreen, selectedLabelColor = Color(0xFF10161B)),
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("No tienes objetos en esta categoría.", style = MaterialTheme.typography.bodyMedium, color = TacticalTextMuted)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filtered, key = { it.uid }) { inst ->
                            val def = ItemCatalog.get(inst.itemId)
                            val isEquipped = state.equipped.values.contains(inst.uid)
                            Surface(
                                color = TacticalSurfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.2.dp, if (isEquipped) GeigerGreen else def.rarity.color.copy(alpha = 0.7f), RoundedCornerShape(8.dp)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    PixelItemIcon(def, modifier = Modifier.size(56.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(def.name, style = MaterialTheme.typography.titleSmall, color = TacticalText)
                                            if (isEquipped) {
                                                Text("EQUIP", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = GeigerGreen)
                                            }
                                        }
                                        Text("${def.rarity.dot} ${def.rarity.label} · ${def.shortEffect}", style = MaterialTheme.typography.labelSmall, color = def.rarity.color)
                                        if (def.maxUses > 1) {
                                            Text("Usos: ${inst.usesRemaining}/${def.maxUses}", style = MaterialTheme.typography.labelSmall, color = TacticalTextMuted)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Button(
                                            onClick = { onUseOrEquip(inst.uid) },
                                            colors = ButtonDefaults.buttonColors(containerColor = def.rarity.color, contentColor = Color(0xFF10161B)),
                                            modifier = Modifier.height(48.dp).testTag("use_item_${def.id}"),
                                        ) {
                                            Text(
                                                text = when {
                                                    def.equipSlot != null && def.id != "cantimplora_militar" -> if (isEquipped) "Quitar" else "Equipar"
                                                    else -> "Usar"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDrop(inst.uid) }, modifier = Modifier.testTag("drop_item_${def.id}")) {
                                        Icon(Icons.Default.Delete, "Tirar", tint = TacticalTextMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== 4. FOG-OF-WAR WORLD MAP OVERLAY ====================
@Composable
fun WorldMapOverlay(
    state: GameUiState,
    worldGrid: Array<Array<TileType>>,
    onDismiss: () -> Unit,
) {
    val totalCells = WorldMapData.MAP_W * WorldMapData.MAP_H
    val revealedPct = ((state.revealedCells.size.toFloat() / totalCells) * 100).toInt().coerceIn(0, 100)
    val hasImprovedGeiger = state.equipped.values.any { uid -> state.inventory.find { it.uid == uid }?.itemId == "geiger_mejorado" }

    OverlayScrim(onDismiss = onDismiss) {
        Surface(
            color = TacticalSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .widthIn(max = 620.dp)
                .border(1.5.dp, WaterBlue, RoundedCornerShape(12.dp)),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                OverlayHeader("MAPA DE ZONAS ($revealedPct%)", WaterBlue, onDismiss)
                Spacer(Modifier.height(6.dp))

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp)),
                ) {
                    val cw = size.width / WorldMapData.MAP_W
                    val ch = size.height / WorldMapData.MAP_H
                    for (y in 0 until WorldMapData.MAP_H) {
                        for (x in 0 until WorldMapData.MAP_W) {
                            val key = WorldMapData.cellKey(x, y)
                            if (key !in state.revealedCells) {
                                drawRect(Color(0xFF141A1F), Offset(x * cw, y * ch), Size(cw + 0.5f, ch + 0.5f))
                                continue
                            }
                            val t = worldGrid[y][x]
                            val col = when {
                                t.isWater -> Color(0xFF2F84C4)
                                t == TileType.ASPHALT -> Color(0xFF475058)
                                t == TileType.DIRT_PATH -> Color(0xFF8C7355)
                                t == TileType.BUS_LEFT || t == TileType.BUS_RIGHT -> Color(0xFFA8473F)
                                t == TileType.ROOF || t == TileType.WALL || t == TileType.STALL || t == TileType.GAS_PUMP -> Color(0xFFD99E32)
                                t == TileType.DOOR_OPEN || t == TileType.DOOR_LOCKED -> Color(0xFFE5484D)
                                t == TileType.BARREL_RAD && hasImprovedGeiger -> Color(0xFFFFEE58)
                                else -> WorldMapData.regionAt(x, y).zone.color.copy(alpha = 0.42f)
                            }
                            drawRect(col, Offset(x * cw, y * ch), Size(cw + 0.5f, ch + 0.5f))
                        }
                    }

                    // Player marker
                    drawCircle(GeigerGreen, 7f, Offset(state.playerX * cw, state.playerY * ch))
                    drawCircle(Color.White, 3f, Offset(state.playerX * cw, state.playerY * ch))
                    // Max marker
                    if (state.maxStatus == MaxStatus.FOLLOWING) {
                        drawCircle(Color(0xFFFFD447), 5f, Offset(state.maxX * cw, state.maxY * ch))
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RegionId.entries.forEach { r ->
                        Text("■ ${r.displayName}", style = MaterialTheme.typography.labelSmall, color = r.zone.color)
                    }
                }
            }
        }
    }
}

// ==================== 5. LOOT CONTAINER / CAR TRUNK MODAL ====================
@Composable
fun LootContainerOverlay(
    state: GameUiState,
    onTakeItem: (String) -> Unit,
    onTakeAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayScrim(onDismiss = onDismiss) {
        Surface(
            color = TacticalSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .widthIn(max = 560.dp)
                .border(1.5.dp, GeigerGreen, RoundedCornerShape(12.dp)),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                OverlayHeader(state.activeLootTitle.ifBlank { "Botín encontrado" }, GeigerGreen, onDismiss)
                Spacer(Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.activeLootItems.forEach { inst ->
                        val def = ItemCatalog.get(inst.itemId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(TacticalSurfaceVariant)
                                .border(1.dp, def.rarity.color, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PixelItemIcon(def, modifier = Modifier.size(48.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(def.name, style = MaterialTheme.typography.titleSmall, color = TacticalText)
                                Text("${def.rarity.dot} ${def.shortEffect}", style = MaterialTheme.typography.labelSmall, color = def.rarity.color)
                            }
                            Button(
                                onClick = { onTakeItem(inst.uid) },
                                colors = ButtonDefaults.buttonColors(containerColor = def.rarity.color, contentColor = Color(0xFF10161B)),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("Tomar")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onTakeAll,
                    colors = ButtonDefaults.buttonColors(containerColor = GeigerGreen, contentColor = Color(0xFF10161B)),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("take_all_loot_button"),
                ) {
                    Text("Tomar todo (${state.usedSlots}/${state.maxSlots} espacios)")
                }
            }
        }
    }
}

// ==================== 6. STORY DIALOGUE BOX (MAX RESCUE / RADIO) ====================
@Composable
fun DialogueCard(
    line: DialogueLine,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clickable(onClick = onNext)
            .testTag("dialogue_card"),
    ) {
        Surface(
            color = PaperDialogue,
            shape = RoundedCornerShape(10.dp),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .border(2.dp, PaperDialogueBorder, RoundedCornerShape(10.dp)),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (line.portrait) {
                    PortraitType.DUO -> Image(
                        painter = painterResource(id = R.drawable.art_hero_max),
                        contentDescription = "Protagonista y Max",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFD5CCB7)),
                    )
                    PortraitType.MAX -> Image(
                        painter = painterResource(id = R.drawable.portrait_max),
                        contentDescription = "Max",
                        modifier = Modifier.size(64.dp).clip(CircleShape).background(Color(0xFFD5CCB7)).border(1.5.dp, Color(0xFFB8322F), CircleShape),
                    )
                    PortraitType.PLAYER -> Image(
                        painter = painterResource(id = R.drawable.portrait_player),
                        contentDescription = "Tú",
                        modifier = Modifier.size(64.dp).clip(CircleShape).background(Color(0xFFD5CCB7)).border(1.5.dp, PaperDialogueBorder, CircleShape),
                    )
                    PortraitType.RADIO -> Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(60.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF28342A)),
                    ) {
                        Icon(Icons.Default.Radio, "Radio", tint = GeigerGreen, modifier = Modifier.size(34.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(line.speaker.uppercase(), style = MaterialTheme.typography.titleSmall, color = Color(0xFF6B3F22), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text(line.text, style = MaterialTheme.typography.bodyMedium, color = PaperInk, lineHeight = 18.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Toca para continuar ▸", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B5D46))
                }
            }
        }
    }
}

@Composable
private fun OverlayScrim(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB80B1014))
            .clickable(onClick = onDismiss)
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier.clickable(enabled = false) {}) {
            content()
        }
    }
}

@Composable
private fun OverlayHeader(title: String, accent: Color, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 19.sp), color = accent)
        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_overlay_button")) {
            Icon(Icons.Default.Close, "Cerrar", tint = TacticalText)
        }
    }
}

@Composable
private fun InfoPill(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$label:", style = MaterialTheme.typography.labelSmall, color = TacticalTextMuted)
        Text(value, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
    }
}
