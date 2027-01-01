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

import android.app.Application
import android.os.Looper
import com.russoviller.cryogenic.game.download.assets.platform.PlatformVersion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy
import java.time.Duration

/** As cenas dos botões (Jogar e Otimização): poucos segundos do pedido até o jogo abrir ou a instalação começar, com ou sem o 3D. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ButtonScenesTest {
    @Test fun theMenuAlwaysStopsOnTheRightRow() {
        for (size in 1..60) for (target in 0 until size) {
            val stops = HerMenu.route(size, target); val what = "$target de $size: ${stops.toList()}"
            if (size < HerMenu.VISIBLE || size == HerMenu.VISIBLE && target < 2) { assertEquals(what, 0, stops.size); continue }
            val end = stops.last(); assertTrue(what, target in end until end + HerMenu.VISIBLE)
            //a pedida para na altura do ombro dela (a primeira fica em cima); nunca embaixo, onde o braço não chega direito
            assertEquals(what, if (target == 0) 0 else 1, target - end)
            //com mais de três ela sempre procura; cada passada anda, e nenhuma sai da lista
            assertTrue(what, stops.size in 1..4 && stops.all { it in 0..size - HerMenu.VISIBLE + 1 }); assertTrue(what, (listOf(0) + stops.toList()).zipWithNext().all { (a, b) -> a != b })
        }
        assertArrayEquals(intArrayOf(2, 0), HerMenu.route(4, 0)); assertArrayEquals(intArrayOf(1, 2), HerMenu.route(4, 3)); assertEquals(3, HerMenu.route(30, 0).size)
    }

    private fun file(name: String, vararg games: String, loaders: String = "Fabric"): PlatformVersion = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(PlatformVersion::class.java)) { p, m, a ->
        when (m.name) {
            "platformId" -> name; "platformDisplayName" -> name; "platformFileName" -> "$name.zip"; "platformGameVersion" -> games.toList().toTypedArray(); "platformLoaders" -> emptyList<Any>()
            "toString" -> name; "hashCode" -> System.identityHashCode(p); "equals" -> p === a[0]; else -> null
        }
    } as PlatformVersion
    private val files = listOf(file("ZALITH OPTIMIZED - 26.4 • v1.5", "26.4"), file("ZALITH OPTIMIZED - 1.21.1 • v2.0", "1.21.1"), file("ZALITH OPTIMIZED - 26.4 • v1.4", "26.4"), file("ZALITH OPTIMIZED + SHADER - 1.21.1 • v1.9", "1.21.1"),
        file("ZALITH OPTIMIZED - FORGE - 1.20.1 • v1.0", "1.20.1"), file("ZALITH OPTIMIZED - 26.3 • v1.2", "26.3"))

    private class Stage(val log: ArrayList<String>, val able: Boolean = true, val person: Boolean = false) : StageActor {
        override val standing = true
        private fun later(vararg cues: Pair<String, Int>) { for ((n, ms) in cues) android.os.Handler(Looper.getMainLooper()).postDelayed({ onCue?.invoke(n) }, ms.toLong()) }
        override fun begin(tone: Tone): Boolean { log += "begin $tone"; later("away" to 300); return able }
        override fun comeBack(withButton: Boolean) { log += "back"; later("ready" to 300) }
        override fun press() { log += "press"; later("tap" to 1_120) }
        override fun settle() { log += "settle" }
        override fun openMenu(ways: IntArray) = false
        override fun pick() {}
        override fun finish() { log += "finish" }
        override fun celebrate() {}
        override fun label(text: String, next: Boolean) { log += if (next) "depois $text" else "label $text" }
        override fun offer(quick: Boolean): Boolean { log += if (quick) "offer" else "offer devagar"; if (able) { later("offer" to 2_200); if (person) later("touch" to 2_600) }; return able }
        override fun tapOffer(kiss: Boolean) { log += "toca"; later("tap" to 660, "bye" to 1_000) }
        override fun wave(kiss: Boolean) { log += "acena"; later("bye" to 0) }
        override fun discordLabel() {}
        override fun playLabel(text: String, next: Boolean) { log += if (next) "depois $text" else "label $text" }
        override var onCue: ((String) -> Unit)? = null
    }

    /** roda uma cena inteira; devolve o que aconteceu, na ordem */
    private fun play(log: ArrayList<String>, limit: Int = 60_000, block: suspend CoroutineScope.() -> Unit) {
        val job = CoroutineScope(Dispatchers.Main).launch(block = block); var t = 0
        while (!job.isCompleted && t < limit) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20)); Thread.sleep(1); t += 20 }
        assertTrue("parou em $log", job.isCompleted)
    }

    @Test fun sheTapsPlayAndTheGameOpensRightAway() {
        for (case in listOf("ela", "pessoa", "parada", "sem 3D")) {
            val log = ArrayList<String>(); val actor = when (case) { "ela" -> Stage(log); "pessoa" -> Stage(log, person = true); "parada" -> Stage(log, able = false); else -> null }
            var opened = 0L; val begin = android.os.SystemClock.uptimeMillis()
            val scene = PlayErrand(Lang.PT, { actor }, { line, begun -> begun(); log += if (line in PlayErrand.byePt) "tchau" else "fala"; kotlinx.coroutines.delay(if (case == "pessoa" && line !in PlayErrand.byePt) 4_000 else 1_600) }, {}, tone = Tone.LAZY) { log += "abre"; opened = android.os.SystemClock.uptimeMillis() - begin }
            play(log) { scene.run(this, "Versão 1") }
            val acts = log.filter { it in setOf("fala", "offer", "toca", "acena", "tchau", "abre") }
            when (case) {
                "ela" -> assertEquals(listOf("fala", "offer", "toca", "tchau", "abre"), acts)
                "pessoa" -> assertEquals(listOf("fala", "offer", "acena", "tchau", "abre"), acts)
                else -> assertEquals(case, listOf("fala", "tchau", "abre"), acts.filter { it != "offer" })
            }
            if (actor != null) { assertEquals("finish", log.last()); assertEquals(listOf("label JOGAR", "depois Abrindo…"), log.filter { it.startsWith("label") || it.startsWith("depois") }) }
            //antes, com a lista, eram uns 13 segundos
            assertTrue("$case levou $opened ms", opened in 1_500..6_500)
        }
    }

    @Test fun installsWithOneTapOnTheButton() {
        ZalithFinder::class.java.getDeclaredField("cache").apply { isAccessible = true }.get(null).let { @Suppress("UNCHECKED_CAST") (it as java.util.concurrent.atomic.AtomicReference<Pair<Long, List<PlatformVersion>>?>).set(System.currentTimeMillis() to files) }
        for (actor in listOf(true, false)) for (round in 0..5) {
            val log = ArrayList<String>(); val hands = if (actor) Stage(log) else null; var order: InstallOrder? = null; val said = ArrayList<String>()
            val e = ZalithErrand(Lang.PT, Tone.NEW, { hands }, { line, begun -> begun(); said += line; kotlinx.coroutines.delay(1_200) }, {}, { order = it; log += "instala" }, {})
            play(log) { e.run(this, AssistantIntent.InstallZalith("1.21.1", false)) }
            assertEquals("ZALITH OPTIMIZED - 1.21.1 • v2.0", order!!.version.platformDisplayName())
            if (actor) assertEquals(listOf("begin NEW", "label Otimização", "back", "depois Instalando…", "press", "settle", "instala"), log) else assertEquals(listOf("instala"), log)
            //saiu, voltou e apertou: três falas, nenhuma procurando em lista
            assertTrue("$said", said.last() in ZalithErrand.goPt && said.size == if (actor) 3 else 2)
        }
    }
}
