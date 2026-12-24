package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.example.game.model.EquipSlot
import com.example.game.model.GameUiState
import com.example.game.model.InteriorContainer
import com.example.game.model.InteriorRoom
import com.example.game.model.MaxStatus
import com.example.game.model.RatEnemy
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

/**
 * Richly decorated interactive first-person 3D interior room viewer in pure Jetpack Compose Canvas.
 * Supports:
 * - Horizontal drag anywhere on screen to look around smoothly
 * - Direct tap to interact with the nearest container/rat/Max collar/door
 * - Peeling plaster walls, brick cracks, wainscoting, boarded windows with amber sunbeam light shafts
 * - Swaying ceiling lamp, corner cobwebs, rugs, scattered papers/rubble, framed posters & rad signs
 * - Detailed multi-part furniture (radio console, shelves with jars, dining table, medical box, crates)
 * - First-person held weapon viewmodel (Palo, Cuchillo, Bate)
 */
@Composable
fun Interior3DCanvas(
    state: GameUiState,
    room: InteriorRoom,
    onDragTurn: (Float) -> Unit = {},
    onTapInteract: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "interior_anim")
    val flicker by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "flicker",
    )

    val equippedWeaponId = state.equipped[EquipSlot.WEAPON]
        ?.let { uid -> state.inventory.find { it.uid == uid }?.itemId }
        ?: "palo_madera"

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, dragAmount ->
                    onDragTurn(dragAmount * 0.0055f)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { onTapInteract() }
            }
    ) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.50f
        val fov = 1.15f // Wide horizontal landscape FOV!
        val rays = 96
        val sliceW = w / rays

        val baseWall = Color(room.wallColorHex)
        val baseFloor = Color(room.floorColorHex)
        val ceilDark = Color(0xFF171411)
        val ceilMid = baseWall.copy(red = baseWall.red * 0.55f, green = baseWall.green * 0.55f, blue = baseWall.blue * 0.55f)

        // Ceiling with exposed wooden beams
        drawRect(
            brush = Brush.verticalGradient(listOf(ceilDark, ceilMid), startY = 0f, endY = horizonY),
            size = Size(w, horizonY),
        )
        for (b in 0..3) {
            val by = horizonY * (0.14f + b * 0.22f)
            drawRect(Color(0x38120E0A), Offset(0f, by), Size(w, 8f))
        }

        // Floor with perspective plank stripes
        drawRect(
            brush = Brush.verticalGradient(listOf(baseFloor.copy(alpha = 0.72f), Color(0xFF14110D)), startY = horizonY, endY = h),
            topLeft = Offset(0f, horizonY),
            size = Size(w, h - horizonY),
        )
        for (p in 1..6) {
            val py = horizonY + (h - horizonY) * (p * p / 36f)
            drawLine(Color(0x40120E0A), Offset(0f, py), Offset(w, py), 2f)
        }
        // Perspective radial wood floorboards converging at horizon
        for (i in -5..5) {
            val topX = w * 0.5f + i * 28f
            val botX = w * 0.5f + i * 195f
            drawLine(Color(0x33120D08), Offset(topX, horizonY), Offset(botX, h), 2f)
        }

        // Raycast room walls with peeling stucco, brick cracks, wainscoting, windows & exit door!
        for (i in 0 until rays) {
            val rayAngle = state.interiorAngle - fov / 2f + (i.toFloat() / rays) * fov
            val cosA = cos(rayAngle)
            val sinA = sin(rayAngle)

            var dist = 20f
            var hitSide = 0
            var hitDoor = false
            var hitWindow = false
            var hitPoster = false
            var hitCoord = 0f

            // West wall (x = 0)
            if (cosA < -0.001f) {
                val t = (0f - state.interiorX) / cosA
                val hy = state.interiorY + t * sinA
                if (t > 0.05f && t < dist && hy in 0f..room.height.toFloat()) {
                    dist = t; hitSide = 1; hitCoord = hy
                    hitWindow = hy in 2.6f..4.2f
                }
            }
            // East wall (x = width)
            if (cosA > 0.001f) {
                val t = (room.width - state.interiorX) / cosA
                val hy = state.interiorY + t * sinA
                if (t > 0.05f && t < dist && hy in 0f..room.height.toFloat()) {
                    dist = t; hitSide = 1; hitCoord = hy
                    hitPoster = hy in 2.8f..3.9f
                }
            }
            // North wall (y = 0)
            if (sinA < -0.001f) {
                val t = (0f - state.interiorY) / sinA
                val hx = state.interiorX + t * cosA
                if (t > 0.05f && t < dist && hx in 0f..room.width.toFloat()) {
                    dist = t; hitSide = 0; hitCoord = hx
                    hitWindow = hx in 1.2f..2.2f || hx in 4.8f..5.8f
                }
            }
            // South wall (y = height) — exit door back to 2D!
            if (sinA > 0.001f) {
                val t = (room.height - state.interiorY) / sinA
                val hx = state.interiorX + t * cosA
                if (t > 0.05f && t < dist && hx in 0f..room.width.toFloat()) {
                    dist = t; hitSide = 2; hitCoord = hx
                    hitDoor = hx in (room.width / 2f - 0.72f)..(room.width / 2f + 0.72f)
                }
            }

            val corrected = (dist * cos(rayAngle - state.interiorAngle)).coerceAtLeast(0.25f)
            val wallH = (h * 0.96f / corrected).coerceAtMost(h * 1.5f)
            val topY = horizonY - wallH / 2f

            val shade = (1f / (1f + corrected * 0.2f)).coerceIn(0.26f, 1f) * (if (hitSide == 1) 0.84f else 1f)
            val panelStripe = if (((hitCoord * 3.5f).toInt() % 2) == 0) 0.93f else 1.0f
            val brickPatch = ((hitCoord * 2f).toInt() % 5 == 0)

            val wallCol = when {
                hitDoor -> Color(0xFF523522)
                brickPatch -> Color(
                    red = (0.52f * shade).coerceIn(0f, 1f),
                    green = (0.31f * shade).coerceIn(0f, 1f),
                    blue = (0.22f * shade).coerceIn(0f, 1f),
                )
                else -> Color(
                    red = (baseWall.red * shade * panelStripe).coerceIn(0f, 1f),
                    green = (baseWall.green * shade * panelStripe).coerceIn(0f, 1f),
                    blue = (baseWall.blue * shade * panelStripe).coerceIn(0f, 1f),
                )
            }
            drawRect(wallCol, Offset(i * sliceW, topY), Size(sliceW + 1.2f, wallH))

            // Wood wainscoting lower third & baseboard trim!
            if (!hitDoor) {
                drawRect(Color(0xFF3B2E22).copy(alpha = 0.65f * shade), Offset(i * sliceW, topY + wallH * 0.68f), Size(sliceW + 1.2f, wallH * 0.24f))
                drawRect(Color(0xFF1F1711).copy(alpha = 0.85f), Offset(i * sliceW, topY + wallH * 0.92f), Size(sliceW + 1.2f, wallH * 0.08f))
                // Crown molding ceiling trim
                drawRect(Color(0xFF1A1510).copy(alpha = 0.6f), Offset(i * sliceW, topY), Size(sliceW + 1.2f, wallH * 0.05f))
            } else {
                // Bright outdoor daylight seam around exit door!
                drawRect(Color(0xFF9EE83B).copy(alpha = 0.35f), Offset(i * sliceW, topY + wallH * 0.94f), Size(sliceW + 1.2f, wallH * 0.06f))
            }

            // Boarded dusty window looking out to warm Villa Seca sky!
            if (hitWindow) {
                val wy = topY + wallH * 0.22f
                val wh = wallH * 0.36f
                drawRect(Color(0xFFD6B982).copy(alpha = 0.72f * shade), Offset(i * sliceW, wy), Size(sliceW + 1.2f, wh))
                // Horizontal wooden boards nailed across window
                drawRect(Color(0xFF473322), Offset(i * sliceW, wy + wh * 0.28f), Size(sliceW + 1.2f, wh * 0.1f))
                drawRect(Color(0xFF473322), Offset(i * sliceW, wy + wh * 0.65f), Size(sliceW + 1.2f, wh * 0.1f))
            }

            // Hazard warning poster on East wall
            if (hitPoster) {
                val py = topY + wallH * 0.28f
                val ph = wallH * 0.24f
                drawRect(Color(0xFFE0B12B).copy(alpha = shade), Offset(i * sliceW, py), Size(sliceW + 1.2f, ph))
                drawRect(Color(0xFF1C1914), Offset(i * sliceW, py + ph * 0.4f), Size(sliceW + 1.2f, ph * 0.2f))
            }
        }

        // Swaying overhead hanging ceiling lamp casting warm pool!
        val lampSway = sin(flicker * 6.28f).toFloat() * 14f
        val lampX = w * 0.5f + lampSway
        drawLine(Color(0xFF2B251F), Offset(w * 0.5f, 0f), Offset(lampX, h * 0.18f), 4f)
        drawCircle(Color(0xFFFFD87A).copy(alpha = 0.22f), h * 0.24f, Offset(lampX, h * 0.2f))
        drawOval(Color(0xFF3E3A33), Offset(lampX - 28f, h * 0.16f), Size(56f, 18f))
        drawCircle(Color(0xFFFFF1BA), 9f, Offset(lampX, h * 0.21f))

        // Helper to project any 3D room object to screen space
        data class DrawableObj(val dist: Float, val draw: DrawScope.(Float, Float, Float) -> Unit)
        val objs = mutableListOf<DrawableObj>()

        fun project(ox: Float, oy: Float): Pair<Float, Float>? {
            val dx = ox - state.interiorX
            val dy = oy - state.interiorY
            val dist = hypot(dx, dy).coerceAtLeast(0.25f)
            var ang = atan2(dy, dx) - state.interiorAngle
            while (ang > Math.PI) ang -= (2 * Math.PI).toFloat()
            while (ang < -Math.PI) ang += (2 * Math.PI).toFloat()
            if (abs(ang) > fov * 0.72f) return null
            val screenX = w * 0.5f + (tan(ang.toDouble()).toFloat() / tan((fov / 2f).toDouble()).toFloat()) * (w * 0.5f)
            return dist to screenX
        }

        // Decorative static room props (rug, barrel, boxes, lamp, papers!) so EVERY house feels lived-in!
        val staticDecor = listOf(
            Triple(3.5f, 3.6f, "rug"),
            Triple(1.1f, 5.2f, "boxes"),
            Triple(5.9f, 5.0f, "barrel_wood"),
            Triple(2.4f, 4.7f, "papers"),
            Triple(4.8f, 4.4f, "chair"),
            Triple(1.2f, 1.1f, "cobweb_prop"),
        )
        for ((dx, dy, kind) in staticDecor) {
            val p = project(dx, dy) ?: continue
            val scale = (h * 0.36f / p.first).coerceIn(22f, h * 0.45f)
            val gy = horizonY + scale * 0.44f
            objs.add(DrawableObj(p.first + 0.3f) { _, _, _ -> drawDecorProp3D(kind, p.second, gy, scale) })
        }

        // Interactive Loot Containers (rich multi-part props!)
        for (c in room.containers) {
            val p = project(c.x, c.y) ?: continue
            val scale = (h * 0.46f / p.first).coerceIn(38f, h * 0.6f)
            val gy = horizonY + scale * 0.43f
            objs.add(DrawableObj(p.first) { _, _, _ -> drawRichContainer3D(c, p.second, gy, scale, flicker) })
        }

        // Max waiting inside Max's house!
        if (room.isMaxHouse && state.maxStatus != MaxStatus.FOLLOWING) {
            val p = project(3.5f, 2.0f)
            if (p != null) {
                val scale = (h * 0.46f / p.first).coerceIn(42f, h * 0.58f)
                val gy = horizonY + scale * 0.44f
                objs.add(DrawableObj(p.first) { _, _, _ -> drawDetailedMax3D(p.second, gy, scale, flicker) })
            }
        }

        // Giant cat-sized mutated rats!
        for (rat in room.rats) {
            val p = project(rat.x, rat.y) ?: continue
            val scale = (h * 0.44f / p.first).coerceIn(36f, h * 0.56f)
            val gy = horizonY + scale * 0.46f
            objs.add(DrawableObj(p.first) { _, _, _ -> drawDetailedRat3D(rat, p.second, gy, scale, flicker) })
        }

        objs.sortedByDescending { it.dist }.forEach { it.draw(this, 0f, 0f, 0f) }

        // Drifting dust motes illuminated by ceiling lamp / windows
        for (i in 0 until 20) {
            val mx = ((i * 89 + flicker * w * 0.25f) % w)
            val my = ((i * 61 + sin(flicker * 6.28f + i).toFloat() * 14f) % (h * 0.8f)) + h * 0.1f
            drawCircle(Color(0xFFFFECC0).copy(alpha = 0.26f), (i % 2 + 1.5f), Offset(mx, my))
        }

        // Dynamic Flashlight Beam!
        val hasProLight = state.equipped.values.any { uid -> state.inventory.find { it.uid == uid }?.itemId == "linterna_potente" }
        if (state.isFlashlightOn) {
            val beamRadius = (if (hasProLight) w * 0.72f else w * 0.44f) + sin(flicker * 6.28f) * 7f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0x88100D0A)),
                    center = Offset(w * 0.5f, horizonY),
                    radius = beamRadius,
                )
            )
        } else {
            drawRect(Color(0xAA0A0806))
        }

        // Flashlight burst flash when scaring rats!
        if (state.flashlightBurstAnim > 0f) {
            drawRect(Color(0xFFE8FFF8).copy(alpha = state.flashlightBurstAnim * 0.75f))
        }

        // First-person held weapon viewmodel in bottom-right!
        val swing = state.attackSwingAnim
        val handX = w * (0.76f - swing * 0.28f)
        val handY = h * (0.94f - swing * 0.18f)
        val tipX = w * (0.64f - swing * 0.34f)
        val tipY = h * (0.58f + swing * 0.04f)
        when (equippedWeaponId) {
            "cuchillo_cocina" -> {
                drawLine(Color(0xFF282421), Offset(handX, handY), Offset(handX - 24f, handY - 46f), 22f, cap = StrokeCap.Round)
                drawLine(Color(0xFFD5E0E6), Offset(handX - 22f, handY - 42f), Offset(tipX, tipY), 14f, cap = StrokeCap.Round)
            }
            "bate_beisbol" -> {
                drawLine(Color(0xFFCFA169), Offset(handX, handY), Offset(tipX, tipY), 28f, cap = StrokeCap.Round)
                drawLine(Color(0xFF4CAF50), Offset(handX, handY), Offset(handX - 28f, handY - 52f), 20f, cap = StrokeCap.Round)
            }
            else -> {
                drawLine(Color(0xFF7D5538), Offset(handX, handY), Offset(tipX, tipY), 22f, cap = StrokeCap.Round)
            }
        }

        // Corner cobwebs for extra spooky abandoned house atmosphere
        drawLine(Color(0x44DDD6C7), Offset(0f, 38f), Offset(56f, 0f), 1.5f)
        drawLine(Color(0x33DDD6C7), Offset(0f, 76f), Offset(98f, 0f), 1.5f)
        drawLine(Color(0x44DDD6C7), Offset(w, 38f), Offset(w - 56f, 0f), 1.5f)

        // Subtle interactive center reticle
        val retCol = if (state.contextualAction != null) Color(0xFF9EE83B) else Color(0x99F1EBDD)
        drawCircle(retCol, 9f, Offset(w * 0.5f, horizonY), style = Stroke(2.5f))
    }
}

