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

package com.russoviller.cryogenic.ui.screens.content.download.game

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.game.versioninfo.MinecraftVersion
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.SimpleTextInputField
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoDock
import com.russoviller.cryogenic.ui.components.cryoGradient
import kotlinx.coroutines.launch

/** Um tipo de versão da barra. */
private class Era(
    @param:DrawableRes val image: Int,
    @param:StringRes val name: Int,
    val on: (VersionFilter) -> Boolean,
    val flip: (VersionFilter) -> VersionFilter,
    val has: (MinecraftVersion) -> Boolean
)

private val ERAS = listOf(
    Era(R.drawable.img_minecraft, R.string.download_game_type_release, { it.release }, { it.copy(release = !it.release) }) { it.type == MinecraftVersion.Type.Release },
    Era(R.drawable.img_command_block, R.string.download_game_type_snapshot, { it.snapshot }, { it.copy(snapshot = !it.snapshot) }) { it.type == MinecraftVersion.Type.Snapshot },
    Era(R.drawable.img_old_grass_block, R.string.download_game_type_old, { it.old }, { it.copy(old = !it.old) }) { it.type == MinecraftVersion.Type.OldBeta || it.type == MinecraftVersion.Type.OldAlpha },
    Era(R.drawable.img_diamond_block, R.string.download_game_type_april_fools, { it.aprilFools }, { it.copy(aprilFools = !it.aprilFools) }) { it.type == MinecraftVersion.Type.AprilFools }
)

/**
 * A barra de cima da lista de versões: a busca, os tipos de versão (cada um aceso é um tipo que aparece na lista, e dá para acender mais
 * de um; com quantas versões tem) e atualizar. [versions] = todas, sem filtro.
 */
@Composable
internal fun VersionBar(
    filter: VersionFilter,
    versions: List<MinecraftVersion>,
    onFilter: (VersionFilter) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val counts = remember(versions) { ERAS.map { e -> versions.count(e.has) } }
    BoxWithConstraints(modifier.fillMaxWidth().cryoDock(22.dp).padding(EDGE)) {
        val search = (maxWidth * 0.26f).coerceIn(112.dp, 240.dp)
        //numa tela larga sobra lugar para o nome do lado do bloco; no celular ele fica embaixo
        val wide = (maxWidth - search - HEIGHT - GAP * (ERAS.size + 1)) / ERAS.size >= 128.dp
        Row(Modifier.height(HEIGHT), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GAP)) {
            SimpleTextInputField(
                modifier = Modifier.width(search),
                value = filter.id,
                onValueChange = { onFilter(filter.copy(id = it)) },
                singleLine = true,
                hint = {
                    Text(
                        text = stringResource(R.string.generic_search),
                        style = TextStyle(color = CryoGlassColors.Frost.copy(alpha = 0.7f), fontSize = 12.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
            ERAS.forEachIndexed { i, era ->
                EraChip(Modifier.weight(1f).fillMaxHeight(), era, counts[i], era.on(filter), wide) { onFilter(era.flip(filter)) }
            }
            RefreshButton(onRefresh)
        }
    }
}

@Composable
private fun EraChip(modifier: Modifier, era: Era, count: Int, on: Boolean, wide: Boolean, onClick: () -> Unit) {
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(240), label = "era")
    val ice = CryoGlassColors.Ice
    val aurora = CryoGlassColors.Aurora
    val image: @Composable () -> Unit = {
        Image(
            modifier = Modifier.size(20.dp).graphicsLayer { alpha = 0.55f + 0.45f * lit },
            painter = painterResource(era.image),
            contentDescription = null,
            colorFilter = remember(lit) { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(lit) }) }
        )
    }
    val name: @Composable () -> Unit = {
        Text(
            text = stringResource(era.name),
            style = MaterialTheme.typography.labelMedium.copy(shadow = null),
            //nome comprido diminui antes de cortar
            autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
            fontWeight = FontWeight.Black,
            color = lerp(CryoGlassColors.Frost.copy(alpha = 0.75f), Color.White, lit),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
    val amount: @Composable () -> Unit = {
        if (count > 0) Text(
            text = if (wide) stringResource(R.string.cryo_dl_versions_count, count) else count.toString(),
            style = MaterialTheme.typography.labelSmall.copy(shadow = null, lineHeight = 13.sp),
            fontWeight = FontWeight.Bold,
            color = lerp(CryoGlassColors.Frost.copy(alpha = 0.6f), ice, lit),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
    Box(
        modifier = modifier
            .clip(CHIP)
            .drawBehind {
                val r = CornerRadius(CHIP_RADIUS.toPx()); val line = 1.5.dp.toPx()
                drawRoundRect(Color.White.copy(alpha = 0.06f * (1f - lit)), cornerRadius = r)
                if (lit > 0f) {
                    drawRoundRect(Brush.linearGradient(listOf(ice.copy(alpha = 0.34f * lit), aurora.copy(alpha = 0.22f * lit))), cornerRadius = r)
                    drawRoundRect(Brush.linearGradient(listOf(ice, aurora)), Offset(line / 2f, line / 2f), Size(size.width - line, size.height - line), r, lit, Stroke(line))
                }
            }
            .toggleable(value = on, role = Role.Checkbox) { onClick() }
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        if (wide) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            image()
            Column { name(); amount() }
        } else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { image(); amount() }
            name()
        }
    }
}

@Composable
private fun RefreshButton(onRefresh: () -> Unit) {
    val turn = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val label = stringResource(R.string.generic_refresh)
    Box(
        modifier = Modifier
            .size(HEIGHT)
            .clip(CircleShape)
            .cryoBackground(cryoGradient())
            .semantics { contentDescription = label }
            .clickable(role = Role.Button) {
                scope.launch { turn.snapTo(0f); turn.animateTo(360f, tween(650, easing = FastOutSlowInEasing)) }
                onRefresh()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            modifier = Modifier.size(21.dp).graphicsLayer { rotationZ = turn.value },
            painter = painterResource(R.drawable.ic_refresh),
            contentDescription = null,
            tint = CryoGlassColors.Deep
        )
    }
}

private val EDGE = 7.dp
private val GAP = 6.dp
private val HEIGHT = 44.dp
private val CHIP_RADIUS = 15.dp
private val CHIP = RoundedCornerShape(CHIP_RADIUS)
