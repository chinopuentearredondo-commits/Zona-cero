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
 * Pseudo-3D first-person raycasted interior room renderer in pure Jetpack Compose Canvas.
 * Supports smooth camera turning, dynamic flashlight cone (small/wide), interactive
 * glowing containers, Max in danger/rescued, and mutated cat-sized rats!
 */
@Composable
fun Interior3DCanvas(
    state: GameUiState,
    room: InteriorRoom,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "interior_anim")
    val flicker by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "flicker",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.50f
        val fov = 1.05f // ~60 degrees
        val rays = 72
        val sliceW = w / rays

        val baseWall = Color(room.wallColorHex)
        val baseFloor = Color(room.floorColorHex)
        val ceilingCol = baseWall.copy(red = baseWall.red * 0.5f, green = baseWall.green * 0.5f, blue = baseWall.blue * 0.5f)

        // Draw ceiling & floor gradient
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF0E1317), ceilingCol), startY = 0f, endY = horizonY),
            size = Size(w, horizonY),
        )
        drawRect(
            brush = Brush.verticalGradient(listOf(baseFloor.copy(alpha = 0.6f), Color(0xFF0E1113)), startY = horizonY, endY = h),
            topLeft = Offset(0f, horizonY),
            size = Size(w, h - horizonY),
        )

        // Raycast outer room box walls (0..width, 0..height)
        val zBuffer = FloatArray(rays) { 20f }
        for (i in 0 until rays) {
            val rayAngle = state.interiorAngle - fov / 2f + (i.toFloat() / rays) * fov
            val cosA = cos(rayAngle)
            val sinA = sin(rayAngle)

            var dist = 20f
            var hitSide = 0
            var hitDoor = false
            var hitCoord = 0f

            // West wall (x = 0)
            if (cosA < -0.001f) {
                val t = (0f - state.interiorX) / cosA
                val hy = state.interiorY + t * sinA
                if (t > 0.05f && t < dist && hy in 0f..room.height.toFloat()) {
                    dist = t; hitSide = 1; hitCoord = hy
                }
            }
            // East wall (x = width)
            if (cosA > 0.001f) {
                val t = (room.width - state.interiorX) / cosA
                val hy = state.interiorY + t * sinA
                if (t > 0.05f && t < dist && hy in 0f..room.height.toFloat()) {
                    dist = t; hitSide = 1; hitCoord = hy
                }
            }
            // North wall (y = 0)
            if (sinA < -0.001f) {
                val t = (0f - state.interiorY) / sinA
                val hx = state.interiorX + t * cosA
                if (t > 0.05f && t < dist && hx in 0f..room.width.toFloat()) {
                    dist = t; hitSide = 0; hitCoord = hx
                }
            }
            // South wall (y = height) — contains exit door!
            if (sinA > 0.001f) {
                val t = (room.height - state.interiorY) / sinA
                val hx = state.interiorX + t * cosA
                if (t > 0.05f && t < dist && hx in 0f..room.width.toFloat()) {
                    dist = t; hitSide = 2; hitCoord = hx
                    hitDoor = hx in (room.width / 2f - 0.7f)..(room.width / 2f + 0.7f)
                }
            }

            // Fix fish-eye distortion
            val corrected = (dist * cos(rayAngle - state.interiorAngle)).coerceAtLeast(0.25f)
            zBuffer[i] = corrected
            val wallH = (h * 0.92f / corrected).coerceAtMost(h * 1.4f)
            val topY = horizonY - wallH / 2f

            // Texture panel striping & shade
            val shade = (1f / (1f + corrected * 0.24f)).coerceIn(0.22f, 1f) * (if (hitSide == 1) 0.82f else 1f)
            val plankDark = if (((hitCoord * 3.0f).toInt() % 2) == 0) 0.93f else 1.0f
            val col = if (hitDoor) {
                Color(0xFF4C311E)
            } else {
                Color(
                    red = (baseWall.red * shade * plankDark).coerceIn(0f, 1f),
                    green = (baseWall.green * shade * plankDark).coerceIn(0f, 1f),
                    blue = (baseWall.blue * shade * plankDark).coerceIn(0f, 1f),
                )
            }
            drawRect(col, Offset(i * sliceW, topY), Size(sliceW + 1.2f, wallH))
            // Baseboard trim
            drawRect(Color.Black.copy(alpha = 0.28f), Offset(i * sliceW, topY + wallH - wallH * 0.08f), Size(sliceW + 1.2f, wallH * 0.08f))
            if (hitDoor) {
                // Soft daylight leak under exit door
                drawRect(Color(0xFF7CFF5A).copy(alpha = 0.28f), Offset(i * sliceW, topY + wallH * 0.94f), Size(sliceW + 1.2f, wallH * 0.06f))
            }
        }

        // Gather 3D billboard objects & sort far-to-near
        data class DrawableObj(val dist: Float, val angleDiff: Float, val draw: DrawScope.(Float, Float, Float) -> Unit)
        val objs = mutableListOf<DrawableObj>()

        fun project(ox: Float, oy: Float): Pair<Float, Float>? {
            val dx = ox - state.interiorX
            val dy = oy - state.interiorY
            val dist = hypot(dx, dy).coerceAtLeast(0.25f)
            var ang = atan2(dy, dx) - state.interiorAngle
            while (ang > Math.PI) ang -= (2 * Math.PI).toFloat()
            while (ang < -Math.PI) ang += (2 * Math.PI).toFloat()
            if (abs(ang) > fov * 0.72f) return null
            return dist to ang
        }

        // Interactive loot containers
        for (c in room.containers) {
            val p = project(c.x, c.y) ?: continue
            objs.add(DrawableObj(p.first, p.second) { sx, sy, scale ->
                drawContainer3D(c, sx, sy, scale, flicker)
            })
        }

        // Max waiting inside Max's house before rescue!
        if (room.isMaxHouse && state.maxStatus != MaxStatus.FOLLOWING) {
            val p = project(3.5f, 2.1f)
            if (p != null) {
                objs.add(DrawableObj(p.first, p.second) { sx, sy, scale ->
                    drawMax3D(sx, sy, scale, flicker)
                })
            }
        }

        // Mutated giant rats (cat-sized!)
        for (rat in room.rats) {
            val p = project(rat.x, rat.y) ?: continue
            objs.add(DrawableObj(p.first, p.second) { sx, sy, scale ->
                drawMutatedRat3D(rat, sx, sy, scale, flicker)
            })
        }

        objs.sortedByDescending { it.dist }.forEach { obj ->
            val screenX = w * 0.5f + (tan(obj.angleDiff.toDouble()).toFloat() / tan((fov / 2f).toDouble()).toFloat()) * (w * 0.5f)
            val scale = (h * 0.42f / obj.dist).coerceIn(32f, h * 0.55f)
            val groundY = horizonY + scale * 0.42f
            obj.draw(this, screenX, groundY, scale)
        }

        // Flashlight beam / darkness vignette
        val hasProLight = state.equipped.values.any { uid -> state.inventory.find { it.uid == uid }?.itemId == "linterna_potente" }
        if (state.isFlashlightOn) {
            val beamRadius = (if (hasProLight) w * 0.65f else w * 0.36f) + sin(flicker * 6.28f) * 8f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0xAA0A0E12)),
                    center = Offset(w * 0.5f, horizonY),
                    radius = beamRadius,
                )
            )
        } else {
            drawRect(Color(0xBB070A0D))
        }

        // Flashlight burst flash when scaring rats!
        if (state.flashlightBurstAnim > 0f) {
            drawRect(Color(0xFFE8FFF8).copy(alpha = state.flashlightBurstAnim * 0.72f))
        }

        // First-person weapon swing overlay when attacking
        if (state.attackSwingAnim > 0f) {
            val swing = state.attackSwingAnim
            drawLine(
                color = Color(0xFFD6A86E),
                start = Offset(w * 0.85f, h * 0.96f),
                end = Offset(w * (0.85f - swing * 0.45f), h * (0.45f + (1f - swing) * 0.1f)),
                strokeWidth = 26f,
            )
        }

        // Minimal center reticle
        val retColor = if (state.contextualAction != null) Color(0xFF7CFF5A) else Color(0x88E8EEF2)
        drawCircle(retColor, 8f, Offset(w * 0.5f, horizonY), style = Stroke(2.5f))
    }
}