private fun DrawScope.drawDecorProp3D(kind: String, cx: Float, bottomY: Float, scale: Float) {
    when (kind) {
        "rug" -> {
            drawOval(Color(0x668C3F2F), Offset(cx - scale * 0.9f, bottomY - scale * 0.14f), Size(scale * 1.8f, scale * 0.24f))
            drawOval(Color(0x44D9A648), Offset(cx - scale * 0.65f, bottomY - scale * 0.1f), Size(scale * 1.3f, scale * 0.15f))
        }
        "boxes" -> {
            drawRoundRect(Color(0xFF7A5B3E), Offset(cx - scale * 0.42f, bottomY - scale * 0.48f), Size(scale * 0.62f, scale * 0.48f), CornerRadius(4f))
            drawRoundRect(Color(0xFF5D442D), Offset(cx - scale * 0.14f, bottomY - scale * 0.78f), Size(scale * 0.46f, scale * 0.36f), CornerRadius(4f))
        }
        "barrel_wood" -> {
            drawRoundRect(Color(0xFF5A402A), Offset(cx - scale * 0.26f, bottomY - scale * 0.58f), Size(scale * 0.52f, scale * 0.58f), CornerRadius(8f))
            drawRect(Color(0xFF2E2720), Offset(cx - scale * 0.26f, bottomY - scale * 0.44f), Size(scale * 0.52f, scale * 0.08f))
        }
        "chair" -> {
            drawRect(Color(0xFF523925), Offset(cx - scale * 0.2f, bottomY - scale * 0.52f), Size(scale * 0.08f, scale * 0.52f))
            drawRect(Color(0xFF523925), Offset(cx + scale * 0.12f, bottomY - scale * 0.34f), Size(scale * 0.08f, scale * 0.34f))
            drawRect(Color(0xFF6B4C32), Offset(cx - scale * 0.22f, bottomY - scale * 0.34f), Size(scale * 0.44f, scale * 0.09f))
        }
        "papers" -> {
            drawRect(Color(0xCCCFC5AE), Offset(cx - scale * 0.28f, bottomY - 6f), Size(scale * 0.24f, 8f))
            drawRect(Color(0xAAE0D6BF), Offset(cx + scale * 0.06f, bottomY - 12f), Size(scale * 0.2f, 7f))
        }
        else -> Unit
    }
}

