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

import org.junit.Assert.assertEquals
import org.junit.Test

class CryoWheelTest {
    /** do último para o primeiro a roda anda um item só, e não volta o caminho todo */
    @Test fun goesAroundTheShortWay() {
        assertEquals(10f, wheelNearest(9f, 0, 10)); assertEquals(-1f, wheelNearest(0f, 9, 10)); assertEquals(23f, wheelNearest(21.4f, 3, 10)); assertEquals(0f, wheelNearest(0f, 0, 1))
        for (from in -25..25) for (to in 0..8) { val at = wheelNearest(from.toFloat(), to, 9); assertEquals(to, wheelIndex(at, 9)); assertEquals(true, kotlin.math.abs(at - from) <= 4.5f) }
    }

    @Test fun offsetsStayAroundTheLens() { for (d in -40..40) assertEquals(true, wheelOffset(d / 2f, 10) in -5f..5f) }
}
