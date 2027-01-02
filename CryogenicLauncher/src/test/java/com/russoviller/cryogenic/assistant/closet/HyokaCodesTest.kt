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
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant

/** Os códigos da loja: o prazo, a hora da internet, a chave que o GitHub apaga no fim, e o que foi guardado só vale no celular em que foi resgatado. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class HyokaCodesTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = context.getSharedPreferences("hyoka_closet", Context.MODE_PRIVATE)
    private val code = HyokaCode.SUMMER_2027
    private val github = FakeGitHub()
    private val inTime = Instant.parse("2027-01-15T12:00:00Z").toEpochMilli()

    private fun clock(vararg at: Long?) { val all = at.toList(); var i = 0; TrueTime.reader = { synchronized(all) { all.getOrNull(i++) } } }
    private fun servers(at: Long?) { TrueTime.reader = { at } }

    @Before fun setUp() { github.install(); prefs.edit().clear().commit(); runBlocking { HyokaEvents.refresh(); HyokaCloset.load(context) } }
    @After fun tearDown() { prefs.edit().clear().commit(); runBlocking { HyokaCloset.load(context) } }

    private fun redeem(typed: String = code.text) = runBlocking { HyokaCloset.redeem(context, typed) }.first
    private fun reopen() = runBlocking { HyokaCloset.load(context) }

    @Test fun theDeadlineIsTwoDaysAfterTheSummer() {
        assertEquals(java.time.ZonedDateTime.of(2027, 3, 23, 0, 0, 0, 0, java.time.ZoneId.of("America/Sao_Paulo")).toInstant().toEpochMilli(), code.until)
        //o outono começa em 20/03/2027 às 17:25 de Brasília
        val autumn = Instant.parse("2027-03-20T20:25:00Z").toEpochMilli(); assertTrue((code.until - autumn) / 86_400_000f in 1f..2.5f)
    }

    /** o caderno que está no repositório é lido pelo app, e diz o mesmo prazo que ele */
    @Test fun theBookInTheRepositoryIsRead() {
        val book = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "events/hyoka.json") }.first { it.exists() }
        val event = HyokaEvents.read(book.readText()).getValue(code.id); assertEquals(code.until, event.ends); assertEquals("hyoka-events", event.files)
    }

    @Test fun theCodeGivesTheSkinAndTheHat() {
        servers(inTime); assertFalse(HyokaCloset.has(HyokaItem.SUMMER))
        assertEquals(Redeemed.WON, redeem()); assertTrue(HyokaCloset.has(HyokaItem.SUMMER)); assertTrue(HyokaCloset.has(HyokaItem.BEACH_HAT))
        //depois disso não precisa mais de internet nem do evento
        github.online = false; github.key = false; reopen(); assertTrue("reabrindo", HyokaCloset.has(HyokaItem.SUMMER)); assertEquals(Redeemed.MINE, redeem())
    }

    @Test fun typedAnyWay() { servers(inTime); for (t in listOf("hyokasummervibes2027", " HYOKA SUMMER VIBES 2027 ", "Hyoka-Summer-Vibes-2027", "ＨＹＯＫＡSUMMERVIBES2027")) { assertEquals(t, code, HyokaCode.find(t)); prefs.edit().clear().commit(); reopen(); assertEquals(t, Redeemed.WON, redeem(t)) } }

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

    /** O que segura de verdade: com a chave apagada, mentir a hora, o prazo ou que o evento está aberto não serve para nada. */
    @Test fun withTheKeyErasedNothingOpensIt() {
        github.key = false; servers(inTime)
        github.open = false; assertEquals(Redeemed.LATE, redeem()); assertFalse(HyokaCloset.has(HyokaItem.SUMMER))
        //nem um Launcher mexido, que pula todas as checagens e vai direto pedir a chave, consegue
        runBlocking { HyokaEvents.refresh(); assertEquals(HyokaEvents.Ticket.Erased, HyokaEvents.ticket(code, code.text)) }
        github.open = true; github.ends = code.until + 86_400_000L * 365; assertEquals(Redeemed.SILENT, redeem()); assertFalse(HyokaCloset.has(HyokaItem.SUMMER))
    }

    /** o GitHub manda no prazo: dá para encurtar ou esticar sem outro APK */
    @Test fun gitHubDecidesTheDeadline() {
        github.ends = inTime - 1; servers(inTime); assertEquals(Redeemed.LATE, redeem())
        github.ends = code.until + 86_400_000L * 10; servers(code.until + 86_400_000L); assertEquals(Redeemed.WON, redeem())
    }

    @Test fun withoutInternetNothingIsRedeemed() {
        servers(null); assertEquals(Redeemed.OFFLINE, redeem()); assertFalse(HyokaCloset.has(HyokaItem.SUMMER))
        servers(inTime); github.online = false; assertEquals(Redeemed.SILENT, redeem()); assertFalse(HyokaCloset.has(HyokaItem.SUMMER))
    }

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
        fun load(line: String): Boolean { prefs.edit().putString("keys", line).commit(); reopen(); return HyokaCloset.has(HyokaItem.SUMMER) }
        assertFalse(load("summer_2027|")); assertFalse(load("summer_2027|abc")); assertFalse(load("SUMMER_2027")); assertFalse(load("summer_2027|" + java.util.Base64.getEncoder().encodeToString(ByteArray(60))))
        servers(inTime); prefs.edit().clear().commit(); reopen(); assertEquals(Redeemed.WON, redeem())
        val good = prefs.getString("keys", null)!!; assertTrue(load(good)); assertFalse("a chave não fica à vista", "AwoRGB8m" in good)
        github.phone = "outro celular"; assertFalse("copiado", load(good)); github.phone = "este celular"; assertTrue(load(good))
        //uma caixa de verdade, feita neste celular, mas com uma chave inventada
        assertFalse(load("summer_2027|" + java.util.Base64.getEncoder().encodeToString(DeviceSeal.vault.close(ByteArray(32), code.id))))
    }

    /** -Dcryo.eventKey=<arquivo>: a chave de verdade do evento abre com o código, e só com ele (ela nunca entra no repositório) */
    @Test fun theRealKeyOpensWithTheCode() {
        val file = System.getProperty("cryo.eventKey")?.let(::File); assumeTrue(file != null && file.exists()); val text = file!!.readText(); HyokaEvents.proof = { it.proof }
        val key = HyokaEvents.unlock(text, code.id, code.text); assertEquals(32, key.size); assertTrue(HyokaEvents.genuine(code, key)); assertFalse(HyokaEvents.genuine(code, ByteArray(32)))
        assertTrue(runCatching { HyokaEvents.unlock(text, code.id, "HYOKASUMMERVIBES2026") }.isFailure); assertTrue(runCatching { HyokaEvents.unlock(text, "outro", code.text) }.isFailure)
        assertArrayEquals(key, HyokaEvents.unlock(text, code.id, code.text))
    }

    private fun until(what: String, done: () -> Boolean) { val end = System.currentTimeMillis() + 8_000; while (!done() && System.currentTimeMillis() < end) Thread.sleep(10); assertTrue(what, done()) }

    /** A skin não vem no app: ela é baixada depois do resgate, fica no celular fechada, e só abre com a chave guardada nele. */
    @Test fun theSkinComesAfterTheCode() {
        servers(inTime); HyokaCloset.wear(HyokaItem.SUMMER); assertEquals(HyokaLook.ORIGINAL, HyokaCloset.look); assertEquals(0, github.packs)
        assertEquals(Redeemed.WON, redeem()); until("baixou") { HyokaPacks.state(code) == HyokaPacks.State.Here }; assertEquals(1, github.packs)
        HyokaCloset.wear(HyokaItem.SUMMER); HyokaCloset.wear(HyokaItem.BEACH_HAT); assertEquals(HyokaLook.SUMMER, HyokaCloset.look); assertTrue(HyokaCloset.hat)
        fun opened() = runBlocking { HyokaCloset.openPack(context) }
        assertArrayEquals(github.files["hyoka.glb"], opened()!!.bytes("hyoka.glb")); assertTrue(HyokaPacks.hasVoice("a.mp3"))
        //outro dia, sem internet e com o evento encerrado: continua lá, sem baixar de novo
        HyokaPacks.release(); github.online = false; github.key = false; github.open = false; reopen(); assertEquals(HyokaLook.SUMMER, HyokaCloset.look); assertEquals(1, github.packs); assertTrue(opened() != null)
        //só o chapéu, na skin de sempre: o pacote é o mesmo
        HyokaCloset.wear(HyokaItem.ORIGINAL); assertEquals(HyokaLook.ORIGINAL, HyokaCloset.look); assertTrue(opened() != null); HyokaCloset.takeOff(WearSlot.HEAD); assertNull(opened())
        //estragado no celular: volta para a de sempre e baixa outra vez
        HyokaCloset.wear(HyokaItem.SUMMER); HyokaPacks.release(); val f = java.io.File(context.filesDir, "hyoka_skins/${code.pack}"); f.writeBytes(f.readBytes().also { it[500] = (it[500] + 1).toByte() })
        assertNull(opened()); assertEquals(HyokaLook.ORIGINAL, HyokaCloset.look); github.online = true; HyokaCloset.get(context, code); until("baixou de novo") { HyokaPacks.state(code) == HyokaPacks.State.Here }; assertEquals(HyokaLook.SUMMER, HyokaCloset.look)
    }

    @Test fun whenTheDownloadFails() {
        servers(inTime); github.pack = false; assertEquals(Redeemed.WON, redeem()); until("falhou") { HyokaPacks.state(code) == HyokaPacks.State.Failed }
        HyokaCloset.wear(HyokaItem.SUMMER); assertEquals(HyokaItem.ORIGINAL, HyokaCloset.wearing(WearSlot.SKIN)); assertTrue("é da pessoa do mesmo jeito", HyokaCloset.has(HyokaItem.SUMMER))
        //o pacote de outro evento não entra no lugar
        github.pack = true; val good = github.files; HyokaPacks.download = { _, to, _ -> to.writeBytes(TestPack.make(ByteArray(32), good)) }; HyokaCloset.get(context, code); until("recusou") { HyokaPacks.state(code) == HyokaPacks.State.Failed }
        github.install(); reopen(); until("abrir de novo baixa sozinho") { HyokaPacks.state(code) == HyokaPacks.State.Here }
    }

    @Test fun whatSheWears() {
        assertEquals(HyokaItem.ORIGINAL, HyokaCloset.wearing(WearSlot.SKIN)); assertNull(HyokaCloset.wearing(WearSlot.HEAD))
        HyokaCloset.wear(HyokaItem.SUMMER); assertEquals("sem ter", HyokaItem.ORIGINAL, HyokaCloset.wearing(WearSlot.SKIN))
        for (slot in WearSlot.entries) assertTrue(HyokaItem.entries.filter { it.slot == slot && it.free }.size <= 1)
        assertTrue(HyokaItem.entries.map { it.id }.let { it.size == it.toSet().size }); assertTrue(HyokaCode.entries.all { c -> HyokaCode.find(c.text) == c })
    }
}
