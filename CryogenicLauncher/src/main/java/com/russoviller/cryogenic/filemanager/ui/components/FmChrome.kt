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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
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
import com.russoviller.cryogenic.ui.components.CryoDanger
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoGlassGem
import com.russoviller.cryogenic.ui.components.cryoGlassTile
import com.russoviller.cryogenic.ui.components.cryoLiquidPress
import com.russoviller.cryogenic.ui.components.cryoSmokedGlass
import com.russoviller.cryogenic.ui.screens.game.BootText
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

/** A barra de cima: o voltar, o meio de cada tela e os botões dela. */
@Composable
fun FmHeader(@DrawableRes backIcon: Int, backLabel: String, onBack: () -> Unit, actions: List<FmAction>, modifier: Modifier = Modifier, wide: Boolean = true, center: @Composable RowScope.() -> Unit) = Row(
    modifier = modifier.fillMaxWidth().height(54.dp).cryoSmokedGlass(27.dp, depth = 1.15f, glow = false).padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (wide) 7.dp else 5.dp)
) {
    FmGem(backIcon, backLabel, active = true, onClick = onBack)
    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, content = center)
    actions.forEach { a ->
        if (a.main && wide) FmPill(a.icon, a.label, onClick = a.onClick)
        else FmGem(a.icon, a.label, enabled = a.enabled, active = a.active || a.main, danger = a.danger, onClick = a.onClick)
    }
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
    LazyRow(modifier, state, verticalAlignment = Alignment.CenterVertically) {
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
    if (wide) Row(glass.height(62.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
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
        modifier = Modifier.width(66.dp).height(60.dp).alpha(if (action.enabled) 1f else 0.35f).cryoLiquidPress(press)
            .cryoGlassTile(16.dp, active = action.active, accent = if (action.danger) CryoDanger else Color.Unspecified)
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

/** Opções numa folha que entra pela direita, dentro da própria página. */
@Composable
fun BoxScope.FmSheet(open: Boolean, title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(open, Modifier.fillMaxSize(), enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable(remember { MutableInteractionSource() }, null, onClick = onClose))
    }
    AnimatedVisibility(
        open, Modifier.align(Alignment.CenterEnd).padding(8.dp), enter = slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it + it / 4 }, exit = slideOutHorizontally(tween(200)) { it + it / 4 }
    ) {
        Column(
            Modifier.width(310.dp).fillMaxHeight().cryoSmokedGlass(28.dp, depth = 2.1f).clickable(remember { MutableInteractionSource() }, null) { }.padding(start = 14.dp, end = 14.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BootText(title.uppercase(), 17.sp, Color.White, Modifier.weight(1f), fit = 10.sp, brush = Brush.verticalGradient(listOf(Color.White, CryoGlassColors.Ice)))
                FmGem(R.drawable.ic_close, stringResource(R.string.generic_close), size = 34.dp, onClick = onClose)
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(7.dp), content = content)
        }
    }
}

@Composable
fun FmSheetRow(@DrawableRes icon: Int, label: String, modifier: Modifier = Modifier, active: Boolean = false, enabled: Boolean = true, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Row(
        modifier = modifier.fillMaxWidth().height(48.dp).alpha(if (enabled) 1f else 0.35f).cryoLiquidPress(press).cryoGlassTile(16.dp, active = active)
            .clickable(press, LocalIndication.current, enabled = enabled, onClick = onClick).padding(start = 7.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(Modifier.size(34.dp).cryoGlassGem(11.dp), contentAlignment = Alignment.Center) { Icon(painterResource(icon), null, Modifier.size(19.dp), tint = CryoGlassColors.Deep) }
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        trailing?.invoke()
    }
}

/** Marca redonda: cheia com o certo, ou só o aro. */
@Composable
fun FmMark(on: Boolean, size: Dp = 24.dp) = Box(Modifier.size(size).then(if (on) Modifier.cryoGlassGem(size / 2) else Modifier.cryoGlassTile(size / 2)), contentAlignment = Alignment.Center) {
    if (on) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(size * 0.66f), tint = CryoGlassColors.Deep)
}

/** Título de um grupo, com a quantidade e uma linha de gelo até o fim. */
@Composable
fun FmGroupTitle(text: String, count: Int?, modifier: Modifier = Modifier) = Row(modifier.fillMaxWidth().height(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    BootText(text.uppercase(), 13.sp, CryoGlassColors.Ice, spacing = 0.6.sp)
    if (count != null) Box(Modifier.clip(CircleShape).background(CryoGlassColors.Ice.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 2.dp)) { BootText("$count", 11.sp, Color.White) }
    Box(Modifier.weight(1f).height(1.5.dp).background(Brush.horizontalGradient(listOf(CryoGlassColors.Ice.copy(alpha = 0.45f), Color.Transparent))))
}
