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
package com.russoviller.cryogenic.ui.base

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.russoviller.cryogenic.ui.preview.ShadowMMKV
import com.russoviller.cryogenic.ui.screens.NormalNavKey
import com.russoviller.cryogenic.ui.screens.TitledNavKey
import com.russoviller.cryogenic.utils.animation.SwapClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** As páginas: montadas aos poucos numa troca de tela, e a inicial guardada enquanto outra está aberta. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w880dp-h372dp-land-xhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class PageStageTest {
    @get:Rule val rule = createComposeRule()
    private val home: TitledNavKey = NormalNavKey.LauncherMain
    private val other: TitledNavKey = NormalNavKey.VersionsManager
    private var current by mutableStateOf<TitledNavKey?>(home)
    private var made = 0; private var gone = 0; private var shown = true; private var visible = false; private var inner = false

    /** uma página com bastante coisa, que conta quantas vezes foi montada */
    @Composable
    private fun Page(name: String, isVisible: Boolean) {
        remember {
            object : RememberObserver {
                init { made++ }
                override fun onRemembered() {}
                override fun onForgotten() { gone++ }
                override fun onAbandoned() { gone++ }
            }
        }
        shown = LocalPageShown.current; visible = isVisible
        Column(Modifier.fillMaxSize()) { Text(name); repeat(60) { Line(it) } }
    }
    @Composable private fun Line(n: Int) { Box { Text("linha $n") } }

    private fun go(ms: Long) { repeat((ms / 16).toInt().coerceAtLeast(1)) { rule.mainClock.advanceTimeBy(16L); Thread.sleep(17); org.robolectric.shadows.ShadowLooper.idleMainLooper() } }
    private fun until(what: String, limit: Long = 8_000L, done: () -> Boolean) { val end = System.nanoTime() + limit * 1_000_000L; while (!done() && System.nanoTime() < end) go(16); assertTrue(what, done()) }

    @Test fun aPageWithNoSwapOpensRightAway() {
        rule.mainClock.autoAdvance = false
        rule.setContent { BaseScreen(screenKey = home, currentKey = current) { Page("início", it) } }
        until("apareceu") { visible }; rule.onNodeWithText("início").assertIsDisplayed(); assertEquals(1, made)
    }

    /** celular lento: a página só é criada depois do prazo da troca, e mesmo assim entra em pedaços */
    @Test fun aLatePageIsStillMountedInSlices() {
        rule.mainClock.autoAdvance = false; var open by mutableStateOf(false)
        rule.setContent { if (open) BaseScreen(screenKey = other, currentKey = other) { Page("versões", it) } }
        go(50); SwapClock.record("g", "h${System.nanoTime()}"); Thread.sleep(400); open = true
        rule.mainClock.advanceTimeBy(16L); assertEquals("montou de uma vez", 0, made)
        until("entrou") { visible }; assertEquals(1, made); rule.onNodeWithText("versões").assertIsDisplayed()
    }

    @Test fun enteringInASwapItWaitsForTheOtherToLeave() {
        rule.mainClock.autoAdvance = false; var open by mutableStateOf(false)
        rule.setContent { if (open) BaseScreen(screenKey = other, currentKey = other) { Page("versões", it) } }
        go(50); SwapClock.record("a", "b${System.nanoTime()}"); val from = System.nanoTime() / 1_000_000; val enter = SwapClock.enterAtMillis; assertTrue(enter > from)
        open = true; until("entrou") { visible }
        assertTrue("entrou antes da outra sair", System.nanoTime() / 1_000_000 >= enter); rule.onNodeWithText("versões").assertIsDisplayed(); rule.onNodeWithText("linha 3").assertIsDisplayed(); assertEquals(1, made); assertEquals(0, gone)
    }

    @Test fun leavingBeforeItIsReadyDropsIt() {
        rule.mainClock.autoAdvance = false; var open by mutableStateOf(true)
        SwapClock.record("c", "d${System.nanoTime()}")
        rule.setContent { if (open) BaseScreen(screenKey = other, currentKey = other) { Page("versões", it) } }
        rule.mainClock.advanceTimeBy(16L); open = false; go(400); assertFalse(visible); assertEquals(made, gone)
    }

    @Test fun theHomePageIsKept() {
        rule.mainClock.autoAdvance = false
        rule.setContent { BaseScreen(screenKey = home, currentKey = current, keep = true) { Page("início", it) } }
        until("apareceu") { visible && shown }
        repeat(3) {
            current = other; until("saiu") { !visible }; until("parou") { !shown }; rule.onNodeWithText("início").assertIsNotDisplayed()
            current = home; until("voltou") { visible && shown }; rule.onNodeWithText("início").assertIsDisplayed()
        }
        assertEquals("remontou", 1, made); assertEquals(0, gone)
    }

    /** uma página dentro de outra (as abas do Download e das Configurações) é montada depois da de fora */
    @Test fun aPageInsideAnother() {
        rule.mainClock.autoAdvance = false; var open by mutableStateOf(false)
        rule.setContent {
            if (open) BaseScreen(screenKey = other, currentKey = other) { out ->
                Column { Text("fora"); Box(Modifier.fillMaxSize()) { BaseScreen(screenKey = home, currentKey = home) { Page("dentro", it && out); inner = it } } }
            }
        }
        go(50); SwapClock.record("e", "f${System.nanoTime()}"); open = true
        until("as duas") { visible && inner }; rule.onNodeWithText("fora").assertIsDisplayed(); rule.onNodeWithText("dentro").assertIsDisplayed(); assertEquals(1, made)
    }
}
