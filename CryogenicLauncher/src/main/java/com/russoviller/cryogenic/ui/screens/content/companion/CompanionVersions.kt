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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.assistant.AssistantBrain
import com.russoviller.cryogenic.assistant.VersionMenu
import com.russoviller.cryogenic.game.version.installed.Version
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoGlass
import com.russoviller.cryogenic.ui.screens.content.elements.VersionIconImage
import kotlin.math.PI
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private val glide = CubicBezierEasing(0.16f, 0.72f, 0.30f, 1f)
private val Gap = 8.dp
private val Pad = 12.dp
private val Head = 40.dp

/** Onde ficam as telinhas dela dentro da área que sobra do lado: um pouco acima do meio, na altura da mão. */
internal val HerScreen = BiasAlignment(0f, -0.30f)

/** Quanto da sala as telinhas dela ocupam, da beirada da conversa até a mão. */
internal fun herScreenWidth(stage: Dp): Dp = (stage * 0.57f).coerceIn(minOf(200.dp, stage * 0.72f), 380.dp)

/** Onde ela fica (0 a 1, da esquerda para a direita da sala) com uma telinha aberta: a mão encosta na beirada dela. */
internal fun besideHerScreen(stage: Dp, height: Dp): Float = ((stage - herScreenWidth(stage) - height * HAND) / stage).coerceIn(0.12f, 0.5f)
/** da mão até o meio do corpo dela, em partes da altura da sala */
private const val HAND = 0.175f

/** As telinhas dela flutuam, como o botão que ela traz na mão: sobem e descem bem de leve, viradas um pouquinho para ela. */
@Composable
internal fun Modifier.floating(): Modifier {
    val drift by rememberInfiniteTransition(label = "float").animateFloat(0f, 2f * PI.toFloat(), infiniteRepeatable(tween(4_600, easing = LinearEasing)), label = "drift")
    return graphicsLayer { translationY = sin(drift) * 4.dp.toPx(); rotationZ = sin(drift * 2f + 0.8f) * 0.25f; rotationY = -5f; cameraDistance = 16f * density }
}

/** O menu das versões ([AssistantBrain.versionMenu]): sai da mão dela e fica flutuando do lado, como uma telinha dela. */
@Composable
internal fun VersionMenuPanel(modifier: Modifier) {
    val menu = AssistantBrain.versionMenu
    //sumindo, ainda mostra o que estava aberto
    var last by remember { mutableStateOf<VersionMenu?>(null) }
    if (menu != null && menu !== last) last = menu
    AnimatedVisibility(
        visible = menu != null, modifier = modifier,
        enter = fadeIn(tween(220)) + scaleIn(spring(dampingRatio = 0.72f, stiffness = 260f), initialScale = 0.18f, transformOrigin = TransformOrigin(0f, 0.36f)),
        exit = fadeOut(tween(200)) + scaleOut(tween(260), targetScale = 0.60f, transformOrigin = TransformOrigin(0f, 0.36f))
    ) { Box(Modifier.floating()) { last?.let { VersionMenuContent(it) } } }
}

