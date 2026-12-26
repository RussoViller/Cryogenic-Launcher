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

package com.russoviller.cryogenic.ui.screens.content.companion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.assistant.AssistantBrain
import com.russoviller.cryogenic.assistant.PackMenu
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoGlass
import com.russoviller.cryogenic.ui.screens.content.settings.CursorPacks
import com.russoviller.cryogenic.ui.screens.content.settings.PACK_CARD_HEIGHT
import com.russoviller.cryogenic.ui.screens.content.settings.PackCard
import kotlinx.coroutines.delay

/** quantos aparecem de uma vez na telinha estreita, um embaixo do outro */
private const val THIN_ROWS = 6
/** quanto dura uma passada: a mão solta e os cartões ainda deslizam um pouco */
private const val GLIDE_MS = 620
private val glide = CubicBezierEasing(0.16f, 0.72f, 0.30f, 1f)

/** O menu dos packs de setas ([AssistantBrain.packMenu]): a telinha que flutua do lado dela, onde a mão mexe. */
@Composable
internal fun PackMenuPanel(modifier: Modifier) {
    val menu = AssistantBrain.packMenu
    //sumindo, ainda mostra o que estava aberto
    var last by remember { mutableStateOf<PackMenu?>(null) }
    if (menu != null && menu !== last) last = menu
    AnimatedVisibility(
        visible = menu != null, modifier = modifier,
        enter = fadeIn(tween(220)) + scaleIn(tween(340, easing = glide), initialScale = 0.72f, transformOrigin = TransformOrigin(0f, 0.55f)),
        exit = fadeOut(tween(200)) + scaleOut(tween(240), targetScale = 0.82f, transformOrigin = TransformOrigin(0f, 0.55f))
    ) { Box(Modifier.floating()) { last?.let { PackMenuContent(it) } } }
}

@Composable
internal fun PackMenuContent(menu: PackMenu, clock: () -> Float = menu::time) = BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = HerScreen) {
    val thin = maxWidth < 340.dp; val columns = if (thin) 1 else 2
    val grid = rememberLazyGridState(); val gap = if (thin) 6.dp else 8.dp
    val card = if (thin) ((maxHeight - 68.dp) / THIN_ROWS - gap).coerceIn(32.dp, 42.dp) else PACK_CARD_HEIGHT
    val rows = if (thin) menu.packs.size.coerceIn(3, THIN_ROWS) else 3; val row = with(LocalDensity.current) { (card + gap).toPx() }
    var now by remember(menu) { mutableFloatStateOf(0f) }
    if (menu.target != null) {
        LaunchedEffect(menu) { while (true) withFrameNanos { now = clock() } }
        if (menu.scroll) LaunchedEffect(menu) {
            val to = menu.packs.indexOfFirst { it.id == menu.target.id } / columns
            //o pack procurado para no meio do menu
            val step = ((to - (if (thin) 2 else 1)).coerceAtLeast(1) * row) / PackMenu.SWIPES.size
            for (at in PackMenu.SWIPES) {
                delay(((at - clock()) * 1000).toLong().coerceAtLeast(0))
                grid.animateScrollBy(step, tween(GLIDE_MS, easing = glide))
            }
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth().cryoGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp, opaque = true).padding(if (thin) 10.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                modifier = Modifier.weight(1f).padding(start = 4.dp), text = stringResource(R.string.cryo_packs_title), maxLines = 1,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Ice)))
            )
            if (menu.target == null) RoundIcon(R.drawable.ic_close) { AssistantBrain.closePacks() }
        }
        Box(Modifier.fillMaxWidth().height((card + gap) * rows - gap + 6.dp).clip(RoundedCornerShape(18.dp))) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns), state = grid, modifier = Modifier.fillMaxSize(), userScrollEnabled = menu.target == null,
                horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap), contentPadding = PaddingValues(3.dp)
            ) {
                items(menu.packs, key = { it.id }) { pack ->
                    PackCard(pack, inUse = menu.picked == null && pack.id == CursorPacks.inUse, picked = menu.picked == pack.id, height = card, onClick = if (menu.target == null) ({ AssistantBrain.packPicked(pack) }) else null)
                }
            }
            if (menu.target != null) Canvas(Modifier.fillMaxSize()) { finger(menu, now) { grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == menu.target.id }?.let { Offset(it.offset.x + it.size.width * 0.5f, it.offset.y + it.size.height * 0.5f) } } }
        }
    }
}

/** A luz do dedo dela em cima do menu: sobe em cada passada, chega no pack e toca. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.finger(menu: PackMenu, t: Float, target: () -> Offset?) {
    fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
    val low = Offset(size.width * 0.46f, size.height * 0.74f); val high = Offset(size.width * 0.50f, size.height * 0.30f)
    var at = low; var show = 0f
    if (menu.scroll) for (s in PackMenu.SWIPES) {
        val u = (t - s) / 0.42f
        if (u in -0.55f..1.25f) { at = low + (high - low) * smooth(u); show = smooth((u + 0.55f) / 0.5f) * (1f - smooth((u - 0.7f) / 0.5f)) }
    }
    val tap = menu.tapAt; val goal = target()
    if (goal != null && t > tap - 0.62f) { at = low + (goal - low) * smooth((t - tap + 0.62f) / 0.50f); show = smooth((t - tap + 0.62f) / 0.25f) * (1f - smooth((t - tap - 0.10f) / 0.35f)) }
    fingerLight(at, show, smooth(1f - kotlin.math.abs(t - tap) / 0.16f))
    if (goal != null) touchRing(goal, (t - tap) / 0.55f)
}

/** A luz na ponta do dedo dela; [press] = apertando (0 a 1). */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.fingerLight(at: Offset, show: Float, press: Float) {
    if (show <= 0.01f) return
    val r = 26.dp.toPx() * (1f - 0.22f * press)
    drawCircle(Brush.radialGradient(listOf(CryoGlassColors.Ice.copy(alpha = 0.75f * show), CryoGlassColors.Ice.copy(alpha = 0.20f * show), Color.Transparent), at, r), r, at)
    drawCircle(Color.White.copy(alpha = 0.85f * show), r * 0.20f, at)
}

/** A onda do toque; [w] vai de 0 a 1. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.touchRing(at: Offset, w: Float) {
    if (w in 0f..1f) drawCircle(CryoGlassColors.Aurora.copy(alpha = (1f - w) * 0.9f), 14.dp.toPx() + 70.dp.toPx() * (1f - (1f - w) * (1f - w)), at, style = Stroke(3.dp.toPx() * (1f - 0.6f * w)))
}
