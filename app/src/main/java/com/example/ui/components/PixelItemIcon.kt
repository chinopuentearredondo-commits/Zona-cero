package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.game.model.ItemDefinition

/**
 * Displays the user's real cropped pixel-art drawable when available, or a matching
 * handcrafted pixel-style tactical icon for gear, weapons, and keys.
 */
@Composable
fun PixelItemIcon(
    item: ItemDefinition,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(item.rarity.bgTint)
            .border(1.5.dp, item.rarity.color, shape)
            .padding(3.dp),
    ) {
        if (item.imageRes != null) {
            Image(
                painter = painterResource(id = item.imageRes),
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawVectorGearIcon(item.vectorIcon, item.rarity.color)
            }
        }
    }
}

private fun DrawScope.drawVectorGearIcon(key: String, accent: Color) {
    val w = size.width
    val h = size.height
    val dark = Color(0xFF1A2024)
    val olive = Color(0xFF6B7B58)
    val brown = Color(0xFF7D5538)
    val steel = Color(0xFFB4C0C8)
    val yellow = Color(0xFFE9B93B)

    when (key) {
        "matches" -> {
            drawRoundRect(Color(0xFFC94B38), Offset(w * 0.24f, h * 0.28f), Size(w * 0.52f, h * 0.56f), CornerRadius(4f))
            drawRoundRect(Color(0xFFF0E4C8), Offset(w * 0.28f, h * 0.44f), Size(w * 0.44f, h * 0.34f))
            drawLine(brown, Offset(w * 0.4f, h * 0.3f), Offset(w * 0.4f, h * 0.14f), strokeWidth = w * 0.08f)
            drawCircle(Color(0xFFD93829), w * 0.07f, Offset(w * 0.4f, h * 0.13f))
            drawLine(brown, Offset(w * 0.6f, h * 0.3f), Offset(w * 0.6f, h * 0.17f), strokeWidth = w * 0.08f)
            drawCircle(Color(0xFFD93829), w * 0.07f, Offset(w * 0.6f, h * 0.16f))
        }
        "rope" -> {
            drawCircle(Color(0xFFB89664), w * 0.32f, Offset(w * 0.5f, h * 0.5f), style = Stroke(w * 0.14f))
            drawCircle(Color(0xFF8C6E42), w * 0.18f, Offset(w * 0.5f, h * 0.5f), style = Stroke(w * 0.09f))
            drawLine(Color(0xFFB89664), Offset(w * 0.72f, h * 0.56f), Offset(w * 0.86f, h * 0.84f), strokeWidth = w * 0.1f, cap = StrokeCap.Round)
        }
        "flashlight_old", "flashlight_pro" -> {
            val isPro = key == "flashlight_pro"
            val body = if (isPro) Color(0xFF2D3A34) else Color(0xFF5D666E)
            drawLine(body, Offset(w * 0.2f, h * 0.74f), Offset(w * 0.64f, h * 0.32f), strokeWidth = w * 0.22f, cap = StrokeCap.Butt)
            drawCircle(if (isPro) Color(0xFF9EFFF1) else Color(0xFFFFEE96), w * 0.17f, Offset(w * 0.68f, h * 0.28f))
            if (isPro) {
                drawLine(Color(0xFF7CFF5A), Offset(w * 0.76f, h * 0.18f), Offset(w * 0.9f, h * 0.08f), strokeWidth = w * 0.06f)
                drawLine(Color(0xFF7CFF5A), Offset(w * 0.84f, h * 0.3f), Offset(w * 0.95f, h * 0.28f), strokeWidth = w * 0.06f)
            }
        }
        "battery" -> {
            drawRoundRect(Color(0xFF2D3338), Offset(w * 0.3f, h * 0.2f), Size(w * 0.4f, h * 0.66f), CornerRadius(6f))
            drawRect(yellow, Offset(w * 0.3f, h * 0.2f), Size(w * 0.4f, h * 0.24f))
            drawRect(steel, Offset(w * 0.41f, h * 0.11f), Size(w * 0.18f, h * 0.1f))
            drawLine(Color.White, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.68f), strokeWidth = w * 0.06f)
            drawLine(Color.White, Offset(w * 0.42f, h * 0.59f), Offset(w * 0.58f, h * 0.59f), strokeWidth = w * 0.06f)
        }
        "bag_small", "bag_large", "bag_military" -> {
            val c = when (key) {
                "bag_military" -> Color(0xFF4F5E3F)
                "bag_large" -> Color(0xFF3E6947)
                else -> Color(0xFF7C6447)
            }
            drawRoundRect(c, Offset(w * 0.22f, h * 0.22f), Size(w * 0.56f, h * 0.64f), CornerRadius(12f))
            drawRoundRect(c.copy(alpha = 0.7f), Offset(w * 0.22f, h * 0.22f), Size(w * 0.56f, h * 0.64f), CornerRadius(12f), style = Stroke(3f))
            drawRoundRect(dark.copy(alpha = 0.55f), Offset(w * 0.3f, h * 0.52f), Size(w * 0.4f, h * 0.24f), CornerRadius(5f))
            drawLine(dark, Offset(w * 0.38f, h * 0.14f), Offset(w * 0.62f, h * 0.14f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
            if (key == "bag_military") drawCircle(accent, w * 0.07f, Offset(w * 0.5f, h * 0.38f))
        }
        "pocket_knife" -> {
            drawLine(Color(0xFFC43B32), Offset(w * 0.22f, h * 0.76f), Offset(w * 0.56f, h * 0.46f), strokeWidth = w * 0.2f, cap = StrokeCap.Round)
            drawLine(steel, Offset(w * 0.54f, h * 0.44f), Offset(w * 0.84f, h * 0.18f), strokeWidth = w * 0.1f, cap = StrokeCap.Round)
        }
        "mask_dust" -> {
            drawRoundRect(Color(0xFFEBEFF2), Offset(w * 0.18f, h * 0.34f), Size(w * 0.64f, h * 0.36f), CornerRadius(18f))
            drawLine(Color(0xFF9EA8B0), Offset(w * 0.2f, h * 0.42f), Offset(w * 0.08f, h * 0.3f), strokeWidth = w * 0.05f)
            drawLine(Color(0xFF9EA8B0), Offset(w * 0.8f, h * 0.42f), Offset(w * 0.92f, h * 0.3f), strokeWidth = w * 0.05f)
            drawLine(Color(0xFF4CAF50), Offset(w * 0.32f, h * 0.52f), Offset(w * 0.68f, h * 0.52f), strokeWidth = w * 0.06f)
        }
        "mask_gas" -> {
            drawCircle(Color(0xFF333B36), w * 0.34f, Offset(w * 0.5f, h * 0.46f))
            drawCircle(Color(0xFF66B3FF), w * 0.11f, Offset(w * 0.37f, h * 0.4f))
            drawCircle(Color(0xFF66B3FF), w * 0.11f, Offset(w * 0.63f, h * 0.4f))
            drawCircle(Color(0xFF5D6A54), w * 0.14f, Offset(w * 0.5f, h * 0.68f))
            drawCircle(dark, w * 0.07f, Offset(w * 0.5f, h * 0.68f))
        }
        "boots" -> {
            val path = Path().apply {
                moveTo(w * 0.28f, h * 0.2f)
                lineTo(w * 0.55f, h * 0.2f)
                lineTo(w * 0.55f, h * 0.58f)
                lineTo(w * 0.82f, h * 0.65f)
                lineTo(w * 0.82f, h * 0.82f)
                lineTo(w * 0.24f, h * 0.82f)
                close()
            }
            drawPath(path, brown)
            drawRect(dark, Offset(w * 0.22f, h * 0.76f), Size(w * 0.62f, h * 0.09f))
        }
        "map" -> {
            drawRoundRect(Color(0xFFE3D2AD), Offset(w * 0.14f, h * 0.2f), Size(w * 0.72f, h * 0.6f), CornerRadius(6f))
            drawLine(Color(0xFFA8946D), Offset(w * 0.38f, h * 0.2f), Offset(w * 0.38f, h * 0.8f), strokeWidth = 3f)
            drawLine(Color(0xFFA8946D), Offset(w * 0.62f, h * 0.2f), Offset(w * 0.62f, h * 0.8f), strokeWidth = 3f)
            drawLine(Color(0xFF4CAF50), Offset(w * 0.22f, h * 0.64f), Offset(w * 0.76f, h * 0.34f), strokeWidth = 4f)
            drawCircle(Color(0xFFE5484D), w * 0.08f, Offset(w * 0.72f, h * 0.36f))
        }
        "suit_light", "suit_military" -> {
            val body = if (key == "suit_military") olive else Color(0xFFE5C440)
            drawRoundRect(body, Offset(w * 0.26f, h * 0.22f), Size(w * 0.48f, h * 0.56f), CornerRadius(10f))
            drawCircle(body, w * 0.17f, Offset(w * 0.5f, h * 0.2f))
            drawRoundRect(if (key == "suit_military") Color(0xFF7CFF5A) else Color(0xFF28343D), Offset(w * 0.39f, h * 0.14f), Size(w * 0.22f, h * 0.12f), CornerRadius(4f))
            drawLine(body, Offset(w * 0.26f, h * 0.32f), Offset(w * 0.12f, h * 0.62f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
            drawLine(body, Offset(w * 0.74f, h * 0.32f), Offset(w * 0.88f, h * 0.62f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
            if (key == "suit_military") {
                drawRect(Color(0xFF9C27B0), Offset(w * 0.36f, h * 0.42f), Size(w * 0.28f, h * 0.12f))
            }
        }
        "compass" -> {
            drawCircle(Color(0xFFB59A5A), w * 0.36f, Offset(w * 0.5f, h * 0.5f))
            drawCircle(Color(0xFFE8EEF2), w * 0.28f, Offset(w * 0.5f, h * 0.5f))
            val redN = Path().apply {
                moveTo(w * 0.5f, h * 0.24f)
                lineTo(w * 0.58f, h * 0.5f)
                lineTo(w * 0.42f, h * 0.5f)
                close()
            }
            val blueS = Path().apply {
                moveTo(w * 0.5f, h * 0.76f)
                lineTo(w * 0.58f, h * 0.5f)
                lineTo(w * 0.42f, h * 0.5f)
                close()
            }
            drawPath(redN, Color(0xFFE5484D))
            drawPath(blueS, Color(0xFF3E4F5B))
        }
        "canteen" -> {
            drawCircle(olive, w * 0.32f, Offset(w * 0.5f, h * 0.56f))
            drawRect(Color(0xFF424E37), Offset(w * 0.4f, h * 0.16f), Size(w * 0.2f, h * 0.15f))
            drawCircle(Color(0xFF4FB3FF), w * 0.08f, Offset(w * 0.5f, h * 0.58f))
        }
        "weapon_stick" -> {
            drawLine(brown, Offset(w * 0.16f, h * 0.84f), Offset(w * 0.84f, h * 0.16f), strokeWidth = w * 0.14f, cap = StrokeCap.Round)
            drawLine(Color(0xFF5A3D29), Offset(w * 0.38f, h * 0.62f), Offset(w * 0.28f, h * 0.42f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
        }
        "weapon_knife" -> {
            drawLine(dark, Offset(w * 0.16f, h * 0.82f), Offset(w * 0.44f, h * 0.56f), strokeWidth = w * 0.14f, cap = StrokeCap.Round)
            val blade = Path().apply {
                moveTo(w * 0.42f, h * 0.58f)
                lineTo(w * 0.86f, h * 0.14f)
                lineTo(w * 0.62f, h * 0.56f)
                close()
            }
            drawPath(blade, Color(0xFFD5E0E6))
        }
        "weapon_bat" -> {
            drawLine(Color(0xFFCFA169), Offset(w * 0.18f, h * 0.84f), Offset(w * 0.4f, h * 0.62f), strokeWidth = w * 0.1f, cap = StrokeCap.Round)
            drawLine(Color(0xFFCFA169), Offset(w * 0.38f, h * 0.64f), Offset(w * 0.82f, h * 0.18f), strokeWidth = w * 0.21f, cap = StrokeCap.Round)
            drawLine(Color(0xFF4CAF50), Offset(w * 0.18f, h * 0.84f), Offset(w * 0.32f, h * 0.7f), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
        }
        "key" -> {
            drawCircle(yellow, w * 0.19f, Offset(w * 0.32f, h * 0.5f), style = Stroke(w * 0.1f))
            drawLine(yellow, Offset(w * 0.48f, h * 0.5f), Offset(w * 0.88f, h * 0.5f), strokeWidth = w * 0.1f, cap = StrokeCap.Round)
            drawLine(yellow, Offset(w * 0.72f, h * 0.5f), Offset(w * 0.72f, h * 0.68f), strokeWidth = w * 0.08f)
            drawLine(yellow, Offset(w * 0.84f, h * 0.5f), Offset(w * 0.84f, h * 0.65f), strokeWidth = w * 0.08f)
        }
        else -> {
            drawCircle(accent, w * 0.28f, Offset(w * 0.5f, h * 0.5f))
        }
    }
}
