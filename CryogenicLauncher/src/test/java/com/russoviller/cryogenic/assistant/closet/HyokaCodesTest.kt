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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest
import java.time.Instant

/** Os códigos da loja: o prazo, a hora da internet, e o que foi guardado só vale no celular em que foi resgatado. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class HyokaCodesTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = context.getSharedPreferences("hyoka_closet", Context.MODE_PRIVATE)
    private val code = HyokaCode.SUMMER_2027
    private var vault = "este celular"
    private val inTime = Instant.parse("2027-01-15T12:00:00Z").toEpochMilli()

    private fun clock(vararg at: Long?) { val all = at.toList(); var i = 0; TrueTime.reader = { synchronized(all) { all.getOrNull(i++) } } }
    private fun servers(at: Long?) { TrueTime.reader = { at } }

    @Before fun setUp() {
        DeviceSeal.maker = { MessageDigest.getInstance("SHA-256").digest("$vault|$it".toByteArray()).joinToString("") { b -> "%02x".format(b) } }
        prefs.edit().clear().commit(); runBlocking { HyokaCloset.load(context) }
    }
    @After fun tearDown() { prefs.edit().clear().commit(); runBlocking { HyokaCloset.load(context) } }

    private fun redeem(typed: String = code.text) = runBlocking { HyokaCloset.redeem(context, typed) }.first

    @Test fun theDeadlineIsTheEndOfFebruaryFirstInBrasilia() =
        assertEquals(java.time.ZonedDateTime.of(2027, 2, 2, 0, 0, 0, 0, java.time.ZoneId.of("America/Sao_Paulo")).toInstant().toEpochMilli(), code.until)

    @Test fun theCodeGivesTheSkinAndTheHat() {
        servers(inTime); assertFalse(HyokaCloset.has(HyokaItem.SUMMER))
        assertEquals(Redeemed.WON, redeem()); assertTrue(HyokaCloset.has(HyokaItem.SUMMER)); assertTrue(HyokaCloset.has(HyokaItem.BEACH_HAT))
        runBlocking { HyokaCloset.load(context) }; assertTrue("reabrindo", HyokaCloset.has(HyokaItem.SUMMER))
        assertEquals(Redeemed.MINE, redeem())
    }

    @Test fun typedAnyWay() { for (t in listOf("hyokasummervibes2027", " HYOKA SUMMER VIBES 2027 ", "Hyoka-Summer-Vibes-2027", "ＨＹＯＫＡSUMMERVIBES2027")) assertEquals(t, code, HyokaCode.find(t)) }

    @Test fun wrongCodes() { servers(inTime); for (t in listOf("", "HYOKASUMMERVIBES2026", "HYOKASUMMERVIBE2027", "HYOKA", "summer")) assertEquals(t, Redeemed.WRONG, redeem(t)) }

    @Test fun lastMinuteAndRightAfter() {
        servers(code.until); assertEquals(Redeemed.LATE, redeem())
        servers(code.until + 86_400_000L * 30); assertEquals(Redeemed.LATE, redeem()); assertFalse(HyokaCloset.has(HyokaItem.SUMMER))
        servers(code.until - 30_000L); assertEquals(Redeemed.WON, redeem())
    }

    /** o relógio do celular não entra na conta: só os servidores */
    @Test fun theClockOfThePhoneDoesNotMatter() {
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofDays(1)); servers(code.until + 1000); assertEquals(Redeemed.LATE, redeem())
    }

    @Test fun withoutInternetNothingIsRedeemed() { servers(null); assertEquals(Redeemed.OFFLINE, redeem()); assertFalse(HyokaCloset.has(HyokaItem.SUMMER)) }

    /** um servidor sozinho, ou dois que não concordam, não bastam */
    @Test fun twoServersHaveToAgree() {
        clock(inTime, null, null, null, null); assertEquals(Redeemed.OFFLINE, redeem())
        clock(inTime, code.until + 9_000_000L, null, null, null); assertEquals(Redeemed.OFFLINE, redeem())
        //um mentindo que ainda é janeiro e os outros na hora certa: vale a dos que concordam
        clock(inTime, code.until + 1000, code.until + 2000, null, null); assertEquals(Redeemed.LATE, redeem())
        assertNull(TrueTime.agree(listOf(5L))); assertEquals(1_500L, TrueTime.agree(listOf(1_000L, 90_000_000L, 2_000L)))
    }

    /** mudar o arquivo à mão, ou trazer o de outro celular, não dá nada */
    @Test fun whatIsSavedCannotBeMadeUp() {
        fun load(line: String): Boolean { prefs.edit().putString("codes", line).commit(); runBlocking { HyokaCloset.load(context) }; return HyokaCloset.has(HyokaItem.SUMMER) }
        assertFalse(load("1|SUMMER_2027|$inTime|")); assertFalse(load("1|SUMMER_2027|$inTime|abc")); assertFalse(load("SUMMER_2027"))
        servers(inTime); prefs.edit().clear().commit(); runBlocking { HyokaCloset.load(context) }; assertEquals(Redeemed.WON, redeem())
        val good = prefs.getString("codes", null)!!; assertTrue(load(good))
        assertFalse("outra data", load(good.replace("$inTime", "${inTime + 1}")))
        vault = "outro celular"; assertFalse("copiado", load(good)); vault = "este celular"; assertTrue(load(good))
        //um selo de verdade com data depois do prazo também não entra
        val late = "1|SUMMER_2027|${code.until + 5}"; assertFalse(load("$late|${DeviceSeal.of(late)}"))
    }

    @Test fun whatSheWears() {
        assertEquals(HyokaItem.ORIGINAL, HyokaCloset.wearing(WearSlot.SKIN)); assertNull(HyokaCloset.wearing(WearSlot.HEAD))
        HyokaCloset.wear(HyokaItem.SUMMER); assertEquals("sem ter", HyokaItem.ORIGINAL, HyokaCloset.wearing(WearSlot.SKIN))
        for (slot in WearSlot.entries) assertTrue(HyokaItem.entries.filter { it.slot == slot && it.free }.size <= 1)
        assertTrue(HyokaItem.entries.map { it.id }.let { it.size == it.toSet().size }); assertTrue(HyokaCode.entries.all { c -> HyokaCode.find(c.text) == c })
    }
}
