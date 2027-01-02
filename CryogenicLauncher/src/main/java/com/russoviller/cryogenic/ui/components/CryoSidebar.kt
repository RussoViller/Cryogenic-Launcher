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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.ui.base.DesktopMode
import com.russoviller.cryogenic.ui.screens.game.BootText
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/*
 * A barra lateral: a marca em cima e, embaixo, os botões como placas de gelo dentro de um painel de vidro. A placa acesa é uma só e
 * desliza até o botão escolhido. Nada aqui se mexe sozinho (fora a logo): a barra está em todas as telas e não pode custar quadros.
 */

@Immutable
data class CryoNavEntry(
    val icon: Painter,
    val label: String,
    val selected: Boolean,
    /** false: imagem colorida (ícone de CryoMod), desenhada sem tinta e recortada */
    val tintIcon: Boolean = true,
    val onClick: () -> Unit
)

/** Quantos botões aparecem de cara; do oitavo em diante é só rolar. */
private const val IN_VIEW = 7
private val PanelPad = 8.dp
private val RowGap = 5.dp

private val PlateRadius = 14.dp
private val PlateShape = RoundedCornerShape(PlateRadius)
private val TileShape = RoundedCornerShape(10.dp)
private val PanelRadius = 22.dp

/** No modo desktop a barra é a do Launcher de PC: a do celular, só que maior. */
private const val DESKTOP_SCALE = 1.24f

/** [entries] = todos os botões, na ordem. */
@Composable
fun CryoSidebar(
    entries: List<CryoNavEntry>, footer: String, modifier: Modifier = Modifier,
    /** Barra presa do lado direito da tela (o respiro fica do lado de fora). */
    onRight: Boolean = false
) {
    val body = @Composable { SidebarBody(entries, footer, modifier, onRight) }
    if (!DesktopMode.active) return body()
    val base = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(base.density * DESKTOP_SCALE, base.fontScale), content = body)
}

@Composable
private fun SidebarBody(entries: List<CryoNavEntry>, footer: String, modifier: Modifier, onRight: Boolean) {
    Column(
        modifier = modifier
            .width(if (DesktopMode.active) 190.dp else 172.dp)
            .fillMaxHeight()
            .padding(start = if (onRight) 0.dp else 10.dp, end = if (onRight) 10.dp else 0.dp, top = 6.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BrandPlate(version = footer)
        val slab = remember { IceSlab() }
        slab.Animate()
        val slabColors = CryoTheme.spec.gradient ?: listOf(CryoGlassColors.IceSoft, CryoGlassColors.Ice, CryoGlassColors.Aurora)
        val scroll = rememberScrollState()
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (cryoLiquid) Modifier.cryoSmokedGlass(PanelRadius, depth = 0.62f) else Modifier.cryoGlass(shape = cryoGlassShape(PanelRadius), cornerRadius = PanelRadius).coldShade(PanelRadius, 0.36f, 0.50f))
        ) {
            //os primeiros botões ocupam a altura toda do painel: o seguinte começa bem na beirada, sem aparecer pela metade
            val tall = ((maxHeight - PanelPad - RowGap * IN_VIEW) / IN_VIEW).coerceIn(32.dp, 46.dp)
            val selected = entries.indexOfFirst { it.selected }
            ShowSelected(scroll, selected, tall)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(PanelPad)
                    //sem item selecionado a placa some (não aponta para o botão de outra tela)
                    .then(if (selected >= 0) Modifier.alone(SlabPainter(slab, slabColors, CryoGlassColors.Ice, CryoGlassColors.Deep, cryoLiquid)) else Modifier),
                verticalArrangement = Arrangement.spacedBy(RowGap)
            ) { entries.forEach { NavPlate(it, slab, tall) } }
            ScrollRail(scroll, Modifier.align(if (onRight) Alignment.CenterStart else Alignment.CenterEnd))
        }
    }
}

