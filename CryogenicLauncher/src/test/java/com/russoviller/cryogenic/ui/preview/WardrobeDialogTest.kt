package com.russoviller.cryogenic.ui.preview

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.russoviller.cryogenic.game.account.Account
import com.russoviller.cryogenic.game.account.AccountType
import com.russoviller.cryogenic.game.account.wardrobe.SkinLibrary
import com.russoviller.cryogenic.game.account.wardrobe.SkinModelType
import com.russoviller.cryogenic.path.PathManager
import com.russoviller.cryogenic.ui.screens.content.elements.ChangeCape
import com.russoviller.cryogenic.ui.screens.content.elements.ChangeSkin
import com.russoviller.cryogenic.ui.screens.content.elements.ChangeSkinDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** O guarda-roupa de verdade: apagar a skin em uso e a escolhida, trocar o braço e aplicar. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w897dp-h414dp-land-xhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class WardrobeDialogTest {
    @get:Rule
    val rule = createComposeRule()
    private val app get() = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    private var state by mutableStateOf<ChangeSkin>(ChangeSkin.None)
    private var opened by mutableStateOf(0)
    private var applied: Pair<File, SkinModelType>? = null

    private fun png(target: File, color: Int) = target.apply {
        parentFile?.mkdirs()
        val b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun settle() = repeat(25) { rule.mainClock.advanceTimeBy(64L); Thread.sleep(20); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
    private fun trash() = rule.onAllNodesWithContentDescription("Apagar")
    private fun cards() = trash().fetchSemanticsNodes().size
    private fun inUse() = rule.onAllNodesWithText("Em uso").fetchSemanticsNodes().size

    @Test
    fun deleteAndApply() {
        app.applicationInfo.nativeLibraryDir = app.filesDir.absolutePath
        PathManager.refreshPaths(app)
        File(PathManager.DIR_FILES_PRIVATE, "skin_library").deleteRecursively()
        val account = Account(username = "RussinhoFofuxo", accountType = AccountType.LOCAL.tag).apply { skinModelType = SkinModelType.ALEX }
        png(account.getSkinFile(), 0xFFAA5500.toInt())
        val temp = File(app.cacheDir, "in")
        listOf(0xFF3355AA, 0xFF22CC66).forEachIndexed { i, c -> SkinLibrary.save(png(File(temp, "$i.png"), c.toInt()), SkinModelType.STEVE); Thread.sleep(20) }

        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme {
                key(opened) {
                    ChangeSkinDialog(
                        account = account, skinState = state, onSkinStateChange = { state = it }, capeState = ChangeCape.None, onCapeStateChange = {},
                        isImportingSkin = false, onSkinPicked = {}, onDismissRequest = {}, onResetSkin = {}, onApplySkin = { f, m -> applied = f to m }, onApplyCape = {}, onFetchCapes = {}
                    )
                }
            }
        }
        settle()
        assertEquals(3, cards()); assertEquals(1, inUse())

        //a skin em uso acabou de entrar na lista: é a primeira. Cancelar não apaga; apagar tira, e reabrir não traz de volta
        trash()[0].performClick(); settle()
        rule.onAllNodesWithText("Cancelar")[0].performClick(); settle()
        assertEquals(3, cards())
        trash()[0].performClick(); settle(); rule.onNodeWithText("Apagar").performClick(); settle()
        assertEquals(2, cards()); assertEquals(0, inUse())
        repeat(2) { opened++; settle(); assertEquals(2, cards()); assertEquals(0, inUse()) }

        //escolher uma e apagar a escolhida: o personagem volta para a skin da conta
        rule.onAllNodesWithText("WIDE")[0].performClick(); settle()
        assertTrue(state is ChangeSkin.ChangeSkinData)
        trash()[0].performClick(); settle(); rule.onNodeWithText("Apagar").performClick(); settle()
        assertEquals(ChangeSkin.None, state); assertEquals(1, cards())

        //escolher a que sobrou, trocar o braço e aplicar
        rule.onAllNodesWithText("WIDE")[0].performClick(); settle()
        rule.onNodeWithText("Braços Feminino").performClick(); settle()
        rule.onNodeWithText("Aplicar").performClick(); settle()
        assertEquals(SkinModelType.ALEX, applied!!.second)
        assertEquals(1, SkinLibrary.list().size)

        //trocar só o braço da skin que a conta já usa
        state = ChangeSkin.None; opened++; settle()
        rule.onNodeWithText("Braços Masculino").performClick(); settle()
        assertEquals(SkinModelType.STEVE, (state as ChangeSkin.ChangeSkinData).data.getModelType())
        assertEquals(1, cards())

        //uma skin nova (importada) entra na lista sozinha
        state = ChangeSkin.ChangeSkinData(png(File(temp, "novo.png"), 0xFF8822CC.toInt()), ChangeSkin.SkinModel.Model(SkinModelType.STEVE)); settle()
        assertEquals(2, cards())
    }
}
