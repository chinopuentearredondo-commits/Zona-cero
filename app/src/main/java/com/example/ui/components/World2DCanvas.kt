package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import com.example.game.data.WorldMapData
import com.example.game.model.EquipSlot
import com.example.game.model.GameUiState
import com.example.game.model.HiddenKeySpot
import com.example.game.model.LockedDoorOrTrunk
import com.example.game.model.MaxStatus
import com.example.game.model.RegionId
import com.example.game.model.TileType
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * High-density horizontal 2D pixel-art overworld modeled after the user's MiniDayZ reference screenshot:
 * - Desaturated ash/taupe earth with continuous stippled pixel grain (no flat grid squares)
 * - Auto-tiled pebbled asphalt & dirt roads with worn organic shoulders blending into the earth
 * - Detailed corrugated-roof & timber buildings with front facades, shadows, boarded windows, awnings
 * - Multi-tile abandoned red/cream buses, rusted pickups/sedans, twin gas pumps, supply stalls
 * - Wooden-bordered garden crop beds, mossy grey rocks, gnarled olive-grey trees, cut stumps
 * - Wooden utility poles connected by sagging overhead power cables
 * - Smooth button-driven zoom (+ / -) across wide panoramic to close-up detail views
 */
@Composable
fun World2DCanvas(
    state: GameUiState,
    worldGrid: Array<Array<TileType>>,
    onTapWorld: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "world_anim")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )

    val animZoom by animateFloatAsState(
        targetValue = state.worldZoom,
        animationSpec = tween(durationMillis = 220),
        label = "world_zoom",
    )

    val eqVisual = HeroEquipmentVisual(
        weaponId = state.equipped[EquipSlot.WEAPON]
            ?.let { uid -> state.inventory.find { it.uid == uid }?.itemId }
            ?: "palo_madera",
        maskId = state.equipped[EquipSlot.MASK]
            ?.let { uid -> state.inventory.find { it.uid == uid }?.itemId },
        suitId = state.equipped[EquipSlot.SUIT]
            ?.let { uid -> state.inventory.find { it.uid == uid }?.itemId },
        backpackId = state.equipped[EquipSlot.BACKPACK]
            ?.let { uid -> state.inventory.find { it.uid == uid }?.itemId },
        hasWorkBoots = state.equipped[EquipSlot.BOOTS]
            ?.let { uid -> state.inventory.find { it.uid == uid }?.itemId == "botas_trabajo" }
            ?: false,
    )
    val heroDir = resolveSpriteDir(state.playerFacingX, state.playerFacingY, SpriteDir.FRONT)
    val maxDir = resolveSpriteDir(state.playerX - state.maxX, state.playerY - state.maxY, heroDir)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { onTapWorld() }
            }
    ) {
        // Responsive tile size scaled by user's discrete zoom buttons (+ / -)
        val baseTile = minOf(size.width * 0.088f, size.height * 0.168f)
        val tileSize = (baseTile * animZoom).coerceIn(38f, 158f)
        val camX = state.playerX
        val camY = state.playerY
        val originX = size.width / 2f - camX * tileSize
        val originY = size.height / 2f - camY * tileSize

        val minX = floor(-originX / tileSize).toInt().coerceAtLeast(0)
        val maxX = floor((size.width - originX) / tileSize).toInt().coerceAtMost(WorldMapData.MAP_W - 1)
        val minY = floor(-originY / tileSize).toInt().coerceAtLeast(0)
        val maxY = floor((size.height - originY) / tileSize).toInt().coerceAtMost(WorldMapData.MAP_H - 1)

        // Desaturated ash outer backdrop matching reference
        drawRect(Color(0xFF2B2926))

        val keyByPos = state.hiddenKeys.filter { !it.found }.associateBy { it.worldX to it.worldY }
        val lockByPos = state.lockables.values.associateBy { it.worldX to it.worldY }

        // Pass 1: Continuous ground terrain, stippled grain & auto-tiled roads/water/crops
        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val px = originX + x * tileSize
                val py = originY + y * tileSize
                val cellKey = WorldMapData.cellKey(x, y)
                if (cellKey !in state.revealedCells) {
                    drawFogTile(x, y, px, py, tileSize)
                    continue
                }
                val region = WorldMapData.regionAt(x, y)
                val tile = worldGrid[y][x]
                drawGroundAndAutoTile(worldGrid, tile, region, x, y, px, py, tileSize, pulse)
            }
        }

        // Pass 2: Structures, vehicles, trees, mossy rocks, stalls, pumps, stumps, keys
        val visiblePoles = mutableListOf<Pair<Int, Int>>()
        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val cellKey = WorldMapData.cellKey(x, y)
                if (cellKey !in state.revealedCells) continue
                val tile = worldGrid[y][x]
                val px = originX + x * tileSize
                val py = originY + y * tileSize
                val region = WorldMapData.regionAt(x, y)
                if (tile == TileType.POWER_POLE) visiblePoles.add(x to y)
                drawStructureOrProp(worldGrid, tile, region, x, y, px, py, tileSize, pulse, state, keyByPos, lockByPos)
            }
        }

        // Pass 3: Depth-sorted characters (protagonist & Max)
        val heroScreenX = originX + state.playerX * tileSize
        val heroScreenY = originY + state.playerY * tileSize
        val maxScreenX = originX + state.maxX * tileSize
        val maxScreenY = originY + state.maxY * tileSize

        if (state.maxStatus == MaxStatus.FOLLOWING) {
            if (maxScreenY < heroScreenY) {
                drawDetailedPixelMax(maxScreenX, maxScreenY, tileSize, state.walkAnimTime, state.playerMoving, pulse, maxDir, state.maxAlertText != null)
                drawDetailedPixelHero(heroScreenX, heroScreenY, tileSize, state.walkAnimTime, state.playerMoving, state.isSprinting, pulse, heroDir, eqVisual)
            } else {
                drawDetailedPixelHero(heroScreenX, heroScreenY, tileSize, state.walkAnimTime, state.playerMoving, state.isSprinting, pulse, heroDir, eqVisual)
                drawDetailedPixelMax(maxScreenX, maxScreenY, tileSize, state.walkAnimTime, state.playerMoving, pulse, maxDir, state.maxAlertText != null)
            }
        } else {
            drawDetailedPixelHero(heroScreenX, heroScreenY, tileSize, state.walkAnimTime, state.playerMoving, state.isSprinting, pulse, heroDir, eqVisual)
        }

        // Pass 4: Sagging overhead power lines connecting utility poles along y=10
        drawOverheadPowerLines(originX, originY, tileSize, state.revealedCells, minX, maxX, minY, maxY)

        // Objective ground beacon (Radio station or Max's house)
        val beaconPos = when {
            !state.radioVisited -> 6.5f to 5.5f
            state.maxStatus != MaxStatus.FOLLOWING -> 12.5f to 12.5f
            else -> null
        }
        if (beaconPos != null) {
            val bx = originX + beaconPos.first * tileSize
            val by = originY + beaconPos.second * tileSize
            val rad = tileSize * (0.38f + pulse * 0.62f)
            val color = if (!state.radioVisited) Color(0xFF9EE83B) else Color(0xFFEBA538)
            drawCircle(color.copy(alpha = (1f - pulse) * 0.7f), rad, Offset(bx, by), style = Stroke(3f))
            drawCircle(color.copy(alpha = 0.22f), tileSize * 0.2f, Offset(bx, by))
        }

        // Subtle highlight frame around active contextual target
        state.contextualAction?.let { act ->
            if (act.worldX > 0 || act.worldY > 0) {
                val ax = originX + (act.worldX + 0.5f) * tileSize
                val ay = originY + (act.worldY + 0.5f) * tileSize
                val glow = Color(0xFFF3D16B)
                drawCircle(glow.copy(alpha = 0.16f + abs(sin(pulse * Math.PI)).toFloat() * 0.2f), tileSize * 0.55f, Offset(ax, ay))
                drawRoundRect(
                    glow.copy(alpha = 0.85f),
                    Offset(ax - tileSize * 0.42f, ay - tileSize * 0.42f),
                    Size(tileSize * 0.84f, tileSize * 0.84f),
                    CornerRadius(4f),
                    style = Stroke(2.2f),
                )
            }
        }

        // Subtle zone atmosphere (very restrained so ash/earth palette stays true to screenshot!)
        val zoneTint = when (state.currentRegion) {
            RegionId.PUEBLO -> Color(0x05000000)
            RegionId.CARRETERA, RegionId.GRANJAS -> Color(0x10B08A42)
            RegionId.BOSQUE -> Color(0x12384534)
            RegionId.ZONA_ROJA -> Color(0x2899322B)
        }
        drawRect(zoneTint)

        // Drifting ash / dust motes
        for (i in 0 until 20) {
            val mx = ((i * 127 + pulse * size.width * 0.45f) % size.width)
            val my = ((i * 89 + sin(pulse * 6.28f + i).toFloat() * 14f + i * 29) % size.height)
            drawRect(Color(0xFFCFC8B8).copy(alpha = 0.22f), Offset(mx, my), Size(2.4f, 2.4f))
        }

        // Rain streaks when raining
        if (state.isRaining) {
            for (i in 0 until 52) {
                val fx = ((i * 97 + pulse * size.width * 1.55f) % (size.width + 60f)) - 30f
                val fy = ((i * 151 + pulse * size.height * 2.1f) % (size.height + 60f)) - 30f
                drawLine(Color(0x6BAECAE0), Offset(fx, fy), Offset(fx - 12f, fy + 26f), strokeWidth = 1.8f)
            }
        }

        // Restrained gritty vignette
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0x52181613)),
                center = Offset(size.width / 2f, size.height / 2f),
                radius = maxOf(size.width, size.height) * 0.78f,
            )
        )
    }
}

