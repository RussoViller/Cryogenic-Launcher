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
package com.russoviller.cryogenic.discord

import android.app.Application
import android.content.ComponentName
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import com.discord.socialsdk.rpc.IDiscordRpcCallback
import com.discord.socialsdk.rpc.IDiscordRpcConnection
import com.discord.socialsdk.rpc.IDiscordRpcService
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.setting.enums.AppLanguage
import com.russoviller.cryogenic.ui.preview.ShadowMMKV
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Collections
import java.util.Locale
import java.util.concurrent.TimeUnit

/** O status do Discord sai no idioma escolhido no Launcher, com o celular noutro idioma, e acompanha o que a pessoa faz. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class DiscordLanguageTest {
    @get:Rule
    val rule = createComposeRule()

    private val app get() = RuntimeEnvironment.getApplication()
    private val languages = AppLanguage.entries.filter { it != AppLanguage.FOLLOW_SYSTEM }
    /** o texto do idioma, direto dos recursos */
    private fun of(language: AppLanguage, id: Int): String =
        app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(language.tag)) }).getString(id)

    @Test
    fun everyLanguageHasItsOwnTexts() {
        val states = R.string::class.java.fields.filter { it.name.startsWith("cryo_discord_state_") }.map { it.name to it.getInt(null) }
        assertTrue("${states.size}", states.size >= 21)
        for (l in languages) {
            AllSettings.launcherLanguage.save(l)
            val texts = CryoDiscordPresence.inLauncherLanguage(app)
            val button = texts.getString(R.string.cryo_discord_download_button)
            assertEquals(of(l, R.string.cryo_discord_download_button), button)
            //o Discord aceita até 32 no botão
            assertTrue("$l $button", button.length in 2..32 && button.toByteArray().size <= 32)
            if (l != AppLanguage.ENGLISH) {
                assertTrue("$l", button != "Download")
                for ((name, id) in states) assertEquals("$l $name", of(l, id), texts.getString(id))
                //uma ou outra palavra é igual em inglês (o "Singleplayer" do holandês); a maioria não pode ser
                val same = states.filter { (_, id) -> texts.getString(id) == of(AppLanguage.ENGLISH, id) }.map { it.first }
                assertTrue("$l $same", same.size <= 2)
            }
        }
        //sem escolha, o do celular
        AllSettings.launcherLanguage.save(AppLanguage.FOLLOW_SYSTEM)
        assertEquals("Download", CryoDiscordPresence.inLauncherLanguage(app).getString(R.string.cryo_discord_download_button))
        RuntimeEnvironment.setQualifiers("ja"); assertEquals("ダウンロード", CryoDiscordPresence.inLauncherLanguage(app).getString(R.string.cryo_discord_download_button)); RuntimeEnvironment.setQualifiers("en")
    }

    /** Um Discord de mentira: guarda cada status que o Launcher manda. */
    private class FakeDiscord : IDiscordRpcService.Stub() {
        val frames: MutableList<JSONObject> = Collections.synchronizedList(ArrayList())
        override fun connect(applicationId: Long, version: String?, callback: IDiscordRpcCallback): IDiscordRpcConnection {
            callback.onFrame("""{"cmd":"DISPATCH","evt":"READY"}""")
            return object : IDiscordRpcConnection.Stub() {
                override fun sendFrame(frame: String) { frames += JSONObject(frame) }
                override fun disconnect() {}
            }
        }
        fun last(): JSONObject? = frames.lastOrNull()?.getJSONObject("args")?.optJSONObject("activity")
    }

    private fun settle() {
        val field = CryoDiscordPresence::class.java.getDeclaredField("main").apply { isAccessible = true }
        val looper = (field.get(CryoDiscordPresence) as android.os.Handler).looper
        repeat(3) { shadowOf(looper).idle(); shadowOf(Looper.getMainLooper()).idle() }
        repeat(12) { shadowOf(looper).idleFor(2, TimeUnit.SECONDS); shadowOf(Looper.getMainLooper()).idle() }
    }

    @Test
    fun whatDiscordReceives() {
        freshDiscordThread()
        val discord = FakeDiscord(); val name = ComponentName("com.discord", "com.discord.Rpc")
        shadowOf(app.packageManager).apply { addServiceIfNotPresent(name); addIntentFilterForService(name, IntentFilter("com.discord.socialsdk.rpc.IDiscordRpcService")) }
        shadowOf(app).setComponentNameAndServiceForBindService(name, discord)
        AllSettings.cryoDiscordPresence.save(true)
        fun button() = discord.last()!!.getJSONArray("buttons").getJSONObject(0).getString("label")
        for (l in languages) {
            AllSettings.launcherLanguage.save(l)
            CryoDiscordPresence.inLauncher(app, R.string.cryo_discord_state_download, opened = true); settle()
            val sent = checkNotNull(discord.last()) { "$l: nada chegou" }
            assertEquals(of(l, R.string.cryo_discord_download_button), button())
            assertEquals(of(l, R.string.cryo_discord_state_download), sent.getString("state")); assertEquals(of(l, R.string.cryo_discord_in_launcher), sent.getString("details"))
        }
        //no jogo, com o celular em inglês
        AllSettings.launcherLanguage.save(AppLanguage.BRAZILIAN_PORTUGUESE)
        CryoDiscordPresence.playing(app, "1.21.1 Fabric", ""); settle()
        assertEquals("Baixar", button()); assertEquals("1.21.1 Fabric", discord.last()!!.getString("details")); assertTrue(!discord.last()!!.has("state"))
        CryoDiscordPresence.updatePlayingState("No servidor: a.com"); settle(); assertEquals("No servidor: a.com", discord.last()!!.getString("state"))
        CryoDiscordPresence.inLauncher(app, R.string.cryo_discord_state_skin, opened = true); settle(); assertEquals("Trocando skin", discord.last()!!.getString("state"))
        CryoDiscordPresence.settingsChanged(app); settle(); assertEquals("Trocando skin", discord.last()!!.getString("state"))
        CryoDiscordPresence.stop(); settle(); AllSettings.launcherLanguage.save(AppLanguage.FOLLOW_SYSTEM)
    }

    /** O guarda-roupa abre, a janela das capas abre por cima dele, e cada uma fecha. */
    @Test
    fun windowsOnTop() {
        var skins by mutableStateOf(false); var capes by mutableStateOf(false)
        rule.setContent { if (skins) DiscordMoment.Show(R.string.cryo_discord_state_skin); if (capes) DiscordMoment.Show(R.string.cryo_discord_state_cape) }
        rule.waitForIdle(); assertNull(DiscordMoment.now)
        skins = true; rule.waitForIdle(); assertEquals(R.string.cryo_discord_state_skin, DiscordMoment.now)
        capes = true; rule.waitForIdle(); assertEquals(R.string.cryo_discord_state_cape, DiscordMoment.now)
        capes = false; rule.waitForIdle(); assertEquals(R.string.cryo_discord_state_skin, DiscordMoment.now)
        skins = false; rule.waitForIdle(); assertNull(DiscordMoment.now)
    }
}