/** A tela de agora pode ser a de um botão lá de baixo: ele vem para a parte que aparece. */
@Composable
private fun ShowSelected(scroll: ScrollState, selected: Int, tall: Dp) {
    val density = LocalDensity.current
    LaunchedEffect(selected, tall) {
        if (selected < 0) return@LaunchedEffect
        val view = snapshotFlow { scroll.viewportSize }.first { it > 0 }
        with(density) {
            val top = (tall + RowGap) * selected; val bottom = top + tall + PanelPad * 2
            when {
                top.roundToPx() < scroll.value -> scroll.animateScrollTo(top.roundToPx())
                bottom.roundToPx() > scroll.value + view -> scroll.animateScrollTo(bottom.roundToPx() - view)
            }
        }
    }
}

/** A régua da rolagem, na beirada do painel: mostra que tem mais botões embaixo, e some quando todos cabem. */
@Composable
private fun ScrollRail(scroll: ScrollState, modifier: Modifier) {
    val more by remember(scroll) { derivedStateOf { scroll.maxValue in 1 until Int.MAX_VALUE } }
    if (!more) return
    val ice = CryoGlassColors.Ice; val aurora = CryoGlassColors.Aurora
    Box(
        modifier.fillMaxHeight().padding(vertical = PanelRadius, horizontal = 1.8.dp).width(2.5.dp).drawWithCache {
            val round = CornerRadius(size.width / 2f); val lit = Brush.verticalGradient(listOf(ice, aurora))
            onDrawBehind {
                drawRoundRect(Color.White.copy(alpha = 0.16f), cornerRadius = round)
                val view = scroll.viewportSize.toFloat(); val all = view + scroll.maxValue; if (all <= 0f) return@onDrawBehind
                val h = size.height * view / all; drawRoundRect(lit, Offset(0f, size.height * scroll.value / all), Size(size.width, h), round)
            }
        }
    )
}

/** Escurece o vidro por baixo do que está escrito: dá para ler por cima de qualquer wallpaper. */
private fun Modifier.coldShade(radius: Dp, top: Float, bottom: Float): Modifier = drawWithCache {
    val deep = CryoGlassColors.Deep
    val fill = Brush.verticalGradient(listOf(lerp(CryoGlassColors.Navy, deep, 0.45f).copy(alpha = top), deep.copy(alpha = bottom)))
    val inset = 1.5.dp.toPx(); val round = CornerRadius(radius.toPx() - inset)
    onDrawBehind { drawRoundRect(fill, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), round) }
}

// ------------------------------------------------------------------ a marca

