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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.russoviller.cryogenic.assistant.AiMessage
import com.russoviller.cryogenic.assistant.AssistantBrain
import com.russoviller.cryogenic.assistant.closet.FakeGitHub
import com.russoviller.cryogenic.assistant.closet.HyokaCloset
import com.russoviller.cryogenic.assistant.closet.HyokaCode
import com.russoviller.cryogenic.assistant.closet.HyokaItem
import com.russoviller.cryogenic.assistant.closet.HyokaPacks
import com.russoviller.cryogenic.assistant.closet.TrueTime
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.ui.components.CryoTheme
import com.russoviller.cryogenic.ui.screens.content.companion.BeachArt
import com.russoviller.cryogenic.ui.screens.content.companion.BeachColors
import com.russoviller.cryogenic.ui.screens.content.companion.BeachScene
import com.russoviller.cryogenic.ui.screens.content.companion.ChatPanel
import com.russoviller.cryogenic.ui.screens.content.companion.LocalBeach
import com.russoviller.cryogenic.ui.screens.content.companion.RoomBadges
import com.russoviller.cryogenic.ui.screens.content.companion.WardrobePanel
import com.russoviller.cryogenic.ui.theme.ColorThemeType
import com.russoviller.cryogenic.ui.theme.CryogenicLauncherTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** A sala com a Hyoka de Verão: o cenário da praia, o chat e o vestiário. Com -Dcryo.summerPack=pasta os desenhos são os de verdade. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w880dp-h396dp-land-xxhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class R220Summer {
    @get:Rule val rule = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val code = HyokaCode.SUMMER_2027
    private val github = FakeGitHub()
    private val folder get() = System.getProperty("cryo.summerPack")?.let { File(it) }

    @Before fun setUp() { AllSettings.launcherColorTheme.save(ColorThemeType.CRYOGENIC); github.install(); TrueTime.reader = { code.until - 86_400_000L * 80 }; clean() }
    @After fun tearDown() { clean(); CryoTheme.place = null; AssistantBrain.messages.clear() }
    private fun clean() { context.getSharedPreferences("hyoka_closet", 0).edit().clear().commit(); runBlocking { HyokaCloset.load(context) } }
    private fun shot(name: String) {
        val dir = System.getProperty("cryo.previewDir") ?: return
        File(dir).mkdirs(); File(dir, "r220_$name.png").outputStream().use { rule.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun go(ms: Long) { repeat((ms / 16).toInt()) { rule.mainClock.advanceTimeBy(16L); Thread.sleep(3); org.robolectric.shadows.ShadowLooper.idleMainLooper() } }
    private fun picture(f: File?) = f?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }

    private fun room(content: @Composable (Modifier) -> Unit) {
        val art = BeachArt(picture(folder?.let { File(it, "ui/scene.webp") }), picture(folder?.let { File(it, "ui/palm.webp") }), picture(folder?.let { File(it, "ui/panel.webp") }))
        val her = picture(System.getProperty("cryo.previewDir")?.let { File(it, "ela.png") })
        CryoTheme.place = BeachColors; rule.mainClock.autoAdvance = false
        rule.setContent {
            CryogenicLauncherTheme {
                CompositionLocalProvider(LocalBeach provides art) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF101A38))) {
                        BeachScene(art)
                        Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.weight(0.49f).fillMaxHeight()) {
                                if (her != null) Image(her, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillHeight)
                                RoomBadges(onBack = {})
                            }
                            content(Modifier.weight(0.51f).fillMaxHeight())
                        }
                    }
                }
            }
        }
        go(700)
    }

    @Test fun chat() {
        AssistantBrain.messages.addAll(listOf(AiMessage(AiMessage.Role.USER, "Oi! Que dia lindo, né?"), AiMessage(AiMessage.Role.ASSISTANT, "Lindo mesmo! Mas não é como se eu tivesse te esperado o dia inteiro aqui, tá? Quer instalar um modpack ou vamos direto pro jogo?"), AiMessage(AiMessage.Role.USER, "Direto pro jogo!")))
        room { ChatPanel(it, {}) }; shot("praia_chat")
    }

    @Test fun wardrobe() {
        folder?.let { dir -> github.files = mapOf("hyoka.glb" to ByteArray(4_000)) }
        runBlocking { HyokaCloset.redeem(context, code.text) }; val end = System.currentTimeMillis() + 8_000; while (HyokaPacks.state(code) != HyokaPacks.State.Here && System.currentTimeMillis() < end) Thread.sleep(20)
        HyokaCloset.wear(HyokaItem.SUMMER); room { WardrobePanel(it, {}, {}) }; shot("praia_vestiario"); assertEquals(HyokaItem.SUMMER, HyokaCloset.wearing(com.russoviller.cryogenic.assistant.closet.WearSlot.SKIN))
        rule.onNodeWithText("Cabeça").performClick(); go(500); rule.onNodeWithText("Chapéu de praia").performClick(); go(400); assertTrue(HyokaCloset.hat); shot("praia_chapeu")
    }

    /** baixando: o cartão mostra quanto falta */
    @Test fun downloading() {
        val gate = java.util.concurrent.CountDownLatch(1); HyokaPacks.download = { _, _, progress -> progress(0.42f); gate.await(); throw java.io.IOException("x") }
        runBlocking { HyokaCloset.redeem(context, code.text) }; room { WardrobePanel(it, {}, {}) }; rule.onNodeWithText("Baixando… 42%").assertExists(); shot("praia_baixando"); gate.countDown()
        val end = System.currentTimeMillis() + 8_000; while (HyokaPacks.state(code) != HyokaPacks.State.Failed && System.currentTimeMillis() < end) Thread.sleep(20); go(200); rule.onNodeWithText("O download falhou. Toque para tentar de novo").assertExists()
    }
}
