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

package org.libsdl.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** O teclado do jogo no Minecraft 26.3+: abre uma vez, fica aberto, e o botão funciona no primeiro toque. */
class ImeSessionTest {
    /** Um Android de mentira: o teclado demora para aparecer e para sumir, e os avisos chegam repetidos e atrasados. */
    private class Phone : ImeSession.Port {
        var clock = 1_000L; private val queue = ArrayList<Pair<Long, Runnable>>(); lateinit var ime: ImeSession
        var shown = false; var edit = false; var focus = true; var launcher = false; var auto = true; var native = true
        /** quantas vezes o teclado apareceu e sumiu na tela */
        var opens = 0; var closes = 0; var raises = 0; var ignored = 0; val told = ArrayList<Boolean>()
        private var target = false
        private fun go(on: Boolean) {
            target = on
            later(if (on) 90L else 60L) { if (target == on && shown != on) { shown = on; if (on) opens++ else closes++ }; notice() }
        }
        /** três Views avisam, e uma delas atrasada */
        fun notice() { repeat(2) { ime.visibility() }; later(35) { ime.visibility() } }
        override fun attach(spot: ImeSession.Spot) { edit = true; later(5) { ime.visibility() } }
        override fun raise() { raises++; if (ignored > 0) { ignored--; return }; if (edit && !target) go(true) }
        override fun close() { edit = false; if (target || shown) go(false) }
        override fun visible() = shown
        override fun focused() = focus
        override fun launcherIsTyping() = launcher
        override fun channel(open: Boolean) = native
        override fun autoShow() = auto
        override fun attached() = edit
        override fun told(shown: Boolean) { told += shown }
        override fun later(ms: Long, task: Runnable) { queue += clock + ms to task }
        override fun now() = clock
        fun run(ms: Long) { val end = clock + ms; while (true) { val n = queue.filter { it.first <= end }.minByOrNull { it.first } ?: break; queue.remove(n); clock = maxOf(clock, n.first); n.second.run() }; clock = end }
        /** a pessoa usa o botão de esconder do próprio teclado */
        fun hideByHand() { go(false) }
    }
    private val spot = ImeSession.Spot(1, -1, -1, -1, -1)
    private fun phone(set: Phone.() -> Unit = {}) = Phone().apply { ime = ImeSession(this); set() }
    /** o botão da tela, igual ao VMActivity.switchKeyboard */
    private fun Phone.button() { if (ime.isOpen) ime.playerHide() else ime.launcherShow(spot) }

    @Test fun chatOpensOnceAndStays() = phone().run {
        ime.gameShow(spot); run(3_000); assertTrue(shown); assertEquals(1, opens); assertEquals(0, closes); assertEquals(listOf(true), told)
        ime.gameHide(); run(1_000); assertFalse(shown); assertEquals(1, closes); assertEquals(listOf(true, false), told)
        ime.gameShow(spot); run(1_000); assertTrue(shown); assertEquals(2, opens)
    }

    /** o jogo abre, fecha e abre o campo no mesmo instante */
    @Test fun theGameSwappingFieldsDoesNotBlink() = phone().run {
        ime.gameShow(spot); ime.gameHide(); ime.gameShow(spot); run(2_000); assertTrue(shown); assertEquals(1, opens); assertEquals(0, closes)
        repeat(5) { ime.gameHide(); run(20); ime.gameShow(spot); run(300) }; assertTrue(shown); assertEquals(1, opens); assertEquals(0, closes); assertTrue(ime.isActive)
        //e o SDL "restaurando" o teclado quando a tela muda de tamanho
        repeat(3) { ime.gameShow(spot); run(50) }; assertEquals(1, opens)
    }

    @Test fun theFirstRequestCanBeLost() = phone { ignored = 3 }.run { ime.gameShow(spot); run(2_500); assertTrue(shown); assertEquals(1, opens) }

    @Test fun theButtonWorksOnTheFirstTap() = phone().run {
        //com o teclado que o jogo abriu sozinho
        ime.gameShow(spot); run(1_000); button(); run(600); assertFalse("fecha no primeiro toque", shown); button(); run(600); assertTrue("abre no primeiro toque", shown)
        for (k in 1..6) { button(); run(500); assertEquals("toque $k", k % 2 == 0, shown) }
        //fechado pelo botão do próprio teclado
        hideByHand(); run(800); assertFalse(shown); button(); run(600); assertTrue(shown)
        //fechado por ele e tocado antes de o Launcher ter certeza
        hideByHand(); run(90); button(); run(900); assertTrue(shown)
    }

    /** sem nenhum campo aberto no jogo (placa de um mod, por exemplo) */
    @Test fun theButtonWithoutAField() = phone().run {
        button(); run(800); assertTrue(shown); assertTrue(ime.isAccepted); assertFalse(ime.isActive); button(); run(600); assertFalse(shown); assertFalse(ime.isAccepted)
        button(); run(800); ime.release(); run(500); assertFalse(shown)
        //agora com o canal recusado: não fica pensando que está aberto
        native = false; button(); run(1_500); assertFalse(shown); assertFalse(ime.isOpen); native = true; button(); run(800); assertTrue(shown)
    }

    /** o jogador fechou: o jogo não pode reabrir sozinho, mas um campo novo depois abre */
    @Test fun whoClosedItWantedItClosed() = phone().run {
        ime.gameShow(spot); run(1_000); hideByHand(); run(1_000); assertFalse(shown); val before = opens
        repeat(3) { ime.gameShow(spot); run(200) }; ime.gameHide(); ime.gameShow(spot); run(1_000); assertEquals(before, opens); assertTrue("continua recebendo texto", ime.isAccepted)
        ime.gameHide(); run(2_000); ime.gameShow(spot); run(1_000); assertTrue(shown)
    }

    /** a barra do Launcher sai da tela enquanto o jogo está com um campo aberto */
    @Test fun theLauncherBarDoesNotCloseTheGameField() = phone().run { ime.gameShow(spot); run(800); button(); run(500); button(); run(800); ime.release(); run(800); assertTrue(shown) }

    @Test fun windowsOnTopAreNotThePlayer() = phone().run {
        ime.gameShow(spot); run(800); focus = false; hideByHand(); run(1_500); assertFalse(shown); focus = true; raise(); run(800); assertTrue(shown); assertTrue(ime.isOpen)
    }

    @Test fun aLauncherFieldKeepsItsKeyboard() = phone().run { launcher = true; shown = true; ime.gameShow(spot); notice(); run(1_500); assertTrue(shown); assertEquals(0, closes) }

    @Test fun autoShowOff() = phone { auto = false }.run { ime.gameShow(spot); run(1_500); assertFalse(shown); button(); run(600); assertTrue(shown); button(); run(600); assertFalse(shown) }

    /** um teclado que volta sozinho depois do fim do chat */
    @Test fun stubbornKeyboard() = phone().run { ime.gameShow(spot); run(800); ime.gameHide(); run(400); edit = true; shown = true; notice(); run(900); assertFalse(shown) }
}
