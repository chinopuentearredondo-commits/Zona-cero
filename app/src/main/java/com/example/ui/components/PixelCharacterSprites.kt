package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class SpriteDir { FRONT, BACK, LEFT, RIGHT }

data class HeroEquipmentVisual(
    val weaponId: String = "palo_madera",
    val maskId: String? = null,
    val suitId: String? = null,
    val backpackId: String? = null,
    val hasWorkBoots: Boolean = false,
)

fun resolveSpriteDir(dx: Float, dy: Float, fallback: SpriteDir = SpriteDir.FRONT): SpriteDir {
    if (abs(dx) < 0.05f && abs(dy) < 0.05f) return fallback
    return if (abs(dx) >= abs(dy) * 0.85f) {
        if (dx < 0f) SpriteDir.LEFT else SpriteDir.RIGHT
    } else {
        if (dy < 0f) SpriteDir.BACK else SpriteDir.FRONT
    }
}

/** Crisp pixel block snapped on virtual grid with slight overlap to kill hairline seams at any zoom. */
private fun DrawScope.px(
    ox: Float,
    oy: Float,
    p: Float,
    gx: Float,
    gy: Float,
    gw: Float,
    gh: Float,
    color: Color,
) {
    drawRect(
        color = color,
        topLeft = Offset(ox + gx * p, oy + gy * p),
        size = Size(gw * p + 0.55f, gh * p + 0.55f),
    )
}

/** Crisp dark-outlined pixel block. */
private fun DrawScope.pxBox(
    ox: Float,
    oy: Float,
    p: Float,
    gx: Float,
    gy: Float,
    gw: Float,
    gh: Float,
    fill: Color,
    outline: Color = Color(0xFF161412),
    border: Float = 0.8f,
) {
    px(ox, oy, p, gx - border, gy - border, gw + border * 2f, gh + border * 2f, outline)
    px(ox, oy, p, gx, gy, gw, gh, fill)
}

private data class HeroPalette(
    val outline: Color = Color(0xFF161412),
    val hatDark: Color,
    val hatMid: Color,
    val hatHi: Color,
    val hair: Color = Color(0xFF181412),
    val skinLit: Color = Color(0xFFE7B690),
    val skinMid: Color = Color(0xFFD19C76),
    val skinShade: Color = Color(0xFFB57F5C),
    val eye: Color = Color(0xFF18181B),
    val jktDeep: Color,
    val jktDark: Color,
    val jktMid: Color,
    val jktHi: Color,
    val shirt: Color,
    val zipper: Color = Color(0xFF9EA5AB),
    val pntDark: Color,
    val pntMid: Color,
    val pntHi: Color,
    val ripCuff: Color,
    val shoeMain: Color,
    val shoeTrim: Color,
    val shoeSole: Color,
    val bpDark: Color,
    val bpMid: Color,
    val bpHi: Color,
    val strap: Color = Color(0xFF5D6448),
)

private fun paletteFor(eq: HeroEquipmentVisual): HeroPalette {
    val mil = eq.suitId == "traje_militar"
    val light = eq.suitId == "traje_ligero"
    return HeroPalette(
        hatDark = when { mil -> Color(0xFF262F22); light -> Color(0xFF695E36); else -> Color(0xFF1A1C21) },
        hatMid = when { mil -> Color(0xFF3E4C36); light -> Color(0xFF948549); else -> Color(0xFF2B2E36) },
        hatHi = when { mil -> Color(0xFF596C4C); light -> Color(0xFFB5A462); else -> Color(0xFF454954) },
        jktDeep = when { mil -> Color(0xFF1E241A); light -> Color(0xFF574E2D); else -> Color(0xFF1F1814) },
        jktDark = when { mil -> Color(0xFF2D3827); light -> Color(0xFF786C3F); else -> Color(0xFF332720) },
        jktMid = when { mil -> Color(0xFF44543B); light -> Color(0xFF9E8E50); else -> Color(0xFF4A382D) },
        jktHi = when { mil -> Color(0xFF617554); light -> Color(0xFFC2B26B); else -> Color(0xFF685142) },
        shirt = when { mil -> Color(0xFF1E201D); light -> Color(0xFF3F3D32); else -> Color(0xFF26292E) },
        pntDark = when { mil -> Color(0xFF20271D); light -> Color(0xFF615834); else -> Color(0xFF1E3247) },
        pntMid = when { mil -> Color(0xFF323E2D); light -> Color(0xFF8C7E46); else -> Color(0xFF335273) },
        pntHi = when { mil -> Color(0xFF4B5E43); light -> Color(0xFFAD9D5B); else -> Color(0xFF537CA3) },
        ripCuff = when { mil -> Color(0xFF2B3526); light -> Color(0xFF786B3B); else -> Color(0xFF85A5BF) },
        shoeMain = if (eq.hasWorkBoots) Color(0xFF4E3524) else Color(0xFF1C1E22),
        shoeTrim = if (eq.hasWorkBoots) Color(0xFF78553C) else Color(0xFFE6E2DA),
        shoeSole = if (eq.hasWorkBoots) Color(0xFF241810) else Color(0xFFD2CEC6),
        bpDark = when (eq.backpackId) {
            "mochila_chica" -> Color(0xFF474440)
            "mochila_militar" -> Color(0xFF242E1E)
            else -> Color(0xFF3B422E)
        },
        bpMid = when (eq.backpackId) {
            "mochila_chica" -> Color(0xFF6E6A63)
            "mochila_militar" -> Color(0xFF435439)
            else -> Color(0xFF5E6948)
        },
        bpHi = when (eq.backpackId) {
            "mochila_chica" -> Color(0xFF918D84)
            "mochila_militar" -> Color(0xFF637A53)
            else -> Color(0xFF7D8960)
        },
    )
}

