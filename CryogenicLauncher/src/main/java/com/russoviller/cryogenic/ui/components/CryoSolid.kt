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

package com.russoviller.cryogenic.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/*
 * Menus de fundo fechado e escuro, sem depender da opacidade escolhida para a interface nem do vidro líquido:
 * o texto claro aparece com qualquer wallpaper atrás, até os bem claros.
 */
private fun dark(color: Color): Color = if (color.luminance() > 0.05f) lerp(color, Color.Black, 0.65f) else color

/** O fundo: o tom escuro do tema com um pouco de [accent] em cima. */
internal fun cryoSolid(accent: Color, tint: Float = 0.12f): Brush =
    Brush.verticalGradient(listOf(lerp(dark(CryoGlassColors.Navy), accent, tint), dark(CryoGlassColors.Deep)))

/** A borda desses menus. */
internal fun cryoSolidRim(accent: Color): Brush =
    Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.28f), CryoGlassColors.Aurora.copy(alpha = 0.65f)))

/** Botão redondo desses menus (fechar, abrir link). */
@Composable
internal fun CryoRoundAction(@DrawableRes icon: Int, label: String, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.5f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(painterResource(icon), label, Modifier.size(18.dp), tint = accent) }
}
