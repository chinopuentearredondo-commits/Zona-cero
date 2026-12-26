package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.data.ItemCatalog
import com.example.game.model.EquipSlot
import com.example.game.model.GameUiState
import com.example.game.model.MaxStatus
import com.example.ui.theme.EnergyCyan
import com.example.ui.theme.FoodOrange
import com.example.ui.theme.GeigerAmber
import com.example.ui.theme.GeigerGreen
import com.example.ui.theme.GeigerRed
import com.example.ui.theme.TacticalBg
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalText
import com.example.ui.theme.TacticalTextMuted
import com.example.ui.theme.WaterBlue
import java.util.Locale

/**
 * Opened by tapping the player's top-left portrait in the HUD.
 * Displays full survival stats, gear protection, Max bond & exploration metrics,
 * plus a dedicated "Habilidades" view showing "Próximamente".
 */
@Composable
fun PlayerStatsOverlay(
    state: GameUiState,
    onOpenInventory: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showSkills by remember { mutableStateOf(false) }

    val equippedWeapon = state.equipped[EquipSlot.WEAPON]
        ?.let { uid -> state.inventory.find { it.uid == uid } }
        ?.let { ItemCatalog.get(it.itemId) }
    val daysSurvived = 1 + (state.playTimeSec / 300)
    val mins = state.playTimeSec / 60
    val secs = state.playTimeSec % 60

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC40D1214))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = Color(0xFF1F282D),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .widthIn(max = 760.dp)
                .border(1.8.dp, Color(0xFF566B75), RoundedCornerShape(14.dp))
                .clickable(enabled = false) {}
                .testTag("player_stats_overlay"),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (showSkills) {
                            IconButton(
                                onClick = { showSkills = false },
                                modifier = Modifier.testTag("skills_back_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver a estadísticas", tint = GeigerGreen)
                            }
                        }
                        Icon(
                            if (showSkills) Icons.Default.Star else Icons.Default.Explore,
                            contentDescription = null,
                            tint = if (showSkills) GeigerAmber else GeigerGreen,
                            modifier = Modifier.size(22.dp),
                        )
                        Column {
                            Text(
                                if (showSkills) "HABILIDADES" else "ESTADÍSTICAS DEL PERSONAJE",
                                style = MaterialTheme.typography.titleMedium,
                                color = TacticalText,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "${state.currentRegion.displayName} · ${state.currentRegion.zone.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = state.currentRegion.zone.color,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!showSkills) {
                            Button(
                                onClick = { showSkills = true },
                                colors = ButtonDefaults.buttonColors(containerColor = GeigerAmber, contentColor = TacticalBg),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(48.dp).testTag("open_skills_button"),
                            ) {
                                Icon(Icons.Default.Star, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Habilidades", fontWeight = FontWeight.Bold)
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_stats_button"),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar estadísticas", tint = TacticalText)
                        }
                    }
                }

                if (showSkills) {
                    // Dedicated Habilidades screen -> "Próximamente"
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(TacticalSurface.copy(alpha = 0.85f))
                            .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(GeigerAmber.copy(alpha = 0.16f))
                                .border(2.dp, GeigerAmber, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = "Bloqueado", tint = GeigerAmber, modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "PRÓXIMAMENTE",
                            style = MaterialTheme.typography.headlineMedium,
                            color = GeigerAmber,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("skills_coming_soon_text"),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Las ramas de habilidades se habilitarán en una próxima actualización de Zona Cero.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TacticalTextMuted,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FutureSkillBranchCard(Icons.Default.Shield, "Supervivencia", "Resistencia al frío, hambre y sed", GeigerGreen, Modifier.weight(1f))
                            FutureSkillBranchCard(Icons.Default.Pets, "Rastreo con Max", "Mayor alcance para llaves y botín", GeigerAmber, Modifier.weight(1f))
                            FutureSkillBranchCard(Icons.Default.Bolt, "Combate", "Más daño y menor desgaste de armas", FoodOrange, Modifier.weight(1f))
                        }
                    }
                } else {
                    // Main Stats Grid (2 balanced columns for landscape)
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Left column: Portrait, vital gauges & active protection
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .clip(RoundedCornerShape(10.dp))
                                .background(TacticalSurface.copy(alpha = 0.85f))
                                .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Image(
                                    painter = painterResource(id = R.drawable.portrait_player),
                                    contentDescription = "Superviviente",
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(2.dp, GeigerGreen, RoundedCornerShape(8.dp)),
                                )
                                Column {
                                    Text("Superviviente", style = MaterialTheme.typography.titleSmall, color = TacticalText, fontWeight = FontWeight.Bold)
                                    Text("Día $daysSurvived en la Zona", style = MaterialTheme.typography.labelSmall, color = GeigerGreen)
                                    Text(
                                        text = when (state.maxStatus) {
                                            MaxStatus.FOLLOWING -> "Max: A tu lado"
                                            MaxStatus.IN_DANGER -> "Max: ¡En peligro!"
                                            MaxStatus.UNFOUND -> "Max: Sin encontrar"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.maxStatus == MaxStatus.FOLLOWING) GeigerAmber else TacticalTextMuted,
                                    )
                                }
                            }

                            StatMeterRow("Salud", "${state.health.toInt()}/100", state.health / 100f, GeigerRed, Icons.Default.Favorite)
                            StatMeterRow("Comida", "${state.food.toInt()}%", state.food / 100f, FoodOrange, Icons.Default.Bolt)
                            StatMeterRow("Sed", "${state.thirst.toInt()}%", state.thirst / 100f, WaterBlue, Icons.Default.WaterDrop)
                            StatMeterRow("Energía", "${state.energy.toInt()}%", state.energy / 100f, EnergyCyan, Icons.Default.Bolt)
                            StatMeterRow("Radiación", String.format(Locale.US, "%.1f mSv", state.radTotalMSv), (state.radTotalMSv / 200f).coerceIn(0f, 1f), GeigerAmber, Icons.Default.Warning)
                        }

                        // Right column: Exploration progress, gear & quick actions
                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .clip(RoundedCornerShape(10.dp))
                                .background(TacticalSurface.copy(alpha = 0.85f))
                                .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("PROGRESO Y EQUIPO", style = MaterialTheme.typography.labelMedium, color = GeigerGreen, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiniStatTile("Protección Rad.", "-${state.radProtectionPct}%", WaterBlue, Modifier.weight(1f))
                                MiniStatTile("Mochila", "${state.usedSlots}/${state.maxSlots} esp.", FoodOrange, Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiniStatTile("Casas exploradas", "${state.exploredHouseIds.size}/10", GeigerGreen, Modifier.weight(1f))
                                MiniStatTile("Ratas abatidas", "${state.ratsDefeated}", GeigerRed, Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiniStatTile("Objetos recogidos", "${state.itemsLooted}", EnergyCyan, Modifier.weight(1f))
                                MiniStatTile("Tiempo jugado", String.format(Locale.US, "%02d:%02d", mins, secs), TacticalText, Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiniStatTile(
                                    "Arma equipada",
                                    equippedWeapon?.name ?: "Puños",
                                    GeigerAmber,
                                    Modifier.weight(1f),
                                )
                                MiniStatTile(
                                    "Distancia",
                                    "${state.distanceWalked.toInt()} m",
                                    TacticalText,
                                    Modifier.weight(1f),
                                )
                            }

                            Spacer(Modifier.height(2.dp))
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onOpenInventory()
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("stats_open_inventory_button"),
                            ) {
                                Text("Abrir mochila y equipo", color = TacticalText, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMeterRow(label: String, value: String, progress: Float, color: Color, icon: ImageVector) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalText)
            }
            Text(value, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
        }
        Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF13181C))) {
            Box(modifier = Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(6.dp).background(color))
        }
    }
}

@Composable
private fun MiniStatTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF182024))
            .border(1.dp, TacticalBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TacticalTextMuted)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp), color = accent, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun FutureSkillBranchCard(icon: ImageVector, title: String, subtitle: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF161D21))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color.copy(alpha = 0.75f), modifier = Modifier.size(22.dp))
        Text(title, style = MaterialTheme.typography.labelMedium, color = TacticalText, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TacticalTextMuted, textAlign = TextAlign.Center)
    }
}
