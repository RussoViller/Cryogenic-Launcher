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

package com.russoviller.cryogenic.ui.preview

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.ui.components.CryoNavEntry
import com.russoviller.cryogenic.ui.components.CryoSidebar
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w700dp-h430dp-land-xhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class SidebarPreviewRender {
    @get:Rule
    val rule = createComposeRule()

    private val icons = listOf(R.drawable.ic_home_filled, R.drawable.ic_videogame_asset_outlined, R.drawable.ic_download_2_filled, R.drawable.ic_settings_filled, R.drawable.ic_cryo_stream, R.drawable.ic_cmenu_map, R.drawable.ic_cryo_chunks, R.drawable.ic_extension_outlined)
    private val names = listOf("Início", "Versões", "Download", "Configs", "Live TikTok", "ChunkBase", "DelChunk", "CryoMods")

    /** sete botões inteiros à vista na altura do celular dele; o oitavo só rolando, e a tela de um botão escondido traz ele para a vista */
    @Test
    @Config(qualifiers = "w880dp-h406dp-land-xhdpi")
    fun sevenInView() {
        var at by androidx.compose.runtime.mutableIntStateOf(0)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Row(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFB7E08A), Color(0xFF6F9F4A)))), horizontalArrangement = Arrangement.SpaceBetween) {
                    CryoSidebar(entries = names.mapIndexed { i, l -> CryoNavEntry(painterResource(icons[i]), l, i == at) { at = i } }, footer = "r2.2.0")
                    CryoSidebar(entries = names.mapIndexed { i, l -> CryoNavEntry(painterResource(icons[i]), l, i == at) { at = i } } + (1..4).map { CryoNavEntry(painterResource(R.drawable.ic_extension_outlined), "Mod $it", false) {} }, footer = "r2.2.0", onRight = true)
                }
            }
        }
        fun settle() = repeat(8) { rule.mainClock.advanceTimeBy(150L); rule.waitForIdle() }
        settle(); save("sidebar_1.png")
        for (n in names.take(7)) rule.onAllNodesWithText(n)[0].assertIsDisplayed()
        rule.onAllNodesWithText("CryoMods")[0].assertIsNotDisplayed()
        val last = rule.onAllNodesWithText("DelChunk", useUnmergedTree = false)[0].fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue("o sétimo botão tem que caber inteiro: $last", last.bottom <= rule.onRoot().fetchSemanticsNode().boundsInRoot.bottom - 2f)
        at = 7; settle(); save("sidebar_2.png"); rule.onAllNodesWithText("CryoMods")[0].assertIsDisplayed()
        at = 0; settle(); rule.onAllNodesWithText("Início")[0].assertIsDisplayed()
    }

    /** a marca, os botões de verdade e a placa acesa andando de um para o outro, sobre um wallpaper claro */
    @Test
    fun newPlates() {
        var at by androidx.compose.runtime.mutableIntStateOf(0)
        val looks = listOf(listOf(0xFFB6FF4A, 0xFF9BFF2E, 0xFF7DFFC0, 0xFFF1FFE0, 0xFF10190A, 0xFF22341A), listOf(0xFF7C7AE6, 0xFFB5B3FE, 0xFFDEADFF, 0xFFE9E8FF, 0xFF050516, 0xFF12123E), listOf(0xFF4FB4FF, 0xFF9BE8FF, 0xFF8FFFE9, 0xFFE8F8FF, 0xFF06121F, 0xFF10304E))
        fun look(i: Int) { val c = looks[i].map { Color(it) }; com.russoviller.cryogenic.ui.components.CryoTheme.spec = com.russoviller.cryogenic.ui.components.CryoTheme.spec.copy(iceSoft = c[0], ice = c[1], aurora = c[2], frost = c[3], deep = c[4], navy = c[5]) }
        rule.mainClock.autoAdvance = false; look(0)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Row(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFFFC94A), Color(0xFFF6F3EE), Color(0xFF9CCB8A), Color(0xFFFFFFFF)))), horizontalArrangement = Arrangement.SpaceBetween) {
                    @androidx.compose.runtime.Composable fun bar(right: Boolean, on: Int) {
                        CryoSidebar(entries = names.mapIndexed { i, l -> CryoNavEntry(painterResource(icons[i]), l, i == on) { at = i } }, footer = "r2.1.0", onRight = right)
                    }
                    bar(false, at); bar(true, 2)
                }
            }
        }
        repeat(6) { rule.mainClock.advanceTimeBy(200L); rule.waitForIdle() }; save("plates_1.png")
        rule.onAllNodesWithText("Configs", useUnmergedTree = true)[0].performClick(); org.junit.Assert.assertEquals(3, at)
        rule.mainClock.advanceTimeBy(150L); rule.waitForIdle(); save("plates_2.png"); repeat(8) { rule.mainClock.advanceTimeBy(200L); rule.waitForIdle() }; save("plates_3.png")
        look(1); repeat(3) { rule.mainClock.advanceTimeBy(200L); rule.waitForIdle() }; save("plates_4.png")
        com.russoviller.cryogenic.setting.AllSettings.cryoInterface2.save(true); look(2); repeat(5) { rule.mainClock.advanceTimeBy(200L); rule.waitForIdle() }; save("plates_5.png")
        com.russoviller.cryogenic.setting.AllSettings.cryoInterface2.save(false)
    }

    private fun save(name: String) {
        System.getProperty("cryo.previewDir")?.let { File(it).apply { mkdirs() } }?.let { d ->
            val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
            File(d, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
