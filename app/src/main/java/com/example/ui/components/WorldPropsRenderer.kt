package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.data.WorldMapData
import com.example.game.model.GameUiState
import com.example.game.model.HiddenKeySpot
import com.example.game.model.HouseStyle
import com.example.game.model.LockedDoorOrTrunk
import com.example.game.model.RegionId
import com.example.game.model.TileType
import com.example.game.model.VehicleWreck
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private fun isBuildingTile(t: TileType): Boolean =
    t == TileType.WALL || t == TileType.ROOF || t == TileType.DOOR_OPEN || t == TileType.DOOR_LOCKED

private fun neighborTile(grid: Array<Array<TileType>>, x: Int, y: Int): TileType? =
    if (x in 0 until WorldMapData.MAP_W && y in 0 until WorldMapData.MAP_H) grid[y][x] else null

/**
 * 2x higher-detail structures, vehicles (crimson pickup truck, rusted sedans, buses),
 * twin-head streetlamps, clustered olive/pine trees, berry tufts, trash debris & key glints.
 */
fun DrawScope.drawWorldStructureOrProp(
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
    val h = WorldTerrainCache.hash(gx, gy)
    val outline = Color(0xFF1E1B18)

    when (tile) {
        TileType.WALL -> drawBuildingWall(grid, region, gx, gy, px, py, s, u, h, outline)
        TileType.ROOF -> drawBuildingRoof(region, gx, gy, px, py, s, u, h, pulse, outline)
        TileType.DOOR_OPEN -> drawOpenDoor(px, py, s, u, pulse, outline)
        TileType.DOOR_LOCKED -> drawLockedDoor(px, py, s, u, lockByPos[gx to gy]?.unlocked != true, outline)
        TileType.BUS_LEFT -> drawDetailedBusHalf(px, py, s, u, isLeft = true)
        TileType.BUS_RIGHT -> drawDetailedBusHalf(px, py, s, u, isLeft = false)
        // CAR_BODY & CAR_TRUNK are rendered as unified pixel-art sprites in World2DCanvas Pass 2.5
        TileType.CAR_BODY, TileType.CAR_TRUNK -> Unit
        TileType.STREET_LIGHT -> drawTwinStreetLight(px, py, s, u, pulse, outline)
        TileType.POWER_POLE -> drawPowerPole(px, py, u, outline)
        TileType.BERRY_BUSH -> drawBerryBush(px, py, u, h)
        TileType.TRASH_DEBRIS -> drawTrashDebris(px, py, u, h)
        TileType.GAS_PUMP -> drawGasPump(px, py, u, outline)
        TileType.STALL -> drawSupplyStall(px, py, u, outline)
        TileType.STUMP -> drawCutStump(px, py, u, outline)
        TileType.TREE -> drawDetailedTreeCluster(region, px, py, u, h, outline)
        TileType.ROCK -> drawMossyBoulder(px, py, u, outline)
        TileType.LEDGE_ROPE -> {
            val used = WorldMapData.ROPE_LEDGE_ID in state.ropeUsedLedges
            drawRect(Color(0xFF4B4339), Offset(px, py), Size(s + 1f, s + 1f))
            drawLine(if (used) Color(0xFFD6B472) else Color(0xFF8E724A), Offset(px + 8 * u, py), Offset(px + 8 * u, py + s), strokeWidth = if (used) 2.2f * u else 1.2f * u)
        }
        TileType.WATER_WELL -> drawWaterWell(px, py, u, outline)
        TileType.WATER_FAUCET -> {
            drawRect(outline, Offset(px + 5.8f * u, py + 4.5f * u), Size(4.4f * u, 9.2f * u))
            drawRect(Color(0xFF6B7378), Offset(px + 6.4f * u, py + 5 * u), Size(3.2f * u, 8.2f * u))
            drawRect(Color(0xFF4D5459), Offset(px + 4.2f * u, py + 3.8f * u), Size(7.6f * u, 2.2f * u))
            drawCircle(Color(0xFF5BA3CC), 1.7f * u, Offset(px + 8 * u, py + 13.2f * u))
        }
        TileType.BARREL_RAD -> {
            drawCircle(Color(0xFF9EE83B).copy(alpha = 0.16f + pulse * 0.2f), 8.6f * u, Offset(px + 8 * u, py + 8 * u))
            drawOval(Color(0x55000000), Offset(px + 2.8f * u, py + 11.4f * u), Size(10.4f * u, 3.2f * u))
            drawRoundRect(outline, Offset(px + 3.4f * u, py + 2.5f * u), Size(9.2f * u, 11f * u), CornerRadius(1.5f * u))
            drawRoundRect(Color(0xFFC49E2A), Offset(px + 4.1f * u, py + 3.2f * u), Size(7.8f * u, 9.6f * u), CornerRadius(1f * u))
            drawRect(Color(0xFF211E18), Offset(px + 4.1f * u, py + 6.8f * u), Size(7.8f * u, 2.2f * u))
            drawCircle(Color(0xFFC49E2A), 1.2f * u, Offset(px + 8 * u, py + 7.9f * u))
        }
        TileType.FENCE -> {
            drawLine(Color(0xFF4D443A), Offset(px, py + 5.5f * u), Offset(px + s, py + 5.5f * u), strokeWidth = 1.2f * u)
            drawLine(Color(0xFF4D443A), Offset(px, py + 10.5f * u), Offset(px + s, py + 10.5f * u), strokeWidth = 1.2f * u)
            drawRect(outline, Offset(px + 1.8f * u, py + 2 * u), Size(2.4f * u, 12 * u))
            drawRect(Color(0xFF6B5C4B), Offset(px + 2.3f * u, py + 2.4f * u), Size(1.4f * u, 11.2f * u))
            drawRect(outline, Offset(px + 11.8f * u, py + 2 * u), Size(2.4f * u, 12 * u))
            drawRect(Color(0xFF6B5C4B), Offset(px + 12.3f * u, py + 2.4f * u), Size(1.4f * u, 11.2f * u))
        }
        TileType.POT -> {
            drawOval(Color(0x48000000), Offset(px + 3.6f * u, py + 11.6f * u), Size(8.8f * u, 2.6f * u))
            drawRoundRect(outline, Offset(px + 3.8f * u, py + 7.2f * u), Size(8.4f * u, 5.8f * u), CornerRadius(1.2f * u))
            drawRoundRect(Color(0xFF8C543E), Offset(px + 4.4f * u, py + 7.8f * u), Size(7.2f * u, 4.6f * u), CornerRadius(1f * u))
            drawCircle(Color(0xFF48633B), 3.6f * u, Offset(px + 8 * u, py + 5.5f * u))
            drawCircle(Color(0xFF698552), 2.1f * u, Offset(px + 7.1f * u, py + 4.8f * u))
        }
        TileType.CAMP_TENT -> {
            drawOval(Color(0x48000000), Offset(px + 1.2f * u, py + 12 * u), Size(13.6f * u, 3.2f * u))
            val tent = Path().apply {
                moveTo(px + 1.2f * u, py + 13.4f * u)
                lineTo(px + 8 * u, py + 2.2f * u)
                lineTo(px + 14.8f * u, py + 13.4f * u)
                close()
            }
            drawPath(tent, Color(0xFF4F5C44))
            drawPath(tent, outline, style = Stroke(u * 0.9f))
            drawLine(Color(0xFFB58A38), Offset(px + 8 * u, py + 2.2f * u), Offset(px + 8 * u, py + 13.4f * u), strokeWidth = 1.5f * u)
        }
        TileType.RADIO_TOWER -> {
            drawLine(Color(0xFF8A9194), Offset(px + 3 * u, py + 14.8f * u), Offset(px + 8 * u, py + 1.2f * u), strokeWidth = 1.3f * u)
            drawLine(Color(0xFF8A9194), Offset(px + 13 * u, py + 14.8f * u), Offset(px + 8 * u, py + 1.2f * u), strokeWidth = 1.3f * u)
            drawLine(Color(0xFF8A9194), Offset(px + 5.2f * u, py + 9 * u), Offset(px + 10.8f * u, py + 9 * u), strokeWidth = 1.1f * u)
            drawCircle(Color(0xFFD94848).copy(alpha = 0.45f + pulse * 0.55f), 2.3f * u, Offset(px + 8 * u, py + 1.2f * u))
        }
        else -> Unit
    }

    // Bright glint on hidden key spots + extra pulsing amber ring if Max sniffed this exact key!
    val keyHere = keyByPos[gx to gy]
    if (keyHere != null) {
        val isMaxTarget = state.maxFoundKeyPos == (gx to gy)
        val alpha = 0.45f + abs(sin(pulse * Math.PI)).toFloat() * 0.55f
        if (isMaxTarget) {
            drawCircle(
                Color(0xFFFFCA45).copy(alpha = (1f - pulse) * 0.78f),
                radius = (4.5f + pulse * 7f) * u,
                center = Offset(px + 8 * u, py + 8 * u),
                style = Stroke(width = 2.4f),
            )
            drawCircle(Color(0xFFFFD86B).copy(alpha = 0.25f), 5.5f * u, Offset(px + 8 * u, py + 8 * u))
        }
        drawCircle(Color(0xFFFFDE63).copy(alpha = alpha), 2.4f * u, Offset(px + 11.4f * u, py + 4 * u))
        drawCircle(Color.White.copy(alpha = alpha), 1.0f * u, Offset(px + 11.4f * u, py + 4 * u))
    }
}

