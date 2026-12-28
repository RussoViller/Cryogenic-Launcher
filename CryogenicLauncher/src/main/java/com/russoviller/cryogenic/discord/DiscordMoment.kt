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
package com.russoviller.cryogenic.discord

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf

/** O que a pessoa está fazendo numa janela aberta por cima da tela (trocando a skin, a capa...), para o status do Discord. Vale a última que abriu. */
object DiscordMoment {
    private class Open(val doing: Int)
    private val open = mutableStateListOf<Open>()

    /** null = nenhuma: quem diz é a tela. */
    val now: Int? get() = open.lastOrNull()?.doing

    /** Chamado dentro da janela: vale enquanto ela estiver aberta. */
    @Composable
    fun Show(@StringRes doing: Int) = DisposableEffect(doing) {
        val me = Open(doing)
        open += me
        onDispose { open -= me }
    }
}
