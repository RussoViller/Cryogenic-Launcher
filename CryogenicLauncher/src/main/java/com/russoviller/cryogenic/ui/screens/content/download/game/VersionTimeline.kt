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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.selection.toggleable
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.game.versioninfo.MinecraftVersion
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.SimpleTextInputField
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoDock
import com.russoviller.cryogenic.ui.components.cryoGradient
import kotlinx.coroutines.launch

/** Um ponto da linha do tempo: um tipo de versão. */
private class Era(
    @param:DrawableRes val image: Int,
    @param:StringRes val name: Int,
    val on: (VersionFilter) -> Boolean,
    val flip: (VersionFilter) -> VersionFilter,
    val has: (MinecraftVersion) -> Boolean
)

/** Do que ainda vai sair até o que veio primeiro; a brincadeira do 1º de abril fecha a linha. */
private val ERAS = listOf(
    Era(R.drawable.img_command_block, R.string.download_game_type_snapshot, { it.snapshot }, { it.copy(snapshot = !it.snapshot) }) { it.type == MinecraftVersion.Type.Snapshot },
    Era(R.drawable.img_minecraft, R.string.download_game_type_release, { it.release }, { it.copy(release = !it.release) }) { it.type == MinecraftVersion.Type.Release },
    Era(R.drawable.img_old_grass_block, R.string.download_game_type_old, { it.old }, { it.copy(old = !it.old) }) { it.type == MinecraftVersion.Type.OldBeta || it.type == MinecraftVersion.Type.OldAlpha },
    Era(R.drawable.img_diamond_block, R.string.download_game_type_april_fools, { it.aprilFools }, { it.copy(aprilFools = !it.aprilFools) }) { it.type == MinecraftVersion.Type.AprilFools }
)

/**
 * Tipos de versão do Minecraft numa linha do tempo de pé, ao lado da lista: cada bloco aceso é um tipo que aparece nela (dá para
 * acender mais de um), com quantas versões tem. Em cima, a busca; embaixo, atualizar. [versions] = todas, sem filtro.
 */
@Composable
internal fun VersionTimeline(
    filter: VersionFilter,
    versions: List<MinecraftVersion>,
    onFilter: (VersionFilter) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 168.dp
) {
    val counts = remember(versions) { ERAS.map { e -> versions.count(e.has) } }
    Column(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .cryoDock(26.dp)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SimpleTextInputField(
            modifier = Modifier.fillMaxWidth(),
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
        BoxWithConstraints(Modifier.weight(1f)) {
            //os quatro dividem a altura toda: a linha entre eles não tem buraco
            val each = (maxHeight / ERAS.size).coerceAtLeast(54.dp)
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ERAS.forEachIndexed { i, era ->
                    EraRow(
                        modifier = Modifier.height(each),
                        era = era,
                        count = counts[i],
                        on = era.on(filter),
                        before = ERAS.getOrNull(i - 1)?.on?.invoke(filter),
                        after = ERAS.getOrNull(i + 1)?.on?.invoke(filter),
                        onClick = { onFilter(era.flip(filter)) }
                    )
                }
            }
        }
        RefreshRow(onRefresh)
    }
}

@Composable
private fun EraRow(modifier: Modifier, era: Era, count: Int, on: Boolean, before: Boolean?, after: Boolean?, onClick: () -> Unit) {
    val lit by animateFloatAsState(if (on) 1f else 0f, tween(280), label = "era")
    val up by animateFloatAsState(if (on && before == true) 1f else 0f, tween(280), label = "up")
    val down by animateFloatAsState(if (on && after == true) 1f else 0f, tween(280), label = "down")
    val ice = CryoGlassColors.Ice
    val aurora = CryoGlassColors.Aurora
    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                //a linha passa por trás dos blocos e acende entre dois tipos ligados
                val x = NODE.toPx() / 2f; val mid = size.height / 2f; val w = 3.dp.toPx()
                fun part(from: Float, to: Float, k: Float) {
                    drawLine(Color.White.copy(alpha = 0.16f), Offset(x, from), Offset(x, to), w, StrokeCap.Round)
                    if (k > 0f) drawLine(Brush.verticalGradient(listOf(ice, aurora), from, to), Offset(x, from), Offset(x, to), w, StrokeCap.Round, alpha = k)
                }
                if (before != null) part(0f, mid, up)
                if (after != null) part(mid, size.height, down)
                if (lit > 0f) drawCircle(Brush.radialGradient(listOf(ice.copy(alpha = 0.55f * lit), Color.Transparent), Offset(x, mid), NODE.toPx() * 0.85f), NODE.toPx() * 0.85f, Offset(x, mid))
            }
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .toggleable(value = on, role = Role.Checkbox) { onClick() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(NODE)
                .clip(CircleShape)
                .drawBehind {
                    drawCircle(CryoGlassColors.Deep)
                    drawCircle(Brush.linearGradient(listOf(ice, aurora)), alpha = lit)
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { val s = 0.86f + 0.14f * lit; scaleX = s; scaleY = s; alpha = 0.55f + 0.45f * lit },
                painter = painterResource(era.image),
                contentDescription = null,
                colorFilter = remember(lit) { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(lit) }) }
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(era.name),
                style = MaterialTheme.typography.labelLarge.copy(lineHeight = 16.sp),
                fontWeight = if (on) FontWeight.Black else FontWeight.SemiBold,
                color = lerp(CryoGlassColors.Frost.copy(alpha = 0.75f), Color.White, lit),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (count > 0) Text(
                text = stringResource(R.string.cryo_dl_versions_count, count),
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.sp),
                color = lerp(CryoGlassColors.Frost.copy(alpha = 0.55f), ice, lit),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RefreshRow(onRefresh: () -> Unit) {
    val turn = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .clip(CircleShape)
            .cryoBackground(cryoGradient())
            .clickable(role = Role.Button) {
                scope.launch { turn.snapTo(0f); turn.animateTo(360f, tween(650, easing = FastOutSlowInEasing)) }
                onRefresh()
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Icon(
            modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = turn.value },
            painter = painterResource(R.drawable.ic_refresh),
            contentDescription = null,
            tint = CryoGlassColors.Deep
        )
        Text(
            text = stringResource(R.string.generic_refresh),
            style = MaterialTheme.typography.labelLarge.copy(shadow = null),
            fontWeight = FontWeight.Black,
            color = CryoGlassColors.Deep,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val NODE = 36.dp
