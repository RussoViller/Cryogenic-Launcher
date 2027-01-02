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

import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import org.junit.Assert.assertTrue
import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.russoviller.cryogenic.live.LiveChatCorner
import com.russoviller.cryogenic.live.LiveChatMessage
import com.russoviller.cryogenic.live.LiveClient
import com.russoviller.cryogenic.live.LiveConfig
import com.russoviller.cryogenic.live.LiveConfigStore
import com.russoviller.cryogenic.live.LiveOrientation
import com.russoviller.cryogenic.live.LiveStatus
import com.russoviller.cryogenic.live.TikTokLiveLauncherContent
import com.russoviller.cryogenic.live.TikTokLivePanel
import com.russoviller.cryogenic.streamer.StreamExtrasStore
import com.russoviller.cryogenic.streamer.StreamFormatEditor
import com.russoviller.cryogenic.streamer.StreamOverlay
import com.russoviller.cryogenic.streamer.StreamOverlayStore
import com.russoviller.cryogenic.streamer.StreamText
import com.russoviller.cryogenic.setting.AllSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** A tela da live: cada área com os dois painéis dela, no tamanho que sobra do lado do menu no celular. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w880dp-h356dp-land-xhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class R220Live {
    @get:Rule val rule = createComposeRule()

    @After fun reset() { AllSettings.cryoInterface2.save(false); LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, true, emptyList()) }

    private fun settle(ms: Long = 900L) = repeat((ms / 60).toInt()) { rule.mainClock.advanceTimeBy(60L); org.robolectric.shadows.ShadowLooper.idleMainLooper() }

    private fun shot(name: String) {
        settle()
        val b = rule.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap()
        System.getProperty("cryo.previewDir")?.let { d -> File(d).mkdirs(); File(d, "lv_$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    private fun page(liquid: Boolean, config: LiveConfig, game: Boolean = false) {
        val ctx = RuntimeEnvironment.getApplication()
        LiveConfig.save(ctx, config); LiveConfigStore.reload(ctx)
        AllSettings.cryoInterface2.save(liquid)
        val wall = File("/tmp/wall_claro.jpg").takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }?.asImageBitmap()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize().background(Color(0xFF20303C))) {
                    if (wall != null) Image(wall, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    if (game) TikTokLivePanel(Modifier.padding(start = 440.dp, end = 20.dp).fillMaxSize(), Color.Black, Color.White)
                    else TikTokLiveLauncherContent(Modifier.fillMaxSize().padding(start = 180.dp, end = 12.dp, bottom = 12.dp), Color.Black, Color.White)
                }
            }
        }
    }

    private val ready = LiveConfig(serverUrl = "rtmp://push-rtmp-l11-va01.tiktokcdn.com/game/", streamKey = "stream-123?expire=1", tiktokUser = "russoviller.mc")

    private fun open(area: String) = rule.onNodeWithContentDescription(area).performClick()

    @Test fun areas() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, true, emptyList())
        page(liquid = true, ready); shot("ao_vivo")
        for ((n, name) in listOf("Tela da live" to "tela", "Qualidade" to "qualidade", "Áudio" to "audio", "Chat da live" to "chat", "Overlays" to "overlays", "Botão flutuante" to "botao")) { open(n); shot(name) }
    }

    /** tocar num canto da prévia leva o chat para lá, e o formato do vídeo é escolhido na tela da live */
    @Test fun cornerAndFormat() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, true, emptyList()); val ctx = RuntimeEnvironment.getApplication()
        page(liquid = false, ready); settle(); open("Chat da live"); settle(); rule.onNodeWithContentDescription("Embaixo direito").performClick(); settle(); shot("chat_canto")
        assertEquals(LiveChatCorner.BOTTOM_RIGHT, LiveConfig.load(ctx).chatCorner)
        open("Tela da live"); settle(); rule.onNodeWithText("Vertical (9:16)").performClick(); settle(); shot("tela_em_pe"); assertEquals(LiveOrientation.PORTRAIT, LiveConfig.load(ctx).orientation)
    }

    /** os overlays ligados aparecem nos dois formatos, e tocar num formato abre o editor dele */
    @Test fun overlays() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, true, emptyList())
        StreamOverlayStore.ensureLoaded(); StreamExtrasStore.ensureLoaded()
        StreamOverlayStore.slots[0] = StreamOverlay(url = "https://exemplo.com/meta", enabled = true, x = 0.02f, y = 0.05f, w = 0.34f); StreamExtrasStore.texts[0] = StreamText(text = "META DO DIA", enabled = true, x = 0.60f, y = 0.10f, size = 34)
        try {
            page(liquid = false, ready); settle(); open("Overlays"); shot("overlays_cheio")
            rule.onNodeWithContentDescription("Abrir editor de Overlay: Em pé").performClick(); settle(); assertEquals(true, StreamFormatEditor.tall)
        } finally { StreamFormatEditor.close(); StreamOverlayStore.slots[0] = StreamOverlayStore.defaults[0]; StreamExtrasStore.texts[0] = StreamText() }
    }

    /** as duas telas com imagem: quando cada uma aparece, trocar e tirar longe um do outro, e assistir abre grande do lado */
    @Test fun lockScreens() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, true, emptyList()); val ctx = RuntimeEnvironment.getApplication()
        fun picture(color: Long) = File.createTempFile("tela", ".png").apply { outputStream().use { Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888).apply { eraseColor(color.toInt()) }.compress(Bitmap.CompressFormat.PNG, 100, it) } }.path
        page(liquid = true, ready.copy(startImage = picture(0xFF7A1230), pauseImage = picture(0xFF123A7A), startLocked = true)); settle(); open("Tela da live"); shot("lock")
        rule.onNodeWithContentDescription("Assistir: Tela inicial").performClick(); settle(); Thread.sleep(2500); settle(); shot("lock_assistindo")
        rule.onNodeWithContentDescription("Fechar: Tela inicial").assertExists()
        rule.onNodeWithContentDescription("Abrir em tela cheia").performClick(); settle(); rule.onNodeWithText("Sair da tela cheia").performClick(); settle()
        rule.onNodeWithContentDescription("Fechar").performClick(); settle(); rule.onNodeWithContentDescription("Assistir: Tela inicial").assertExists()
        assertEquals(2, rule.onAllNodesWithContentDescription("Remover tela").fetchSemanticsNodes().size)
        for (i in 0..1) { val change = rule.onAllNodesWithText("Alterar tela")[i].fetchSemanticsNode(); val remove = rule.onAllNodesWithContentDescription("Remover tela")[i].fetchSemanticsNode(); assertTrue(remove.positionInRoot.x - change.positionInRoot.x - change.size.width >= 19f) }
        
        rule.onAllNodesWithContentDescription("Remover tela")[0].performClick(); settle(); assertEquals("", LiveConfig.load(ctx).startImage)
    }

    /** antes da live a escolha é clara e fica gravada; no ar, diz o que aparece e o botão troca */
    @Test fun whatViewersSee() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, false, emptyList()); val ctx = RuntimeEnvironment.getApplication()
        page(liquid = true, ready.copy(startLocked = true)); settle(); shot("comeco")
        rule.onNodeWithText("Minha tela").performClick(); settle(); assertEquals(false, LiveConfig.load(ctx).startLocked); shot("comeco_minha")
        rule.onNodeWithText("Tela inicial").performClick(); settle(); assertEquals(true, LiveConfig.load(ctx).startLocked)
        LiveClient.applyTestState(LiveStatus.LIVE, System.currentTimeMillis() - 754_000L, privacy = true, micOn = true, messages = emptyList()); settle(); shot("ar_inicial")
        rule.onNodeWithText("Quem assiste vê agora: Tela inicial").assertExists(); rule.onNodeWithText("Mostrar minha tela").performClick(); settle()
        rule.onNodeWithText("Quem assiste vê agora: Minha tela").assertExists(); rule.onNodeWithText("Bloquear a tela").performClick(); settle()
        rule.onNodeWithText("Quem assiste vê agora: Tela pausada").assertExists(); shot("ar_pausada"); assertEquals(true, LiveConfig.load(ctx).startLocked)
        open("Áudio"); shot("ar_audio_mudo")
    }

    @Test fun empty() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, false, emptyList())
        page(liquid = false, LiveConfig(orientation = LiveOrientation.PORTRAIT, micEnabled = false)); shot("vazia")
    }

    @Test fun onAir() {
        LiveClient.applyTestState(LiveStatus.LIVE, System.currentTimeMillis() - 754_000L, privacy = false, micOn = true, messages = listOf(LiveChatMessage(1, "joaozinho", "salve russo!!"), LiveChatMessage(2, "mari.pvp", "que pvp limpo, qual textura é essa?"), LiveChatMessage(3, "", "entrou na live")))
        page(liquid = true, ready); shot("no_ar"); open("Tela da live"); shot("no_ar_tela")
    }

    @Test fun inGame() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, true, emptyList())
        page(liquid = true, ready, game = true); shot("jogo"); open("Tela da live"); shot("jogo_tela"); open("Chat da live"); shot("jogo_chat")
    }

    /** a barra de volume aceita ajuste sem arrastar (acessibilidade), e vale o que foi solto */
    @Test fun fader() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, true, emptyList())
        page(liquid = false, ready); settle(); rule.onNodeWithContentDescription("Áudio").performClick(); settle()
        rule.onNodeWithContentDescription("Volume do microfone").performSemanticsAction(SemanticsActions.SetProgress) { it(40f) }; settle()
        assertEquals(40, LiveConfig.load(RuntimeEnvironment.getApplication()).micVolume)
    }
}
