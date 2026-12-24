package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.ActiveOverlay
import com.example.game.model.GameMode
import com.example.game.model.GameUiState
import com.example.game.model.MaxStatus
import com.example.ui.theme.EnergyCyan
import com.example.ui.theme.FoodOrange
import com.example.ui.theme.GeigerGreen
import com.example.ui.theme.GeigerRed
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalText
import com.example.ui.theme.TacticalTextMuted
import com.example.ui.theme.WaterBlue
import java.util.Locale

@Composable
fun TacticalTopHud(
    state: GameUiState,
    onToggleSound: () -> Unit,
    onReturnTitle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        // Row 1: Vital bars + zone badge + sound/menu icons
        Surface(
            color = TacticalSurface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiniStatBar("HP", state.health, GeigerRed)
                    MiniStatBar("COM", state.food, FoodOrange)
                    MiniStatBar("SED", state.thirst, WaterBlue)
                    MiniStatBar("ENE", state.energy, EnergyCyan)
                }

                Spacer(Modifier.width(6.dp))

                // Zone Chip
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(state.currentRegion.zone.color.copy(alpha = 0.2f))
                        .border(1.dp, state.currentRegion.zone.color, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = state.currentRegion.displayName.take(10),
                        style = MaterialTheme.typography.labelSmall,
                        color = state.currentRegion.zone.color,
                        maxLines = 1,
                    )
                }

                IconButton(onClick = onToggleSound, modifier = Modifier.testTag("toggle_sound_button")) {
                    Icon(
                        imageVector = if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Sonido",
                        tint = TacticalText,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onReturnTitle, modifier = Modifier.testTag("menu_home_button")) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = "Menú",
                        tint = TacticalTextMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Row 2: Mission / Max alert / Active Buffs & Rad chip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = TacticalSurface.copy(alpha = 0.84f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, TacticalBorder.copy(alpha = 0.7f), RoundedCornerShape(6.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.maxStatus == MaxStatus.FOLLOWING) {
                        Image(
                            painter = painterResource(id = R.drawable.portrait_max),
                            contentDescription = "Max",
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .border(1.dp, Color(0xFFFFD447), CircleShape),
                        )
                    }
                    Text(
                        text = state.maxAlertText ?: state.missionText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.maxAlertText != null) Color(0xFFFFD447) else TacticalText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (state.isRaining) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(WaterBlue.copy(alpha = 0.25f))
                        .border(1.dp, WaterBlue, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Default.WaterDrop, "Lluvia", tint = WaterBlue, modifier = Modifier.size(16.dp))
                }
            }

            if (state.geigerUnlocked) {
                val radColor = when {
                    state.currentRadMicroSv >= 5f -> GeigerRed
                    state.currentRadMicroSv >= 1f -> Color(0xFFF5A623)
                    else -> GeigerGreen
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF152216).copy(alpha = 0.9f))
                        .border(1.dp, radColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = String.format(Locale.US, "%.2f µSv", state.currentRadMicroSv),
                        style = MaterialTheme.typography.labelSmall,
                        color = radColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Transient Toast Notice
        AnimatedVisibility(visible = state.noticeMessage != null, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xE6141B20))
                    .border(1.dp, Color(state.noticeColorHex), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = state.noticeMessage.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(state.noticeColorHex),
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun MiniStatBar(label: String, value: Float, color: Color) {
    Column(modifier = Modifier.width(38.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = TacticalTextMuted)
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF10161A)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((value / 100f).coerceIn(0f, 1f))
                    .height(6.dp)
                    .background(color),
            )
        }
    }
}

