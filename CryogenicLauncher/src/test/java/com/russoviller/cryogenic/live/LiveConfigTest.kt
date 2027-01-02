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

package com.russoviller.cryogenic.live

import android.app.Application
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveConfigTest {
    @Test
    fun urlAndReadiness() {
        val c = LiveConfig(serverUrl = " rtmp://push.example.com/stage/ ", streamKey = " /abc123 ")
        assertTrue(c.isReady)
        assertEquals("rtmp://push.example.com/stage/abc123", c.fullUrl())
        assertFalse(LiveConfig(serverUrl = "https://x", streamKey = "k").isReady)
        assertFalse(LiveConfig(serverUrl = "rtmp://x", streamKey = " ").isReady)
        assertTrue(LiveConfig(serverUrl = "RTMPS://x", streamKey = "k").isReady)
    }

    @Test
    fun videoSizeAndBitrate() {
        assertEquals(1280 to 720, LiveConfig(resolution = 720).videoSize())
        assertEquals(720 to 1280, LiveConfig(resolution = 720, orientation = LiveOrientation.PORTRAIT).videoSize())
        assertEquals(960 to 540, LiveConfig(resolution = 540).videoSize())
        assertEquals(854 to 480, LiveConfig(resolution = 480).videoSize())
        assertEquals(5250, LiveConfig(resolution = 720, fps = 60).effectiveBitrateKbps())
        assertEquals(3500, LiveConfig(resolution = 720, fps = 30).effectiveBitrateKbps())
        assertEquals(3000, LiveConfig(bitrateKbps = 3000).effectiveBitrateKbps())
    }

    @Test
    fun jsonRoundTripAndClamping() {
        val c = LiveConfig(
            serverUrl = "rtmp://a/b", streamKey = "k", resolution = 540, fps = 30, bitrateKbps = 4500,
            orientation = LiveOrientation.PORTRAIT, micEnabled = false, micVolume = 40, internalVolume = 70,
            startLocked = true, startImage = "/x.png", pauseImage = "/y.gif", tiktokUser = "russo", chatInGame = false,
            chatSize = 120, chatOpacity = 50, chatWidth = 40, chatCorner = LiveChatCorner.BOTTOM_RIGHT, floatingBubble = false
        )
        assertEquals(c, LiveConfig.fromJson(JSONObject(c.toJson().toString())))
        val bad = LiveConfig.fromJson(JSONObject("""{"resolution":1080,"fps":120,"micVolume":500,"chatSize":5,"orientation":"X"}"""))
        assertEquals(720, bad.resolution)
        assertEquals(60, bad.fps)
        assertEquals(100, bad.micVolume)
        assertEquals(70, bad.chatSize)
        assertEquals(LiveOrientation.LANDSCAPE, bad.orientation)
    }

    @Test
    fun oldPictureStaysOnBothLockScreens() {
        val old = LiveConfig.fromJson(JSONObject("""{"privacyImagePath":"/live/privacy_1.png","privacyEnabled":true}"""))
        assertEquals("/live/privacy_1.png", old.lockImage(LiveLock.START))
        assertEquals("/live/privacy_1.png", old.lockImage(LiveLock.PAUSE))
        assertEquals(true, old.startLocked)
        //tirou a imagem da tela pausada: ela não volta sozinha
        val cleared = LiveConfig.fromJson(JSONObject(old.withLockImage(LiveLock.PAUSE, "").toJson().toString()))
        assertEquals("", cleared.pauseImage)
        assertEquals("/live/privacy_1.png", cleared.startImage)
    }

    @Test
    fun openingTheScreenTurnsTheLockIntoAPause() {
        //começa pela tela inicial e continua nela
        var now = LiveLock.next(LiveLock.START, locked = true)
        assertEquals(LiveLock.START, now)
        //mostrou a tela pela primeira vez: daí em diante todo bloqueio é a pausada
        now = LiveLock.next(now, locked = false)
        repeat(3) { now = LiveLock.next(now, locked = true); assertEquals(LiveLock.PAUSE, now); now = LiveLock.next(now, locked = false) }
        //live que já começa mostrando o celular
        assertEquals(LiveLock.PAUSE, LiveLock.next(LiveLock.START, locked = false))
    }

    /** a escolha do começo é da pessoa: só ela muda, e quem já tinha uma tela inicial começa por ela */
    @Test
    fun howTheLiveStarts() {
        fun read(json: String) = LiveConfig.fromJson(JSONObject(json)).startLocked
        assertEquals(false, read("{}"))
        assertEquals(true, read("""{"privacyImagePath":"/live/a.mp4","privacyEnabled":false}"""))
        assertEquals(false, read("""{"privacyImagePath":"/live/a.mp4","privacyEnabled":true,"startLocked":false}"""))
    }

    @Test
    fun normalizeUser() {
        assertEquals("russoviller.mc", LiveConfig.normalizeUser(" @russoviller.mc "))
        assertEquals("russoviller.mc", LiveConfig.normalizeUser("https://www.tiktok.com/@russoviller.mc/live?lang=pt"))
        assertEquals("", LiveConfig.normalizeUser("  "))
    }

    @Test
    fun blocksOnlyLiveMedia() {
        assertTrue(TikTokLiveChat.isMediaStream("https://pull-f5-sg01.tiktokcdn.com/stage/stream-123.flv?expire=1"))
        assertTrue(TikTokLiveChat.isMediaStream("https://pull-hls-f16.tiktokcdn.com/game/stream-1/index.m3u8"))
        assertFalse(TikTokLiveChat.isMediaStream("https://www.tiktok.com/@user/live"))
        assertFalse(TikTokLiveChat.isMediaStream("https://webcast.tiktok.com/webcast/im/fetch/?room_id=1"))
        assertFalse(TikTokLiveChat.isMediaStream("https://sf16-website-login.neutral.ttwstatic.com/obj/main.js"))
    }

    @Test
    fun roomInfoViewersAndStatus() {
        val live = TikTokLiveChat.parseRoomInfo(
            """{"data":{"liveRoom":{"status":2,"liveRoomStats":{"enterCount":900,"userCount":57}},
               "user":{"status":2,"avatarThumb":"https://p16.tiktokcdn.com/a.webp","roomId":"7"}},"statusCode":0}"""
        )
        assertEquals(57L, live.viewers)
        assertTrue(live.live)
        assertEquals("https://p16.tiktokcdn.com/a.webp", live.avatar)
        val ended = TikTokLiveChat.parseRoomInfo("""{"data":{"liveRoom":{"status":4},"user":{"status":4}},"statusCode":0}""")
        assertFalse(ended.live)
        val err = TikTokLiveChat.parseRoomInfo("""{"statusCode":19881007,"data":{}}""")
        assertEquals(19881007, err.statusCode)
        // fim da live só com resposta real do TikTok (erro da consulta não conta como fim)
        assertTrue(ended.notLive)
        assertFalse(err.notLive)
        assertFalse(live.notLive)
        assertEquals("7", live.roomId)
    }

    /** O lugar da tela do jogo é guardado por formato; um arquivo antigo, ou estragado, fica como sempre foi. */
    @Test
    fun gameScreenIsKept() {
        val c = LiveConfig(tallScreen = LiveScreen(1.4f, 0.62f, 0.31f)); val back = LiveConfig.fromJson(JSONObject(c.toJson().toString()))
        assertEquals(c.tallScreen, back.tallScreen); assertTrue(back.wideScreen.still)
        assertTrue(LiveConfig.fromJson(JSONObject("{}")).tallScreen.still)
        val bad = LiveConfig.fromJson(JSONObject("""{"tallScreen":{"zoom":900,"x":"a"},"wideScreen":7}""")); assertEquals(LiveScreen(LiveScreen.MAX_ZOOM), bad.tallScreen); assertTrue(bad.wideScreen.still)
    }
}