private fun DrawScope.drawRichContainer3D(
    c: InteriorContainer,
    cx: Float,
    bottomY: Float,
    scale: Float,
    flicker: Float,
) {
    val boxW = scale * 0.92f
    val boxH = scale * 0.78f
    val left = cx - boxW / 2f
    val top = bottomY - boxH

    // Ground shadow
    drawOval(Color(0x66000000), Offset(left - 8f, bottomY - 14f), Size(boxW + 16f, 26f))

    val mainCol = when (c.kind) {
        "medkit" -> Color(0xFFDCE4EA)
        "radio" -> Color(0xFF425444)
        "crate" -> Color(0xFF735E3F)
        "cabinet" -> Color(0xFF5E4735)
        "table" -> Color(0xFF6B4D35)
        else -> Color(0xFF5C4838)
    }

    when (c.kind) {
        "table" -> {
            // Wooden table with legs + rusty cans/bowl on top!
            drawRect(Color(0xFF422F1F), Offset(left + boxW * 0.08f, top + boxH * 0.42f), Size(boxW * 0.1f, boxH * 0.58f))
            drawRect(Color(0xFF422F1F), Offset(left + boxW * 0.82f, top + boxH * 0.42f), Size(boxW * 0.1f, boxH * 0.58f))
            drawRoundRect(mainCol, Offset(left, top + boxH * 0.34f), Size(boxW, boxH * 0.14f), CornerRadius(4f))
            // Cans/jars sitting on table
            drawRect(Color(0xFF4FB3FF), Offset(left + boxW * 0.25f, top + boxH * 0.16f), Size(boxW * 0.11f, boxH * 0.18f))
            drawRect(Color(0xFFE08C3E), Offset(left + boxW * 0.58f, top + boxH * 0.2f), Size(boxW * 0.14f, boxH * 0.14f))
        }
        "shelf" -> {
            // Tall shelf packed with bottles & boxes!
            drawRoundRect(mainCol, Offset(left, top), Size(boxW, boxH), CornerRadius(4f))
            drawRoundRect(Color(0xFF1A1612), Offset(left, top), Size(boxW, boxH), CornerRadius(4f), style = Stroke(3f))
            drawRect(Color(0xFF281F18), Offset(left + 6f, top + boxH * 0.12f), Size(boxW - 12f, boxH * 0.24f))
            drawRect(Color(0xFF281F18), Offset(left + 6f, top + boxH * 0.48f), Size(boxW - 12f, boxH * 0.24f))
            drawRect(Color(0xFF4FB3FF), Offset(left + boxW * 0.18f, top + boxH * 0.18f), Size(boxW * 0.12f, boxH * 0.18f))
            drawRect(Color(0xFFB54A38), Offset(left + boxW * 0.44f, top + boxH * 0.2f), Size(boxW * 0.24f, boxH * 0.16f))
            drawRect(Color(0xFF6B8F4C), Offset(left + boxW * 0.28f, top + boxH * 0.54f), Size(boxW * 0.28f, boxH * 0.18f))
        }
        "radio" -> {
            // Detailed radio console with phosphor green screen, dials & tall antenna!
            drawLine(Color(0xFF9AA3A8), Offset(cx + boxW * 0.34f, top), Offset(cx + boxW * 0.38f, top - boxH * 0.55f), 4f)
            drawRoundRect(mainCol, Offset(left, top), Size(boxW, boxH), CornerRadius(8f))
            drawRoundRect(Color(0xFF1A1F1A), Offset(left, top), Size(boxW, boxH), CornerRadius(8f), style = Stroke(3f))
            drawRect(Color(0xFF112114), Offset(left + boxW * 0.12f, top + boxH * 0.16f), Size(boxW * 0.76f, boxH * 0.34f))
            val waveY = top + boxH * 0.33f
            drawLine(Color(0xFF9EE83B), Offset(left + boxW * 0.16f, waveY), Offset(left + boxW * 0.45f, waveY - sin(flicker * 12f).toFloat() * 8f), 3f)
            drawCircle(Color(0xFFE5484D), 7f, Offset(left + boxW * 0.76f, top + boxH * 0.68f))
            drawCircle(Color(0xFF9EE83B), 7f, Offset(left + boxW * 0.58f, top + boxH * 0.68f))
            drawCircle(Color(0xFF7C858C), 9f, Offset(left + boxW * 0.26f, top + boxH * 0.7f))
        }
        "medkit" -> {
            drawRoundRect(mainCol, Offset(left, top), Size(boxW, boxH), CornerRadius(8f))
            drawRoundRect(Color(0xFF282D30), Offset(left, top), Size(boxW, boxH), CornerRadius(8f), style = Stroke(3f))
            drawRect(Color(0xFFE5484D), Offset(cx - boxW * 0.08f, top + boxH * 0.22f), Size(boxW * 0.16f, boxH * 0.54f))
            drawRect(Color(0xFFE5484D), Offset(cx - boxW * 0.26f, top + boxH * 0.41f), Size(boxW * 0.52f, boxH * 0.16f))
        }
        else -> {
            drawRoundRect(mainCol, Offset(left, top), Size(boxW, boxH), CornerRadius(6f))
            drawRoundRect(Color(0xFF1F1A14), Offset(left, top), Size(boxW, boxH), CornerRadius(6f), style = Stroke(3f))
            drawRect(Color(0xFF3A3126), Offset(left + 6f, top + boxH * 0.45f), Size(boxW - 12f, boxH * 0.1f))
            drawRect(Color(0xFFD9B46E), Offset(cx - 8f, top + boxH * 0.44f), Size(16f, 12f))
        }
    }

    // Glowing loot beacon above unlooted container!
    if (!c.looted) {
        val alpha = 0.45f + abs(sin(flicker * Math.PI)).toFloat() * 0.55f
        val glowCol = if (c.isRadioactive) Color(0xFFFFD86B) else Color(0xFF9EE83B)
        drawCircle(glowCol.copy(alpha = alpha * 0.45f), boxW * 0.24f, Offset(cx, top - 16f))
        drawCircle(glowCol.copy(alpha = alpha), boxW * 0.11f, Offset(cx, top - 16f))
    }
}

