package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.game.data.WorldMapData
import com.example.game.model.GameUiState
import com.example.game.model.MaxStatus
import com.example.game.model.RegionId
import com.example.game.model.TileType
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Full-bleed 2D pixel-art overworld Canvas showing all 5 regions, fog of war,
 * animated water/rain, hidden key shimmers, locked houses/cars, radiation barrels,
 * the protagonist sprite, and Max walking right beside you.
 */
@Composable
fun World2DCanvas(
    state: GameUiState,
    worldGrid: Array<Array<TileType>>,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "world_anim")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val tileSize = (minOf(size.width, size.height) / 10.5f).coerceIn(58f, 118f)
        val camX = state.playerX
        val camY = state.playerY
        val originX = size.width / 2f - camX * tileSize
        val originY = size.height / 2f - camY * tileSize

        val minX = floor(-originX / tileSize).toInt().coerceAtLeast(0)
        val maxX = floor((size.width - originX) / tileSize).toInt().coerceAtMost(WorldMapData.MAP_W - 1)
        val minY = floor(-originY / tileSize).toInt().coerceAtLeast(0)
        val maxY = floor((size.height - originY) / tileSize).toInt().coerceAtMost(WorldMapData.MAP_H - 1)

        // Base background
        drawRect(Color(0xFF10161B))

        // Index hidden keys & lockables for fast tile draw
        val keyByPos = state.hiddenKeys.filter { !it.found }.associateBy { it.worldX to it.worldY }
        val lockByPos = state.lockables.values.associateBy { it.worldX to it.worldY }

        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val px = originX + x * tileSize
                val py = originY + y * tileSize
                val cellKey = WorldMapData.cellKey(x, y)
                val isRevealed = cellKey in state.revealedCells

                if (!isRevealed) {
                    // Pixelated fog of war
                    val checker = (x + y) % 2 == 0
                    drawRect(if (checker) Color(0xFF141B20) else Color(0xFF182127), Offset(px, py), Size(tileSize + 1f, tileSize + 1f))
                    continue
                }

                val region = WorldMapData.regionAt(x, y)
                val tile = worldGrid[y][x]
                drawTilePixelArt(tile, region, x, y, px, py, tileSize, pulse, state, keyByPos, lockByPos)
            }
        }

        // Draw Max first if behind player, or after if in front
        val heroScreenX = originX + state.playerX * tileSize
        val heroScreenY = originY + state.playerY * tileSize
        val maxScreenX = originX + state.maxX * tileSize
        val maxScreenY = originY + state.maxY * tileSize

        if (state.maxStatus == MaxStatus.FOLLOWING) {
            if (maxScreenY < heroScreenY) {
                drawMaxPixelSprite(maxScreenX, maxScreenY, tileSize, state.walkAnimTime, state.playerMoving, pulse, state.maxAlertText != null)
                drawHeroPixelSprite(heroScreenX, heroScreenY, tileSize, state.walkAnimTime, state.playerMoving, state.playerFacingX)
            } else {
                drawHeroPixelSprite(heroScreenX, heroScreenY, tileSize, state.walkAnimTime, state.playerMoving, state.playerFacingX)
                drawMaxPixelSprite(maxScreenX, maxScreenY, tileSize, state.walkAnimTime, state.playerMoving, pulse, state.maxAlertText != null)
            }
        } else {
            drawHeroPixelSprite(heroScreenX, heroScreenY, tileSize, state.walkAnimTime, state.playerMoving, state.playerFacingX)
        }

        // Pulsing objective beacon for tutorial (Radio station or Max's house)
        val beaconPos = when {
            !state.radioVisited -> 6.5f to 5.5f
            state.maxStatus != MaxStatus.FOLLOWING -> 12.5f to 12.5f
            else -> null
        }
        if (beaconPos != null) {
            val bx = originX + beaconPos.first * tileSize
            val by = originY + beaconPos.second * tileSize
            val rad = tileSize * (0.35f + pulse * 0.45f)
            val color = if (!state.radioVisited) Color(0xFF7CFF5A) else Color(0xFFFF9B42)
            drawCircle(color.copy(alpha = (1f - pulse) * 0.65f), rad, Offset(bx, by), style = Stroke(3.5f))
        }

        // Atmospheric zone vignette overlay
        val zoneTint = when (state.currentRegion) {
            RegionId.PUEBLO -> Color.Transparent
            RegionId.CARRETERA, RegionId.GRANJAS, RegionId.BOSQUE -> Color(0x1CF5A623)
            RegionId.ZONA_ROJA -> Color(0x36E5484D)
        }
        if (zoneTint != Color.Transparent) {
            drawRect(zoneTint)
        }

        // Dynamic Rain effect!
        if (state.isRaining) {
            val drops = 42
            for (i in 0 until drops) {
                val fx = ((i * 97 + pulse * size.width * 1.4f) % (size.width + 60f)) - 30f
                val fy = ((i * 151 + pulse * size.height * 2.1f) % (size.height + 60f)) - 30f
                drawLine(Color(0x66A9DCFF), Offset(fx, fy), Offset(fx - 12f, fy + 26f), strokeWidth = 2f)
            }
        }

        // Subtle vignette edge framing
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0x660B1014)),
                center = Offset(size.width / 2f, size.height / 2f),
                radius = maxOf(size.width, size.height) * 0.68f,
            )
        )
    }
}