/** Três versões à vista; a lista anda, a escolhida acende e o botão aparece quando a mão dela manda (ver [VersionMenu]). */
@Composable
internal fun VersionMenuContent(menu: VersionMenu) = BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = HerScreen) {
    val list = rememberLazyListState(); val shown = menu.rows.size.coerceIn(1, VersionMenu.VISIBLE)
    //telinha estreita: ícone menor e o botão embaixo do nome, para o nome e o número caberem inteiros
    val tight = maxWidth < 340.dp
    val row = ((maxHeight - Head - Pad * 2 - Gap * VersionMenu.VISIBLE) / VersionMenu.VISIBLE).coerceIn(50.dp, if (tight) 66.dp else 84.dp)
    val stride = with(LocalDensity.current) { (row + Gap).toPx() }
    LaunchedEffect(menu.step) {
        val to = menu.stops.getOrNull(menu.step - 1) ?: return@LaunchedEffect
        list.animateScrollBy((to - list.firstVisibleItemIndex) * stride - list.firstVisibleItemScrollOffset, tween(600, easing = glide))
    }
    //onde ficam a lista e o botão Instalar: é para lá que o dedo dela vai
    var frame by remember { mutableStateOf<LayoutCoordinates?>(null) }; var button by remember(menu) { mutableStateOf<Offset?>(null) }
    Column(Modifier.fillMaxWidth().cryoGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp, opaque = true).padding(Pad)) {
        Row(Modifier.fillMaxWidth().height(Head).padding(start = 4.dp, bottom = Gap), verticalAlignment = Alignment.CenterVertically) {
            Text(
                modifier = Modifier.weight(1f), text = if (menu.kind == VersionMenu.Kind.PACK) "Zalith Optimized" else stringResource(R.string.cryo_home_versions), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Ice)))
            )
            Text(
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(CryoGlassColors.IceSoft, CryoGlassColors.Aurora))).padding(horizontal = 10.dp, vertical = 2.dp),
                text = menu.rows.size.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black, color = CryoGlassColors.Deep
            )
        }
        Box(Modifier.fillMaxWidth().height(row * shown + Gap * (shown - 1)).clip(RoundedCornerShape(18.dp)).onPlaced { frame = it }) {
            LazyColumn(Modifier.fillMaxSize(), state = list, userScrollEnabled = false, verticalArrangement = Arrangement.spacedBy(Gap)) {
                itemsIndexed(menu.rows, key = { _, r -> r.id }) { i, r -> VersionRow(menu, r, i == menu.target, tight, Modifier.height(row)) { b -> frame?.takeIf { it.isAttached }?.let { button = it.localBoundingBoxOf(b).center } } }
            }
            Finger(menu) { if (menu.taps == 0) list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == menu.target }?.let { Offset(frame?.size?.width?.times(0.5f) ?: 0f, it.offset + it.size * 0.5f) } else button }
        }
    }
}

@Composable
private fun VersionRow(menu: VersionMenu, row: VersionMenu.Row, chosen: Boolean, tight: Boolean, modifier: Modifier, onButton: (LayoutCoordinates) -> Unit) {
    val picked = chosen && menu.state != VersionMenu.State.LOOKING; val shape = RoundedCornerShape(18.dp)
    val lit by animateFloatAsState(if (picked) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 380f), label = "lit")
    val button = picked && (menu.kind == VersionMenu.Kind.PACK || menu.state == VersionMenu.State.WORKING)
    val dim by animateFloatAsState(if (menu.state == VersionMenu.State.LOOKING || chosen) 1f else 0.40f, tween(260), label = "dim")
    Row(
        modifier = modifier.fillMaxWidth()
            .graphicsLayer { alpha = dim; val s = 0.975f + 0.025f * lit; scaleX = s; scaleY = s }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(CryoGlassColors.Deep.copy(alpha = 0.75f), CryoGlassColors.Navy.copy(alpha = 0.75f))))
            .background(Brush.verticalGradient(listOf(CryoGlassColors.IceSoft.copy(alpha = 0.55f), CryoGlassColors.Aurora.copy(alpha = 0.22f))), alpha = lit.coerceIn(0f, 1f))
            .border(if (picked) 2.dp else 1.dp, if (picked) CryoGlassColors.Aurora else CryoGlassColors.Ice.copy(alpha = 0.25f), shape)
            .padding(horizontal = if (tight) 9.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (tight) 8.dp else 11.dp)
    ) {
        Box(Modifier.size(if (tight) 40.dp else 48.dp).clip(RoundedCornerShape(if (tight) 11.dp else 14.dp)).background(Color.Black.copy(alpha = 0.28f)), contentAlignment = Alignment.Center) {
            when (val icon = row.icon ?: menu.icon) {
                is Version -> VersionIconImage(icon, Modifier.fillMaxSize(), fill = true)
                null -> Icon(painterResource(R.drawable.ic_bolt), null, Modifier.size(if (tight) 19.dp else 24.dp), tint = CryoGlassColors.Ice)
                else -> AsyncImage(model = icon, contentDescription = null, modifier = Modifier.fillMaxSize())
            }
        }
        Column(Modifier.weight(1f)) {
            //com o botão do lado sobra menos espaço: a letra diminui um pouco antes de cortar o número da versão
            Text(
                text = row.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = if (tight) 8.sp else 9.5.sp, maxFontSize = MaterialTheme.typography.titleSmall.fontSize, stepSize = 0.5.sp)
            )
            Box(contentAlignment = Alignment.CenterStart) {
                val under = if (tight && button) 1f - lit.coerceIn(0f, 1f) else 1f
                Text(modifier = Modifier.graphicsLayer { alpha = under }, text = row.note, style = MaterialTheme.typography.labelMedium, color = if (picked) CryoGlassColors.Aurora else CryoGlassColors.Ice, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (tight) androidx.compose.animation.AnimatedVisibility(
                    visible = button, enter = fadeIn(tween(160)) + scaleIn(spring(dampingRatio = 0.5f, stiffness = 420f), initialScale = 0.4f, transformOrigin = TransformOrigin(0f, 0.5f))
                ) { RowButton(menu, true, Modifier.onGloballyPositioned(onButton)) }
            }
        }
        if (!tight) AnimatedVisibility(
            visible = button,
            enter = fadeIn(tween(160)) + expandHorizontally(spring(dampingRatio = 0.7f, stiffness = 420f), expandFrom = Alignment.End, clip = false) + scaleIn(spring(dampingRatio = 0.5f, stiffness = 420f), initialScale = 0.4f)
        ) { RowButton(menu, false, Modifier.onGloballyPositioned(onButton)) }
    }
}