private fun DrawScope.drawFogTile(x: Int, y: Int, px: Float, py: Float, s: Float) {
    val h = tileHash(x, y)
    drawRect(Color(0xFF282623), Offset(px, py), Size(s + 1f, s + 1f))
    if (h % 3 == 0) {
        drawRect(Color(0xFF322F2B), Offset(px + s * 0.1f, py + s * 0.2f), Size(s * 0.3f, s * 0.14f))
    }
    if (h % 5 == 0) {
        drawRect(Color(0xFF211F1C), Offset(px + s * 0.55f, py + s * 0.6f), Size(s * 0.32f, s * 0.18f))
    }
}

private fun tileHash(x: Int, y: Int): Int =
    ((x * 73856093) xor (y * 19349663) xor ((x + y) * 83492791)) and 0x7FFFFFFF

private fun isRoad(t: TileType): Boolean =
    t == TileType.DIRT_PATH || t == TileType.ASPHALT || t == TileType.CAR_BODY ||
        t == TileType.CAR_TRUNK || t == TileType.BUS_LEFT || t == TileType.BUS_RIGHT

private fun isBuilding(t: TileType): Boolean =
    t == TileType.WALL || t == TileType.ROOF || t == TileType.DOOR_OPEN || t == TileType.DOOR_LOCKED

private fun neighborAt(grid: Array<Array<TileType>>, x: Int, y: Int): TileType? =
    if (x in 0 until WorldMapData.MAP_W && y in 0 until WorldMapData.MAP_H) grid[y][x] else null

/**
 * Pass 1: Continuous desaturated ash/taupe ground with deterministic pixel stipple,
 * auto-tiled organic roads blending into the earth, and wooden-bordered garden crop beds.
 */
