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

package com.russoviller.cryogenic.ui.screens.content.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.extras.SavedWallpaper
import com.russoviller.cryogenic.extras.SavedWallpapers
import com.russoviller.cryogenic.extras.WallpaperSlot
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoGradient
import com.russoviller.cryogenic.ui.components.cryoSolid
import com.russoviller.cryogenic.ui.components.cryoSolidRim
import com.russoviller.cryogenic.viewmodel.LocalBackgroundViewModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Tempo segurando um cartão de wallpaper (16:9 ou 9:16) para abrir o menu dos salvos. */
internal const val HOLD_WALLPAPER_MS = 1100L

/** Quanto do escuro já aparece quando o tempo de segurar termina. */
private const val HOLD_DARK = 0.5f

/** O canto dos cartões de wallpaper da tela inicial. */
private val CardCorner = 22.dp

/** O menu dos wallpapers salvos da tela inicial: aberto ao segurar o cartão 16:9 ou o 9:16. */
internal object SavedWallpapersMenu {
    /** O menu aberto; null = fechado. */
    var open by mutableStateOf<WallpaperSlot?>(null)
        private set

    /** O cartão que está sendo segurado: a tela vai escurecendo em volta dele. */
    var holding by mutableStateOf<WallpaperSlot?>(null)
        private set

    /** Onde cada cartão está na janela. */
    private val places = mutableStateMapOf<WallpaperSlot, Rect>()

    fun place(slot: WallpaperSlot): Rect = places[slot] ?: Rect.Zero
    fun place(slot: WallpaperSlot, at: Rect) {
        if (places[slot] != at) places[slot] = at
    }

    fun hold(slot: WallpaperSlot) {
        if (open == null) holding = slot
    }

    fun release() {
        holding = null
    }

    fun open(slot: WallpaperSlot) {
        holding = null
        open = slot
        SavedWallpapers.refresh()
    }

    fun close() {
        open = null
        holding = null
    }
}

/** Segurar o cartão por [HOLD_WALLPAPER_MS] abre o menu dos wallpapers salvos de [slot]. Os botões do cartão continuam só botões. */
internal fun Modifier.holdForSavedWallpapers(slot: WallpaperSlot): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val card = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val place = { card[0]?.takeIf { it.isAttached }?.let { SavedWallpapersMenu.place(slot, Rect(it.positionInWindow(), it.size.toSize())) } }
    onGloballyPositioned { card[0] = it; place() }
        .pointerInput(slot) {
            awaitEachGesture {
                awaitFirstDown()
                place()
                SavedWallpapersMenu.hold(slot)
                var ended = false
                try {
                    withTimeoutOrNull(HOLD_WALLPAPER_MS) {
                        //soltou, saiu do cartão ou começou a rolar a página
                        waitForUpOrCancellation()
                        ended = true
                    }
                } finally {
                    if (ended) SavedWallpapersMenu.release()
                }
                if (ended) return@awaitEachGesture
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                SavedWallpapersMenu.open(slot)
                //o dedo ainda está na tela: até soltar, ele não rola a página nem toca em nada
                do {
                    val event = awaitPointerEvent()
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
}

/** Por cima do Launcher inteiro (barra lateral e barra de cima também): o escuro com o cartão aceso e o menu dele. */
@Composable
internal fun SavedWallpapersOverlay(modifier: Modifier = Modifier) {
    val open = SavedWallpapersMenu.open
    val holding = SavedWallpapersMenu.holding
    val last = remember { arrayOfNulls<WallpaperSlot>(1) }
    (open ?: holding)?.let { last[0] = it }
    val dark = animateFloatAsState(
        targetValue = if (open != null) 1f else if (holding != null) HOLD_DARK else 0f,
        animationSpec = when {
            open != null -> tween(260)
            //um toque normal não pisca a tela: só começa a escurecer depois de um instante
            holding != null -> tween((HOLD_WALLPAPER_MS - 230).toInt(), delayMillis = 230, easing = LinearEasing)
            else -> tween(220)
        },
        label = "savedWallpapersDark"
    )
    val visible by remember { derivedStateOf { dark.value > 0.001f } }
    val slot = last[0]
    if (slot == null || (!visible && open == null)) return

    BackHandler(enabled = open != null) { SavedWallpapersMenu.close() }
    val background = LocalBackgroundViewModel.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInWindow() }) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val card = SavedWallpapersMenu.place(slot).translate(-origin)
        val rim = cryoSolidRim(CryoGlassColors.Ice)
        Box(
            Modifier
                .matchParentSize()
                .drawBehind { spotlight(card, CardCorner.toPx(), dark.value, rim) }
                .then(if (open != null) Modifier.pointerInput(Unit) { detectTapGestures { SavedWallpapersMenu.close() } } else Modifier)
        )
        val use = { item: SavedWallpaper ->
            SavedWallpapers.use(slot, item, background)
            SavedWallpapersMenu.close()
        }
        LandscapeMenu(visible = open == WallpaperSlot.HERO, card = card, width = width, height = height, onUse = use)
        PortraitMenu(visible = open == WallpaperSlot.PORTRAIT, card = card, onUse = use)
    }
}