private fun DrawScope.drawTilePixelArt(
    tile: TileType,
    region: RegionId,
    gx: Int,
    gy: Int,
    px: Float,
    py: Float,
    s: Float,
    pulse: Float,
    state: GameUiState,
    keyByPos: Map<Pair<Int, Int>, com.example.game.model.HiddenKeySpot>,
    lockByPos: Map<Pair<Int, Int>, com.example.game.model.LockedDoorOrTrunk>,
) {
    val grassBase = when (region) {
        RegionId.PUEBLO -> Color(0xFF4F6B43)
        RegionId.CARRETERA -> Color(0xFF5F6248)
        RegionId.GRANJAS -> Color(0xFF5D6C3E)
        RegionId.BOSQUE -> Color(0xFF3E5938)
        RegionId.ZONA_ROJA -> Color(0xFF553835)
    }
    val grassAlt = when (region) {
        RegionId.PUEBLO -> Color(0xFF48623D)
        RegionId.CARRETERA -> Color(0xFF565941)
        RegionId.GRANJAS -> Color(0xFF556338)
        RegionId.BOSQUE -> Color(0xFF364E31)
        RegionId.ZONA_ROJA -> Color(0xFF4B302D)
    }
    drawRect(if ((gx + gy) % 2 == 0) grassBase else grassAlt, Offset(px, py), Size(s + 1f, s + 1f))

    val hasHiddenKey = keyByPos.containsKey(gx to gy)

    when (tile) {
        TileType.DIRT_PATH -> {
            drawRect(Color(0xFF8B7355), Offset(px, py), Size(s + 1f, s + 1f))
            drawRect(Color(0xFF7B6549), Offset(px + s * 0.14f, py + s * 0.25f), Size(s * 0.22f, s * 0.16f))
            drawRect(Color(0xFF9C8362), Offset(px + s * 0.62f, py + s * 0.65f), Size(s * 0.18f, s * 0.14f))
        }
        TileType.ASPHALT -> {
            drawRect(Color(0xFF33393E), Offset(px, py), Size(s + 1f, s + 1f))
            if (gy == 8 || gx == 33) {
                drawRect(Color(0xFFD9AE38), Offset(px + s * 0.2f, py + s * 0.46f), Size(s * 0.6f, s * 0.08f))
            }
        }
        TileType.TALL_GRASS -> {
            val gCol = Color(0xFF354C2D)
            drawRect(gCol, Offset(px + s * 0.16f, py + s * 0.35f), Size(s * 0.1f, s * 0.36f))
            drawRect(gCol, Offset(px + s * 0.42f, py + s * 0.22f), Size(s * 0.1f, s * 0.5f))
            drawRect(Color(0xFF6B8E56), Offset(px + s * 0.68f, py + s * 0.32f), Size(s * 0.1f, s * 0.42f))
        }
        TileType.MUD -> {
            drawRect(Color(0xFF533B2A), Offset(px, py), Size(s + 1f, s + 1f))
            drawRoundRect(Color(0xFF3E2A1C), Offset(px + s * 0.18f, py + s * 0.28f), Size(s * 0.52f, s * 0.36f), CornerRadius(s * 0.18f))
        }
        TileType.CROP -> {
            drawRect(Color(0xFF59402B), Offset(px, py), Size(s + 1f, s + 1f))
            for (r in 0..2) {
                drawRect(Color(0xFF83B144), Offset(px + s * 0.1f, py + s * (0.18f + r * 0.28f)), Size(s * 0.8f, s * 0.14f))
            }
            drawRect(Color(0xFFE7C94A), Offset(px + s * 0.35f, py + s * 0.2f), Size(s * 0.12f, s * 0.12f))
        }
        TileType.WATER_RIVER, TileType.WATER_LAKE -> {
            drawRect(Color(0xFF286996), Offset(px, py), Size(s + 1f, s + 1f))
            val waveOff = sin((pulse * 6.28f) + gx + gy).toFloat() * s * 0.08f
            drawRect(Color(0xFF4FB3FF).copy(alpha = 0.6f), Offset(px + s * 0.18f + waveOff, py + s * 0.32f), Size(s * 0.5f, s * 0.08f))
            drawRect(Color(0xFF88D3FF).copy(alpha = 0.5f), Offset(px + s * 0.32f - waveOff, py + s * 0.65f), Size(s * 0.36f, s * 0.07f))
        }
        TileType.WATER_PUDDLE -> {
            drawOval(Color(0xFF3B81AD), Offset(px + s * 0.12f, py + s * 0.28f), Size(s * 0.76f, s * 0.46f))
            drawOval(Color(0xFF79C7F5).copy(alpha = 0.55f), Offset(px + s * 0.24f, py + s * 0.36f), Size(s * 0.35f, s * 0.16f))
        }
        TileType.WATER_WELL -> {
            drawCircle(Color(0xFF6F7A82), s * 0.38f, Offset(px + s * 0.5f, py + s * 0.52f))
            drawCircle(Color(0xFF2B7AB0), s * 0.25f, Offset(px + s * 0.5f, py + s * 0.52f))
            drawRect(Color(0xFF7B5132), Offset(px + s * 0.12f, py + s * 0.1f), Size(s * 0.76f, s * 0.12f))
        }
        TileType.WATER_FAUCET -> {
            drawRect(Color(0xFF7B8891), Offset(px + s * 0.4f, py + s * 0.34f), Size(s * 0.2f, s * 0.46f))
            drawRect(Color(0xFF56636C), Offset(px + s * 0.28f, py + s * 0.28f), Size(s * 0.44f, s * 0.12f))
            drawCircle(Color(0xFF4FB3FF), s * 0.11f, Offset(px + s * 0.5f, py + s * 0.78f))
        }
        TileType.TREE -> {
            drawRect(Color(0xFF523925), Offset(px + s * 0.42f, py + s * 0.6f), Size(s * 0.16f, s * 0.32f))
            drawCircle(Color(0xFF284222), s * 0.36f, Offset(px + s * 0.5f, py + s * 0.42f))
            drawCircle(Color(0xFF3E6334), s * 0.26f, Offset(px + s * 0.44f, py + s * 0.34f))
        }
        TileType.ROCK -> {
            drawRoundRect(Color(0xFF6B7379), Offset(px + s * 0.14f, py + s * 0.34f), Size(s * 0.72f, s * 0.48f), CornerRadius(s * 0.18f))
            drawRoundRect(Color(0xFF8C959C), Offset(px + s * 0.22f, py + s * 0.38f), Size(s * 0.42f, s * 0.2f), CornerRadius(s * 0.08f))
        }
        TileType.MOUNTAIN -> {
            val peak = Path().apply {
                moveTo(px, py + s)
                lineTo(px + s * 0.5f, py + s * 0.12f)
                lineTo(px + s, py + s)
                close()
            }
            drawPath(peak, Color(0xFF444A4F))
            val cap = Path().apply {
                moveTo(px + s * 0.34f, py + s * 0.4f)
                lineTo(px + s * 0.5f, py + s * 0.12f)
                lineTo(px + s * 0.66f, py + s * 0.4f)
                close()
            }
            drawPath(cap, Color(0xFF7B858C))
        }
        TileType.LEDGE_ROPE -> {
            val used = "ledge_23_33" in state.ropeUsedLedges
            drawRect(Color(0xFF5D5348), Offset(px, py), Size(s + 1f, s + 1f))
            drawLine(if (used) Color(0xFFD5B071) else Color(0xFF9C7B48), Offset(px + s * 0.5f, py), Offset(px + s * 0.5f, py + s), strokeWidth = if (used) 8f else 4f)
        }
        TileType.WALL -> {
            drawRect(Color(0xFF6E655A), Offset(px, py), Size(s + 1f, s + 1f))
            drawRect(Color(0xFF4E473E), Offset(px, py + s * 0.72f), Size(s + 1f, s * 0.28f))
            drawRect(Color(0xFF394047), Offset(px + s * 0.22f, py + s * 0.22f), Size(s * 0.56f, s * 0.32f))
        }
        TileType.ROOF -> {
            val roofColor = when (region) {
                RegionId.PUEBLO -> Color(0xFF6E3B33)
                RegionId.GRANJAS -> Color(0xFF7D342B)
                RegionId.ZONA_ROJA -> Color(0xFF4B5546)
                else -> Color(0xFF4E5B64)
            }
            drawRect(roofColor, Offset(px, py), Size(s + 1f, s + 1f))
            drawRect(Color.Black.copy(alpha = 0.22f), Offset(px, py + s * 0.45f), Size(s + 1f, s * 0.1f))
        }
        TileType.DOOR_OPEN -> {
            drawRect(Color(0xFF6E655A), Offset(px, py), Size(s + 1f, s + 1f))
            drawRoundRect(Color(0xFF4A311F), Offset(px + s * 0.2f, py + s * 0.16f), Size(s * 0.6f, s * 0.84f), CornerRadius(4f))
            drawCircle(Color(0xFF7CFF5A), s * 0.08f, Offset(px + s * 0.68f, py + s * 0.58f))
        }
        TileType.DOOR_LOCKED -> {
            val locked = lockByPos[gx to gy]?.unlocked != true
            drawRect(Color(0xFF5D564E), Offset(px, py), Size(s + 1f, s + 1f))
            drawRoundRect(Color(0xFF3F2B1D), Offset(px + s * 0.2f, py + s * 0.16f), Size(s * 0.6f, s * 0.84f), CornerRadius(4f))
            drawCircle(if (locked) Color(0xFFE5484D) else Color(0xFF7CFF5A), s * 0.12f, Offset(px + s * 0.5f, py + s * 0.56f))
        }
        TileType.CAR_BODY -> {
            drawRect(Color(0xFF33393E), Offset(px, py), Size(s + 1f, s + 1f))
            drawRoundRect(Color(0xFF5C6C78), Offset(px + s * 0.05f, py + s * 0.18f), Size(s * 0.95f, s * 0.64f), CornerRadius(8f))
            drawRect(Color(0xFF28343D), Offset(px + s * 0.25f, py + s * 0.28f), Size(s * 0.55f, s * 0.44f))
        }
        TileType.CAR_TRUNK -> {
            val lock = lockByPos[gx to gy]
            drawRect(Color(0xFF33393E), Offset(px, py), Size(s + 1f, s + 1f))
            drawRoundRect(Color(0xFF495661), Offset(px, py + s * 0.22f), Size(s * 0.82f, s * 0.56f), CornerRadius(6f))
            val dotColor = when {
                lock?.unlocked == false -> Color(0xFFEAB308)
                lock?.trunkLooted == false -> Color(0xFF7CFF5A)
                else -> Color(0xFF7E8A94)
            }
            drawCircle(dotColor, s * 0.12f, Offset(px + s * 0.56f, py + s * 0.5f))
        }
        TileType.BARREL_RAD -> {
            drawCircle(Color(0xFF7CFF5A).copy(alpha = 0.22f + pulse * 0.18f), s * 0.52f, Offset(px + s * 0.5f, py + s * 0.5f))
            drawRoundRect(Color(0xFFEAB308), Offset(px + s * 0.24f, py + s * 0.2f), Size(s * 0.52f, s * 0.62f), CornerRadius(8f))
            drawRect(Color(0xFF1A2024), Offset(px + s * 0.24f, py + s * 0.44f), Size(s * 0.52f, s * 0.12f))
        }
        TileType.FENCE -> {
            drawRect(Color(0xFF7B5B3E), Offset(px, py + s * 0.36f), Size(s + 1f, s * 0.12f))
            drawRect(Color(0xFF7B5B3E), Offset(px, py + s * 0.62f), Size(s + 1f, s * 0.12f))
            drawRect(Color(0xFF5D432C), Offset(px + s * 0.15f, py + s * 0.2f), Size(s * 0.14f, s * 0.65f))
            drawRect(Color(0xFF5D432C), Offset(px + s * 0.7f, py + s * 0.2f), Size(s * 0.14f, s * 0.65f))
        }
        TileType.POT -> {
            drawRoundRect(Color(0xFF9C543B), Offset(px + s * 0.26f, py + s * 0.48f), Size(s * 0.48f, s * 0.36f), CornerRadius(6f))
            drawCircle(Color(0xFF4CAF50), s * 0.22f, Offset(px + s * 0.5f, py + s * 0.38f))
        }
        TileType.CAMP_TENT -> {
            val tent = Path().apply {
                moveTo(px + s * 0.12f, py + s * 0.82f)
                lineTo(px + s * 0.5f, py + s * 0.18f)
                lineTo(px + s * 0.88f, py + s * 0.82f)
                close()
            }
            drawPath(tent, Color(0xFF4F6B43))
            drawLine(Color(0xFFD99E32), Offset(px + s * 0.5f, py + s * 0.18f), Offset(px + s * 0.5f, py + s * 0.82f), strokeWidth = 5f)
        }
        TileType.RADIO_TOWER -> {
            drawLine(Color(0xFFB4C0C8), Offset(px + s * 0.3f, py + s * 0.9f), Offset(px + s * 0.5f, py + s * 0.12f), strokeWidth = 4f)
            drawLine(Color(0xFFB4C0C8), Offset(px + s * 0.7f, py + s * 0.9f), Offset(px + s * 0.5f, py + s * 0.12f), strokeWidth = 4f)
            drawCircle(Color(0xFFE5484D).copy(alpha = 0.5f + pulse * 0.5f), s * 0.12f, Offset(px + s * 0.5f, py + s * 0.12f))
        }
        TileType.GRASS -> Unit
    }

    // Subtle shimmer on hidden keys inside rocks, grass, and flowerpots!
    if (hasHiddenKey) {
        val alpha = 0.35f + abs(sin(pulse * Math.PI)).toFloat() * 0.65f
        drawCircle(Color(0xFFFFE066).copy(alpha = alpha), s * 0.12f, Offset(px + s * 0.68f, py + s * 0.28f))
    }
}