/**
 * High-resolution 28×44 articulated pixel-art protagonist matching the user's reference duo
 * (ribbed dark beanie, hair bangs, leather jacket with lapels/zipper/pockets, olive pack straps,
 * ripped faded blue jeans with rolled cuffs, black/white striped skate sneakers) with:
 * - 4 directional views (FRONT / BACK / LEFT / RIGHT)
 * - Idle breathing + periodic natural eye blink
 * - Smooth articulated walk/run cycle with body lean into velocity
 * - Footstep dust puffs behind moving boots/sneakers
 * - Dynamic live gear (mask, gas mask, light/military suit, backpack sizes + sleeping mat, boots, weapon)
 */
fun DrawScope.drawDetailedPixelHero(
    cx: Float,
    cy: Float,
    tileSize: Float,
    walkAnim: Float,
    moving: Boolean,
    isSprinting: Boolean,
    pulse: Float,
    dir: SpriteDir,
    eq: HeroEquipmentVisual,
) {
    val p = tileSize * 0.0365f // 28×44 grid ≈ 1.02 tile wide × 1.60 tile tall (crisp & prominent!)
    val pal = paletteFor(eq)
    val speedMul = if (isSprinting) 1.3f else 1.0f
    val stride = if (moving) sin(walkAnim).toFloat() else 0f
    val bob = if (moving) abs(cos(walkAnim)).toFloat() * 1.65f * speedMul else sin(pulse * 6.28f).toFloat() * 0.42f
    val breath = if (!moving) sin(pulse * 6.28f).toFloat() * 0.3f else 0f
    val bpBounce = if (moving) abs(sin(walkAnim - 0.6f)).toFloat() * 0.9f else 0f
    val blinking = !moving && pulse in 0.86f..0.90f

    // Ground shadow pulsing slightly with stride
    drawOval(
        color = Color(0x70000000),
        topLeft = Offset(cx - 10.5f * p, cy + 5.8f * p),
        size = Size(21f * p, 5.2f * p),
    )

    // Animated footstep dust puffs kicking up behind feet when moving!
    if (moving) {
        val dirSign = when (dir) {
            SpriteDir.LEFT -> 1f
            SpriteDir.RIGHT -> -1f
            else -> 0f
        }
        val puffCount = if (isSprinting) 3 else 2
        for (i in 0 until puffCount) {
            val phase = ((walkAnim * 0.45f + i * 0.38f) % 1f).let { if (it < 0f) it + 1f else it }
            val pxDust = cx + (dirSign * (5f + phase * 10f) + (i - 1) * 3.5f) * p
            val pyDust = cy + (6.8f - phase * 4.5f) * p
            val alpha = (1f - phase) * if (isSprinting) 0.55f else 0.36f
            drawRect(Color(0xFFCFC8B8).copy(alpha = alpha), Offset(pxDust, pyDust), Size((2.4f + phase * 1.8f) * p, (1.8f + phase) * p))
        }
    }

    // Subtle dynamic lean into movement direction
    val leanDeg = if (!moving) 0f else when (dir) {
        SpriteDir.LEFT -> if (isSprinting) -6.5f else -3.5f
        SpriteDir.RIGHT -> if (isSprinting) 6.5f else 3.5f
        SpriteDir.FRONT, SpriteDir.BACK -> stride * if (isSprinting) 2.2f else 1.2f
    }

    val ox = cx - 14f * p
    val oy = cy - 33.5f * p - bob * p

    rotate(degrees = leanDeg, pivot = Offset(cx, cy + 4f * p)) {
        val legSwing = stride * (if (isSprinting) 4.4f else 3.1f)
        val armSwing = -stride * (if (isSprinting) 3.8f else 2.6f)

        when (dir) {
            SpriteDir.FRONT -> drawHeroFront(ox, oy, p, pal, eq, legSwing, armSwing, breath, bpBounce, blinking)
            SpriteDir.BACK -> drawHeroBack(ox, oy, p, pal, eq, legSwing, armSwing, breath, bpBounce)
            SpriteDir.LEFT -> drawHeroSide(ox, oy, p, pal, eq, legSwing, armSwing, breath, bpBounce, blinking, facingRight = false)
            SpriteDir.RIGHT -> drawHeroSide(ox, oy, p, pal, eq, legSwing, armSwing, breath, bpBounce, blinking, facingRight = true)
        }
    }
}

