package com.example.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.game.model.GameUiState
import com.example.game.model.HouseStyle
import com.example.game.model.InteriorContainer
import com.example.game.model.InteriorRoom
import com.example.game.model.MaxStatus
import com.example.game.model.RatEnemy
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Embedded 2D top-down cutaway house interior renderer (matching reference screenshot #1!).
 * Removes 3D entirely: keeps the zoomed-in exterior world visible around thick dark cutaway walls,
 * displays 2 connected rooms separated by an interior doorway, and styles floors/furniture across
 * 5 distinct architectural house variants.
 */
fun DrawScope.drawCutaway2DInterior(
    state: GameUiState,
    room: InteriorRoom,
    pulse: Float,
    eqVisual: HeroEquipmentVisual,
) {
    // Frame dimensions scaled harmoniously inside the widescreen landscape viewport
    val maxBoxW = size.width * 0.68f
    val maxBoxH = size.height * 0.64f
    val cell = minOf(maxBoxW / room.width.toFloat(), maxBoxH / room.height.toFloat()).roundToInt().toFloat().coerceAtLeast(24f)
    val boxW = room.width * cell
    val boxH = room.height * cell
    val left = ((size.width - boxW) / 2f).roundToInt().toFloat()
    val top = ((size.height - boxH) / 2f + size.height * 0.02f).roundToInt().toFloat()
    val wallThick = (cell * 0.24f).coerceIn(7f, 16f)

    // Soft cast drop shadow from the cutaway building onto the zoomed exterior world
    drawRect(
        color = Color(0x9A0D0E0C),
        topLeft = Offset(left - wallThick + 6f, top - wallThick + 8f),
        size = Size(boxW + wallThick * 2f + 10f, boxH + wallThick * 2f + 12f),
    )

    // Thick dark charcoal cutaway outer frame (Foto 1 signature look!)
    val outerWall = Color(0xFF171916)
    drawRect(
        color = outerWall,
        topLeft = Offset(left - wallThick, top - wallThick),
        size = Size(boxW + wallThick * 2f, boxH + wallThick * 2f),
    )
    // Subtle dark-slate inner wall band along the back (top) wall for depth
    val backBandH = cell * 0.72f
    drawRect(
        color = Color(room.wallColorHex).copy(red = (Color(room.wallColorHex).red * 0.58f), green = (Color(room.wallColorHex).green * 0.58f), blue = (Color(room.wallColorHex).blue * 0.58f)),
        topLeft = Offset(left, top),
        size = Size(boxW, backBandH),
    )

    // ==================== 2 DISTINCT ROOMS FLOORING ====================
    val divPx = left + room.dividerX * cell
    val floor1 = Color(room.floorColorHex)
    val floor2 = Color(room.floor2ColorHex)

    // Room 1 (Left) floor
    drawStyledFloor(room.style, left, top + backBandH, divPx - left, boxH - backBandH, cell, floor1, isSecondaryRoom = false)
    // Room 2 (Right) floor
    drawStyledFloor(room.style, divPx, top + backBandH, (left + boxW) - divPx, boxH - backBandH, cell, floor2, isSecondaryRoom = true)

    // Interior grime, blood scuffs & worn doorway threshold details
    drawRect(Color(0x28000000), Offset(left, top + backBandH), Size(boxW, cell * 0.25f))
    if (room.isMaxHouse) {
        // Scratches and dirt in Max's house
        drawOval(Color(0x3B66221F), Offset(left + 6.4f * cell, top + 3.0f * cell), Size(cell * 1.4f, cell * 0.8f))
    }

    // Back wall environmental props (dark doorway silhouette / posters / vents matching Foto 1!)
    drawBackWallProps(room.style, left, top, boxW, backBandH, cell)

    // Interior dividing wall separating Room 1 & Room 2 with a real walkable doorway opening!
    val intWallW = (cell * 0.22f).coerceIn(6f, 13f)
    val gapTopY = top + room.doorGapTop * cell
    val gapBotY = top + room.doorGapBottom * cell
    // Upper segment
    drawRect(outerWall, Offset(divPx - intWallW / 2f, top), Size(intWallW, gapTopY - top))
    // Lower segment
    drawRect(outerWall, Offset(divPx - intWallW / 2f, gapBotY), Size(intWallW, (top + boxH) - gapBotY))
    // Wooden/metal doorway threshold mat connecting Room 1 & Room 2
    drawRect(Color(0xFF6B5B4B), Offset(divPx - intWallW * 0.8f, gapTopY), Size(intWallW * 1.6f, gapBotY - gapTopY))
    drawRect(Color(0xFF3A3027), Offset(divPx - intWallW * 0.8f, gapTopY), Size(intWallW * 1.6f, gapBotY - gapTopY), style = Stroke(1.5f))

    // Exit door cutout at bottom of Room 1 with glowing green step mat
    val exCenter = left + room.exitX * cell
    val exitW = cell * 1.35f
    drawRect(Color(0xFF323632), Offset(exCenter - exitW / 2f, top + boxH - 2f), Size(exitW, wallThick + 4f))
    val exitPulse = 0.42f + abs(sin(pulse * Math.PI)).toFloat() * 0.35f
    drawRect(Color(0xFF8BE83C).copy(alpha = exitPulse), Offset(exCenter - exitW * 0.38f, top + boxH - cell * 0.22f), Size(exitW * 0.76f, cell * 0.22f))

    // Subtle decorative furniture matching each of the 5 HouseStyles
    drawStyleFurniture(room.style, left, top, cell, backBandH)

    // ==================== LOOTABLE CONTAINERS (WITH GLOW & ITEMS) ====================
    for (c in room.containers) {
        val dist = hypot(c.x - state.interiorX, c.y - state.interiorY)
        val inRange = dist < 2.2f && (!c.looted || (c.kind == "radio" && !state.radioVisited))
        drawInteriorContainer(c, left + c.x * cell, top + c.y * cell, cell, pulse, inRange)
    }

    // ==================== MAX (IN RESCUE HOUSE OR FOLLOWING) ====================
    val maxDir = resolveSpriteDir(state.interiorX - 7.5f, state.interiorY - 2.6f, SpriteDir.FRONT)
    if (room.isMaxHouse && state.maxStatus != MaxStatus.FOLLOWING) {
        drawDetailedPixelMax(
            cx = left + 7.5f * cell,
            cy = top + 2.6f * cell,
            tileSize = cell * 0.96f,
            walkAnim = pulse * 6f,
            moving = false,
            pulse = pulse,
            dir = maxDir,
            alert = room.rats.isNotEmpty(),
        )
    } else if (state.maxStatus == MaxStatus.FOLLOWING) {
        val mx = (state.interiorX - state.playerFacingX * 0.85f).coerceIn(0.8f, room.width - 0.8f)
        val my = (state.interiorY - state.playerFacingY * 0.45f + 0.35f).coerceIn(1.1f, room.height - 0.6f)
        drawDetailedPixelMax(
            cx = left + mx * cell,
            cy = top + my * cell,
            tileSize = cell * 0.92f,
            walkAnim = state.walkAnimTime,
            moving = state.playerMoving,
            pulse = pulse,
            dir = maxDir,
            alert = state.maxAlertText != null,
        )
    }

    // ==================== MUTATED RATS ====================
    for (rat in room.rats) {
        drawPixelRat(rat, left + rat.x * cell, top + rat.y * cell, cell, pulse)
    }

    // ==================== HERO SPRITE ====================
    val heroDir = resolveSpriteDir(state.playerFacingX, state.playerFacingY, SpriteDir.BACK)
    drawDetailedPixelHero(
        cx = left + state.interiorX * cell,
        cy = top + state.interiorY * cell,
        tileSize = cell * 1.02f,
        walkAnim = state.walkAnimTime,
        moving = state.playerMoving,
        isSprinting = state.isSprinting,
        pulse = pulse,
        dir = heroDir,
        eq = eqVisual,
    )

    // Subtle crisp inner highlight along cutaway rim
    drawRect(
        color = Color(0xFF3E423B),
        topLeft = Offset(left - wallThick, top - wallThick),
        size = Size(boxW + wallThick * 2f, boxH + wallThick * 2f),
        style = Stroke(width = 2f),
    )

    // Optional bright flashlight burst ring when scaring rats
    if (state.flashlightBurstAnim > 0f) {
        drawCircle(
            color = Color(0xFFFFEE96).copy(alpha = state.flashlightBurstAnim * 0.55f),
            radius = (1f - state.flashlightBurstAnim) * boxW * 0.6f + cell,
            center = Offset(left + state.interiorX * cell, top + state.interiorY * cell),
        )
    }
}

private fun DrawScope.drawStyledFloor(
    style: HouseStyle,
    x: Float, y: Float, w: Float, h: Float,
    cell: Float,
    base: Color,
    isSecondaryRoom: Boolean,
) {
    drawRect(base, Offset(x, y), Size(w, h))
    val dark = base.copy(red = base.red * 0.72f, green = base.green * 0.72f, blue = base.blue * 0.72f)
    val hi = base.copy(red = (base.red * 1.15f).coerceAtMost(1f), green = (base.green * 1.15f).coerceAtMost(1f), blue = (base.blue * 1.15f).coerceAtMost(1f))

    when (style) {
        HouseStyle.RESIDENCIAL -> {
            // Warm wooden floorboards with staggered plank joints
            val plankH = cell * 0.28f
            var py = y
            var row = 0
            while (py < y + h) {
                drawLine(dark, Offset(x, py), Offset(x + w, py), strokeWidth = 1.4f)
                val step = cell * 1.25f
                var px = x + if (row % 2 == 0) step * 0.4f else step * 0.85f
                while (px < x + w) {
                    drawLine(dark.copy(alpha = 0.6f), Offset(px, py), Offset(px, minOf(py + plankH, y + h)), strokeWidth = 1.1f)
                    px += step
                }
                py += plankH
                row++
            }
            if (isSecondaryRoom) {
                // Faded woven rug in bedroom
                drawRect(Color(0xFF5A3430), Offset(x + w * 0.2f, y + h * 0.34f), Size(w * 0.56f, h * 0.42f))
                drawRect(Color(0xFF8C624A), Offset(x + w * 0.24f, y + h * 0.39f), Size(w * 0.48f, h * 0.32f), style = Stroke(2f))
            }
        }
        HouseStyle.RADIO_OFICINA, HouseStyle.TIENDA_GASOLINERA -> {
            // Classic grid-tiled slate/linoleum floor matching Foto 1!
            val tileSz = cell * 0.55f
            var gy = y
            var r = 0
            while (gy < y + h) {
                var gx = x
                var c = 0
                while (gx < x + w) {
                    val checker = (r + c) % 2 == 0
                    val col = if (style == HouseStyle.TIENDA_GASOLINERA) {
                        if (checker) base else hi.copy(alpha = 0.88f)
                    } else {
                        if (checker) base else dark.copy(alpha = 0.85f)
                    }
                    val tw = minOf(tileSz, x + w - gx)
                    val th = minOf(tileSz, y + h - gy)
                    drawRect(col, Offset(gx, gy), Size(tw, th))
                    drawRect(Color(0xFF212420).copy(alpha = 0.55f), Offset(gx, gy), Size(tw, th), style = Stroke(1f))
                    gx += tileSz
                    c++
                }
                gy += tileSz
                r++
            }
        }
        HouseStyle.CLINICA_GRANJA -> {
            // Worn ceramic squares with subtle olive/medical flecks
            val tileSz = cell * 0.65f
            var gy = y
            while (gy < y + h) {
                var gx = x
                while (gx < x + w) {
                    val tw = minOf(tileSz, x + w - gx)
                    val th = minOf(tileSz, y + h - gy)
                    drawRect(Color(0xFF202422).copy(alpha = 0.45f), Offset(gx, gy), Size(tw, th), style = Stroke(1.3f))
                    gx += tileSz
                }
                gy += tileSz
            }
        }
        HouseStyle.ALMACEN_BUNKER -> {
            // Heavy riveted concrete slabs with yellow caution strip along dividing doorway
            val slab = cell * 1.15f
            var gy = y
            while (gy < y + h) {
                var gx = x
                while (gx < x + w) {
                    val tw = minOf(slab, x + w - gx)
                    val th = minOf(slab, y + h - gy)
                    drawRect(dark, Offset(gx, gy), Size(tw, th), style = Stroke(2f))
                    drawCircle(dark, 1.8f, Offset(gx + 5f, gy + 5f))
                    gx += slab
                }
                gy += slab
            }
            if (!isSecondaryRoom) {
                drawRect(Color(0x66C9A230), Offset(x + w - cell * 0.4f, y + h * 0.2f), Size(cell * 0.16f, h * 0.6f))
            }
        }
        HouseStyle.COMISARIA -> {
            // Cool precinct checkerboard stone floor + subtle blue divider strip
            val tileSz = cell * 0.6f
            var gy = y
            var r = 0
            while (gy < y + h) {
                var gx = x
                var c = 0
                while (gx < x + w) {
                    val col = if ((r + c) % 2 == 0) base else dark.copy(alpha = 0.88f)
                    val tw = minOf(tileSz, x + w - gx)
                    val th = minOf(tileSz, y + h - gy)
                    drawRect(col, Offset(gx, gy), Size(tw, th))
                    drawRect(Color(0xFF1D242B).copy(alpha = 0.55f), Offset(gx, gy), Size(tw, th), style = Stroke(1f))
                    gx += tileSz
                    c++
                }
                gy += tileSz
                r++
            }
            if (isSecondaryRoom) {
                // Holding cell floor bar shadow
                for (i in 0..3) {
                    drawLine(Color(0x38000000), Offset(x + w * 0.15f + i * cell * 0.7f, y), Offset(x + w * 0.15f + i * cell * 0.7f, y + h), strokeWidth = 2.5f)
                }
            }
        }
        HouseStyle.TALLER_MECANICO -> {
            // Oil-stained garage concrete with yellow bay markings
            val slab = cell * 1.1f
            var gy = y
            while (gy < y + h) {
                var gx = x
                while (gx < x + w) {
                    val tw = minOf(slab, x + w - gx)
                    val th = minOf(slab, y + h - gy)
                    drawRect(dark.copy(alpha = 0.75f), Offset(gx, gy), Size(tw, th), style = Stroke(1.8f))
                    gx += slab
                }
                gy += slab
            }
            if (!isSecondaryRoom) {
                drawOval(Color(0x55181512), Offset(x + w * 0.25f, y + h * 0.35f), Size(w * 0.52f, h * 0.35f))
                drawRect(Color(0x88C79B2A), Offset(x + w * 0.12f, y + h * 0.18f), Size(w * 0.72f, 4f))
                drawRect(Color(0x88C79B2A), Offset(x + w * 0.12f, y + h * 0.80f), Size(w * 0.72f, 4f))
            }
        }
        HouseStyle.FARMACIA -> {
            // Clean pale-sage pharmacy tiles with worn scuffs
            val tileSz = cell * 0.52f
            var gy = y
            var r = 0
            while (gy < y + h) {
                var gx = x
                var c = 0
                while (gx < x + w) {
                    val col = if ((r + c) % 2 == 0) base else hi.copy(alpha = 0.9f)
                    val tw = minOf(tileSz, x + w - gx)
                    val th = minOf(tileSz, y + h - gy)
                    drawRect(col, Offset(gx, gy), Size(tw, th))
                    drawRect(Color(0xFF28382F).copy(alpha = 0.35f), Offset(gx, gy), Size(tw, th), style = Stroke(1f))
                    gx += tileSz
                    c++
                }
                gy += tileSz
                r++
            }
        }
        HouseStyle.CABANA_BOSQUE -> {
            // Rustic dark pine timber planks + braided cabin rug
            val plankH = cell * 0.30f
            var py = y
            var row = 0
            while (py < y + h) {
                drawLine(Color(0xFF281C13), Offset(x, py), Offset(x + w, py), strokeWidth = 1.6f)
                val step = cell * 1.15f
                var px = x + if (row % 2 == 0) step * 0.35f else step * 0.78f
                while (px < x + w) {
                    drawLine(dark.copy(alpha = 0.7f), Offset(px, py), Offset(px, minOf(py + plankH, y + h)), strokeWidth = 1.2f)
                    px += step
                }
                py += plankH
                row++
            }
            if (isSecondaryRoom) {
                drawRect(Color(0xFF4F5C3B), Offset(x + w * 0.18f, y + h * 0.28f), Size(w * 0.62f, h * 0.44f))
                drawRect(Color(0xFF7D6B48), Offset(x + w * 0.23f, y + h * 0.34f), Size(w * 0.52f, h * 0.32f), style = Stroke(2.2f))
            }
        }
    }
}

private fun DrawScope.drawBackWallProps(style: HouseStyle, left: Float, top: Float, boxW: Float, backBandH: Float, cell: Float) {
    // Dark recessed doorway/vent silhouette matching Foto 1
    drawRect(Color(0xFF1E211E), Offset(left + boxW * 0.68f, top + backBandH * 0.12f), Size(cell * 0.9f, backBandH * 0.88f))
    when (style) {
        HouseStyle.RADIO_OFICINA, HouseStyle.ALMACEN_BUNKER -> {
            drawRect(Color(0xFF424A46), Offset(left + boxW * 0.28f, top + backBandH * 0.2f), Size(cell * 0.95f, backBandH * 0.56f))
            drawRect(Color(0xFF9E8A58), Offset(left + boxW * 0.30f, top + backBandH * 0.28f), Size(cell * 0.26f, backBandH * 0.28f))
            drawRect(Color(0xFF8C3B34), Offset(left + boxW * 0.34f, top + backBandH * 0.32f), Size(cell * 0.22f, backBandH * 0.22f))
        }
        HouseStyle.CLINICA_GRANJA -> {
            val cx = left + boxW * 0.24f
            val cy = top + backBandH * 0.48f
            drawRect(Color(0xFF9C3832), Offset(cx - cell * 0.08f, cy - cell * 0.22f), Size(cell * 0.16f, cell * 0.44f))
            drawRect(Color(0xFF9C3832), Offset(cx - cell * 0.22f, cy - cell * 0.08f), Size(cell * 0.44f, cell * 0.16f))
        }
        HouseStyle.FARMACIA -> {
            val cx = left + boxW * 0.24f
            val cy = top + backBandH * 0.48f
            drawRect(Color(0xFF339960), Offset(cx - cell * 0.08f, cy - cell * 0.22f), Size(cell * 0.16f, cell * 0.44f))
            drawRect(Color(0xFF339960), Offset(cx - cell * 0.22f, cy - cell * 0.08f), Size(cell * 0.44f, cell * 0.16f))
        }
        HouseStyle.COMISARIA -> {
            // Wanted / precinct bulletin board
            drawRect(Color(0xFF30445E), Offset(left + boxW * 0.22f, top + backBandH * 0.18f), Size(cell * 1.4f, backBandH * 0.62f))
            drawRect(Color(0xFFD6C89E), Offset(left + boxW * 0.24f, top + backBandH * 0.26f), Size(cell * 0.3f, backBandH * 0.36f))
            drawRect(Color(0xFFD6C89E), Offset(left + boxW * 0.30f, top + backBandH * 0.26f), Size(cell * 0.3f, backBandH * 0.36f))
        }
        HouseStyle.TALLER_MECANICO -> {
            // Tool pegboard on back wall
            drawRect(Color(0xFF3B3632), Offset(left + boxW * 0.18f, top + backBandH * 0.20f), Size(cell * 1.5f, backBandH * 0.58f))
            for (t in 0..4) {
                drawRect(Color(0xFF8C9296), Offset(left + boxW * (0.20f + t * 0.025f), top + backBandH * 0.28f), Size(4f, backBandH * 0.38f))
            }
        }
        HouseStyle.CABANA_BOSQUE -> {
            // Stone hearth fireplace silhouette
            drawRect(Color(0xFF56524B), Offset(left + boxW * 0.20f, top + backBandH * 0.10f), Size(cell * 1.25f, backBandH * 0.90f))
            drawRect(Color(0xFF211B16), Offset(left + boxW * 0.23f, top + backBandH * 0.34f), Size(cell * 0.72f, backBandH * 0.66f))
            drawCircle(Color(0x88D96B29), cell * 0.16f, Offset(left + boxW * 0.265f, top + backBandH * 0.74f))
        }
        else -> Unit
    }
}

private fun DrawScope.drawStyleFurniture(style: HouseStyle, left: Float, top: Float, cell: Float, backBandH: Float) {
    val outline = Color(0xFF141513)
    when (style) {
        HouseStyle.RESIDENCIAL -> {
            val bx = left + 7.2f * cell
            val by = top + 4.9f * cell
            drawRect(outline, Offset(bx, by), Size(cell * 2.1f, cell * 1.3f))
            drawRect(Color(0xFF523E30), Offset(bx + 2f, by + 2f), Size(cell * 2.0f, cell * 1.2f))
            drawRect(Color(0xFF6B5B4B), Offset(bx + cell * 0.12f, by + cell * 0.15f), Size(cell * 0.55f, cell * 0.9f))
            drawRect(Color(0xFF4F5E51), Offset(bx + cell * 0.72f, by + cell * 0.1f), Size(cell * 1.22f, cell * 1.0f))
        }
        HouseStyle.TIENDA_GASOLINERA -> {
            val cx = left + 2.8f * cell
            val cy = top + 3.2f * cell
            drawRect(outline, Offset(cx, cy), Size(cell * 1.4f, cell * 0.65f))
            drawRect(Color(0xFF4B4742), Offset(cx + 2f, cy + 2f), Size(cell * 1.4f - 4f, cell * 0.65f - 4f))
            drawRect(Color(0xFF282623), Offset(cx + cell * 0.9f, cy + cell * 0.14f), Size(cell * 0.34f, cell * 0.34f))
        }
        HouseStyle.RADIO_OFICINA -> {
            for (i in 0..1) {
                val fx = left + (3.0f + i * 0.85f) * cell
                drawRect(outline, Offset(fx, top + backBandH - cell * 0.1f), Size(cell * 0.75f, cell * 0.65f))
                drawRect(Color(0xFF3E4543), Offset(fx + 2f, top + backBandH), Size(cell * 0.75f - 4f, cell * 0.55f))
            }
        }
        HouseStyle.CLINICA_GRANJA -> {
            drawRoundRect(outline, Offset(left + 7.2f * cell, top + 4.8f * cell), Size(cell * 1.8f, cell * 0.95f), CornerRadius(5f))
            drawRoundRect(Color(0xFF7D857E), Offset(left + 7.3f * cell, top + 4.9f * cell), Size(cell * 1.6f, cell * 0.75f), CornerRadius(4f))
        }
        HouseStyle.ALMACEN_BUNKER -> {
            drawCircle(outline, cell * 0.36f, Offset(left + 0.9f * cell, top + 5.6f * cell))
            drawCircle(Color(0xFF755D28), cell * 0.30f, Offset(left + 0.9f * cell, top + 5.6f * cell))
            drawCircle(outline, cell * 0.36f, Offset(left + 1.55f * cell, top + 5.8f * cell))
            drawCircle(Color(0xFF4C524B), cell * 0.30f, Offset(left + 1.55f * cell, top + 5.8f * cell))
        }
        HouseStyle.COMISARIA -> {
            // Front reception desk + steel holding bars in Room 2
            val dx = left + 2.4f * cell
            val dy = top + 3.0f * cell
            drawRect(outline, Offset(dx, dy), Size(cell * 1.6f, cell * 0.65f))
            drawRect(Color(0xFF3F4C5A), Offset(dx + 2f, dy + 2f), Size(cell * 1.6f - 4f, cell * 0.65f - 4f))
            for (b in 0..4) {
                drawRect(Color(0xFF23272B), Offset(left + (6.6f + b * 0.65f) * cell, top + 4.8f * cell), Size(5f, cell * 1.8f))
            }
            drawRect(Color(0xFF23272B), Offset(left + 6.5f * cell, top + 4.8f * cell), Size(cell * 2.8f, 6f))
        }
        HouseStyle.TALLER_MECANICO -> {
            // Heavy workbench + stacked spare tires
            val wx = left + 6.9f * cell
            val wy = top + 5.0f * cell
            drawRect(outline, Offset(wx, wy), Size(cell * 2.1f, cell * 0.78f))
            drawRect(Color(0xFF634832), Offset(wx + 2f, wy + 2f), Size(cell * 2.1f - 4f, cell * 0.78f - 4f))
            drawCircle(Color(0xFF1E1D1B), cell * 0.38f, Offset(left + 0.9f * cell, top + 5.5f * cell))
            drawCircle(Color(0xFF4A4742), cell * 0.16f, Offset(left + 0.9f * cell, top + 5.5f * cell))
            drawCircle(Color(0xFF1E1D1B), cell * 0.36f, Offset(left + 1.55f * cell, top + 5.8f * cell))
            drawCircle(Color(0xFF4A4742), cell * 0.15f, Offset(left + 1.55f * cell, top + 5.8f * cell))
        }
        HouseStyle.FARMACIA -> {
            // Green-accented dispensary counter
            val cx = left + 2.5f * cell
            val cy = top + 3.0f * cell
            drawRect(outline, Offset(cx, cy), Size(cell * 1.6f, cell * 0.65f))
            drawRect(Color(0xFF4A785F), Offset(cx + 2f, cy + 2f), Size(cell * 1.6f - 4f, cell * 0.65f - 4f))
            drawRect(Color(0xFFD6E0D6), Offset(cx + cell * 0.2f, cy + cell * 0.16f), Size(cell * 1.2f, cell * 0.32f))
        }
        HouseStyle.CABANA_BOSQUE -> {
            // Log bunk bed & firewood stack
            val bx = left + 7.2f * cell
            val by = top + 4.9f * cell
            drawRect(outline, Offset(bx, by), Size(cell * 2.0f, cell * 1.2f))
            drawRect(Color(0xFF5A3D28), Offset(bx + 2f, by + 2f), Size(cell * 1.9f, cell * 1.1f))
            drawRect(Color(0xFF7D6B54), Offset(bx + cell * 0.12f, by + cell * 0.14f), Size(cell * 0.5f, cell * 0.85f))
            drawRect(Color(0xFF6B3C2F), Offset(bx + cell * 0.68f, by + cell * 0.1f), Size(cell * 1.16f, cell * 0.92f))
            drawCircle(Color(0xFF4E3824), cell * 0.24f, Offset(left + 0.9f * cell, top + 5.7f * cell))
            drawCircle(Color(0xFF7A5D41), cell * 0.18f, Offset(left + 1.35f * cell, top + 5.7f * cell))
        }
    }
}

private fun DrawScope.drawInteriorContainer(
    c: InteriorContainer,
    cx: Float, cy: Float,
    cell: Float,
    pulse: Float,
    inRange: Boolean,
) {
    val outline = Color(0xFF141614)
    val w = cell * 1.15f
    val h = cell * 0.78f
    val left = cx - w / 2f
    val top = cy - h / 2f

    val bodyColor = when (c.kind) {
        "radio" -> Color(0xFF3E4E42)
        "medkit" -> Color(0xFF8C3630)
        "crate" -> Color(0xFF6B533B)
        "shelf" -> Color(0xFF3D403D)
        else -> Color(0xFF5A4E42)
    }

    // Soft loot highlight ring if unlooted & player nearby
    if (inRange) {
        val a = 0.25f + abs(sin(pulse * Math.PI)).toFloat() * 0.35f
        drawRoundRect(
            color = Color(0xFFFFDE63).copy(alpha = a),
            topLeft = Offset(left - 5f, top - 5f),
            size = Size(w + 10f, h + 10f),
            cornerRadius = CornerRadius(6f),
            style = Stroke(width = 3f),
        )
    }

    drawRect(Color(0x55000000), Offset(left + 3f, top + 5f), Size(w, h))
    drawRect(outline, Offset(left, top), Size(w, h))
    drawRect(bodyColor, Offset(left + 2f, top + 2f), Size(w - 4f, h - 4f))

    if (c.kind == "radio") {
        drawRect(Color(0xFF8AE83C).copy(alpha = 0.55f + pulse * 0.35f), Offset(left + 8f, top + 8f), Size(w * 0.36f, h * 0.36f))
    } else if (c.kind == "medkit") {
        drawRect(Color.White, Offset(cx - 3f, top + 6f), Size(6f, h - 12f))
        drawRect(Color.White, Offset(left + 10f, cy - 3f), Size(w - 20f, 6f))
    } else {
        drawLine(Color(0xFF282623), Offset(left + 4f, cy), Offset(left + w - 4f, cy), strokeWidth = 2f)
    }

    // Gleaming floor/top loot icon indicator if container still has items (Foto 1 exact detail!)
    if (!c.looted && c.items.isNotEmpty()) {
        val glow = 0.55f + abs(sin(pulse * Math.PI)).toFloat() * 0.45f
        drawCircle(Color(0xFFFFFFFF).copy(alpha = glow), cell * 0.14f, Offset(cx + w * 0.25f, top + h * 0.2f))
        drawCircle(if (c.isRadioactive) Color(0xFF9EE83B) else Color(0xFFFFDE63), cell * 0.08f, Offset(cx + w * 0.25f, top + h * 0.2f))
    }
}

private fun DrawScope.drawPixelRat(rat: RatEnemy, cx: Float, cy: Float, cell: Float, pulse: Float) {
    val body = if (rat.hitFlash > 0f) Color.White else Color(0xFF5A524C)
    val bob = sin(pulse * 12f + rat.x).toFloat() * 2.5f
    drawOval(Color(0x55000000), Offset(cx - cell * 0.26f, cy + cell * 0.05f), Size(cell * 0.52f, cell * 0.2f))
    drawOval(Color(0xFF181614), Offset(cx - cell * 0.26f, cy - cell * 0.14f + bob), Size(cell * 0.52f, cell * 0.28f))
    drawOval(body, Offset(cx - cell * 0.22f, cy - cell * 0.11f + bob), Size(cell * 0.44f, cell * 0.22f))
    drawCircle(Color(0xFFE5484D), cell * 0.045f, Offset(cx + cell * 0.12f, cy - cell * 0.04f + bob))
    // Tiny HP bar above rat
    val pct = (rat.hp.toFloat() / rat.maxHp).coerceIn(0f, 1f)
    drawRect(Color(0xAA000000), Offset(cx - cell * 0.24f, cy - cell * 0.30f), Size(cell * 0.48f, 5f))
    drawRect(Color(0xFFE5484D), Offset(cx - cell * 0.24f, cy - cell * 0.30f), Size(cell * 0.48f * pct, 5f))
}
