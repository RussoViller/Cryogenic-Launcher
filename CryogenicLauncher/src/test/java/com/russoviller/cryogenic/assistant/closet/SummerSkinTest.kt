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

package com.russoviller.cryogenic.assistant.closet

import com.google.gson.JsonParser
import com.russoviller.cryogenic.assistant.HyokaLines
import com.russoviller.cryogenic.assistant.Lang
import com.russoviller.cryogenic.assistant.SummerLines
import com.russoviller.cryogenic.assistant.ZhScript
import com.russoviller.cryogenic.assistant.voice.HyokaVoice
import com.russoviller.cryogenic.ui.screens.content.companion.CompanionErrand
import com.russoviller.cryogenic.ui.screens.content.companion.CompanionHello
import com.russoviller.cryogenic.ui.screens.content.companion.CompanionOutfit
import com.russoviller.cryogenic.ui.screens.content.companion.CompanionStartle
import com.russoviller.cryogenic.ui.screens.content.companion.CompanionTouch
import com.russoviller.cryogenic.ui.screens.content.companion.CompanionWays
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A skin de verão: o pacote dela só abre inteiro e com a chave certa, e cada fala tem a animação, o rosto e o áudio dela. */
class SummerSkinTest {
    // ---------- o pacote ----------
    private val key = ByteArray(32) { (it * 7 + 3).toByte() }
    private fun pack(files: Map<String, ByteArray>, size: Int = 4096) = TestPack.make(key, files, size = size)
    private fun fails(b: ByteArray, id: String = "summer_2027", k: ByteArray = key) = assertTrue(runCatching { HyokaPacks.read(b.inputStream(), id, k) }.isFailure)

    @Test fun thePackOpensOnlyWholeAndWithItsKey() {
        val files = mapOf("hyoka.glb" to kotlin.random.Random(5).nextBytes(30_000), "voice/a.mp3" to ByteArray(700) { 5 }, "figure.txt" to "1 2 3".toByteArray())
        for (size in listOf(1024, 4096, 1 shl 20)) {
            val good = pack(files, size); val open = HyokaPacks.read(good.inputStream(), "summer_2027", key)
            assertEquals(files.keys, open.names); for ((n, b) in files) assertArrayEquals(n, b, open.bytes(n)); assertEquals("1 2 3", open.text("figure.txt"))
        }
        val good = pack(files)
        fails(good, k = key.copyOf().also { it[0] = 0 }); fails(good, id = "outro_evento"); fails(good.copyOf(good.size - 1)); fails(good + 1)
        //cortado bem no fim de um bloco, um bloco no lugar do outro e um byte mudado
        val block = 4096 + 16; val head = 18
        fails(good.copyOf(head + block)); fails(good.copyOf().also { val a = it.copyOfRange(head, head + block); it.copyInto(it, head, head + block, head + 2 * block); a.copyInto(it, head + block) })
        for (at in listOf(0, 7, head + 3, good.size - 20)) fails(good.copyOf().also { it[at] = (it[at] + 1).toByte() })
        fails(ByteArray(0)); fails("<html>404</html>".toByteArray())
    }

    // ---------- as falas ----------
    @Test fun everyLineHasItsSceneInEveryLanguage() {
        val look = HyokaLook.SUMMER
        assertEquals(1, Lang.entries.map { l -> HyokaLines.startles(l, look).map { it.scene } }.distinct().size)
        assertEquals(1, Lang.entries.map { l -> HyokaLines.greetings("Hyoka", l, look).map { it.scene to it.marks.size } }.distinct().size)
        assertEquals(1, Lang.entries.map { l -> HyokaLines.remarks(l, look).map { it.anim to it.weight } }.distinct().size)
        for (l in Lang.entries) {
            for (s in HyokaLines.startles(l, look)) { assertTrue(s.scene, s.scene in CompanionStartle.SCENES); assertTrue(s.text, s.then != null) }
            for (g in HyokaLines.greetings("Hyoka", l, look)) { assertTrue(g.scene, g.scene in CompanionHello.SCENES); assertTrue(g.text, g.marks.size == 4 && g.marks[0] == 0 && '¦' !in g.text) }
            for (hat in listOf(true, false)) for (spot in HyokaLines.spots(look, hat)) for (t in HyokaLines.touches(spot, l, look)) for (n in scenes(spot, t.scene)) assertTrue(n, n in CompanionTouch.SCENES)
            for (n in HyokaLines.remarks(l, look).mapNotNull { it.anim }) assertTrue(n, n in CompanionTouch.SCENES)
            //nada da entrada dela é reaproveitado da Hyoka de sempre
            val main = HyokaLines.startles(l).flatMap { listOf(it.text, it.scene) } + HyokaLines.seen(l) + HyokaLines.greetings("Hyoka", l).flatMap { listOfNotNull(it.text, it.scene) }
            val hers = HyokaLines.startles(l, look).flatMap { listOfNotNull(it.text, it.scene, it.then) } + HyokaLines.greetings("Hyoka", l, look).flatMap { listOfNotNull(it.text, it.scene) }
            assertEquals(emptySet<String>(), main.toSet() intersect hers.toSet())
            val fixed = SummerLines.fixed("Hyoka", l); assertEquals(fixed.size, fixed.toSet().size); assertTrue(fixed.none { '¦' in it || it in HyokaLines.fixed("Hyoka", l) })
        }
    }
    private fun scenes(spot: HyokaLines.Spot, scene: String) = if (spot.behind) listOf(1, -1).map { CompanionTouch.sided(scene, it) } else listOf(scene)