private fun DrawScope.drawHeroFront(
    ox: Float,
    oy: Float,
    p: Float,
    pal: HeroPalette,
    eq: HeroEquipmentVisual,
    legSwing: Float,
    armSwing: Float,
    breath: Float,
    bpBounce: Float,
    blinking: Boolean,
) {
    // 1. Backpack edges peeking behind shoulders
    val bpTop = 14.5f - bpBounce
    val bpExtra = if (eq.backpackId == "mochila_militar" || eq.backpackId == "mochila_grande") 2.2f else 0.8f
    pxBox(ox, oy, p, 5.5f - bpExtra * 0.5f, bpTop, 3.8f, 11f, pal.bpMid, pal.outline)
    pxBox(ox, oy, p, 18.7f + bpExtra * 0.5f - 0.8f, bpTop, 3.8f, 11f, pal.bpMid, pal.outline)
    if (eq.backpackId == "mochila_grande" || eq.backpackId == "mochila_militar") {
        // Rolled tan sleeping mat peeking above shoulders!
        val matCol = if (eq.backpackId == "mochila_militar") Color(0xFF4F6142) else Color(0xFF9E8D66)
        pxBox(ox, oy, p, 5.2f, bpTop - 1.8f, 3.8f, 2.2f, matCol, pal.outline)
        pxBox(ox, oy, p, 19.0f, bpTop - 1.8f, 3.8f, 2.2f, matCol, pal.outline)
    }

    // 2. Legs (ripped worn jeans + rolled cuffs + striped skate sneakers / work boots)
    val lY = 26f - maxOf(0f, -legSwing * 0.45f)
    val rY = 26f - maxOf(0f, legSwing * 0.45f)
    drawFrontLeg(ox, oy, p, pal, 8.2f, lY, hasRip = true)
    drawFrontLeg(ox, oy, p, pal, 14.8f, rY, hasRip = false)

    // 3. Torso (jacket lapels, undershirt, metallic zipper, diagonal pockets, olive straps)
    val tY = 14.4f + breath
    // Base jacket shell
    pxBox(ox, oy, p, 7.6f, tY, 12.8f, 13.0f, pal.jktMid, pal.outline)
    // Shade flanks & bottom hem
    px(ox, oy, p, 7.6f, tY, 2.4f, 12.6f, pal.jktDark)
    px(ox, oy, p, 18.0f, tY, 2.4f, 12.6f, pal.jktDark)
    px(ox, oy, p, 7.6f, tY + 11.4f, 12.8f, 1.6f, pal.jktDeep)
    // Dark undershirt center
    px(ox, oy, p, 11.2f, tY + 0.5f, 5.6f, 11.5f, pal.shirt)
    // Metallic zipper & folded leather lapels
    px(ox, oy, p, 10.6f, tY + 0.6f, 0.8f, 11.4f, pal.zipper)
    px(ox, oy, p, 16.6f, tY + 0.6f, 0.8f, 11.4f, pal.zipper)
    px(ox, oy, p, 8.8f, tY + 0.2f, 2.4f, 3.6f, pal.jktHi)
    px(ox, oy, p, 16.8f, tY + 0.2f, 2.4f, 3.6f, pal.jktHi)
    // Chest pockets & zippers
    px(ox, oy, p, 8.6f, tY + 5.6f, 2.2f, 0.8f, pal.zipper)
    px(ox, oy, p, 17.2f, tY + 5.6f, 2.2f, 0.8f, pal.zipper)
    // Olive backpack shoulder straps
    px(ox, oy, p, 8.6f, tY, 1.5f, 9.2f, pal.strap)
    px(ox, oy, p, 17.9f, tY, 1.5f, 9.2f, pal.strap)
    px(ox, oy, p, 8.8f, tY + 7.2f, 1.1f, 0.8f, pal.zipper)
    px(ox, oy, p, 18.1f, tY + 7.2f, 1.1f, 0.8f, pal.zipper)

    // 4. Arms swinging naturally
    val lArmY = tY + 1.0f + armSwing * 0.45f
    val rArmY = tY + 1.0f - armSwing * 0.45f
    pxBox(ox, oy, p, 4.4f, lArmY, 3.4f, 10.2f, pal.jktMid, pal.outline)
    px(ox, oy, p, 4.8f, lArmY + 1.0f, 1.2f, 8.0f, pal.jktHi)
    px(ox, oy, p, 4.4f, lArmY + 8.6f, 3.4f, 1.6f, pal.jktDeep)
    pxBox(ox, oy, p, 4.8f, lArmY + 10.2f, 2.8f, 3.0f, pal.skinLit, pal.outline)

    pxBox(ox, oy, p, 20.2f, rArmY, 3.4f, 10.2f, pal.jktMid, pal.outline)
    px(ox, oy, p, 22.0f, rArmY + 1.0f, 1.2f, 8.0f, pal.jktDark)
    px(ox, oy, p, 20.2f, rArmY + 8.6f, 3.4f, 1.6f, pal.jktDeep)
    pxBox(ox, oy, p, 20.4f, rArmY + 10.2f, 2.8f, 3.0f, pal.skinLit, pal.outline)

    // 5. Held Weapon in right hand
    drawWeapon(ox, oy, p, 21.8f, rArmY + 11.4f, eq.weaponId, angleRight = true, pal.outline)

    // 6. Neck & detailed Head + Ribbed Beanie + Eyes/Blink + Optional Mask
    val hY = 1.6f + breath * 0.8f
    pxBox(ox, oy, p, 11.6f, hY + 11.2f, 4.8f, 2.4f, pal.skinShade, pal.outline)
    pxBox(ox, oy, p, 8.6f, hY + 5.2f, 10.8f, 7.2f, pal.skinLit, pal.outline)
    px(ox, oy, p, 8.6f, hY + 5.2f, 1.8f, 6.8f, pal.skinMid) // cheek shade
    px(ox, oy, p, 17.6f, hY + 5.2f, 1.8f, 6.8f, pal.skinMid)
    px(ox, oy, p, 10.4f, hY + 10.8f, 7.2f, 1.2f, pal.skinMid) // jaw shadow
    // Ears
    pxBox(ox, oy, p, 7.4f, hY + 7.2f, 1.4f, 2.8f, pal.skinMid, pal.outline)
    pxBox(ox, oy, p, 19.2f, hY + 7.2f, 1.4f, 2.8f, pal.skinMid, pal.outline)
    // Hair bangs peeking under beanie
    px(ox, oy, p, 8.6f, hY + 4.8f, 10.8f, 1.8f, pal.hair)
    px(ox, oy, p, 9.8f, hY + 6.4f, 2.0f, 1.0f, pal.hair)
    px(ox, oy, p, 16.0f, hY + 6.4f, 2.2f, 1.0f, pal.hair)
    // Eyes (with periodic blink!) & mouth
    if (blinking) {
        px(ox, oy, p, 10.2f, hY + 8.3f, 2.2f, 0.7f, pal.eye)
        px(ox, oy, p, 15.6f, hY + 8.3f, 2.2f, 0.7f, pal.eye)
    } else {
        px(ox, oy, p, 10.0f, hY + 7.2f, 2.6f, 0.8f, pal.hair) // brows
        px(ox, oy, p, 15.4f, hY + 7.2f, 2.6f, 0.8f, pal.hair)
        px(ox, oy, p, 10.4f, hY + 8.2f, 2.0f, 1.6f, pal.eye)
        px(ox, oy, p, 15.6f, hY + 8.2f, 2.0f, 1.6f, pal.eye)
        px(ox, oy, p, 10.6f, hY + 8.3f, 0.7f, 0.7f, Color(0xFFF5F2EA))
        px(ox, oy, p, 15.8f, hY + 8.3f, 0.7f, 0.7f, Color(0xFFF5F2EA))
    }
    px(ox, oy, p, 12.6f, hY + 10.6f, 2.8f, 0.7f, pal.skinShade) // mouth line

    // Ribbed black beanie / helmet
    drawBeanie(ox, oy, p, pal, 7.6f, hY, width = 12.8f, height = 5.6f)

    // Mask overlay if equipped
    drawMask28x44(ox, oy, p, 8.6f, hY + 5.2f, SpriteDir.FRONT, eq.maskId, pal.outline)
}

