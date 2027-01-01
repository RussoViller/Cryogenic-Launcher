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

package com.russoviller.cryogenic.ui.screens.main

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.ui.AndroidStringText
import com.russoviller.cryogenic.ui.androidText
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.Interface2Button
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoGlass
import com.russoviller.cryogenic.ui.components.cryoGlassShape
import com.russoviller.cryogenic.ui.components.cryoGlow
import com.russoviller.cryogenic.ui.components.cryoGradient
import com.russoviller.cryogenic.ui.screens.BackStackNavKey
import com.russoviller.cryogenic.ui.screens.TitledNavKey
import com.russoviller.cryogenic.ui.screens.content.extras.QuickThemesButton
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/*
 * A barra de cima do Launcher de PC, para o modo desktop (DeX e parecidos): onde a pessoa está e o voltar à esquerda, os botões e o
 * relógio à direita. As medidas são as do PC: barra de 68 dp, pílulas de 46 dp.
 */

/** Os botões feitos para a barra do celular (38 dp), no tamanho dos da barra do PC (46 dp). */
private const val PHONE_BUTTON_SCALE = 46f / 38f

@Composable
internal fun DesktopTopBar(
    screen: TitledNavKey?,
    atHome: Boolean,
    idle: Boolean,
    onScreenBack: () -> Unit,
    onToggleIdle: () -> Unit,
    onFiles: () -> Unit,
    onMultiplayer: () -> Unit,
    inMultiplayer: Boolean,
    modifier: Modifier = Modifier,
    companion: @Composable () -> Unit
) {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    Row(
        modifier = modifier.fillMaxWidth().height(68.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (idle) PhoneSized { QuickThemesButton() }
        else Pill {
            Gem(
                icon = if (atHome) R.drawable.ic_cryo_snowflake else R.drawable.ic_arrow_back,
                label = stringResource(R.string.generic_back),
                onClick = if (atHome) null else ({ back?.onBackPressed() ?: onScreenBack() })
            )
            Crossfade(targetState = screen?.title to (screen as? BackStackNavKey<*>)?.currentKey?.title, label = "desktopTitle") { (parent, child) ->
                val style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, color = Color.White)
                when {
                    parent == null -> Text(stringResource(R.string.cryo_nav_home), style = style, maxLines = 1)
                    child == null -> AndroidStringText(text = parent, style = style, softWrap = false, maxLines = 1)
                    else -> AndroidStringText(text = androidText(parent, androidText("  ›  "), child), style = style, softWrap = false, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        if (!idle) {
            PhoneSized { Interface2Button() }
            PhoneSized { companion() }
            RoundPill(R.drawable.ic_cryo_multiplayer, stringResource(R.string.terracotta_terracotta), selected = inMultiplayer, onClick = onMultiplayer)
            RoundPill(R.drawable.ic_folder_filled, stringResource(R.string.cryo_nav_files), onClick = onFiles)
        }
        val eye = stringResource(if (idle) R.string.cryo_idle_exit else R.string.cryo_idle_enter)
        if (idle) Pill(Modifier.cryoGlow(23.dp, selected = true, strength = 0.8f).clip(CircleShape).clickable(onClickLabel = eye, onClick = onToggleIdle).animateContentSize()) {
            Gem(R.drawable.ic_visibility_off_outlined, eye)
            Text(stringResource(R.string.cryo_idle_badge), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
        } else {
            RoundPill(R.drawable.ic_visibility_outlined, eye, onClick = onToggleIdle)
            Clock()
        }
    }
}

@Composable
private fun PhoneSized(content: @Composable () -> Unit) {
    val base = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(base.density * PHONE_BUTTON_SCALE, base.fontScale), content = content)
}

@Composable
private fun Pill(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) = Row(
    modifier = modifier.height(46.dp).cryoGlass(shape = cryoGlassShape(23.dp), glow = false, cornerRadius = 23.dp).padding(start = 5.dp, end = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(9.dp),
    content = content
)

@Composable
private fun RoundPill(icon: Int, label: String, selected: Boolean = false, onClick: () -> Unit) = Box(
    modifier = Modifier
        .size(46.dp)
        .then(if (selected) Modifier.cryoGlow(23.dp, selected = true, strength = 0.8f) else Modifier)
        .cryoGlass(shape = cryoGlassShape(23.dp), glow = false, cornerRadius = 23.dp)
        .clickable(onClickLabel = label, onClick = onClick),
    contentAlignment = Alignment.Center
) { Gem(icon, label) }

@Composable
private fun Gem(icon: Int, label: String?, onClick: (() -> Unit)? = null) = Box(
    modifier = Modifier.size(36.dp).clip(CircleShape).cryoBackground(cryoGradient()).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    contentAlignment = Alignment.Center
) { Icon(painterResource(icon), label, Modifier.size(21.dp), tint = CryoGlassColors.Deep) }

/** Hora do aparelho, atualizada a cada segundo só enquanto a tela está aberta. Só este pedaço recompõe. */
@Composable
private fun Clock() {
    val format = remember { DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT) }
    var now by remember { mutableStateOf(LocalTime.now().format(format)) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = LocalTime.now(ZoneId.systemDefault()).format(format)
                delay(1000L - System.currentTimeMillis() % 1000L)
            }
        }
    }
    Pill {
        Gem(R.drawable.ic_schedule_outlined, null)
        Text(now, style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
    }
}
