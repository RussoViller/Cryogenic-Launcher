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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

/** As cenas dos botões e do menu do começo ao fim: ela nunca pula de lugar nem gira de uma vez, e sempre termina parada no lugar dela. */
class CompanionErrandTest {
    private val text = listOf("src/main/assets/companion/hyoka_paths.txt", "CryogenicLauncher/src/main/assets/companion/hyoka_paths.txt").map(::File).first { it.exists() }.readText()
    private val seconds = Regex("(?m)^([a-z_0-9]+) (\\d+)$").findAll(text).associate { it.groupValues[1] to (it.groupValues[2].toInt() - 1) / 60f }
    private fun dur(name: String) = seconds[name]?.takeIf { it > 0f } ?: mapOf("place" to 2.75f, "talk_d" to 4f, "vm_open" to 1.85f, "vm_find" to 0.8f, "vm_back" to 0.8f, "vm_tap" to 1f, "vm_bye_in" to 1.3f, "vm_bye" to 2f,
        "vm_kiss" to 2.9f, "vm_kiss_in" to 1.3f, "vm_off" to 1.1f, "vm_bye_off" to 1.2f, "offer" to 5f, "offer_hold" to 4f, "offer_off" to 2.2f, "offer_tap" to 1.9f)[name] ?: 4f

    //quem move o botão é a tela; aqui basta ele existir para poder sumir
    private val hand = FloatArray(16) { if (it % 5 == 0) 1f else 0f }
    private val out = FloatArray(16)

    private class Run(val e: CompanionErrand) { var ended = false; var ready = false; var away = false; var rest = false; var taps = 0 }

    private fun scene(e: CompanionErrand, half: Float, dt: Float): String {
        val r = Run(e); var way = ""; var settled = false; var beside = false
        e.onAway = { r.away = true }; e.onReady = { r.ready = true }; e.onRest = { r.rest = true }; e.onEnd = { r.ended = true }; e.onTap = { r.taps++ }
        e.start(0f)
        var t = 0f; var x = e.x; var z = e.z; var yaw = e.yaw; var cut = false
        while (!r.ended && t < 60f) {
            e.step(dt, half, ::dur); e.button.update(dt, hand, hand, null, out); t += dt
            if (e.active && !cut) {
                val go = hypot(e.x - x, e.z - z) / dt; var turn = abs(e.yaw - yaw) % 360f; if (turn > 180f) turn = 360f - turn
                assertTrue("pulou ${e.clip} em $t: $go m/s", go < 1.6f)
                assertTrue("girou seco ${e.clip} em $t: ${turn / dt} graus/s", turn / dt < 780f)
            }
            cut = false; x = e.x; z = e.z; yaw = e.yaw
            when {
                r.away -> { r.away = false; e.comeBack(true); cut = true }
                r.ready -> { r.ready = false; e.press() }
                r.taps > 0 && !settled -> { settled = true; e.settle() }
                //endireitou o corpo: está no lugar dela, do lado do botão, e a luz continua correndo na borda dele
                r.rest -> { r.rest = false; beside = abs(e.x + CompanionErrand.STAND_X) < 0.01f && abs(e.yaw) < 1f && e.working && e.button.visible; e.finish(); way = e.clip }
            }
        }
        assertTrue("não terminou", r.ended); assertEquals(1, r.taps)
        assertTrue("não esperou do lado do botão", beside)
        assertEquals(0f, e.x, 1e-3f); assertEquals(0f, e.z, 1e-3f)
        return way
    }

    @Test
    fun walksWithoutJumps() {
        for (half in listOf(0.7f, 1.05f, 1.6f)) for (fps in listOf(30f, 60f, 120f)) {
            val e = CompanionErrand(); e.paths = CompanionErrand.Path.read(text); scene(e, half, 1f / fps)
        }
    }

    @Test
    fun comesBackInADifferentWay() {
        val e = CompanionErrand(); e.paths = CompanionErrand.Path.read(text)
        val ways = List(30) { scene(e, 1.05f, 1f / 60f) }
        assertTrue("$ways", ways.all { it.startsWith("back_") }); assertTrue(ways.zipWithNext().none { (a, b) -> a == b }); assertEquals(5, ways.toSet().size)
    }