private fun DrawScope.drawHeroBack(
    ox: Float,
    oy: Float,
    p: Float,
    pal: HeroPalette,
    eq: HeroEquipmentVisual,
    legSwing: Float,
    armSwing: Float,
    breath: Float,
    bpBounce: Float,
) {
    val lY = 26f - maxOf(0f, -legSwing * 0.45f)
    val rY = 26f - maxOf(0f, legSwing * 0.45f)
    drawFrontLeg(ox, oy, p, pal, 8.2f, lY, hasRip = false)
    drawFrontLeg(ox, oy, p, pal, 14.8f, rY, hasRip = false)

    val tY = 14.4f + breath
    pxBox(ox, oy, p, 7.6f, tY, 12.8f, 13.0f, pal.jktMid, pal.outline)
    px(ox, oy, p, 7.6f, tY + 11.4f, 12.8f, 1.6f, pal.jktDeep)

    val lArmY = tY + 1.0f - armSwing * 0.45f
    val rArmY = tY + 1.0f + armSwing * 0.45f
    pxBox(ox, oy, p, 4.4f, lArmY, 3.4f, 10.2f, pal.jktDark, pal.outline)
    pxBox(ox, oy, p, 4.8f, lArmY + 10.2f, 2.8f, 2.8f, pal.skinMid, pal.outline)
    pxBox(ox, oy, p, 20.2f, rArmY, 3.4f, 10.2f, pal.jktDark, pal.outline)
    pxBox(ox, oy, p, 20.4f, rArmY + 10.2f, 2.8f, 2.8f, pal.skinMid, pal.outline)
    drawWeapon(ox, oy, p, 6.0f, lArmY + 11.4f, eq.weaponId, angleRight = false, pal.outline)

    // Prominent backpack covering center back (size scales with backpack type!)
    val bpTop = tY + 0.4f - bpBounce
    val bpH = when (eq.backpackId) {
        "mochila_chica" -> 8.6f
        "mochila_militar" -> 12.0f
        else -> 10.8f
    }
    val bpW = if (eq.backpackId == "mochila_militar") 11.4f else 9.8f
    val bpX = 14f - bpW / 2f
    pxBox(ox, oy, p, bpX, bpTop, bpW, bpH, pal.bpMid, pal.outline)
    px(ox, oy, p, bpX, bpTop + bpH - 2.2f, bpW, 2.2f, pal.bpDark)
    // Top flap + center highlight + pocket + metal buckles
    px(ox, oy, p, bpX + 0.8f, bpTop + 0.8f, bpW - 1.6f, 3.4f, pal.bpHi)
    px(ox, oy, p, bpX + 1.6f, bpTop + 4.4f, 1.2f, 2.4f, pal.zipper)
    px(ox, oy, p, bpX + bpW - 2.8f, bpTop + 4.4f, 1.2f, 2.4f, pal.zipper)
    if (eq.backpackId == "mochila_grande" || eq.backpackId == "mochila_militar") {
        val matCol = if (eq.backpackId == "mochila_militar") Color(0xFF536943) else Color(0xFFA08F67)
        pxBox(ox, oy, p, bpX - 0.8f, bpTop - 2.2f, bpW + 1.6f, 2.6f, matCol, pal.outline)
        px(ox, oy, p, bpX + 1.6f, bpTop - 2.2f, 1.2f, 2.6f, pal.outline)
        px(ox, oy, p, bpX + bpW - 2.8f, bpTop - 2.2f, 1.2f, 2.6f, pal.outline)
    }

    // Back of head & beanie
    val hY = 1.6f + breath * 0.8f
    pxBox(ox, oy, p, 8.6f, hY + 5.2f, 10.8f, 7.0f, pal.hair, pal.outline)
    px(ox, oy, p, 10.2f, hY + 10.2f, 7.6f, 2.0f, pal.skinShade)
    drawBeanie(ox, oy, p, pal, 7.6f, hY, width = 12.8f, height = 5.6f)
}

