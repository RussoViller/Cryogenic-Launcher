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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.russoviller.cryogenic.live.LiveClient
import com.russoviller.cryogenic.live.LiveStatus
import com.russoviller.cryogenic.streamer.StreamExtrasStore
import com.russoviller.cryogenic.streamer.StreamFormatEditor
import com.russoviller.cryogenic.streamer.StreamFormatEditorHost
import com.russoviller.cryogenic.streamer.StreamOverlayStore
import com.russoviller.cryogenic.live.LiveConfig
import com.russoviller.cryogenic.live.LiveConfigStore
import com.russoviller.cryogenic.live.LiveScreen
import com.russoviller.cryogenic.streamer.StreamEditMode
import com.russoviller.cryogenic.streamer.StreamExtrasEditor
import com.russoviller.cryogenic.streamer.StreamExtrasLayer
import com.russoviller.cryogenic.streamer.Studio
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** r2.1.2: mover e dar zoom na tela do jogo, e puxar os overlays para fora da tela. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w900dp-h400dp-land-xhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class R212GameScreen {
    @get:Rule
    val rule = createComposeRule()
    private var scene by mutableStateOf(1)

    private fun save(name: String) {
        System.getProperty("cryo.previewDir")?.let { File(it).apply { mkdirs() } }?.let { d ->
            val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
            File(d, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    private fun settle(n: Int = 3) { repeat(n) { rule.mainClock.advanceTimeBy(400L); rule.waitForIdle(); Thread.sleep(60) } }
    private fun drag(from: Offset, by: Offset, steps: Int = 10) { rule.onRoot().performTouchInput { down(from); repeat(steps) { moveBy(by / steps.toFloat()) }; up() }; settle() }

    private fun frame(name: String, w: Int, h: Int, color: Int): String {
        val f = File(RuntimeEnvironment.getApplication().filesDir, name)
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(color); f.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) } }
        return f.absolutePath
    }

    @Test
    fun gameScreen() {
        assumeTrue(System.getProperty("cryo.previewDir") != null)
        val app = RuntimeEnvironment.getApplication()
        StreamOverlayStore.ensureLoaded(); StreamExtrasStore.ensureLoaded(); StreamFormatEditor.close(); LiveConfigStore.update(app) { LiveConfig() }
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, true, emptyList())
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize().background(Color(0xFF22384A))) {
                    if (scene == 1) StreamFormatEditorHost(Modifier.fillMaxSize())
                    else { StreamExtrasLayer(Modifier.fillMaxSize()); StreamExtrasEditor(Modifier.fillMaxSize()) }
                }
            }
        }
        //em pé, como na live da pessoa: a barra da janela em cima e uma peça do lado
        val bar = frame("bar.png", 900, 60, 0xFF1020C0.toInt()); val side = frame("side.png", 60, 400, 0xFFB9A2FF.toInt())
        StreamExtrasStore.updateImage(0) { it.copy(file = bar, imgW = 900, imgH = 60, tx = 0f, ty = 0.33f, tw = 1f) }
        StreamExtrasStore.updateImage(1) { it.copy(file = side, imgW = 60, imgH = 400, tx = 0.9f, ty = 0.37f, tw = 0.14f, tfront = true) }
        StreamExtrasStore.updateText(0) { it.copy(text = "Deixa o like!", enabled = true) }
        StreamFormatEditor.edit(true); Studio.tab = Studio.GAME; settle(5); save("gs_tall_home.png")
        val size = rule.onRoot().fetchSemanticsNode().size; val density = 2f
        val mid = videoMiddle(size.width, density, tall = true)
        drag(mid, Offset(-60f, 40f)); save("gs_tall_moved.png")
        val moved = LiveConfig.load(app).tallScreen; assertTrue("$moved", moved.x < 0.45f && moved.y > 0.51f); assertTrue(LiveConfig.load(app).wideScreen.still)
        //encher a live e voltar ao original
        rule.onNodeWithText("Encher a live").performClick(); settle(); save("gs_tall_fill.png"); assertTrue(LiveConfig.load(app).tallScreen.zoom > 3f)
        rule.onNodeWithText("Original").performClick(); settle(); assertTrue(LiveConfig.load(app).tallScreen.still)
        LiveConfigStore.update(app) { it.withScreen(true, LiveScreen(0.92f, 0.46f, 0.5f)) }; Studio.tab = 1; Studio.image = 1; settle(5); save("gs_tall_side.png")
        //a peça do lado para fora da borda direita
        val at = StreamExtrasStore.images[1]; drag(Offset(mid.x + (at.tx + 0.05f - 0.5f) * videoWidth(density), mid.y), Offset(28f, 0f)); save("gs_tall_side_out.png")
        assertTrue("${StreamExtrasStore.images[1].tx}", StreamExtrasStore.images[1].let { it.tx > 0.92f && it.tx + it.tw > 1.02f })
        //deitada
        LiveConfigStore.update(app) { it.withScreen(false, LiveScreen(0.8f, 0.42f, 0.5f)) }
        StreamExtrasStore.updateImage(0) { it.copy(x = 0.1f, y = 0.05f, w = 0.6f) }; StreamExtrasStore.updateImage(1) { it.copy(liveOnly = true, x = 0.9f, y = -0.1f, w = 0.15f) }
        StreamFormatEditor.edit(false); Studio.tab = Studio.GAME; settle(5); save("gs_wide.png")
        Studio.tab = 2; settle(); save("gs_wide_text.png")
        StreamFormatEditor.close(); assertTrue(Studio.tab != Studio.GAME)
        //no jogo, em tela cheia: a imagem sai pela borda e a alça continua à vista
        StreamExtrasStore.updateImage(0) { it.copy(x = 0.7f, y = 0.4f, w = 0.3f) }; StreamExtrasStore.updateImage(1) { it.copy(enabled = false) }
        StreamExtrasStore.editing = StreamEditMode.IMAGES; scene = 2; settle(); save("gs_game_before.png")
        drag(Offset(size.width * 0.85f, size.height * 0.42f), Offset(size.width * 0.18f, 0f), 30); save("gs_game_out.png")
        assertTrue("${StreamExtrasStore.images[0].x}", StreamExtrasStore.images[0].x > 0.84f)
        drag(Offset(size.width * 0.06f, 30f), Offset(-size.width * 0.02f, 0f), 4)
        StreamExtrasStore.editing = null
        LiveConfigStore.update(app) { LiveConfig() }
    }

    /** as colunas do editor: 172 e 288 dp, com 12 entre elas e nas bordas */
    private fun videoMiddle(width: Int, density: Float, tall: Boolean): Offset {
        val l = (12 + 172 + 12) * density; val r = width - (12 + 288 + 12) * density
        val room = rule.onRoot().fetchSemanticsNode().size.height
        return Offset((l + r) / 2f, room / 2f + 26f * density)
    }
    private fun videoWidth(density: Float) = 320f * density * 9f / 16f
}
