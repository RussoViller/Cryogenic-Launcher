/*
 * Cryogenic Launcher (unofficial modified version of Zalith Launcher 2)
 * Copyright (C) 2026 RussoViller
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.russoviller.cryogenic.ui.screens.content.elements

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.game.account.wardrobe.SkinLibrary
import com.russoviller.cryogenic.game.account.wardrobe.SkinModelType
import com.russoviller.cryogenic.ui.components.CryoButton
import com.russoviller.cryogenic.ui.components.CryoDanger
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.CryoTonalButton
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoBorderBrush
import com.russoviller.cryogenic.ui.components.cryoGlow
import com.russoviller.cryogenic.ui.components.cryoGradient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** O que o guarda-roupa mostra. */
internal data class WardrobeUi(
    val username: String,
    /** null = ainda lendo as skins do aparelho */
    val shelf: SkinLibrary.Shelf?,
    val selected: File?,
    /** modelo do braço da skin mostrada; null = não há o que escolher */
    val arm: SkinModelType?,
    val armEnabled: Boolean,
    val frozen: Boolean,
    val importing: Boolean,
    /** null = a conta não usa capas por aqui */
    val capesLoading: Boolean?,
    /** null = a conta não tem skin própria para tirar */
    val defaultSelected: Boolean?,
    val canApply: Boolean
)

internal class WardrobeActions(
    val onDownload: () -> Unit,
    val onCapes: () -> Unit,
    val onImport: () -> Unit,
    val onArm: (SkinModelType) -> Unit,
    val onToggleFrozen: () -> Unit,
    val onPick: (SkinLibrary.Entry) -> Unit,
    val onDelete: (SkinLibrary.Entry) -> Unit,
    val onDefault: () -> Unit,
    val onCancel: () -> Unit,
    val onApply: () -> Unit
)

private val CardShape = RoundedCornerShape(20.dp)
private val CardGap = 8.dp
private val CardMinWidth = 84.dp
private const val VISIBLE_ROWS = 2

/** Recuo dos dois lados: é onde cabem o brilho dos botões, o do cartão marcado e a barra de rolagem. */
private val SideInset = 5.dp

/**
 * O guarda-roupa numa área só: o personagem à esquerda e, à direita, as ações e as skins salvas logo abaixo,
 * sem caixa separada. As skins ficam com todo o espaço que sobra.
 */