private fun DrawScope.drawBuildingWall(
    grid: Array<Array<TileType>>,
    region: RegionId,
    gx: Int, gy: Int, px: Float, py: Float, s: Float, u: Float, h: Int, outline: Color,
) {
    val style = WorldMapData.buildingRoomAt(gx, gy)?.style
    val southIsOpen = neighborTile(grid, gx, gy + 1)?.let { !isBuildingTile(it) } == true
    if (southIsOpen) {
        drawRect(Color(0x56000000), Offset(px, py + s - 1f), Size(s + 1f, 3.8f * u))
        val facade = when (style) {
            HouseStyle.RESIDENCIAL -> Color(0xFF837868)
            HouseStyle.RADIO_OFICINA -> Color(0xFF6B706D)
            HouseStyle.TIENDA_GASOLINERA -> Color(0xFF857D70)
            HouseStyle.CLINICA_GRANJA -> Color(0xFF8E887B)
            HouseStyle.ALMACEN_BUNKER -> Color(0xFF555952)
            HouseStyle.COMISARIA -> Color(0xFF6C7680)
            HouseStyle.TALLER_MECANICO -> Color(0xFF6A6158)
            HouseStyle.FARMACIA -> Color(0xFF848E82)
            HouseStyle.CABANA_BOSQUE -> Color(0xFF6B4F39)
            null -> when (region) {
                RegionId.ZONA_ROJA -> Color(0xFF5A534C)
                RegionId.CARRETERA -> Color(0xFF6B655D)
                else -> Color(0xFF7F766A)
            }
        }
        drawRect(outline, Offset(px, py), Size(s + 1f, s + 1f))
        drawRect(facade, Offset(px + 0.5f * u, py + 0.5f * u), Size(s - u, s - u))
        // Style-specific upper trim / awning / log siding
        when (style) {
            HouseStyle.TIENDA_GASOLINERA -> {
                // Red & cream striped shop awning
                drawRect(Color(0xFF8A352E), Offset(px, py + 0.5f * u), Size(s, 3.4f * u))
                drawRect(Color(0xFFD1C6AE), Offset(px + 3f * u, py + 0.5f * u), Size(2.8f * u, 3.4f * u))
                drawRect(Color(0xFFD1C6AE), Offset(px + 9f * u, py + 0.5f * u), Size(2.8f * u, 3.4f * u))
                drawRect(Color(0xFF211E1A), Offset(px, py + 3.8f * u), Size(s, 0.9f * u))
            }
            HouseStyle.FARMACIA -> {
                // Sage & white pharmacy awning
                drawRect(Color(0xFF3E6F56), Offset(px, py + 0.5f * u), Size(s, 3.4f * u))
                drawRect(Color(0xFFC8D4C9), Offset(px + 3f * u, py + 0.5f * u), Size(2.8f * u, 3.4f * u))
                drawRect(Color(0xFFC8D4C9), Offset(px + 9f * u, py + 0.5f * u), Size(2.8f * u, 3.4f * u))
                drawRect(Color(0xFF211E1A), Offset(px, py + 3.8f * u), Size(s, 0.9f * u))
            }
            HouseStyle.COMISARIA -> {
                // Blue-slate police precinct band
                drawRect(Color(0xFF2F4562), Offset(px + 0.5f * u, py + 0.6f * u), Size(s - u, 2.8f * u))
                drawRect(Color(0xFFD6B966), Offset(px + 0.5f * u, py + 3.2f * u), Size(s - u, 0.8f * u))
            }
            HouseStyle.CABANA_BOSQUE -> {
                // Horizontal timber log siding
                for (ly in 0..4) {
                    drawLine(Color(0xFF473324), Offset(px, py + (2.5f + ly * 3.0f) * u), Offset(px + s, py + (2.5f + ly * 3.0f) * u), strokeWidth = 1.0f * u)
                }
            }
            HouseStyle.ALMACEN_BUNKER -> {
                // Yellow-black hazard stripe plinth
                drawRect(Color(0xFFC29B2B), Offset(px + 0.5f * u, py + 11.4f * u), Size(s - u, 2.4f * u))
                for (si in 0..3) {
                    drawLine(Color(0xFF1F1D1A), Offset(px + (si * 4.2f) * u, py + 11.4f * u), Offset(px + (si * 4.2f + 2.2f) * u, py + 13.8f * u), strokeWidth = 1.4f * u)
                }
            }
            HouseStyle.TALLER_MECANICO -> {
                // Corrugated steel garage shutter hint on alternating tiles
                if (h % 2 == 0) {
                    drawRect(Color(0xFF42464A), Offset(px + 1.5f * u, py + 3.6f * u), Size(13f * u, 11.8f * u))
                    for (r in 0..5) {
                        drawLine(Color(0xFF2B2E31), Offset(px + 1.5f * u, py + (5f + r * 1.9f) * u), Offset(px + 14.5f * u, py + (5f + r * 1.9f) * u), strokeWidth = 0.85f * u)
                    }
                }
            }
            else -> {
                drawRect(Color(0x55181512), Offset(px, py), Size(s + 1f, 2.8f * u))
            }
        }
        // Lower brick/stone plinth
        if (style != HouseStyle.ALMACEN_BUNKER && style != HouseStyle.CABANA_BOSQUE) {
            drawRect(Color(0xFF4B443B), Offset(px + 0.5f * u, py + 11.4f * u), Size(s - u, 4.1f * u))
            drawRect(Color(0xFF36312A), Offset(px + 0.5f * u, py + 10.7f * u), Size(s - u, 0.8f * u))
        }
        // Window with mullions (skipped for shuttered garage bay tiles)
        if (!(style == HouseStyle.TALLER_MECANICO && h % 2 == 0)) {
            drawRect(Color(0xFF211E1A), Offset(px + 3.6f * u, py + 4.4f * u), Size(8.8f * u, 5.8f * u))
            drawRect(Color(0xFF3B454B), Offset(px + 4.4f * u, py + 5.1f * u), Size(7.2f * u, 4.4f * u))
            drawRect(Color(0xFF6E7D85).copy(alpha = 0.35f), Offset(px + 4.8f * u, py + 5.3f * u), Size(2.4f * u, 3.8f * u))
            drawRect(Color(0xFF6B5E50), Offset(px + 7.6f * u, py + 5.1f * u), Size(0.9f * u, 4.4f * u))
            drawRect(Color(0xFF6B5E50), Offset(px + 4.4f * u, py + 7.0f * u), Size(7.2f * u, 0.8f * u))
            if (h % 3 == 0 && style != HouseStyle.FARMACIA) {
                drawLine(Color(0xFF7D5D40), Offset(px + 3f * u, py + 5.4f * u), Offset(px + 13f * u, py + 8.8f * u), strokeWidth = 1.6f * u)
            }
            drawRect(Color(0xFF474038), Offset(px + 3f * u, py + 10.1f * u), Size(10f * u, 1.2f * u))
        }
        // Cross sign badges on clinic & pharmacy
        if (style == HouseStyle.CLINICA_GRANJA && h % 2 == 1) {
            drawRect(Color(0xFFD9D6CC), Offset(px + 12.1f * u, py + 5.4f * u), Size(3.2f * u, 3.2f * u))
            drawRect(Color(0xFFAA302B), Offset(px + 13.3f * u, py + 5.8f * u), Size(0.9f * u, 2.4f * u))
            drawRect(Color(0xFFAA302B), Offset(px + 12.5f * u, py + 6.5f * u), Size(2.4f * u, 0.9f * u))
        } else if (style == HouseStyle.FARMACIA && h % 2 == 1) {
            drawRect(Color(0xFFD9E3DA), Offset(px + 12.1f * u, py + 5.4f * u), Size(3.2f * u, 3.2f * u))
            drawRect(Color(0xFF2D8C56), Offset(px + 13.3f * u, py + 5.8f * u), Size(0.9f * u, 2.4f * u))
            drawRect(Color(0xFF2D8C56), Offset(px + 12.5f * u, py + 6.5f * u), Size(2.4f * u, 0.9f * u))
        } else if (style == HouseStyle.COMISARIA && h % 2 == 1) {
            drawCircle(Color(0xFFD8BA4E), 1.4f * u, Offset(px + 13.5f * u, py + 6.8f * u))
        }
    } else {
        drawBuildingRoof(region, gx, gy, px, py, s, u, h, 0f, outline)
        drawRect(outline, Offset(px, py), Size(s + 1f, s + 1f), style = Stroke(u * 0.6f))
        drawRect(Color(0x45FFFFFF), Offset(px, py + 1.0f * u), Size(s + 1f, 1.2f * u))
    }
}

