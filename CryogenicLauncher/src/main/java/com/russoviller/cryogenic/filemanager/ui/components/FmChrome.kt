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

package com.russoviller.cryogenic.filemanager.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.ui.components.cryoGradient
import com.russoviller.cryogenic.ui.components.cryoGlassShape
import com.russoviller.cryogenic.ui.components.cryoGlass
import com.russoviller.cryogenic.ui.components.cryoBackground
import androidx.compose.foundation.border
import com.russoviller.cryogenic.ui.components.CryoDanger
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoGlassGem
import com.russoviller.cryogenic.ui.components.cryoGlassTile
import com.russoviller.cryogenic.ui.components.cryoLiquidPress
import com.russoviller.cryogenic.ui.components.cryoSmokedGlass
import java.nio.file.Path

/*
 * As peças da página de arquivos: a barra de cima com o caminho, a doca de ações embaixo e a folha de opções do lado.
 *
 * Tudo fica na própria página, sem abrir outra janela por cima: no celular, cada janela nova trazia a barra de navegação do sistema de
 * volta, a página encolhia e os arquivos trocavam de lugar debaixo do dedo.
 */

/** Uma ação com nome: o ícone sozinho não diz o que faz. */
class FmAction(
    @field:DrawableRes val icon: Int, val label: String, val enabled: Boolean = true, val active: Boolean = false, val danger: Boolean = false,
    /** o principal do grupo: aceso e com o nome do lado */
    val main: Boolean = false, val onClick: () -> Unit
)

/** Botão redondo só com o ícone. [label] é o nome lido pela acessibilidade. */
@Composable
fun FmGem(@DrawableRes icon: Int, label: String, modifier: Modifier = Modifier, size: Dp = 38.dp, enabled: Boolean = true, active: Boolean = false, danger: Boolean = false, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Box(
        modifier = modifier.size(size).alpha(if (enabled) 1f else 0.35f).cryoLiquidPress(press)
            .then(if (active) Modifier.cryoGlassGem(size / 2) else Modifier.cryoGlassTile(size / 2, accent = if (danger) CryoDanger else Color.Unspecified))
            .clickable(press, LocalIndication.current, enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(painterResource(icon), label, Modifier.size(size * 0.5f), tint = if (active) CryoGlassColors.Deep else if (danger) CryoDanger else CryoGlassColors.Ice) }
}

/** Botão aceso com o nome. */
@Composable
fun FmPill(@DrawableRes icon: Int, label: String, modifier: Modifier = Modifier, height: Dp = 38.dp, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Row(
        modifier = modifier.height(height).cryoLiquidPress(press).cryoGlassGem(height / 2).clickable(press, LocalIndication.current, onClick = onClick).padding(start = 11.dp, end = 15.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(painterResource(icon), null, Modifier.size(height * 0.5f), tint = CryoGlassColors.Deep)
        Text(label, style = MaterialTheme.typography.labelLarge.copy(shadow = null), fontWeight = FontWeight.Black, color = CryoGlassColors.Deep, maxLines = 1)
    }
}

/** Botão da barra de cima com o nome, no mesmo desenho dos da barra do Launcher. */
@Composable
private fun FmBarPill(action: FmAction) {
    val press = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.height(BAR).alpha(if (action.enabled) 1f else 0.4f).cryoLiquidPress(press).fmBarGlass()
            .clickable(press, LocalIndication.current, enabled = action.enabled, onClick = action.onClick).padding(start = 4.dp, end = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).then(if (action.danger) Modifier.background(CryoDanger) else Modifier.cryoBackground(cryoGradient())), contentAlignment = Alignment.Center) { Icon(painterResource(action.icon), null, Modifier.size(18.dp), tint = CryoGlassColors.Deep) }
        Text(action.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
    }
}

private val BAR = 40.dp
@Composable
private fun Modifier.fmBarGlass() = cryoGlass(shape = cryoGlassShape(BAR / 2), glow = false, cornerRadius = BAR / 2)

/** A barra de cima: uma cápsula com o voltar e onde a pessoa está, e os botões da tela com nome (só o ícone quando não cabe). */
@Composable
fun FmHeader(@DrawableRes backIcon: Int, backLabel: String, onBack: () -> Unit, actions: List<FmAction>, modifier: Modifier = Modifier, wide: Boolean = true, center: @Composable RowScope.() -> Unit) = Row(
    modifier = modifier.fillMaxWidth().height(BAR), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (wide) 8.dp else 5.dp)
) {
    Row(Modifier.weight(1f).fillMaxHeight().fmBarGlass().padding(start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(32.dp).clip(CircleShape).cryoBackground(cryoGradient()).clickable(onClickLabel = backLabel, onClick = onBack), contentAlignment = Alignment.Center) { Icon(painterResource(backIcon), backLabel, Modifier.size(18.dp), tint = CryoGlassColors.Deep) }
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, content = center)
    }
    actions.forEach { a -> if (wide) FmBarPill(a) else FmGem(a.icon, a.label, enabled = a.enabled, active = a.active || a.main, danger = a.danger, onClick = a.onClick) }
}