/** A logo dentro de uma mira de gelo, o nome e a versão, numa placa com cristais no canto. */
@Composable
private fun BrandPlate(version: String) {
    val ice = CryoGlassColors.Ice; val soft = CryoGlassColors.IceSoft; val aurora = CryoGlassColors.Aurora; val deep = CryoGlassColors.Deep
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .then(if (cryoLiquid) Modifier.cryoSmokedGlass(PanelRadius, depth = 0.95f) else Modifier.cryoGlass(shape = cryoGlassShape(PanelRadius), glow = true, cornerRadius = PanelRadius).coldShade(PanelRadius, 0.62f, 0.74f))
            .drawWithCache {
                //cristais crescendo do canto de baixo, atrás do nome
                fun shard(x: Float, tall: Float, wide: Float, lean: Float) = Path().apply { moveTo(x - wide, size.height); lineTo(x + lean - wide * 0.55f, size.height - tall * 0.72f); lineTo(x + lean, size.height - tall); lineTo(x + lean + wide * 0.6f, size.height - tall * 0.60f); lineTo(x + wide, size.height); close() }
                fun side(x: Float, tall: Float, wide: Float, lean: Float) = Path().apply { moveTo(x + wide * 0.1f, size.height); lineTo(x + lean, size.height - tall); lineTo(x + lean + wide * 0.6f, size.height - tall * 0.60f); lineTo(x + wide, size.height); close() }
                val u = size.height; val w = size.width
                val spots = listOf(floatArrayOf(w * 0.93f, u * 0.86f, u * 0.13f, u * 0.10f), floatArrayOf(w * 0.82f, u * 0.56f, u * 0.10f, -u * 0.05f), floatArrayOf(w * 0.72f, u * 0.34f, u * 0.07f, u * 0.05f))
                val shards = spots.map { shard(it[0], it[1], it[2], it[3]) to side(it[0], it[1], it[2], it[3]) }
                val fill = Brush.verticalGradient(listOf(ice.copy(alpha = 0.44f), aurora.copy(alpha = 0.07f)))
                onDrawBehind { for ((all, dark) in shards) { drawPath(all, fill); drawPath(dark, deep.copy(alpha = 0.24f)) } }
            }
            .padding(start = 7.dp, end = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .drawWithCache {
                    val r = size.minDimension / 2f; val ring = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round); val inset = ring.width / 2f; val box = Size(size.width - ring.width, size.height - ring.width)
                    val shade = Brush.linearGradient(listOf(Color.White, ice, aurora)); val halo = safeRadialGradient(listOf(ice.copy(alpha = 0.50f), ice.copy(alpha = 0.10f), Color.Transparent), Offset(size.width / 2f, size.height / 2f), r * 1.35f)
                    onDrawBehind {
                        drawCircle(halo, r * 1.35f); drawCircle(deep.copy(alpha = 0.80f), r)
                        for (i in 0 until 3) drawArc(shade, -78f + i * 120f, 84f, false, Offset(inset, inset), box, style = ring)
                    }
                }
                .padding(5.dp),
            contentAlignment = Alignment.Center
        ) { CryoAnimatedLogo(modifier = Modifier.fillMaxSize()) }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Box {
                BootText("CRYOGENIC", 17.5.sp, lerp(soft, aurora, 0.5f), Modifier.graphicsLayer { translationX = 1.1.dp.toPx(); translationY = 1.1.dp.toPx(); alpha = 0.55f }, italic = true, fit = 11.sp)
                BootText("CRYOGENIC", 17.5.sp, Color.White, italic = true, fit = 11.sp, brush = Brush.verticalGradient(listOf(Color.White, lerp(Color.White, ice, 0.45f), ice)))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BootText("LAUNCHER", 7.5.sp, CryoGlassColors.Frost, Modifier.weight(1f, fill = false), spacing = 1.2.sp, fit = 5.sp)
                Box(Modifier.clip(CircleShape).background(Brush.horizontalGradient(listOf(ice, aurora))).padding(horizontal = 7.dp, vertical = 1.5.dp)) { BootText(version, 10.sp, deep) }
            }
        }
    }
}

// ------------------------------------------------------------------ os botões

