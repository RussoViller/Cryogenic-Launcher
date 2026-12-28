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
package com.russoviller.cryogenic.game.version.mod

import com.russoviller.cryogenic.game.addons.modloader.ModLoader
import com.russoviller.cryogenic.game.version.mod.reader.essentialToml
import com.russoviller.cryogenic.game.version.mod.reader.tables
import com.russoviller.cryogenic.game.version.mod.reader.text
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread

/** Todo jar que o jogo aceita é reconhecido, e um arquivo ruim, pela metade ou que sumiu não atrapalha os outros. */
class AllModReaderTest {
    @get:Rule
    val dir = TemporaryFolder()

    private fun jar(name: String, vararg entries: Pair<String, String>): File = File(dir.root, name).also { f ->
        ZipOutputStream(f.outputStream()).use { z -> for ((path, text) in entries) { z.putNextEntry(ZipEntry(path)); z.write(text.toByteArray()); z.closeEntry() } }
        f.setLastModified(System.currentTimeMillis() - 3_600_000L)
    }

    private fun read(): Map<String, LocalMod> = runBlocking { AllModReader(dir.root).readAllLocals() }.associateBy { it.file.name }
    private fun LocalMod.brief() = "$id|$name|$version|$loader|${authors.joinToString("+")}|$notMod"

    @Test
    fun fabricAndQuilt() {
        jar("a.jar", "fabric.mod.json" to """{"schemaVersion":1,"id":"a","version":"1.0","name":"A","authors":["x",{"name":"y"}],"icon":"i.png"}""", "i.png" to "png")
        //só o que é obrigatório, com um ícone para cada tamanho
        jar("lib.jar", "fabric.mod.json" to """{"schemaVersion":1,"id":"lib","version":"2","icon":{"16":"s.png","128":"b.png"}}""", "s.png" to "s", "b.png" to "big")
        jar("bom.jar", "fabric.mod.json" to "\uFEFF{\"id\":\"bom\",\"version\":\"1\",\"description\":\"line\nbreak\"}")
        jar("q.jar", "quilt.mod.json" to """{"schema_version":1,"quilt_loader":{"id":"q","version":"3","metadata":{"contributors":{"z":["Owner","Artist"],"w":"Helper"}}}}""")
        jar("q2.jar", "quilt.mod.json" to """{"schema_version":1,"quilt_loader":{"id":"q2","version":"3"}}""")
        val m = read()
        assertEquals("a|A|1.0|FABRIC|x+y|false", m["a.jar"]!!.brief()); assertEquals("png", m["a.jar"]!!.icon!!.decodeToString())
        assertEquals("lib|lib|2|FABRIC||false", m["lib.jar"]!!.brief()); assertEquals("big", m["lib.jar"]!!.icon!!.decodeToString())
        assertEquals("bom|bom|1|FABRIC||false", m["bom.jar"]!!.brief())
        assertEquals("q|q|3|QUILT|z (Owner, Artist)+w (Helper)|false", m["q.jar"]!!.brief()); assertEquals("q2|q2|3|QUILT||false", m["q2.jar"]!!.brief())
    }

    private val mods = "modLoader=\"javafml\"\nloaderVersion=\"[4,)\"\nlicense=\"MIT\"\n[[mods]] #mandatory\nmodId=\"x\"\n"

    @Test
    fun forgeAndNeoForge() {
        val pack = "pack.mcmeta" to """{"pack":{"min_format":[88,0],"max_format":[90,1],"description":{"translate":"x","fallback":"desc"}}}"""
        //nome e versão são opcionais
        jar("min.jar", "META-INF/mods.toml" to mods, pack)
        jar("ver.jar", "META-INF/neoforge.mods.toml" to mods + "version=\"\${file.jarVersion}\"\ndisplayName=\"X\"\nauthors=\"a, b & c\"\n", "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\r\nImplementation-Version: 9.1\r\n\r\n")
        //TOML 1.0, que a biblioteca não entende: antes virava "pacote de recursos" ou ilegível
        jar("dot.jar", "META-INF/mods.toml" to mods + "version=\"1\"\ndisplayName=\"Dot\"\n[[dependencies.x]]\nmodId=\"neoforge\"\n[modproperties.x]\ncatalogue.icon=\"a.png\"\nn=0xFF\n", pack)
        //serve aos dois carregadores e cita o outro
        jar("both.jar", "META-INF/neoforge.mods.toml" to mods + "[[dependencies.x]]\nmodId=\"forge\"\n[[dependencies.x]]\nmodId=\"neoforge\"\n")
        jar("quoted.jar", "META-INF/mods.toml" to mods + "[[dependencies.\"x\"]]\nmodId=\"neoforge\"\n")
        jar("old.jar", "mcmod.info" to """{"modListVersion":2,"modList":[{"modid":"old","name":"Old","version":"0.1","authorList":"me"}]}""")
        jar("old2.jar", "mcmod.info" to """[{"modid":"lwjgl3ify","name":"L","version":"2","authorList":["p","q"]}]""")
        jar("res.jar", pack)
        val m = read()
        assertEquals("x|x|null|FORGE||false", m["min.jar"]!!.brief()); assertEquals("x|X|9.1|NEOFORGE|a+b+c|false", m["ver.jar"]!!.brief())
        assertEquals("x|Dot|1|NEOFORGE||false", m["dot.jar"]!!.brief()); assertEquals("x|x|null|NEOFORGE||false", m["both.jar"]!!.brief())
        assertEquals(ModLoader.NEOFORGE, m["quoted.jar"]!!.loader)
        assertEquals("old|Old|0.1|FORGE|me|false", m["old.jar"]!!.brief()); assertEquals("lwjgl3ify|L|2|FORGE|p+q|false", m["old2.jar"]!!.brief())
        assertEquals("res.jar|res.jar||PACK||false", m["res.jar"]!!.brief()); assertEquals("desc", m["res.jar"]!!.description)
    }