private fun DrawScope.drawBuildingRoof(
    region: RegionId, gx: Int, gy: Int, px: Float, py: Float, s: Float, u: Float, h: Int, pulse: Float, outline: Color,
) {
    val style = WorldMapData.buildingRoomAt(gx, gy)?.style
    val roofMain = when (style) {
        HouseStyle.RESIDENCIAL -> Color(0xFF6B5747)
        HouseStyle.RADIO_OFICINA -> Color(0xFF4F5456)
        HouseStyle.TIENDA_GASOLINERA -> Color(0xFF6E534A)
        HouseStyle.CLINICA_GRANJA -> Color(0xFF754738)
        HouseStyle.ALMACEN_BUNKER -> Color(0xFF464D40)
        HouseStyle.COMISARIA -> Color(0xFF3E4B5C)
        HouseStyle.TALLER_MECANICO -> Color(0xFF5D534B)
        HouseStyle.FARMACIA -> Color(0xFF486153)
        HouseStyle.CABANA_BOSQUE -> Color(0xFF4B3A2C)
        null -> when (region) {
            RegionId.PUEBLO -> Color(0xFF635346)
            RegionId.GRANJAS -> Color(0xFF634338)
            RegionId.ZONA_ROJA -> Color(0xFF474C42)
            else -> Color(0xFF55534F)
        }
    }
    val dark = roofMain.copy(red = roofMain.red * 0.72f, green = roofMain.green * 0.72f, blue = roofMain.blue * 0.72f)
    val hi = roofMain.copy(red = (roofMain.red * 1.22f).coerceAtMost(1f), green = (roofMain.green * 1.22f).coerceAtMost(1f), blue = (roofMain.blue * 1.22f).coerceAtMost(1f))
    drawRect(roofMain, Offset(px, py), Size(s + 1f, s + 1f))

    when (style) {
        HouseStyle.RESIDENCIAL, HouseStyle.CABANA_BOSQUE -> {
            // Staggered wood/slate shingle courses + brick/stone chimney
            for (row in 0..3) {
                val ry = py + row * 4f * u
                drawRect(dark, Offset(px, ry + 3.1f * u), Size(s + 1f, 0.9f * u))
                val off = if (row % 2 == 0) 0f else 2f * u
                for (col in 0..3) {
                    drawRect(dark.copy(alpha = 0.65f), Offset(px + off + col * 4f * u, ry), Size(0.8f * u, 3.5f * u))
                }
            }
            if (h % 6 == 0) {
                val chimColor = if (style == HouseStyle.CABANA_BOSQUE) Color(0xFF5C5852) else Color(0xFF7A493A)
                drawRect(outline, Offset(px + 9.2f * u, py + 2.8f * u), Size(4.6f * u, 4.6f * u))
                drawRect(chimColor, Offset(px + 9.9f * u, py + 3.5f * u), Size(3.2f * u, 3.2f * u))
                drawRect(Color(0xFF1F1D1B), Offset(px + 10.6f * u, py + 4.2f * u), Size(1.8f * u, 1.8f * u))
            }
        }
        HouseStyle.CLINICA_GRANJA -> {
            // Curved terracotta clay tiles + faded red cross rooftop mark
            for (i in 0..7) {
                drawRect(dark, Offset(px + i * 2f * u, py), Size(0.8f * u, s + 1f))
                drawRect(hi.copy(alpha = 0.45f), Offset(px + (i * 2f + 0.8f) * u, py), Size(0.6f * u, s + 1f))
            }
            if (h % 5 == 0) {
                drawRect(Color(0xFFD9D4C8), Offset(px + 4f * u, py + 4f * u), Size(8f * u, 8f * u))
                drawRect(Color(0xFF9F2F2A), Offset(px + 6.9f * u, py + 4.8f * u), Size(2.2f * u, 6.4f * u))
                drawRect(Color(0xFF9F2F2A), Offset(px + 4.8f * u, py + 6.9f * u), Size(6.4f * u, 2.2f * u))
            }
        }
        HouseStyle.FARMACIA -> {
            // Flat sage roof with rooftop green medical cross
            for (i in 0..3) drawRect(dark.copy(alpha = 0.5f), Offset(px, py + i * 4f * u), Size(s + 1f, 0.8f * u))
            if (h % 4 == 1) {
                drawRect(Color(0xFFD6E0D6), Offset(px + 4f * u, py + 4f * u), Size(8f * u, 8f * u))
                drawRect(Color(0xFF2B8A55), Offset(px + 6.9f * u, py + 4.8f * u), Size(2.2f * u, 6.4f * u))
                drawRect(Color(0xFF2B8A55), Offset(px + 4.8f * u, py + 6.9f * u), Size(6.4f * u, 2.2f * u))
            }
        }
        HouseStyle.COMISARIA -> {
            // Poured concrete slab roof with skylight & flashing precinct beacon
            drawRect(dark.copy(alpha = 0.45f), Offset(px, py + 7.5f * u), Size(s + 1f, 0.9f * u))
            drawRect(dark.copy(alpha = 0.45f), Offset(px + 7.5f * u, py), Size(0.9f * u, s + 1f))
            if (h % 5 == 0) {
                drawRect(outline, Offset(px + 3.2f * u, py + 3.8f * u), Size(9.6f * u, 5.4f * u))
                drawRect(Color(0xFF6B8499), Offset(px + 3.9f * u, py + 4.5f * u), Size(8.2f * u, 4.0f * u))
            } else if (h % 7 == 0) {
                val redBlue = if (sin(pulse * 6.28f) > 0) Color(0xFFD94343) else Color(0xFF4B84D9)
                drawCircle(redBlue.copy(alpha = 0.65f), 2.5f * u, Offset(px + 8 * u, py + 8 * u))
            }
        }
        HouseStyle.TALLER_MECANICO -> {
            // Rusty corrugated tin sheets
            for (i in 0..7) drawRect(dark, Offset(px + i * 2f * u, py), Size(0.9f * u, s + 1f))
            if (h % 3 == 0) drawRect(Color(0xFF7D452B).copy(alpha = 0.72f), Offset(px + 2f * u, py + 3f * u), Size(6.4f * u, 5.2f * u))
            if (h % 4 == 2) {
                drawRect(outline, Offset(px + 9f * u, py + 4f * u), Size(4.8f * u, 4.8f * u))
                drawRect(Color(0xFF73797D), Offset(px + 9.7f * u, py + 4.7f * u), Size(3.4f * u, 3.4f * u))
            }
        }
        HouseStyle.ALMACEN_BUNKER -> {
            // Ribbed military steel roof + rivets & vent duct
            for (i in 0..7) drawRect(dark, Offset(px + i * 2f * u, py), Size(0.9f * u, s + 1f))
            drawRect(Color(0xAA9E822B), Offset(px, py + 14.2f * u), Size(s + 1f, 1.4f * u))
            if (h % 4 == 0) {
                drawRect(outline, Offset(px + 4.5f * u, py + 4.5f * u), Size(6.8f * u, 5.4f * u))
                drawRect(Color(0xFF5D6656), Offset(px + 5.2f * u, py + 5.2f * u), Size(5.4f * u, 4.0f * u))
            }
        }
        else -> {
            // Radio office / shop / fallback weathered roof
            for (i in 0..7) drawRect(dark, Offset(px + i * 2f * u, py), Size(0.85f * u, s + 1f))
            drawRect(dark.copy(alpha = 0.7f), Offset(px, py + 7.5f * u), Size(s + 1f, u))
            if (h % 3 == 0) drawRect(Color(0xFF7B4A34).copy(alpha = 0.58f), Offset(px + 2.5f * u, py + 3.5f * u), Size(5.8f * u, 3.4f * u))
            if (h % 5 == 0) {
                drawRect(outline, Offset(px + 9.4f * u, py + 3.2f * u), Size(4.6f * u, 4.6f * u))
                drawRect(hi, Offset(px + 10.1f * u, py + 3.9f * u), Size(3.2f * u, 3.2f * u))
            }
        }
    }
    if (h % 13 == 0) {
        val bob = sin(pulse * 6.28f + gx).toFloat() * 0.7f * u
        drawRect(Color(0xFF1A1918), Offset(px + 5 * u, py + 8 * u + bob), Size(2.4f * u, 1.5f * u))
        drawRect(Color(0xFF1A1918), Offset(px + 6.6f * u, py + 7.1f * u + bob), Size(1.2f * u, 1.2f * u))
    }
}