@Composable
internal fun WardrobePanel(
    modifier: Modifier,
    ui: WardrobeUi,
    actions: WardrobeActions,
    grid: LazyGridState,
    character: @Composable (Modifier) -> Unit
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        //esquerda: só o personagem, com o nome por cima da cabeça
        Box(Modifier.weight(0.68f).fillMaxHeight()) {
            character(Modifier.fillMaxSize())
            Column(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FitText(
                    text = stringResource(R.string.cryo_wardrobe_title),
                    style = MaterialTheme.typography.titleMedium.copy(brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Ice))),
                    weight = FontWeight.Black
                )
                FitText(
                    text = ui.username,
                    style = MaterialTheme.typography.labelSmall,
                    color = CryoGlassColors.Frost.copy(alpha = 0.75f)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1.32f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = SideInset), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionPill(Modifier.weight(1f), stringResource(R.string.cryo_wardrobe_download_skins), primary = true, onClick = actions.onDownload) {
                    Icon(painterResource(R.drawable.ic_download_2_filled), null, Modifier.size(19.dp), tint = CryoGlassColors.Deep)
                }
                if (ui.capesLoading != null) {
                    ActionPill(Modifier.weight(1f), stringResource(R.string.cryo_wardrobe_capes), loading = ui.capesLoading, onClick = actions.onCapes) {
                        Image(painterResource(R.drawable.ic_cryo_cape), null, Modifier.size(25.dp), contentScale = ContentScale.Fit)
                    }
                }
                ActionPill(Modifier.weight(1f), stringResource(R.string.cryo_wardrobe_import_png), loading = ui.importing, onClick = actions.onImport) {
                    Icon(painterResource(R.drawable.ic_add), null, Modifier.size(20.dp), tint = CryoGlassColors.Ice)
                }
            }

            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = SideInset)) {
                val narrow = maxWidth < 380.dp
                val armWidth = if (narrow) maxWidth * 0.46f else (maxWidth * 0.52f).coerceAtMost(270.dp)
                Row(
                    modifier = Modifier.fillMaxWidth().height(36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FitText(
                            modifier = Modifier.weight(1f, fill = false),
                            text = stringResource(R.string.cryo_wardrobe_saved),
                            style = if (narrow) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                            weight = FontWeight.Black,
                            color = CryoGlassColors.Ice,
                            align = TextAlign.Start,
                            lines = 2
                        )
                        ui.shelf?.let { shelf ->
                            Text(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(CryoGlassColors.Ice.copy(alpha = 0.18f))
                                    .padding(horizontal = 9.dp, vertical = 2.dp),
                                text = shelf.entries.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                    }
                    ui.arm?.let { ArmSwitch(Modifier.width(armWidth), it, ui.armEnabled, actions.onArm) }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(CryoGlassColors.Ice.copy(alpha = 0.12f))
                            .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.45f), CircleShape)
                            .clickable(onClick = actions.onToggleFrozen),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(if (ui.frozen) R.drawable.ic_play_arrow_filled else R.drawable.ic_pause_filled),
                            stringResource(if (ui.frozen) R.string.cryo_wardrobe_animate else R.string.cryo_wardrobe_freeze),
                            Modifier.size(19.dp),
                            tint = CryoGlassColors.Ice
                        )
                    }
                }
            }

            SavedSkins(Modifier.weight(1f).fillMaxWidth(), ui, actions, grid)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CryoTonalButton(modifier = Modifier.weight(1f), onClick = actions.onCancel) {
                    Text(text = stringResource(R.string.generic_cancel), maxLines = 1)
                }
                CryoButton(modifier = Modifier.weight(1f), enabled = ui.canApply, onClick = actions.onApply) {
                    Text(text = stringResource(R.string.cryo_wardrobe_apply), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SavedSkins(modifier: Modifier, ui: WardrobeUi, actions: WardrobeActions, grid: LazyGridState) {
    val shelf = ui.shelf
    if (shelf == null || (shelf.entries.isEmpty() && ui.defaultSelected == null)) {
        Box(modifier, contentAlignment = Alignment.Center) {
            if (shelf == null) CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 2.5.dp, color = CryoGlassColors.Ice)
            else Text(
                text = stringResource(R.string.cryo_wardrobe_empty),
                style = MaterialTheme.typography.labelLarge,
                color = CryoGlassColors.Frost.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
        }
        return
    }
    //só um cartão por vez pergunta se pode apagar; rolar a lista desiste
    var asking by remember { mutableStateOf<File?>(null) }
    LaunchedEffect(grid.isScrollInProgress) { if (grid.isScrollInProgress) asking = null }

    BoxWithConstraints(modifier) {
        val cards = shelf.entries.size + if (ui.defaultSelected != null) 1 else 0
        val columns = ((maxWidth - SideInset * 2 + CardGap) / (CardMinWidth + CardGap)).toInt().coerceAtLeast(1)
        val free = maxHeight - SideInset * 2
        //a altura do cartão sai do espaço livre: poucas skins ficam grandes numa fileira só; com mais, cabem duas inteiras
        val cardHeight = if (cards <= columns) free.coerceIn(84.dp, 156.dp)
        else ((free - CardGap * (VISIBLE_ROWS - 1)) / VISIBLE_ROWS).coerceIn(84.dp, 136.dp)
        LazyVerticalGrid(
            modifier = Modifier.fillMaxSize().fadingEdges(grid),
            state = grid,
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(SideInset),
            horizontalArrangement = Arrangement.spacedBy(CardGap),
            verticalArrangement = Arrangement.spacedBy(CardGap, if (cards <= columns) Alignment.CenterVertically else Alignment.Top)
        ) {
            if (ui.defaultSelected != null) {
                item(key = "default", contentType = "default") {
                    DefaultSkinCard(Modifier.fillMaxWidth().height(cardHeight), ui.defaultSelected, actions.onDefault)
                }
            }
            items(shelf.entries, key = { it.file.absolutePath }, contentType = { "skin" }) { entry ->
                SkinCard(
                    modifier = Modifier.animateItem().fillMaxWidth().height(cardHeight),
                    entry = entry,
                    selected = ui.selected == entry.file,
                    inUse = shelf.inUse == entry.file,
                    asking = asking == entry.file,
                    onClick = {
                        asking = null
                        actions.onPick(entry)
                    },
                    onAsk = { asking = if (it) entry.file else null },
                    onDelete = {
                        asking = null
                        actions.onDelete(entry)
                    }
                )
            }
        }
    }
}

/** Some com as pontas da lista onde ainda há skins e mostra ao lado em que altura dela você está. */
private fun Modifier.fadingEdges(grid: LazyGridState): Modifier = this
    .graphicsLayer {
        compositingStrategy = if (grid.canScrollBackward || grid.canScrollForward) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }
    .drawWithContent {
        drawContent()
        if (!grid.canScrollBackward && !grid.canScrollForward) return@drawWithContent
        val fade = 16.dp.toPx()
        if (grid.canScrollBackward) drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, fade), Offset.Zero, Size(size.width, fade), blendMode = BlendMode.DstIn
        )
        if (grid.canScrollForward) drawRect(
            Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - fade, size.height),
            Offset(0f, size.height - fade), Size(size.width, fade), blendMode = BlendMode.DstIn
        )
        val info = grid.layoutInfo
        val first = info.visibleItemsInfo.firstOrNull() ?: return@drawWithContent
        val columns = info.maxSpan.coerceAtLeast(1)
        val step = first.size.height + CardGap.toPx()
        val total = (info.totalItemsCount + columns - 1) / columns * step
        val seen = (size.height / total).coerceIn(0.12f, 1f)
        val at = ((first.row * step - first.offset.y) / (total - size.height).coerceAtLeast(1f)).coerceIn(0f, 1f)
        val bar = Size(3.dp.toPx(), size.height * seen)
        val radius = CornerRadius(bar.width / 2f)
        val x = size.width - bar.width
        drawRoundRect(CryoGlassColors.Ice.copy(alpha = 0.14f), Offset(x, 0f), Size(bar.width, size.height), radius)
        drawRoundRect(CryoGlassColors.Ice.copy(alpha = 0.85f), Offset(x, (size.height - bar.height) * at), bar, radius)
    }

