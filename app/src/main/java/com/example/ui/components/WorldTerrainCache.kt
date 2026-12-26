package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.game.data.WorldMapData
import com.example.game.model.RegionId
import com.example.game.model.TileType

/**
 * Pre-bakes the entire 56x56 static terrain layer at 24x24px per tile (1344x1344 ARGB_8888) once.
 * Eliminates per-frame noise/tile-crack shimmer and stabilizes scrolling/zooming at a solid 60fps.
 */
object WorldTerrainCache {

    const val TILE_PX = 24

    fun hash(x: Int, y: Int): Int =
        ((x * 73856093) xor (y * 19349663) xor ((x + y) * 83492791)) and 0x7FFFFFFF

    private fun isRoad(t: TileType): Boolean =
        t == TileType.DIRT_PATH || t == TileType.ASPHALT || t == TileType.CAR_BODY ||
            t == TileType.CAR_TRUNK || t == TileType.BUS_LEFT || t == TileType.BUS_RIGHT ||
            t == TileType.TRASH_DEBRIS

    private fun neighborAt(grid: Array<Array<TileType>>, x: Int, y: Int): TileType? =
        if (x in 0 until WorldMapData.MAP_W && y in 0 until WorldMapData.MAP_H) grid[y][x] else null

    fun bakeStaticTerrain(grid: Array<Array<TileType>>): ImageBitmap {
        val w = WorldMapData.MAP_W * TILE_PX
        val h = WorldMapData.MAP_H * TILE_PX
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bitmap)
        val p = Paint(Paint.ANTI_ALIAS_FLAG.inv()) // crisp pixel-art edges

