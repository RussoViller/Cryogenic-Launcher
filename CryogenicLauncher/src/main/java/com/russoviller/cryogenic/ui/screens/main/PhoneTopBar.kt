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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.BuildConfig
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.ui.components.CryoBrandPill
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoGlass
import com.russoviller.cryogenic.ui.components.cryoGlassShape
import com.russoviller.cryogenic.ui.components.cryoGlow
import com.russoviller.cryogenic.ui.components.cryoGradient
import com.russoviller.cryogenic.ui.screens.content.extras.QuickThemesButton

/**
 * A barra de cima do celular. À esquerda, voltar e a marca; à direita, a casinha (só fora da tela inicial), as Configurações, a sala da
 * Hyoka e os Arquivos. No Modo Descanso sobram os temas rápidos e a saída dele.
 */
@Composable
internal fun PhoneTopBar(
    atHome: Boolean,
    inSettings: Boolean,
    idle: Boolean,
    onScreenBack: () -> Unit,
    onHome: () -> Unit,
    onSettings: () -> Unit,
    onFiles: () -> Unit,
    onToggleIdle: () -> Unit,
    companion: @Composable () -> Unit,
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
        val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        TopBarRoundButton(R.drawable.ic_arrow_back, stringResource(R.string.generic_back), onClick = { back?.onBackPressed() ?: onScreenBack() })
        CryoBrandPill(BuildConfig.VERSION_NAME)
        Spacer(Modifier.weight(1f))
        //os dois juntos: a casinha entra e sai sem deixar um espaço sobrando entre os botões
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedVisibility(visible = !atHome, enter = fadeIn() + expandHorizontally(clip = false), exit = fadeOut() + shrinkHorizontally(clip = false)) {
                TopBarRoundButton(R.drawable.ic_home_filled, stringResource(R.string.cryo_nav_home), Modifier.padding(end = 8.dp), iconSize = 20.dp, onClick = onHome)
            }
            TopBarRoundButton(R.drawable.ic_settings_filled, stringResource(R.string.cryo_nav_settings), selected = inSettings, iconSize = 20.dp, onClick = onSettings)
        }
        companion()
        TopBarRoundButton(R.drawable.ic_folder_filled, stringResource(R.string.cryo_nav_files), onClick = onFiles)
    }
}

/** Botão redondo da barra de cima: só o ícone, do tamanho dos vizinhos. [label] é o nome lido pela acessibilidade. */
@Composable
private fun TopBarRoundButton(
    icon: Int,
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    iconSize: Dp = 18.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(38.dp)
            .then(if (selected) Modifier.cryoGlow(19.dp, selected = true, strength = 0.8f) else Modifier)
            .cryoGlass(shape = cryoGlassShape(19.dp), glow = false, cornerRadius = 19.dp)
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .cryoBackground(cryoGradient()),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                modifier = Modifier.size(iconSize),
                painter = painterResource(icon),
                contentDescription = label,
                tint = CryoGlassColors.Deep
            )
        }
    }
}

/**
 * Botão redondo da aba da personagem (sofá), no mesmo estilo do botão do modo descanso.
 */
@Composable
internal fun CompanionTopButton(selected: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.cryo_companion_title)
    //botão do tamanho dos outros (sofá) com o "Beta" dourado por cima, na parte de cima do botão
    //(a sala da Hyoka ainda está em desenvolvimento)
    Box(contentAlignment = Alignment.TopCenter) {
        TopBarRoundButton(icon = R.drawable.ic_cryo_sofa, label = label, selected = selected, iconSize = 20.dp, onClick = onClick)
        Text(
            modifier = Modifier.offset(y = (-6).dp),
            text = "Beta",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Black,
                brush = Brush.linearGradient(
                    listOf(Color(0xFFFFE27A), Color(0xFFFFB300), Color(0xFFE09A00))
                ),
                shadow = Shadow(Color(0xE6000000), blurRadius = 5f)
            ),
            maxLines = 1
        )
    }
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
