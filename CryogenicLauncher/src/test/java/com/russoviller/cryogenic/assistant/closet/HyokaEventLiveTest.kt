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
package com.russoviller.cryogenic.assistant.closet

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.HttpURLConnection
import java.net.URL

/**
 * O evento no GitHub de verdade (-Dcryo.liveEvent=sim): resgata com a hora, o caderno e a chave que estão no ar agora. Com
 * -Dcryo.liveEvent=<id>:<código> só diz se a chave daquele evento ainda abre ou se o GitHub já apagou ela.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class HyokaEventLiveTest {
    private val asked get() = System.getProperty("cryo.liveEvent")
    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 15_000; readTimeout = 15_000; setRequestProperty("Cache-Control", "no-cache") }
    private fun get(url: String): HyokaEvents.Reply? = runCatching { open(url).run { val n = responseCode; HyokaEvents.Reply(n, (if (n < 400) inputStream else errorStream)?.use { it.readBytes() } ?: ByteArray(0)) } }.onFailure { println("$url: $it") }.getOrNull()

    @Test fun redeemForReal() {
        assumeTrue(asked == "sim"); val context = ApplicationProvider.getApplicationContext<Context>(); val fake = FakeGitHub().install(); val code = HyokaCode.SUMMER_2027
        //só o cofre do celular é de mentira
        HyokaEvents.fetch = ::get; HyokaEvents.proof = { it.proof }; fake.asked.clear()
        TrueTime.reader = { place -> runCatching { open(place).run { responseCode; date.takeIf { it > 0 } } }.getOrNull() }
        context.getSharedPreferences("hyoka_closet", 0).edit().clear().commit(); runBlocking { HyokaCloset.load(context) }
        println("hora da internet: ${runBlocking { TrueTime.ask() }?.let { java.time.Instant.ofEpochMilli(it) }}")
        assertEquals(Redeemed.WRONG, runBlocking { HyokaCloset.redeem(context, "HYOKASUMMERVIBES2026") }.first)
        assertEquals(Redeemed.WON, runBlocking { HyokaCloset.redeem(context, "hyoka summer vibes 2027") }.first); assertTrue(HyokaCloset.has(HyokaItem.SUMMER))
        println("resgate de verdade: WON; prazo no GitHub: ${java.time.Instant.ofEpochMilli(HyokaEvents.ends(code))}")
    }

    @Test fun isTheKeyStillThere() {
        val (id, typed) = asked?.takeIf { ':' in it }?.split(':') ?: run { assumeTrue(false); return }
        val reply = get(HyokaEvents.shelf + "hyoka-events/$id.key"); println("chave de $id: HTTP ${reply?.code}")
        println(if (reply?.code == 200) "abre: ${HyokaEvents.unlock(String(reply.body), id, typed).size == 32}" else "não existe mais: ninguém abre")
        assertTrue(reply != null)
    }
}
