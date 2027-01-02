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
import android.os.DeadObjectException
import android.os.Looper
import com.discord.socialsdk.rpc.IDiscordRpcCallback
import com.discord.socialsdk.rpc.IDiscordRpcConnection
import com.discord.socialsdk.rpc.IDiscordRpcService
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.ui.preview.ShadowMMKV
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Collections
import java.util.concurrent.TimeUnit

/**
 * O que a pessoa deixou de fazer sai do Discord, sempre. O Discord de mentira é exigente como o de verdade: cada conexão tem o seu status,
 * e ele só sai com "activity": null escrito. Desligar sem isso deixa o status lá.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en", shadows = [ShadowMMKV::class], instrumentedPackages = ["com.tencent.mmkv"])
class DiscordEndsTest {
    private val app get() = RuntimeEnvironment.getApplication()

    private inner class FakeDiscord : IDiscordRpcService.Stub() {
        inner class Talk(val appId: Long, val callback: IDiscordRpcCallback) : IDiscordRpcConnection.Stub() {
            @Volatile var showing: JSONObject? = null
            @Volatile var closed = false
            override fun sendFrame(frame: String) {
                if (dead) throw DeadObjectException()
                val json = JSONObject(frame); val args = json.getJSONObject("args"); val nonce = json.getString("nonce")
                val clears = args.has("activity") && args.isNull("activity")
                frames += if (clears) "clear" else args.optJSONObject("activity")?.let { it.optString("state").ifEmpty { it.optString("details") } } ?: "?"
                if (clears && refuseClears > 0) {
                    refuseClears--
                    callback.onFrame("""{"cmd":"SET_ACTIVITY","evt":"ERROR","nonce":"$nonce","data":{"code":5000,"message":"You are being rate limited"}}""")
                    return
                }
                if (mute) return
                if (clears) showing = null else args.optJSONObject("activity")?.let { showing = it }
                callback.onFrame("""{"cmd":"SET_ACTIVITY","evt":null,"nonce":"$nonce","data":{}}""")
            }
            override fun disconnect() { closed = true; frames += "disconnect" }
        }

        val frames: MutableList<String> = Collections.synchronizedList(ArrayList())
        val talks: MutableList<Talk> = Collections.synchronizedList(ArrayList())
        @Volatile var refuseClears = 0
        @Volatile var mute = false
        @Volatile var dead = false

        override fun connect(applicationId: Long, version: String?, callback: IDiscordRpcCallback): IDiscordRpcConnection {
            if (dead) throw DeadObjectException()
            callback.onFrame("""{"cmd":"DISPATCH","evt":"READY"}""")
            return Talk(applicationId, callback).also { talks += it }
        }

        /** O que os amigos veem agora: tudo o que ninguém apagou, em qualquer conexão. */
        val visible get() = talks.mapNotNull { it.showing }.map { it.optString("state").ifEmpty { it.optString("details") } }
    }

    private lateinit var discord: FakeDiscord
    private val presence = CryoDiscordPresence
    private fun field(name: String) = CryoDiscordPresence::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val looper get() = (field("main").get(presence) as android.os.Handler).looper

    /** Deixa passar [seconds] segundos. */
    private fun pass(seconds: Long = 0L) {
        repeat(3) { shadowOf(looper).idle(); shadowOf(Looper.getMainLooper()).idle() }
        repeat((seconds * 2).toInt()) { shadowOf(looper).idleFor(500, TimeUnit.MILLISECONDS); shadowOf(Looper.getMainLooper()).idle() }
        repeat(2) { shadowOf(looper).idle(); shadowOf(Looper.getMainLooper()).idle() }
    }

    @Before
    fun open() {
        freshDiscordThread()
        discord = FakeDiscord()
        val name = ComponentName("com.discord", "com.discord.Rpc")
        shadowOf(app.packageManager).apply { addServiceIfNotPresent(name); addIntentFilterForService(name, IntentFilter("com.discord.socialsdk.rpc.IDiscordRpcService")) }
        shadowOf(app).setComponentNameAndServiceForBindService(name, discord)
        AllSettings.cryoDiscordPresence.save(true)
    }

    @After
    fun close() { presence.stop(); pass(30) }

    private val page get() = app.getString(R.string.cryo_discord_state_download)

    @Test
    fun leavingTheLauncherClearsTheStatus() {
        presence.inLauncher(app, R.string.cryo_discord_state_download, opened = true); pass(1)
        assertEquals(listOf(page), discord.visible)
        presence.launcherStopped(); pass()
        assertEquals(emptyList<String>(), discord.visible)
        //primeiro apaga, e só com a resposta desliga; o serviço é solto uns segundos depois
        assertEquals(listOf(page, "clear", "disconnect"), discord.frames)
        assertNotNull(field("link").get(presence)); pass(6); assertNull(field("link").get(presence))
        //uma troca de seção atrasada não traz o status de volta com o Launcher fora da tela
        presence.inLauncher(app, R.string.cryo_discord_state_settings); pass(10)
        assertEquals(emptyList<String>(), discord.visible)
        presence.inLauncher(app, R.string.cryo_discord_state_settings, opened = true); pass(1)
        assertEquals(listOf(app.getString(R.string.cryo_discord_state_settings)), discord.visible)
    }

    @Test
    fun theGameTakesOverAndEnds() {
        presence.inLauncher(app, R.string.cryo_discord_state_home, opened = true); pass(1)
        presence.handoffToGame()
        //a tela do Launcher ainda se mexe enquanto o jogo abre
        presence.inLauncher(app, R.string.cryo_discord_state_idle); pass(2)
        assertEquals(emptyList<String>(), discord.visible)
        pass(21); presence.playing(app, "1.21.11 Fabric", ""); pass(1)
        assertEquals(listOf("1.21.11 Fabric"), discord.visible)
        //troca de servidor e volta para o menu: vale sempre o último
        presence.updatePlayingState("On a.com", "a.com"); presence.updatePlayingState("On b.com", "b.com"); pass(3)
        assertEquals(listOf("On b.com"), discord.visible)
        pass(8); presence.updatePlayingState(""); pass(3); assertEquals(listOf("1.21.11 Fabric"), discord.visible)
        //o processo vai morrer: só segue depois de o Discord confirmar
        presence.stopAndWait(5_000L)
        assertEquals(emptyList<String>(), discord.visible)
    }

    @Test
    fun aRefusedClearIsTriedAgain() {
        presence.inLauncher(app, R.string.cryo_discord_state_download, opened = true); pass(1)
        discord.refuseClears = 2
        presence.launcherStopped(); pass(1); assertEquals(listOf(page), discord.visible)
        pass(12); assertEquals(emptyList<String>(), discord.visible)
    }

    @Test
    fun withoutAnswersItLetsGoInTheEnd() {
        presence.inLauncher(app, R.string.cryo_discord_state_download, opened = true); pass(1)
        discord.mute = true
        presence.launcherStopped(); pass(15)
        assertEquals(4, discord.frames.count { it == "clear" }); assertTrue(discord.talks.single().closed); assertNull(field("link").get(presence))
    }

    @Test
    fun comingBackWhileClearing() {
        presence.inLauncher(app, R.string.cryo_discord_state_download, opened = true); pass(1)
        discord.mute = true; presence.launcherStopped(); pass()
        discord.mute = false; presence.inLauncher(app, R.string.cryo_discord_state_skin, opened = true); pass(8)
        assertEquals(listOf(app.getString(R.string.cryo_discord_state_skin)), discord.visible)
        presence.launcherStopped(); pass(1); assertEquals(emptyList<String>(), discord.visible)
    }

    @Test
    fun aLateCloseOfTheOldConnectionDoesNotTouchTheNewOne() {
        presence.inLauncher(app, R.string.cryo_discord_state_download, opened = true); pass(1)
        val old = discord.talks.single()
        presence.reconnect(app); pass(1)
        assertEquals(2, discord.talks.size)
        old.callback.onClose(1000, "bye"); pass(1)
        assertNotNull(field("session").get(presence)); assertEquals(listOf(page), discord.visible)
        presence.launcherStopped(); pass(1); assertEquals(emptyList<String>(), discord.visible)
    }

    @Test
    fun theDiscordProcessDies() {
        presence.playing(app, "1.21.11 Fabric", ""); pass(1)
        val link = field("link").get(presence)!!
        discord.dead = true; discord.talks.clear()
        presence.updatePlayingState("On a.com"); pass()
        //a mesma queda chega por todos os lados
        (link.javaClass.getDeclaredField("death").apply { isAccessible = true }.get(link) as android.os.IBinder.DeathRecipient).binderDied()
        (link as android.content.ServiceConnection).apply { onServiceDisconnected(null); onBindingDied(null) }
        pass()
        assertEquals(1, field("failures").getInt(presence)); assertNull(field("link").get(presence))
        //ainda caído na primeira tentativa: espera mais, e não desiste do ID do Launcher
        pass(31); assertEquals(2, field("failures").getInt(presence)); pass(20); assertEquals(2, field("failures").getInt(presence))
        discord.dead = false; pass(45)
        assertEquals(CryoDiscordPresence.CRYOGENIC_APP_ID, discord.talks.single().appId)
        assertEquals(listOf("On a.com"), discord.visible)
        //cada espera é maior que a anterior, com limite
        assertEquals(listOf(30L, 60L, 120L, 900L), listOf(1, 2, 3, 40).map { presence.retryDelay(it, true) / 1000 }); assertEquals(15_000L, presence.retryDelay(1, false))
    }

    @Test
    fun aBurstStaysUnderTheLimitAndEndsRight() {
        presence.playing(app, "1.21.11", ""); pass(1)
        for (i in 1..30) { presence.updatePlayingState("On server$i.com"); pass() }
        pass(5); assertTrue("${discord.frames}", discord.frames.size <= 5)
        pass(40); assertEquals(listOf("On server30.com"), discord.visible)
        presence.stop(); pass(1); assertFalse(discord.visible.isNotEmpty())
    }

    @Test
    fun theGameTellsWhereThePlayerIs() {
        presence.playing(app, "1.21.11", ""); pass(1)
        //sem ligar o log do jogo, que é nativo
        CryoServerWatcher::class.java.getDeclaredField("appContext").apply { isAccessible = true }.set(CryoServerWatcher, app)
        CryoServerWatcher.fromGame("server", "play.a.com:25565"); pass(3)
        assertEquals(listOf(app.getString(R.string.cryo_discord_state_server, "play.a.com")), discord.visible)
        //saiu para o menu, coisa que a maioria das versões não escreve no log
        CryoServerWatcher.fromGame("menu", ""); pass(3); assertEquals(listOf("1.21.11"), discord.visible)
        CryoServerWatcher.fromGame("server", "203.0.113.9:25570"); pass(8)
        assertEquals(listOf(app.getString(R.string.cryo_discord_state_server, app.getString(R.string.cryo_discord_server_private))), discord.visible)
        CryoServerWatcher.fromGame("single", ""); pass(25); assertEquals(listOf(app.getString(R.string.cryo_discord_state_singleplayer)), discord.visible)
        assertEquals("a.com" to "25570", CryoServerWatcher.split("a.com:25570")); assertEquals("a.com" to "", CryoServerWatcher.split(" a.com "))
        assertEquals("2001:db8::1" to "25566", CryoServerWatcher.split("[2001:db8::1]:25566")); assertEquals("2001:db8::1" to "", CryoServerWatcher.split("2001:db8::1"))
    }
}

/** O Robolectric encerra as threads entre um teste e outro, e o Launcher só tem um CryoDiscordPresence: cada teste começa com a thread dele viva. */
internal fun freshDiscordThread() {
    val field = CryoDiscordPresence::class.java.getDeclaredField("main").apply { isAccessible = true }
    val unsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null) as sun.misc.Unsafe
    @Suppress("DEPRECATION") val base = unsafe.staticFieldBase(field)
    @Suppress("DEPRECATION") val offset = unsafe.staticFieldOffset(field)
    unsafe.putObjectVolatile(base, offset, android.os.Handler(android.os.HandlerThread("cryo-discord-test").apply { start() }.looper))
    //e o relógio volta ao zero
    fun state(name: String) = CryoDiscordPresence::class.java.getDeclaredField(name).apply { isAccessible = true }
    (state("sends").get(CryoDiscordPresence) as MutableCollection<*>).clear()
    state("limitedUntil").setLong(CryoDiscordPresence, 0L); state("nextTry").setLong(CryoDiscordPresence, 0L); state("failures").setInt(CryoDiscordPresence, 0)
}