    @Test
    fun librariesOddNamesAndBadFiles() {
        jar("kff.jar", "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\r\nFMLModType: LIBRARY\r\nAutomatic-Module-Name: thedarkcolour.kff\r\nImplementation-Title: Kotlin for Forge\r\nImplementation-Version: 5.1\r\n\r\n")
        jar("nested.jar", "META-INF/jarjar/metadata.json" to """{"jars":[]}""")
        jar("core.jar", "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\r\nTweakClass: a.B\r\n\r\n")
        jar("plain.jar", "a/B.class" to "x")
        jar("BIG.JAR", "fabric.mod.json" to """{"id":"big","version":"1"}"""); jar("Off.Jar.disabled", "fabric.mod.json" to """{"id":"off","version":"1"}""")
        File(dir.root, "cut.jar").apply { writeBytes(jar("tmp.jar", "fabric.mod.json" to """{"id":"cut"}""").readBytes().copyOf(60)); setLastModified(1_000_000L) }; File(dir.root, "tmp.jar").delete()
        File(dir.root, "empty.jar").apply { createNewFile(); setLastModified(1_000_000L) }
        jar("wrong.jar", "fabric.mod.json" to "{ not json"); File(dir.root, "notes.txt").writeText("hi"); File(dir.root, ".x.jar.cryopart").writeText("half")
        val m = read()
        assertEquals("thedarkcolour.kff|Kotlin for Forge|5.1|UNKNOWN||false", m["kff.jar"]!!.brief()); assertEquals("|nested.jar|null|UNKNOWN||false", m["nested.jar"]!!.brief())
        assertEquals(ModLoader.FORGE, m["core.jar"]!!.loader)
        assertEquals("big", m["BIG.JAR"]!!.id); assertEquals("off", m["Off.Jar.disabled"]!!.id)
        for (n in listOf("plain.jar", "cut.jar", "empty.jar", "wrong.jar", "notes.txt")) assertTrue(n, m[n]!!.notMod)
        assertFalse(m.keys.any { "cryopart" in it })
    }

    @Test
    fun aFileStillBeingWrittenIsReadWhenReady() {
        val whole = jar("whole.jar", "fabric.mod.json" to """{"id":"late","version":"1"}""").readBytes(); File(dir.root, "whole.jar").delete()
        val late = File(dir.root, "late.jar").apply { writeBytes(whole.copyOf(40)) }
        thread { Thread.sleep(900L); late.writeBytes(whole) }
        assertEquals("late", read()["late.jar"]!!.id)
    }

    @Test
    fun filesThatVanishDoNotStopTheOthers() {
        repeat(60) { jar("m$it.jar", "fabric.mod.json" to """{"id":"m$it","version":"1"}""") }
        val t = thread { for (i in 0 until 60 step 2) File(dir.root, "m$i.jar").delete() }
        val m = read(); t.join()
        for (i in 1 until 60 step 2) assertEquals("m$i", m["m$i.jar"]!!.id)
    }

    @Test
    fun replacingAMod() {
        val old = jar("mod-1.jar", "a" to "1"); val off = jar("off-1.jar.disabled", "a" to "1"); val same = jar("same.jar", "a" to "1")
        val new = File(dir.newFolder("cache"), "n.jar").apply { writeText("new") }
        assertEquals("mod-2.jar", ModFiles.replace(old, new, "mod-2.jar").name); assertFalse(old.exists())
        //um mod desligado continua desligado depois de atualizar
        assertEquals("off-2.jar.disabled", ModFiles.replace(off, new, "off-2.jar").name); assertFalse(off.exists())
        assertEquals("new", ModFiles.replace(same, new, "same.jar").readText())
        assertEquals(setOf("mod-2.jar", "off-2.jar.disabled", "same.jar"), dir.root.listFiles()!!.filter { it.isFile }.map { it.name }.toSet())
        //se a cópia falha, o antigo fica
        val kept = jar("kept.jar", "a" to "1"); assertTrue(runCatching { ModFiles.replace(kept, File(dir.root, "missing.jar"), "kept-2.jar") }.isFailure); assertTrue(kept.exists())
    }

    @Test
    fun essentialPartsOfAToml() {
        val t = essentialToml("a.b = 1\nlogoFile = 'l.png' # c\n[[mods]]\nmodId = \"m\" # id\ndescription = \"\"\"\none \\\n  two \\\"q\\\"\"\"\"\nauthors = [\"a\",\n 'b', # x\n]\nfeatures = {java=\"[17,)\"}\nmodId = \"again\"\n[other]\nmodId=\"no\"\n[[mods]]\nmodId='second'\n[[dependencies.m]]\nmodId=\"neoforge\"\nmandatory=true\n")
        assertEquals("l.png", t.text("logoFile")); val (m, second) = t.tables("mods")
        assertEquals("m", m.text("modId")); assertEquals("one two \"q\"", m.text("description")); assertEquals(listOf("a", "b"), m["authors"]); assertEquals("second", second.text("modId"))
        @Suppress("UNCHECKED_CAST") val d = (t["dependencies"] as Map<String, Any?>).tables("m").single(); assertEquals("neoforge", d.text("modId")); assertEquals(true, d["mandatory"])
    }
}
