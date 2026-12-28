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

package com.russoviller.cryogenic.streamer

import androidx.compose.ui.geometry.Offset
import com.russoviller.cryogenic.live.LiveConfig
import com.russoviller.cryogenic.live.LiveScreen
import com.russoviller.cryogenic.live.LiveSheetFilter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Onde cada overlay aparece na live, e o lugar dele em cada formato. */
class StreamFormatTest {
    private fun spot(image: Boolean = false, liveOnly: Boolean = false, tall: Boolean = false, inGame: Boolean = false, outside: Boolean = true, canFloat: Boolean = true, broken: Boolean = false) =
        StreamLiveOnly.spot(image, liveOnly, tall, inGame, outside, canFloat, broken)

    @Test
    fun whoDraws() {
        //em pé: tudo no vídeo, as imagens atrás da tela, dentro ou fora do jogo
        for (inGame in listOf(true, false)) for (liveOnly in listOf(true, false)) {
            assertEquals(StreamSpot.BACK, spot(image = true, liveOnly = liveOnly, tall = true, inGame = inGame))
            assertEquals(StreamSpot.FRONT, spot(liveOnly = liveOnly, tall = true, inGame = inGame))
        }
        //deitada, no jogo: como sempre foi
        assertEquals(StreamSpot.GAME, spot(inGame = true)); assertEquals(StreamSpot.GAME, spot(image = true, inGame = true)); assertEquals(StreamSpot.FRONT, spot(liveOnly = true, inGame = true))
        //deitada, fora do jogo: numa janela; sem a permissão, quem assiste ainda vê
        assertEquals(StreamSpot.WINDOW, spot()); assertEquals(StreamSpot.FRONT, spot(canFloat = false)); assertEquals(StreamSpot.FRONT, spot(liveOnly = true))
        //"fora do jogo" desligado
        for (tall in listOf(true, false)) for (liveOnly in listOf(true, false)) assertEquals(StreamSpot.NOWHERE, spot(tall = tall, liveOnly = liveOnly, outside = false))
        assertEquals(StreamSpot.GAME, spot(inGame = true, outside = false))
        //o aparelho não desenha no vídeo: aparece na tela
        assertEquals(StreamSpot.GAME, spot(tall = true, inGame = true, broken = true)); assertEquals(StreamSpot.WINDOW, spot(liveOnly = true, broken = true)); assertEquals(StreamSpot.NOWHERE, spot(canFloat = false, broken = true))
    }

    /** "Celular e live" no 9:16: só os links, numa cópia que não sai de novo na gravação. */
    @Test
    fun linksOnThePhoneInPortrait() {
        fun twin(phone: Boolean = true, tall: Boolean = true, inGame: Boolean = true, outside: Boolean = true, canFloat: Boolean = true, broken: Boolean = false) = StreamLiveOnly.twin(phone, tall, inGame, outside, canFloat, broken)
        assertEquals(StreamSpot.WINDOW, twin()); assertEquals(StreamSpot.WINDOW, twin(inGame = false))
        //sem a permissão de aparecer sobre outros apps, o jogo mostra ele mesmo
        assertEquals(StreamSpot.GAME, twin(canFloat = false)); assertEquals(StreamSpot.NOWHERE, twin(canFloat = false, inGame = false))
        //"fora do jogo" desligado vale para a cópia também
        assertEquals(StreamSpot.WINDOW, twin(outside = false)); assertEquals(StreamSpot.NOWHERE, twin(outside = false, inGame = false))
        //só na live, no 16:9 (quem mostra é o próprio overlay) e quando o vídeo não aceita desenho: sem cópia
        for (inGame in listOf(true, false)) { assertEquals(StreamSpot.NOWHERE, twin(phone = false, inGame = inGame)); assertEquals(StreamSpot.NOWHERE, twin(tall = false, inGame = inGame)); assertEquals(StreamSpot.NOWHERE, twin(broken = true, inGame = inGame)) }
        //no vídeo ele continua no lugar escolhido; o padrão de quem já usava é só na live
        assertEquals(StreamSpot.FRONT, spot(tall = true, inGame = true)); assertTrue(!StreamOverlay().tallPhone)
    }