private fun DrawScope.drawOpenDoor(px: Float, py: Float, s: Float, u: Float, pulse: Float, outline: Color) {
    drawRect(Color(0x52000000), Offset(px, py + s - 1f), Size(s + 1f, 3.6f * u))
    drawRect(outline, Offset(px, py), Size(s + 1f, s + 1f))
    drawRect(Color(0xFF7F766A), Offset(px + 0.5f * u, py + 0.5f * u), Size(s - u, s - u))
    drawRect(Color(0xFF3A3E40), Offset(px + 0.5f * u, py + 1.2f * u), Size(s - u, 3.2f * u))
    drawRect(Color(0xFF5D6367), Offset(px + 0.5f * u, py + 1.2f * u), Size(s - u, 1.2f * u))
    drawRect(Color(0xFF1B1714), Offset(px + 2.8f * u, py + 4.4f * u), Size(10.4f * u, 11.6f * u))
    drawRect(Color(0x4AD9A04C), Offset(px + 3.8f * u, py + 5.6f * u), Size(8.4f * u, 10.4f * u))
    drawRect(Color(0xFF4F3E30), Offset(px + 2.4f * u, py + 4.4f * u), Size(1.2f * u, 11.6f * u))
    drawRect(Color(0xFF4F3E30), Offset(px + 12.4f * u, py + 4.4f * u), Size(1.2f * u, 11.6f * u))
    val gAlpha = 0.55f + abs(sin(pulse * Math.PI)).toFloat() * 0.45f
    drawCircle(Color(0xFF9EE83B).copy(alpha = gAlpha), 2.0f * u, Offset(px + 8 * u, py + 10.2f * u))
}