private fun DrawScope.drawGroundAndAutoTile(
    grid: Array<Array<TileType>>,
    tile: TileType,
    region: RegionId,
    gx: Int,
    gy: Int,
    px: Float,
    py: Float,
    s: Float,
    pulse: Float,
) {
    val u = s / 16f
    val h = tileHash(gx, gy)

    // Unified gritty ash-taupe ground palette matching the MiniDayZ screenshot!
    val baseEarth = when (region) {
        RegionId.PUEBLO -> Color(0xFF6F6A5E)
        RegionId.CARRETERA -> Color(0xFF6B655B)
        RegionId.GRANJAS -> Color(0xFF6B6658)
        RegionId.BOSQUE -> Color(0xFF606253)
        RegionId.ZONA_ROJA -> Color(0xFF67544C)
    }
    drawRect(baseEarth, Offset(px, py), Size(s + 1f, s + 1f))

    // Dense stippled pixel texture (breaks up any tile-grid feel!)
    val speckLight = when (region) {
        RegionId.ZONA_ROJA -> Color(0xFF7D655B)
        RegionId.BOSQUE -> Color(0xFF737563)
        else -> Color(0xFF817B6D)
    }
    val speckDark = Color(0xFF565148)
    val speckDeep = Color(0xFF433F38)
    for (i in 0 until 14) {
        val sh = tileHash(gx * 17 + i, gy * 31 + i * 3)
        val rx = (sh % 15) * u
        val ry = ((sh / 16) % 15) * u
        val rw = (1 + (sh % 2)) * u
        val rh = u
        val col = when (sh % 4) {
            0 -> speckLight
            1 -> speckDark
            2 -> speckDeep.copy(alpha = 0.45f)
            else -> baseEarth.copy(alpha = 0.8f)
        }
        drawRect(col, Offset(px + rx, py + ry), Size(rw, rh))
    }

    // Subtle tiny dry grass blades, pebbles, debris across open ash ground
    if (tile == TileType.GRASS || tile == TileType.STUMP) {
        if (h % 3 == 0) {
            // Tiny mossy pebble
            val ox = (2 + (h % 10)) * u
            val oy = (3 + ((h / 7) % 10)) * u
            drawRect(Color(0xFF3A3731), Offset(px + ox - u * 0.4f, py + oy + u * 0.6f), Size(3.2f * u, 1.4f * u))
            drawRect(Color(0xFF807A6E), Offset(px + ox, py + oy), Size(2.4f * u, 1.6f * u))
            drawRect(Color(0xFF676D4D), Offset(px + ox, py + oy - u * 0.2f), Size(1.6f * u, 0.8f * u))
        }
        if (h % 4 == 1) {
            // Dry brownish-olive grass tuft
            val ox = (4 + (h % 8)) * u
            val oy = (6 + ((h / 5) % 8)) * u
            drawRect(Color(0xFF4B4736), Offset(px + ox, py + oy), Size(0.8f * u, 2.2f * u))
            drawRect(Color(0xFF666444), Offset(px + ox + u, py + oy - 0.6f * u), Size(0.8f * u, 2.6f * u))
            drawRect(Color(0xFF7A734C), Offset(px + ox + 2 * u, py + oy + 0.2f * u), Size(0.8f * u, 1.8f * u))
        }
        if (h % 13 == 0) {
            // Small dark soil crack / pit
            val ox = (3 + (h % 9)) * u
            val oy = (5 + ((h / 9) % 8)) * u
            drawRect(Color(0xFF332F2A), Offset(px + ox, py + oy), Size(2.8f * u, 1.2f * u))
            drawRect(Color(0xFF4E483E), Offset(px + ox + u, py + oy + u), Size(1.6f * u, 0.8f * u))
        }
    }

    // Auto-tiled roads blending softly into earth!
    if (isRoad(tile)) {
        val isAsphalt = tile != TileType.DIRT_PATH
        val nRoad = neighborAt(grid, gx, gy - 1)?.let(::isRoad) == true
        val sRoad = neighborAt(grid, gx, gy + 1)?.let(::isRoad) == true
        val wRoad = neighborAt(grid, gx - 1, gy)?.let(::isRoad) == true
        val eRoad = neighborAt(grid, gx + 1, gy)?.let(::isRoad) == true

        val roadMain = if (isAsphalt) Color(0xFF4E4B46) else Color(0xFF5C564C)
        val roadShoulder = if (isAsphalt) Color(0xFF5E5A52) else Color(0xFF676156)
        val roadDark = if (isAsphalt) Color(0xFF3D3A36) else Color(0xFF4C463E)

        val padN = if (nRoad) 0f else 1.5f * u
        val padS = if (sRoad) 0f else 1.5f * u
        val padW = if (wRoad) 0f else 1.5f * u
        val padE = if (eRoad) 0f else 1.5f * u

        // Worn outer shoulder
        drawRect(roadShoulder, Offset(px + padW * 0.45f, py + padN * 0.45f), Size(s - (padW + padE) * 0.45f + 1f, s - (padN + padS) * 0.45f + 1f))
        // Core gravel/asphalt strip
        drawRect(roadMain, Offset(px + padW, py + padN), Size(s - padW - padE + 1f, s - padN - padS + 1f))

        // Jagged pixel gravel transition along any exposed edge!
        if (!nRoad) {
            for (i in 0 until 8) {
                val j = (tileHash(gx * 7 + i, gy) % 3) * 0.6f * u
                drawRect(if (i % 2 == 0) roadMain else baseEarth, Offset(px + i * 2 * u, py + j), Size(2 * u, 1.8f * u))
            }
        }
        if (!sRoad) {
            for (i in 0 until 8) {
                val j = (tileHash(gx * 5 + i, gy + 1) % 3) * 0.6f * u
                drawRect(if (i % 2 == 0) roadMain else baseEarth, Offset(px + i * 2 * u, py + s - 2.2f * u - j), Size(2 * u, 2 * u))
            }
        }
        if (!wRoad) {
            for (i in 0 until 8) {
                val j = (tileHash(gx, gy * 11 + i) % 3) * 0.6f * u
                drawRect(if (i % 2 == 0) roadMain else baseEarth, Offset(px + j, py + i * 2 * u), Size(2 * u, 2 * u))
            }
        }
        if (!eRoad) {
            for (i in 0 until 8) {
                val j = (tileHash(gx + 1, gy * 13 + i) % 3) * 0.6f * u
                drawRect(if (i % 2 == 0) roadMain else baseEarth, Offset(px + s - 2.2f * u - j, py + i * 2 * u), Size(2 * u, 2 * u))
            }
        }

        // Dense gravel speckles, cracks & subtle potholes on road surface
        for (i in 0 until 12) {
            val sh = tileHash(gx * 29 + i, gy * 19 + i)
            val rx = 1.5f * u + (sh % 13) * u
            val ry = 1.5f * u + ((sh / 13) % 13) * u
            drawRect(if (sh % 2 == 0) roadDark else Color(0xFF69645C), Offset(px + rx, py + ry), Size(1.3f * u, u))
        }
        if (isAsphalt && h % 5 == 0) {
            // Weathered crack
            drawLine(Color(0xFF2B2926), Offset(px + 2 * u, py + 4 * u), Offset(px + 8 * u, py + 9 * u), strokeWidth = u * 0.55f)
            drawLine(Color(0xFF2B2926), Offset(px + 8 * u, py + 9 * u), Offset(px + 13 * u, py + 12 * u), strokeWidth = u * 0.45f)
        }
        // Subtle worn center line only on main highway y=8 or vertical red-zone road x=33
        if (isAsphalt && ((gy == 8 && tile == TileType.ASPHALT) || (gx == 33 && tile == TileType.ASPHALT))) {
            drawRect(Color(0xFF8C7B52).copy(alpha = 0.45f), Offset(px + 3 * u, py + 7.4f * u), Size(10 * u, 1.2f * u))
        }
        // Scattered roadside rubber tire / trash bits
        if (tile == TileType.ASPHALT && h % 13 == 0) {
            drawCircle(Color(0xFF242220), 1.8f * u, Offset(px + 12 * u, py + 12 * u), style = Stroke(0.9f * u))
        }
    }

    when (tile) {
        TileType.TALL_GRASS -> {
            // Dry dusty scrub tufts faithful to MiniDayZ
            for (b in 0..5) {
                val bx = px + (2f + b * 2.2f + (tileHash(gx + b, gy) % 2)) * u
                val by = py + (6f + (tileHash(gx, gy + b) % 7)) * u
                val bh = (2.8f + ((b + h) % 3) * 1.1f) * u
                drawRect(Color(0xFF474938), Offset(bx, by), Size(u * 0.8f, bh))
                drawRect(Color(0xFF6B6A49), Offset(bx + u * 0.6f, by - u * 0.8f), Size(u * 0.9f, bh))
                drawRect(Color(0xFF8A855C), Offset(bx + u * 0.8f, by - u * 1.0f), Size(u * 0.6f, u * 0.8f))
            }
        }
        TileType.MUD -> {
            drawRect(Color(0xFF483A2F), Offset(px + u, py + u), Size(s - 2 * u, s - 2 * u))
            drawRoundRect(Color(0xFF392D24), Offset(px + 2 * u, py + 3 * u), Size(12 * u, 10 * u), CornerRadius(3 * u))
            drawRect(Color(0xFF5A493C), Offset(px + 4 * u, py + 5 * u), Size(5 * u, 2 * u))
        }
        TileType.CROP -> {
            // Wooden-bordered garden bed with plowed soil rows matching the screenshot!
            val nCrop = neighborAt(grid, gx, gy - 1) == TileType.CROP
            val sCrop = neighborAt(grid, gx, gy + 1) == TileType.CROP
            val wCrop = neighborAt(grid, gx - 1, gy) == TileType.CROP
            val eCrop = neighborAt(grid, gx + 1, gy) == TileType.CROP

            // Rich dark soil bed
            drawRect(Color(0xFF332920), Offset(px, py), Size(s + 1f, s + 1f))
            for (r in 0..2) {
                val ry = py + (2f + r * 4.5f) * u
                drawRect(Color(0xFF241C16), Offset(px + u, ry + 1.8f * u), Size(14 * u, 1.4f * u))
                drawRect(Color(0xFF463729), Offset(px + u, ry), Size(14 * u, 2 * u))
                // Pixel crop sprouts
                for (c in 0..3) {
                    val cx = px + (2.4f + c * 3.2f) * u
                    drawRect(Color(0xFF5B733C), Offset(cx, ry - 0.5f * u), Size(1.6f * u, 1.6f * u))
                    if ((h + c + r) % 2 == 0) {
                        drawRect(Color(0xFF8AA155), Offset(cx + 0.3f * u, ry - 0.9f * u), Size(u, u))
                    } else if ((h + r) % 3 == 0) {
                        drawRect(Color(0xFFC29B44), Offset(cx + 0.4f * u, ry - 0.4f * u), Size(0.8f * u, 0.8f * u))
                    }
                }
            }
            // Outer wooden plank borders & small border rocks (only on outer edges of plot!)
            val plank = Color(0xFF6B533E)
            val plankDark = Color(0xFF3D2E21)
            if (!nCrop) {
                drawRect(plankDark, Offset(px, py), Size(s + 1f, 2 * u))
                drawRect(plank, Offset(px, py + 0.3f * u), Size(s + 1f, 1.2f * u))
            }
            if (!sCrop) {
                drawRect(plankDark, Offset(px, py + s - 2 * u), Size(s + 1f, 2 * u))
                drawRect(plank, Offset(px, py + s - 1.6f * u), Size(s + 1f, 1.2f * u))
                // Small border pebbles just like the screenshot garden beds
                drawRect(Color(0xFF9C9486), Offset(px + 2 * u, py + s - 1.3f * u), Size(1.4f * u, 1.1f * u))
                drawRect(Color(0xFF847D72), Offset(px + 11 * u, py + s - 1.3f * u), Size(1.6f * u, 1.1f * u))
            }
            if (!wCrop) {
                drawRect(plankDark, Offset(px, py), Size(1.8f * u, s + 1f))
                drawRect(plank, Offset(px + 0.3f * u, py), Size(1.1f * u, s + 1f))
            }
            if (!eCrop) {
                drawRect(plankDark, Offset(px + s - 1.8f * u, py), Size(1.8f * u, s + 1f))
                drawRect(plank, Offset(px + s - 1.5f * u, py), Size(1.1f * u, s + 1f))
            }
        }
        TileType.WATER_RIVER, TileType.WATER_LAKE -> {
            val nW = neighborAt(grid, gx, gy - 1)?.isWater == true
            val sW = neighborAt(grid, gx, gy + 1)?.isWater == true
            drawRect(Color(0xFF335163), Offset(px, py), Size(s + 1f, s + 1f))
            if (!nW) drawRect(Color(0xFF4B473D), Offset(px, py), Size(s + 1f, 1.8f * u))
            if (!sW) drawRect(Color(0xFF4B473D), Offset(px, py + s - 1.6f * u), Size(s + 1f, 1.6f * u))
            val shimmer = sin((pulse * 6.28f) + gx + gy).toFloat() * 1.4f * u
            drawRect(Color(0xFF4E7891).copy(alpha = 0.7f), Offset(px + 2 * u + shimmer, py + 4 * u), Size(8 * u, 1.2f * u))
            drawRect(Color(0xFF7CA5BA).copy(alpha = 0.45f), Offset(px + 5 * u - shimmer, py + 10 * u), Size(6 * u, u))
        }
        TileType.WATER_PUDDLE -> {
            drawOval(Color(0xFF3A4E59), Offset(px + 2 * u, py + 5 * u), Size(12 * u, 7 * u))
            drawOval(Color(0xFF5D7C8C).copy(alpha = 0.65f), Offset(px + 3.5f * u, py + 6 * u), Size(7 * u, 3 * u))
        }
        else -> Unit
    }
}