private fun DrawScope.drawContainer3D(
    c: InteriorContainer,
    cx: Float,
    bottomY: Float,
    scale: Float,
    flicker: Float,
) {
    val boxW = scale * 0.85f
    val boxH = scale * 0.72f
    val left = cx - boxW / 2f
    val top = bottomY - boxH

    val mainCol = when (c.kind) {
        "medkit" -> Color(0xFFDCE4EA)
        "radio" -> Color(0xFF425444)
        "crate" -> Color(0xFF6B5A3F)
        "cabinet" -> Color(0xFF5A4535)
        else -> Color(0xFF5B4A3D)
    }
    drawRoundRect(Color(0x55000000), Offset(left - 6f, bottomY - 12f), Size(boxW + 12f, 22f), CornerRadius(12f))
    drawRoundRect(mainCol, Offset(left, top), Size(boxW, boxH), CornerRadius(8f))
    drawRoundRect(Color(0xFF1A2024), Offset(left, top), Size(boxW, boxH), CornerRadius(8f), style = Stroke(3f))

    if (c.kind == "medkit") {
        // Red cross on medical cabinet
        drawRect(Color(0xFFE5484D), Offset(cx - boxW * 0.08f, top + boxH * 0.25f), Size(boxW * 0.16f, boxH * 0.5f))
        drawRect(Color(0xFFE5484D), Offset(cx - boxW * 0.25f, top + boxH * 0.42f), Size(boxW * 0.5f, boxH * 0.16f))
    } else if (c.kind == "radio") {
        // Glowing phosphor radio screen!
        drawRect(Color(0xFF152916), Offset(left + boxW * 0.14f, top + boxH * 0.18f), Size(boxW * 0.72f, boxH * 0.36f))
        drawRect(Color(0xFF7CFF5A), Offset(left + boxW * 0.2f, top + boxH * 0.32f), Size(boxW * 0.45f, 4f))
        drawCircle(Color(0xFFE5484D), 6f, Offset(left + boxW * 0.75f, top + boxH * 0.35f))
    } else {
        drawLine(Color(0xFF282018), Offset(left + 6f, top + boxH * 0.48f), Offset(left + boxW - 6f, top + boxH * 0.48f), strokeWidth = 4f)
    }

    // Highlight glow if unlooted!
    if (!c.looted) {
        val alpha = 0.38f + abs(sin(flicker * Math.PI)).toFloat() * 0.55f
        val glowCol = if (c.isRadioactive) Color(0xFFFFD447) else Color(0xFF7CFF5A)
        drawCircle(glowCol.copy(alpha = alpha), boxW * 0.14f, Offset(cx, top - 14f))
    }
}