@Composable
private fun CardFrame(modifier: Modifier, selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .then(if (selected) Modifier.cryoGlow(20.dp, selected = true, strength = 0.8f, maxSpread = 5.dp) else Modifier)
            .clip(CardShape)
            .background(
                Brush.verticalGradient(
                    if (selected) listOf(CryoGlassColors.Ice.copy(alpha = 0.34f), CryoGlassColors.Navy)
                    else listOf(Color.White.copy(alpha = 0.09f), CryoGlassColors.Navy.copy(alpha = 0.55f))
                )
            )
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) cryoBorderBrush(1.5f) else Brush.linearGradient(listOf(CryoGlassColors.Ice.copy(alpha = 0.30f), CryoGlassColors.Ice.copy(alpha = 0.10f))),
                CardShape
            )
            .clickable(onClick = onClick)
    ) { content() }
}

@Composable
private fun CardTag(text: String, filled: Boolean) {
    FitText(
        modifier = Modifier
            .padding(horizontal = 8.dp)
            .clip(CircleShape)
            .then(if (filled) Modifier.cryoBackground(cryoGradient()) else Modifier.background(CryoGlassColors.Ice.copy(alpha = 0.14f)))
            .padding(horizontal = 9.dp, vertical = 1.dp),
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 13.sp, letterSpacing = 0.6.sp, shadow = null),
        weight = FontWeight.Black,
        color = if (filled) CryoGlassColors.Deep else CryoGlassColors.Ice,
        min = 6.sp
    )
}