/** Pass 2: Crisp dark-outlined pixel-art buildings, buses, pickups, gas pumps, stalls, rocks & trees. */
private fun DrawScope.drawStructureOrProp(
    grid: Array<Array<TileType>>,
    tile: TileType,
    region: RegionId,
    gx: Int,
    gy: Int,
    px: Float,
    py: Float,
    s: Float,
    pulse: Float,
    state: GameUiState,
    keyByPos: Map<Pair<Int, Int>, HiddenKeySpot>,
    lockByPos: Map<Pair<Int, Int>, LockedDoorOrTrunk>,
) {
    val u = s / 16f
    val h = tileHash(gx, gy)
    val outline = Color(0xFF211E1B)

    when (tile) {
        TileType.WALL -> {
            val southIsOpen = neighborAt(grid, gx, gy + 1)?.let { !isBuilding(it) } == true
            if (southIsOpen) {
                // Detailed front facade + cast ground shadow!
                drawRect(Color(0x4A000000), Offset(px, py + s - 1f), Size(s + 1f, 3.2f * u))
                val facade = when (region) {
                    RegionId.ZONA_ROJA -> Color(0xFF5B554E)
                    RegionId.CARRETERA -> Color(0xFF6B655D)
                    else -> Color(0xFF7D756A)
                }
                val lowerBrick = Color(0xFF544B42)
                drawRect(outline, Offset(px, py), Size(s + 1f, s + 1f))
                drawRect(facade, Offset(px + 0.5f * u, py + 0.5f * u), Size(s - u, s - u))
                // Weathering stain & lower plinth
                drawRect(lowerBrick, Offset(px + 0.5f * u, py + 11.5f * u), Size(s - u, 4 * u))
                // Eave overhang shadow directly under roof
                drawRect(Color(0x55181512), Offset(px, py), Size(s + 1f, 2.5f * u))
                // Boarded / cracked pixel window
                drawRect(Color(0xFF24211E), Offset(px + 4 * u, py + 4 * u), Size(8 * u, 6 * u))
                drawRect(Color(0xFF3E4548), Offset(px + 4.8f * u, py + 4.8f * u), Size(6.4f * u, 4.4f * u))
                drawRect(Color(0xFF6B5E50), Offset(px + 7.6f * u, py + 4.8f * u), Size(0.8f * u, 4.4f * u))
                drawRect(Color(0xFF6B5E50), Offset(px + 4.8f * u, py + 6.8f * u), Size(6.4f * u, 0.8f * u))
                if (h % 3 == 0) {
                    // Wooden plank nailed across window
                    drawLine(Color(0xFF7B5D41), Offset(px + 3.4f * u, py + 5.2f * u), Offset(px + 12.6f * u, py + 8.6f * u), strokeWidth = 1.6f * u)
                }
                drawRect(Color(0xFF474038), Offset(px + 3.4f * u, py + 10 * u), Size(9.2f * u, 1.3f * u))
                // Subtle yellow hazard plaque on select walls
                if (h % 7 == 0) {
                    drawRect(Color(0xFFCFA530), Offset(px + 12.6f * u, py + 6.5f * u), Size(2.2f * u, 2.2f * u))
                }
            } else {
                // Back/upper pitched roof edge matching screenshot's corrugated brown/zinc sheds
                val roofTop = when (region) {
                    RegionId.PUEBLO -> Color(0xFF6C5B4D)
                    RegionId.GRANJAS -> Color(0xFF6B4C41)
                    RegionId.ZONA_ROJA -> Color(0xFF4E5248)
                    else -> Color(0xFF5D5B57)
                }
                val roofShade = roofTop.copy(red = roofTop.red * 0.78f, green = roofTop.green * 0.78f, blue = roofTop.blue * 0.78f)
                drawRect(outline, Offset(px, py), Size(s + 1f, s + 1f))
                drawRect(roofTop, Offset(px + 0.5f * u, py + 0.8f * u), Size(s - u, s - u))
                for (i in 0..7) {
                    drawRect(roofShade, Offset(px + (i * 2f) * u, py + u), Size(0.8f * u, s - u))
                }
                // Ridge beam along top edge
                drawRect(Color(0xFF8C7E6D), Offset(px, py + 1.4f * u), Size(s + 1f, 1.4f * u))
            }
        }
        TileType.ROOF -> {
            // Corrugated tin/shingle roof with rust patches & ridge highlight
            val roofMain = when (region) {
                RegionId.PUEBLO -> Color(0xFF635346)
                RegionId.GRANJAS -> Color(0xFF634338)
                RegionId.ZONA_ROJA -> Color(0xFF474C42)
                else -> Color(0xFF55534F)
            }
            val roofDark = roofMain.copy(red = roofMain.red * 0.74f, green = roofMain.green * 0.74f, blue = roofMain.blue * 0.74f)
            val roofHi = roofMain.copy(red = (roofMain.red * 1.18f).coerceAtMost(1f), green = (roofMain.green * 1.18f).coerceAtMost(1f), blue = (roofMain.blue * 1.18f).coerceAtMost(1f))
            drawRect(roofMain, Offset(px, py), Size(s + 1f, s + 1f))
            for (i in 0..7) {
                drawRect(roofDark, Offset(px + (i * 2f) * u, py), Size(0.8f * u, s + 1f))
            }
            // Horizontal shingle seam + rust blotch
            drawRect(roofDark.copy(alpha = 0.65f), Offset(px, py + 7.5f * u), Size(s + 1f, 0.9f * u))
            if (h % 3 == 0) {
                drawRect(Color(0xFF7B4A34).copy(alpha = 0.55f), Offset(px + 3 * u, py + 4 * u), Size(5 * u, 3 * u))
            }
            if (h % 5 == 0) {
                // Rooftop vent / chimney box
                drawRect(outline, Offset(px + 9.5f * u, py + 3.5f * u), Size(4.2f * u, 4.2f * u))
                drawRect(roofHi, Offset(px + 10.1f * u, py + 4.1f * u), Size(3 * u, 3 * u))
            }
            // Tiny bobbing crow silhouette
            if (h % 11 == 0) {
                val bob = sin(pulse * 6.28f + gx).toFloat() * 0.7f * u
                drawRect(Color(0xFF1A1918), Offset(px + 5 * u, py + 8 * u + bob), Size(2.2f * u, 1.4f * u))
                drawRect(Color(0xFF1A1918), Offset(px + 6.4f * u, py + 7.2f * u + bob), Size(1.1f * u, 1.1f * u))
            }
        }
        TileType.DOOR_OPEN -> {
            drawRect(Color(0x4A000000), Offset(px, py + s - 1f), Size(s + 1f, 3.2f * u))
            drawRect(outline, Offset(px, py), Size(s + 1f, s + 1f))
            drawRect(Color(0xFF7D756A), Offset(px + 0.5f * u, py + 0.5f * u), Size(s - u, s - u))
            // Metal awning overhang
            drawRect(Color(0xFF3E4244), Offset(px + 0.5f * u, py + 1.5f * u), Size(s - u, 3 * u))
            drawRect(Color(0xFF5A6064), Offset(px + 0.5f * u, py + 1.5f * u), Size(s - u, 1.2f * u))
            // Open dark doorway with warm interior flicker + pulsing green entry dot
            drawRect(Color(0xFF1E1A16), Offset(px + 3 * u, py + 4.5f * u), Size(10 * u, 11.5f * u))
            drawRect(Color(0x48D9A04C), Offset(px + 4 * u, py + 6 * u), Size(8 * u, 10 * u))
            drawRect(Color(0xFF4F3E30), Offset(px + 2.6f * u, py + 4.5f * u), Size(1.2f * u, 11.5f * u))
            drawRect(Color(0xFF4F3E30), Offset(px + 12.2f * u, py + 4.5f * u), Size(1.2f * u, 11.5f * u))
            val gAlpha = 0.55f + abs(sin(pulse * Math.PI)).toFloat() * 0.45f
            drawCircle(Color(0xFF9EE83B).copy(alpha = gAlpha), 1.8f * u, Offset(px + 8 * u, py + 10 * u))
        }
        TileType.DOOR_LOCKED -> {
            val locked = lockByPos[gx to gy]?.unlocked != true
            drawRect(Color(0x4A000000), Offset(px, py + s - 1f), Size(s + 1f, 3.2f * u))
            drawRect(outline, Offset(px, py), Size(s + 1f, s + 1f))
            drawRect(Color(0xFF756D62), Offset(px + 0.5f * u, py + 0.5f * u), Size(s - u, s - u))
            drawRect(Color(0xFF443225), Offset(px + 3 * u, py + 3.5f * u), Size(10 * u, 12.5f * u))
            drawRect(outline, Offset(px + 3 * u, py + 3.5f * u), Size(10 * u, 12.5f * u), style = Stroke(u * 0.8f))
            drawCircle(if (locked) Color(0xFFD94A4A) else Color(0xFF9EE83B), 1.9f * u, Offset(px + 8 * u, py + 10 * u))
        }
        TileType.BUS_LEFT -> drawAbandonedBusHalf(px, py, s, u, isLeft = true)
        TileType.BUS_RIGHT -> drawAbandonedBusHalf(px, py, s, u, isLeft = false)
        TileType.GAS_PUMP -> {
            // Weathered gas station pump island with hanging hose
            drawOval(Color(0x55000000), Offset(px + 2 * u, py + 11.5f * u), Size(12 * u, 3.8f * u))
            drawRect(Color(0xFF4D4A44), Offset(px + 2 * u, py + 11 * u), Size(12 * u, 2.5f * u))
            drawRect(outline, Offset(px + 4.4f * u, py + 2.2f * u), Size(7.2f * u, 10.2f * u))
            drawRect(Color(0xFF7A4038), Offset(px + 5 * u, py + 2.8f * u), Size(6 * u, 9 * u))
            drawRect(Color(0xFFB5ACA0), Offset(px + 5.6f * u, py + 3.8f * u), Size(4.8f * u, 3.2f * u))
            drawRect(Color(0xFF282623), Offset(px + 6.2f * u, py + 4.4f * u), Size(3.6f * u, 1.8f * u))
            // Hose arc on right side
            drawLine(Color(0xFF1F1D1B), Offset(px + 11 * u, py + 6 * u), Offset(px + 12.4f * u, py + 10.4f * u), strokeWidth = 1.1f * u)
        }
        TileType.STALL -> {
            // Small roadside supply stall with corrugated awning & crates
            drawRect(Color(0x55000000), Offset(px + 1 * u, py + 12.5f * u), Size(14 * u, 3 * u))
            drawRect(outline, Offset(px + 1.5f * u, py + 3.5f * u), Size(13 * u, 10.5f * u))
            drawRect(Color(0xFF5A4E42), Offset(px + 2.2f * u, py + 7.5f * u), Size(11.6f * u, 5.8f * u))
            // Striped faded tarp roof
            drawRect(Color(0xFF6B5349), Offset(px + u, py + 2.2f * u), Size(14 * u, 4.4f * u))
            drawRect(Color(0xFF9C9182), Offset(px + 4.5f * u, py + 2.2f * u), Size(2.4f * u, 4.4f * u))
            drawRect(Color(0xFF9C9182), Offset(px + 9.5f * u, py + 2.2f * u), Size(2.4f * u, 4.4f * u))
            drawRect(Color(0xFF332A22), Offset(px + 2 * u, py + 6.6f * u), Size(12 * u, 1.2f * u))
        }
        TileType.POWER_POLE -> {
            // Tall wooden utility pole with crossarm & insulators (wires drawn in pass 4)
            drawOval(Color(0x50000000), Offset(px + 5 * u, py + 12.5f * u), Size(8 * u, 2.5f * u))
            drawRect(outline, Offset(px + 6.8f * u, py + 0.5f * u), Size(2.6f * u, 13.8f * u))
            drawRect(Color(0xFF6E5843), Offset(px + 7.2f * u, py + 0.8f * u), Size(1.8f * u, 13.2f * u))
            // Crossarm
            drawRect(outline, Offset(px + 2.4f * u, py + 2.4f * u), Size(11.2f * u, 1.8f * u))
            drawRect(Color(0xFF5C4A3A), Offset(px + 2.8f * u, py + 2.7f * u), Size(10.4f * u, 1.2f * u))
            // Ceramic insulators
            drawRect(Color(0xFFB6B8B0), Offset(px + 3.4f * u, py + 1.8f * u), Size(1.1f * u, 1.0f * u))
            drawRect(Color(0xFFB6B8B0), Offset(px + 11.5f * u, py + 1.8f * u), Size(1.1f * u, 1.0f * u))
        }
        TileType.STUMP -> {
            drawOval(Color(0x44000000), Offset(px + 4 * u, py + 9.5f * u), Size(8 * u, 3.5f * u))
            drawRect(outline, Offset(px + 5 * u, py + 6.5f * u), Size(6 * u, 5 * u))
            drawRect(Color(0xFF524030), Offset(px + 5.5f * u, py + 7 * u), Size(5 * u, 4 * u))
            drawRect(Color(0xFF8C7358), Offset(px + 5.5f * u, py + 6.5f * u), Size(5 * u, 2.2f * u))
            drawRect(Color(0xFF6B533E), Offset(px + 7 * u, py + 7.2f * u), Size(2 * u, 1 * u))
        }
        TileType.TREE -> {
            // Gnarled olive-grey pixel tree faithful to MiniDayZ screenshot!
            drawOval(Color(0x52000000), Offset(px + 2.5f * u, py + 11.2f * u), Size(11 * u, 4 * u))
            // Trunk
            drawRect(outline, Offset(px + 6.4f * u, py + 7 * u), Size(3.2f * u, 6.6f * u))
            drawRect(Color(0xFF4D4033), Offset(px + 6.9f * u, py + 7.2f * u), Size(2.2f * u, 6 * u))
            if (region == RegionId.CARRETERA || region == RegionId.ZONA_ROJA) {
                // Dead twisted branches
                drawLine(Color(0xFF3E352B), Offset(px + 8 * u, py + 8 * u), Offset(px + 3 * u, py + 3 * u), strokeWidth = 1.6f * u)
                drawLine(Color(0xFF3E352B), Offset(px + 8 * u, py + 7 * u), Offset(px + 13 * u, py + 2.5f * u), strokeWidth = 1.5f * u)
            } else {
                // Multi-cluster olive/ash foliage
                drawCircle(outline, 5.2f * u, Offset(px + 8 * u, py + 5.6f * u))
                drawCircle(Color(0xFF4A4E3B), 4.6f * u, Offset(px + 8 * u, py + 5.6f * u))
                drawCircle(Color(0xFF5F6349), 3.4f * u, Offset(px + 6.6f * u, py + 4.4f * u))
                drawCircle(Color(0xFF707253), 2.2f * u, Offset(px + 9.4f * u, py + 4.2f * u))
            }
        }
        TileType.ROCK -> {
            // Angular grey boulder with olive moss patches matching screenshot!
            drawOval(Color(0x4E000000), Offset(px + 2 * u, py + 10.2f * u), Size(12 * u, 4 * u))
            drawRoundRect(outline, Offset(px + 2.2f * u, py + 5 * u), Size(11.6f * u, 7.6f * u), CornerRadius(3 * u))
            drawRoundRect(Color(0xFF6B6861), Offset(px + 2.8f * u, py + 5.6f * u), Size(10.4f * u, 6.4f * u), CornerRadius(2.5f * u))
            drawRoundRect(Color(0xFF8C877C), Offset(px + 3.6f * u, py + 6.2f * u), Size(6.2f * u, 3.2f * u), CornerRadius(1.5f * u))
            // Moss flecks
            drawRect(Color(0xFF5D6644), Offset(px + 4 * u, py + 5.8f * u), Size(3.6f * u, 1.5f * u))
            drawRect(Color(0xFF5D6644), Offset(px + 9.4f * u, py + 8.6f * u), Size(2.4f * u, 1.4f * u))
        }
        TileType.MOUNTAIN -> {
            val peak = Path().apply {
                moveTo(px - 0.5f, py + s + 1f)
                lineTo(px + s * 0.5f, py + u)
                lineTo(px + s + 0.5f, py + s + 1f)
                close()
            }
            drawPath(peak, Color(0xFF43403B))
            val cap = Path().apply {
                moveTo(px + s * 0.3f, py + s * 0.44f)
                lineTo(px + s * 0.5f, py + u)
                lineTo(px + s * 0.7f, py + s * 0.44f)
                close()
            }
            drawPath(cap, Color(0xFF706B62))
        }
        TileType.LEDGE_ROPE -> {
            val used = "ledge_23_33" in state.ropeUsedLedges
            drawRect(Color(0xFF4F483E), Offset(px, py), Size(s + 1f, s + 1f))
            drawLine(if (used) Color(0xFFD6B472) else Color(0xFF8E724A), Offset(px + 8 * u, py), Offset(px + 8 * u, py + s), strokeWidth = if (used) 2 * u else u)
        }
        TileType.CAR_BODY -> {
            // Weathered blue/rust sedan or pickup matching screenshot!
            drawOval(Color(0x5E000000), Offset(px + 0.5f * u, py + 11.4f * u), Size(15.5f * u, 3.6f * u))
            val carPaint = if ((gx + gy) % 2 == 0) Color(0xFF4E6B85) else Color(0xFF7A4B38)
            val carDark = carPaint.copy(red = carPaint.red * 0.72f, green = carPaint.green * 0.72f, blue = carPaint.blue * 0.72f)
            // Tires
            drawCircle(Color(0xFF1A1816), 2.1f * u, Offset(px + 4 * u, py + 12.2f * u))
            drawCircle(Color(0xFF1A1816), 2.1f * u, Offset(px + 12.2f * u, py + 12.2f * u))
            // Outlined body
            drawRoundRect(outline, Offset(px + 0.4f * u, py + 5.6f * u), Size(15.6f * u, 6.4f * u), CornerRadius(2 * u))
            drawRoundRect(carPaint, Offset(px + 0.9f * u, py + 6.1f * u), Size(14.6f * u, 5.4f * u), CornerRadius(1.5f * u))
            drawRoundRect(carDark, Offset(px + 0.9f * u, py + 9.2f * u), Size(14.6f * u, 2.2f * u), CornerRadius(1f * u))
            // Cabin roof + cracked glass
            drawRoundRect(outline, Offset(px + 3 * u, py + 2.6f * u), Size(10.8f * u, 4.2f * u), CornerRadius(2 * u))
            drawRoundRect(carPaint, Offset(px + 3.5f * u, py + 3.1f * u), Size(9.8f * u, 3.2f * u), CornerRadius(1.5f * u))
            drawRect(Color(0xFF282E33), Offset(px + 4.4f * u, py + 3.7f * u), Size(8 * u, 2.2f * u))
            // Rust patch on hood + headlight
            drawRect(Color(0xFF6B422E).copy(alpha = 0.7f), Offset(px + 1.4f * u, py + 6.4f * u), Size(2.4f * u, 2.0f * u))
            drawRect(Color(0xFFCBB987), Offset(px + 0.8f * u, py + 7.4f * u), Size(1.3f * u, 1.8f * u))
        }
        TileType.CAR_TRUNK -> {
            val lock = lockByPos[gx to gy]
            val carPaint = if ((gx + gy) % 2 == 1) Color(0xFF4E6B85) else Color(0xFF7A4B38)
            drawCircle(Color(0xFF1A1816), 2.1f * u, Offset(px + 7.5f * u, py + 12.2f * u))
            drawRoundRect(outline, Offset(px, py + 5.6f * u), Size(13 * u, 6.4f * u), CornerRadius(2 * u))
            drawRoundRect(carPaint, Offset(px, py + 6.1f * u), Size(12.2f * u, 5.4f * u), CornerRadius(1.5f * u))
            if (lock != null && !lock.trunkLooted) {
                val glow = if (!lock.unlocked) Color(0xFFEBC95E) else Color(0xFF9EE83B)
                drawCircle(glow.copy(alpha = 0.25f + abs(sin(pulse * Math.PI)).toFloat() * 0.25f), 5 * u, Offset(px + 9 * u, py + 6.5f * u))
                drawRect(outline, Offset(px + 5.6f * u, py + 3.8f * u), Size(6 * u, 5.2f * u))
                drawRect(Color(0xFF8C6B42), Offset(px + 6.2f * u, py + 4.4f * u), Size(4.8f * u, 4 * u))
                drawRect(glow, Offset(px + 5.6f * u, py + 3.8f * u), Size(6 * u, 5.2f * u), style = Stroke(u * 0.7f))
            }
        }
        TileType.WATER_WELL -> {
            drawOval(Color(0x55000000), Offset(px + 2 * u, py + 9 * u), Size(12 * u, 5 * u))
            drawCircle(outline, 6.2f * u, Offset(px + 8 * u, py + 9 * u))
            drawCircle(Color(0xFF706D66), 5.6f * u, Offset(px + 8 * u, py + 9 * u))
            drawCircle(Color(0xFF335C75), 3.6f * u, Offset(px + 8 * u, py + 9 * u))
            drawRect(Color(0xFF5A402A), Offset(px + 2.2f * u, py + u), Size(1.6f * u, 8 * u))
            drawRect(Color(0xFF5A402A), Offset(px + 12.2f * u, py + u), Size(1.6f * u, 8 * u))
            drawRect(Color(0xFF735036), Offset(px + u, py + 0.6f * u), Size(14 * u, 2.2f * u))
        }
        TileType.WATER_FAUCET -> {
            drawRect(outline, Offset(px + 6 * u, py + 4.5f * u), Size(4 * u, 9 * u))
            drawRect(Color(0xFF6B7378), Offset(px + 6.5f * u, py + 5 * u), Size(3 * u, 8 * u))
            drawRect(Color(0xFF525A5E), Offset(px + 4.5f * u, py + 4 * u), Size(7 * u, 2 * u))
            drawCircle(Color(0xFF5BA3CC), 1.6f * u, Offset(px + 8 * u, py + 13 * u))
        }
        TileType.BARREL_RAD -> {
            drawCircle(Color(0xFF9EE83B).copy(alpha = 0.16f + pulse * 0.2f), 8.2f * u, Offset(px + 8 * u, py + 8 * u))
            drawOval(Color(0x55000000), Offset(px + 3 * u, py + 11.4f * u), Size(10 * u, 3 * u))
            drawRoundRect(outline, Offset(px + 3.6f * u, py + 2.8f * u), Size(8.8f * u, 10.6f * u), CornerRadius(1.5f * u))
            drawRoundRect(Color(0xFFC49E2A), Offset(px + 4.2f * u, py + 3.4f * u), Size(7.6f * u, 9.4f * u), CornerRadius(1 * u))
            drawRect(Color(0xFF211E18), Offset(px + 4.2f * u, py + 6.8f * u), Size(7.6f * u, 2.2f * u))
            drawCircle(Color(0xFFC49E2A), 1.1f * u, Offset(px + 8 * u, py + 7.9f * u))
        }
        TileType.FENCE -> {
            drawLine(Color(0xFF4D443A), Offset(px, py + 5.5f * u), Offset(px + s, py + 5.5f * u), strokeWidth = 1.1f * u)
            drawLine(Color(0xFF4D443A), Offset(px, py + 10.5f * u), Offset(px + s, py + 10.5f * u), strokeWidth = 1.1f * u)
            drawRect(outline, Offset(px + 2 * u, py + 2 * u), Size(2.2f * u, 12 * u))
            drawRect(Color(0xFF6B5C4B), Offset(px + 2.4f * u, py + 2.4f * u), Size(1.4f * u, 11.2f * u))
            drawRect(outline, Offset(px + 11.8f * u, py + 2 * u), Size(2.2f * u, 12 * u))
            drawRect(Color(0xFF6B5C4B), Offset(px + 12.2f * u, py + 2.4f * u), Size(1.4f * u, 11.2f * u))
        }
        TileType.POT -> {
            drawOval(Color(0x44000000), Offset(px + 4 * u, py + 11.5f * u), Size(8 * u, 2.5f * u))
            drawRoundRect(outline, Offset(px + 4 * u, py + 7.5f * u), Size(8 * u, 5.6f * u), CornerRadius(1.2f * u))
            drawRoundRect(Color(0xFF8C543E), Offset(px + 4.5f * u, py + 8 * u), Size(7 * u, 4.6f * u), CornerRadius(1 * u))
            drawCircle(Color(0xFF4B663D), 3.4f * u, Offset(px + 8 * u, py + 5.8f * u))
            drawCircle(Color(0xFF688251), 2 * u, Offset(px + 7.2f * u, py + 5 * u))
        }
        TileType.CAMP_TENT -> {
            drawOval(Color(0x44000000), Offset(px + 1.5f * u, py + 11.8f * u), Size(13 * u, 3 * u))
            val tent = Path().apply {
                moveTo(px + 1.5f * u, py + 13 * u)
                lineTo(px + 8 * u, py + 2.5f * u)
                lineTo(px + 14.5f * u, py + 13 * u)
                close()
            }
            drawPath(tent, Color(0xFF4F5C44))
            drawPath(tent, outline, style = Stroke(u * 0.9f))
            drawLine(Color(0xFFB58A38), Offset(px + 8 * u, py + 2.5f * u), Offset(px + 8 * u, py + 13 * u), strokeWidth = 1.4f * u)
        }
        TileType.RADIO_TOWER -> {
            drawLine(Color(0xFF8A9194), Offset(px + 3.5f * u, py + 14.5f * u), Offset(px + 8 * u, py + 1.5f * u), strokeWidth = 1.2f * u)
            drawLine(Color(0xFF8A9194), Offset(px + 12.5f * u, py + 14.5f * u), Offset(px + 8 * u, py + 1.5f * u), strokeWidth = 1.2f * u)
            drawLine(Color(0xFF8A9194), Offset(px + 5.5f * u, py + 9 * u), Offset(px + 10.5f * u, py + 9 * u), strokeWidth = 1.0f * u)
            drawCircle(Color(0xFFD94848).copy(alpha = 0.4f + pulse * 0.6f), 2.1f * u, Offset(px + 8 * u, py + 1.5f * u))
        }
        else -> Unit
    }

    // Sparkle glint on hidden keys inside rocks, tall grass, and flowerpots
    if (keyByPos.containsKey(gx to gy)) {
        val alpha = 0.45f + abs(sin(pulse * Math.PI)).toFloat() * 0.55f
        drawCircle(Color(0xFFFFDE63).copy(alpha = alpha), 2.1f * u, Offset(px + 11.4f * u, py + 4 * u))
        drawCircle(Color.White.copy(alpha = alpha), 0.9f * u, Offset(px + 11.4f * u, py + 4 * u))
    }
}

