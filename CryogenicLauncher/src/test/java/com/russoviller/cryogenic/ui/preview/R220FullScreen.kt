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
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.russoviller.cryogenic.path.PathManager
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.ui.components.CryoIdleMode
import com.russoviller.cryogenic.ui.components.CryoWallpaper
import com.russoviller.cryogenic.ui.screens.content.home.CryoHome
import com.russoviller.cryogenic.ui.screens.content.home.CryoHomeActions
import com.russoviller.cryogenic.ui.screens.content.settings.LiquidGlassBlock
import com.russoviller.cryogenic.ui.screens.main.CompanionTopButton
import com.russoviller.cryogenic.ui.screens.main.PhoneTopBar
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** O celular sem barra lateral: a barra de cima, as ferramentas na tela inicial e a largura toda para as telas. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w894dp-h413dp-land-xhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class R220FullScreen {
    @get:Rule val rule = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()
    private val went = ArrayList<String>(); private val atHome = mutableStateOf(true)

    @Before fun start() {
        PathManager.DIR_FILES_PRIVATE = tmp.newFolder("files"); PathManager.DIR_CACHE = tmp.newFolder("cache")
        PathManager.DIR_BACKGROUND = File(PathManager.DIR_FILES_PRIVATE, "background").apply { mkdirs() }
        PathManager.FILE_LAUNCHER_BACKGROUND = File(PathManager.DIR_BACKGROUND, "background01.file")
    }
    @After fun stop() { CryoIdleMode.active = false; AllSettings.cryoInterface2.save(false) }

    private fun go(name: String): () -> Unit = { went += name }
    private fun actions() = CryoHomeActions(
        {}, go("contas"), go("versões"), {}, go("download"), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, go("arquivos"), go("site"),
        openChunkEraser = go("delchunk"), openChunkBase = go("chunkbase"), openTikTokLive = go("live"), openCryoMods = go("cryomods"), openDonation = go("doação")
    )

    @Composable private fun Launcher() = MaterialTheme(colorScheme = darkColorScheme()) {
        Box(Modifier.fillMaxSize()) {
            //o simulador não compila a lente do vidro: no Liquid Glass a prévia usa um fundo simples
            if (AllSettings.cryoInterface2.getValue()) Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF123A6B), Color(0xFF7FD0FF), Color(0xFF2A3FB0))))) else CryoWallpaper(Modifier.fillMaxSize(), backdrop = true)
            Column(Modifier.fillMaxSize()) {
                PhoneTopBar(
                    atHome = atHome.value, inSettings = false, idle = CryoIdleMode.active, onScreenBack = go("voltar"), onHome = go("casinha"), onSettings = go("configs"), onFiles = go("arquivos"),
                    onToggleIdle = { CryoIdleMode.active = false }, companion = { CompanionTopButton(false, go("hyoka")) }
                )
                CryoHome(isVisible = true, actions = actions(), modifier = Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
    private fun settle(ms: Long = 1500) { repeat(6) { rule.mainClock.advanceTimeBy(ms / 6); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(40) }; rule.waitForIdle() }
    private fun save(name: String) = System.getProperty("cryo.previewDir")?.let { File(it).apply { mkdirs() } }?.let { d -> File(d, "tela_$name.png").outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } }
    private fun up(by: Float = 60f) = rule.onRoot().performTouchInput { down(Offset(width * 0.97f, height * 0.9f)); repeat(20) { moveBy(Offset(0f, -by)); advanceEventTime(16) }; up() }

    @Test fun everythingIsOnTheHomeScreen() {
        rule.mainClock.autoAdvance = false; rule.setContent { Launcher() }; settle(1800); save("inicio")
        //a casinha só existe fora da tela inicial
        assertEquals(0, rule.onAllNodesWithContentDescription("Início").fetchSemanticsNodes().size)
        for (n in listOf("Configs", "Arquivos")) rule.onNodeWithContentDescription(n).assertIsDisplayed().performClick()
        assertEquals(listOf("configs", "arquivos"), went.toList()); went.clear()
        up(22f); settle(); save("ferramentas")
        for (n in listOf("Versões", "Download", "Live TikTok", "DelChunk", "ChunkBase", "CryoMods", "Página Web", "Doação")) rule.onNodeWithText(n).assertIsDisplayed().performClick()
        assertEquals(listOf("versões", "download", "live", "delchunk", "chunkbase", "cryomods", "site", "doação"), went.toList())
        up(); settle(); save("inicio_baixo")
    }

    @Test fun theLittleHouseBringsBackHome() {
        rule.mainClock.autoAdvance = false; rule.setContent { Launcher() }; settle(1800)
        atHome.value = false; settle(); save("outra_tela"); rule.onNodeWithContentDescription("Início").assertIsDisplayed().performClick(); assertEquals(listOf("casinha"), went.toList())
    }

    /** o Liquid Glass liga e desliga só pela chave das Configurações, na hora */
    @Test fun liquidGlassIsASwitchInTheSettings() {
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { Box(Modifier.fillMaxSize().background(Color(0xFF17305A)).padding(16.dp)) { LiquidGlassBlock() } } }
        rule.waitForIdle(); save("chave_desligada"); rule.onNodeWithText("Liquid Glass").performClick(); rule.waitForIdle(); assertTrue(AllSettings.cryoInterface2.getValue()); save("chave_ligada")
        rule.onNodeWithText("Liquid Glass").performClick(); rule.waitForIdle(); assertFalse(AllSettings.cryoInterface2.getValue())
    }

    @Test fun liquidAndResting() {
        AllSettings.cryoInterface2.save(true)
        rule.mainClock.autoAdvance = false; rule.setContent { Launcher() }; settle(1800); save("vidro"); up(22f); settle(); save("vidro_ferramentas")
        CryoIdleMode.active = true; settle(1800); save("descanso")
    }
}