/** Escurece tudo menos o cartão; a borda dele vai se acendendo enquanto a pessoa segura. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.spotlight(card: Rect, corner: Float, dark: Float, rim: Brush) {
    val hole = RoundRect(card, CornerRadius(corner))
    val around = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(Offset.Zero, size))
        addRoundRect(hole)
    }
    drawPath(around, Color.Black, alpha = 0.82f * dark)
    val edge = Path().apply { addRoundRect(hole) }
    val measure = PathMeasure().apply { setPath(edge, false) }
    val lit = Path()
    measure.getSegment(0f, measure.length * (dark / HOLD_DARK).coerceAtMost(1f), lit, true)
    drawPath(lit, rim, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
}

/** 16:9: um menu próprio embaixo do cartão, 2 por linha, rolando para baixo. */
@Composable
private fun LandscapeMenu(visible: Boolean, card: Rect, width: Float, height: Float, onUse: (SavedWallpaper) -> Unit) {
    val density = LocalDensity.current
    val margin = with(density) { 12.dp.toPx() }
    val least = with(density) { 132.dp.toPx() }
    val most = with(density) { 420.dp.toPx() }
    //em tela baixa o menu sobe um pouco por cima do cartão em vez de ficar sem altura
    val top = (card.bottom + with(density) { 9.dp.toPx() }).coerceAtMost(height - margin - least)
    val panelHeight = with(density) { (height - margin - top).coerceIn(least, most).toDp() }
    val list = SavedWallpapers.lists[WallpaperSlot.HERO].orEmpty()
    Appear(visible, Modifier.offset { IntOffset(0, top.roundToInt()) }, vertical = true) {
        val shape = RoundedCornerShape(26.dp)
        Box(
            Modifier
                .padding(horizontal = 12.dp)
                .fillMaxWidth()
                .height(panelHeight)
                .clip(shape)
                .background(cryoSolid(CryoGlassColors.Ice))
                .border(1.5.dp, cryoSolidRim(CryoGlassColors.Ice), shape)
                //o fundo do menu não fecha: só fora dele
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            if (list.isEmpty()) {
                EmptyNote(Modifier.align(Alignment.Center))
            } else {
                SavedWallpaperGrid(
                    slot = WallpaperSlot.HERO,
                    items = list,
                    padding = PaddingValues(12.dp),
                    onUse = onUse
                ) { item, state -> WideWallpaperTile(item, state, Modifier.fillMaxWidth().height(96.dp)) }
            }
        }
    }
    //o título fica no espaço escuro à direita do cartão, logo acima do menu
    val gap = with(density) { 10.dp.toPx() }
    Appear(visible, Modifier.offset { IntOffset(card.right.roundToInt(), 0) }.width(with(density) { (width - card.right).coerceAtLeast(0f).toDp() }).height(with(density) { (top - gap).coerceAtLeast(0f).toDp() }), vertical = true) {
        Box(Modifier.fillMaxSize().padding(end = 16.dp, start = 12.dp), contentAlignment = Alignment.BottomEnd) {
            MenuTitle(stringResource(R.string.cryo_saved_wallpapers_hero), list.size)
        }
    }
}