/** Multi-tile abandoned red & cream city bus modeled directly after the reference screenshot! */
private fun DrawScope.drawAbandonedBusHalf(
    px: Float,
    py: Float,
    s: Float,
    u: Float,
    isLeft: Boolean,
) {
    val outline = Color(0xFF1F1D1A)
    val cream = Color(0xFF9C968B)
    val creamShade = Color(0xFF7D786F)
    val busRed = Color(0xFF752F29)
    val rust = Color(0xFF593827)

    // Ground shadow
    drawRect(Color(0x5A000000), Offset(px, py + 11.5f * u), Size(s + 1f, 3.6f * u))

    // Tire
    val tireX = if (isLeft) px + 6 * u else px + 10 * u
    drawCircle(Color(0xFF181614), 2.5f * u, Offset(tireX, py + 12.2f * u))
    drawCircle(Color(0xFF47433E), 1.0f * u, Offset(tireX, py + 12.2f * u))

    // Main outer bus hull (seamless across center seam between BUS_LEFT and BUS_RIGHT)
    val leftPad = if (isLeft) 0.5f * u else 0f
    val width = if (isLeft) s - 0.5f * u + 1f else s - 0.5f * u + 1f
    drawRect(outline, Offset(px + leftPad, py + 1.5f * u), Size(width, 10.6f * u))
    // Upper cream body
    drawRect(cream, Offset(px + leftPad + (if (isLeft) 0.6f * u else 0f), py + 2.1f * u), Size(width - 0.6f * u, 5.4f * u))
    // Slight weathered roof band
    drawRect(creamShade, Offset(px + leftPad + (if (isLeft) 0.6f * u else 0f), py + 2.1f * u), Size(width - 0.6f * u, 1.3f * u))
    // Red lower skirt band
    drawRect(busRed, Offset(px + leftPad + (if (isLeft) 0.6f * u else 0f), py + 7.5f * u), Size(width - 0.6f * u, 3.8f * u))
    // Rust patches
    drawRect(rust.copy(alpha = 0.65f), Offset(px + (if (isLeft) 2 else 9) * u, py + 6.5f * u), Size(3.6f * u, 2.2f * u))

    // Row of dusty broken windows
    val winStart = if (isLeft) 2.2f else 0.8f
    for (w in 0..2) {
        val wx = px + (winStart + w * 4.4f) * u
        if (wx + 3.4f * u <= px + s + 1f) {
            drawRect(outline, Offset(wx, py + 3.8f * u), Size(3.4f * u, 3.2f * u))
            drawRect(Color(0xFF282E30), Offset(wx + 0.4f * u, py + 4.2f * u), Size(2.6f * u, 2.4f * u))
            if ((w == 1 && isLeft) || (w == 0 && !isLeft)) {
                drawLine(Color(0xFF666B6B), Offset(wx + 0.6f * u, py + 4.4f * u), Offset(wx + 2.4f * u, py + 6.2f * u), strokeWidth = 0.5f * u)
            }
        }
    }

    // Bumper + headlight on left end
    if (isLeft) {
        drawRect(Color(0xFFCBB987), Offset(px + 0.8f * u, py + 8.6f * u), Size(1.3f * u, 1.6f * u))
        drawRect(Color(0xFF33302D), Offset(px, py + 10.6f * u), Size(2.2f * u, 1.4f * u))
    } else {
        drawRect(Color(0xFF993028), Offset(px + 13.8f * u, py + 8.6f * u), Size(1.3f * u, 1.6f * u))
        drawRect(Color(0xFF33302D), Offset(px + 13.8f * u, py + 10.6f * u), Size(2.2f * u, 1.4f * u))
    }
}

