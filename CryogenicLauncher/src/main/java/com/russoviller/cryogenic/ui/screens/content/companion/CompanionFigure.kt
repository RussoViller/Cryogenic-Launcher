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

package com.russoviller.cryogenic.ui.screens.content.companion

/**
 * O que muda de uma roupa para a outra na física dela: o corpo por baixo do pano (no formato do [CompanionBody]) e a saia com as coxas no
 * alto, cruzada e sentada ([sitting]; null = com esta roupa ela não se senta).
 */
internal class CompanionFigure(val body: FloatArray, val sitting: Pair<RaisedSkirt, RaisedSkirt>? = null) {
    companion object {
        val MAIN by lazy(LazyThreadSafetyMode.PUBLICATION) { CompanionFigure(CompanionBody.points, RaisedSkirt.CROSSED to RaisedSkirt.SEATED) }
        /** O de uma skin que vem no pacote dela: os mesmos números do [CompanionBody], em texto. */
        fun read(text: String) = CompanionFigure(CompanionBody.read(text))
    }
}
