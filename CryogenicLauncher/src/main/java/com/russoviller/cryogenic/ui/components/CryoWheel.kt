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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Painel lateral das telas de download: vidro no Liquid Glass; na interface padrão, um fundo escuro que dá para ler em qualquer wallpaper. */
internal fun Modifier.cryoDock(radius: Dp): Modifier = glassPanelOr(radius, 1.1f) {
    clip(RoundedCornerShape(radius))
        .background(Brush.verticalGradient(listOf(CryoGlassColors.Navy.copy(alpha = 0.80f), CryoGlassColors.Deep.copy(alpha = 0.86f))))
        .border(1.dp, Brush.verticalGradient(listOf(CryoGlassColors.Ice.copy(alpha = 0.55f), CryoGlassColors.Aurora.copy(alpha = 0.25f))), RoundedCornerShape(radius))
}

/**
 * Roda de categorias: uma coluna de vidro em que os itens giram em volta de um eixo, como um tambor. Tem começo e fim: com o primeiro
 * item escolhido a lente fica no alto, com o último fica embaixo, e a lista preenche o painel todo no caminho. Arrastar gira (com embalo;
 * nas pontas ela só cede um pouco ao dedo e volta), tocar num item leva a lente até ele. [outerRight] = para que lado os itens de cima e
 * de baixo se curvam.
 */