    @Test
    fun screenInsideTheVideo() {
        //720 x 1280 com um celular de 2712 x 1220 deitado: 720 x 323,9 no meio
        val lying = LiveSheetFilter.screenIn(720, 1280, 2712, 1220)
        assertEquals(0f, lying[0], 0f); assertEquals(1f, lying[2], 0f)
        assertEquals((1280 - 323.9f) / 2 / 1280 + 1f / 1280, lying[1], 0.0005f); assertEquals(1f - lying[1], lying[3], 0.0001f)
        //em pé ele ocupa a altura toda; sobra uma beirada dos lados, porque é mais comprido que 9:16
        val up = LiveSheetFilter.screenIn(720, 1280, 1220, 2712)
        assertEquals(0f, up[1], 0f); assertEquals(1f, up[3], 0f); assertEquals((720 - 575.8f) / 2 / 720 + 1f / 720, up[0], 0.0005f)
        assertArrayEquals(floatArrayOf(0f, 0f, 1f, 1f), LiveSheetFilter.screenIn(1280, 720, 1920, 1080), 0.0001f)
    }

    private val png = StreamImage(file = "a", imgW = 400, imgH = 300, x = 0.1f, y = 0.2f, w = 0.3f)

    @Test
    fun placesAreKeptApart() {
        val moved = png.put(true, png.on(true, 0).copy(x = -0.2f, y = 0.5f, w = 1.4f))
        assertEquals(listOf(0.1f, 0.2f, 0.3f), listOf(moved.x, moved.y, moved.w))
        assertEquals(listOf(-0.2f, 0.5f, 1.4f), moved.on(true, 0).let { listOf(it.x, it.y, it.w) })
        assertEquals(listOf(0.1f, 0.2f, 0.3f), moved.on(false, 0).let { listOf(it.x, it.y, it.w) })
        val text = StreamText(text = "oi", x = 0.3f, size = 30); val t = text.put(true, text.on(true, 0).copy(size = 50))
        assertEquals(30, t.on(false, 0).size); assertEquals(50, t.on(true, 0).size)
        val link = StreamOverlay(url = "a.com", x = 0.4f); assertEquals(0.4f, link.put(true, link.on(true, 1).copy(x = 0.7f)).x, 0f)
    }

    @Test
    fun newImagesGoToTheBars() {
        for (img in listOf(png, png.copy(imgW = 300, imgH = 900), png.copy(imgW = 1600, imgH = 300))) {
            val top = img.on(true, 0); val bottom = img.on(true, 1)
            assertTrue(top.x >= -0.001f && top.x + top.w <= 1.001f)
            assertTrue(top.y >= 0f && top.y + top.tallHeight(top.w) <= TALL_BAND + 0.001f)
            assertTrue(bottom.y >= 1f - TALL_BAND - 0.001f && bottom.y + bottom.tallHeight(bottom.w) <= 1.001f)
            val all = img.fillAll(); assertTrue(all.x <= 0.001f && all.x + all.w >= 0.999f && all.y <= 0.001f && all.y + all.tallHeight(all.w) >= 0.999f)
            val half = img.fillHalf(true); assertTrue(half.y == 0f && half.w >= 1f && half.tallHeight(half.w) >= TALL_BAND - 0.001f)
        }
        //arrastar para longe não perde a imagem
        val lost = png.copy(x = 9f, y = -9f, w = 0.5f).loose(); assertTrue(lost.x < 1f && lost.y + lost.tallHeight(lost.w) > 0f)
        //o fundo é desenhado antes, mesmo tendo sido posto depois
        assertEquals(listOf(1, 0), listOf(png, png.put(true, png.fillAll())).backToFront())
    }

    @Test
    fun floatingOutsideTheGame() {
        //mesma tela: mesmo lugar
        assertArrayEquals(intArrayOf(271, 122, 814, 610), floatingRect(0.1f, 0.1f, 0.3f, 4f / 3f, 2712, 1220, 2712, 1220).also { it[2] = 814; it[3] = 610 })
        //celular em pé: continua no canto dele e cabe na tela
        val corner = floatingRect(0.7f, 0.5f, 0.3f, 4f / 3f, 2712, 1220, 1220, 2712)
        assertEquals(814, corner[2]); assertEquals(1220 - 814, corner[0]); assertTrue(corner[1] + corner[3] <= 2712)
        val wide = floatingRect(0f, 0f, 1f, 6f, 2712, 1220, 1220, 2712)
        assertTrue(wide[0] >= 0 && wide[0] + wide[2] <= 1220)
    }

