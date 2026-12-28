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

package com.russoviller.cryogenic.cmod

import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URLClassLoader
import java.util.Collections
import java.util.UUID

/** Quem joga pelo Pojarush é reconhecido assim que entra na lista, sem passar do limite de perguntas do servidor dele. */
class PojarushLookupTest {
    private class Asked(val at: Long, val names: List<String>)

    private val asked: MutableList<Asked> = Collections.synchronizedList(ArrayList())
    /** nome -> está jogando; quem não está aqui é desconhecido */
    private val players = Collections.synchronizedMap(HashMap<String, Boolean>())
    @Volatile private var broken = false
    private lateinit var server: HttpServer
    private lateinit var bridge: URLClassLoader

    @Before
    fun open() {
        server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/players") { x ->
            val body = x.requestBody.reader().readText()
            val names = Regex("\\[\"(\\w+)\",\"[0-9a-f-]+\"]").findAll(body).map { it.groupValues[1] }.toList()
            asked += Asked(System.currentTimeMillis(), names)
            val answer = names.filter { it in players }.joinToString("") { "$it\t${if (players[it] == true) 1 else 0}\t\t\t0\n" }.toByteArray()
            if (broken) x.sendResponseHeaders(429, -1) else { x.sendResponseHeaders(200, answer.size.toLong().coerceAtLeast(1)); x.responseBody.write(if (answer.isEmpty()) byteArrayOf(10) else answer) }
            x.close()
        }
        server.createContext("/config") { x -> x.sendResponseHeaders(404, -1); x.close() }
        server.start()
        bridge = URLClassLoader(arrayOf(File("src/main/assets/components/launcher/CryoBridge.jar").toURI().toURL()), null)
    }

    @After
    fun close() { server.stop(0); bridge.close() }

    private inner class Lookup(every: Long) {
        private val type = bridge.loadClass("com.russoviller.cryogenic.client.bridge.Pojarush")
        private val it = "http://127.0.0.1:${server.address.port}".let { at ->
            type.getDeclaredConstructor(String::class.java, String::class.java, Long::class.java).apply { isAccessible = true }.newInstance("$at/config", at, every)
        }
        private val plays = type.getDeclaredMethod("plays", String::class.java, String::class.java).apply { isAccessible = true }
        private val expect = type.getDeclaredMethod("expect", String::class.java, String::class.java, Boolean::class.java).apply { isAccessible = true }
        private fun id(name: String) = UUID.nameUUIDFromBytes(name.toByteArray()).toString()
        fun plays(name: String) = plays.invoke(it, name, id(name)) as Boolean
        fun expect(name: String, joined: Boolean) { expect.invoke(it, name, id(name), joined) }
    }

    private fun until(ms: Long, ok: () -> Boolean): Long {
        val from = System.currentTimeMillis()
        while (!ok()) { assertTrue("$ms ms", System.currentTimeMillis() - from < ms); Thread.sleep(20) }
        return System.currentTimeMillis() - from
    }

    @Test
    fun knownBeforeTheNickShows() {
        players["Friend"] = true
        val l = Lookup(12000L)
        for (n in listOf("Friend", "Other", "Another")) l.expect(n, true)
        until(3000L) { asked.isNotEmpty() }
        Thread.sleep(300L)
        //todos juntos, e o ícone já sai na primeira vez que o nick aparece
        assertEquals(listOf("Friend", "Other", "Another"), asked.single().names)
        assertTrue(l.plays("Friend")); assertFalse(l.plays("Other"))
        //quem o servidor dele não conhece não é perguntado de novo só por estar na lista
        repeat(20) { for (n in listOf("Friend", "Other", "Another")) l.expect(n, false); Thread.sleep(30L) }
        assertEquals(1, asked.size)
    }

    @Test
    fun whoIsStillEnteringIsAskedAgainSoon() {
        players["Entering"] = false
        val l = Lookup(12000L)
        l.expect("Entering", true)
        until(3000L) { asked.isNotEmpty() }
        players["Entering"] = true
        val took = until(8000L) { l.expect("Entering", false); l.plays("Entering") }
        assertTrue("$took", took in 3000L..6500L)
        assertEquals(2, asked.size)
    }

    @Test
    fun bigServersStayUnderTheLimit() {
        val l = Lookup(12000L)
        for (i in 0 until 3000) l.expect("Player$i", true)
        //uma pergunta leva até 100 nomes, e as últimas ficam para quem está na tela
        until(12000L) { asked.size >= 12 }
        Thread.sleep(2600L)
        assertEquals(12, asked.size)
        assertTrue(asked.all { it.names.size == 100 })
        players["Near"] = true
        val took = until(3000L) { l.plays("Near") }
        assertTrue("$took", took < 1500L)
    }

    @Test
    fun aRefusalIsRespected() {
        broken = true
        val l = Lookup(12000L)
        l.expect("Friend", true)
        until(3000L) { asked.isNotEmpty() }
        repeat(30) { assertFalse(l.plays("Friend")); Thread.sleep(50L) }
        assertEquals(1, asked.size)
    }
}