private fun DrawScope.drawDetailedMax3D(cx: Float, bottomY: Float, scale: Float, flicker: Float) {
    val w = scale * 0.68f
    val h = scale * 0.64f
    val left = cx - w / 2f
    val top = bottomY - h
    val shiver = sin(flicker * 24f).toFloat() * 3f

    drawOval(Color(0x66000000), Offset(left - 6f, bottomY - 12f), Size(w + 12f, 22f))
    drawRoundRect(Color(0xFF47433E), Offset(left + shiver, top + h * 0.24f), Size(w, h * 0.72f), CornerRadius(14f))
    drawRoundRect(Color(0xFFC6945E), Offset(cx - w * 0.24f + shiver, top + h * 0.52f), Size(w * 0.48f, h * 0.34f), CornerRadius(10f))
    drawRect(Color(0xFFB8322F), Offset(cx - w * 0.36f + shiver, top + h * 0.44f), Size(w * 0.72f, h * 0.12f))
    drawCircle(Color(0xFFFFD447), w * 0.11f, Offset(cx + shiver, top + h * 0.54f))
    val earL = Path().apply { moveTo(left + w * 0.1f + shiver, top + h * 0.28f); lineTo(left + w * 0.18f + shiver, top - h * 0.12f); lineTo(left + w * 0.38f + shiver, top + h * 0.22f); close() }
    val earR = Path().apply { moveTo(left + w * 0.9f + shiver, top + h * 0.28f); lineTo(left + w * 0.82f + shiver, top - h * 0.12f); lineTo(left + w * 0.62f + shiver, top + h * 0.22f); close() }
    drawPath(earL, Color(0xFF47433E))
    drawPath(earR, Color(0xFF47433E))
    drawCircle(Color.White, w * 0.06f, Offset(cx - w * 0.16f + shiver, top + h * 0.32f))
    drawCircle(Color.White, w * 0.06f, Offset(cx + w * 0.16f + shiver, top + h * 0.32f))
}