/** "Instalar" e, depois do toque dela, "Instalando…"; abrindo o jogo ele já nasce como "Abrindo…". */
@Composable
private fun RowButton(menu: VersionMenu, tight: Boolean, modifier: Modifier) {
    val working = menu.state == VersionMenu.State.WORKING
    Row(
        modifier = modifier.height(if (tight) 26.dp else 36.dp).clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(CryoGlassColors.IceSoft, CryoGlassColors.Aurora))).padding(horizontal = if (tight) 9.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (tight) 4.dp else 7.dp)
    ) {
        if (working) {
            val turn by rememberInfiniteTransition(label = "spin").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "turn")
            Canvas(Modifier.size(if (tight) 12.dp else 15.dp).graphicsLayer { rotationZ = turn }) { drawArc(CryoGlassColors.Deep, 0f, 270f, false, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round)) }
        } else Icon(painterResource(R.drawable.ic_download), null, Modifier.size(if (tight) 14.dp else 17.dp), tint = CryoGlassColors.Deep)
        Text(
            text = stringResource(if (!working) R.string.cryo_install else if (menu.kind == VersionMenu.Kind.PACK) R.string.cryo_menu_installing else R.string.cryo_menu_opening),
            style = if (tight) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black, color = CryoGlassColors.Deep, maxLines = 1
        )
    }
}

/** A luz na ponta do dedo dela: sobe em cada passada, vai até [goal] quando ela mira e abre uma onda quando encosta. */
@Composable
private fun Finger(menu: VersionMenu, goal: () -> Offset?) {
    val at = remember(menu) { Animatable(Offset(0.46f, 0.80f), Offset.VectorConverter) }; val show = remember(menu) { Animatable(0f) }; val press = remember(menu) { Animatable(0f) }; val ring = remember(menu) { Animatable(2f) }
    var hit by remember(menu) { mutableStateOf(Offset.Zero) }; var box by remember { mutableStateOf<LayoutCoordinates?>(null) }
    fun part(p: Offset): Offset { val s = box?.size ?: return p; return Offset(p.x / s.width.coerceAtLeast(1), p.y / s.height.coerceAtLeast(1)) }
    LaunchedEffect(menu.step) {
        val way = menu.ways.getOrNull(menu.step - 1) ?: return@LaunchedEffect
        val low = Offset(0.46f, 0.80f); val high = Offset(0.52f, 0.22f)
        coroutineScope {
            at.snapTo(if (way > 0) low else high)
            launch { show.animateTo(1f, tween(70)); show.animateTo(0f, tween(330, delayMillis = 170)) }
            at.animateTo(if (way > 0) high else low, tween(270, easing = FastOutSlowInEasing))
        }
    }
    LaunchedEffect(menu.aims) {
        if (menu.aims == 0) return@LaunchedEffect
        val to = goal() ?: return@LaunchedEffect; hit = to
        coroutineScope {
            launch { show.animateTo(1f, tween(140)) }
            launch { press.animateTo(1f, tween(130, delayMillis = 290)); press.animateTo(0f, tween(200)) }
            at.animateTo(part(to), tween((VersionMenu.REACH * 900).toInt(), easing = FastOutSlowInEasing))
        }
    }
    LaunchedEffect(menu.taps) {
        if (menu.taps == 0) return@LaunchedEffect
        coroutineScope { launch { show.animateTo(0f, tween(320, delayMillis = 90)) }; ring.snapTo(0f); ring.animateTo(1f, tween(550, easing = LinearEasing)) }
    }
    Canvas(Modifier.fillMaxSize().onPlaced { box = it }) {
        fingerLight(Offset(at.value.x * size.width, at.value.y * size.height), show.value, abs(press.value))
        touchRing(hit, ring.value)
    }
}
