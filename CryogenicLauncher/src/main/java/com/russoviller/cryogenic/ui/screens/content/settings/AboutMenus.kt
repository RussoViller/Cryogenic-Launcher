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

package com.russoviller.cryogenic.ui.screens.content.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.library.LibraryInfo
import com.russoviller.cryogenic.library.libraryData
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.CryoIconOrb
import com.russoviller.cryogenic.ui.components.fadeEdge
import com.russoviller.cryogenic.ui.components.lazyScrollWithBar

/** Os menus que a aba Sobre abre, um botão para cada. */
internal enum class AboutMenu(
    @param:DrawableRes val icon: Int,
    @param:StringRes val title: Int,
    /** o que aparece no botão, com a quantidade */
    @param:StringRes val hint: Int,
    /** o que aparece dentro do menu, embaixo do título */
    @param:StringRes val summary: Int
) {
    CREDITS(R.drawable.ic_favorite_filled, R.string.cryo_credits_title, R.string.cryo_about_credits_hint, R.string.cryo_credits_summary),
    LIBRARIES(R.drawable.ic_extension_outlined, R.string.about_library_title, R.string.cryo_about_libraries_hint, R.string.cryo_about_libraries_summary);

    val count: Int get() = if (this == CREDITS) credits.size else libraryData.size
    val accent: Color get() = if (this == CREDITS) CryoGlassColors.Ice else CryoGlassColors.Aurora
}

/*
 * Os botões e os menus têm fundo fechado e escuro, sem depender da opacidade escolhida para a interface nem do vidro líquido:
 * o texto claro aparece com qualquer wallpaper atrás, até os bem claros.
 */
private fun dark(color: Color): Color = if (color.luminance() > 0.05f) lerp(color, Color.Black, 0.65f) else color
private fun solid(accent: Color, tint: Float = 0.12f): Brush = Brush.verticalGradient(listOf(lerp(dark(CryoGlassColors.Navy), accent, tint), dark(CryoGlassColors.Deep)))
private fun rim(accent: Color): Brush = Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.28f), CryoGlassColors.Aurora.copy(alpha = 0.65f)))

/** Os dois botões, lado a lado (em tela estreita, um embaixo do outro). */
@Composable
internal fun AboutMenuButtons(modifier: Modifier = Modifier, onOpen: (AboutMenu) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth >= 460.dp) Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AboutMenu.entries.forEach { menu -> AboutMenuButton(menu, Modifier.weight(1f).fillMaxHeight()) { onOpen(menu) } }
        } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AboutMenu.entries.forEach { menu -> AboutMenuButton(menu, Modifier.fillMaxWidth()) { onOpen(menu) } }
        }
    }
}

@Composable
private fun AboutMenuButton(menu: AboutMenu, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp); val accent = menu.accent
    Row(
        modifier = modifier
            .clip(shape)
            .background(solid(accent, 0.18f))
            .border(1.5.dp, rim(accent), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 80.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CryoIconOrb(menu.icon, size = 46, accent = accent)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(text = stringResource(menu.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.White)
            Text(text = stringResource(menu.hint, menu.count), style = MaterialTheme.typography.labelSmall, color = CryoGlassColors.Frost.copy(alpha = 0.88f))
        }
        Box(Modifier.size(32.dp).clip(CircleShape).background(accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_keyboard_arrow_right), null, Modifier.size(20.dp), tint = accent)
        }
    }
}

/** O menu aberto por cima da aba. [libraries] fica com quem abriu: depois de ler uma licença, a lista volta no mesmo lugar. */
@Composable
internal fun AboutMenuDialog(
    menu: AboutMenu,
    libraries: LazyListState,
    openLicense: (raw: Int) -> Unit,
    openLink: (url: String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        AboutMenuPanel(menu, libraries, openLicense, openLink, onDismiss)
    }
}

@Composable
internal fun AboutMenuPanel(
    menu: AboutMenu,
    libraries: LazyListState,
    openLicense: (raw: Int) -> Unit,
    openLink: (url: String) -> Unit,
    onDismiss: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp); val accent = menu.accent
    Column(
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .fillMaxHeight(0.94f)
            .clip(shape)
            .background(solid(accent))
            .border(1.5.dp, rim(accent), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CryoIconOrb(menu.icon, size = 42, accent = accent)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(menu.title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, brush = Brush.horizontalGradient(listOf(Color.White, accent)))
                )
                Text(text = stringResource(menu.summary), style = MaterialTheme.typography.labelSmall, color = CryoGlassColors.Frost.copy(alpha = 0.88f))
            }
            RoundAction(R.drawable.ic_close, stringResource(R.string.generic_close), accent, onDismiss)
        }
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.25f), Color.Transparent))))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (menu) {
                AboutMenu.CREDITS -> TileRows(credits, rememberLazyListState()) { entry, tile -> CreditTile(tile, entry) { openLink(entry.url) } }
                AboutMenu.LIBRARIES -> TileRows(libraryData, libraries) { info, tile -> LibraryTile(info, accent, tile, { openLicense(info.license.raw) }, { openLink(info.webUrl) }) }
            }
        }
    }
}

/** Cartões em colunas (quantas couberem), todos da mesma altura em cada linha. */
@Composable
private fun <T> TileRows(items: List<T>, state: LazyListState, tile: @Composable (T, Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = (maxWidth / 290.dp).toInt().coerceIn(1, 3)
        val rows = remember(items, columns) { items.chunked(columns) }
        LazyColumn(
            modifier = Modifier.fillMaxSize().fadeEdge(state).lazyScrollWithBar(state),
            state = state,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 10.dp)
        ) {
            items(rows) { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Uma biblioteca: nome, de quem é, a licença (tocar abre o texto inteiro) e o link do projeto. */
@Composable
private fun LibraryTile(info: LibraryInfo, accent: Color, modifier: Modifier, openLicense: () -> Unit, openLink: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, accent.copy(alpha = 0.30f), shape)
            .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = info.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black, color = Color.White)
            info.copyrightInfo?.let { Text(text = it, style = MaterialTheme.typography.labelSmall, color = CryoGlassColors.Frost.copy(alpha = 0.82f)) }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
                    .clickable(role = Role.Button, onClick = openLicense)
                    .heightIn(min = 28.dp)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(painterResource(R.drawable.ic_copyright_outlined), null, Modifier.size(14.dp), tint = accent)
                Text(modifier = Modifier.weight(1f, fill = false), text = info.license.name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent)
            }
        }
        RoundAction(R.drawable.ic_link, stringResource(R.string.generic_open_link), accent, openLink)
    }
}

@Composable
private fun RoundAction(@DrawableRes icon: Int, label: String, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(38.dp).clip(CircleShape).background(accent.copy(alpha = 0.14f)).border(1.dp, accent.copy(alpha = 0.5f), CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(painterResource(icon), label, Modifier.size(18.dp), tint = accent) }
}