private fun DrawScope.drawDetailedRat3D(
    rat: RatEnemy,
    cx: Float,
    bottomY: Float,
    scale: Float,
    flicker: Float,
) {
    val w = scale * 0.7f
    val h = scale * 0.46f
    val hop = abs(sin(flicker * 10f + rat.x)) * 10f
    val left = cx - w / 2f
    val top = bottomY - h - hop

    drawOval(Color(0x66000000), Offset(left, bottomY - 10f), Size(w, 18f))
    // Curved naked tail
    drawLine(Color(0xFF8C5B5E), Offset(left + w * 0.85f, top + h * 0.65f), Offset(left + w * 1.15f, top + h * 0.35f), 5f, cap = StrokeCap.Round)
    val bodyCol = if (rat.hitFlash > 0f) Color(0xFFFFCCCC) else Color(0xFF4A4044)
    drawRoundRect(bodyCol, Offset(left, top), Size(w, h), CornerRadius(h * 0.45f))
    // Pointed ears & whiskers
    drawCircle(Color(0xFF6B4C52), w * 0.11f, Offset(cx - w * 0.26f, top + h * 0.04f))
    drawCircle(Color(0xFF6B4C52), w * 0.11f, Offset(cx + w * 0.26f, top + h * 0.04f))
    drawCircle(Color(0xFFE5484D), w * 0.09f, Offset(cx - w * 0.18f, top + h * 0.36f))
    drawCircle(Color(0xFFE5484D), w * 0.09f, Offset(cx + w * 0.18f, top + h * 0.36f))
    drawLine(Color(0xFFBFB6AE), Offset(cx - w * 0.32f, top + h * 0.58f), Offset(cx - w * 0.52f, top + h * 0.52f), 2f)
    drawLine(Color(0xFFBFB6AE), Offset(cx + w * 0.32f, top + h * 0.58f), Offset(cx + w * 0.52f, top + h * 0.52f), 2f)
    // HP bar
    val barW = w * 0.9f
    val pct = (rat.hp.toFloat() / rat.maxHp).coerceIn(0f, 1f)
    drawRect(Color(0xFF1A2024), Offset(cx - barW / 2f, top - 16f), Size(barW, 7f))
    drawRect(Color(0xFFE5484D), Offset(cx - barW / 2f, top - 16f), Size(barW * pct, 7f))
}
