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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Painel lateral das telas de download: vidro no Liquid Glass; na interface padrão, um fundo escuro que dá para ler em qualquer wallpaper. */
internal fun Modifier.cryoDock(radius: Dp): Modifier = glassPanelOr(radius, 1.1f) {
    clip(RoundedCornerShape(radius))
        .background(Brush.verticalGradient(listOf(CryoGlassColors.Navy.copy(alpha = 0.80f), CryoGlassColors.Deep.copy(alpha = 0.86f))))
        .border(1.dp, Brush.verticalGradient(listOf(CryoGlassColors.Ice.copy(alpha = 0.55f), CryoGlassColors.Aurora.copy(alpha = 0.25f))), RoundedCornerShape(radius))
}

/**
 * Painel de categorias: todas à vista ao mesmo tempo, uma embaixo da outra, cada uma a um toque. Nada rola; a placa acesa desliza até a
 * escolhida. A altura das placas acompanha a da tela.
 */
@Composable
fun CryoTabPad(tabs: List<CryoTab>, modifier: Modifier = Modifier, width: Dp = TAB_PAD_WIDTH) {
    if (tabs.isEmpty()) return
    BoxWithConstraints(modifier.width(width).fillMaxHeight().cryoDock(22.dp).padding(EDGE)) {
        //numa tela alta (tablet) as placas não esticam: o painel fica com elas em cima
        val height = ((maxHeight - GAP * (tabs.size - 1)) / tabs.size).coerceAtMost(48.dp)
        val current = tabs.indexOfFirst { it.selected }
        if (current >= 0) Lit(current, height)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(GAP)) { tabs.forEach { Plate(it, Modifier.height(height)) } }
    }
}

private val PLATE = RoundedCornerShape(14.dp)

/** A placa acesa, atrás do item [index]. */
@Composable
private fun Lit(index: Int, height: Dp) {
    val step = with(LocalDensity.current) { (height + GAP).toPx() }
    val at = remember(step) { Animatable(index * step) }
    LaunchedEffect(at, index) { at.animateTo(index * step, spring(dampingRatio = 0.78f, stiffness = 420f)) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer { translationY = at.value }
            .then(if (cryoLiquid) Modifier else Modifier.cryoGlow(14.dp, selected = true, strength = 0.6f))
            .clip(PLATE)
            .cryoBackground(cryoGradient())
    )
}

@Composable
private fun Plate(tab: CryoTab, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val color by animateColorAsState(if (tab.selected) CryoGlassColors.Deep else CryoGlassColors.Frost, tween(180), label = "tabPad")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .cryoLiquidPress(interaction)
            .clip(PLATE)
            .then(if (tab.selected) Modifier else Modifier.background(CryoGlassColors.Ice.copy(alpha = 0.08f)))
            .semantics { selected = tab.selected }
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Tab, onClick = tab.onClick)
            .padding(start = 9.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CompositionLocalProvider(LocalContentColor provides color) { Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) { tab.icon() } }
        Text(
            text = tab.label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium.copy(shadow = null),
            //nome comprido (outros idiomas) diminui antes de cortar
            autoSize = TextAutoSize.StepBased(minFontSize = 7.5.sp, maxFontSize = 12.5.sp, stepSize = 0.5.sp),
            fontWeight = FontWeight.Black,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

val TAB_PAD_WIDTH = 124.dp
private val EDGE = 6.dp
private val GAP = 3.dp
