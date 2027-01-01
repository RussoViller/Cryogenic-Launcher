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
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.russoviller.cryogenic.filemanager.logic.GamePlaces
import com.russoviller.cryogenic.filemanager.ui.FmMainPage
import com.russoviller.cryogenic.filemanager.ui.FmTrashScreen
import com.russoviller.cryogenic.filemanager.viewmodel.FileManagerViewModel
import com.russoviller.cryogenic.filemanager.viewmodel.SortConfig
import com.russoviller.cryogenic.ui.components.CryoWallpaper
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

/** A página de arquivos de verdade, numa pasta de mentira: o desenho e o que cada toque faz. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w894dp-h400dp-land-xhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class R220Files {
    @get:Rule val rule = createComposeRule()
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var root: File
    private lateinit var game: File
    private lateinit var vm: FileManagerViewModel
    private var trash by mutableStateOf(false)
    private var editing by mutableStateOf<File?>(null)
    private var exits = 0

    @Before fun start() {
        root = tmp.newFolder("files"); game = File(root, ".minecraft/versions/1.21.11 ZALITH OPTIMIZED - PVP")
        listOf("mods", "resourcepacks", "shaderpacks", "saves/Meu Mundo", "screenshots", "config", "logs").forEach { File(game, it).mkdirs() }
        File(root, ".minecraft/assets").mkdirs(); File(root, "launcher_log").mkdirs()
        mapOf("modmenu-17.0.1-beta.1.jar" to 935, "moreculling-fabric-1.21.11-1.6.2.jar" to 332, "noisium-fabric-2.8.3+mc1.21.11.jar" to 220, "oneauras-cart-optimizer-1.0.5.jar" to 36, "reeses-sodium-options-fabric-2.2.4+mc1.21.11.jar" to 252, "sodium-fabric-0.8.14+mc1.21.11.jar" to 1864, "leia-me.txt" to 2, "pack.zip" to 500)
            .forEach { (n, kb) -> File(game, "mods/$n").apply { writeBytes(ByteArray(kb * 1024)); setLastModified(1_798_500_589_000L) } }
        File(game, "mods/.index").mkdirs(); File(game, "mods/desativados").mkdirs(); File(game, "mods/desativados/a.jar").writeText("a")
        Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888).run { eraseColor(android.graphics.Color.rgb(90, 200, 120)); File(game, "screenshots/2026-12-28.png").outputStream().use { compress(Bitmap.CompressFormat.PNG, 90, it) } }
    }

    private fun open(at: File = File(game, "mods")) {
        vm = FileManagerViewModel(ApplicationProvider.getApplicationContext(), SavedStateHandle(mapOf(FileManagerViewModel.KEY_ROOT_PATH to root.path, FileManagerViewModel.KEY_CURRENT_PATH to at.path)))
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                LaunchedEffect(Unit) { vm.initialize(); vm.setSortConfig(SortConfig()) }
                Box(Modifier.fillMaxSize()) {
                    //no Liquid Glass, um fundo claro e colorido como os wallpapers de quem usa (o simulador não compila a lente)
                    if (com.russoviller.cryogenic.setting.AllSettings.cryoInterface2.getValue()) Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(androidx.compose.ui.graphics.Color(0xFF3A1A2C), androidx.compose.ui.graphics.Color(0xFFF2B7C6), androidx.compose.ui.graphics.Color(0xFF7A3550), androidx.compose.ui.graphics.Color(0xFF1B2230)))))
                    else CryoWallpaper(Modifier.fillMaxSize()); val alpha = remember { Animatable(1f) }; val host = remember { SnackbarHostState() }
                    val edit = editing
                    if (edit != null) com.russoviller.cryogenic.filemanager.ui.FmEditorScreen(edit.toPath(), vm, host, alpha, { editing = null }, { })
                    else if (trash) FmTrashScreen(vm, host, alpha, { trash = false }, { exits++ })
                    else FmMainPage(vm, host, alpha, game, { trash = true }, { }, { exits++ }, { })
                }
            }
        }
        settle()
    }
    private fun settle(ms: Long = 900) { repeat(8) { rule.mainClock.advanceTimeBy(ms / 8); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(25) }; rule.waitForIdle() }
    private fun save(name: String) = System.getProperty("cryo.previewDir")?.let { File(it).apply { mkdirs() } }?.let { d -> File(d, "arquivos_$name.png").outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } }
    /** rola a lista até o arquivo, se ele ainda não está desenhado */
    private fun reveal(text: String) {
        val list = rule.onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        var n = 0; while (n++ < 8 && rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()) { list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 200f) }; settle() }
    }
    private fun tap(text: String) { reveal(text); rule.onAllNodesWithText(text)[0].performClick(); settle() }
    private fun hold(text: String) { reveal(text); rule.onAllNodesWithText(text)[0].performTouchInput { longClick() }; settle() }
    private fun gem(label: String) { rule.onAllNodesWithContentDescription(label)[0].performClick(); settle() }
    private fun top(text: String) = rule.onAllNodesWithText(text)[0].fetchSemanticsNode().positionInRoot

    @Test fun tappingAFileShowsWhatCanBeDone() {
        open(); save("1_mods")
        val name = "modmenu-17.0.1-beta.1.jar"; val before = top(name)
        tap(name); save("2_tocado")
        //a página não se mexe: o arquivo continua no mesmo lugar
        assertEquals(before, top(name)); rule.onNodeWithText("Renomear").assertIsDisplayed(); rule.onNodeWithText("Apagar").assertIsDisplayed()
        assertEquals("um mod não abre no editor de texto", 0, rule.onAllNodesWithText("Editar").fetchSemanticsNodes().size)
        //o voltar do celular fecha só a folha
        assertTrue(vm.consumeBack()); settle(); assertEquals(0, rule.onAllNodesWithText("Renomear").fetchSemanticsNodes().size); assertEquals(File(game, "mods").path, vm.state.value.currentDir.toString())
        tap("leia-me.txt"); rule.onNodeWithText("Editar").assertIsDisplayed(); gem("Fechar"); assertEquals(0, rule.onAllNodesWithText("Editar").fetchSemanticsNodes().size)
        //o botão do fim da linha abre a mesma folha, também numa pasta (tocar na pasta entra nela)
        gem("Mais"); rule.onNodeWithText("Favoritar").assertIsDisplayed(); save("2c_pasta"); assertTrue(vm.consumeBack()); settle()
    }

    @Test fun theDockNeverCoversTheSelectedOne() {
        open(); hold("noisium-fabric-2.8.3+mc1.21.11.jar"); settle(); save("2b_subiu")
        val low = rule.onAllNodesWithText("noisium-fabric-2.8.3+mc1.21.11.jar").fetchSemanticsNodes().minOf { it.positionInRoot.y + it.size.height }; val dock = rule.onNodeWithText("Selecionados: 1").fetchSemanticsNode().positionInRoot.y
        assertTrue("$low x $dock", low < dock)
    }

    @Test fun columnTitlesSort() {
        open(); assertEquals(com.russoviller.cryogenic.filemanager.config.FmConfig.SortField.NAME, vm.state.value.sortConfig.field)
        tap("Tamanho"); assertEquals(com.russoviller.cryogenic.filemanager.config.FmConfig.SortField.SIZE, vm.state.value.sortConfig.field); assertTrue(top("leia-me.txt").y < top("oneauras-cart-optimizer-1.0.5.jar").y)
        tap("Tamanho"); assertFalse(vm.state.value.sortConfig.ascending); save("7b_por_tamanho"); assertTrue(top("sodium-fabric-0.8.14+mc1.21.11.jar").y < top("modmenu-17.0.1-beta.1.jar").y)
    }

    @Test fun copyAndPasteSomewhereElse() {
        open(); tap("pack.zip"); tap("Copiar"); save("3_copiado"); rule.onNodeWithText("Colar aqui").assertIsDisplayed()
        tap("Texturas"); assertEquals(File(game, "resourcepacks").path, vm.state.value.currentDir.toString())
        tap("Colar aqui"); repeat(6) { settle(400) }; assertTrue(File(game, "resourcepacks/pack.zip").isFile); assertTrue(File(game, "mods/pack.zip").isFile)
        assertNull(vm.state.value.clipboard); save("4_colado")
        //mover e desistir
        tap("pack.zip"); tap("Mover"); gem("Cancelar"); assertNull(vm.state.value.clipboard)
    }

    @Test fun holdingSelectsSeveral() {
        open(); hold("modmenu-17.0.1-beta.1.jar"); tap("moreculling-fabric-1.21.11-1.6.2.jar"); tap("noisium-fabric-2.8.3+mc1.21.11.jar"); save("5_varios")
        assertEquals(3, vm.state.value.selection.size); rule.onNodeWithText("Selecionados: 3").assertIsDisplayed()
        tap("Mover"); assertFalse(vm.state.value.multiSelect); assertEquals(3, vm.state.value.clipboard!!.sources.size)
    }

    @Test fun sheetsAndFilter() {
        open(); tap("Novo"); save("6_novo"); rule.onNodeWithText("Nova pasta").assertIsDisplayed(); gem("Fechar"); tap("Mais"); tap("Ordenar"); save("7_ordenar"); assertTrue(vm.consumeBack()); settle()
        tap("Mais"); save("8_mais"); assertTrue(vm.consumeBack()); settle()
        tap("Procurar"); rule.onAllNodesWithText("Filtrar esta pasta")[0].performClick(); rule.onRoot().let { rule.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("sodium") }; settle(); save("9_busca")
        assertEquals(0, rule.onAllNodesWithText("leia-me.txt").fetchSemanticsNodes().size); rule.onNodeWithText("sodium-fabric-0.8.14+mc1.21.11.jar").assertIsDisplayed()
        assertTrue(vm.consumeBack()); settle(); rule.onNodeWithText("leia-me.txt").assertExists()
    }

    @Test fun trailAndShortcuts() {
        open(File(game, "screenshots")); repeat(3) { settle() }; save("10_prints")
        tap("versions"); assertEquals(File(root, ".minecraft/versions").path, vm.state.value.currentDir.toString()); save("11_versoes")
        repeat(2) { rule.onAllNodesWithText("Shaders")[0].performTouchInput { down(center); repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, -60f)); advanceEventTime(16) }; up() }; settle() }; tap("Pasta do launcher"); assertEquals(root.path, vm.state.value.currentDir.toString()); save("12_raiz")
        gem("Sair"); assertEquals(1, exits)
    }

    @Test fun trashScreen() {
        open(); tap("pack.zip"); tap("Apagar"); vm.deleteSelected(true); repeat(4) { settle(400) }; assertFalse(File(game, "mods/pack.zip").exists())
        trash = true; repeat(4) { settle(500) }; save("13_lixeira"); tap("pack.zip"); rule.onNodeWithText("Restaurar").assertIsDisplayed(); save("14_lixeira_tocado")
    }

    @Test fun liquidGlass() {
        val s = com.russoviller.cryogenic.setting.AllSettings; s.cryoInterface2.save(true); s.launcherColorTheme.save(com.russoviller.cryogenic.ui.theme.ColorThemeType.SAKURA)
        try { open(); save("20_vidro"); tap("modmenu-17.0.1-beta.1.jar"); save("21_vidro_tocado"); assertTrue(vm.consumeBack()); settle(); tap("Mais"); save("22_vidro_mais") } finally { s.cryoInterface2.save(false); s.launcherColorTheme.save(com.russoviller.cryogenic.ui.theme.ColorThemeType.CRYOGENIC) }
    }

    @Test fun textEditor() {
        File(game, "config/opcoes.json").writeText("{\n  \"fov\": 90,\n  \"som\": true\n}\n"); open(); editing = File(game, "config/opcoes.json"); repeat(5) { settle(500) }; save("17_editor")
        tap("Mais"); save("18_editor_mais"); rule.onNodeWithText("Quebra automática de linha").assertIsDisplayed(); assertTrue(vm.consumeBack()); settle(); tap("Salvar")
    }

    @Test @Config(qualifiers = "pt-rBR-w411dp-h860dp-port-xhdpi") fun upright() { open(); save("15_em_pe"); tap("leia-me.txt"); save("16_em_pe_tocado"); rule.onNodeWithText("Renomear").assertIsDisplayed() }

    @Test fun shortcutsFollowTheVersion() {
        assertEquals(game, GamePlaces.gameDir(root, File(game, "mods/desativados"), null)); assertEquals(game, GamePlaces.gameDir(root, root, game)); assertEquals(game, GamePlaces.gameDir(root, File(root, ".minecraft"), game))
        assertEquals(game, GamePlaces.gameDir(root, File(root, ".minecraft/versions"), game)); assertEquals("a pasta comum está vazia", game, GamePlaces.gameDir(root, File(root, ".minecraft/assets"), game)); File(root, ".minecraft/mods").mkdirs(); assertEquals(File(root, ".minecraft"), GamePlaces.gameDir(root, File(root, ".minecraft/assets"), game)); assertEquals(File(root, ".minecraft"), GamePlaces.gameDir(root, null, null))
        assertEquals("versão sem pasta própria usa a comum", File(root, ".minecraft"), GamePlaces.gameDir(root, File(root, ".minecraft/versions/vazia").apply { mkdirs() }, null))
        assertEquals(7, GamePlaces.places(game).size); assertNull(GamePlaces.gameDir(File(root, "launcher_log"), null, null))
    }
}