/** Pass 4: Sagging dark power cables connecting visible utility poles along y=10. */
private fun DrawScope.drawOverheadPowerLines(
    originX: Float,
    originY: Float,
    s: Float,
    revealedCells: Set<Int>,
    minX: Int,
    maxX: Int,
    minY: Int,
    maxY: Int,
) {
    if (10 !in minY..maxY) return
    val poles = listOf(1, 7, 17, 24, 30, 37)
    val wireColor = Color(0x661C1916)
    for (i in 0 until poles.size - 1) {
        val x1 = poles[i]
        val x2 = poles[i + 1]
        if (x2 < minX - 1 || x1 > maxX + 1) continue
        if (WorldMapData.cellKey(x1, 10) !in revealedCells && WorldMapData.cellKey(x2, 10) !in revealedCells) continue
        val p1 = Offset(originX + (x1 + 0.5f) * s, originY + 10.18f * s)
        val p2 = Offset(originX + (x2 + 0.5f) * s, originY + 10.18f * s)
        val sag = Path().apply {
            moveTo(p1.x, p1.y)
            quadraticTo((p1.x + p2.x) / 2f, p1.y + s * 0.42f, p2.x, p2.y)
        }
        drawPath(sag, wireColor, style = Stroke(width = (s * 0.025f).coerceIn(1.5f, 3f)))
    }
}
