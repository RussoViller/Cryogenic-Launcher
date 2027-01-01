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

import com.russoviller.cryogenic.utils.string.splitPreservingQuotes

/**
 * Os argumentos Java que a pessoa escreveu. O Java toma por classe principal a primeira palavra que não é uma opção: um "ad" digitado sem
 * querer fazia ele procurar uma classe com esse nome, e o jogo não abria. [ignored] = o que não pode ir para a linha de comando.
 */
class UserJavaArgs private constructor(val args: List<String>, val ignored: List<String>) {
    companion object {
        /** opções que levam o valor na palavra seguinte */
        private val WITH_VALUE = setOf(
            "-cp", "-classpath", "--class-path", "-p", "--module-path", "--upgrade-module-path", "--add-modules", "--limit-modules", "--enable-native-access",
            "--add-opens", "--add-exports", "--add-reads", "--patch-module"
        )
        /** trocam o que vai ser aberto no lugar do jogo */
        private val OTHER_MAIN = setOf("-jar", "-m", "--module")
        /** só mostram uma informação e fecham o Java */
        private val ONLY_INFO = setOf("-version", "--version", "-fullversion", "--full-version", "-h", "-?", "-help", "--help", "-X", "--help-extra", "--list-modules", "--validate-modules", "--dry-run")

        fun parse(text: String): UserJavaArgs {
            val words = text.splitPreservingQuotes(); val args = ArrayList<String>(); val ignored = ArrayList<String>(); var i = 0
            while (i < words.size) {
                val word = words[i++]
                val value = words.getOrNull(i)?.takeIf { !it.startsWith("-") }
                when {
                    !word.startsWith("-") || word.trim('-').isEmpty() || word in ONLY_INFO || word.startsWith("--module=") -> ignored += word
                    word in OTHER_MAIN -> { ignored += word; if (value != null) { ignored += value; i++ } }
                    word in WITH_VALUE -> if (value != null) { args += word; args += value; i++ } else ignored += word
                    else -> args += word
                }
            }
            return UserJavaArgs(args, ignored)
        }
    }
}