private fun DrawScope.drawHeroSide(
    ox: Float,
    oy: Float,
    p: Float,
    pal: HeroPalette,
    eq: HeroEquipmentVisual,
    legSwing: Float,
    armSwing: Float,
    breath: Float,
    bpBounce: Float,
    blinking: Boolean,
    facingRight: Boolean,
) {
    // Mirror horizontally when facing RIGHT so both profiles stay razor sharp!
    val mirror = if (facingRight) -1f else 1f
    val pivotX = ox + 14f * p
    fun mx(x: Float, w: Float): Float = if (facingRight) pivotX + (14f - x - w) * p else ox + x * p
    fun mpx(x: Float, y: Float, w: Float, h: Float, col: Color) {
        drawRect(col, Offset(mx(x, w), oy + y * p), Size(w * p + 0.55f, h * p + 0.55f))
    }
    fun mpxBox(x: Float, y: Float, w: Float, h: Float, fill: Color) {
        mpx(x - 0.8f, y - 0.8f, w + 1.6f, h + 1.6f, pal.outline)
        mpx(x, y, w, h, fill)
    }

    // 1. Back leg (slightly darker jeans for depth!)
    val backLegX = 11.4f - legSwing * 0.85f
    mpxBox(backLegX, 25.5f, 4.8f, 12.2f, pal.pntDark)
    mpx(backLegX, 36.2f, 4.8f, 1.8f, pal.ripCuff)
    mpxBox(backLegX - 2.4f, 38.2f, 7.2f, 3.4f, pal.shoeMain)
    mpx(backLegX - 2.4f, 40.6f, 7.2f, 1.2f, pal.shoeSole)

    // 2. Backpack protruding cleanly off back (faithful to MiniDayZ profile!)
    val tY = 14.4f + breath
    val bpTop = tY + 0.8f - bpBounce
    val bpW = when (eq.backpackId) {
        "mochila_chica" -> 4.6f
        "mochila_militar" -> 6.8f
        else -> 5.8f
    }
    val bpH = if (eq.backpackId == "mochila_militar") 11.2f else 9.6f
    mpxBox(17.2f, bpTop, bpW, bpH, pal.bpMid)
    mpx(17.2f, bpTop + bpH - 2.0f, bpW, 2.0f, pal.bpDark)
    mpx(17.8f, bpTop + 0.8f, bpW - 1.2f, 2.6f, pal.bpHi)
    if (eq.backpackId == "mochila_grande" || eq.backpackId == "mochila_militar") {
        val matCol = if (eq.backpackId == "mochila_militar") Color(0xFF536943) else Color(0xFFA08F67)
        mpxBox(17.8f, bpTop - 2.2f, 3.8f, 2.4f, matCol)
    }

    // 3. Front leg (lit jeans + knee rip + black/white skate sneaker stripe!)
    val frontLegX = 11.4f + legSwing * 0.85f
    mpxBox(frontLegX, 25.5f, 5.2f, 12.2f, pal.pntMid)
    mpx(frontLegX + 0.4f, 26.2f, 2.0f, 10.0f, pal.pntHi)
    mpx(frontLegX + 0.4f, 31.2f, 2.2f, 1.2f, pal.ripCuff) // knee rip
    mpx(frontLegX, 36.2f, 5.2f, 1.8f, pal.ripCuff) // rolled cuff
    mpxBox(frontLegX - 2.8f, 38.2f, 8.0f, 3.4f, pal.shoeMain)
    mpx(frontLegX - 2.2f, 39.2f, 5.0f, 1.0f, pal.shoeTrim) // skate stripe
    mpx(frontLegX - 2.8f, 40.6f, 8.0f, 1.2f, pal.shoeSole)

    // 4. Side Torso (leather jacket + shoulder strap + zipper gleam)
    mpxBox(9.2f, tY, 9.2f, 12.6f, pal.jktMid)
    mpx(9.2f, tY + 11.0f, 9.2f, 1.6f, pal.jktDeep)
    mpx(9.6f, tY + 0.8f, 1.2f, 10.0f, pal.zipper)
    mpx(12.2f, tY, 2.2f, 8.6f, pal.strap)
    mpx(14.8f, tY + 1.0f, 2.8f, 9.6f, pal.jktDark)

    // 5. Swinging Arm + Hand + Weapon
    val armX = 12.0f + armSwing * 0.75f
    mpxBox(armX, tY + 1.6f, 4.0f, 9.8f, pal.jktMid)
    mpx(armX + 0.5f, tY + 2.2f, 1.4f, 7.6f, pal.jktHi)
    mpx(armX, tY + 9.8f, 4.0f, 1.6f, pal.jktDeep)
    mpxBox(armX + 0.3f, tY + 11.4f, 3.2f, 2.8f, pal.skinLit)

    val wStartX = if (facingRight) pivotX + (14f - armX - 1.0f) * p else ox + (armX + 1.0f) * p
    drawWeapon(ox, oy, p, (wStartX - ox) / p, tY + 12.4f, eq.weaponId, angleRight = facingRight, pal.outline)

    // 6. Side Head + Ribbed Beanie + Expressive eye/blink + Nose + Optional Mask
    val hY = 1.6f + breath * 0.8f
    mpxBox(11.4f, hY + 11.2f, 4.6f, 2.4f, pal.skinShade)
    mpxBox(8.6f, hY + 5.2f, 9.4f, 7.0f, pal.skinLit)
    mpx(7.8f, hY + 8.0f, 1.0f, 2.0f, pal.skinLit) // nose profile
    mpx(13.6f, hY + 5.0f, 4.4f, 5.2f, pal.hair) // side hair
    mpx(8.6f, hY + 4.8f, 9.4f, 1.8f, pal.hair) // bangs
    mpxBox(14.0f, hY + 7.4f, 1.8f, 2.6f, pal.skinMid) // ear
    if (blinking) {
        mpx(9.6f, hY + 8.3f, 2.4f, 0.7f, pal.eye)
    } else {
        mpx(9.4f, hY + 7.2f, 2.8f, 0.8f, pal.hair)
        mpx(9.8f, hY + 8.1f, 2.0f, 1.6f, pal.eye)
        mpx(10.0f, hY + 8.2f, 0.7f, 0.7f, Color(0xFFF5F2EA))
    }
    drawBeanie(ox, oy, p, pal, if (facingRight) 9.2f else 8.0f, hY, width = 10.8f, height = 5.6f)

    // Side Mask / Protruding Gas Mask Filter!
    drawMask28x44(ox, oy, p, if (facingRight) 10.0f else 8.6f, hY + 5.2f, if (facingRight) SpriteDir.RIGHT else SpriteDir.LEFT, eq.maskId, pal.outline)
    // Suppress unused mirror warning logically
    if (mirror == 0f) return
}