@Composable
fun BottomControlsOverlay(
    state: GameUiState,
    onMoveInput: (Float, Float) -> Unit,
    onTurnInput: (Float) -> Unit,
    onActionClick: () -> Unit,
    onOpenOverlay: (ActiveOverlay) -> Unit,
    onToggleFlashlight: () -> Unit,
    onExit3D: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        // Left: D-pad for 2D walking or 3D forward/back/turn
        if (state.mode == GameMode.PLAYING_2D) {
            DPad2D(onMoveInput = onMoveInput)
        } else {
            Controls3D(onMoveInput = onMoveInput, onTurnInput = onTurnInput)
        }

        // Right: Quick actions + primary Context Action button
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Contextual action button (only shown when something interactable is nearby)
            AnimatedVisibility(visible = state.contextualAction != null) {
                state.contextualAction?.let { action ->
                    Button(
                        onClick = onActionClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (action.actionType == "ATTACK_RAT" || action.actionType == "SCARE_RATS_LIGHT") GeigerRed else GeigerGreen,
                            contentColor = Color(0xFF10161B),
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("contextual_action_button"),
                    ) {
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (state.mode == GameMode.PLAYING_3D) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickHudButton(
                        icon = Icons.Default.FlashlightOn,
                        label = if (state.isFlashlightOn) "ON" else "OFF",
                        accent = if (state.isFlashlightOn) Color(0xFFFFEE96) else TacticalTextMuted,
                        tag = "flashlight_button",
                        onClick = onToggleFlashlight,
                    )
                    QuickHudButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        label = "Salir",
                        accent = Color(0xFFF5A623),
                        tag = "exit_3d_button",
                        onClick = onExit3D,
                    )
                }
            }

            // Always-accessible quick buttons (Geiger, Mochila, Mapa)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickHudButton(
                    icon = Icons.Default.Radar,
                    label = "Geiger",
                    accent = if (state.geigerUnlocked) GeigerGreen else TacticalTextMuted,
                    tag = "open_geiger_button",
                    onClick = { onOpenOverlay(ActiveOverlay.GEIGER) },
                )
                QuickHudButton(
                    icon = Icons.Default.Backpack,
                    label = "${state.usedSlots}/${state.maxSlots}",
                    accent = Color(0xFFFF9B42),
                    tag = "open_inventory_button",
                    onClick = { onOpenOverlay(ActiveOverlay.INVENTORY) },
                )
                QuickHudButton(
                    icon = Icons.Default.Map,
                    label = "Mapa",
                    accent = WaterBlue,
                    tag = "open_map_button",
                    onClick = { onOpenOverlay(ActiveOverlay.MAP) },
                )
            }
        }
    }
}

@Composable
private fun QuickHudButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = TacticalSurface.copy(alpha = 0.9f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .size(width = 58.dp, height = 56.dp)
            .border(1.2.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
            .testTag(tag),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TacticalText, maxLines = 1)
        }
    }
}

@Composable
private fun DPad2D(onMoveInput: (Float, Float) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HoldPadButton(Icons.Default.KeyboardArrowUp, "Arriba", "dpad_up") { pressed -> onMoveInput(0f, if (pressed) -1f else 0f) }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            HoldPadButton(Icons.Default.KeyboardArrowLeft, "Izquierda", "dpad_left") { pressed -> onMoveInput(if (pressed) -1f else 0f, 0f) }
            Spacer(Modifier.size(48.dp))
            HoldPadButton(Icons.Default.KeyboardArrowRight, "Derecha", "dpad_right") { pressed -> onMoveInput(if (pressed) 1f else 0f, 0f) }
        }
        HoldPadButton(Icons.Default.KeyboardArrowDown, "Abajo", "dpad_down") { pressed -> onMoveInput(0f, if (pressed) 1f else 0f) }
    }
}

@Composable
private fun Controls3D(onMoveInput: (Float, Float) -> Unit, onTurnInput: (Float) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HoldPadButton(Icons.Default.KeyboardArrowUp, "Avanzar", "ctrl3d_fwd") { pressed -> onMoveInput(0f, if (pressed) -1f else 0f) }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            HoldPadButton(Icons.AutoMirrored.Filled.ArrowBack, "Girar izq", "ctrl3d_turn_left") { pressed -> onTurnInput(if (pressed) -1f else 0f) }
            Spacer(Modifier.size(48.dp))
            HoldPadButton(Icons.AutoMirrored.Filled.ArrowForward, "Girar der", "ctrl3d_turn_right") { pressed -> onTurnInput(if (pressed) 1f else 0f) }
        }
        HoldPadButton(Icons.Default.KeyboardArrowDown, "Retroceder", "ctrl3d_back") { pressed -> onMoveInput(0f, if (pressed) 1f else 0f) }
    }
}

@Composable
private fun HoldPadButton(
    icon: ImageVector,
    description: String,
    tag: String,
    onPressedChange: (Boolean) -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(TacticalSurface.copy(alpha = 0.85f))
            .border(1.dp, TacticalBorder, RoundedCornerShape(10.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPressedChange(true)
                        tryAwaitRelease()
                        onPressedChange(false)
                    }
                )
            }
            .testTag(tag),
    ) {
        Icon(icon, contentDescription = description, tint = TacticalText, modifier = Modifier.size(26.dp))
    }
}