/** Skin salva: corpo inteiro, WIDE/SLIM (ou "Em uso") e a lixeira, que pergunta antes de apagar. */
@Composable
private fun SkinCard(
    modifier: Modifier,
    entry: SkinLibrary.Entry,
    selected: Boolean,
    inUse: Boolean,
    asking: Boolean,
    onClick: () -> Unit,
    onAsk: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val slim = entry.model == SkinModelType.ALEX
    val body by produceState(skinFrontCache.get(skinFrontKey(entry.file, slim)), entry.file, entry.model) {
        if (value == null) value = withContext(Dispatchers.IO) { skinFrontBitmap(entry.file, slim) }
    }
    CardFrame(modifier, selected, onClick) {
        Column(
            modifier = Modifier.fillMaxSize().alpha(if (asking) 0.18f else 1f).padding(top = 7.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(Modifier.weight(1f).aspectRatio(0.5f, matchHeightConstraintsFirst = true)) {
                body?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.None) }
            }
            CardTag(if (inUse) stringResource(R.string.cryo_account_in_use) else if (slim) "SLIM" else "WIDE", filled = inUse)
        }
        if (asking) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 7.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
            ) {
                AskButton(stringResource(R.string.generic_delete), danger = true, onClick = onDelete)
                AskButton(stringResource(R.string.generic_cancel), danger = false, onClick = { onAsk(false) })
            }
        } else {
            //o toque pega o canto inteiro do cartão, não só o desenho da lixeira
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).clickable { onAsk(true) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(25.dp)
                            .clip(CircleShape)
                            .background(CryoGlassColors.Deep.copy(alpha = 0.65f))
                            .border(1.dp, CryoDanger.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(painterResource(R.drawable.ic_delete_outlined), stringResource(R.string.generic_delete), Modifier.size(15.dp), tint = CryoDanger)
                    }
                }
            }
        }
    }
}

@Composable
private fun AskButton(text: String, danger: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(CircleShape)
            .background(if (danger) CryoDanger else CryoGlassColors.Deep.copy(alpha = 0.85f))
            .border(1.dp, if (danger) Color.White.copy(alpha = 0.55f) else CryoGlassColors.Ice.copy(alpha = 0.5f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        FitText(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(shadow = null),
            weight = FontWeight.Black,
            color = if (danger) Color(0xFF2A0610) else Color.White
        )
    }
}

/** Conta local: tirar a skin e voltar para a padrão do jogo. */
@Composable
private fun DefaultSkinCard(modifier: Modifier, selected: Boolean, onClick: () -> Unit) {
    CardFrame(modifier, selected, onClick) {
        Column(
            modifier = Modifier.fillMaxSize().padding(top = 7.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(CryoGlassColors.Ice.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_restart_alt), null, Modifier.size(22.dp), tint = CryoGlassColors.Ice)
                }
            }
            CardTag(stringResource(R.string.generic_reset), filled = false)
        }
    }
}

/** Braços largos ou finos: uma chave só, com os dois lados do mesmo tamanho. */
@Composable
private fun ArmSwitch(modifier: Modifier, model: SkinModelType, enabled: Boolean, onArm: (SkinModelType) -> Unit) {
    Row(
        modifier = modifier
            .height(36.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(CryoGlassColors.Deep.copy(alpha = 0.55f))
            .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.35f), CircleShape)
            .padding(3.dp)
    ) {
        listOf(
            SkinModelType.STEVE to R.string.account_change_skin_arm_wide,
            SkinModelType.ALEX to R.string.account_change_skin_arm_slim
        ).forEach { (type, label) ->
            val on = model == type
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .then(if (on) Modifier.cryoBackground(cryoGradient()) else Modifier)
                    .clickable(enabled = enabled && !on) { onArm(type) }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                FitText(
                    text = stringResource(label),
                    style = MaterialTheme.typography.labelMedium.copy(shadow = null),
                    weight = FontWeight.Black,
                    color = if (on) CryoGlassColors.Deep else Color.White.copy(alpha = 0.85f),
                    lines = 2
                )
            }
        }
    }
}

@Composable
private fun ActionPill(
    modifier: Modifier,
    text: String,
    primary: Boolean = false,
    loading: Boolean = false,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .then(if (primary) Modifier.cryoGlow(22.dp, selected = true, strength = 0.5f, maxSpread = 6.dp) else Modifier)
            .clip(CircleShape)
            .then(
                if (primary) Modifier.cryoBackground(cryoGradient())
                else Modifier.background(Brush.horizontalGradient(listOf(CryoGlassColors.Ice.copy(alpha = 0.18f), CryoGlassColors.Aurora.copy(alpha = 0.10f))))
            )
            .border(1.dp, if (primary) Brush.linearGradient(listOf(Color.White.copy(alpha = 0.8f), CryoGlassColors.Ice)) else cryoBorderBrush(), CircleShape)
            .clickable(enabled = !loading, onClick = onClick)
            .padding(start = 6.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (primary) Color.White.copy(alpha = 0.35f) else CryoGlassColors.Deep.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = CryoGlassColors.Ice) else icon()
        }
        FitText(
            modifier = Modifier.weight(1f),
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(shadow = null),
            weight = FontWeight.Black,
            color = if (primary) CryoGlassColors.Deep else Color.White,
            align = TextAlign.Start,
            lines = 2
        )
    }
}