private fun DrawScope.drawFrontLeg(
    ox: Float,
    oy: Float,
    p: Float,
    pal: HeroPalette,
    gx: Float,
    gy: Float,
    hasRip: Boolean,
) {
    pxBox(ox, oy, p, gx, gy, 5.0f, 11.4f, pal.pntMid, pal.outline)
    px(ox, oy, p, gx + 0.6f, gy + 0.6f, 1.8f, 9.2f, pal.pntHi)
    px(ox, oy, p, gx + 3.8f, gy + 0.6f, 1.2f, 10.0f, pal.pntDark)
    if (hasRip) {
        px(ox, oy, p, gx + 1.0f, gy + 5.6f, 2.6f, 1.2f, pal.ripCuff)
        px(ox, oy, p, gx + 1.4f, gy + 6.0f, 1.6f, 0.6f, pal.skinMid)
    }
    // Rolled denim cuff
    px(ox, oy, p, gx, gy + 10.2f, 5.0f, 1.6f, pal.ripCuff)
    // Skate sneaker or rugged work boot
    pxBox(ox, oy, p, gx - 0.6f, gy + 12.2f, 6.2f, 3.2f, pal.shoeMain, pal.outline)
    px(ox, oy, p, gx + 0.2f, gy + 13.0f, 4.6f, 0.9f, pal.shoeTrim)
    px(ox, oy, p, gx - 0.6f, gy + 14.5f, 6.2f, 1.1f, pal.shoeSole)
}

private fun DrawScope.drawBeanie(
    ox: Float,
    oy: Float,
    p: Float,
    pal: HeroPalette,
    gx: Float,
    gy: Float,
    width: Float,
    height: Float,
) {
    pxBox(ox, oy, p, gx + 1.0f, gy, width - 2.0f, height - 1.6f, pal.hatMid, pal.outline)
    // Ribbed knit stripes
    var rx = gx + 1.8f
    while (rx < gx + width - 2.0f) {
        px(ox, oy, p, rx, gy + 0.6f, 0.9f, height - 2.2f, pal.hatHi)
        rx += 2.2f
    }
    // Folded brim cuff
    pxBox(ox, oy, p, gx, gy + height - 2.4f, width, 2.6f, pal.hatDark, pal.outline)
    px(ox, oy, p, gx + 0.6f, gy + height - 2.0f, width - 1.2f, 0.9f, pal.hatHi)
}

private fun DrawScope.drawMask28x44(
    ox: Float,
    oy: Float,
    p: Float,
    fx: Float,
    fy: Float,
    dir: SpriteDir,
    maskId: String?,
    outline: Color,
) {
    if (maskId == null || dir == SpriteDir.BACK) return
    if (maskId == "mascara_gas") {
        val rubber = Color(0xFF2B2F30)
        val bezel = Color(0xFF5A6266)
        val lens = Color(0xFF6B9299)
        val glint = Color(0xFFC8EDF5)
        when (dir) {
            SpriteDir.FRONT -> {
                pxBox(ox, oy, p, fx + 0.4f, fy + 1.6f, 10.0f, 5.4f, rubber, outline)
                pxBox(ox, oy, p, fx + 1.0f, fy + 2.0f, 3.2f, 2.4f, lens, bezel, 0.4f)
                px(ox, oy, p, fx + 1.4f, fy + 2.2f, 1.0f, 0.8f, glint)
                pxBox(ox, oy, p, fx + 6.6f, fy + 2.0f, 3.2f, 2.4f, lens, bezel, 0.4f)
                px(ox, oy, p, fx + 7.0f, fy + 2.2f, 1.0f, 0.8f, glint)
                pxBox(ox, oy, p, fx + 3.8f, fy + 4.4f, 3.2f, 2.6f, bezel, outline, 0.5f)
                px(ox, oy, p, fx + 4.5f, fy + 5.0f, 1.8f, 1.4f, Color(0xFF1A1C1E))
            }
            SpriteDir.LEFT -> {
                pxBox(ox, oy, p, fx - 1.2f, fy + 1.8f, 7.0f, 5.2f, rubber, outline)
                pxBox(ox, oy, p, fx + 0.2f, fy + 2.2f, 3.0f, 2.2f, lens, bezel, 0.4f)
                px(ox, oy, p, fx + 0.6f, fy + 2.4f, 1.0f, 0.8f, glint)
                pxBox(ox, oy, p, fx - 3.2f, fy + 4.2f, 2.6f, 2.4f, bezel, outline, 0.5f)
            }
            SpriteDir.RIGHT -> {
                pxBox(ox, oy, p, fx + 3.4f, fy + 1.8f, 7.0f, 5.2f, rubber, outline)
                pxBox(ox, oy, p, fx + 6.2f, fy + 2.2f, 3.0f, 2.2f, lens, bezel, 0.4f)
                px(ox, oy, p, fx + 7.6f, fy + 2.4f, 1.0f, 0.8f, glint)
                pxBox(ox, oy, p, fx + 9.8f, fy + 4.2f, 2.6f, 2.4f, bezel, outline, 0.5f)
            }
            SpriteDir.BACK -> Unit
        }
    } else if (maskId == "mascara_polvo") {
        val cloth = Color(0xFFD1CCC2)
        val shade = Color(0xFF9E998F)
        when (dir) {
            SpriteDir.FRONT -> {
                pxBox(ox, oy, p, fx + 1.0f, fy + 3.4f, 8.8f, 3.4f, cloth, outline, 0.5f)
                px(ox, oy, p, fx + 1.0f, fy + 5.6f, 8.8f, 1.2f, shade)
            }
            SpriteDir.LEFT -> pxBox(ox, oy, p, fx - 0.6f, fy + 3.4f, 5.6f, 3.2f, cloth, outline, 0.5f)
            SpriteDir.RIGHT -> pxBox(ox, oy, p, fx + 4.2f, fy + 3.4f, 5.6f, 3.2f, cloth, outline, 0.5f)
            SpriteDir.BACK -> Unit
        }
    }
}