/** 9:16: os wallpapers em pé, do tamanho do cartão e alinhados com ele. O mais novo fica ao lado do cartão; puxando para a direita vêm os outros. */
@Composable
private fun PortraitMenu(visible: Boolean, card: Rect, onUse: (SavedWallpaper) -> Unit) {
    val density = LocalDensity.current
    val list = SavedWallpapers.lists[WallpaperSlot.PORTRAIT].orEmpty()
    val room = with(density) { card.left.coerceAtLeast(0f).toDp() }
    val tileWidth = with(density) { card.width.toDp() }
    val tileHeight = with(density) { card.height.toDp() }
    val trash = rememberTrash()
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.offset { IntOffset(0, card.top.roundToInt()) },
        enter = fadeIn(tween(240)) + slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 6 },
        exit = fadeOut(tween(160)) + slideOutHorizontally(tween(200)) { it / 10 }
    ) {
        if (list.isEmpty()) {
            Box(Modifier.width(room).height(tileHeight), contentAlignment = Alignment.Center) {
                val shape = RoundedCornerShape(26.dp)
                EmptyNote(Modifier.clip(shape).background(cryoSolid(CryoGlassColors.Ice)).border(1.5.dp, cryoSolidRim(CryoGlassColors.Ice), shape))
            }
        } else {
            LazyRow(
                modifier = Modifier
                    .width(room)
                    .height(tileHeight)
                    .softEnds(first = 0.dp, last = 14.dp, vertical = false)
                    //tocar no vazio, fora dos wallpapers, fecha
                    .pointerInput(Unit) { detectTapGestures { SavedWallpapersMenu.close() } },
                reverseLayout = true,
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.End)
            ) {
                items(list, key = { it.id }) { item ->
                    TallWallpaperTile(
                        item = item,
                        state = trash.of(item, WallpaperSlot.PORTRAIT, onUse),
                        modifier = Modifier.animateItem().size(tileWidth, tileHeight)
                    )
                }
            }
        }
    }
    //o título fica na faixa escura de cima, terminando onde o cartão começa
    Appear(visible, Modifier.width(room).height(with(density) { card.top.coerceAtLeast(0f).toDp() }), vertical = false) {
        Box(Modifier.fillMaxSize().padding(horizontal = 14.dp), contentAlignment = Alignment.CenterEnd) {
            MenuTitle(stringResource(R.string.cryo_saved_wallpapers_portrait), list.size, inline = true)
        }
    }
}

@Composable
private fun Appear(visible: Boolean, modifier: Modifier, vertical: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (vertical) fadeIn(tween(220)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 4 } else fadeIn(tween(260)),
        exit = if (vertical) fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 6 } else fadeOut(tween(160))
    ) { content() }
}