/** Um botão: o ícone numa pastilha, o nome e, na ponta, a luzinha que vira floco quando ele é o escolhido. */
@Composable
private fun NavPlate(entry: CryoNavEntry, slab: IceSlab, tall: Dp) {
    val on by animateFloatAsState(if (entry.selected) 1f else 0f, tween(220), label = "plate"); val liquid = cryoLiquid
    //Liquid Glass: a pastilha do ícone é uma gota acesa, como as da barra de cima
    val gem = liquid && entry.tintIcon
    val interaction = remember { MutableInteractionSource() }; val tile = (tall - 9.dp).coerceIn(23.dp, 34.dp)
    val ice = CryoGlassColors.Ice; val aurora = CryoGlassColors.Aurora; val deep = CryoGlassColors.Deep; val frost = CryoGlassColors.Frost
    Row(
        modifier = Modifier
            .then(if (entry.selected) Modifier.onGloballyPositioned { slab.moveTo(it.positionInParent(), it.size.width, it.size.height) } else Modifier)
            .fillMaxWidth()
            .height(tall)
            .cryoLiquidPress(interaction)
            .then(if (liquid) Modifier.cryoGlassTile(PlateRadius, fade = { 1f - on }) else Modifier.clip(PlateShape).drawWithCache {
                val sw = 1.dp.toPx(); val round = CornerRadius(PlateRadius.toPx()); val edge = CornerRadius(PlateRadius.toPx() - sw / 2f)
                val fill = Brush.verticalGradient(listOf(lerp(deep, ice, 0.10f).copy(alpha = 0.50f), deep.copy(alpha = 0.62f)))
                val rim = Brush.verticalGradient(listOf(lerp(ice, Color.White, 0.35f).copy(alpha = 0.42f), ice.copy(alpha = 0.12f)))
                //a placa apagada some enquanto a acesa chega por baixo
                onDrawBehind {
                    val a = 1f - on; if (a <= 0.01f) return@onDrawBehind
                    drawRoundRect(fill, cornerRadius = round, alpha = a)
                    drawRoundRect(rim, Offset(sw / 2f, sw / 2f), Size(size.width - sw, size.height - sw), edge, alpha = a, style = Stroke(sw))
                }
            })
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = entry.onClick)
            .padding(start = 5.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(tile)
                .clip(TileShape)
                .then(if (gem) Modifier.cryoGlassGem(10.dp, fade = { 1f - on }) else Modifier)
                .drawWithCache {
                    val sw = 1.dp.toPx(); val r = 10.dp.toPx(); val edge = CornerRadius(r - sw / 2f)
                    val cold = Brush.linearGradient(listOf(ice.copy(alpha = 0.38f), aurora.copy(alpha = 0.13f))); val rim = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), ice.copy(alpha = 0.20f)))
                    onDrawBehind {
                        if (!gem) drawRect(cold, alpha = 1f - on)
                        drawRect(deep.copy(alpha = 0.90f), alpha = on)
                        drawRoundRect(rim, Offset(sw / 2f, sw / 2f), Size(size.width - sw, size.height - sw), edge, style = Stroke(sw))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            //a cor anda só no desenho: trocar de tela não refaz o botão a cada quadro
            if (entry.tintIcon) Icon(entry.icon, { lerp(if (gem) deep else Color.White, ice, on) }, null, Modifier.size(tile * 0.6f))
            else Image(entry.icon, null, Modifier.size(tile - 4.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
        }
        val style = MaterialTheme.typography.labelLarge
        BasicText(
            text = entry.label,
            modifier = Modifier.weight(1f).graphicsLayer { translationX = 2.dp.toPx() * on },
            style = style.copy(fontWeight = if (entry.selected) FontWeight.Black else FontWeight.Bold, shadow = if (entry.selected) null else style.shadow),
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            color = { lerp(lerp(Color.White, frost, 0.5f), deep, on) },
            //nome comprido (os dos CryoMods são de quem fez o mod): diminui antes de cortar
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp)
        )
        Box(Modifier.width(14.dp), contentAlignment = Alignment.CenterEnd) {
            if (!liquid) Box(Modifier.size(4.dp, 14.dp).graphicsLayer { alpha = 1f - on }.clip(CircleShape).background(Brush.verticalGradient(listOf(ice.copy(alpha = 0.75f), aurora.copy(alpha = 0.30f)))))
            Icon(painterResource(R.drawable.ic_cryo_snowflake), null, Modifier.size(14.dp).graphicsLayer { alpha = on; rotationZ = -120f * (1f - on); scaleX = on; scaleY = on }, tint = deep.copy(alpha = 0.85f))
        }
    }
}

// ------------------------------------------------------------------ a placa acesa

/** Onde a placa acesa está: a ponta da frente sai antes, a de trás vem depois, e uma luz atravessa ela quando chega. */
@Stable
internal class IceSlab {
    private val top = Animatable(0f); private val bottom = Animatable(0f); private val shine = Animatable(1f)
    private var left by mutableFloatStateOf(0f); private var right by mutableFloatStateOf(0f)
    private var ready by mutableStateOf(false); private var target by mutableStateOf<Pair<Float, Float>?>(null)
    private val body = Path()

    fun moveTo(at: Offset, width: Int, height: Int) {
        left = at.x; right = at.x + width
        val to = at.y to at.y + height; if (target != to) target = to
    }