/** Crisp pixel-art protagonist matching the user's attached beanie + leather jacket design. */
private fun DrawScope.drawHeroPixelSprite(
    cx: Float,
    cy: Float,
    s: Float,
    walkAnim: Float,
    moving: Boolean,
    facingX: Float,
) {
    val bob = if (moving) abs(sin(walkAnim)) * s * 0.08f else 0f
    val legSwing = if (moving) sin(walkAnim) * s * 0.09f else 0f
    val u = s * 0.06f

    // Ground shadow
    drawOval(Color(0x66000000), Offset(cx - s * 0.26f, cy + s * 0.28f), Size(s * 0.52f, s * 0.18f))

    // Backpack peek
    drawRoundRect(Color(0xFF5D664B), Offset(cx - 4.2f * u, cy - 3.5f * u - bob), Size(8.4f * u, 6.2f * u), CornerRadius(3f))

    // Jeans legs & sneakers
    drawRect(Color(0xFF2E547A), Offset(cx - 2.6f * u, cy + 1.8f * u + legSwing - bob), Size(2.2f * u, 3.6f * u))
    drawRect(Color(0xFF2E547A), Offset(cx + 0.4f * u, cy + 1.8f * u - legSwing - bob), Size(2.2f * u, 3.6f * u))
    drawRect(Color(0xFF1A1E22), Offset(cx - 2.8f * u, cy + 5.1f * u + legSwing - bob), Size(2.6f * u, 1.3f * u))
    drawRect(Color(0xFF1A1E22), Offset(cx + 0.2f * u, cy + 5.1f * u - legSwing - bob), Size(2.6f * u, 1.3f * u))

    // Leather jacket + dark tee
    drawRoundRect(Color(0xFF473225), Offset(cx - 3.2f * u, cy - 3.2f * u - bob), Size(6.4f * u, 5.4f * u), CornerRadius(4f))
    drawRect(Color(0xFF1F2224), Offset(cx - 1.2f * u, cy - 3.0f * u - bob), Size(2.4f * u, 4.8f * u))

    // Head & beanie
    drawRoundRect(Color(0xFFE0B088), Offset(cx - 2.5f * u, cy - 7.0f * u - bob), Size(5.0f * u, 4.2f * u), CornerRadius(6f))
    drawRoundRect(Color(0xFF1F2226), Offset(cx - 2.8f * u, cy - 8.4f * u - bob), Size(5.6f * u, 2.8f * u), CornerRadius(6f))
    // Eyes following horizontal facing slightly
    val eyeOff = facingX.coerceIn(-1f, 1f) * 0.5f * u
    drawRect(Color(0xFF1A1C1E), Offset(cx - 1.3f * u + eyeOff, cy - 5.1f * u - bob), Size(0.8f * u, 0.9f * u))
    drawRect(Color(0xFF1A1C1E), Offset(cx + 0.7f * u + eyeOff, cy - 5.1f * u - bob), Size(0.8f * u, 0.9f * u))
}

