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

import android.os.StatFs
import androidx.annotation.DrawableRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.filemanager.config.FmFavorites
import com.russoviller.cryogenic.filemanager.logic.GamePlaces
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoGlassGem
import com.russoviller.cryogenic.ui.components.cryoGlassTile
import com.russoviller.cryogenic.ui.components.cryoLiquidPress
import com.russoviller.cryogenic.ui.components.cryoSmokedGlass
import com.russoviller.cryogenic.utils.file.formatFileSize
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Um atalho: para onde ele leva e como ele aparece. */
class FmShortcut(@field:DrawableRes val icon: Int, val label: String, val dir: File)
/** Os atalhos da página, separados por grupo, com o nome de cada um. */
class FmShortcuts(val groups: List<Pair<String, List<FmShortcut>>>)

private val GamePlaces.Place.look: Pair<Int, Int> get() = when (this) {
    GamePlaces.Place.MODS -> R.drawable.ic_extension_outlined to R.string.cryo_page_mods_title
    GamePlaces.Place.TEXTURES -> R.drawable.ic_format_paint_outlined to R.string.download_category_resource_pack
    GamePlaces.Place.SHADERS -> R.drawable.ic_lightbulb to R.string.download_category_shaders
    GamePlaces.Place.WORLDS -> R.drawable.ic_public to R.string.download_category_saves
    GamePlaces.Place.SCREENSHOTS -> R.drawable.ic_photo_library_outlined to R.string.screenshots_manage
    GamePlaces.Place.CONFIG -> R.drawable.ic_settings_filled to R.string.cryo_nav_settings
    GamePlaces.Place.LOGS -> R.drawable.ic_terminal_outlined to R.string.cryo_cmods_logs
}

/** Junta os atalhos de [current] sem travar a tela: as pastas são conferidas no disco. */
@Composable
fun rememberFmShortcuts(root: File?, current: File?, chosenGame: File?): FmShortcuts {
    val names = GamePlaces.Place.entries.associateWith { stringResource(it.look.second) }
    val places = stringResource(R.string.cryo_fm_locations); val rootName = stringResource(R.string.cryo_fm_root); val versions = stringResource(R.string.cryo_nav_versions)
    val favorites = FmFavorites.paths; val favoritesTitle = stringResource(R.string.cryo_fm_favorites, favorites.size, FmFavorites.MAX)
    val state by produceState(FmShortcuts(emptyList()), root, current, chosenGame, favorites) {
        val at = root ?: return@produceState
        value = withContext(Dispatchers.IO) {
            FmShortcuts(buildList {
                GamePlaces.gameDir(at, current, chosenGame)?.let { game ->
                    GamePlaces.places(game).map { (place, dir) -> FmShortcut(place.look.first, names.getValue(place), dir) }.takeIf { it.isNotEmpty() }?.let { add(GamePlaces.title(game) to it) }
                }
                favorites.map(::File).filter { it.isDirectory }.takeIf { it.isNotEmpty() }?.let { list -> add(favoritesTitle to list.map { FmShortcut(R.drawable.ic_star_filled, it.name, it) }) }
                add(places to listOfNotNull(FmShortcut(R.drawable.ic_home_filled, rootName, at), GamePlaces.versionsDir(at)?.let { FmShortcut(R.drawable.ic_videogame_asset_outlined, versions, it) }))
            })
        }
    }
    return state
}

/** O painel da esquerda: os atalhos como as placas da barra do Launcher, a lixeira e o espaço do celular. */
@Composable
fun FmPlacesPanel(shortcuts: FmShortcuts, current: File?, onOpen: (File) -> Unit, onTrash: () -> Unit, modifier: Modifier = Modifier) = Column(
    modifier = modifier.width(184.dp).fillMaxHeight().cryoSmokedGlass(24.dp, depth = 0.9f, glow = false).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
) {
    val scroll = rememberScrollState()
    Column(Modifier.weight(1f).fmFadeEnd(scroll).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        shortcuts.groups.forEachIndexed { i, (title, list) ->
            Text(title, Modifier.padding(start = 8.dp, end = 6.dp, top = if (i > 0) 9.dp else 3.dp, bottom = 3.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CryoGlassColors.Ice, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            list.forEach { s -> ShortcutPlate(s.icon, s.label, selected = s.dir == current, modifier = Modifier.fillMaxWidth()) { onOpen(s.dir) } }
        }
        ShortcutPlate(R.drawable.ic_delete_filled, stringResource(R.string.fm_trash), selected = false, modifier = Modifier.fillMaxWidth(), onClick = onTrash)
    }
    FmFreeSpace(shortcuts.groups.lastOrNull()?.second?.firstOrNull()?.dir)
}

/** Os mesmos atalhos numa linha só, para a tela em pé. */
@Composable
fun FmPlacesRow(shortcuts: FmShortcuts, current: File?, onOpen: (File) -> Unit, modifier: Modifier = Modifier) =
    LazyRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(shortcuts.groups.flatMap { it.second }) { s -> ShortcutPlate(s.icon, s.label, s.dir == current, Modifier.widthIn(max = 200.dp), chip = true) { onOpen(s.dir) } } }

@Composable
private fun ShortcutPlate(@DrawableRes icon: Int, label: String, selected: Boolean, modifier: Modifier = Modifier, chip: Boolean = false, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Row(
        modifier = modifier.height(38.dp).cryoLiquidPress(press).then(if (selected) Modifier.cryoGlassGem(13.dp) else if (chip) Modifier.cryoGlassTile(13.dp) else Modifier.clip(RoundedCornerShape(13.dp)))
            .clickable(press, LocalIndication.current, onClick = onClick).padding(start = 10.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = if (selected) CryoGlassColors.Deep else CryoGlassColors.Ice)
        Text(
            label, if (chip) Modifier.weight(1f, fill = false) else Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
            style = if (selected) MaterialTheme.typography.labelLarge.copy(shadow = null) else MaterialTheme.typography.labelLarge, color = if (selected) CryoGlassColors.Deep else Color.White
        )
    }
}

/** Quanto espaço sobra no celular. */
@Composable
private fun FmFreeSpace(dir: File?) {
    val space by produceState<Pair<Long, Long>?>(null, dir) { value = dir?.let { d -> withContext(Dispatchers.IO) { runCatching { StatFs(d.path).let { it.totalBytes to it.availableBytes } }.getOrNull() } } }
    val (total, free) = space ?: return
    val used = if (total > 0) 1f - free.toFloat() / total else 0f
    Column(Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val warm = if (used > 0.9f) Color(0xFFFF7A90) else CryoGlassColors.Ice
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))) {
            Box(Modifier.fillMaxWidth(used.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(CryoGlassColors.Aurora, warm))))
        }
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.cryo_fm_storage_free, formatFileSize(free)), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${(used * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, color = CryoGlassColors.Ice)
        }
    }
}

/** O fim da lista some aos poucos enquanto ainda há o que rolar, em vez de cortar um item ao meio. */
private fun Modifier.fmFadeEnd(scroll: ScrollState) = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent(); val h = 30.dp.toPx()
    if (scroll.canScrollForward) drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - h, size.height), Offset(0f, size.height - h), Size(size.width, h), blendMode = BlendMode.DstIn)
}
