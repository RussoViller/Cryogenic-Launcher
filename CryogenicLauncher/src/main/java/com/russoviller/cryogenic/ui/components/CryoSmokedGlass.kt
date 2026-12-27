/*
 * Cryogenic Launcher
 * Copyright (C) 2026 RussoViller
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3 of the License.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 *
 * Additional terms under Section 7 of the License: see RVCLapk1.2.md, Section 3.
 */

package com.russoviller.cryogenic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Vidro para telas de ler e escolher. O vidro comum do Liquid Glass é quase transparente e, com um wallpaper claro, o texto some; já um
 * fundo escuro e chapado parece que o Liquid Glass está desligado. Aqui o vidro continua sendo vidro (fundo refratado, película, brilho
 * em cima e embaixo, aro claro), só que fumê: o tom escuro do tema entra dentro dele, na medida para o texto branco aparecer.
 */

/** Painel. [depth] = o quanto ele é fumê: menos de 1 quando o texto fica em peças ([cryoGlassTile]), mais de 1 com texto direto nele. */
fun Modifier.cryoSmokedGlass(radius: Dp, depth: Float = 1f, glow: Boolean = true): Modifier {
    val shape = RoundedCornerShape(radius); val ice = CryoGlassColors.Ice; val deep = CryoGlassColors.Deep; val navy = CryoGlassColors.Navy
    if (!cryoLiquid) return this.clip(shape)
        .background(Brush.verticalGradient(listOf(lerp(deep, navy, 0.55f).copy(alpha = 0.95f), deep.copy(alpha = 0.97f))))
        .border(1.2.dp, Brush.linearGradient(listOf(ice.copy(alpha = 0.70f), ice.copy(alpha = 0.18f), CryoGlassColors.Aurora.copy(alpha = 0.45f))), shape)
    val lens = !CryoTheme.inGame && CryoBackdrop.supported
    //sem o fundo refratado (Android 12 ou menos) o wallpaper passa nítido por trás: precisa de um pouco mais de tom
    val k = depth * if (lens && CryoBackdrop.layer != null) 1.12f else 1.25f
    val clear = if (lens && CryoBackdrop.layer != null) 0.30f else 0.62f
    val look = if (!cryoLiquidSmoked) GlassLook(
        //Liquid Glass 1.0: quase só o vidro
        top = navy.copy(alpha = 0.58f * clear), bottom = deep.copy(alpha = 0.70f * (clear + 0.1f)),
        frostTop = 0.17f, frostMiddle = 0.06f, frostBottom = 0.10f, sheenTop = 0.30f, sheenMiddle = 0.06f, sheenBottom = 0.24f,
        corner = 0.22f, ring = 0.20f, innerRing = 0.08f, ice = ice, rim = cryoLiquidRim(1f), refracts = lens
    ) else GlassLook(
        top = lerp(deep, navy, 0.6f).copy(alpha = (0.50f * k).coerceAtMost(0.92f)), bottom = deep.copy(alpha = (0.62f * k).coerceAtMost(0.94f)),
        frostTop = 0.08f, frostMiddle = 0.02f, frostBottom = 0.07f, sheenTop = 0.24f, sheenMiddle = 0.03f, sheenBottom = 0.22f,
        corner = 0.15f, ring = 0.24f, innerRing = 0.09f, ice = ice, rim = cryoLiquidRim(1f), refracts = lens
    )
    return this.then(if (glow) Modifier.cryoGlow(radius) else Modifier).glassShadow(radius).clip(shape).glassPane(look, shape)
}

/**
 * Peça de vidro dentro de um painel: botão, linha de lista, campo. Não refrata de novo (o painel já faz isso): é um degradê só com o
 * tom, a película e os brilhos somados, mais o aro. [active] = escolhida. [fade] é lido no desenho (0 = não aparece).
 */