private fun DrawScope.drawWeapon(
    ox: Float,
    oy: Float,
    p: Float,
    hx: Float,
    hy: Float,
    weaponId: String,
    angleRight: Boolean,
    outline: Color,
) {
    val dir = if (angleRight) 1f else -1f
    val (main, hi, grip, thick, len) = when (weaponId) {
        "cuchillo_cocina" -> WeaponStyle(Color(0xFFC2CFD6), Color(0xFFF2F7FA), Color(0xFF262220), 2.1f * p, 9.5f * p)
        "bate_beisbol" -> WeaponStyle(Color(0xFFC9A06B), Color(0xFFE5C99C), Color(0xFF221F1C), 3.0f * p, 14.5f * p)
        else -> WeaponStyle(Color(0xFF8C6239), Color(0xFFB38557), Color(0xFF54391F), 2.2f * p, 13.0f * p)
    }
    val start = Offset(ox + hx * p, oy + hy * p)
    val end = Offset(start.x + dir * len * 0.72f, start.y - len * 0.58f)
    drawLine(outline, start, end, strokeWidth = thick + 1.8f * p)
    drawLine(main, start, end, strokeWidth = thick)
    drawLine(hi, start + Offset(dir * 0.6f * p, -0.8f * p), end, strokeWidth = thick * 0.36f)
    drawLine(grip, start, Offset(start.x + dir * len * 0.24f, start.y - len * 0.19f), strokeWidth = thick * 1.08f)
}

private data class WeaponStyle(
    val main: Color,
    val hi: Color,
    val grip: Color,
    val thick: Float,
    val len: Float,
)

/**
 * High-density 28×22 articulated Max sprite matching the reference shepherd/heeler companion:
 * charcoal saddle back, warm tan chest/snout/eyebrows/legs, bouncing pointy ears, wagging bushy tail,
 * red collar with shining gold tag, and paw dust puffs while trotting!
 */
