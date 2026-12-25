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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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

    @Test
    fun pages() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Row(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFB7E08A), Color(0xFF6F9F4A)))), horizontalArrangement = Arrangement.SpaceBetween) {
                    val icon = painterResource(R.drawable.ic_home_filled)
                    val main = listOf("Início", "Versões", "Download", "Contas", "Configs").mapIndexed { i, l -> CryoNavEntry(icon, l, i == 0) {} }
                    val more = (1..8).map { CryoNavEntry(painterResource(R.drawable.ic_extension_outlined), "Mod $it", false) {} }
                    CryoSidebar(entries = main, bottomEntries = listOf(CryoNavEntry(icon, "Página Web", false) {}), footer = "r1.8.0", moreEntries = more)
                    CryoSidebar(entries = main, bottomEntries = emptyList(), footer = "r1.8.0", moreEntries = more, onRight = true)
                }
            }
        }
        repeat(4) { rule.mainClock.advanceTimeBy(300L); rule.waitForIdle() }
        org.junit.Assert.assertEquals(2, rule.onAllNodesWithText("3", useUnmergedTree = true).fetchSemanticsNodes().size)
        save("sidebar_p1.png")
        rule.onAllNodesWithText("2", useUnmergedTree = true)[0].performClick()
        repeat(4) { rule.mainClock.advanceTimeBy(300L); rule.waitForIdle() }
        rule.onNodeWithText("Mod 1").assertExists()
        save("sidebar_p2.png")
    }

    private fun save(name: String) {
        System.getProperty("cryo.previewDir")?.let { File(it).apply { mkdirs() } }?.let { d ->
            val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
            File(d, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