/** Nome do menu, quantos tem e o que o toque faz. */
@Composable
private fun MenuTitle(text: String, count: Int, inline: Boolean = false) {
    val hint = if (SavedWallpapers.noSpace) stringResource(R.string.cryo_saved_wallpapers_no_space) else stringResource(R.string.cryo_saved_wallpapers_hint)
    val name = @Composable {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1)
            SavingMark()
            CountPill(count)
        }
    }
    val note = @Composable { align: TextAlign ->
        Text(
            text = hint,
            style = MaterialTheme.typography.labelSmall,
            color = if (SavedWallpapers.noSpace) Color(0xFFFFB4C0) else CryoGlassColors.Frost.copy(alpha = 0.9f),
            textAlign = align,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
    //fundo fechado: atrás dele ainda dá para ver, no escuro, os cartões e os botões do Launcher
    val shape = RoundedCornerShape(19.dp)
    val pill = Modifier.clip(shape).background(cryoSolid(CryoGlassColors.Ice)).border(1.dp, cryoSolidRim(CryoGlassColors.Ice), shape)
    if (inline) Row(
        modifier = pill.heightIn(min = 38.dp).padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.weight(1f, fill = false)) { note(TextAlign.End) }
        name()
    } else Column(
        modifier = pill.padding(start = 14.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        name()
        note(TextAlign.End)
    }
}

/** Um wallpaper ainda está sendo copiado para o menu (vídeo grande, predefinição recém-instalada). */
@Composable
internal fun SavingMark() {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(SavedWallpapers.busy) {
        //cópias rápidas não piscam nada
        delay(if (SavedWallpapers.busy) 350L else 200L)
        show = SavedWallpapers.busy
    }
    if (show) CircularProgressIndicator(Modifier.size(14.dp), color = CryoGlassColors.Ice, strokeWidth = 2.dp)
}

/** Quantos wallpapers tem no menu. */
@Composable
internal fun CountPill(count: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .cryoBackground(cryoGradient())
            .padding(horizontal = 9.dp, vertical = 2.dp)
    ) {
        Text(text = count.toString(), style = MaterialTheme.typography.labelMedium.copy(shadow = null), fontWeight = FontWeight.Black, color = CryoGlassColors.Deep)
    }
}

/** Menu ainda vazio. */
@Composable
internal fun EmptyNote(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.widthIn(max = 420.dp).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(painterResource(R.drawable.ic_image_outlined), null, Modifier.size(28.dp), tint = CryoGlassColors.Ice)
        Text(
            text = stringResource(R.string.cryo_saved_wallpapers_empty),
            style = MaterialTheme.typography.labelMedium,
            color = CryoGlassColors.Frost,
            textAlign = TextAlign.Center
        )
    }
}

/** 2 por linha, rolando para baixo. */
@Composable
internal fun SavedWallpaperGrid(
    slot: WallpaperSlot,
    items: List<SavedWallpaper>,
    padding: PaddingValues,
    onUse: (SavedWallpaper) -> Unit,
    modifier: Modifier = Modifier,
    gap: Dp = 12.dp,
    tile: @Composable (SavedWallpaper, WallpaperTileState) -> Unit
) {
    val trash = rememberTrash()
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize().softEnds(first = 10.dp, last = 12.dp),
        contentPadding = padding,
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        items(items, key = { it.id }) { item ->
            Box(Modifier.animateItem()) { tile(item, trash.of(item, slot, onUse)) }
        }
    }
}

/** Nas pontas da lista os quadros somem aos poucos, em vez de aparecerem cortados numa linha reta. */
internal fun Modifier.softEnds(first: Dp, last: Dp, vertical: Boolean = true): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val length = if (vertical) size.height else size.width
        if (length <= 0f) return@drawWithContent
        val a = (first.toPx() / length).coerceIn(0f, 0.4f); val b = 1f - (last.toPx() / length).coerceIn(0f, 0.4f)
        val stops = arrayOf(0f to (if (a > 0f) Color.Transparent else Color.Black), a to Color.Black, b to Color.Black, 1f to (if (b < 1f) Color.Transparent else Color.Black))
        drawRect(if (vertical) Brush.verticalGradient(*stops) else Brush.horizontalGradient(*stops), blendMode = BlendMode.DstIn)
    }

/** Fecha o menu quando a tela inicial sai da frente. */
@Composable
internal fun CloseSavedWallpapersWhen(away: Boolean) {
    LaunchedEffect(away) { if (away) SavedWallpapersMenu.close() }
}