/** Texto que diminui a letra até caber, em qualquer idioma. Com duas linhas, quebra só entre as palavras. */
@Composable
private fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle,
    weight: FontWeight = FontWeight.Medium,
    color: Color = Color.Unspecified,
    align: TextAlign = TextAlign.Center,
    min: TextUnit = 7.sp,
    lines: Int = 1
) {
    @Composable
    fun Line(modifier: Modifier, max: TextUnit) = Text(
        text = text,
        modifier = modifier,
        style = if (lines > 1) style.copy(lineHeight = 1.05.em) else style,
        fontWeight = weight,
        color = color,
        textAlign = align,
        maxLines = lines,
        softWrap = lines > 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = min, maxFontSize = max, stepSize = 0.5.sp)
    )
    if (lines == 1) return Line(modifier, style.fontSize)
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current.merge(style).copy(fontWeight = weight)
    val word = remember(text, base) { text.split(' ').maxOf { measurer.measure(it, base, maxLines = 1).size.width } }
    BoxWithConstraints(modifier, contentAlignment = Alignment.CenterStart.takeIf { align == TextAlign.Start } ?: Alignment.Center) {
        val fit = (constraints.maxWidth * 0.98f / word.coerceAtLeast(1)).coerceAtMost(1f)
        Line(Modifier, (style.fontSize.value * fit).coerceAtLeast(min.value + 0.5f).sp)
    }
}

/** Miniaturas já montadas (rolar a lista não decodifica a skin de novo). */
private val skinFrontCache = LruCache<String, ImageBitmap>(160)

private fun skinFrontKey(file: File, slim: Boolean) = "${file.absolutePath}:${file.lastModified()}:${file.length()}:$slim"

/** Frente da skin (corpo inteiro, 16 x 32 px) para os cartões das skins salvas. */
private fun skinFrontBitmap(file: File, slim: Boolean): ImageBitmap? {
    val key = skinFrontKey(file, slim)
    skinFrontCache.get(key)?.let { return it }
    return buildSkinFrontBitmap(file, slim)?.also { skinFrontCache.put(key, it) }
}

private fun buildSkinFrontBitmap(file: File, slim: Boolean): ImageBitmap? = runCatching {
    val src = BitmapFactory.decodeFile(file.absolutePath) ?: return@runCatching null
    val modern = src.height >= 64
    val out = Bitmap.createBitmap(16, 32, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    fun part(x: Int, y: Int, w: Int, h: Int, dx: Int, dy: Int, mirror: Boolean = false) {
        if (x + w > src.width || y + h > src.height) return
        val piece = Bitmap.createBitmap(src, x, y, w, h)
        val p = if (mirror) {
            val m = Matrix().apply { preScale(-1f, 1f) }
            Bitmap.createBitmap(piece, 0, 0, w, h, m, false)
        } else piece
        c.drawBitmap(p, dx.toFloat(), dy.toFloat(), null)
    }
    val armW = if (slim) 3 else 4
    val armOff = if (slim) 1 else 0
    //cabeça, corpo, braços e pernas (frente) + camadas de cima
    part(8, 8, 8, 8, 4, 0)
    part(20, 20, 8, 12, 4, 8)
    part(44, 20, armW, 12, armOff, 8)
    if (modern) part(36, 52, armW, 12, 12, 8) else part(44, 20, armW, 12, 12, 8, mirror = true)
    part(4, 20, 4, 12, 4, 20)
    if (modern) part(20, 52, 4, 12, 8, 20) else part(4, 20, 4, 12, 8, 20, mirror = true)
    part(40, 8, 8, 8, 4, 0)
    if (modern) {
        part(20, 36, 8, 12, 4, 8)
        part(44, 36, armW, 12, armOff, 8)
        part(52, 52, armW, 12, 12, 8)
        part(4, 36, 4, 12, 4, 20)
        part(4, 52, 4, 12, 8, 20)
    }
    out.asImageBitmap()
}.getOrNull()