@Composable
fun CryoWheel(tabs: List<CryoTab>, modifier: Modifier = Modifier, outerRight: Boolean = true, width: Dp = WHEEL_WIDTH) {
    if (tabs.isEmpty()) return
    val list by rememberUpdatedState(tabs)
    val current = tabs.indexOfFirst { it.selected }.coerceAtLeast(0)
    val spin = remember { Animatable(current.toFloat()) }
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { STEP.toPx() }
    //quanto o dedo anda para a lente passar de um item para o próximo
    val pull = step * wheelRate(tabs.size)
    val haptic = LocalHapticFeedback.current
    //a categoria mudou por outro caminho (um favorito aberto, a Hyoka...): a roda vai junto
    LaunchedEffect(current, tabs.size) {
        if (spin.targetValue != current.toFloat()) spin.animateTo(current.toFloat(), SETTLE)
    }
    //um tique a cada item que passa pela lente
    LaunchedEffect(Unit) { snapshotFlow { wheelIndex(spin.value, list.size) }.distinctUntilChanged().drop(1).collect { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }

    Box(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .cryoDock(30.dp)
            .clipToBounds()
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { d -> scope.launch { spin.snapTo(wheelDrag(spin.value, -d / pull, list.size)) } },
                onDragStopped = { v ->
                    val to = wheelIndex(spin.value - v / pull * FLING, list.size); val room = abs(to - spin.value)
                    //perto do começo ou do fim sobra pouco caminho: o embalo diminui junto, para não passar muito do ponto
                    scope.launch { spin.animateTo(to.toFloat(), SETTLE, initialVelocity = (-v / pull).coerceIn(-room * PACE - 2f, room * PACE + 2f)) }
                    list[to].let { if (!it.selected) it.onClick() }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        //a lente
        Box(
            Modifier
                .fillMaxWidth()
                .height(LENS)
                .graphicsLayer { onDrum(spin.value - wheelTop(spin.value, list.size), step, outerRight, 1f) }
                .padding(horizontal = 7.dp)
                .then(if (cryoLiquid) Modifier else Modifier.cryoGlow(22.dp, selected = true, strength = 0.7f))
                .clip(RoundedCornerShape(22.dp))
                .cryoBackground(cryoGradient())
        )
        tabs.forEachIndexed { i, tab ->
            WheelItem(tab, { i - wheelTop(spin.value, list.size) }, { i - spin.value }, step, outerRight) {
                scope.launch { spin.animateTo(i.toFloat(), SETTLE) }
                tab.onClick()
            }
        }
    }
}

@Composable
private fun WheelItem(tab: CryoTab, place: () -> Float, offset: () -> Float, step: Float, outerRight: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(LENS)
            .graphicsLayer {
                //só o desenho lê a posição: girar não recompõe nada
                val d = place()
                //atrás do tambor: sai do caminho, para não receber o toque de quem está à vista
                if (abs(d) >= HIDDEN) { alpha = 0f; translationY = 1e5f; return@graphicsLayer }
                val lit = inLens(offset()); val near = onDrum(d, step, outerRight, lit)
                alpha = lit + (1f - lit) * ((HIDDEN - abs(d)) / 0.9f).coerceIn(0f, 1f) * (0.35f + 0.65f * near)
            }
            .padding(horizontal = 7.dp)
            .clip(RoundedCornerShape(22.dp))
            .semantics(mergeDescendants = true) { contentDescription = tab.label; selected = tab.selected }
            .clickable(role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        //as duas cores se trocam conforme o item entra na lente
        WheelFace(tab, CryoGlassColors.Frost, Modifier.graphicsLayer { alpha = 1f - inLens(offset()) })
        WheelFace(tab, CryoGlassColors.Deep, Modifier.graphicsLayer { alpha = inLens(offset()) })
    }
}

/** põe a camada no lugar do tambor a [d] itens do meio do painel; devolve o quanto ela está de frente (1 = no meio). [lit] = o quanto ela é a escolhida, que fica sempre quase de frente */
private fun GraphicsLayerScope.onDrum(d: Float, step: Float, outerRight: Boolean, lit: Float): Float {
    val turn = (d * ARC).coerceIn(-1.45f, 1.45f); val near = cos(turn)
    translationY = sin(turn) / ARC * step; translationX = (1f - near) * 20.dp.toPx() * (1f - lit) * (if (outerRight) 1f else -1f)
    val back = 0.58f + 0.42f * near; val s = back + (max(back, 0.94f) - back) * lit; scaleX = s; scaleY = s
    return near
}

private fun inLens(d: Float) = (1.25f - abs(d) * 1.9f).coerceIn(0f, 1f)

@Composable
private fun WheelFace(tab: CryoTab, color: Color, modifier: Modifier) {
    Column(
        modifier = modifier.clearAndSetSemantics { }.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        CompositionLocalProvider(LocalContentColor provides color) { Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { tab.icon() } }
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 12.sp, shadow = null),
            fontWeight = FontWeight.Black,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** qual item fica na lente com a roda em [spin] */
internal fun wheelIndex(spin: Float, n: Int): Int = spin.roundToInt().coerceIn(0, n - 1)
/** a quantos itens do meio do painel a lente fica quando está no primeiro ou no último */
private fun wheelEdge(n: Int): Float = min(EDGE, (n - 1) * 0.325f)
/** quantos itens o tambor anda para a lente andar um */
internal fun wheelRate(n: Int): Float = if (n < 2) 1f else (n - 1 - 2f * wheelEdge(n)) / (n - 1)
/** que item (com fração) está no meio do painel com a lente em [spin] */
internal fun wheelTop(spin: Float, n: Int): Float = wheelEdge(n) + spin * wheelRate(n)
/** a roda em [spin] puxada [by] itens: depois do primeiro ou do último ela resiste cada vez mais, até [STRETCH] */
internal fun wheelDrag(spin: Float, by: Float, n: Int): Float {
    val over = if (spin < 0f) -spin else max(0f, spin - (n - 1))
    val outward = if (spin < 0f) by < 0f else spin > n - 1 && by > 0f
    val to = spin + if (outward) by * 0.5f * (1f - over / STRETCH).coerceAtLeast(0f) else by
    return to.coerceIn(-STRETCH, n - 1 + STRETCH)
}

val WHEEL_WIDTH = 90.dp
private val STEP = 64.dp
private val LENS = 62.dp
/** curvatura do tambor (radianos por item) e quanto do embalo do dedo continua */
private const val ARC = 0.37f
private const val FLING = 0.11f
/** quantos itens por segundo de embalo ela guarda para cada item que ainda falta */
private const val PACE = 7f
/** onde a lente para no primeiro e no último item, contando do meio do painel (itens) */
private const val EDGE = 2.1f
/** quanto ela cede depois do primeiro e do último item */
private const val STRETCH = 0.6f
/** a partir de quantos itens do meio do painel ele some */
private const val HIDDEN = 3.7f
private val SETTLE = spring<Float>(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)
