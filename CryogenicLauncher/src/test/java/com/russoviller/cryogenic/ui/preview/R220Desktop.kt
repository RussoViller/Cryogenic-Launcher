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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.path.PathManager
import com.russoviller.cryogenic.ui.base.AbstractAppCompatActivity
import com.russoviller.cryogenic.ui.base.DesktopMode
import com.russoviller.cryogenic.ui.components.CryoIdleMode
import com.russoviller.cryogenic.ui.components.CryoNavEntry
import com.russoviller.cryogenic.ui.components.CryoSidebar
import com.russoviller.cryogenic.ui.components.CryoWallpaper
import com.russoviller.cryogenic.ui.screens.content.home.CryoHome
import com.russoviller.cryogenic.ui.screens.content.home.CryoHomeActions
import com.russoviller.cryogenic.ui.screens.main.DesktopTopBar
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** O modo desktop (DeX): o tamanho das telas e a tela inicial com o desenho do Launcher de PC. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w1920dp-h1080dp-land-desk-mdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class R220Desktop {
    @get:Rule val rule = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()

    class Screen : AbstractAppCompatActivity() {
        override fun onCreate(savedInstanceState: android.os.Bundle?) { setTheme(androidx.appcompat.R.style.Theme_AppCompat); super.onCreate(savedInstanceState) }
    }
    class Game : AbstractAppCompatActivity() {
        override val growsOnDesktop get() = false
        override fun onCreate(savedInstanceState: android.os.Bundle?) { setTheme(androidx.appcompat.R.style.Theme_AppCompat); super.onCreate(savedInstanceState) }
    }

    @Before fun start() {
        PathManager.DIR_FILES_PRIVATE = tmp.newFolder("files"); PathManager.DIR_CACHE = tmp.newFolder("cache")
        PathManager.DIR_BACKGROUND = File(PathManager.DIR_FILES_PRIVATE, "background").apply { mkdirs() }
        PathManager.FILE_LAUNCHER_BACKGROUND = File(PathManager.DIR_BACKGROUND, "background01.file")
    }
    @After fun stop() { DesktopMode.active = false; CryoIdleMode.active = false }

    @Test fun aMonitorUsesTheSizeOfThePcLauncher() {
        val screen = Robolectric.buildActivity(Screen::class.java).create().get()
        assertEquals(1920f / 1180f, screen.resources.displayMetrics.density, 0.02f); assertTrue(DesktopMode.active)
        //as outras janelas da tela (menus e diálogos) usam os mesmos recursos
        assertEquals(screen.resources.displayMetrics.density, android.app.Dialog(screen).context.resources.displayMetrics.density, 0.001f)
        assertEquals("pt", screen.resources.configuration.locales[0].language)
        DesktopMode.active = false
        assertEquals("a tela do jogo não muda", 1f, Robolectric.buildActivity(Game::class.java).create().get().resources.displayMetrics.density, 0f); assertFalse(DesktopMode.active)
    }

    @Test @Config(qualifiers = "pt-rBR-w894dp-h413dp-land-xhdpi") fun aPhoneIsLeftAlone() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>()
        assertNull(DesktopMode.scaleOf(app))
    }

    @Test fun sizes() {
        assertEquals(1f, DesktopMode.scaleFor(1000, 600), 0f); assertEquals(1.627f, DesktopMode.scaleFor(1920, 1080), 0.01f); assertEquals(2.2f, DesktopMode.scaleFor(3840, 2160), 0f)
        assertTrue(DesktopMode.fits(1280, 720)); assertFalse("janela estreita fica com o desenho do celular", DesktopMode.fits(600, 900)); assertFalse(DesktopMode.fits(700, 400))
    }

    private val none: () -> Unit = {}
    private fun actions() = CryoHomeActions({}, none, none, {}, none, none, none, none, none, none, none, none, none, none, none, none, none, none, none, none)

    @Composable private fun Launcher() = MaterialTheme(colorScheme = darkColorScheme()) {
        CompositionLocalProvider(LocalDensity provides Density(DesktopMode.scaleFor(1920, 1080))) {
            Box(Modifier.fillMaxSize()) {
                CryoWallpaper(Modifier.fillMaxSize(), backdrop = true)
                Row(Modifier.fillMaxSize()) {
                    val names = listOf("Início" to R.drawable.ic_home_filled, "Versões" to R.drawable.ic_videogame_asset_outlined, "Download" to R.drawable.ic_download_2_filled, "Contas" to R.drawable.ic_person_outlined, "Configs" to R.drawable.ic_settings_filled)
                    val low = listOf("Página Web" to R.drawable.ic_public, "Doação" to R.drawable.ic_favorite_filled, "CryoMods" to R.drawable.ic_extension_outlined)
                    if (!CryoIdleMode.active) CryoSidebar(names.mapIndexed { i, (l, ic) -> CryoNavEntry(painterResource(ic), l, i == 0) {} }, low.map { (l, ic) -> CryoNavEntry(painterResource(ic), l, false) {} }, "r2.2.0", moreEntries = low.map { (l, ic) -> CryoNavEntry(painterResource(ic), l, false) {} })
                    Column(Modifier.weight(1f)) {
                        DesktopTopBar(null, true, CryoIdleMode.active, none, none, none, none, false) { }
                        CryoHome(isVisible = true, actions = actions(), modifier = Modifier.fillMaxWidth().weight(1f))
                    }
                }
            }
        }
    }
    private fun settle(ms: Long = 1200) { repeat(6) { rule.mainClock.advanceTimeBy(ms / 6); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(40) }; rule.waitForIdle() }
    private fun save(name: String) = System.getProperty("cryo.previewDir")?.let { File(it).apply { mkdirs() } }?.let { d -> File(d, "dex_$name.png").outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } }

    @Test fun homeLikeThePc() {
        DesktopMode.active = true; rule.mainClock.autoAdvance = false
        rule.setContent { Launcher() }; settle(1800); save("inicio")
        rule.onRoot().performTouchInput { down(Offset(width * 0.5f, height * 0.9f)); repeat(20) { moveBy(Offset(0f, -60f)); advanceEventTime(16) }; up() }; settle(1800); save("inicio_baixo")
        CryoIdleMode.active = true; settle(1800); save("descanso")
    }
}