    /** O menu que sai do ar: ela fica no lugar, passa a lista e toca; [stop] = desiste nesse segundo. */
    private fun menu(ways: IntArray, stop: Float = 99f): Pair<List<String>, List<String>> {
        val e = CompanionErrand(); e.paths = CompanionErrand.Path.read(text); val cues = ArrayList<String>(); val clips = ArrayList<String>(); var end = false; var t = 0f
        e.onMenu = { cues += it }; e.onEnd = { end = true }; e.openMenu(3f, ways); var done = false; var after = 0f
        while (!end && t < 40f) {
            e.step(1f / 60f, 1.05f, ::dur); e.button.update(1f / 60f, hand, hand, null, out); t += 1f / 60f
            assertEquals(0f, e.x, 1e-3f); assertEquals(0f, e.z, 1e-3f); if (clips.lastOrNull() != e.clip) clips += e.clip
            if (e.stage == CompanionErrand.Stage.LOOK && t < stop && "pick" !in cues) e.pick()
            if ("pick" in cues) after += 1f / 60f
            if (!done && (t > stop || after > 1f)) { done = true; e.finish() }
        }
        assertTrue("não terminou", end); return cues to clips
    }

    @Test
    fun opensTheMenuAndFindsThePack() {
        val (cues, clips) = menu(intArrayOf(1, 1, -1))
        assertEquals(listOf("menu", "swipe", "swipe", "swipe", "found", "aim", "pick"), cues)
        assertEquals(listOf("vm_open", "vm_find", "vm_back", "vm_look", "vm_tap", "vm_look", "vm_off", "idle"), clips)
        for (at in listOf(0.3f, 1.2f, 2.6f, 4.2f)) menu(intArrayOf(1, 1, -1), at)
    }

    /** O botão Jogar na palma; [touch] = a pessoa toca nele nesse segundo, [stop] = desiste nesse segundo. Devolve as animações, e quando o toque valeu. */
    private fun play(kiss: Boolean, touch: Float = 99f, stop: Float = 99f, fps: Int = 60): Pair<List<String>, Float> {
        val e = CompanionErrand(); e.paths = CompanionErrand.Path.read(text); val clips = ArrayList<String>(); var end = false; var t = 0f; var bye = 0f; var tap = -1f; var offered = -1f; var waves = 0
        e.onEnd = { end = true }; e.onTap = { assertTrue("dois toques", tap < 0f); tap = t }; e.onOffer = { offered = t; e.tapOffer(kiss) }; e.onMenu = { assertEquals("bye", it); waves++ }; e.offer(3f, quick = true); var done = false
        while (!end && t < 30f) {
            e.step(1f / fps, 1.05f, ::dur); e.button.update(1f / fps, hand, hand, null, out); t += 1f / fps
            assertEquals(0f, e.x, 1e-3f); assertEquals(0f, e.z, 1e-3f); if (clips.lastOrNull() != e.clip) clips += e.clip
            if (touch < 90f && t > touch && waves == 0) e.wave(kiss)
            if (e.stage == CompanionErrand.Stage.BYE) { bye += 1f / fps; if (bye > 1f) assertTrue("o botão ficou no ar", !e.button.visible) }
            if (!done && (t > stop || bye > 5f)) { done = true; e.finish() }
        }
        assertTrue("não terminou", end); if (stop > 90f) assertEquals(1, waves); if (touch > 90f && stop > 90f) assertTrue("nasceu em $offered", offered in 1.5f..2.6f)
        return clips to tap
    }

    @Test
    fun playIsQuickAndEndsWaving() {
        for (fps in listOf(30, 60, 120)) {
            val (clips, tap) = play(false, fps = fps); assertTrue("tocou em $tap", tap in 3.0f..4.2f)
            assertEquals(listOf("offer", "offer_tap", "vm_bye_in", "vm_bye", "vm_bye_off", "idle"), clips)
        }
        assertEquals(listOf("offer", "offer_tap", "vm_kiss", "vm_kiss_in", "vm_bye", "vm_bye_off", "idle"), play(true).first)
        //a pessoa foi mais rápida: nada de tocar de novo
        for (at in listOf(2.3f, 3.0f, 3.3f)) { val (clips, tap) = play(false, touch = at); assertTrue("$clips", clips.first() == "offer" && "vm_bye_in" in clips); assertEquals(-1f, tap, 0f) }
        for (at in listOf(0.2f, 1.0f, 1.8f, 2.6f, 3.3f, 4.0f, 5.0f)) play(false, stop = at)
    }

    @Test
    fun givingUpStillEndsInHerPlace() {
        for (at in listOf(0.5f, 2.2f, 3.5f, 9.5f, 11f, 12.5f, 13.2f, 14f)) {
            val e = CompanionErrand(); e.paths = CompanionErrand.Path.read(text); var end = false; e.onEnd = { end = true }
            e.start(0f); var t = 0f; var done = false
            e.onAway = { if (!done) e.comeBack(true) }; e.onReady = { e.press() }; e.onTap = { e.settle() }
            while (!end && t < 40f) { e.step(1f / 60f, 1.05f, ::dur); e.button.update(1f / 60f, hand, hand, null, out); t += 1f / 60f; if (!done && t > at) { done = true; e.finish() } }
            assertTrue("desistiu em $at", end); assertEquals(0f, e.x, 1e-3f)
        }
    }
}
