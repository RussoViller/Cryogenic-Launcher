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

package com.russoviller.cryogenic.assistant

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.russoviller.cryogenic.ui.screens.content.settings.CursorPacks

/**
 * O menu dos packs de setas que ela abre na sala. Com [target], é ela quem procura e toca, nos mesmos segundos do gesto dela
 * (moods.py: menu_pick e menu_scroll); sem ele, quem escolhe é a pessoa.
 */
class PackMenu(val packs: List<CursorPacks.Pack>, val target: CursorPacks.Pack? = null, val scroll: Boolean = false) {
    /** o pack que acabou de ser tocado */
    var picked by mutableStateOf<String?>(null)
    val scene: String get() = if (scroll) "menu_scroll" else "menu_pick"
    val tapAt: Float get() = if (scroll) TAP_SCROLL else TAP_PICK
    private var since = 0L
    fun start() { since = SystemClock.uptimeMillis() }
    /** segundos desde que ela começou */
    fun time(): Float = (SystemClock.uptimeMillis() - since) / 1000f

    companion object {
        /** quantos cartões cabem sem rolar: só com mais do que isso ela precisa procurar */
        const val VISIBLE = 6
        const val TAP_PICK = 1.70f
        const val TAP_SCROLL = 3.70f
        /** quando a mão dela passa os cartões */
        val SWIPES = floatArrayOf(0.98f, 1.72f, 2.46f)

        /** O menu em que ela acha [pack]. Com muitos, ele fica além do que já aparece: ela passa os cartões até chegar nele. */
        fun find(all: List<CursorPacks.Pack>, pack: CursorPacks.Pack): PackMenu {
            val many = all.size > VISIBLE; val at = all.indexOfFirst { it.id == pack.id }
            if (!many || at >= VISIBLE) return PackMenu(all, pack, many)
            return PackMenu(all.toMutableList().apply { add(minOf(VISIBLE + 2, size - 1), removeAt(at)) }, pack, true)
        }
    }
}
