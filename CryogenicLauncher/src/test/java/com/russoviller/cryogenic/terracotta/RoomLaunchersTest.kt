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

package com.russoviller.cryogenic.terracotta

import android.app.Application
import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.google.gson.reflect.TypeToken
import com.russoviller.cryogenic.terracotta.profile.PlayerLauncher
import com.russoviller.cryogenic.terracotta.profile.PojarushPlayers
import com.russoviller.cryogenic.terracotta.profile.PojarushPlayers.Seen
import com.russoviller.cryogenic.terracotta.profile.TerracottaProfile
import com.russoviller.cryogenic.ui.preview.ShadowMMKV
import com.russoviller.cryogenic.ui.screens.game.multiplayer.ProfileListPanel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.IOException

/** A sala do Terracotta diz por qual launcher cada pessoa joga: Cryogenic, PojaRush ou o Terracotta puro. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w894dp-h413dp-land-xhdpi", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class RoomLaunchersTest {
    @get:Rule val rule = createComposeRule()
    private val asked = ArrayList<String>(); private var answer: () -> String = { "" }
    private val room = TerracottaState.TerracottaStateGson.fromJson<TerracottaState.Ready>(
        """{"state":"guest-ok","url":"127.0.0.1:25565","index":5,"profile_index":1,"profiles":[
            {"kind":"LOCAL","machine_id":"4352594db6ea7fe1ce6cab974aa1917c","name":"RussoViller","vendor":"Terracotta a57f15f, EasyTier v2.5.0-terracotta.2"},
            {"kind":"HOST","machine_id":"1c0954ce29e28c88ef6df93fe0839291","name":"Wanders","vendor":"Terracotta 050b551, EasyTier v2.5.0-terracotta.2"},
            {"kind":"GUEST","machine_id":"2c0954ce29e28c88ef6df93fe0839292","name":"AmigoFcl","vendor":"Terracotta 050b551, EasyTier v2.5.0-terracotta.2"},
            {"kind":"GUEST","machine_id":"4352595012345678123456789abcdef0","name":"AmigoPc","vendor":"Terracotta 0.4.2, EasyTier v2.5.0-terracotta.2"},
            {"kind":"GUEST","machine_id":"3c0954ce29e28c88ef6df93fe0839293","name":"Steve","vendor":"Terracotta 0.4.2, EasyTier v2.5.0-terracotta.2"}]}""",
        object : TypeToken<TerracottaState.Ready>() {}.type
    ).let { it as TerracottaState.GuestOK }.profiles!!
    private val names = listOf("Wanders", "AmigoFcl", "Steve")

    private fun serve(text: () -> String) {
        PojarushPlayers.forget(); answer = text
        PojarushPlayers.request = { url, body -> if (body == null) """{"api": "https://exemplo.dev"}""" else { asked += "$url $body"; answer() } }
    }
    @After fun stop() { PojarushPlayers.forget() }
    private fun launchers() = room.map { PlayerLauncher.of(it, PojarushPlayers.seen.value) }

    @Test fun eachOneByTheirLauncher() = runBlocking {
        serve { "Wanders\t1\t\t\t0\nSteve\t1\t\t\t0\n" }
        assertEquals(listOf(PlayerLauncher.CRYOGENIC, PlayerLauncher.TERRACOTTA, PlayerLauncher.TERRACOTTA, PlayerLauncher.CRYOGENIC, PlayerLauncher.TERRACOTTA), launchers())
        PojarushPlayers.look(names, 1_000L)
        assertEquals("""https://exemplo.dev/players {"text":true,"names":[["Wanders",""],["AmigoFcl",""],["Steve",""]]}""", asked.single())
        //o Steve do PC só tem o mesmo nome de alguém que joga pelo PojaRush
        assertEquals(listOf(PlayerLauncher.CRYOGENIC, PlayerLauncher.POJARUSH, PlayerLauncher.TERRACOTTA, PlayerLauncher.CRYOGENIC, PlayerLauncher.TERRACOTTA), launchers())
        assertEquals(listOf("PojaRush", "Terracotta", "Terracotta 0.4.2"), listOf(1, 2, 4).map { PlayerLauncher.label(launchers()[it], room[it].vendor) })
        //quem ainda não abriu o jogo: o nome é de lá e o núcleo também
        serve { "Wanders\t0\t\t\t0\n" }; PojarushPlayers.look(names, 1_000L); assertEquals(PlayerLauncher.POJARUSH, launchers()[1])
        assertEquals(mapOf("Wanders" to Seen.HAS), PojarushPlayers.seen.value)
    }

    @Test fun asksLittleAndForgivesSilence() = runBlocking {
        serve { "Wanders\t1\t\t\t0\n" }
        PojarushPlayers.look(names, 0L); for (t in 1..19) PojarushPlayers.look(names, t * 1_000L); assertEquals(1, asked.size)
        //quem não joga por ele é perguntado de novo depois; quem joga, bem depois
        PojarushPlayers.look(names, 21_000L); assertEquals(2, asked.size); assertTrue(asked[1], "Wanders" !in asked[1] && "AmigoFcl" in asked[1])
        serve { throw IOException("fora do ar") }; asked.clear()
        PojarushPlayers.look(names, 0L); PojarushPlayers.look(names, 10_000L); assertEquals(1, asked.size); assertEquals(emptyMap<String, Seen>(), PojarushPlayers.seen.value)
        answer = { "Wanders\t1\t\t\t0\n" }; PojarushPlayers.look(names, 31_000L); assertEquals(Seen.PLAYING, PojarushPlayers.seen.value["Wanders"])
    }

    @Test fun theRoomShowsThem() {
        serve { "Wanders\t1\t\t\t0\n" }
        rule.mainClock.autoAdvance = false
        rule.setContent { MaterialTheme(darkColorScheme()) { Box(Modifier.fillMaxSize().background(Color(0xFF101626)).padding(16.dp)) { ProfileListPanel("Jogadores na sala", room, Modifier.fillMaxSize()) } } }
        repeat(12) { rule.mainClock.advanceTimeBy(300); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(40) }; rule.waitForIdle()
        System.getProperty("cryo.previewDir")?.let { File(it).apply { mkdirs() } }?.let { d -> File(d, "sala_launchers.png").outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } }
        rule.onNodeWithText("PojaRush: 1").assertIsDisplayed(); rule.onNodeWithText("Cryogenic Launcher: 2").assertIsDisplayed(); rule.onNodeWithText("Terracotta: 2").assertIsDisplayed()
    }

    /** -Dcryo.pojarushLive=1: o servidor de verdade responde, e no formato que lemos */
    @Test fun theRealServerAnswers() = runBlocking {
        org.junit.Assume.assumeTrue(System.getProperty("cryo.pojarushLive") != null)
        PojarushPlayers.forget()
        val field = PojarushPlayers::class.java.getDeclaredMethod("send", String::class.java, String::class.java).apply { isAccessible = true }
        PojarushPlayers.request = { url, body -> field.invoke(PojarushPlayers, url, body) as String }
        PojarushPlayers.look(listOf("WandersTest3", "RussoViller", "NinguemTemEsse9"))
        println("servidor do PojaRush: ${PojarushPlayers.seen.value}")
    }
}