/** O caminho até aqui, em pedaços: tocar num deles volta para ele. */
@Composable
fun FmTrail(root: Path?, current: Path?, rootLabel: String, onOpen: (Path) -> Unit, modifier: Modifier = Modifier) {
    val steps = remember(root, current) {
        if (root == null || current == null) emptyList()
        else buildList { add(root); if (current != root && current.startsWith(root)) { var at: Path = root; root.relativize(current).forEach { at = at.resolve(it); add(at) } } }
    }
    val state = rememberLazyListState()
    LaunchedEffect(steps) { if (steps.isNotEmpty()) state.scrollToItem(steps.lastIndex) }
    //o que passa da borda some aos poucos, sem cortar uma letra ao meio
    val before by remember { derivedStateOf { state.canScrollBackward } }; val after by remember { derivedStateOf { state.canScrollForward } }
    val fade = Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent(); val w = 26.dp.toPx()
        if (before) drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, w), size = Size(w, size.height), blendMode = BlendMode.DstIn)
        if (after) drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - w, size.width), Offset(size.width - w, 0f), Size(w, size.height), blendMode = BlendMode.DstIn)
    }
    LazyRow(modifier.then(fade), state, verticalAlignment = Alignment.CenterVertically) {
        itemsIndexed(steps, key = { _, step -> step.toString() }) { i, step ->
            val here = i == steps.lastIndex
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (i > 0) Icon(painterResource(R.drawable.ic_keyboard_arrow_right), null, Modifier.size(15.dp), tint = CryoGlassColors.Ice.copy(alpha = 0.6f))
                Row(
                    Modifier.clip(RoundedCornerShape(13.dp)).then(if (here) Modifier.background(CryoGlassColors.Ice.copy(alpha = 0.16f)) else Modifier).clickable(enabled = !here) { onOpen(step) }.padding(horizontal = 9.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (i == 0) Icon(painterResource(R.drawable.ic_home_filled), rootLabel, Modifier.size(17.dp), tint = CryoGlassColors.Ice)
                    if (i > 0 || here) Text(
                        if (i == 0) rootLabel else step.fileName.toString(), Modifier.widthIn(max = if (here) 320.dp else 170.dp), maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (here) FontWeight.Black else FontWeight.SemiBold, color = if (here) Color.White else CryoGlassColors.Frost.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}

/** Procurar: filtra a pasta enquanto a pessoa digita, e o botão leva a busca para dentro das subpastas. */
@Composable
fun FmFilterField(text: String, onText: (String) -> Unit, onDeep: () -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(
        modifier = modifier.height(38.dp).cryoGlassTile(19.dp, active = true).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(painterResource(R.drawable.ic_search), null, Modifier.size(18.dp), tint = CryoGlassColors.Ice)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (text.isEmpty()) Text(stringResource(R.string.cryo_fm_search_here), style = MaterialTheme.typography.bodyMedium, color = CryoGlassColors.Frost.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                text, onText, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White), cursorBrush = SolidColor(CryoGlassColors.Ice),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { onDeep() })
            )
        }
        if (text.isNotBlank()) Text(
            stringResource(R.string.cryo_fm_search_all), Modifier.cryoGlassGem(15.dp).clickable(onClick = onDeep).padding(horizontal = 11.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelMedium.copy(shadow = null), fontWeight = FontWeight.Black, color = CryoGlassColors.Deep, maxLines = 1
        )
    }
}

/** Os avisos do gerenciador aparecem na própria barra de cima, no lugar do caminho, e não num balão por cima dos arquivos. */
@Composable
fun FmNotice(host: SnackbarHostState, modifier: Modifier = Modifier, otherwise: @Composable () -> Unit) {
    AnimatedContent(host.currentSnackbarData, modifier, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, contentAlignment = Alignment.CenterStart, label = "fmNotice") { data ->
        if (data == null) otherwise()
        else Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable { data.dismiss() }.padding(horizontal = 9.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(painterResource(R.drawable.ic_info_filled), null, Modifier.size(18.dp), tint = CryoGlassColors.Ice)
            Text(data.visuals.message, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ------------------------------------------------------------------ a doca de ações

/** O que a doca mostra agora. [key] igual = é a mesma coisa (só os botões mudaram). */
class FmDockContent(
    val key: String, val title: String, val text: String, val actions: List<FmAction>, val onClose: () -> Unit, val closeLabel: String,
    val art: @Composable () -> Unit
)

/** Sobe de baixo quando algo é tocado: o que foi escolhido, tudo o que dá para fazer com ele (com nome) e o fechar. */
@Composable
fun BoxScope.FmDock(content: FmDockContent?, wide: Boolean) = AnimatedContent(
    targetState = content, contentKey = { it?.key }, modifier = Modifier.align(Alignment.BottomCenter), label = "fmDock",
    transitionSpec = { (slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(160))) togetherWith (slideOutVertically(tween(180)) { it } + fadeOut(tween(140))) }
) { dock ->
    if (dock == null) { Box(Modifier.fillMaxWidth()); return@AnimatedContent }
    val head = @Composable { modifier: Modifier ->
        Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            dock.art()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(dock.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
                Text(dock.text, style = MaterialTheme.typography.labelSmall, color = CryoGlassColors.Frost.copy(alpha = 0.8f), maxLines = if (dock.actions.size > 2) 1 else 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    val buttons = @Composable { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) { dock.actions.forEach { DockButton(it) } } }
    val glass = Modifier.fillMaxWidth().cryoSmokedGlass(26.dp, depth = 1.9f).clickable(remember { MutableInteractionSource() }, null) { }.padding(9.dp)
    if (wide) Row(glass.height(50.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        head(Modifier.weight(1f).widthIn(min = 130.dp))
        Box(Modifier.weight(if (dock.actions.size > 2) 3.1f else 0.9f), contentAlignment = Alignment.CenterEnd) { buttons() }
        FmGem(R.drawable.ic_close, dock.closeLabel, onClick = dock.onClose)
    } else Column(glass, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) { head(Modifier.weight(1f)); FmGem(R.drawable.ic_close, dock.closeLabel, onClick = dock.onClose) }
        buttons()
    }
}

@Composable
private fun DockButton(action: FmAction) {
    if (action.main) { FmPill(action.icon, action.label, Modifier.alpha(if (action.enabled) 1f else 0.4f), height = 46.dp) { if (action.enabled) action.onClick() }; return }
    val press = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier.width(70.dp).height(48.dp).alpha(if (action.enabled) 1f else 0.35f).cryoLiquidPress(press).fmFlat(14.dp, action.active, action.danger)
            .clickable(press, LocalIndication.current, enabled = action.enabled, onClick = action.onClick).padding(horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
    ) {
        Icon(painterResource(action.icon), null, Modifier.size(21.dp), tint = if (action.danger) CryoDanger else CryoGlassColors.Ice)
        Text(
            action.label, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = if (' ' in action.label) 2 else 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, color = if (action.danger) CryoDanger else Color.White,
            softWrap = ' ' in action.label, autoSize = TextAutoSize.StepBased(minFontSize = 7.5.sp, maxFontSize = 10.5.sp, stepSize = 0.5.sp), style = MaterialTheme.typography.labelSmall.copy(lineHeight = 11.sp, letterSpacing = 0.sp)
        )
    }
}

// ------------------------------------------------------------------ a folha do lado

/** Opções numa folha que entra pela direita, dentro da própria página. [head] = o que vai no lugar do título. */
@Composable
fun BoxScope.FmSheet(open: Boolean, title: String, onClose: () -> Unit, head: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(open, Modifier.fillMaxSize(), enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(remember { MutableInteractionSource() }, null, onClick = onClose))
    }
    AnimatedVisibility(
        open, Modifier.align(Alignment.CenterEnd).padding(8.dp), enter = slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it + it / 4 }, exit = slideOutHorizontally(tween(200)) { it + it / 4 }
    ) {
        Column(
            Modifier.width(320.dp).fillMaxHeight().cryoSmokedGlass(26.dp, depth = 2.1f).clickable(remember { MutableInteractionSource() }, null) { }.padding(start = 12.dp, end = 12.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { if (head != null) head() else Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                FmGem(R.drawable.ic_close, stringResource(R.string.generic_close), size = 34.dp, onClick = onClose)
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp), content = content)
        }
    }
}

/** O que dá para fazer com um item, em duas colunas: ícone e nome. O que apaga fica sozinho, na última linha. */
@Composable
fun FmActionGrid(actions: List<FmAction>) {
    val (last, rest) = actions.partition { it.danger }
    (rest.chunked(2) + last.map { listOf(it) }).forEach { line ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            line.forEach { a ->
                val press = remember { MutableInteractionSource() }
                Row(
                    Modifier.weight(1f).height(46.dp).alpha(if (a.enabled) 1f else 0.35f).cryoLiquidPress(press).fmFlat(14.dp, a.active, a.danger).clickable(press, LocalIndication.current, enabled = a.enabled, onClick = a.onClick).padding(start = 11.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Icon(painterResource(a.icon), null, Modifier.size(20.dp), tint = if (a.danger) CryoDanger else CryoGlassColors.Ice)
                    Text(
                        a.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, color = if (a.danger) CryoDanger else Color.White,
                        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 13.5.sp, stepSize = 0.5.sp), style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.sp)
                    )
                }
            }
            if (line.size == 1 && !line[0].danger) Box(Modifier.weight(1f))
        }
    }
}

/** Um item liso dentro de um painel de vidro: sem outra borda de vidro em volta, para a página não virar vidro em cima de vidro. */
fun Modifier.fmFlat(radius: Dp, active: Boolean = false, danger: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius); val tint = if (danger) CryoDanger else CryoGlassColors.Ice
    return clip(shape).background(tint.copy(alpha = if (active) 0.24f else if (danger) 0.13f else 0.09f)).then(if (active) Modifier.border(1.dp, tint.copy(alpha = 0.75f), shape) else Modifier)
}

@Composable
fun FmSheetRow(@DrawableRes icon: Int, label: String, modifier: Modifier = Modifier, active: Boolean = false, enabled: Boolean = true, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Row(
        modifier = modifier.fillMaxWidth().height(46.dp).alpha(if (enabled) 1f else 0.35f).cryoLiquidPress(press).fmFlat(14.dp, active)
            .clickable(press, LocalIndication.current, enabled = enabled, onClick = onClick).padding(start = 12.dp, end = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(painterResource(icon), null, Modifier.size(21.dp), tint = CryoGlassColors.Ice)
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        trailing?.invoke()
    }
}

/** Marca redonda: cheia com o certo, ou só o aro. */
@Composable
fun FmMark(on: Boolean, size: Dp = 22.dp) = Box(Modifier.size(size).clip(CircleShape).then(if (on) Modifier.cryoBackground(cryoGradient()) else Modifier.border(1.5.dp, CryoGlassColors.Frost.copy(alpha = 0.55f), CircleShape)), contentAlignment = Alignment.Center) {
    if (on) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(size * 0.66f), tint = CryoGlassColors.Deep)
}