    /** Puxar para fora da tela: sai, mas sobra um pedaço; e fora do jogo a janela sai o mesmo tanto. */
    @Test
    fun overTheEdges() {
        val link = StreamOverlay(url = "a.com", x = -0.2f, y = 0.9f, w = 0.3f)
        val put = StreamOverlayStore.fitToScreen(link, 2712f, 1220f); assertEquals(-0.2f, put.x, 0f); assertEquals(0.9f, put.y, 0f); assertEquals(0.3f, put.w, 0f)
        for (tall in listOf(true, false)) for (size in listOf(0.03f, 0.3f, 1f, 4f)) for (at in listOf(-9f, 9f)) {
            val to = looseEdge(at, size); assertTrue("$at $size -> $to", to + size > 0.01f && to < 0.99f)
            if (tall) { val i = png.copy(x = at, y = at, w = size).loose(); assertTrue(i.x + i.w > 0.01f && i.x < 1f && i.y < 1f) }
        }
        //o que já estava dentro da tela não sai do lugar
        assertEquals(listOf(0.1f, 0.2f, 0.3f), StreamExtrasStore.fitToScreen(png, 2712f, 1220f).let { listOf(it.x, it.y, it.w) })
        val left = floatingRect(-0.15f, 0.1f, 0.3f, 4f / 3f, 2712, 1220, 1220, 2712); assertEquals(-407f, left[0].toFloat(), 1f); assertEquals(814, left[2])
        val right = floatingRect(0.9f, 0.1f, 0.3f, 4f / 3f, 2712, 1220, 1220, 2712); assertEquals(1220f - 814f / 3f, right[0].toFloat(), 2f)
    }

    /** O ímã segura na borda e solta quando a pessoa continua puxando, sem perder nada do caminho. */
    @Test
    fun edgePull() {
        val pull = EdgePull(); val size = Offset(0.3f, 0.2f); var at = Offset(0.03f, 0.4f); var stuck = 0
        repeat(40) { at = pull.move(at, size, Offset(-0.002f, 0f)); if (at.x == 0f) stuck++ }
        assertTrue("$stuck", stuck in 8..13); assertEquals(0.03f - 0.08f, at.x, 0.0005f); assertEquals(0.4f, at.y, 0.0001f)
        pull.stop(); at = Offset(0.69f, 0.5f); at = pull.move(at, size, Offset(0.005f, 0f)); assertEquals(0.7f, at.x, 0.0001f)
        //a tela do jogo também prende no meio
        assertEquals(0.1f, EdgePull().move(Offset(0.108f, 0.5f), Offset(0.8f, 0.2f), Offset(-0.001f, 0f), center = true).x, 0.0001f)
    }

    /** A tela do jogo no vídeo: lugar, zoom, encher, e o que se pede ao Android. */
    @Test
    fun gameScreen() {
        val tall = 9f / 16f; val lying = 2712f / 1220f
        val home = LiveScreen.HOME.on(tall, lying); assertEquals(0f, home[0], 0f); assertEquals(1f, home[2], 0f); assertEquals(323.9f / 1280f, home[3], 0.0002f); assertEquals(0.5f, home[1] + home[3] / 2f, 0.0001f)
        val up = LiveScreen.HOME.on(tall, 1f / lying); assertEquals(1f, up[3], 0f); assertEquals(575.8f / 720f, up[2], 0.0002f)
        for ((v, s) in listOf(tall to lying, 16f / 9f to lying, 16f / 9f to 4f / 3f)) LiveScreen.fill(v, s).on(v, s).let { assertTrue(it[0] <= 0.0001f && it[1] <= 0.0001f && it[0] + it[2] >= 0.9999f && it[1] + it[3] >= 0.9999f) }
        //um pixel da tela para cada pixel do vídeo, sem passar do que ela tem
        assertEquals(720 to 324, LiveScreen.capture(home, 720, 1280, 2712, 1220))
        assertEquals(1440 to 648, LiveScreen.capture(LiveScreen(2f).on(tall, lying), 720, 1280, 2712, 1220)); assertEquals(2712 to 1220, LiveScreen.capture(LiveScreen(6f).on(tall, lying), 720, 1280, 2712, 1220))
        val (w, h) = LiveScreen.capture(LiveScreen(2f).on(tall, lying), 720, 1280, 2712, 1220); val from = LiveSheetFilter.screenIn(w, h, 2712, 1220); assertTrue(from[0] < 0.004f && from[1] < 0.004f)
        //cada formato guarda o seu, e quem já usava continua como estava
        assertTrue(LiveConfig().screen(true).still && LiveConfig().screen(false).still)
        val moved = LiveConfig().withScreen(true, LiveScreen(1.5f, 0.6f, 0.4f)); assertTrue(moved.screen(false).still); assertEquals(LiveScreen(1.5f, 0.6f, 0.4f), moved.screen(true))
    }
}