private fun DrawScope.drawMax3D(cx: Float, bottomY: Float, scale: Float, flicker: Float) {
    val w = scale * 0.62f
    val h = scale * 0.58f
    val left = cx - w / 2f
    val top = bottomY - h
    val shiver = sin(flicker * 24f).toFloat() * 3f

    drawOval(Color(0x55000000), Offset(left - 6f, bottomY - 12f), Size(w + 12f, 20f))
    // Dog body & head
    drawRoundRect(Color(0xFF47433E), Offset(left + shiver, top + h * 0.25f), Size(w, h * 0.7f), CornerRadius(14f))
    drawRoundRect(Color(0xFFC6945E), Offset(cx - w * 0.22f + shiver, top + h * 0.55f), Size(w * 0.44f, h * 0.3f), CornerRadius(10f))
    // Red collar + gold tag!
    drawRect(Color(0xFFB8322F), Offset(cx - w * 0.36f + shiver, top + h * 0.46f), Size(w * 0.72f, h * 0.12f))
    drawCircle(Color(0xFFFFD447), w * 0.1f, Offset(cx + shiver, top + h * 0.56f))
    // Pointed ears
    val earL = Path().apply { moveTo(left + w * 0.1f + shiver, top + h * 0.28f); lineTo(left + w * 0.2f + shiver, top - h * 0.08f); lineTo(left + w * 0.38f + shiver, top + h * 0.24f); close() }
    val earR = Path().apply { moveTo(left + w * 0.9f + shiver, top + h * 0.28f); lineTo(left + w * 0.8f + shiver, top - h * 0.08f); lineTo(left + w * 0.62f + shiver, top + h * 0.24f); close() }
    drawPath(earL, Color(0xFF47433E))
    drawPath(earR, Color(0xFF47433E))
    // Worried warm eyes
    drawCircle(Color(0xFFFFFFFF), w * 0.06f, Offset(cx - w * 0.16f + shiver, top + h * 0.34f))
    drawCircle(Color(0xFFFFFFFF), w * 0.06f, Offset(cx + w * 0.16f + shiver, top + h * 0.34f))
}

private fun DrawScope.drawMutatedRat3D(
    rat: RatEnemy,
    cx: Float,
    bottomY: Float,
    scale: Float,
    flicker: Float,
) {
    val w = scale * 0.6f
    val h = scale * 0.42f
    val hop = abs(sin(flicker * 10f + rat.x)) * 10f
    val left = cx - w / 2f
    val top = bottomY - h - hop

    drawOval(Color(0x66000000), Offset(left, bottomY - 10f), Size(w, 16f))
    val bodyCol = if (rat.hitFlash > 0f) Color(0xFFFFCCCC) else Color(0xFF4A4246)
    drawRoundRect(bodyCol, Offset(left, top), Size(w, h), CornerRadius(h * 0.45f))
    // Glowing green/red mutated eyes
    drawCircle(Color(0xFFE5484D), w * 0.08f, Offset(cx - w * 0.18f, top + h * 0.35f))
    drawCircle(Color(0xFFE5484D), w * 0.08f, Offset(cx + w * 0.18f, top + h * 0.35f))
    // Health bar above rat
    val barW = w * 0.9f
    val pct = (rat.hp.toFloat() / rat.maxHp).coerceIn(0f, 1f)
    drawRect(Color(0xFF1A2024), Offset(cx - barW / 2f, top - 14f), Size(barW, 7f))
    drawRect(Color(0xFFE5484D), Offset(cx - barW / 2f, top - 14f), Size(barW * pct, 7f))
}
