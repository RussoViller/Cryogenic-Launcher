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

package com.russoviller.cryogenic.game.launch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UserJavaArgsTest {
    private fun check(text: String, args: List<String>, ignored: List<String>) = UserJavaArgs.parse(text).let { assertEquals(text, args, it.args); assertEquals(text, ignored, it.ignored) }

    /** O caso real: só "ad" escrito no campo, e o Java procurava a classe "ad" em vez do jogo. */
    @Test
    fun aStrayWordDoesNotBecomeTheMainClass() {
        check("ad", emptyList(), listOf("ad"))
        check("-Xss2M ad -XX:+UseZGC", listOf("-Xss2M", "-XX:+UseZGC"), listOf("ad"))
        check("- -- jogo.jar", emptyList(), listOf("-", "--", "jogo.jar"))
    }

    @Test
    fun validArgumentsGoThroughUntouched() {
        val all = "-XX:+UseG1GC -XX:MaxGCPauseMillis=50 -Xmx3G -Dfoo=bar -javaagent:/sdcard/a.jar=x -ea -server --enable-preview --add-opens=java.base/java.lang=ALL-UNNAMED"
        check(all, all.split(" "), emptyList())
        check("  ", emptyList(), emptyList())
        check("\"-Dnome=com espaco\" -Xint", listOf("-Dnome=com espaco", "-Xint"), emptyList())
    }

    @Test
    fun optionsKeepTheirValue() {
        check("--add-opens java.base/java.lang=ALL-UNNAMED -Xint", listOf("--add-opens", "java.base/java.lang=ALL-UNNAMED", "-Xint"), emptyList())
        check("-cp a.jar:b.jar --add-modules ALL-SYSTEM", listOf("-cp", "a.jar:b.jar", "--add-modules", "ALL-SYSTEM"), emptyList())
        //sem o valor, ela engoliria o próximo argumento
        check("--add-opens -Xint", listOf("-Xint"), listOf("--add-opens")); check("-Xint -cp", listOf("-Xint"), listOf("-cp"))
    }

    @Test
    fun whatWouldOpenSomethingElseIsIgnored() {
        check("-jar outro.jar -Xint", listOf("-Xint"), listOf("-jar", "outro.jar"))
        check("-m a/b --module=a/b -version --help -X", emptyList(), listOf("-m", "a/b", "--module=a/b", "-version", "--help", "-X"))
        assertTrue(UserJavaArgs.parse("-Xmx1G").ignored.isEmpty())
    }
}
