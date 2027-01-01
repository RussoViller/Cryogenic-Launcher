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

import com.russoviller.cryogenic.live.LiveLock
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
import com.russoviller.cryogenic.live.LiveChatMessage
import com.russoviller.cryogenic.live.LiveClient
import com.russoviller.cryogenic.live.LiveConfig
import com.russoviller.cryogenic.live.LiveConfigStore
import com.russoviller.cryogenic.live.LiveOrientation
import com.russoviller.cryogenic.live.LiveStatus
import com.russoviller.cryogenic.live.TikTokLiveLauncherContent
import com.russoviller.cryogenic.live.TikTokLivePanel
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

/** A tela da live: o palco, a mesa e cada assunto do painel. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w880dp-h372dp-land-xhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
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
                    else TikTokLiveLauncherContent(Modifier.fillMaxSize().padding(start = 8.dp, end = 12.dp, bottom = 12.dp), Color.Black, Color.White)
                }
            }
        }
    }

    private val ready = LiveConfig(serverUrl = "rtmp://push-rtmp-l11-va01.tiktokcdn.com/game/", streamKey = "stream-123?expire=1", tiktokUser = "russoviller.mc")

    @Test fun topics() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, true, emptyList())
        page(liquid = true, ready); shot("stream")
        for ((n, name) in listOf("Qualidade" to "quality", "Áudio" to "audio", "Chat da live" to "chat", "Botão flutuante" to "bubble", "Bloquear tela" to "privacy")) { rule.onNodeWithContentDescription(n).performClick(); shot(name) }
    }

    /** as duas telas de bloqueio com imagem: nome inteiro, trocar e tirar longe um do outro, e tocar escolhe */
    @Test fun lockScreens() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, true, emptyList())
        val pic = File.createTempFile("tela", ".png").apply { outputStream().use { Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF7A1230.toInt()) }.compress(Bitmap.CompressFormat.PNG, 100, it) } }.path
        page(liquid = true, ready.copy(startImage = pic, pauseImage = pic, privacyEnabled = true)); settle(); rule.onNodeWithContentDescription("Bloquear tela").performClick(); shot("lock")
        for (i in 0..1) { val change = rule.onAllNodesWithText("Alterar tela")[i].fetchSemanticsNode().boundsInRoot; val remove = rule.onAllNodesWithContentDescription("Remover tela")[i].fetchSemanticsNode().boundsInRoot; assertTrue(remove.left - change.right >= 19f) }
        rule.onNodeWithText("Tela pausada").performClick(); settle(); assertEquals(LiveLock.PAUSE, LiveConfig.load(RuntimeEnvironment.getApplication()).lock)
        rule.onAllNodesWithContentDescription("Remover tela")[0].performClick(); settle(); assertEquals("", LiveConfig.load(RuntimeEnvironment.getApplication()).startImage)
    }

    @Test fun empty() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, false, emptyList())
        page(liquid = false, LiveConfig(orientation = LiveOrientation.PORTRAIT, micEnabled = false)); shot("empty")
    }

    @Test fun onAir() {
        LiveClient.applyTestState(LiveStatus.LIVE, System.currentTimeMillis() - 754_000L, privacy = false, micOn = true, messages = listOf(LiveChatMessage(1, "joaozinho", "salve russo!!"), LiveChatMessage(2, "mari.pvp", "que pvp limpo, qual textura é essa?"), LiveChatMessage(3, "", "entrou na live")))
        page(liquid = true, ready); shot("onair")
    }

    @Test fun inGame() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, true, emptyList())
        page(liquid = true, ready, game = true); shot("game")
    }

    /** a barra de volume aceita ajuste sem arrastar (acessibilidade), e vale o que foi solto */
    @Test fun fader() {
        LiveClient.applyTestState(LiveStatus.IDLE, 0L, false, true, emptyList())
        page(liquid = false, ready); settle(); rule.onNodeWithContentDescription("Áudio").performClick(); settle()
        rule.onNodeWithContentDescription("Volume do microfone").performSemanticsAction(SemanticsActions.SetProgress) { it(40f) }; settle()
        assertEquals(40, LiveConfig.load(RuntimeEnvironment.getApplication()).micVolume)
    }
}