fun DrawScope.drawDetailedPixelMax(
    cx: Float,
    cy: Float,
    tileSize: Float,
    walkAnim: Float,
    moving: Boolean,
    pulse: Float,
    dir: SpriteDir,
    alert: Boolean,
) {
    val p = tileSize * 0.033f
    val outline = Color(0xFF171513)
    val back = Color(0xFF3E3B36)
    val backHi = Color(0xFF5C574E)
    val tan = Color(0xFFC9955E)
    val tanDark = Color(0xFF9C6D3F)
    val collar = Color(0xFFB8322F)
    val gold = Color(0xFFFFD447)

    val trot = if (moving) sin(walkAnim * 1.25f).toFloat() else 0f
    val bob = if (moving) abs(cos(walkAnim * 1.25f)).toFloat() * 1.4f else sin(pulse * 6.28f).toFloat() * 0.3f
    val ox = cx - 14f * p
    val oy = cy - 11f * p - bob * p

    // Soft oval shadow
    drawOval(
        color = Color(0x60000000),
        topLeft = Offset(cx - 10f * p, cy + 5.8f * p),
        size = Size(20f * p, 4.4f * p),
    )

    // Tiny paw dust puff while trotting
    if (moving) {
        val phase = ((walkAnim * 0.5f) % 1f).let { if (it < 0f) it + 1f else it }
        val dx = cx + (if (dir == SpriteDir.LEFT) 8f else -8f) * p
        drawRect(Color(0xFFCFC8B8).copy(alpha = (1f - phase) * 0.4f), Offset(dx, cy + (5.2f - phase * 3f) * p), Size(2.6f * p, 1.8f * p))
    }

    when (dir) {
        SpriteDir.LEFT, SpriteDir.RIGHT -> {
            val facingRight = dir == SpriteDir.RIGHT
            fun mx(x: Float, w: Float): Float = if (facingRight) cx + (14f - x - w) * p else ox + x * p
            fun mpx(x: Float, y: Float, w: Float, h: Float, col: Color) {
                drawRect(col, Offset(mx(x, w), oy + y * p), Size(w * p + 0.55f, h * p + 0.55f))
            }
            fun mpxBox(x: Float, y: Float, w: Float, h: Float, fill: Color) {
                mpx(x - 0.8f, y - 0.8f, w + 1.6f, h + 1.6f, outline)
                mpx(x, y, w, h, fill)
            }

            val wag = sin(pulse * 12f).toFloat() * 1.8f
            // Bushy wagging tail
            mpxBox(20.6f, 6.2f + wag, 5.2f, 2.8f, back)
            mpx(22.0f, 6.6f + wag, 3.2f, 1.2f, tan)

            // Back legs
            mpxBox(16.6f + trot * 2.2f, 11.4f, 2.8f, 6.0f, tanDark)
            mpxBox(8.2f - trot * 2.2f, 11.4f, 2.8f, 6.0f, tanDark)
            // Body saddle
            mpxBox(7.2f, 7.2f, 14.2f, 6.8f, back)
            mpx(8.0f, 7.6f, 11.8f, 2.2f, backHi)
            mpx(7.4f, 11.2f, 10.6f, 2.6f, tan)
            // Front legs
            mpxBox(18.0f - trot * 2.2f, 11.8f, 3.0f, 6.0f, tan)
            mpxBox(9.4f + trot * 2.2f, 11.8f, 3.0f, 6.0f, tan)

            // Head + snout + eyebrows + ears
            val earBounce = if (moving) abs(trot) * 0.9f else 0f
            mpxBox(6.8f, 1.0f - earBounce, 2.6f, 3.6f, back)
            mpxBox(9.8f, 1.2f - earBounce, 2.6f, 3.6f, back)
            mpx(7.3f, 1.8f - earBounce, 1.4f, 2.0f, tan)
            mpxBox(4.8f, 4.0f, 8.2f, 6.4f, back)
            mpxBox(1.8f, 6.2f, 4.6f, 3.8f, tan) // warm tan snout
            mpx(1.6f, 6.2f, 1.8f, 1.6f, Color(0xFF141312)) // nose
            mpx(5.2f, 6.0f, 1.6f, 1.4f, Color(0xFF141312)) // eye
            mpx(5.4f, 5.2f, 1.4f, 0.8f, tan) // expressive eyebrow dot
            // Red collar + glowing gold tag!
            mpxBox(7.8f, 9.8f, 5.4f, 2.0f, collar)
            mpxBox(5.8f, 11.6f, 2.4f, 2.4f, gold)
        }
        SpriteDir.FRONT -> {
            val earBounce = if (moving) abs(trot) * 0.8f else 0f
            pxBox(ox, oy, p, 8.4f, 1.4f - earBounce, 2.8f, 3.8f, back, outline)
            pxBox(ox, oy, p, 16.8f, 1.4f - earBounce, 2.8f, 3.8f, back, outline)
            px(ox, oy, p, 9.0f, 2.2f - earBounce, 1.4f, 2.0f, tan)
            px(ox, oy, p, 17.6f, 2.2f - earBounce, 1.4f, 2.0f, tan)
            pxBox(ox, oy, p, 8.8f, 11.6f + trot * 1.4f, 3.2f, 6.2f, tan, outline)
            pxBox(ox, oy, p, 16.0f, 11.6f - trot * 1.4f, 3.2f, 6.2f, tan, outline)
            pxBox(ox, oy, p, 8.0f, 8.0f, 12.0f, 6.2f, back, outline)
            px(ox, oy, p, 10.0f, 9.8f, 8.0f, 4.2f, tan)
            pxBox(ox, oy, p, 9.0f, 3.8f, 10.0f, 6.4f, back, outline)
            px(ox, oy, p, 11.2f, 6.8f, 5.6f, 3.2f, tan)
            px(ox, oy, p, 12.8f, 7.0f, 2.4f, 1.6f, Color(0xFF141312))
            px(ox, oy, p, 10.8f, 5.6f, 1.6f, 1.6f, Color(0xFF141312))
            px(ox, oy, p, 15.6f, 5.6f, 1.6f, 1.6f, Color(0xFF141312))
            pxBox(ox, oy, p, 9.6f, 9.8f, 8.8f, 2.0f, collar, outline)
            pxBox(ox, oy, p, 12.8f, 11.2f, 2.4f, 2.4f, gold, outline)
        }
        SpriteDir.BACK -> {
            val wag = sin(pulse * 12f).toFloat() * 1.8f
            pxBox(ox, oy, p, 8.4f, 1.4f, 2.8f, 3.8f, back, outline)
            pxBox(ox, oy, p, 16.8f, 1.4f, 2.8f, 3.8f, back, outline)
            pxBox(ox, oy, p, 8.8f, 11.6f - trot * 1.4f, 3.2f, 6.2f, tanDark, outline)
            pxBox(ox, oy, p, 16.0f, 11.6f + trot * 1.4f, 3.2f, 6.2f, tanDark, outline)
            pxBox(ox, oy, p, 8.0f, 8.0f, 12.0f, 6.2f, back, outline)
            px(ox, oy, p, 9.2f, 8.4f, 9.6f, 2.4f, backHi)
            pxBox(ox, oy, p, 9.0f, 3.8f, 10.0f, 6.2f, back, outline)
            pxBox(ox, oy, p, 9.6f, 9.8f, 8.8f, 1.8f, collar, outline)
            pxBox(ox, oy, p, 12.6f + wag * 0.8f, 6.6f, 2.8f, 4.6f, backHi, outline)
        }
    }

    if (alert) {
        val bx = cx
        val by = oy - 4.4f * p
        drawCircle(outline, p * 3.4f, Offset(bx, by))
        drawCircle(gold, p * 2.8f, Offset(bx, by))
        drawRect(outline, Offset(bx - p * 0.6f, by - p * 1.7f), Size(p * 1.2f, p * 2.2f))
        drawRect(outline, Offset(bx - p * 0.6f, by + p * 0.9f), Size(p * 1.2f, p * 0.9f))
    }
}
