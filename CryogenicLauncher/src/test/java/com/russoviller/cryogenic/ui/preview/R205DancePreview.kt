package com.russoviller.cryogenic.ui.preview

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.unit.dp
import com.russoviller.cryogenic.assistant.AiMessage
import com.russoviller.cryogenic.assistant.AssistantBrain
import com.russoviller.cryogenic.assistant.DanceLines
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.ui.screens.content.companion.ChatPanel
import com.russoviller.cryogenic.ui.screens.content.companion.DanceMusicSetting
import com.russoviller.cryogenic.ui.theme.ColorThemeType
import com.russoviller.cryogenic.ui.theme.CryogenicLauncherTheme
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** O chat com os dois botões da dança e a opção da música. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w853dp-h384dp-land-hdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class R205DancePreview {
    @get:Rule val rule = createComposeRule()

    @Test fun choice() {
        val dir = System.getProperty("cryo.previewDir"); assumeTrue(dir != null)
        AllSettings.launcherColorTheme.save(ColorThemeType.CRYOGENIC)
        AssistantBrain.messages.clear()
        AssistantBrain.messages += AiMessage(AiMessage.Role.USER, "Hyoka, dança pra mim?")
        val music = mutableStateOf(false)
        rule.setContent {
            CryogenicLauncherTheme {
                Box(Modifier.fillMaxSize().background(Color(0xFF16233C)).padding(12.dp)) {
                    if (music.value) Column(Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { DanceMusicSetting() }
                    else ChatPanel(modifier = Modifier.align(Alignment.CenterEnd).width(416.67.dp).fillMaxHeight(), onSettings = {})
                }
            }
        }
        fun save(name: String) {
            rule.waitForIdle(); File(dir!!).mkdirs()
            File(dir, name).outputStream().use { rule.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        fun state(name: String, v: Any?) { @Suppress("UNCHECKED_CAST") (AssistantBrain::class.java.getDeclaredField("$name\$delegate").apply { isAccessible = true }.get(AssistantBrain) as MutableState<Any?>).value = v }
        state("status", "gemini-flash-latest · nuvem")
        save("danca_0.png")
        AssistantBrain.messages += AiMessage(AiMessage.Role.ASSISTANT, DanceLines.REFUSE_PT); save("danca_1.png")
        state("danceAsk", true); save("danca_2.png")
        state("danceAsk", false); AssistantBrain.messages += AiMessage(AiMessage.Role.USER, "Fazer ela dançar"); AssistantBrain.messages += AiMessage(AiMessage.Role.ASSISTANT, DanceLines.grumblePt[0]); save("danca_3.png")
        AssistantBrain.messages += AiMessage(AiMessage.Role.ASSISTANT, DanceLines.donePt[0]); save("danca_4.png")
        music.value = true; save("danca_musica.png")
    }
}
