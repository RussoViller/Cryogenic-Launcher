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
    /** tem começo e fim: por mais embalo que o dedo dê, para no primeiro ou no último */
    @Test fun stopsAtBothEnds() {
        assertEquals(0, wheelIndex(-8f, 10)); assertEquals(9, wheelIndex(25f, 10)); assertEquals(4, wheelIndex(4.3f, 10)); assertEquals(0, wheelIndex(3f, 1))
    }

    /** a lente vai do alto do painel até embaixo, e a lista sempre anda para o mesmo lado que o dedo */
    @Test fun lensGoesFromTopToBottom() {
        for (n in 1..12) {
            val first = 0f - wheelTop(0f, n); val last = n - 1f - wheelTop(n - 1f, n)
            assertEquals(-first, last, 1e-4f); assertEquals(true, wheelRate(n) >= 0.34f); assertEquals(true, n < 9 || last > 1.9f)
        }
    }

    /** no meio anda junto com o dedo; puxando para fora cede cada vez menos, e de volta anda na hora */
    @Test fun givesALittleAtTheEnds() {
        assertEquals(4.5f, wheelDrag(4f, 0.5f, 10), 1e-5f)
        var at = 0f; var last = 1f
        repeat(60) { val to = wheelDrag(at, -0.1f, 10); val moved = at - to; assertEquals(true, moved in 0f..last); last = if (it == 0) 1f else moved + 1e-4f; at = to }
        assertEquals(true, at in -0.6f..-0.3f); assertEquals(at + 0.2f, wheelDrag(at, 0.2f, 10), 1e-5f)
        at = 9f; repeat(60) { at = wheelDrag(at, 0.1f, 10) }; assertEquals(true, at in 9.3f..9.6f)
    }
}
