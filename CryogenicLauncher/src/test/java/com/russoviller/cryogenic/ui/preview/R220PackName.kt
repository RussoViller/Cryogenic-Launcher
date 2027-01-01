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
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.russoviller.cryogenic.game.path.getVersionsHome
import com.russoviller.cryogenic.game.version.installed.VersionsManager
import com.russoviller.cryogenic.path.PathManager
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.ui.screens.content.download.ModpackVersionNameDialog
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** O nome do modpack antes de instalar: Instalar funciona com um toque, mesmo quando já existe uma versão com o mesmo nome. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w900dp-h420dp-land-xhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class R220PackName {
    @get:Rule val rule = createComposeRule()
    @After fun reset() { AllSettings.cryoInterface2.save(false) }

    private fun settle(ms: Long = 900L) = repeat((ms / 60).toInt()) { rule.mainClock.advanceTimeBy(60L); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
    private fun shot(name: String) {
        val view = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
        val b = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { val c = android.graphics.Canvas(it); c.drawColor(0xFF2B3A4E.toInt()); view.draw(c) }
        System.getProperty("cryo.previewDir")?.let { d -> File(d).mkdirs(); File(d, "pk_$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    private fun open(name: String, liquid: Boolean, done: (String) -> Unit) {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        app.applicationInfo.nativeLibraryDir = app.filesDir.absolutePath; PathManager.refreshPaths(app); AllSettings.cryoInterface2.save(liquid)
        for (n in listOf("Zalith Optimized 1.21.1", "Zalith Optimized 1.21.1 (2)")) File(getVersionsHome(), "$n/$n.json").apply { parentFile!!.mkdirs(); writeText("{}") }
        val wall = File("/tmp/wall_claro.jpg").takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }?.asImageBitmap()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize().background(Color.White)) {
                    if (wall != null) Image(wall, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    ModpackVersionNameDialog(name, done, {}, game = "1.21.1", loader = "Fabric")
                }
            }
        }
        settle()
    }

    @Test fun aNameThatExistsBecomesAFreeOne() {
        var chosen = ""; open("Zalith Optimized 1.21.1", liquid = false) { chosen = it }
        assertEquals("Zalith Optimized 1.21.1 (3)", VersionsManager.freeName("Zalith Optimized 1.21.1")); shot("repetido")
        rule.onNodeWithText("Instalar").performClick(); settle(); assertEquals("Zalith Optimized 1.21.1 (3)", chosen)
        //voltou para o nome repetido: o botão trava e a sugestão resolve com um toque
        rule.onNode(hasSetTextAction()).performTextReplacement("Zalith Optimized 1.21.1"); settle(); shot("erro"); chosen = ""
        rule.onNodeWithText("Instalar").assertIsNotEnabled()
        rule.onNodeWithText("Usar “Zalith Optimized 1.21.1 (3)”").performClick(); settle(); rule.onNodeWithText("Instalar").performClick(); settle(); assertEquals("Zalith Optimized 1.21.1 (3)", chosen)
    }

    @Test fun aNewNameGoesStraight() {
        var chosen = ""; open("Zalith Optimized 26.4", liquid = true) { chosen = it }; shot("novo")
        rule.onNodeWithText("Instalar").performClick(); settle(); assertEquals("Zalith Optimized 26.4", chosen)
    }
}
