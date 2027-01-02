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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.russoviller.cryogenic.assistant.closet.FakeGitHub
import com.russoviller.cryogenic.assistant.closet.HyokaCloset
import com.russoviller.cryogenic.assistant.closet.HyokaCode
import com.russoviller.cryogenic.assistant.closet.TrueTime
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.ui.screens.content.companion.ChatPanel
import com.russoviller.cryogenic.ui.screens.content.companion.HyokaShopContent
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

/** A loja da Hyoka e o vestiário. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w880dp-h396dp-land-xxhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class R220Shop {
    @get:Rule val rule = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val code = HyokaCode.SUMMER_2027
    private val github = FakeGitHub()

    @Before fun setUp() { AllSettings.launcherColorTheme.save(ColorThemeType.CRYOGENIC); github.install(); TrueTime.reader = { code.until - 86_400_000L * 80 - 5_000_000L + android.os.SystemClock.elapsedRealtime() }; clean() }
    @After fun tearDown() = clean()
    private fun clean() { context.getSharedPreferences("hyoka_closet", 0).edit().clear().commit(); runBlocking { HyokaCloset.load(context) } }

    private fun shot(name: String) {
        val dir = System.getProperty("cryo.previewDir") ?: return
        File(dir).mkdirs(); File(dir, "r220_$name.png").outputStream().use { rule.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun go(ms: Long) { repeat((ms / 16).toInt()) { rule.mainClock.advanceTimeBy(16L); Thread.sleep(3); org.robolectric.shadows.ShadowLooper.idleMainLooper() } }
    private fun until(what: String, done: () -> Boolean) { val end = System.nanoTime() + 12_000_000_000L; while (!done() && System.nanoTime() < end) go(32); assertTrue(what, done()) }

    private var closet = 0; private var music = 0; private var won = 0
    private fun shop() {
        rule.mainClock.autoAdvance = false
        rule.setContent { CryogenicLauncherTheme { HyokaShopContent(true, { music++ }, { won++ }, {}, { closet++ }) } }
        go(2200)
    }

    @Test fun shopAndCode() {
        shop(); shot("shop"); rule.onNodeWithText(code.text).assertIsDisplayed(); rule.onNodeWithText("22 de março de 2027", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Resgatar").assertIsDisplayed(); rule.onNode(hasSetTextAction()).performTextInput("hyokasummervibes26"); go(200); rule.onNodeWithText("Resgatar").performClick()
        until("erro") { rule.onAllNodes(androidx.compose.ui.test.hasText("Esse código não existe", substring = true)).fetchSemanticsNodes().isNotEmpty() }; go(400); shot("shop_errado")
        rule.onNode(hasSetTextAction()).performTextInput("x"); go(200)
        runBlocking { HyokaCloset.redeem(context, code.text) }; go(600); shot("shop_minha"); rule.onNodeWithText("Abrir o vestiário").performClick(); go(100); assertEquals(1, closet)
    }

    /** os segundos andam na tela */
    @Test fun theCountdownRuns() {
        shop(); fun clock() = rule.onAllNodes(androidx.compose.ui.test.hasText(Regex("[0-9]{1,2}").toString()).let { androidx.compose.ui.test.SemanticsMatcher("número") { n -> n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Text) { null }?.any { t -> Regex("[0-9]{1,2}").matches(t.text) } == true } }, useUnmergedTree = true).fetchSemanticsNodes().map { n -> n.config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text }
        val seen = HashSet<String>(); val end = System.currentTimeMillis() + 5_500; while (System.currentTimeMillis() < end) { go(160); seen += clock().last() }
        assertTrue("segundos vistos: $seen", seen.size >= 4)
    }

    @Test fun whenTheEventIsOver() {
        github.open = false; github.key = false; shop(); until("fim") { rule.onAllNodes(androidx.compose.ui.test.hasText("Evento encerrado")).fetchSemanticsNodes().isNotEmpty() }; go(400); shot("shop_fim"); rule.onNodeWithText(code.text).assertDoesNotExist()
        rule.onNode(hasSetTextAction()).performTextInput(code.text); go(200); rule.onNodeWithText("Resgatar").performClick()
        until("acabou") { rule.onAllNodes(androidx.compose.ui.test.hasText("Esse código já acabou", substring = true)).fetchSemanticsNodes().isNotEmpty() }; assertEquals(0, won)
    }

    @Test fun prize() {
        shop(); rule.onNode(hasSetTextAction()).performTextInput("hyokasummervibes2027"); go(200); rule.onNodeWithText("Resgatar").performClick()
        until("ganhou") { won == 1 }; go(900); shot("shop_premio")
    }

    @Test @Config(qualifiers = "fr-rFR-w1100dp-h620dp-land-xhdpi") fun bigScreen() { shop(); shot("shop_tablet") }
    @Test @Config(qualifiers = "ja-rJP-w720dp-h330dp-land-xhdpi") fun smallPhone() { shop(); shot("shop_pequeno") }
    @Test @Config(qualifiers = "de-rDE-w600dp-h900dp-port-xhdpi") fun portrait() { shop(); shot("shop_em_pe") }

    private fun panel(content: @androidx.compose.runtime.Composable (Modifier) -> Unit) = rule.setContent {
        CryogenicLauncherTheme { Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF101A38), Color(0xFF3A4F8E))))) { Row(Modifier.fillMaxSize().padding(12.dp)) { Box(Modifier.weight(0.49f)); content(Modifier.weight(0.51f).fillMaxHeight()) } } }
    }

    @Test fun wardrobe() {
        rule.mainClock.autoAdvance = false; var shops = 0
        panel { WardrobePanel(it, {}, { shops++ }) }; go(600); shot("vestiario"); rule.onNodeWithText("Dias de Verão").performClick(); go(100); assertEquals(1, shops)
        runBlocking { HyokaCloset.redeem(context, code.text) }; go(400); shot("vestiario_minha")
        rule.onNodeWithText("Cabeça").performClick(); go(500); shot("vestiario_cabeca"); rule.onNodeWithText("Pernas").performClick(); go(500); shot("vestiario_pernas"); rule.onNodeWithText("Ainda não tem nada aqui").assertIsDisplayed()
    }

    @Test fun header() {
        rule.mainClock.autoAdvance = false; var shops = 0; var closets = 0
        panel { ChatPanel(it, {}, { shops++ }, { closets++ }) }; go(400); shot("cabecalho")
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Loja da Hyoka")).performClick(); rule.onNode(androidx.compose.ui.test.hasContentDescription("Vestiário")).performClick(); go(50); assertEquals(1, shops); assertEquals(1, closets)
    }
}
