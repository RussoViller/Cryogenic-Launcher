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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.res.painterResource
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.ui.components.CryoNavEntry
import com.russoviller.cryogenic.ui.components.CryoSidebar
import com.russoviller.cryogenic.ui.screens.NormalNavKey
import org.junit.After
import org.junit.Assert.assertEquals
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

/** O Launcher no celular: barra lateral, barra de cima e tela inicial. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w894dp-h413dp-land-xhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class R220PhoneHome {
    @get:Rule val rule = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()
    private val went = ArrayList<String>(); private val atHome = mutableStateOf(true)

    @Before fun start() {
        PathManager.DIR_FILES_PRIVATE = tmp.newFolder("files"); PathManager.DIR_CACHE = tmp.newFolder("cache")
        PathManager.DIR_BACKGROUND = File(PathManager.DIR_FILES_PRIVATE, "background").apply { mkdirs() }
        PathManager.FILE_LAUNCHER_BACKGROUND = File(PathManager.DIR_BACKGROUND, "background01.file")
    }
    @After fun stop() { CryoIdleMode.active = false; AllSettings.cryoInterface2.save(false) }

    @Composable private fun entry(icon: Int, name: String, on: Boolean = false) = CryoNavEntry(painterResource(icon), name, on, onClick = go(name))
    private fun go(name: String): () -> Unit = { went += name }
    private fun actions() = CryoHomeActions(
        {}, go("contas"), go("versões"), {}, go("download"), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, go("arquivos"), go("site"),
        openChunkEraser = go("delchunk"), openChunkBase = go("chunkbase"), openTikTokLive = go("live"), openCryoMods = go("cryomods")
    )

    @Composable private fun Launcher() = MaterialTheme(colorScheme = darkColorScheme()) {
        Box(Modifier.fillMaxSize()) {
            //o simulador não compila a lente do vidro: no Liquid Glass a prévia usa um fundo simples
            if (AllSettings.cryoInterface2.getValue()) Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF123A6B), Color(0xFF7FD0FF), Color(0xFF2A3FB0))))) else CryoWallpaper(Modifier.fillMaxSize(), backdrop = true)
            Row(Modifier.fillMaxSize()) {
                if (!CryoIdleMode.active) CryoSidebar(
                    entries = listOf(entry(R.drawable.ic_home_filled, "Início", atHome.value), entry(R.drawable.ic_videogame_asset_outlined, "Versões"), entry(R.drawable.ic_download_2_filled, "Download"), entry(R.drawable.ic_cmenu_map, "ChunkBase"), entry(R.drawable.ic_settings_filled, "Configs")),
                    bottomEntries = listOf(entry(R.drawable.ic_public, "Página Web"), entry(R.drawable.ic_favorite_filled, "Doação"), entry(R.drawable.ic_extension_outlined, "CryoMods")),
                    moreEntries = listOf(entry(R.drawable.ic_cryo_stream, "Live TikTok", !atHome.value), entry(R.drawable.ic_cryo_chunks, "DelChunk")), footer = "r2.2.0"
                )
                Column(Modifier.fillMaxHeight().weight(1f)) {
                PhoneTopBar(
                    screen = if (atHome.value) null else NormalNavKey.TikTokLive, atHome = atHome.value, idle = CryoIdleMode.active, onScreenBack = go("voltar"), onFiles = go("arquivos"),
                    onToggleIdle = { CryoIdleMode.active = false }, companion = { CompanionTopButton(false, go("hyoka")) }
                )
                CryoHome(isVisible = true, actions = actions(), modifier = Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
    private fun settle(ms: Long = 1500) { repeat(6) { rule.mainClock.advanceTimeBy(ms / 6); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(40) }; rule.waitForIdle() }
    private fun save(name: String) = System.getProperty("cryo.previewDir")?.let { File(it).apply { mkdirs() } }?.let { d -> File(d, "tela_$name.png").outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } }
    private fun up(by: Float = 60f) = rule.onRoot().performTouchInput { down(Offset(width * 0.97f, height * 0.9f)); repeat(20) { moveBy(Offset(0f, -by)); advanceEventTime(16) }; up() }

    @Test fun homeWithTheSidebar() {
        rule.mainClock.autoAdvance = false; rule.setContent { Launcher() }; settle(1800); save("inicio")
        //na tela inicial não há para onde voltar
        rule.onNodeWithContentDescription("Voltar", useUnmergedTree = true).performClick(); assertEquals(emptyList<String>(), went.toList())
        rule.onNodeWithText("Arquivos").assertIsDisplayed().performClick(); rule.onNodeWithText("ChunkBase").assertIsDisplayed().performClick()
        assertEquals(listOf("arquivos", "ChunkBase"), went.toList()); went.clear()
        //a segunda página da barra, pela seta e pelo ponto
        rule.onNodeWithText("2", useUnmergedTree = true).assertDoesNotExist(); rule.onNodeWithContentDescription("2").performClick(); settle(900); save("pagina2"); rule.onNodeWithText("Live TikTok").assertIsDisplayed().performClick(); assertEquals(listOf("Live TikTok"), went.toList())
    }

    /** os cartões que saem da tela continuam montados: o vídeo do 16:9 não é refeito a cada rolagem (ele voltava preto) */
    @Test fun theWallpaperCardsSurviveScrolling() {
        rule.mainClock.autoAdvance = false; rule.setContent { Launcher() }; settle(1800)
        val hero = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>().getString(R.string.cryo_hero_wallpaper_title); val before = rule.onAllNodesWithContentDescription(hero, substring = true).fetchSemanticsNodes().map { it.id }; assertTrue("$before", before.isNotEmpty())
        up(); settle(); save("inicio_baixo"); assertEquals(before, rule.onAllNodesWithContentDescription(hero, substring = true).fetchSemanticsNodes().map { it.id })
    }

    @Test fun anotherScreen() {
        val owner = object : androidx.activity.OnBackPressedDispatcherOwner, androidx.lifecycle.LifecycleOwner { override val lifecycle = androidx.lifecycle.LifecycleRegistry.createUnsafe(this); override val onBackPressedDispatcher = androidx.activity.OnBackPressedDispatcher { went += "voltar" } }
        rule.mainClock.autoAdvance = false; rule.setContent { androidx.compose.runtime.CompositionLocalProvider(androidx.activity.compose.LocalOnBackPressedDispatcherOwner provides owner) { Launcher() } }; settle(1800)
        atHome.value = false; settle(); save("outra_tela"); rule.onNodeWithContentDescription("Voltar", useUnmergedTree = true).performClick(); assertEquals(listOf("voltar"), went.toList())
    }

    @Test fun liquidGlassInTheSettings() {
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { Box(Modifier.fillMaxSize().background(Color(0xFF17305A)).padding(16.dp)) { LiquidGlassBlock() } } }
        rule.waitForIdle(); save("liquid_ajustes"); rule.onNodeWithText("Liquid Glass").performClick(); rule.waitForIdle(); rule.onNodeWithText("Onda ao ligar").assertExists(); rule.onNodeWithText("Ignorar cutscene").assertDoesNotExist()
    }

    @Test fun liquidAndResting() {
        AllSettings.cryoInterface2.save(true)
        rule.mainClock.autoAdvance = false; rule.setContent { Launcher() }; settle(1800); save("vidro"); up(22f); settle(); save("vidro_ferramentas")
        CryoIdleMode.active = true; settle(1800); save("descanso")
    }
}
