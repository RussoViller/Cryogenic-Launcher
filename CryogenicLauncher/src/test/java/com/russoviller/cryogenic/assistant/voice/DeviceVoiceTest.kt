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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList

/**
 * A voz do aparelho de verdade (Kokoro), no PC: -Dcryo.voiceDir=<pasta com model.int8.onnx e voices.bin> e
 * -Dpetlib.dir=<libs do sherpa-onnx para Linux>. Sem elas, só confere os arquivos.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR")
class DeviceVoiceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val said = CopyOnWriteArrayList<Boolean>()
    private val errors = CopyOnWriteArrayList<String>()
    private val home = HyokaVoice.dir(app)

    private fun sparse(name: String, bytes: Long) = File(home, name).also { it.parentFile!!.mkdirs(); java.io.RandomAccessFile(it, "rw").use { f -> f.setLength(bytes) } }

    /** O modelo publicado em 26/12/2026 tem outro tamanho: quem baixou ele ficava com a Hyoka muda. */
    @Test fun anotherRevisionOfTheModelIsStillAVoice() {
        assertFalse(HyokaVoice.installed(app))
        sparse("voices.bin", 28_200_960L)
        for (bytes in listOf(114_202_993L, 114_260_535L)) { sparse("model.int8.onnx", bytes); assertTrue("$bytes", HyokaVoice.installed(app)) }
        sparse("model.int8.onnx", 40_000_000L); assertFalse("pela metade", HyokaVoice.installed(app))
    }

    private fun real() {
        val from = System.getProperty("cryo.voiceDir")?.let(::File); assumeTrue(from != null && from.isDirectory); home.mkdirs()
        for (n in listOf("model.int8.onnx", "voices.bin")) Files.createSymbolicLink(File(home, n).toPath(), File(from, n).toPath())
    }
    private fun wait(limit: Long, done: () -> Boolean): Boolean { val end = System.currentTimeMillis() + limit; while (!done() && System.currentTimeMillis() < end) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); Thread.sleep(10) }; return done() }
    /** ela só avisa que está falando quando há som de verdade para tocar */
    private fun voice(cloud: () -> CloudVoiceConfig? = { null }) = HyokaVoice(app, CoroutineScope(SupervisorJob() + Dispatchers.Default), { said += it }, cloud, { errors += "nuvem: $it" }, { errors += "aparelho: $it" })

    @Test fun aReplyIsSpoken() {
        real(); val v = voice(); assertTrue(v.hasVoice())
        //igual à conversa: as frases chegam enquanto a IA escreve, e a hora de começar vem depois
        v.startStream(held = true); v.enqueue("Oi, meu bem, que bom que você achou!"); v.enqueue("Eu adoro ser lembrada assim, muito obrigada pelo carinho."); v.finishStream()
        assertTrue(wait(90_000) { v.startsIn()?.let { it <= 250 } == true }); v.startAt(System.currentTimeMillis())
        assertTrue("não falou: $errors", wait(30_000) { said.any { it } }); assertTrue("$errors", errors.isEmpty()); v.release()
    }

    @Test fun brokenFilesAreMadeAgain() {
        real(); val first = voice(); first.speak("Oi!"); assertTrue(wait(90_000) { said.any { it } }); first.release(); wait(1_500) { false }
        said.clear(); File(home, "tokens.txt").delete(); File(home, "voices_hyoka_v2.bin").delete()
        val v = voice(); v.speak("Voltei a falar com você."); assertTrue("não voltou: $errors", wait(90_000) { said.any { it } }); assertEquals("$errors", 0, errors.size); v.release()
    }

    /** O serviço da nuvem está lotado e não responde: o aparelho assume logo, e as próximas falas nem perguntam para ela. */
    @Test fun theDeviceTakesOverWhenTheCloudIsCrowded() {
        real(); val asked = java.util.concurrent.atomic.AtomicInteger(); val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0); server.executor = java.util.concurrent.Executors.newCachedThreadPool()
        server.createContext("/") { x -> if (x.requestMethod == "POST") asked.incrementAndGet(); x.requestBody.readBytes(); Thread.sleep(60_000); x.close() }; server.start(); CloudTts.base = "http://127.0.0.1:${server.address.port}/"; CloudHealth.reset()
        try {
            val v = voice { CloudVoiceConfig(CloudVoiceProvider.FISH, "chave", "", "") }; var from = System.currentTimeMillis()
            v.rushLine("Tem um monte! Deixa eu ver... aqui, a 26.2, versão 1.2!"); v.speakLine("Tem um monte! Deixa eu ver... aqui, a 26.2, versão 1.2!", v.patience + 60_000L)
            assertTrue("não falou: $errors", wait(60_000) { said.any { it } }); println("primeira: ${System.currentTimeMillis() - from} ms"); v.stop(); wait(300) { false }; said.clear()
            val n = asked.get(); from = System.currentTimeMillis(); v.speakLine("Agora eu toco em Instalar e espero a 26.2 chegar!", 60_000L)
            assertTrue("não falou: $errors", wait(60_000) { said.any { it } }); println("segunda: ${System.currentTimeMillis() - from} ms"); assertEquals("pediu para a nuvem de novo", n, asked.get()); assertEquals("$errors", 1, errors.size); v.release()
        } finally { CloudHealth.reset(); CloudTts.base = null; server.stop(0) }
    }

    /** A nuvem recusou (chave, créditos): a fala inteira sai na voz do aparelho, em vez de ela ficar muda. */
    @Test fun theDeviceSpeaksWhenTheCloudRefuses() {
        real(); CloudHealth.reset(); val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0); server.executor = java.util.concurrent.Executors.newCachedThreadPool()
        server.createContext("/") { x -> x.requestBody.readBytes(); x.sendResponseHeaders(402, 2); x.responseBody.use { it.write("{}".toByteArray()) } }; server.start(); CloudTts.base = "http://127.0.0.1:${server.address.port}/"
        try {
            val v = voice { CloudVoiceConfig(CloudVoiceProvider.FISH, "chave", "", "") }; v.speak("Primeira frase para ela falar. Segunda frase, só para garantir.")
            assertTrue("não falou: $errors", wait(90_000) { said.any { it } }); assertTrue("$errors", errors.size == 1 && errors[0].startsWith("nuvem")); v.release()
        } finally { CloudHealth.reset(); CloudTts.base = null; server.stop(0) }
    }
}