        for (gy in 0 until WorldMapData.MAP_H) {
            for (gx in 0 until WorldMapData.MAP_W) {
                val px = (gx * TILE_PX).toFloat()
                val py = (gy * TILE_PX).toFloat()
                val tile = grid[gy][gx]
                val region = WorldMapData.regionAt(gx, gy)
                val h0 = hash(gx, gy)

                // Base olive-ash earth palette matching the MiniDayZ wasteland screenshots
                val baseEarth = when (region) {
                    RegionId.PUEBLO -> 0xFF726D5F.toInt()
                    RegionId.CARRETERA -> 0xFF6D675B.toInt()
                    RegionId.GRANJAS -> 0xFF6E6959.toInt()
                    RegionId.BOSQUE -> 0xFF616552.toInt()
                    RegionId.ZONA_ROJA -> 0xFF69554B.toInt()
                }
                p.color = baseEarth
                p.style = Paint.Style.FILL
                c.drawRect(px, py, px + TILE_PX, py + TILE_PX, p)

                // 2x denser organic pixel stipple grain (24 flecks per tile!)
                val speckLight = when (region) {
                    RegionId.ZONA_ROJA -> 0xFF7F675A.toInt()
                    RegionId.BOSQUE -> 0xFF747862.toInt()
                    else -> 0xFF857F6E.toInt()
                }
                val speckMoss = 0xFF5D6249.toInt()
                val speckDark = 0xFF565146.toInt()
                val speckDeep = 0xFF433F36.toInt()
                for (i in 0 until 24) {
                    val sh = hash(gx * 29 + i * 7, gy * 37 + i * 11)
                    val rx = px + (sh % 22)
                    val ry = py + ((sh / 23) % 22)
                    val rw = 1f + (sh % 2)
                    val rh = 1f + ((sh / 3) % 2)
                    p.color = when (sh % 5) {
                        0 -> speckLight
                        1 -> speckDark
                        2 -> speckMoss
                        3 -> (speckDeep and 0x00FFFFFF) or 0x80000000.toInt()
                        else -> speckLight
                    }
                    c.drawRect(rx, ry, rx + rw, ry + rh, p)
                }

                // Micro ground details (pebbles, dry grass tufts, tiny soil cracks, fallen twigs)
                if (tile == TileType.GRASS || tile == TileType.STUMP || tile == TileType.BERRY_BUSH) {
                    if (h0 % 2 == 0) {
                        val ox = px + 3 + (h0 % 14)
                        val oy = py + 4 + ((h0 / 7) % 14)
                        p.color = 0xFF39362E.toInt()
                        c.drawRect(ox - 1f, oy + 2f, ox + 5f, oy + 4f, p)
                        p.color = 0xFF878173.toInt()
                        c.drawRect(ox, oy, ox + 4f, oy + 3f, p)
                        p.color = 0xFF67704B.toInt()
                        c.drawRect(ox, oy, ox + 3f, oy + 1.2f, p)
                    }
                    if (h0 % 3 == 1) {
                        val ox = px + 5 + (h0 % 12)
                        val oy = py + 8 + ((h0 / 5) % 11)
                        p.color = 0xFF474534.toInt()
                        c.drawRect(ox, oy, ox + 1.3f, oy + 3.5f, p)
                        p.color = 0xFF6B6A48.toInt()
                        c.drawRect(ox + 1.5f, oy - 1f, ox + 2.8f, oy + 3.5f, p)
                        p.color = 0xFF858057.toInt()
                        c.drawRect(ox + 3f, oy + 0.5f, ox + 4.2f, oy + 3.2f, p)
                    }
                    if (h0 % 11 == 0) {
                        // Fallen dead twig
                        p.color = 0xFF4A3B2E.toInt()
                        p.strokeWidth = 1.3f
                        c.drawLine(px + 4f, py + 15f, px + 14f, py + 12f, p)
                        c.drawLine(px + 9f, py + 13.5f, px + 12f, py + 16.5f, p)
                    }
                }

                // Auto-tiled cracked asphalt & worn dirt roads with curbs, crosswalks, tire ruts & decals
                val onRoad = isRoad(tile) && !(tile == TileType.TRASH_DEBRIS && !hasAdjacentRoad(grid, gx, gy))
                if (onRoad) {
                    val isAsphalt = tile == TileType.ASPHALT || tile == TileType.CAR_BODY ||
                        tile == TileType.CAR_TRUNK || tile == TileType.BUS_LEFT || tile == TileType.BUS_RIGHT ||
                        (tile == TileType.TRASH_DEBRIS && hasAdjacentAsphalt(grid, gx, gy))
                    val nR = neighborAt(grid, gx, gy - 1)?.let { isRoad(it) } == true
                    val sR = neighborAt(grid, gx, gy + 1)?.let { isRoad(it) } == true
                    val wR = neighborAt(grid, gx - 1, gy)?.let { isRoad(it) } == true
                    val eR = neighborAt(grid, gx + 1, gy)?.let { isRoad(it) } == true

                    val roadMain = if (isAsphalt) 0xFF4F4C47.toInt() else 0xFF625B4F.toInt()
                    val roadEdge = if (isAsphalt) 0xFF6E6A60.toInt() else 0xFF6E6658.toInt()
                    val roadDark = if (isAsphalt) 0xFF393632.toInt() else 0xFF4E473D.toInt()
                    val roadLite = if (isAsphalt) 0xFF69655D.toInt() else 0xFF7B7363.toInt()

                    val padN = if (nR) 0f else if (isAsphalt) 3f else 2f
                    val padS = if (sR) 0f else if (isAsphalt) 3f else 2f
                    val padW = if (wR) 0f else if (isAsphalt) 3f else 2f
                    val padE = if (eR) 0f else if (isAsphalt) 3f else 2f

                    p.style = Paint.Style.FILL
                    if (isAsphalt) {
                        // Outer dusty curb shoulder + crisp stone curb slab with bevel
                        p.color = 0xFF3D3934.toInt()
                        c.drawRect(px, py, px + TILE_PX, py + TILE_PX, p)
                        p.color = 0xFF817B70.toInt()
                        if (!nR) {
                            c.drawRect(px, py, px + TILE_PX, py + 3f, p)
                            p.color = 0xFF999284.toInt()
                            c.drawRect(px, py, px + TILE_PX, py + 1.2f, p)
                            p.color = 0xFF4A4640.toInt()
                            c.drawRect(px + 7.5f, py, px + 8.6f, py + 3f, p)
                            c.drawRect(px + 15.5f, py, px + 16.6f, py + 3f, p)
                        }
                        if (!sR) {
                            p.color = 0xFF787266.toInt()
                            c.drawRect(px, py + TILE_PX - 3f, px + TILE_PX, py + TILE_PX, p)
                            p.color = 0xFF948E80.toInt()
                            c.drawRect(px, py + TILE_PX - 3f, px + TILE_PX, py + TILE_PX - 1.8f, p)
                            p.color = 0xFF423E39.toInt()
                            c.drawRect(px + 7.5f, py + TILE_PX - 3f, px + 8.6f, py + TILE_PX, p)
                            c.drawRect(px + 15.5f, py + TILE_PX - 3f, px + 16.6f, py + TILE_PX, p)
                        }
                        if (!wR) {
                            p.color = 0xFF7B756A.toInt()
                            c.drawRect(px, py, px + 3f, py + TILE_PX, p)
                            p.color = 0xFF969082.toInt()
                            c.drawRect(px, py, px + 1.2f, py + TILE_PX, p)
                            p.color = 0xFF45413C.toInt()
                            c.drawRect(px, py + 7.5f, px + 3f, py + 8.6f, p)
                            c.drawRect(px, py + 15.5f, px + 3f, py + 16.6f, p)
                        }
                        if (!eR) {
                            p.color = 0xFF756F64.toInt()
                            c.drawRect(px + TILE_PX - 3f, py, px + TILE_PX, py + TILE_PX, p)
                            p.color = 0xFF908A7C.toInt()
                            c.drawRect(px + TILE_PX - 3f, py, px + TILE_PX - 1.8f, py + TILE_PX, p)
                            p.color = 0xFF403C37.toInt()
                            c.drawRect(px + TILE_PX - 3f, py + 7.5f, px + TILE_PX, py + 8.6f, p)
                            c.drawRect(px + TILE_PX - 3f, py + 15.5f, px + TILE_PX, py + 16.6f, p)
                        }
                        // Inner asphalt edge shadow next to curbs
                        p.color = roadMain
                        c.drawRect(px + padW, py + padN, px + TILE_PX - padE, py + TILE_PX - padS, p)
                        p.color = 0xFF33302C.toInt()
                        if (!nR) c.drawRect(px + padW, py + 3f, px + TILE_PX - padE, py + 4.5f, p)
                        if (!sR) c.drawRect(px + padW, py + TILE_PX - 4.5f, px + TILE_PX - padE, py + TILE_PX - 3f, p)
                        if (!wR) c.drawRect(px + 3f, py + padN, px + 4.5f, py + TILE_PX - padS, p)
                        if (!eR) c.drawRect(px + TILE_PX - 4.5f, py + padN, px + TILE_PX - 3f, py + TILE_PX - padS, p)
                    } else {
                        p.color = roadEdge
                        c.drawRect(px + padW * 0.4f, py + padN * 0.4f, px + TILE_PX - padE * 0.4f, py + TILE_PX - padS * 0.4f, p)
                        p.color = roadMain
                        c.drawRect(px + padW, py + padN, px + TILE_PX - padE, py + TILE_PX - padS, p)
                        // Jagged worn edges blending smoothly into grass/dirt
                        if (!nR) drawJaggedEdge(c, p, px, py, true, true, roadMain, baseEarth, gx, gy)
                        if (!sR) drawJaggedEdge(c, p, px, py + TILE_PX - 3f, true, false, roadMain, baseEarth, gx, gy + 1)
                        if (!wR) drawJaggedEdge(c, p, px, py, false, true, roadMain, baseEarth, gx, gy)
                        if (!eR) drawJaggedEdge(c, p, px + TILE_PX - 3f, py, false, false, roadMain, baseEarth, gx + 1, gy)
                    }

                    // Crisp multi-tone pixel aggregate grain
                    for (i in 0 until 24) {
                        val sh = hash(gx * 41 + i * 3, gy * 19 + i * 5)
                        val rx = px + 3f + (sh % 18)
                        val ry = py + 3f + ((sh / 21) % 18)
                        p.color = when (sh % 4) {
                            0 -> roadDark
                            1 -> roadLite
                            2 -> if (isAsphalt) 0xFF45423D.toInt() else roadDark
                            else -> if (isAsphalt) 0xFF5D5952.toInt() else roadLite
                        }
                        c.drawRect(rx, ry, rx + 1.8f, ry + 1.4f, p)
                    }

                    // Subtle darkened wheel tire ruts on horizontal & vertical lanes
                    if (isAsphalt && (gy in 9..12 || gy in 34..35)) {
                        p.color = 0x2A1F1D1A
                        c.drawRect(px, py + 4f, px + TILE_PX, py + 8f, p)
                        c.drawRect(px, py + 16f, px + TILE_PX, py + 20f, p)
                    } else if (isAsphalt && gx in 45..47) {
                        p.color = 0x2A1F1D1A
                        c.drawRect(px + 4f, py, px + 8f, py + TILE_PX, p)
                        c.drawRect(px + 16f, py, px + 20f, py + TILE_PX, p)
                    }

                    // Branching asphalt cracks with subtle pale dusty rim
                    if (isAsphalt && h0 % 3 == 0) {
                        val sx = px + 3 + (h0 % 8)
                        val sy = py + 3 + ((h0 / 3) % 7)
                        p.strokeWidth = 2.0f
                        p.color = 0x55756E64
                        c.drawLine(sx, sy, sx + 8f, sy + 6f, p)
                        p.strokeWidth = 1.2f
                        p.color = 0xFF23201D.toInt()
                        c.drawLine(sx, sy, sx + 8f, sy + 6f, p)
                        c.drawLine(sx + 8f, sy + 6f, sx + 14f, sy + 8f, p)
                        if (h0 % 6 == 0) {
                            c.drawLine(sx + 8f, sy + 6f, sx + 9f, sy + 14f, p)
                            c.drawLine(sx + 4f, sy + 3f, sx + 2f, sy + 9f, p)
                        }
                    }

                    // Dark motor oil stain decal on asphalt
                    if (isAsphalt && h0 % 13 == 4 && tile == TileType.ASPHALT) {
                        p.style = Paint.Style.FILL
                        p.color = 0x48161412
                        c.drawOval(px + 5f, py + 6f, px + 18f, py + 15f, p)
                        p.color = 0x3335484E
                        c.drawOval(px + 8f, py + 8f, px + 14f, py + 12f, p)
                    }

                    // Faded highway double-yellow centerlines (horizontal & north-south Zona Roja)
                    val isVertHighway = gx == 46 && gy in 13..49
                    val isHorizHighway = (gy == 10 && gx >= 25) || (gy == 34 && gx >= 39)
                    val isPuebloCenter = gy == 11 && gx in 4..23
                    val isCrosswalkTile = (gx == 25 && gy in 9..12) ||
                        (gx == 30 && gy in 9..12) ||
                        (gx == 45 && gy in 9..12) ||
                        (gy == 12 && gx in 45..47) ||
                        (gx == 45 && gy in 33..35)
                    if (isAsphalt && isCrosswalkTile) {
                        p.color = 0x8AA69E8E.toInt()
                        if (gy == 12 && gx in 45..47) {
                            for (i in 0 until 3) {
                                c.drawRect(px + 3f + i * 7f, py + 4f, px + 7.5f + i * 7f, py + 20f, p)
                            }
                        } else {
                            for (i in 0 until 3) {
                                c.drawRect(px + 4f, py + 3f + i * 7f, px + 20f, py + 7.5f + i * 7f, p)
                            }
                        }
                    } else if (isAsphalt && isHorizHighway && !(gx in 45..47)) {
                        p.color = 0xA89E894B.toInt()
                        c.drawRect(px, py + TILE_PX - 2.6f, px + TILE_PX, py + TILE_PX - 1.1f, p)
                        p.color = 0x729E894B
                        c.drawRect(px + 2f, py + TILE_PX - 5.2f, px + 18f, py + TILE_PX - 3.7f, p)
                    } else if (isAsphalt && isVertHighway && !(gy in 9..12) && !(gy in 33..35)) {
                        p.color = 0xA89E894B.toInt()
                        c.drawRect(px + 10f, py, px + 11.4f, py + TILE_PX, p)
                        p.color = 0x829E894B.toInt()
                        c.drawRect(px + 12.6f, py + 2f, px + 14f, py + TILE_PX - 2f, p)
                    } else if (isAsphalt && isPuebloCenter) {
                        p.color = 0x88998B5A.toInt()
                        if (gx % 2 == 0) {
                            c.drawRect(px + 3f, py + 11f, px + 21f, py + 12.8f, p)
                        }
                    }

                    // Cast-iron storm drain grates near asphalt curbs
                    if (isAsphalt && tile == TileType.ASPHALT && !sR && h0 % 7 == 2) {
                        p.color = 0xFF282522.toInt()
                        c.drawRect(px + 6f, py + TILE_PX - 7.5f, px + 16f, py + TILE_PX - 3.5f, p)
                        p.color = 0xFF56514A.toInt()
                        for (g in 0..3) {
                            c.drawRect(px + 7f + g * 2.3f, py + TILE_PX - 7f, px + 8.1f + g * 2.3f, py + TILE_PX - 4f, p)
                        }
                    }

                    // Discarded tire & rubble specks
                    if (isAsphalt && h0 % 18 == 0 && tile == TileType.ASPHALT) {
                        p.style = Paint.Style.STROKE
                        p.color = 0xFF22201E.toInt()
                        p.strokeWidth = 2.6f
                        c.drawCircle(px + 13f, py + 13f, 3.8f, p)
                        p.style = Paint.Style.FILL
                        p.color = 0xFF423E3A.toInt()
                        c.drawCircle(px + 13f, py + 13f, 1.8f, p)
                    } else if (isAsphalt && h0 % 9 == 2 && tile == TileType.ASPHALT) {
                        p.color = 0xFFB8B0A0.toInt()
                        c.drawRect(px + 6f, py + 16f, px + 9f, py + 18f, p)
                        c.drawRect(px + 10f, py + 15f, px + 12f, py + 17f, p)
                    }

                    // Creeping dry olive weeds poking through cracked asphalt edges
                    if (isAsphalt && (!nR || !sR || !wR || !eR) && h0 % 2 == 0) {
                        val wx = px + 4f + (h0 % 13)
                        val wy = if (!nR) py + 2.5f else if (!sR) py + TILE_PX - 5.5f else py + 8f
                        p.style = Paint.Style.FILL
                        p.color = 0xFF484E36.toInt()
                        c.drawRect(wx, wy, wx + 1.5f, wy + 3.6f, p)
                        p.color = 0xFF6B704A.toInt()
                        c.drawRect(wx + 1.6f, wy - 0.8f, wx + 3.0f, wy + 3.2f, p)
                        p.color = 0xFF838456.toInt()
                        c.drawRect(wx + 3.2f, wy + 0.5f, wx + 4.4f, wy + 3.0f, p)
                    }
                }

                // Special static ground features
                when (tile) {
                    TileType.TALL_GRASS -> {
                        for (b in 0..6) {
                            val bx = px + 2f + b * 2.9f + (hash(gx + b, gy) % 2)
                            val by = py + 8f + (hash(gx, gy + b) % 9)
                            val bh = 4f + ((b + h0) % 4) * 1.4f
                            p.color = 0xFF454835.toInt()
                            c.drawRect(bx, by, bx + 1.4f, by + bh, p)
                            p.color = 0xFF6B6A49.toInt()
                            c.drawRect(bx + 1f, by - 1.5f, bx + 2.5f, by + bh, p)
                            p.color = 0xFF8C875B.toInt()
                            c.drawRect(bx + 1.2f, by - 2f, bx + 2.1f, by - 0.3f, p)
                        }
                    }
                    TileType.MUD -> {
                        p.color = 0xFF46372C.toInt()
                        c.drawRect(px + 1f, py + 1f, px + TILE_PX - 1f, py + TILE_PX - 1f, p)
                        p.color = 0xFF342820.toInt()
                        c.drawRoundRect(px + 3f, py + 4f, px + TILE_PX - 3f, py + TILE_PX - 3f, 5f, 5f, p)
                        p.color = 0xFF5A483A.toInt()
                        c.drawRect(px + 6f, py + 7f, px + 13f, py + 10f, p)
                    }
                    TileType.CROP -> bakeCropBed(c, p, grid, gx, gy, px, py, h0)
                    TileType.WATER_RIVER, TileType.WATER_LAKE -> {
                        val nW = neighborAt(grid, gx, gy - 1)?.isWater == true
                        val sW = neighborAt(grid, gx, gy + 1)?.isWater == true
                        p.color = 0xFF314F61.toInt()
                        c.drawRect(px, py, px + TILE_PX, py + TILE_PX, p)
                        p.color = 0xFF49453B.toInt()
                        if (!nW) c.drawRect(px, py, px + TILE_PX, py + 3f, p)
                        if (!sW) c.drawRect(px, py + TILE_PX - 3f, px + TILE_PX, py + TILE_PX, p)
                    }
                    TileType.WATER_PUDDLE -> {
                        p.color = 0xFF374C57.toInt()
                        c.drawOval(px + 3f, py + 7f, px + 21f, py + 18f, p)
                        p.color = 0xA85F8092.toInt()
                        c.drawOval(px + 5.5f, py + 9f, px + 16f, py + 14f, p)
                    }
                    TileType.MOUNTAIN -> {
                        val peak = AndroidPath().apply {
                            moveTo(px, py + TILE_PX)
                            lineTo(px + TILE_PX / 2f, py + 2f)
                            lineTo(px + TILE_PX, py + TILE_PX)
                            close()
                        }
                        p.color = 0xFF3F3C37.toInt()
                        c.drawPath(peak, p)
                        val cap = AndroidPath().apply {
                            moveTo(px + TILE_PX * 0.30f, py + TILE_PX * 0.44f)
                            lineTo(px + TILE_PX / 2f, py + 2f)
                            lineTo(px + TILE_PX * 0.70f, py + TILE_PX * 0.44f)
                            close()
                        }
                        p.color = 0xFF706B62.toInt()
                        c.drawPath(cap, p)
                    }
                    else -> Unit
                }
            }
        }
        return bitmap.asImageBitmap()
    }

    private fun hasAdjacentRoad(grid: Array<Array<TileType>>, x: Int, y: Int): Boolean {
        return neighborAt(grid, x - 1, y)?.let(::isRoad) == true ||
            neighborAt(grid, x + 1, y)?.let(::isRoad) == true ||
            neighborAt(grid, x, y - 1)?.let(::isRoad) == true ||
            neighborAt(grid, x, y + 1)?.let(::isRoad) == true
    }

    private fun hasAdjacentAsphalt(grid: Array<Array<TileType>>, x: Int, y: Int): Boolean {
        return neighborAt(grid, x - 1, y) == TileType.ASPHALT ||
            neighborAt(grid, x + 1, y) == TileType.ASPHALT ||
            neighborAt(grid, x, y - 1) == TileType.ASPHALT ||
            neighborAt(grid, x, y + 1) == TileType.ASPHALT
    }

    private fun drawJaggedEdge(
        c: AndroidCanvas,
        p: Paint,
        x: Float,
        y: Float,
        horizontal: Boolean,
        positive: Boolean,
        roadColor: Int,
        earthColor: Int,
        hx: Int,
        hy: Int,
    ) {
        for (i in 0 until 8) {
            val j = (hash(hx * 7 + i, hy * 11 + i) % 3) * 0.9f
            p.color = if (i % 2 == 0) roadColor else earthColor
            if (horizontal) {
                val yy = if (positive) y + j else y - j
                c.drawRect(x + i * 3f, yy, x + i * 3f + 3f, yy + 3f, p)
            } else {
                val xx = if (positive) x + j else x - j
                c.drawRect(xx, y + i * 3f, xx + 3f, y + i * 3f + 3f, p)
            }
        }
    }

    private fun bakeCropBed(
        c: AndroidCanvas,
        p: Paint,
        grid: Array<Array<TileType>>,
        gx: Int,
        gy: Int,
        px: Float,
        py: Float,
        h: Int,
    ) {
        val nC = neighborAt(grid, gx, gy - 1) == TileType.CROP
        val sC = neighborAt(grid, gx, gy + 1) == TileType.CROP
        val wC = neighborAt(grid, gx - 1, gy) == TileType.CROP
        val eC = neighborAt(grid, gx + 1, gy) == TileType.CROP

        p.color = 0xFF332920.toInt()
        c.drawRect(px, py, px + TILE_PX, py + TILE_PX, p)
        for (r in 0..2) {
            val ry = py + 3f + r * 6.8f
            p.color = 0xFF241C16.toInt()
            c.drawRect(px + 1.5f, ry + 2.5f, px + TILE_PX - 1.5f, ry + 4.5f, p)
            p.color = 0xFF473729.toInt()
            c.drawRect(px + 1.5f, ry, px + TILE_PX - 1.5f, ry + 3f, p)
            for (col in 0..3) {
                val cx = px + 3.5f + col * 4.8f
                p.color = 0xFF5A733B.toInt()
                c.drawRect(cx, ry - 0.8f, cx + 2.4f, ry + 1.6f, p)
                if ((h + col + r) % 2 == 0) {
                    p.color = 0xFF8AA155.toInt()
                    c.drawRect(cx + 0.5f, ry - 1.5f, cx + 2.0f, ry, p)
                } else if ((h + r) % 3 == 0) {
                    p.color = 0xFFC89E44.toInt()
                    c.drawRect(cx + 0.6f, ry - 0.6f, cx + 1.9f, ry + 0.6f, p)
                }
            }
        }
        val plank = 0xFF6B533E.toInt()
        val dark = 0xFF3D2E21.toInt()
        if (!nC) {
            p.color = dark; c.drawRect(px, py, px + TILE_PX, py + 3f, p)
            p.color = plank; c.drawRect(px, py + 0.5f, px + TILE_PX, py + 2.3f, p)
        }
        if (!sC) {
            p.color = dark; c.drawRect(px, py + TILE_PX - 3f, px + TILE_PX, py + TILE_PX, p)
            p.color = plank; c.drawRect(px, py + TILE_PX - 2.4f, px + TILE_PX, py + TILE_PX - 0.6f, p)
        }
        if (!wC) {
            p.color = dark; c.drawRect(px, py, px + 2.8f, py + TILE_PX, p)
            p.color = plank; c.drawRect(px + 0.5f, py, px + 2.1f, py + TILE_PX, p)
        }
        if (!eC) {
            p.color = dark; c.drawRect(px + TILE_PX - 2.8f, py, px + TILE_PX, py + TILE_PX, p)
            p.color = plank; c.drawRect(px + TILE_PX - 2.2f, py, px + TILE_PX - 0.6f, py + TILE_PX, p)
        }
    }
}
