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

import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** O GitHub e o cofre do celular de mentira, para os testes da loja: a chave de verdade nunca fica no repositório. */
class FakeGitHub(private val code: HyokaCode = HyokaCode.SUMMER_2027) {
    /** o prazo escrito no caderno dos eventos, e se ele ainda está aberto */
    var ends = code.until
    var open = true
    /** a chave ainda está na release */
    var key = true
    /** false = sem internet até o GitHub */
    var online = true
    /** em que celular o cofre está */
    var phone = "este celular"
    val asked = java.util.concurrent.CopyOnWriteArrayList<String>()
    private val secret = ByteArray(32) { (it * 7 + 3).toByte() }

    private fun sha(text: ByteArray) = MessageDigest.getInstance("SHA-256").digest(text)
    private fun box(mode: Int, key: ByteArray, iv: ByteArray, about: String, what: ByteArray) =
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv)); updateAAD(about.toByteArray()) }.doFinal(what)

    /** o mesmo formato do arquivo de verdade */
    private fun keyFile(): String {
        val b64 = Base64.getEncoder(); val salt = ByteArray(16) { 5 }; val iv = ByteArray(12) { 9 }
        val from = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(code.text.toCharArray(), salt, 2_000, 256)).encoded
        return """{"v":1,"id":"${code.id}","rounds":2000,"salt":"${b64.encodeToString(salt)}","iv":"${b64.encodeToString(iv)}","box":"${b64.encodeToString(box(Cipher.ENCRYPT_MODE, from, iv, "hyoka|${code.id}", secret))}"}"""
    }

    /** o pacote da skin está lá, e o que tem dentro dele */
    var pack = true
    var files: Map<String, ByteArray> = mapOf("hyoka.glb" to ByteArray(5_000) { it.toByte() }, "voice/a.mp3" to ByteArray(900) { 3 })
    @Volatile var packs = 0

    fun install() = apply {
        HyokaPacks.release()
        HyokaPacks.download = { _, to, progress ->
            packs++
            if (!online || !pack) throw java.io.IOException("HTTP 404")
            progress(0.5f); to.writeBytes(TestPack.make(secret, files, code.id)); progress(1f)
        }
        HyokaEvents.proof = { c -> sha("hyoka|${c.id}|".toByteArray() + secret).joinToString("") { "%02x".format(it) } }
        HyokaEvents.fetch = { url ->
            asked += url
            when {
                !online -> null
                "hyoka.json" in url -> HyokaEvents.Reply(200, """{"events":[{"id":"${code.id}","name":"x","ends":"${java.time.Instant.ofEpochMilli(ends)}","open":$open}]}""".toByteArray())
                url.endsWith("/hyoka-events/${code.id}.key") && key -> HyokaEvents.Reply(200, keyFile().toByteArray())
                else -> HyokaEvents.Reply(404, "Not Found".toByteArray())
            }
        }
        DeviceSeal.vault = object : DeviceSeal.Vault {
            private fun mine() = sha(phone.toByteArray())
            override fun close(what: ByteArray, about: String): ByteArray { val iv = ByteArray(12) { 1 }; return iv + box(Cipher.ENCRYPT_MODE, mine(), iv, about, what) }
            override fun open(box: ByteArray, about: String): ByteArray = box(Cipher.DECRYPT_MODE, mine(), box.copyOf(12), about, box.copyOfRange(12, box.size))
        }
    }
}

/** Fecha um pacote de skin igual ao de verdade (o que faz o de verdade é o pacote.py). */
object TestPack {
    fun zip(files: Map<String, ByteArray>): ByteArray = java.io.ByteArrayOutputStream().also { o -> java.util.zip.ZipOutputStream(o).use { z -> files.forEach { (n, b) -> z.putNextEntry(java.util.zip.ZipEntry(n)); z.write(b); z.closeEntry() } } }.toByteArray()
    fun make(key: ByteArray, files: Map<String, ByteArray>, id: String = "summer_2027", size: Int = 4096): ByteArray = close(key, zip(files), id, size)
    fun close(key: ByteArray, plain: ByteArray, id: String = "summer_2027", size: Int = 4096): ByteArray {
        val out = java.io.ByteArrayOutputStream(); val d = java.io.DataOutputStream(out); val salt = ByteArray(8) { it.toByte() }
        d.write("HYPK1\n".toByteArray()); d.write(salt); d.writeInt(size)
        val n = (plain.size + size - 1) / size
        for (i in 0 until n) Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(HyokaPacks.packKey(key), "AES"), GCMParameterSpec(128, java.nio.ByteBuffer.allocate(12).put(salt).putInt(i).array()))
            updateAAD("hyoka|$id|$i|${if (i == n - 1) 1 else 0}".toByteArray()); d.write(doFinal(plain, i * size, minOf(size, plain.size - i * size)))
        }
        return out.toByteArray()
    }
}