private fun DrawScope.drawLockedDoor(px: Float, py: Float, s: Float, u: Float, locked: Boolean, outline: Color) {
    drawRect(Color(0x52000000), Offset(px, py + s - 1f), Size(s + 1f, 3.6f * u))
    drawRect(outline, Offset(px, py), Size(s + 1f, s + 1f))
    drawRect(Color(0xFF756D62), Offset(px + 0.5f * u, py + 0.5f * u), Size(s - u, s - u))
    drawRect(Color(0xFF443225), Offset(px + 2.8f * u, py + 3.2f * u), Size(10.4f * u, 12.8f * u))
    drawRect(outline, Offset(px + 2.8f * u, py + 3.2f * u), Size(10.4f * u, 12.8f * u), style = Stroke(u * 0.9f))
    // Iron lock plate
    drawRect(Color(0xFF282420), Offset(px + 10.2f * u, py + 8.6f * u), Size(2.2f * u, 2.8f * u))
    drawCircle(if (locked) Color(0xFFD94A4A) else Color(0xFF9EE83B), 2.0f * u, Offset(px + 8 * u, py + 10 * u))
}

/**
 * Draws one of the 8 abandoned/destroyed pixel-art vehicle sprites centered over its footprint,
 * complete with grounded cast shadow and a pulsing green loot indicator when unlooted.
 */
fun DrawScope.drawVehicleWreckSprite(
    wreck: VehicleWreck,
    bitmap: ImageBitmap,
    originX: Float,
    originY: Float,
    tileSize: Float,
    pulse: Float,
    lock: LockedDoorOrTrunk?,
) {
    val footCenterX = originX + (wreck.anchorX + wreck.footprintW * 0.5f) * tileSize
    val footBottomY = originY + (wreck.anchorY + wreck.footprintH) * tileSize
    val drawW = (wreck.type.drawWidthTiles * tileSize).roundToInt().coerceAtLeast(32)
    val drawH = (wreck.type.drawHeightTiles * tileSize).roundToInt().coerceAtLeast(24)
    val dstLeft = (footCenterX - drawW * 0.5f).roundToInt()
    val dstTop = (footBottomY - drawH * 0.88f).roundToInt()

    // Soft dark oval cast shadow grounding the vehicle on asphalt/grass
    drawOval(
        color = Color(0x660D0C0A),
        topLeft = Offset(dstLeft + drawW * 0.08f, dstTop + drawH * 0.62f),
        size = Size(drawW * 0.84f, drawH * 0.32f),
    )

    drawImage(
        image = bitmap,
        dstOffset = IntOffset(dstLeft, dstTop),
        dstSize = IntSize(drawW, drawH),
        filterQuality = FilterQuality.None,
    )

    // Pulsing green lootable sparkle badge above unlooted vehicles
    if (lock != null && !lock.trunkLooted) {
        val bx = footCenterX
        val by = dstTop + drawH * 0.24f + sin(pulse * 6.28f).toFloat() * 3f
        val glow = Color(0xFF9EE83B)
        drawCircle(
            glow.copy(alpha = 0.20f + abs(sin(pulse * Math.PI)).toFloat() * 0.26f),
            radius = tileSize * 0.34f,
            center = Offset(bx, by),
        )
        drawRect(Color(0xFF1A1815), Offset(bx - 7f, by - 6f), Size(14f, 12f))
        drawRect(Color(0xFF8C6B42), Offset(bx - 5.5f, by - 4.5f), Size(11f, 9f))
        drawRect(glow, Offset(bx - 7f, by - 6f), Size(14f, 12f), style = Stroke(1.8f))
    }
}

