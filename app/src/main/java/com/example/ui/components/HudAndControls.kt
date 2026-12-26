package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.data.ItemCatalog
import com.example.game.data.WorldMapData
import com.example.game.model.ActiveOverlay
import com.example.game.model.GameMode
import com.example.game.model.GameUiState
import com.example.game.model.MaxStatus
import com.example.game.model.TileType
import com.example.ui.theme.EnergyCyan
import com.example.ui.theme.FoodOrange
import com.example.ui.theme.GeigerAmber
import com.example.ui.theme.GeigerGreen
import com.example.ui.theme.GeigerRed
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalText
import com.example.ui.theme.TacticalTextMuted
import com.example.ui.theme.WaterBlue
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Horizontal widescreen HUD modeled directly after the user's Villa Seca reference screenshot:
 * - Top-Left: RADIACIÓN segmented bar + stacked HP/COM/SED/ENE bars + sound/home buttons
 * - Top-Right: Circular Minimap radar (tap to open full map!) + Region name, coords, objective
 * - Bottom-Left: Max companion card + compact ergonomic D-pad / 3D arrows
 * - Bottom-Center: Classic 1-7 Hotbar with pixel item icons & backpack weight/slots
 * - Bottom-Right: Glowing contextual action button + Sprint / Flashlight / Geiger / Mochila
 */
