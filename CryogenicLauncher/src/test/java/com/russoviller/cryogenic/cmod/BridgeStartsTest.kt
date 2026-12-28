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
package com.russoviller.cryogenic.cmod

import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** O jogo de mentira em que a ponte entra. */
object BridgeGame {
    @JvmStatic fun main(args: Array<String>) { Thread.sleep(800); println("GAME OPEN"); System.exit(0) }
}

/** O CryoBridge.jar que vai no APK entra no jogo sem erro: é dele que dependem o ícone no nick, o toque automático e os CryoMods. */
class BridgeStartsTest {
    @get:Rule
    val dir = TemporaryFolder()

    @Test
    fun theBridgeInTheApkStarts() {
        val jar = File("src/main/assets/components/launcher/CryoBridge.jar").absoluteFile; assertTrue(jar.isFile)
        for (device in listOf("phone", "pc")) {
            val cfg = dir.newFile("$device.cfg").apply { writeText("port=0\ntoken=x\nmc=1.21.1\nloader=vanilla\nns=named\ngameDir=${dir.root}\naim=1\nnick=1\nownNick=1\ndevice=$device\ncape=maybe\nlite=1\n") }
            val classes = listOf(BridgeGame::class.java, Unit::class.java).joinToString(File.pathSeparator) { File(it.protectionDomain.codeSource.location.toURI()).path }
            val game = ProcessBuilder(File(System.getProperty("java.home"), "bin/java").path, "-javaagent:$jar=$cfg", "-cp", classes, BridgeGame::class.java.name).redirectErrorStream(true).start()
            val out = game.inputStream.bufferedReader().readText(); game.waitFor()
            assertTrue(out, "client bridge" in out && "GAME OPEN" in out && "Failed" !in out && "is off" !in out && "Exception" !in out)
        }
    }
}
