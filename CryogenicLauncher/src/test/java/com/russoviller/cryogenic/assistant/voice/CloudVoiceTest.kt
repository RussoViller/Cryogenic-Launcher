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

package com.russoviller.cryogenic.assistant.voice

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.russoviller.cryogenic.assistant.Lang
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

/** A voz da nuvem contra um serviço de mentira: ela fala enquanto o som chega, insiste quando falha e nunca troca de voz. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, shadows = [Speaker::class])
class CloudVoiceTest {
    private lateinit var server: HttpServer
    private val asked = CopyOnWriteArrayList<String>()
    private val said = CopyOnWriteArrayList<Pair<Boolean, Long>>()
    private val errors = CopyOnWriteArrayList<String>()
    /** o que o serviço responde em cada pedido: código, espera até o começo (ms), segundos de som, quantas vezes mais rápido que a fala, onde cai */
    private class Answer(val code: Int = 200, val first: Long = 150, val sound: Float = 2f, val speed: Float = 2f, val dies: Float = 99f, val later: Int = 0, /** o som vem em levas deste tamanho (s), com uma pausa de [hole] ms entre elas */ val burst: Float = 99f, val hole: Long = 0L)
    private var answer: (Int) -> Answer = { Answer() }

    @Before fun open() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0); server.executor = Executors.newCachedThreadPool()
        server.createContext("/") { x ->
            if (x.requestMethod == "HEAD") { x.sendResponseHeaders(404, -1); x.close(); return@createContext }
            val n = asked.size; asked += String(x.requestBody.readBytes()); val a = answer(n)
            Thread.sleep(a.first)
            if (a.code != 200) { if (a.later > 0) x.responseHeaders.add("Retry-After", "${a.later}"); x.sendResponseHeaders(a.code, 2); x.responseBody.use { it.write("{}".toByteArray()) }; return@createContext }
            x.sendResponseHeaders(200, 0)
            runCatching {
                val step = 32_000 / 20; var at = 0; val total = (a.sound * 32_000).toInt()
                while (at < total) {
                    if (at > a.dies * 32_000) throw java.io.IOException("caiu")
                    val b = ByteArray(step * 2); for (i in 0 until step) { val v = (sin(2 * PI * 300 * (at + i) / 32_000) * 9_000).toInt(); b[i * 2] = v.toByte(); b[i * 2 + 1] = (v shr 8).toByte() }
                    x.responseBody.write(b); x.responseBody.flush(); val leva = (at / (a.burst * 32_000)).toInt(); at += step; Thread.sleep((50 / a.speed).toLong()); if ((at / (a.burst * 32_000)).toInt() != leva) Thread.sleep(a.hole)
                }
                x.responseBody.close()
            }
            x.close()
        }
        CloudHealth.reset(); server.start(); CloudTts.base = "http://127.0.0.1:${server.address.port}/"
    }
    @After fun close() { voices.forEach { it.release() }; CloudHealth.reset(); CloudTts.base = null; server.stop(0) }
    /** uma voz que sobra de um teste continuaria pedindo no meio do outro */
    private val voices = ArrayList<HyokaVoice>()

    private val key = CloudVoiceConfig(CloudVoiceProvider.FISH, "chave", "", "")
    private fun voice() = HyokaVoice(ApplicationProvider.getApplicationContext(), CoroutineScope(SupervisorJob() + Dispatchers.Default), { said += it to System.currentTimeMillis() }, { key }, { errors += it }).also { voices += it }
    private fun wait(limit: Long, done: () -> Boolean): Boolean { val end = System.currentTimeMillis() + limit; while (!done() && System.currentTimeMillis() < end) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); Thread.sleep(5) }; return done() }
    private fun startedAt() = said.firstOrNull { it.first }?.second

    @Test fun theSoundComesOutWhileTheRestIsStillArriving() {
        val from = System.currentTimeMillis(); val s = CloudTts.open(key, "Oi! Tudo bem com você?", Lang.PT); val took = System.currentTimeMillis() - from
        assertTrue("$took ms", took < 700); assertTrue(s.head.isNotEmpty()); assertEquals(32_000, s.rate)
        val b = ByteArray(8_192); var n = s.head.size; while (true) { val k = s.read(b); if (k < 0) break; n += k }; s.close(true)
        assertEquals(2 * 32_000 * 2, n); assertTrue(System.currentTimeMillis() - from > 900)
        assertTrue(asked.last(), "\"format\":\"pcm\"" in asked.last() && "32000" in asked.last())
    }

    @Test fun sheStartsTalkingBeforeTheSentenceIsFinished() {
        answer = { Answer(first = 250, sound = 4f, speed = 1.6f) }
        val v = voice(); val from = System.currentTimeMillis(); v.speak("Claro que sim, meu bem! Vamos abrir o jogo agora mesmo.")
        assertTrue(wait(6_000) { startedAt() != null }); val at = startedAt()!! - from
        assertTrue("começou em $at ms", at < 1_300); assertEquals(1, asked.size); assertTrue(errors.isEmpty()); v.stop()
    }

    @Test fun aReplyWaitsForItsHour() {
        val v = voice(); v.startStream(held = true); v.enqueue("Oi, tudo bem sim! Que bom te ver."); v.finishStream()
        assertTrue(wait(4_000) { v.startsIn()?.let { it <= 250 } == true }); assertEquals(null, startedAt())
        val at = System.currentTimeMillis() + ReplyPace.LEAD; v.startAt(at)
        assertTrue(wait(3_000) { startedAt() != null }); assertTrue("${startedAt()!! - at} ms depois da hora", startedAt()!! - at in 0..150); v.stop()
    }

    @Test fun sheTriesAgainInsteadOfChangingHerVoice() {
        answer = { n -> if (n < 2) Answer(code = 503, first = 20) else Answer(first = 60, sound = 1f, speed = 6f) }
        val v = voice(); v.speak("Prontinho, já encontrei a versão que você queria."); assertTrue(wait(8_000) { startedAt() != null })
        assertEquals(3, asked.size); assertTrue(errors.isEmpty()); v.stop()
    }

    @Test fun aConnectionThatDropsIsAskedAgain() {
        //cai antes de ela começar a falar: o pedaço é pedido de novo e sai inteiro
        answer = { n -> if (n == 0) Answer(first = 20, dies = 0.1f) else Answer(first = 20, sound = 1f, speed = 6f) }
        val v = voice(); v.speak("Vou te contar uma coisa bem legal agora."); assertTrue(wait(8_000) { startedAt() != null }); assertTrue(errors.isEmpty()); v.stop()
    }

    @Test fun refusedForGoodStaysAsText() {
        answer = { Answer(code = 402, first = 10) }
        val v = voice(); v.speak("Primeira frase bem comprida aqui para ela falar. Segunda frase também bem comprida, só para garantir que são duas.")
        assertTrue(wait(5_000) { errors.isNotEmpty() && !v.active }); assertFalse(said.any { it.first }); assertEquals(1, errors.size); assertTrue("${asked.size}", asked.size <= 2)
        //a cena não fica presa esperando
        v.prepareLine("Achei!"); assertTrue(wait(4_000) { v.isLineDone("Achei!") }); assertTrue(v.canStart("Achei!")); assertFalse(v.isLineReady("Achei!"))
    }

    @Test fun aServiceDownForGoodGivesUpQuietly() {
        answer = { Answer(code = 500, first = 10) }
        val v = voice(); v.speak("Uma frase que não vai sair de jeito nenhum."); assertTrue(wait(15_000) { !v.active && errors.isNotEmpty() }); assertFalse(said.any { it.first }); assertEquals(5, asked.size); assertEquals(1, errors.size)
        //enquanto a nuvem está fora do ar, o texto não fica esperando por ela...
        v.startStream(held = true); v.enqueue("Outra frase que também não vai sair."); v.finishStream(); assertEquals(0L, v.startsIn()); v.startAt(System.currentTimeMillis() + ReplyPace.LEAD); assertTrue(wait(4_000) { !v.active }); assertEquals(7, asked.size)
        //...e quando ela volta, a voz volta junto
        answer = { Answer(first = 20, sound = 1f, speed = 6f) }
        v.speak("Agora sim, voltei a falar com você."); assertTrue(wait(4_000) { startedAt() != null }); v.stop()
    }

    @Test fun aCrowdedServiceNeverHoldsTheScene() {
        //o serviço aceita o pedido e só começa a responder muito depois: a cena esperava 13 s calada, em cada fala
        answer = { Answer(first = 12_000, sound = 1f) }
        val v = voice(); var from = System.currentTimeMillis(); v.rushLine("Tem um monte! Deixa eu ver... aqui!"); v.speakLine("Tem um monte! Deixa eu ver... aqui!", v.patience)
        assertTrue(wait(9_000) { !v.active }); var took = System.currentTimeMillis() - from; assertTrue("$took ms", took in 4_000..6_500)
        //cada atraso seguido espera menos; no terceiro ela para de perguntar para a nuvem por um tempo
        for (line in listOf("Agora é só tocar em Instalar!", "Prontinho, já voltei!")) { from = System.currentTimeMillis(); v.speakLine(line, v.patience); assertTrue(wait(6_000) { !v.active }); val t = System.currentTimeMillis() - from; assertTrue("$t ms", t < took - 700); took = t }
        assertTrue(wait(1_000) { CloudHealth.down }); from = System.currentTimeMillis(); v.speakLine("Achei! É essa aqui, ó.", v.patience); assertTrue(wait(6_000) { !v.active }); took = System.currentTimeMillis() - from
        assertTrue("$took ms", took < 2_500); assertEquals("avisa uma vez só", 1, errors.size); v.release()
    }

    @Test fun aLateLineIsKeptForNextTime() {
        val began = System.currentTimeMillis(); answer = { if (System.currentTimeMillis() - began < 4_500) Answer(first = 7_500, sound = 1f, speed = 8f) else Answer(first = 900, sound = 1f, speed = 8f) }
        val v = voice(); val line = "Achei a versão que você queria!"; v.rushLine(line); assertTrue(wait(8_000) { v.isLineDone(line) }); assertFalse(v.isLineReady(line)); assertFalse("uma só não quer dizer que ela caiu", CloudHealth.down)
        //baixada com calma depois
        val app = ApplicationProvider.getApplicationContext<Application>(); assertTrue(wait(9_000) { HyokaVoice.stored(app, key, Lang.of(app), line) }); assertTrue(wait(1_000) { !CloudHealth.down }); v.release()
    }

    @Test fun aSceneLineStreamsAndIsKeptForNextTime() {
        val line = "Achei! É essa aqui, ó."; val v = voice(); v.speakLine(line); assertTrue(wait(5_000) { startedAt() != null }); assertTrue(v.canStart(line))
        assertTrue(wait(6_000) { v.isLineReady(line) }); assertTrue(wait(3_000) { HyokaVoice.stored(ApplicationProvider.getApplicationContext(), key, Lang.of(ApplicationProvider.getApplicationContext()), line) })
        assertTrue(asked.last(), "\"format\":\"pcm\"" in asked.last()); v.stop()
    }

    private fun listen(block: (Speaker.Companion) -> Unit) { Speaker.gaps.clear(); Speaker.seconds = 0f; Speaker.rates.clear(); block(Speaker) }

    /** A voz do aparelho instalada (os arquivos do tamanho certo bastam: se ela fosse usada aqui, daria erro). */
    private fun withDeviceVoice(block: () -> Unit) {
        val home = HyokaVoice.dir(ApplicationProvider.getApplicationContext<Application>()).apply { mkdirs() }
        for ((name, bytes) in listOf("model.int8.onnx" to 114_202_993L, "voices.bin" to 28_200_960L)) java.io.RandomAccessFile(java.io.File(home, name), "rw").use { it.setLength(bytes) }
        try { block() } finally { home.deleteRecursively() }
    }

    /** Em inglês e em chinês nada está guardado na primeira visita, e o plano grátis leva uns segundos por frase: ela trocava para a voz do aparelho e ficava nela. */
    @Test @Config(qualifiers = "en-rUS") fun aNewLanguageStaysInTheCloudVoice() = listen { ear -> withDeviceVoice {
        answer = { Answer(first = 3_600, sound = 1f, speed = 8f) }
        val app = ApplicationProvider.getApplicationContext<Application>(); assertTrue(HyokaVoice.installed(app)); assertEquals(Lang.EN, Lang.of(app))
        //as falas vão sendo baixadas atrás, devagar: isso não quer dizer que a nuvem caiu
        kotlinx.coroutines.runBlocking { assertTrue(HyokaVoice.fetchAhead(app, key, Lang.EN, listOf("Hey! Stop poking my head!", "It's soft, right?"))) }; assertFalse(CloudHealth.down)
        val v = voice()
        for (line in listOf("I found the version you wanted!", "Now I just tap Install and wait.", "Done, I'm back!")) { said.clear(); v.speakLine(line, v.patience); assertTrue(line, wait(8_000) { startedAt() != null }); assertTrue(wait(5_000) { !v.active }) }
        said.clear(); v.speak("Of course, sweetie! Let's open the game right now."); assertTrue(wait(9_000) { startedAt() != null }); assertTrue(wait(6_000) { !v.active })
        assertEquals("só a voz da nuvem", setOf(32_000), ear.rates.toSet()); assertTrue("$errors", errors.isEmpty()); v.release()
    } }

    /** Uma frase que atrasou de vez não muda a voz das outras, e o que já está guardado sai na voz dela até sem internet. */
    @Test @Config(qualifiers = "pt-rBR") fun oneLateLineDoesNotChangeHerVoice() = listen { ear -> withDeviceVoice {
        answer = { n -> if (n == 0) Answer(first = 20, sound = 1f, speed = 8f) else if (n == 1) Answer(first = 15_000) else Answer(first = 200, sound = 1f, speed = 8f) }
        val app = ApplicationProvider.getApplicationContext<Application>(); val kept = "Prontinho, já voltei!"; kotlinx.coroutines.runBlocking { assertTrue(HyokaVoice.fetchAhead(app, key, Lang.PT, listOf(kept))) }
        val v = voice(); v.speakLine("Achei a versão que você queria!", v.patience); wait(9_000) { !v.active }; assertFalse("uma só não derruba a nuvem", CloudHealth.down)
        ear.rates.clear(); said.clear(); v.speakLine("Agora é só tocar em Instalar!", v.patience); assertTrue(wait(4_000) { startedAt() != null }); assertTrue(wait(4_000) { !v.active }); assertEquals(setOf(32_000), ear.rates.toSet())
        CloudHealth.failed(java.net.UnknownHostException("sem internet")); assertTrue(CloudHealth.down); assertTrue(v.stored(kept)); v.release()
    } }

    @Test fun aSlowServiceNeverMakesHerChoppy() = listen { ear ->
        //o som chega mais devagar do que ela fala: antes ela começava no primeiro pedacinho e a frase saía toda cortada
        answer = { Answer(first = 200, sound = 3.2f, speed = 0.7f) }
        val v = voice(); v.speak("Claro que sim, meu bem! Vamos abrir o jogo agora mesmo."); assertTrue(wait(12_000) { startedAt() != null }); assertTrue(wait(12_000) { !v.active })
        assertTrue("pausas ${ear.gaps}", ear.gaps.none { it > 150 }); assertTrue("falou ${ear.seconds} s", ear.seconds > 3f); v.release()
    }

    @Test fun aServiceThatSendsInLumpsPausesAtMostOnce() = listen { ear ->
        answer = { Answer(first = 150, sound = 5f, speed = 8f, burst = 1f, hole = 1_400) }
        val v = voice(); v.speak("Claro que sim, meu bem! Vamos abrir o jogo agora mesmo, e depois eu te conto tudinho."); assertTrue(wait(14_000) { startedAt() != null }); assertTrue(wait(14_000) { !v.active })
        assertTrue("pausas ${ear.gaps}", ear.gaps.count { it > 150 } <= 1); assertTrue("falou ${ear.seconds} s", ear.seconds > 4.8f)
        //a próxima frase já sabe que o som vem em levas: sai sem pausa nenhuma
        ear.gaps.clear(); said.clear(); v.speak("E tem mais uma coisinha que eu queria te mostrar aqui, olha só que legal que ficou."); assertTrue(wait(14_000) { startedAt() != null }); assertTrue(wait(14_000) { !v.active })
        assertTrue("pausas ${ear.gaps}", ear.gaps.none { it > 250 }); v.release()
    }

    @Test fun withNoOtherVoiceALateReplyIsStillSpoken() = listen { ear ->
        //o serviço demora 8 s para começar: antes ela desistia em 5 s e a resposta ficava só no texto
        answer = { Answer(first = 8_000, sound = 2f, speed = 3f) }
        val v = voice(); v.startStream(held = true); v.enqueue("Claro que sim, meu bem! Vamos abrir o jogo agora mesmo."); v.finishStream(); v.startAt(System.currentTimeMillis() + ReplyPace.LEAD)
        assertTrue(wait(14_000) { startedAt() != null }); assertTrue(wait(8_000) { !v.active }); assertTrue("falou ${ear.seconds} s", ear.seconds > 1.9f); assertTrue("$errors", errors.isEmpty()); assertTrue("${asked.size} pedidos", asked.size <= 2)
        //e com o serviço já marcado como lento, a próxima também sai
        said.clear(); val before = ear.seconds; v.speak("E tem mais uma coisinha que eu queria te contar."); assertTrue(wait(14_000) { startedAt() != null }); assertTrue(wait(8_000) { !v.active }); assertTrue(ear.seconds - before > 1.9f); v.release()
    }

    @Test fun theLimitOfThePlanIsRespected() {
        //"volte daqui a 60 s": insistir só gastava mais do limite e fazia ela esperar calada
        answer = { Answer(code = 429, first = 10, later = 60) }
        val v = voice(); val from = System.currentTimeMillis(); v.speak("Uma frase que o serviço não quis falar agora."); assertTrue(wait(5_000) { !v.active && errors.isNotEmpty() })
        assertTrue(System.currentTimeMillis() - from < 2_000); assertEquals(1, asked.size); assertTrue(CloudHealth.down); v.release()
    }

    @Test fun aLongReplyGoesInFewRequests() {
        answer = { Answer(first = 120, sound = 4f, speed = 6f) }
        val v = voice(); v.startStream()
        for (t in listOf("Oi, meu bem! Que bom te ver de novo.", "O Fabric é um carregador de mods bem levinho.", "Ele abre rápido e quase não pesa no celular.", "Já o Forge tem mais mods antigos.", "Os dois funcionam aqui no Cryogenic.", "Qual deles você quer usar?")) { v.enqueue(t); Thread.sleep(120) }
        v.finishStream(); assertTrue(wait(6_000) { asked.size >= 2 }); wait(4_500) { asked.size > 3 }
        assertTrue("${asked.size} pedidos: $asked", asked.size in 2..3); assertTrue(asked[0], "Que bom te ver" in asked[0] && "Fabric" !in asked[0]); assertTrue(asked.joinToString().let { "Qual deles" in it && "Forge" in it && "levinho" in it }); v.stop(); v.release()
    }

    @Test fun theLinesForTheNextVisitDoNotSpendTheLimit() = kotlinx.coroutines.runBlocking {
        //o limite encheu no meio: espera e continua, e a nuvem não fica marcada como fora do ar
        answer = { n -> if (n == 1) Answer(code = 429, first = 5, later = 3) else Answer(first = 5, sound = 0.3f, speed = 40f) }
        val app = ApplicationProvider.getApplicationContext<Application>(); val from = System.currentTimeMillis(); val lines = listOf("Achei! Olha ela aqui.", "Prontinho, já voltei!")
        assertTrue(HyokaVoice.fetchAhead(app, key, Lang.PT, lines, every = 700L)); assertTrue("${System.currentTimeMillis() - from}", System.currentTimeMillis() - from >= 3_700); assertEquals(3, asked.size)
        //já estão guardadas: nada é pedido de novo
        assertTrue(HyokaVoice.fetchAhead(app, key, Lang.PT, lines, every = 700L)); assertEquals(3, asked.size); assertFalse(CloudHealth.down)
    }

    @Test fun theMouthFollowsTheSoundThatArrives() {
        val whole = MouthTrack(); val parts = MouthTrack(); val rate = 32_000; val x = FloatArray(rate * 2) { i -> (sin(2 * PI * 420 * i / rate) * (0.25 + 0.2 * sin(2 * PI * 4 * i / rate))).toFloat() }
        whole.append(x, rate); var at = 0; while (at < x.size) { val n = minOf(rate / 5, x.size - at); parts.append(x.copyOfRange(at, at + n), rate, part = true); at += n }
        //o relógio da boca não se afasta do som
        assertEquals(2f, parts.seconds, 0.011f); val a = FloatArray(2); val b = FloatArray(2); var far = 0f
        for (k in 5 until 190) { whole.at(k / 100f, a); parts.at(k / 100f, b); far += kotlin.math.abs(a[0] - b[0]) }
        assertTrue("diferença ${far / 185}", far / 185 < 0.16f)
    }
}

