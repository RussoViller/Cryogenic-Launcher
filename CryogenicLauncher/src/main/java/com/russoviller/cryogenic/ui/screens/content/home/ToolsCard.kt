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

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.cmod.CmodManager
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoGlassTile
import com.russoviller.cryogenic.ui.components.cryoLiquid

/** Um botão do painel: [icon] é um desenho do Launcher, tingido na cor do tema; [picture] é a imagem de um CryoMod, como ela é. */
private class Tool(val icon: Int, val label: String, val picture: Bitmap? = null, val open: () -> Unit)

private const val COLUMNS = 4
private const val ROWS = 2
private val GAP = 8.dp

/**
 * As páginas do Launcher, sempre à mão na tela inicial (o celular não tem barra lateral). Os oito botões fixos cabem inteiros, em duas
 * linhas; os que os CryoMods acrescentam vêm embaixo, rolando.
 */
@Composable
internal fun ToolsCard(actions: CryoHomeActions, modifier: Modifier = Modifier) {
    val fixed = listOf(
        Tool(R.drawable.ic_videogame_asset_outlined, stringResource(R.string.cryo_nav_versions), open = actions.openVersions),
        Tool(R.drawable.ic_download_2_filled, stringResource(R.string.cryo_nav_download), open = actions.downloadGame),
        Tool(R.drawable.ic_cryo_stream, stringResource(R.string.cryo_nav_live), open = actions.openTikTokLive),
        Tool(R.drawable.ic_cryo_chunks, stringResource(R.string.cryo_nav_chunks), open = actions.openChunkEraser),
        Tool(R.drawable.ic_cryo_schematic, stringResource(R.string.cryo_nav_chunkbase), open = actions.openChunkBase),
        Tool(R.drawable.ic_extension_outlined, stringResource(R.string.cryo_cmods_title), open = actions.openCryoMods),
        Tool(R.drawable.ic_public, stringResource(R.string.cryo_nav_webpage), open = actions.openWebPage),
        Tool(R.drawable.ic_favorite_filled, stringResource(R.string.cryo_nav_donate), open = actions.openDonation)
    )
    val added = CmodManager.sidebarButtons().map { entry ->
        Tool(R.drawable.ic_extension_outlined, entry.button.title, entry.button.icon ?: entry.modIcon) {
            CmodManager.openRequest.value = entry.modId; actions.openCryoMods()
        }
    }
    GlassCard(modifier = modifier, padding = 12.dp) {
        CardHeader(iconRes = R.drawable.ic_dashboard_filled, title = stringResource(R.string.cryo_xmode_tools))
        Spacer(Modifier.height(GAP))
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val tall = (maxHeight - GAP * (ROWS - 1)) / ROWS
            LazyVerticalGrid(
                columns = GridCells.Fixed(COLUMNS),
                modifier = Modifier.fillMaxSize().nestedScroll(ContainScrollConnection),
                horizontalArrangement = Arrangement.spacedBy(GAP),
                verticalArrangement = Arrangement.spacedBy(GAP),
                userScrollEnabled = added.isNotEmpty()
            ) { items(fixed + added) { ToolTile(it, Modifier.height(tall)) } }
        }
    }
}

@Composable
private fun ToolTile(tool: Tool, modifier: Modifier) {
    val shape = RoundedCornerShape(16.dp); val ice = CryoGlassColors.Ice
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (cryoLiquid) Modifier.cryoGlassTile(16.dp)
                else Modifier.clip(shape).background(Brush.verticalGradient(listOf(ice.copy(alpha = 0.16f), CryoGlassColors.Deep.copy(alpha = 0.34f)))).border(1.dp, ice.copy(alpha = 0.38f), shape)
            )
            .clickable(onClick = tool.open)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            val picture = tool.picture
            if (picture == null) Icon(painterResource(tool.icon), null, Modifier.size(22.dp), tint = lerp(ice, Color.White, 0.25f))
            else Image(remember(picture) { picture.asImageBitmap() }, null, Modifier.fillMaxSize().clip(RoundedCornerShape(7.dp)), contentScale = ContentScale.Crop)
        }
        Text(
            text = tool.label,
            //nome comprido (o dos CryoMods é de quem fez o mod) desliza em vez de cortar
            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 12.sp),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1
        )
    }
}