/** Crisp pixel-art Max matching the user's attached shepherd coat, red collar & golden tag! */
private fun DrawScope.drawMaxPixelSprite(
    cx: Float,
    cy: Float,
    s: Float,
    walkAnim: Float,
    moving: Boolean,
    pulse: Float,
    alert: Boolean,
) {
    val bob = if (moving) abs(sin(walkAnim + 1.2f)) * s * 0.06f else 0f
    val u = s * 0.052f

    // Shadow
    drawOval(Color(0x55000000), Offset(cx - s * 0.22f, cy + s * 0.2f), Size(s * 0.44f, s * 0.14f))

    // Wagging tail
    val wag = sin(pulse * 12f).toFloat() * 1.4f * u
    drawLine(Color(0xFF47433E), Offset(cx - 3.6f * u, cy + 0.2f * u - bob), Offset(cx - 5.6f * u, cy - 1.6f * u + wag - bob), strokeWidth = 1.6f * u)

    // Paws
    drawRect(Color(0xFFC18A53), Offset(cx - 2.8f * u, cy + 2.0f * u - bob), Size(1.3f * u, 2.4f * u))
    drawRect(Color(0xFFC18A53), Offset(cx + 1.4f * u, cy + 2.0f * u - bob), Size(1.3f * u, 2.4f * u))

    // Body (dark shepherd grey + tan belly)
    drawRoundRect(Color(0xFF47433E), Offset(cx - 3.8f * u, cy - 1.2f * u - bob), Size(7.6f * u, 3.8f * u), CornerRadius(6f))
    drawRoundRect(Color(0xFFC6945E), Offset(cx - 1.2f * u, cy + 0.5f * u - bob), Size(4.4f * u, 1.9f * u), CornerRadius(4f))

    // Head & pointed ears
    drawRoundRect(Color(0xFF47433E), Offset(cx + 1.0f * u, cy - 4.4f * u - bob), Size(4.2f * u, 3.8f * u), CornerRadius(6f))
    drawRect(Color(0xFFD09C64), Offset(cx + 3.0f * u, cy - 2.5f * u - bob), Size(2.8f * u, 1.8f * u))
    drawRect(Color(0xFF1A1C1E), Offset(cx + 5.2f * u, cy - 2.4f * u - bob), Size(0.9f * u, 0.9f * u)) // Nose
    drawRect(Color(0xFF47433E), Offset(cx + 1.4f * u, cy - 5.8f * u - bob), Size(1.2f * u, 1.6f * u)) // Left ear
    drawRect(Color(0xFF47433E), Offset(cx + 3.6f * u, cy - 5.8f * u - bob), Size(1.2f * u, 1.6f * u)) // Right ear

    // Red collar + glowing gold tag!
    drawRect(Color(0xFFB8322F), Offset(cx + 1.0f * u, cy - 0.8f * u - bob), Size(3.8f * u, 1.1f * u))
    drawCircle(Color(0xFFFFD447), 0.9f * u, Offset(cx + 3.8f * u, cy + 0.4f * u - bob))

    // Alert badge when sniffing hidden key or danger!
    if (alert) {
        drawCircle(Color(0xFFFFD447), s * 0.14f, Offset(cx + 2.8f * u, cy - 8.2f * u - bob))
        drawRect(Color(0xFF1A2024), Offset(cx + 2.5f * u, cy - 9.0f * u - bob), Size(0.6f * u, 1.6f * u))
    }
}