    @Composable
    fun Animate() {
        val to = target
        LaunchedEffect(to) {
            if (to == null) return@LaunchedEffect
            if (!ready) { top.snapTo(to.first); bottom.snapTo(to.second); ready = true; return@LaunchedEffect }
            val down = to.first > top.value
            val fast = spring<Float>(dampingRatio = 0.78f, stiffness = 640f); val slow = spring<Float>(dampingRatio = 0.66f, stiffness = 260f)
            coroutineScope {
                launch { top.animateTo(to.first, if (down) slow else fast) }
                launch { bottom.animateTo(to.second, if (down) fast else slow) }
                launch { shine.snapTo(0f); shine.animateTo(1f, tween(720, 90, FastOutSlowInEasing)) }
            }
        }
    }

    /** [liquid] = uma gota de vidro lisa, com o brilho em cima, em vez das faces do cristal */
    fun DrawScope.draw(colors: List<Color>, glow: Color, deep: Color, liquid: Boolean) {
        if (!ready) return
        val a = minOf(top.value, bottom.value); val h = maxOf(top.value, bottom.value) - a; val out = 2.dp.toPx(); val x = left - out; val w = right - left + out * 2
        if (w <= 0f || h <= 0f) return
        val r = PlateRadius.toPx(); val round = CornerRadius(minOf(r, h / 2f))
        for (i in 1..4) { val g = i * 1.8.dp.toPx(); drawRoundRect(glow.copy(alpha = 0.20f / i), Offset(x - g, a - g), Size(w + g * 2, h + g * 2), CornerRadius(round.x + g), style = Stroke(2.dp.toPx())) }
        body.rewind(); body.addRoundRect(RoundRect(Rect(x, a, x + w, a + h), round))
        drawPath(body, Brush.linearGradient(colors, Offset(x, a), Offset(x + w, a + h * 0.5f)))
        clipPath(body) {
            fun face(alpha: Float, color: Color, vararg p: Float) = drawPath(Path().apply { moveTo(x + w * p[0], a + h * p[1]); for (i in 2 until p.size step 2) lineTo(x + w * p[i], a + h * p[i + 1]); close() }, color.copy(alpha = alpha))
            if (liquid) drawPath(body, Brush.verticalGradient(0f to Color.White.copy(alpha = 0.62f), 0.42f to Color.White.copy(alpha = 0.10f), 0.70f to Color.Transparent, 1f to Color.White.copy(alpha = 0.26f), startY = a, endY = a + h))
            else {
            //as faces do cristal
            face(0.22f, Color.White, 0f, 0f, 0.27f, 0f, 0.14f, 1f, 0f, 1f)
            face(0.15f, Color.White, 0.50f, 0f, 0.63f, 0f, 0.49f, 1f, 0.36f, 1f)
            face(0.30f, Color.White, 0.78f, 0f, 1f, 0f, 1f, 0.62f)
            face(0.12f, deep, 0.70f, 1f, 1f, 0.62f, 1f, 1f)
            }
            val s = shine.value
            if (s < 1f) { val cx = x - w * 0.2f + w * 1.4f * s; val band = w * 0.20f; drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.75f), Color.Transparent), Offset(cx - band, a), Offset(cx + band, a + h * 0.7f)), Offset(x, a), Size(w, h)) }
        }
        val sw = (if (liquid) 1.8.dp else 1.4.dp).toPx()
        drawRoundRect(Brush.linearGradient(listOf(Color.White, Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.85f)), Offset(x, a), Offset(x + w, a + h)), Offset(x + sw / 2f, a + sw / 2f), Size(w - sw, h - sw), CornerRadius(round.x - sw / 2f), style = Stroke(sw))
    }
}

private data class SlabPainter(val slab: IceSlab, val colors: List<Color>, val glow: Color, val deep: Color, val liquid: Boolean) : AlonePainter {
    //o brilho em volta, e o balanço da mola quando ela chega
    override fun Density.outset(): Float = 24.dp.toPx()
    override fun DrawScope.paint() = with(slab) { draw(colors, glow, deep, liquid) }
}