@Composable
fun TacticalTopHud(
    state: GameUiState,
    worldGrid: Array<Array<TileType>>,
    onToggleSound: () -> Unit,
    onOpenSettings: () -> Unit,
    onReturnTitle: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenGeiger: () -> Unit,
    onOpenStats: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val radColor = when {
        state.currentRadMicroSv >= 5f -> GeigerRed
        state.currentRadMicroSv >= 1f -> GeigerAmber
        else -> GeigerGreen
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        // TOP-LEFT: Player portrait (MiniDayZ style) + Radiation segmented bar + stacked vital bars + zoom
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                onClick = onOpenStats,
                color = Color(0xFF282520),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .size(56.dp)
                    .border(2.dp, radColor.copy(alpha = 0.9f), RoundedCornerShape(8.dp))
                    .testTag("hud_player_portrait"),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.portrait_player),
                        contentDescription = "Estadísticas del personaje",
                        modifier = Modifier.fillMaxSize().padding(2.dp).clip(RoundedCornerShape(6.dp)),
                    )
                    // Subtle live HP strip along bottom edge of portrait frame
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(Color(0xBB14120F)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((state.health / 100f).coerceIn(0f, 1f))
                                .height(4.dp)
                                .background(GeigerRed),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                Surface(
                    color = TacticalSurface.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .border(1.dp, TacticalBorder, RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenGeiger)
                        .testTag("top_rad_meter"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.Warning, "Radiación", tint = radColor, modifier = Modifier.size(20.dp))
                        Column {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("RADIACIÓN", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TacticalText, fontWeight = FontWeight.Bold)
                                Text(
                                    String.format(Locale.US, "%.2f µSv/h", state.currentRadMicroSv),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = radColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            // 10 segmented ticks just like Villa Seca!
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                val lit = ((state.currentRadMicroSv / 10f) * 10f).toInt().coerceIn(1, 10)
                                for (i in 0 until 10) {
                                    val segCol = when {
                                        i >= lit -> Color(0xFF14120E)
                                        i >= 7 -> GeigerRed
                                        i >= 4 -> GeigerAmber
                                        else -> GeigerGreen
                                    }
                                    Box(modifier = Modifier.size(width = 11.dp, height = 7.dp).background(segCol, RoundedCornerShape(1.dp)))
                                }
                            }
                        }
                        if (state.isRaining) {
                            Icon(Icons.Default.WaterDrop, "Lluvia", tint = WaterBlue, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Surface(
                    color = TacticalSurface.copy(alpha = 0.80f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.border(1.dp, TacticalBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp)),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onToggleSound, modifier = Modifier.testTag("toggle_sound_button")) {
                            Icon(
                                if (state.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                "Sonido", tint = TacticalText, modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("open_settings_button")) {
                            Icon(Icons.Default.Settings, "Configuración de audio", tint = GeigerGreen, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onReturnTitle, modifier = Modifier.testTag("menu_home_button")) {
                            Icon(Icons.Default.Home, "Menú", tint = TacticalTextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Stacked compact Vital Bars + discrete + / - Zoom buttons in 2D
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    color = TacticalSurface.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.border(1.dp, TacticalBorder.copy(alpha = 0.75f), RoundedCornerShape(6.dp)),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        StackedVitalBar(Icons.Default.Favorite, state.health, GeigerRed)
                        StackedVitalBar(Icons.Default.LocalFireDepartment, state.food, FoodOrange)
                        StackedVitalBar(Icons.Default.WaterDrop, state.thirst, WaterBlue)
                        StackedVitalBar(Icons.Default.FlashlightOn, state.energy, EnergyCyan)
                    }
                }

                if (state.mode == GameMode.PLAYING_2D) {
                    val canZoomIn = state.worldZoom < 1.36f
                    val canZoomOut = state.worldZoom > 0.60f
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ZoomControlButton(
                            icon = Icons.Default.Add,
                            description = "Acercar zoom",
                            accent = GeigerGreen,
                            enabled = canZoomIn,
                            tag = "zoom_in_button",
                            onClick = onZoomIn,
                        )
                        ZoomControlButton(
                            icon = Icons.Default.Remove,
                            description = "Alejar zoom",
                            accent = WaterBlue,
                            enabled = canZoomOut,
                            tag = "zoom_out_button",
                            onClick = onZoomOut,
                        )
                    }
                }
            }
            }
        }

        // CENTER: Transient toast notice OR 3D interior room pill
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        ) {
            if (state.mode == GameMode.PLAYING_INTERIOR) {
                val room = state.interiorRooms[state.currentInteriorId]
                val roomLabel = if (room != null) {
                    "${room.title} · ${room.style.displayName} (2 hab.)"
                } else {
                    "Interior"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xD91A1713))
                        .border(1.dp, GeigerGreen.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(roomLabel, style = MaterialTheme.typography.labelSmall, color = GeigerGreen, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            AnimatedVisibility(visible = state.noticeMessage != null, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xEB171410))
                        .border(1.dp, Color(state.noticeColorHex), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = state.noticeMessage.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(state.noticeColorHex),
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // TOP-RIGHT: Circular Minimap Radar + Region Name + Coordinates + Objective!
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC1B1813))
                    .border(2.dp, TacticalBorder, CircleShape)
                    .clickable(onClick = onOpenMap)
                    .testTag("circular_minimap"),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radiusTiles = 10f
                    val scale = size.minDimension / (radiusTiles * 2f)
                    val cx = size.width / 2f
                    val cy = size.height / 2f

                    for (dy in -10..10) {
                        for (dx in -10..10) {
                            if (dx * dx + dy * dy > 100) continue
                            val wx = state.playerX.toInt() + dx
                            val wy = state.playerY.toInt() + dy
                            if (wx !in 0 until WorldMapData.MAP_W || wy !in 0 until WorldMapData.MAP_H) continue
                            val key = WorldMapData.cellKey(wx, wy)
                            if (key !in state.revealedCells) continue
                            val t = worldGrid[wy][wx]
                            val col = when {
                                t.isWater -> WaterBlue
                                t == TileType.ASPHALT -> Color(0xFF5D5B55)
                                t == TileType.DIRT_PATH -> Color(0xFF8C7759)
                                t == TileType.BUS_LEFT || t == TileType.BUS_RIGHT -> Color(0xFFA8473F)
                                t == TileType.ROOF || t == TileType.WALL || t == TileType.STALL || t == TileType.GAS_PUMP -> Color(0xFFD99E32)
                                t == TileType.DOOR_OPEN -> GeigerGreen
                                t == TileType.DOOR_LOCKED -> GeigerRed
                                t == TileType.BARREL_RAD -> Color(0xFFFFEE58)
                                else -> WorldMapData.regionAt(wx, wy).zone.color.copy(alpha = 0.34f)
                            }
                            drawRect(col, Offset(cx + dx * scale, cy + dy * scale), androidx.compose.ui.geometry.Size(scale + 0.8f, scale + 0.8f))
                        }
                    }

                    // Max dot
                    if (state.maxStatus == MaxStatus.FOLLOWING) {
                        val mdx = (state.maxX - state.playerX) * scale
                        val mdy = (state.maxY - state.playerY) * scale
                        drawCircle(Color(0xFFFFD447), 4f, Offset(cx + mdx, cy + mdy))
                    }

                    // Player direction arrow
                    val ang = atan2(state.playerFacingY, state.playerFacingX)
                    val tip = Offset(cx + cos(ang) * 7f, cy + sin(ang) * 7f)
                    val left = Offset(cx + cos(ang + 2.4f) * 6f, cy + sin(ang + 2.4f) * 6f)
                    val right = Offset(cx + cos(ang - 2.4f) * 6f, cy + sin(ang - 2.4f) * 6f)
                    val arrow = Path().apply { moveTo(tip.x, tip.y); lineTo(left.x, left.y); lineTo(right.x, right.y); close() }
                    drawPath(arrow, Color.White)
                    drawCircle(GeigerGreen.copy(alpha = 0.35f), size.minDimension / 2f - 2f, style = Stroke(2f))
                }
                Text("N", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = TacticalText, modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp))
            }

            Surface(
                color = TacticalSurface.copy(alpha = 0.82f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.border(1.dp, TacticalBorder.copy(alpha = 0.6f), RoundedCornerShape(6.dp)),
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), horizontalAlignment = Alignment.End) {
                    Text(state.currentRegion.displayName, style = MaterialTheme.typography.titleSmall.copy(fontSize = 11.sp), color = state.currentRegion.zone.color)
                    Text(
                        "x: ${state.playerX.toInt()} y: ${state.playerY.toInt()} · Obj: ${state.missionText.take(26)}…",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        color = TacticalTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun StackedVitalBar(icon: ImageVector, value: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(12.dp))
        Box(
            modifier = Modifier
                .width(74.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF12100C)),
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
    onActionClick: () -> Unit,
    onOpenOverlay: (ActiveOverlay) -> Unit,
    onToggleFlashlight: () -> Unit,
    onToggleSprint: () -> Unit,
    onHotbarClick: (String) -> Unit,
    onExitInterior: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        // BOTTOM-LEFT: Translucent circular analog joystick (works in 2D & 3D!) + Max companion card
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AnalogJoystick(
                onMoveInput = onMoveInput,
                modifier = Modifier.testTag("analog_joystick"),
            )

            if (state.maxStatus == MaxStatus.FOLLOWING) {
                val hasKeyAlert = state.maxFoundKeyPos != null
                val alertBorder = if (hasKeyAlert) GeigerAmber else Color(0xFFD9B46E).copy(alpha = 0.8f)
                val alertBody = when {
                    hasKeyAlert && state.maxFoundKeyDir.isNotBlank() ->
                        "¡Llave ${state.maxFoundKeyDir} (${state.maxFoundKeyDist} m)!"
                    else -> state.maxAlertText ?: "Max está bien"
                }
                Surface(
                    color = if (hasKeyAlert) Color(0xEB2A2112) else TacticalSurface.copy(alpha = 0.86f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .width(if (hasKeyAlert) 152.dp else 126.dp)
                        .border(if (hasKeyAlert) 1.6.dp else 1.dp, alertBorder, RoundedCornerShape(8.dp)),
                ) {
                    Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Image(
                                painter = painterResource(id = R.drawable.portrait_max),
                                contentDescription = "Max",
                                modifier = Modifier.size(28.dp).clip(CircleShape).border(1.dp, Color(0xFFFFD447), CircleShape),
                            )
                            Column {
                                Text(
                                    if (hasKeyAlert) "MAX · ¡LLAVE!" else "MAX",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasKeyAlert) GeigerAmber else Color(0xFFFFD447),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                Box(modifier = Modifier.width(66.dp).height(4.dp).background(GeigerRed, RoundedCornerShape(2.dp)))
                            }
                        }
                        Text(
                            text = alertBody,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = if (hasKeyAlert) Color(0xFFFFE599) else TacticalTextMuted,
                            fontWeight = if (hasKeyAlert) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // BOTTOM-CENTER: Classic Villa Seca Hotbar (1–6 live items!)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xD61A1713))
                    .border(1.dp, TacticalBorder, RoundedCornerShape(8.dp))
                    .padding(4.dp),
            ) {
                val hotbarItems = state.inventory.take(6)
                for (i in 0 until 6) {
                    val inst = hotbarItems.getOrNull(i)
                    if (inst != null) {
                        val def = ItemCatalog.get(inst.itemId)
                        val isEq = state.equipped.values.contains(inst.uid)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(if (isEq) 2.dp else 1.dp, if (isEq) GeigerGreen else def.rarity.color.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .clickable { onHotbarClick(inst.uid) }
                                .testTag("hotbar_slot_$i"),
                        ) {
                            PixelItemIcon(def, modifier = Modifier.fillMaxSize())
                            Text(
                                text = "${i + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                color = Color.White,
                                modifier = Modifier.align(Alignment.BottomEnd).background(Color(0xAA000000), RoundedCornerShape(2.dp)).padding(horizontal = 2.dp),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0x55221E18))
                                .border(1.dp, TacticalBorder.copy(alpha = 0.4f), RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.BottomEnd,
                        ) {
                            Text("${i + 1}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = TacticalTextMuted, modifier = Modifier.padding(2.dp))
                        }
                    }
                }
            }
            Text("Mochila ${state.usedSlots}/${state.maxSlots} esp.", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TacticalText)
        }

        // BOTTOM-RIGHT: Contextual Action + Compact Controls
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            AnimatedVisibility(visible = state.contextualAction != null) {
                state.contextualAction?.let { action ->
                    Button(
                        onClick = onActionClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (action.actionType == "ATTACK_RAT" || action.actionType == "SCARE_RATS_LIGHT") GeigerRed else GeigerGreen,
                            contentColor = Color(0xFF14110C),
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(48.dp).testTag("contextual_action_button"),
                    ) {
                        Text(action.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (state.mode == GameMode.PLAYING_INTERIOR) {
                    MiniActionChip(Icons.Default.FlashlightOn, if (state.isFlashlightOn) "ON" else "OFF", if (state.isFlashlightOn) Color(0xFFFFEE96) else TacticalTextMuted, "flashlight_button", onToggleFlashlight)
                    MiniActionChip(Icons.AutoMirrored.Filled.ArrowBack, "Salir", GeigerAmber, "exit_interior_button", onExitInterior)
                } else {
                    MiniActionChip(Icons.AutoMirrored.Filled.DirectionsRun, if (state.isSprinting) "RUN" else "Cam", if (state.isSprinting) GeigerGreen else TacticalTextMuted, "sprint_button", onToggleSprint)
                }
                MiniActionChip(Icons.Default.Radar, "RAD", if (state.geigerUnlocked) GeigerGreen else TacticalTextMuted, "open_geiger_button") { onOpenOverlay(ActiveOverlay.GEIGER) }
                MiniActionChip(Icons.Default.Backpack, "Bolsa", FoodOrange, "open_inventory_button") { onOpenOverlay(ActiveOverlay.INVENTORY) }
                MiniActionChip(Icons.Default.Map, "Mapa", WaterBlue, "open_map_button") { onOpenOverlay(ActiveOverlay.MAP) }
            }
        }
    }
}

@Composable
private fun MiniActionChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = TacticalSurface.copy(alpha = 0.9f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .size(width = 48.dp, height = 48.dp)
            .border(1.2.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
            .testTag(tag),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, label, tint = accent, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = TacticalText, maxLines = 1)
        }
    }
}

@Composable
private fun ZoomControlButton(
    icon: ImageVector,
    description: String,
    accent: Color,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = TacticalSurface.copy(alpha = if (enabled) 0.78f else 0.42f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .size(48.dp)
            .border(1.dp, (if (enabled) accent else TacticalBorder).copy(alpha = 0.72f), RoundedCornerShape(8.dp))
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = description,
                tint = if (enabled) accent else TacticalTextMuted.copy(alpha = 0.5f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * Translucent circular analog joystick inspired directly by the user's MiniDayZ screenshot.
 * Supports smooth 360° movement with proportional speed in 2D and forward/back + strafe in 3D.
 */
@Composable
private fun AnalogJoystick(
    onMoveInput: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(124.dp)
            .pointerInput(Unit) {
                val radius = size.width / 2f
                val maxDist = radius * 0.62f
                val deadzone = 0.08f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    active = true
                    fun emitFrom(pos: Offset) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxDist && dist > 0f) {
                            Offset(delta.x / dist * maxDist, delta.y / dist * maxDist)
                        } else {
                            delta
                        }
                        knobOffset = clamped
                        val nx = (clamped.x / maxDist).coerceIn(-1f, 1f)
                        val ny = (clamped.y / maxDist).coerceIn(-1f, 1f)
                        val mag = hypot(nx, ny)
                        if (mag < deadzone) onMoveInput(0f, 0f) else onMoveInput(nx, ny)
                    }
                    emitFrom(down.position)
                    down.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        emitFrom(change.position)
                        change.consume()
                    }
                    active = false
                    knobOffset = Offset.Zero
                    onMoveInput(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f - 4f
            // Translucent circular base matching reference joystick
            drawCircle(
                color = Color(0x521C1915),
                radius = outerR,
                center = center,
            )
            // Subtle warm tan/olive outer ring (slightly brighter when actively dragged)
            drawCircle(
                color = Color(if (active) 0xD9B8A37E else 0xA89B876A),
                radius = outerR,
                center = center,
                style = Stroke(width = 3.5f),
            )
            // Faint cardinal notches
            val tickLen = 7f
            val tickCol = Color(0x66C7B593)
            drawLine(tickCol, Offset(center.x, center.y - outerR + 3f), Offset(center.x, center.y - outerR + tickLen + 3f), 2f)
            drawLine(tickCol, Offset(center.x, center.y + outerR - 3f), Offset(center.x, center.y + outerR - tickLen - 3f), 2f)
            drawLine(tickCol, Offset(center.x - outerR + 3f, center.y), Offset(center.x - outerR + tickLen + 3f, center.y), 2f)
            drawLine(tickCol, Offset(center.x + outerR - 3f, center.y), Offset(center.x + outerR - tickLen - 3f, center.y), 2f)

            // Inner dark thumb puck
            val puckCenter = center + knobOffset
            drawCircle(
                color = Color(0x55000000),
                radius = size.minDimension * 0.21f,
                center = puckCenter + Offset(0f, 3f),
            )
            drawCircle(
                color = Color(if (active) 0xB824201B else 0x8F24201B),
                radius = size.minDimension * 0.19f,
                center = puckCenter,
            )
            drawCircle(
                color = Color(if (active) 0xCCB8A37E else 0x779B876A),
                radius = size.minDimension * 0.19f,
                center = puckCenter,
                style = Stroke(width = 2.2f),
            )
        }
    }
}
