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
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.ui.AndroidStringText
import com.russoviller.cryogenic.ui.androidText
import com.russoviller.cryogenic.ui.components.Interface2Button
import com.russoviller.cryogenic.ui.screens.BackStackNavKey
import com.russoviller.cryogenic.ui.screens.TitledNavKey
import androidx.compose.animation.Crossfade
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoGlass
import com.russoviller.cryogenic.ui.components.cryoGlassShape
import com.russoviller.cryogenic.ui.components.cryoGlow
import com.russoviller.cryogenic.ui.components.cryoGradient
import com.russoviller.cryogenic.ui.screens.content.extras.QuickThemesButton

/**
 * A barra de cima do celular: à esquerda, voltar e o nome da tela em que você está; à direita, o Liquid Glass e os Arquivos. No
 * Modo Descanso sobram os temas rápidos e a saída dele.
 */
@Composable
internal fun PhoneTopBar(
    screen: TitledNavKey?,
    atHome: Boolean,
    idle: Boolean,
    onScreenBack: () -> Unit,
    onFiles: () -> Unit,
    onToggleIdle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().height(50.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (idle) {
            QuickThemesButton()
            Spacer(Modifier.weight(1f))
            IdleToggleButton(idle = true, onClick = onToggleIdle)
            return@Row
        }
        BackPill(screen, atHome, onScreenBack)
        Spacer(Modifier.weight(1f))
        Interface2Button()
        TopBarPill(R.drawable.ic_folder_filled, stringResource(R.string.cryo_nav_files), onFiles)
    }
}

/** Voltar e onde você está ("Download › Mods"). Na tela inicial não há para onde voltar: fica o floco de neve. */
@Composable
private fun BackPill(screen: TitledNavKey?, atHome: Boolean, onScreenBack: () -> Unit) {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val parent = screen?.title
    val child = (screen as? BackStackNavKey<*>)?.currentKey?.title
    Row(
        modifier = Modifier
            .height(38.dp)
            .cryoGlass(shape = cryoGlassShape(19.dp), glow = false, cornerRadius = 19.dp)
            .clickable(enabled = !atHome, onClickLabel = stringResource(R.string.generic_back)) { back?.onBackPressed() ?: onScreenBack() }
            .padding(start = 4.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PillIcon(if (atHome) R.drawable.ic_cryo_snowflake else R.drawable.ic_arrow_back, stringResource(R.string.generic_back))
        Crossfade(targetState = parent to child, label = "barTitle") { (where, inside) ->
            val style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, color = Color.White)
            AndroidStringText(
                text = when {
                    where == null -> androidText(R.string.cryo_nav_home)
                    inside != null -> androidText(where, androidText("  ›  "), inside)
                    else -> where
                },
                style = style,
                softWrap = false,
                maxLines = 1
            )
        }
    }
}

/** Um botão da barra de cima com o ícone e o nome. */
@Composable
private fun TopBarPill(icon: Int, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(38.dp)
            .cryoGlass(shape = cryoGlassShape(19.dp), glow = false, cornerRadius = 19.dp)
            .clickable(onClick = onClick)
            .padding(start = 4.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PillIcon(icon, null)
        Text(text = label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
    }
}

/** O ícone redondo na cor do tema, na ponta das pílulas. */
@Composable
private fun PillIcon(icon: Int, label: String?) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .cryoBackground(cryoGradient()),
        contentAlignment = Alignment.Center
    ) { Icon(painterResource(icon), label, Modifier.size(18.dp), tint = CryoGlassColors.Deep) }
}

/**
 * Botão do olho: liga/desliga o modo inativo. No modo inativo vira uma pílula com o aviso de como sair.
 */
@Composable
private fun IdleToggleButton(idle: Boolean, onClick: () -> Unit) {
    val label = stringResource(if (idle) R.string.cryo_idle_exit else R.string.cryo_idle_enter)
    Row(
        modifier = Modifier
            .height(38.dp)
            .then(if (idle) Modifier.cryoGlow(19.dp, selected = true, strength = 0.8f) else Modifier)
            .cryoGlass(shape = cryoGlassShape(19.dp), glow = false, cornerRadius = 19.dp)
            .clickable(onClickLabel = label, onClick = onClick)
            .animateContentSize()
            .padding(start = 4.dp, end = if (idle) 14.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .cryoBackground(cryoGradient()),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                modifier = Modifier.size(18.dp),
                painter = painterResource(if (idle) R.drawable.ic_visibility_off_outlined else R.drawable.ic_visibility_outlined),
                contentDescription = label,
                tint = CryoGlassColors.Deep
            )
        }
        if (idle) {
            Text(
                text = stringResource(R.string.cryo_idle_badge),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}