/** Um alto-falante de mentira que toca no ritmo de verdade, com a mesma folga do aparelho, e anota cada vez que faltou som (ms). */
@org.robolectric.annotation.Implements(android.media.AudioTrack::class)
class Speaker : org.robolectric.shadows.ShadowAudioTrack() {
    companion object { val gaps = CopyOnWriteArrayList<Long>(); val rates = CopyOnWriteArrayList<Int>(); @Volatile var seconds = 0f }
    @org.robolectric.annotation.RealObject lateinit var track: android.media.AudioTrack
    private var until = 0L
    private var frames = 0L
    private val now get() = System.nanoTime() / 1_000_000

    @org.robolectric.annotation.Implementation
    protected fun native_write_float(data: FloatArray, from: Int, size: Int, format: Int, blocking: Boolean): Int {
        if (until != 0L && now > until) gaps += now - until; rates += track.sampleRate
        until = maxOf(now, until) + size * 1000L / track.sampleRate; frames += size; seconds += size / track.sampleRate.toFloat()
        val ahead = until - now; if (blocking && ahead > 400) Thread.sleep(ahead - 400)
        return size
    }
    @org.robolectric.annotation.Implementation
    public override fun getPlaybackHeadPosition(): Int = (frames - (until - now).coerceAtLeast(0) * track.sampleRate / 1000).toInt()
}