/** Rusted twin-head highway streetlamp modeled directly after reference screenshot #2! */
private fun DrawScope.drawTwinStreetLight(px: Float, py: Float, s: Float, u: Float, pulse: Float, outline: Color) {
    drawOval(Color(0x4D000000), Offset(px + 4.5f * u, py + 12.2f * u), Size(7.5f * u, 2.8f * u))
    // Concrete base + slender weathered pole
    drawRect(outline, Offset(px + 6.5f * u, py + 10.6f * u), Size(3.2f * u, 3.4f * u))
    drawRect(Color(0xFF6B655D), Offset(px + 7.0f * u, py + 11.0f * u), Size(2.2f * u, 2.6f * u))
    drawRect(outline, Offset(px + 7.1f * u, py - 4.5f * u), Size(2.0f * u, 16.0f * u))
    drawRect(Color(0xFF7D7872), Offset(px + 7.5f * u, py - 4.2f * u), Size(1.2f * u, 15.2f * u))
    // Curved twin lamp arms
    drawLine(Color(0xFF66615C), Offset(px + 8 * u, py - 3.6f * u), Offset(px + 2.5f * u, py - 5.2f * u), strokeWidth = 1.4f * u)
    drawLine(Color(0xFF66615C), Offset(px + 8 * u, py - 3.6f * u), Offset(px + 13.5f * u, py - 5.2f * u), strokeWidth = 1.4f * u)
    // Lamp hoods + faint amber sodium flicker
    drawOval(outline, Offset(px + 0.8f * u, py - 6.0f * u), Size(3.8f * u, 2.0f * u))
    drawOval(outline, Offset(px + 11.4f * u, py - 6.0f * u), Size(3.8f * u, 2.0f * u))
    val glow = 0.08f + abs(sin(pulse * 6.28f)).toFloat() * 0.06f
    drawCircle(Color(0xFFF5D88A).copy(alpha = glow), 4.2f * u, Offset(px + 2.7f * u, py - 4.5f * u))
    drawCircle(Color(0xFFF5D88A).copy(alpha = glow), 4.2f * u, Offset(px + 13.3f * u, py - 4.5f * u))
}

private fun DrawScope.drawPowerPole(px: Float, py: Float, u: Float, outline: Color) {
    drawOval(Color(0x52000000), Offset(px + 4.8f * u, py + 12.2f * u), Size(8.4f * u, 2.6f * u))
    drawRect(outline, Offset(px + 6.7f * u, py - 2.0f * u), Size(2.7f * u, 16.0f * u))
    drawRect(Color(0xFF6E5843), Offset(px + 7.2f * u, py - 1.6f * u), Size(1.7f * u, 15.2f * u))
    drawRect(outline, Offset(px + 2.2f * u, py + 0.6f * u), Size(11.6f * u, 1.9f * u))
    drawRect(Color(0xFF5C4A3A), Offset(px + 2.6f * u, py + 0.9f * u), Size(10.8f * u, 1.3f * u))
    drawRect(Color(0xFFB6B8B0), Offset(px + 3.2f * u, py - 0.1f * u), Size(1.2f * u, 1.1f * u))
    drawRect(Color(0xFFB6B8B0), Offset(px + 11.6f * u, py - 0.1f * u), Size(1.2f * u, 1.1f * u))
}

/** Clustered wild olive/orange-red berry tufts matching reference screenshot #2! */
private fun DrawScope.drawBerryBush(px: Float, py: Float, u: Float, h: Int) {
    val ox = (3 + (h % 6)) * u
    val oy = (5 + ((h / 5) % 5)) * u
    drawRect(Color(0xFF474A36), Offset(px + ox, py + oy + 2 * u), Size(u, 3.2f * u))
    drawRect(Color(0xFF5E6345), Offset(px + ox + 1.5f * u, py + oy + u), Size(u, 4f * u))
    drawRect(Color(0xFF474A36), Offset(px + ox + 3f * u, py + oy + 2.2f * u), Size(u, 3f * u))
    drawCircle(Color(0xFFC4522E), 1.1f * u, Offset(px + ox + 0.6f * u, py + oy + 1.8f * u))
    drawCircle(Color(0xFFD96A36), 1.0f * u, Offset(px + ox + 2.2f * u, py + oy + 0.8f * u))
    drawCircle(Color(0xFFB84829), 0.9f * u, Offset(px + ox + 3.6f * u, py + oy + 2.1f * u))
}

/** Weathered cardboard, oil stains & rubble scattered on wasteland roads. */
private fun DrawScope.drawTrashDebris(px: Float, py: Float, u: Float, h: Int) {
    if (h % 2 == 0) {
        drawOval(Color(0x55221E1A), Offset(px + 3 * u, py + 6 * u), Size(10 * u, 5 * u))
        drawRect(Color(0xFF8C7A63), Offset(px + 4.5f * u, py + 6.5f * u), Size(4.8f * u, 3.6f * u))
        drawRect(Color(0xFF665745), Offset(px + 5.2f * u, py + 7.2f * u), Size(3.2f * u, 1.8f * u))
    } else {
        drawRect(Color(0xFFACA498), Offset(px + 5 * u, py + 8 * u), Size(3.2f * u, 2.2f * u))
        drawRect(Color(0xFF7D746A), Offset(px + 9.2f * u, py + 9.4f * u), Size(2.4f * u, 1.8f * u))
    }
}

