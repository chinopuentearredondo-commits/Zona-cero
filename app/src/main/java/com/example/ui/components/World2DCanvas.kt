package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.data.WorldMapData
import com.example.game.model.EquipSlot
import com.example.game.model.GameMode
import com.example.game.model.GameUiState
import com.example.game.model.MaxStatus
import com.example.game.model.RegionId
import com.example.game.model.TileType
import com.example.game.model.VehicleWreckType
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Stable, jitter-free 2D survival world canvas supporting both the dense 56x56 exterior overworld
 * and smoothly auto-zoomed embedded 2D cutaway house interiors (no 3D!).
 */
@Composable
fun World2DCanvas(
    state: GameUiState,
    worldGrid: Array<Array<TileType>>,
    onTapWorld: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Pre-bake the static terrain once so 56x56 scrolling & zooming never flickers or stutters
    val terrainBitmap = remember(worldGrid) { WorldTerrainCache.bakeStaticTerrain(worldGrid) }
    val context = LocalContext.current
    val vehicleBitmaps = remember(context) {
        val res = context.resources
        VehicleWreckType.entries.associateWith { type ->
            ImageBitmap.imageResource(res, type.drawableRes)
        }
    }
    val sortedWrecks = remember { WorldMapData.vehicleWrecks.sortedBy { it.anchorY + it.footprintH } }

    val infinite = rememberInfiniteTransition(label = "world_anim")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )

    val inInterior = state.mode == GameMode.PLAYING_INTERIOR
    val targetZoom = if (inInterior) 1.46f else state.worldZoom
    val animZoom by animateFloatAsState(
        targetValue = targetZoom,
        animationSpec = if (inInterior) spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow) else tween(200),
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
        // Snap tile size & camera origin to exact integers to kill hairline shimmer when moving
        val baseTile = minOf(size.width * 0.088f, size.height * 0.168f)
        val tileSizeInt = (baseTile * animZoom).roundToInt().coerceIn(38, 168)
        val tileSize = tileSizeInt.toFloat()

        val activeRoom = if (inInterior) state.interiorRooms[state.currentInteriorId] else null
        val camX = if (activeRoom != null) activeRoom.worldOriginX + activeRoom.worldFootprintW / 2f else state.playerX
        val camY = if (activeRoom != null) activeRoom.worldOriginY + activeRoom.worldFootprintH / 2f else state.playerY

        val originX = (size.width / 2f - camX * tileSize).roundToInt().toFloat()
        val originY = (size.height / 2f - camY * tileSize).roundToInt().toFloat()

        val minX = floor(-originX / tileSize).toInt().coerceAtLeast(0)
        val maxX = floor((size.width - originX) / tileSize).toInt().coerceAtMost(WorldMapData.MAP_W - 1)
        val minY = floor(-originY / tileSize).toInt().coerceAtLeast(0)
        val maxY = floor((size.height - originY) / tileSize).toInt().coerceAtMost(WorldMapData.MAP_H - 1)

        // Outer desaturated wasteland backdrop
        drawRect(Color(0xFF282623))

        // Pass 1: Draw entire visible slice of the pre-baked 2x-detail static terrain in ONE call!
        val srcW = (maxX - minX + 1) * WorldTerrainCache.TILE_PX
        val srcH = (maxY - minY + 1) * WorldTerrainCache.TILE_PX
        if (srcW > 0 && srcH > 0) {
            drawImage(
                image = terrainBitmap,
                srcOffset = IntOffset(minX * WorldTerrainCache.TILE_PX, minY * WorldTerrainCache.TILE_PX),
                srcSize = IntSize(srcW, srcH),
                dstOffset = IntOffset((originX + minX * tileSize).roundToInt(), (originY + minY * tileSize).roundToInt()),
                dstSize = IntSize((maxX - minX + 1) * tileSizeInt, (maxY - minY + 1) * tileSizeInt),
                filterQuality = FilterQuality.None,
            )
        }

        // Pass 1.5: Fog-of-war mask + animated water shimmer
        for (y in minY..maxY) {
            val py = originY + y * tileSize
            for (x in minX..maxX) {
                val px = originX + x * tileSize
                val key = WorldMapData.cellKey(x, y)
                if (key !in state.revealedCells) {
                    drawFogCell(x, y, px, py, tileSize)
                    continue
                }
                val t = worldGrid[y][x]
                if (t == TileType.WATER_RIVER || t == TileType.WATER_LAKE) {
                    val u = tileSize / 16f
                    val shimmer = sin((pulse * 6.28f) + x + y).toFloat() * 1.4f * u
                    drawRect(Color(0xFF537E99).copy(alpha = 0.65f), Offset(px + 2 * u + shimmer, py + 4 * u), Size(8 * u, 1.3f * u))
                    drawRect(Color(0xFF83AEC4).copy(alpha = 0.45f), Offset(px + 5 * u - shimmer, py + 10 * u), Size(6 * u, 1.1f * u))
                }
            }
        }

        val keyByPos = state.hiddenKeys.filter { !it.found }.associateBy { it.worldX to it.worldY }
        val lockByPos = state.lockables.values.associateBy { it.worldX to it.worldY }

        // Pass 2: Buildings, streetlamps, trees, berry tufts, keys
        for (y in minY..maxY) {
            for (x in minX..maxX) {
                if (WorldMapData.cellKey(x, y) !in state.revealedCells) continue
                val tile = worldGrid[y][x]
                if (tile == TileType.GRASS || tile == TileType.ASPHALT || tile == TileType.DIRT_PATH ||
                    tile == TileType.TALL_GRASS || tile == TileType.MUD || tile == TileType.CROP ||
                    tile == TileType.WATER_RIVER || tile == TileType.WATER_LAKE || tile == TileType.WATER_PUDDLE ||
                    tile == TileType.MOUNTAIN || tile == TileType.CAR_BODY || tile == TileType.CAR_TRUNK
                ) continue
                val px = originX + x * tileSize
                val py = originY + y * tileSize
                val region = WorldMapData.regionAt(x, y)
                drawWorldStructureOrProp(worldGrid, tile, region, x, y, px, py, tileSize, pulse, state, keyByPos, lockByPos)
            }
        }

        // Pass 2.5: Unified crisp pixel-art abandoned/destroyed vehicles (all 8 lootable wrecks!)
        for (wreck in sortedWrecks) {
            if (wreck.anchorX + wreck.footprintW < minX - 1 || wreck.anchorX > maxX + 1) continue
            if (wreck.anchorY + wreck.footprintH < minY - 1 || wreck.anchorY > maxY + 1) continue
            var revealed = false
            for (wy in wreck.anchorY until (wreck.anchorY + wreck.footprintH)) {
                for (wx in wreck.anchorX until (wreck.anchorX + wreck.footprintW)) {
                    if (WorldMapData.cellKey(wx, wy) in state.revealedCells) {
                        revealed = true
                        break
                    }
                }
                if (revealed) break
            }
            if (!revealed) continue
            val bmp = vehicleBitmaps[wreck.type] ?: continue
            drawVehicleWreckSprite(
                wreck = wreck,
                bitmap = bmp,
                originX = originX,
                originY = originY,
                tileSize = tileSize,
                pulse = pulse,
                lock = state.lockables[wreck.lockableId],
            )
        }

        // Overhead sagging power lines along y=13
        drawWorldOverheadPowerLines(originX, originY, tileSize, state.revealedCells, minX, maxX, minY, maxY)

        if (!inInterior) {
            // Pass 3: Depth-sorted characters outdoors (hero & Max)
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

            // Story objective beacon (Radio station or Max's house)
            val beaconPos = when {
                !state.radioVisited -> 8.5f to 8.5f
                state.maxStatus != MaxStatus.FOLLOWING -> WorldMapData.MAX_HOUSE_DOOR_X to WorldMapData.MAX_HOUSE_DOOR_Y
                else -> null
            }
            if (beaconPos != null) {
                val bx = originX + beaconPos.first * tileSize
                val by = originY + beaconPos.second * tileSize
                val rad = tileSize * (0.38f + pulse * 0.65f)
                val color = if (!state.radioVisited) Color(0xFF9EE83B) else Color(0xFFEBA538)
                drawCircle(color.copy(alpha = (1f - pulse) * 0.7f), rad, Offset(bx, by), style = Stroke(3f))
                drawCircle(color.copy(alpha = 0.22f), tileSize * 0.2f, Offset(bx, by))
            }

            // Upgraded Max Key-Finder directional arrow around the player!
            state.maxFoundKeyPos?.let { (kx, ky) ->
                val dx = (kx + 0.5f) - state.playerX
                val dy = (ky + 0.5f) - state.playerY
                if (hypot(dx, dy) > 1.2f) {
                    val ang = atan2(dy, dx)
                    val orbitR = tileSize * (0.95f + abs(sin(pulse * Math.PI)).toFloat() * 0.16f)
                    val tip = Offset(heroScreenX + cos(ang) * (orbitR + 12f), heroScreenY + sin(ang) * (orbitR + 12f))
                    val lWing = Offset(heroScreenX + cos(ang + 0.22f) * orbitR, heroScreenY + sin(ang + 0.22f) * orbitR)
                    val rWing = Offset(heroScreenX + cos(ang - 0.22f) * orbitR, heroScreenY + sin(ang - 0.22f) * orbitR)
                    val arrow = Path().apply {
                        moveTo(tip.x, tip.y); lineTo(lWing.x, lWing.y); lineTo(rWing.x, rWing.y); close()
                    }
                    drawPath(arrow, Color(0xFF1A1713), style = Stroke(4f))
                    drawPath(arrow, Color(0xFFFFD447))
                }
            }

            // Highlight frame around active contextual target
            state.contextualAction?.let { act ->
                if (act.worldX > 0 || act.worldY > 0) {
                    val ax = originX + (act.worldX + 0.5f) * tileSize
                    val ay = originY + (act.worldY + 0.5f) * tileSize
                    val glow = Color(0xFFF3D16B)
                    drawCircle(glow.copy(alpha = 0.16f + abs(sin(pulse * Math.PI)).toFloat() * 0.2f), tileSize * 0.56f, Offset(ax, ay))
                    drawRoundRect(
                        glow.copy(alpha = 0.88f),
                        Offset(ax - tileSize * 0.44f, ay - tileSize * 0.44f),
                        Size(tileSize * 0.88f, tileSize * 0.88f),
                        CornerRadius(4f),
                        style = Stroke(2.4f),
                    )
                }
            }
        } else if (activeRoom != null) {
            // Soft outer darken so the zoomed-in exterior remains clearly visible behind the cutaway walls!
            drawRect(Color(0x5A0E100E))
            drawCutaway2DInterior(state, activeRoom, pulse, eqVisual)
        }

        // Restrained zone atmosphere tint
        val zoneTint = when (state.currentRegion) {
            RegionId.PUEBLO -> Color(0x05000000)
            RegionId.CARRETERA, RegionId.GRANJAS -> Color(0x0FB08A42)
            RegionId.BOSQUE -> Color(0x11384534)
            RegionId.ZONA_ROJA -> Color(0x2699322B)
        }
        drawRect(zoneTint)

        // Subtle drifting dust motes outdoors
        if (!inInterior) {
            for (i in 0 until 18) {
                val mx = ((i * 137 + pulse * size.width * 0.42f) % size.width)
                val my = ((i * 97 + sin(pulse * 6.28f + i).toFloat() * 12f + i * 31) % size.height)
                drawRect(Color(0xFFCFC8B8).copy(alpha = 0.22f), Offset(mx, my), Size(2.4f, 2.4f))
            }
            if (state.isRaining) {
                for (i in 0 until 54) {
                    val fx = ((i * 97 + pulse * size.width * 1.55f) % (size.width + 60f)) - 30f
                    val fy = ((i * 151 + pulse * size.height * 2.1f) % (size.height + 60f)) - 30f
                    drawLine(Color(0x6BAECAE0), Offset(fx, fy), Offset(fx - 12f, fy + 26f), strokeWidth = 1.8f)
                }
            }
        }

        // Gritty framing vignette
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color(0x58181613)),
                center = Offset(size.width / 2f, size.height / 2f),
                radius = maxOf(size.width, size.height) * 0.78f,
            )
        )
    }
}

private fun DrawScope.drawFogCell(x: Int, y: Int, px: Float, py: Float, s: Float) {
    val h = WorldTerrainCache.hash(x, y)
    drawRect(Color(0xFF282623), Offset(px, py), Size(s + 1f, s + 1f))
    if (h % 3 == 0) {
        drawRect(Color(0xFF33302B), Offset(px + s * 0.1f, py + s * 0.2f), Size(s * 0.3f, s * 0.15f))
    }
    if (h % 5 == 0) {
        drawRect(Color(0xFF211F1C), Offset(px + s * 0.55f, py + s * 0.6f), Size(s * 0.32f, s * 0.18f))
    }
}