fun Modifier.cryoGlassTile(radius: Dp, active: Boolean = false, accent: Color = Color.Unspecified, fade: () -> Float = { 1f }): Modifier = this.clip(RoundedCornerShape(radius)).drawWithCache {
    val ice = if (accent == Color.Unspecified) CryoGlassColors.Ice else accent; val deep = CryoGlassColors.Deep; val h = size.height.coerceAtLeast(1f)
    val r = radius.toPx().coerceAtMost(size.minDimension / 2f)
    if (!cryoLiquid) {
        val line = 1.dp.toPx(); val fill = if (active) ice.copy(alpha = 0.17f) else Color.White.copy(alpha = 0.055f); val edge = if (active || accent != Color.Unspecified) ice.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.12f)
        return@drawWithCache onDrawWithContent {
            val a = fade(); drawRoundRect(fill, cornerRadius = CornerRadius(r), alpha = a); drawContent()
            drawRoundRect(edge, Offset(line / 2f, line / 2f), Size(size.width - line, size.height - line), CornerRadius(r - line / 2f), Stroke(line), alpha = a)
        }
    }
    val clear = !cryoLiquidSmoked
    val look = if (clear) GlassLook(
        top = Color.White.copy(alpha = if (active) 0.20f else 0.07f), bottom = ice.copy(alpha = if (active) 0.20f else 0.05f),
        frostTop = 0.08f, frostMiddle = 0.02f, frostBottom = 0.04f, sheenTop = if (active) 0.30f else 0.20f, sheenMiddle = 0.02f, sheenBottom = if (active) 0.34f else 0.18f,
        corner = 0f, ring = 0f, innerRing = 0f, ice = ice, rim = cryoLiquidRim(), refracts = false
    ) else GlassLook(
        top = (if (active) lerp(deep, ice, 0.42f) else deep).copy(alpha = if (active) 0.60f else 0.38f), bottom = (if (active) lerp(deep, CryoGlassColors.Aurora, 0.26f) else deep).copy(alpha = if (active) 0.66f else 0.52f),
        frostTop = 0.08f, frostMiddle = 0.02f, frostBottom = 0.08f, sheenTop = if (active) 0.34f else 0.27f, sheenMiddle = 0.02f, sheenBottom = if (active) 0.42f else 0.26f,
        corner = 0f, ring = 0f, innerRing = 0f, ice = ice, rim = cryoLiquidRim(), refracts = false
    )
    val band = minOf(h * 0.5f, 26.dp.toPx())
    val stops = listOf(0f, band * 0.25f, band * 0.5f, band, h / 2f, h - band, h - band * 0.5f, h).map { (it / h).coerceIn(0f, 1f) }.distinct().sorted()
    val fill = Brush.verticalGradient(*stops.map { it to look.column(it, h, band) }.toTypedArray())
    val wide = (if (active) 1.7.dp else 1.3.dp).toPx(); val rim = if (accent != Color.Unspecified && !active) Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f), ice.copy(alpha = 0.35f), ice.copy(alpha = 0.85f))) else cryoLiquidRim(if (active) 1.1f else 0.78f)
    val inset = wide + 1.2.dp.toPx(); val thin = 0.9.dp.toPx(); val inner = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.Transparent, ice.copy(alpha = 0.22f)))
    onDrawWithContent {
        val a = fade()
        if (a > 0.01f) {
            drawRoundRect(fill, cornerRadius = CornerRadius(r), alpha = a)
            drawRoundRect(inner, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), CornerRadius((r - inset).coerceAtLeast(0f)), alpha = a, style = Stroke(thin))
        }
        drawContent()
        if (a > 0.01f) drawRoundRect(rim, Offset(wide / 2f, wide / 2f), Size(size.width - wide, size.height - wide), CornerRadius((r - wide / 2f).coerceAtLeast(0f)), alpha = a, style = Stroke(wide))
    }
}

/** Pastilha cheia, na cor do tema, com o brilho de vidro no Liquid Glass: ícones, marcadores e o que está escolhido. */
fun Modifier.cryoGlassGem(radius: Dp, from: Color = CryoGlassColors.Ice, to: Color = CryoGlassColors.Aurora, fade: () -> Float = { 1f }): Modifier = this.clip(RoundedCornerShape(radius)).drawWithCache {
    val r = CornerRadius(radius.toPx().coerceAtMost(size.minDimension / 2f)); val fill = Brush.linearGradient(listOf(from, to)); val liquid = cryoLiquid
    val gloss = Brush.verticalGradient(0f to Color.White.copy(alpha = 0.55f), 0.45f to Color.White.copy(alpha = 0.08f), 1f to Color.White.copy(alpha = 0.14f)); val wide = 1.2.dp.toPx(); val rim = cryoLiquidRim(0.9f)
    onDrawBehind {
        val a = fade(); if (a <= 0.01f) return@onDrawBehind
        drawRoundRect(fill, cornerRadius = r, alpha = a)
        if (liquid) { drawRoundRect(gloss, cornerRadius = r, alpha = a); drawRoundRect(rim, Offset(wide / 2f, wide / 2f), Size(size.width - wide, size.height - wide), CornerRadius((r.x - wide / 2f).coerceAtLeast(0f)), alpha = a, style = Stroke(wide)) }
    }
}