    /** Com -Dcryo.summerLines=arquivo: escreve o que gravar para o pacote. */
    @Test fun whatToRecord() {
        val to = System.getProperty("cryo.summerLines"); assumeTrue(to != null); chinese()
        File(to!!).writeText(Lang.entries.flatMap { l -> HyokaVoice.summerRecordings("Hyoka", l).map { "$l\t${it.file}\t${it.sid}\t${it.speed}\t${it.pitch}\t${it.text}" } }.joinToString("\n"))
    }
    private fun chinese() { ZhScript.source = { File("src/main/assets", "companion/zh/$it").inputStream() } }

    /** Com -Dcryo.summerPack=pasta (o pacote aberto): o modelo tem cada animação pedida, o rosto acaba antes dela, e todas as falas estão gravadas. */
    @Test fun thePackHasEverything() {
        val dir = System.getProperty("cryo.summerPack"); assumeTrue(dir != null); chinese(); val root = File(dir!!)
        for (n in listOf(CompanionOutfit.MODEL, CompanionOutfit.BODY, CompanionOutfit.FIGURE, CompanionOutfit.HAT, CompanionOutfit.CURTAIN, "face/rig.txt", "face/base.webp", "face/eye0.webp", "face/eye1.webp", "face/mouth.webp", "ui/scene.webp", "ui/palm.webp", "ui/panel.webp")) assertTrue(n, File(root, n).length() > 0)
        val clips = clips(File(root, CompanionOutfit.MODEL)); val look = HyokaLook.SUMMER; val ways = CompanionWays.of(look)
        for (n in ways.jumps + ways.idles + listOf("idle", "wave", "sun_mirror", "heart", "point", "look_back", "hat_shy", "hat_tip", "hat_hold_l", "hat_hold_r")) assertTrue(n, n in clips)
        for (n in CompanionErrand.CLIPS + CompanionErrand.OFFER_CLIPS + CompanionErrand.MENU_CLIPS) assertTrue(n, n == "jump" || n in clips)
        for (spot in HyokaLines.spots(look, true) + HyokaLines.spots(look, false)) for (t in HyokaLines.touches(spot, Lang.PT, look)) for (n in scenes(spot, t.scene)) face(n, clips.getValue(n), CompanionTouch.SCENES.getValue(n))
        for (r in HyokaLines.remarks(Lang.PT, look)) r.anim?.let { face(it, clips.getValue(it), CompanionTouch.SCENES.getValue(it)) }
        for (s in HyokaLines.startles(Lang.PT, look)) { val long = clips.getValue(s.scene); val c = CompanionStartle.SCENES.getValue(s.scene); assertTrue(s.scene, c.seenAt < long - 2f && !c.mad(long - 0.3f) && !c.eyesShut(long - 0.3f) && c.wideUntil < long - 1f) }
        for (g in HyokaLines.greetings("Hyoka", Lang.PT, look)) assertTrue(g.scene, clips.getValue(g.scene!!) > 6.5f)
        val curtain = clips(File(root, CompanionOutfit.CURTAIN)); assertEquals(setOf("still", "open", "rise"), curtain.keys)
        val voices = Lang.entries.flatMap { l -> HyokaVoice.summerRecordings("Hyoka", l).map { it.file } }.toSet(); val have = File(root, "voice").list().orEmpty().toSet()
        assertEquals("sem áudio", emptySet<String>(), voices - have); assertEquals("sobrando", emptySet<String>(), have - voices)
    }
    private fun face(name: String, long: Float, s: CompanionTouch) { for (t in listOf(long - 0.25f, long)) assertTrue("$name $t", !s.mad(t) && !s.eyesShut(t) && !s.wide(t) && !s.sly(t) && !s.down(t)); assertTrue(name, s.mark == null || s.mark.endInclusive < long - 0.3f) }
    private fun clips(f: File): Map<String, Float> {
        val b = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val json = JsonParser.parseString(String(b.array(), 20, b.getInt(12), Charsets.UTF_8)).asJsonObject; val acc = json.getAsJsonArray("accessors")
        return json.getAsJsonArray("animations").associate { a -> val o = a.asJsonObject; o["name"].asString to acc[o.getAsJsonArray("samplers")[0].asJsonObject["input"].asInt].asJsonObject.getAsJsonArray("max")[0].asFloat }
    }
}