private fun DrawScope.drawGasPump(px: Float, py: Float, u: Float, outline: Color) {
    drawOval(Color(0x55000000), Offset(px + 1.8f * u, py + 11.4f * u), Size(12.4f * u, 3.8f * u))
    drawRect(Color(0xFF4D4A44), Offset(px + 1.8f * u, py + 10.8f * u), Size(12.4f * u, 2.6f * u))
    drawRect(outline, Offset(px + 4.2f * u, py + 2f * u), Size(7.6f * u, 10.4f * u))
    drawRect(Color(0xFF7A4038), Offset(px + 4.9f * u, py + 2.7f * u), Size(6.2f * u, 9.0f * u))
    drawRect(Color(0xFFB5ACA0), Offset(px + 5.5f * u, py + 3.6f * u), Size(5.0f * u, 3.4f * u))
    drawRect(Color(0xFF282623), Offset(px + 6.1f * u, py + 4.3f * u), Size(3.8f * u, 1.9f * u))
    drawLine(Color(0xFF1F1D1B), Offset(px + 11.2f * u, py + 6 * u), Offset(px + 12.6f * u, py + 10.4f * u), strokeWidth = 1.2f * u)
}

private fun DrawScope.drawSupplyStall(px: Float, py: Float, u: Float, outline: Color) {
    drawRect(Color(0x55000000), Offset(px + 0.8f * u, py + 12.5f * u), Size(14.4f * u, 3.2f * u))
    drawRect(outline, Offset(px + 1.4f * u, py + 3.2f * u), Size(13.2f * u, 10.8f * u))
    drawRect(Color(0xFF5A4E42), Offset(px + 2.2f * u, py + 7.5f * u), Size(11.6f * u, 5.8f * u))
    drawRect(Color(0xFF6B5349), Offset(px + u, py + 2f * u), Size(14 * u, 4.6f * u))
    drawRect(Color(0xFF9C9182), Offset(px + 4.5f * u, py + 2f * u), Size(2.4f * u, 4.6f * u))
    drawRect(Color(0xFF9C9182), Offset(px + 9.5f * u, py + 2f * u), Size(2.4f * u, 4.6f * u))
    drawRect(Color(0xFF332A22), Offset(px + 2 * u, py + 6.6f * u), Size(12 * u, 1.2f * u))
}

private fun DrawScope.drawCutStump(px: Float, py: Float, u: Float, outline: Color) {
    drawOval(Color(0x46000000), Offset(px + 3.8f * u, py + 9.5f * u), Size(8.4f * u, 3.5f * u))
    drawRect(outline, Offset(px + 4.8f * u, py + 6.2f * u), Size(6.4f * u, 5.4f * u))
    drawRect(Color(0xFF524030), Offset(px + 5.4f * u, py + 6.8f * u), Size(5.2f * u, 4.2f * u))
    drawRect(Color(0xFF8C7358), Offset(px + 5.4f * u, py + 6.2f * u), Size(5.2f * u, 2.3f * u))
    drawRect(Color(0xFF6B533E), Offset(px + 7 * u, py + 7.1f * u), Size(2 * u, 0.9f * u))
}

private fun DrawScope.drawDetailedTreeCluster(region: RegionId, px: Float, py: Float, u: Float, h: Int, outline: Color) {
    drawOval(Color(0x5A000000), Offset(px + 1.5f * u, py + 11.4f * u), Size(13f * u, 4.2f * u))
    drawRect(outline, Offset(px + 6.2f * u, py + 6.8f * u), Size(3.6f * u, 7.2f * u))
    drawRect(Color(0xFF4D3E30), Offset(px + 6.8f * u, py + 7.1f * u), Size(2.4f * u, 6.4f * u))
    if (region == RegionId.ZONA_ROJA || (region == RegionId.CARRETERA && h % 2 == 0)) {
        // Twisted dead autumn/red-zone tree
        drawLine(Color(0xFF3E352B), Offset(px + 8 * u, py + 7.8f * u), Offset(px + 2.5f * u, py + 2.5f * u), strokeWidth = 1.8f * u)
        drawLine(Color(0xFF3E352B), Offset(px + 8 * u, py + 6.8f * u), Offset(px + 13.5f * u, py + 1.8f * u), strokeWidth = 1.6f * u)
        drawLine(Color(0xFF3E352B), Offset(px + 5f * u, py + 5f * u), Offset(px + 5.8f * u, py + 1.2f * u), strokeWidth = 1.2f * u)
    } else if (h % 3 == 0) {
        // Tall layered conifer pine matching MiniDayZ forest clusters
        val darkLeaf = Color(0xFF394230)
        val midLeaf = Color(0xFF4D5740)
        val hiLeaf = Color(0xFF646E52)
        for (tier in 0..2) {
            val ty = py + (6.6f - tier * 3.1f) * u
            val hw = (6.8f - tier * 1.4f) * u
            val tri = Path().apply {
                moveTo(px + 8 * u - hw, ty + 3.4f * u)
                lineTo(px + 8 * u, ty - 2.6f * u)
                lineTo(px + 8 * u + hw, ty + 3.4f * u)
                close()
            }
            drawPath(tri, outline, style = Stroke(u * 1.2f))
            drawPath(tri, if (tier == 0) darkLeaf else if (tier == 1) midLeaf else hiLeaf)
        }
    } else {
        // Full rounded olive-sage deciduous canopy with 3-tone shading
        drawCircle(outline, 5.8f * u, Offset(px + 8 * u, py + 4.8f * u))
        drawCircle(Color(0xFF474C38), 5.2f * u, Offset(px + 8 * u, py + 4.8f * u))
        drawCircle(Color(0xFF5F6448), 3.9f * u, Offset(px + 6.4f * u, py + 3.5f * u))
        drawCircle(Color(0xFF747856), 2.5f * u, Offset(px + 9.4f * u, py + 3.2f * u))
        drawCircle(Color(0xFF414533), 2.2f * u, Offset(px + 10.6f * u, py + 6.5f * u))
    }
}

