package com.russoviller.cryogenic.game.media

import android.app.Application
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Os anúncios do Spotify e dos outros players viram a música que os mods leem. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PhoneMediaTest {
    private fun spotifyTrack(name: String, length: Int = 200_000, sent: Long = 0L) = Intent("com.spotify.music.metadatachanged")
        .putExtra("id", "spotify:track:1").putExtra("track", name).putExtra("artist", "A").putExtra("album", "B").putExtra("length", length).putExtra("timeSent", sent)
    private fun spotifyState(on: Boolean, at: Int) = Intent("com.spotify.music.playbackstatechanged").putExtra("playing", on).putExtra("playbackPosition", at)

    @Test
    fun spotifyPlaysPausesAndChanges() {
        assertNull(PhoneMedia.heard(null, spotifyState(true, 5000), 0L, 0L))
        var now = PhoneMedia.heard(null, spotifyTrack("Um", sent = 1_000L), 10_000L, 1_300L)!!
        var t = PhoneMedia.track(now, 12_000L)
        assertEquals("Um", t.title); assertEquals(listOf("A"), t.artists); assertEquals("Playing", t.status); assertEquals(200_000_000L, t.lengthUs); assertEquals(2_300_000L, t.positionUs)
        now = PhoneMedia.heard(now, spotifyState(false, 30_000), 40_000L, 0L)!!
        t = PhoneMedia.track(now, 90_000L)
        assertEquals("Paused", t.status); assertEquals(30_000_000L, t.positionUs)
        now = PhoneMedia.heard(now, spotifyState(true, 30_000), 100_000L, 0L)!!
        assertEquals(35_000_000L, PhoneMedia.track(now, 105_000L).positionUs)
        now = PhoneMedia.heard(now, spotifyTrack("Dois"), 106_000L, 0L)!!
        assertEquals("Dois", now.title); assertEquals(0L, PhoneMedia.track(now, 106_000L).positionUs)
        //não passa do fim da música
        assertEquals(200_000_000L, PhoneMedia.track(now, 9_000_000L).positionUs)
    }

    @Test
    fun otherPlayers() {
        val now = PhoneMedia.heard(null, Intent("com.android.music.metachanged").putExtra("track", "X").putExtra("artist", "").putExtra("playing", false).putExtra("duration", 180L).putExtra("position", 4_000L), 0L, 0L)!!
        val t = PhoneMedia.track(now, 1_000L)
        assertEquals("Paused", t.status); assertEquals(emptyList<String>(), t.artists); assertEquals(180_000_000L, t.lengthUs); assertEquals(4_000_000L, t.positionUs)
        //um anúncio sem nome de outro player não muda a música
        assertEquals(now, PhoneMedia.heard(now, spotifyState(true, 1), 2_000L, 0L))
    }
}