private fun DrawScope.drawMossyBoulder(px: Float, py: Float, u: Float, outline: Color) {
    drawOval(Color(0x52000000), Offset(px + 1.8f * u, py + 10.2f * u), Size(12.4f * u, 4.2f * u))
    drawRoundRect(outline, Offset(px + 2f * u, py + 4.8f * u), Size(12f * u, 7.8f * u), CornerRadius(3 * u))
    drawRoundRect(Color(0xFF6B6861), Offset(px + 2.6f * u, py + 5.4f * u), Size(10.8f * u, 6.6f * u), CornerRadius(2.5f * u))
    drawRoundRect(Color(0xFF8E897E), Offset(px + 3.5f * u, py + 6f * u), Size(6.4f * u, 3.4f * u), CornerRadius(1.5f * u))
    drawRect(Color(0xFF5A6542), Offset(px + 4 * u, py + 5.6f * u), Size(3.8f * u, 1.6f * u))
    drawRect(Color(0xFF5A6542), Offset(px + 9.5f * u, py + 8.6f * u), Size(2.5f * u, 1.4f * u))
}

private fun DrawScope.drawWaterWell(px: Float, py: Float, u: Float, outline: Color) {
    drawOval(Color(0x55000000), Offset(px + 1.8f * u, py + 9 * u), Size(12.4f * u, 5.2f * u))
    drawCircle(outline, 6.4f * u, Offset(px + 8 * u, py + 9 * u))
    drawCircle(Color(0xFF706D66), 5.8f * u, Offset(px + 8 * u, py + 9 * u))
    drawCircle(Color(0xFF335C75), 3.8f * u, Offset(px + 8 * u, py + 9 * u))
    drawRect(Color(0xFF5A402A), Offset(px + 2.2f * u, py + u), Size(1.6f * u, 8 * u))
    drawRect(Color(0xFF5A402A), Offset(px + 12.2f * u, py + u), Size(1.6f * u, 8 * u))
    drawRect(Color(0xFF735036), Offset(px + u, py + 0.6f * u), Size(14 * u, 2.2f * u))
}

private fun DrawScope.drawDetailedBusHalf(px: Float, py: Float, s: Float, u: Float, isLeft: Boolean) {
    val outline = Color(0xFF1F1D1A)
    val cream = Color(0xFF9C968B)
    val shade = Color(0xFF7D786F)
    val busRed = Color(0xFF752F29)
    val rust = Color(0xFF593827)

    drawRect(Color(0x5E000000), Offset(px, py + 11.4f * u), Size(s + 1f, 3.8f * u))
    val tireX = if (isLeft) px + 6 * u else px + 10 * u
    drawCircle(Color(0xFF181614), 2.6f * u, Offset(tireX, py + 12.2f * u))
    drawCircle(Color(0xFF4C4742), 1.1f * u, Offset(tireX, py + 12.2f * u))

    val leftPad = if (isLeft) 0.5f * u else 0f
    val width = s - 0.5f * u + 1f
    drawRect(outline, Offset(px + leftPad, py + 1.2f * u), Size(width, 11.0f * u))
    drawRect(cream, Offset(px + leftPad + (if (isLeft) 0.6f * u else 0f), py + 1.8f * u), Size(width - 0.6f * u, 5.6f * u))
    drawRect(shade, Offset(px + leftPad + (if (isLeft) 0.6f * u else 0f), py + 1.8f * u), Size(width - 0.6f * u, 1.4f * u))
    drawRect(busRed, Offset(px + leftPad + (if (isLeft) 0.6f * u else 0f), py + 7.4f * u), Size(width - 0.6f * u, 4.0f * u))
    drawRect(rust.copy(alpha = 0.7f), Offset(px + (if (isLeft) 2 else 9) * u, py + 6.4f * u), Size(3.6f * u, 2.3f * u))

    val winStart = if (isLeft) 2.2f else 0.8f
    for (w in 0..2) {
        val wx = px + (winStart + w * 4.4f) * u
        if (wx + 3.4f * u <= px + s + 1f) {
            drawRect(outline, Offset(wx, py + 3.6f * u), Size(3.4f * u, 3.4f * u))
            drawRect(Color(0xFF282E30), Offset(wx + 0.4f * u, py + 4f * u), Size(2.6f * u, 2.6f * u))
        }
    }
    if (isLeft) {
        drawRect(Color(0xFFDEC98E), Offset(px + 0.8f * u, py + 8.6f * u), Size(1.4f * u, 1.8f * u))
        drawRect(Color(0xFF33302D), Offset(px, py + 10.6f * u), Size(2.2f * u, 1.6f * u))
    } else {
        drawRect(Color(0xFF9C2D27), Offset(px + 13.8f * u, py + 8.6f * u), Size(1.4f * u, 1.8f * u))
        drawRect(Color(0xFF33302D), Offset(px + 13.8f * u, py + 10.6f * u), Size(2.2f * u, 1.6f * u))
    }
}

/** Sagging dark power cables connecting visible utility poles along y=13. */
fun DrawScope.drawWorldOverheadPowerLines(
    originX: Float,
    originY: Float,
    s: Float,
    revealedCells: Set<Int>,
    minX: Int,
    maxX: Int,
    minY: Int,
    maxY: Int,
) {
    if (13 !in minY..maxY) return
    val poles = listOf(3, 10, 22, 29, 37, 47, 53)
    val wireColor = Color(0x6B1A1714)
    for (i in 0 until poles.size - 1) {
        val x1 = poles[i]
        val x2 = poles[i + 1]
        if (x2 < minX - 1 || x1 > maxX + 1) continue
        if (WorldMapData.cellKey(x1, 13) !in revealedCells && WorldMapData.cellKey(x2, 13) !in revealedCells) continue
        val p1 = Offset(originX + (x1 + 0.5f) * s, originY + 13.06f * s)
        val p2 = Offset(originX + (x2 + 0.5f) * s, originY + 13.06f * s)
        val sag = Path().apply {
            moveTo(p1.x, p1.y)
            quadraticTo((p1.x + p2.x) / 2f, p1.y + s * 0.45f, p2.x, p2.y)
        }
        drawPath(sag, wireColor, style = Stroke(width = (s * 0.025f).coerceIn(1.5f, 3.2f)))
    }
}
