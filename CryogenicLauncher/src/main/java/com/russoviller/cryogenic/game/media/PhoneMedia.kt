package com.russoviller.cryogenic.game.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.russoviller.cryogenic.utils.logging.Logger

/** Música que está tocando no celular, no formato que os mods de PC esperam (MPRIS). */
data class PhoneTrack(
    val title: String,
    val artists: List<String>,
    val album: String,
    val lengthUs: Long,
    val positionUs: Long,
    val status: String,
    val rate: Double,
    val source: String
)

/**
 * A música que o Spotify e outros players anunciam para o celular inteiro (no Spotify: Configurações → Status da transmissão do
 * dispositivo).
 *
 * Não usa o acesso às notificações de propósito: um app que declara esse acesso é barrado pelo Play Protect ao ser instalado
 * fora da Play Store. Por isso os apps que não anunciam nada (YouTube) não aparecem aqui.
 */
object PhoneMedia {
    private const val TAG = "PhoneMedia"
    const val SPOTIFY = "com.spotify.music"
    private const val SPOTIFY_TRACK = "$SPOTIFY.metadatachanged"
    private const val SPOTIFY_STATE = "$SPOTIFY.playbackstatechanged"
    private const val PLAYER = "com.android.music"
    private const val PLAYER_TRACK = "$PLAYER.metachanged"
    private const val PLAYER_STATE = "$PLAYER.playstatechanged"

    /** [at] = quando a posição [positionMs] valia (elapsedRealtime) */
    internal data class Playing(val title: String, val artist: String, val album: String, val lengthMs: Long, val positionMs: Long, val at: Long, val playing: Boolean, val source: String)

    @Volatile
    private var now: Playing? = null
    private var listening = false

    /** Começa a ouvir os players (uma vez por processo). */
    @Synchronized
    fun start(context: Context) {
        if (listening) return
        val filter = IntentFilter().apply { listOf(SPOTIFY_TRACK, SPOTIFY_STATE, PLAYER_TRACK, PLAYER_STATE).forEach(::addAction) }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                runCatching { now = heard(now, intent, SystemClock.elapsedRealtime(), System.currentTimeMillis()) }
                    .onFailure { Logger.warning(TAG, "Could not read the track: ${it.message}") }
            }
        }
        runCatching { ContextCompat.registerReceiver(context.applicationContext, receiver, filter, ContextCompat.RECEIVER_EXPORTED); listening = true }
            .onFailure { Logger.warning(TAG, "Cannot listen to the players: ${it.message}") }
    }

    /** O que muda em [before] com o anúncio [intent]. */
    internal fun heard(before: Playing?, intent: Intent, at: Long, wall: Long): Playing? {
        val action = intent.action ?: return before
        val spotify = action.startsWith(SPOTIFY)
        val source = if (spotify) SPOTIFY else PLAYER
        //quanto tempo o anúncio levou para chegar
        val late = intent.getLongExtra("timeSent", 0L).takeIf { it > 0L }?.let { (wall - it).coerceIn(0L, 10_000L) } ?: 0L
        val playing = if (intent.hasExtra("playing")) intent.getBooleanExtra("playing", false) else null
        val position = number(intent, if (spotify) "playbackPosition" else "position")
        val title = intent.getStringExtra("track")
        if (title.isNullOrBlank()) {
            val old = before?.takeIf { it.source == source } ?: return before
            val on = playing ?: old.playing
            val from = position ?: old.positionAt(at)
            return old.copy(playing = on, positionMs = from + if (on) late else 0L, at = at)
        }
        val length = number(intent, if (spotify) "length" else "duration") ?: 0L
        val same = before != null && before.source == source && before.title == title
        val on = playing ?: if (same) before!!.playing else true
        return Playing(
            title = title, artist = intent.getStringExtra("artist").orEmpty(), album = intent.getStringExtra("album").orEmpty(),
            //alguns players mandam a duração em segundos
            lengthMs = if (length in 1L..9_999L) length * 1000L else length,
            positionMs = position ?: if (same) before!!.positionAt(at) else if (on) late else 0L,
            at = at, playing = on, source = source
        )
    }

    private fun number(intent: Intent, key: String): Long? {
        @Suppress("DEPRECATION")
        val value = intent.extras?.get(key) as? Number ?: return null
        return value.toLong().takeIf { it >= 0L }
    }

    private fun Playing.positionAt(time: Long): Long {
        val p = if (playing) positionMs + (time - at) else positionMs
        return if (lengthMs > 0L) p.coerceAtMost(lengthMs) else p
    }

    /** A música de agora, ou null se nenhum player anunciou nada. */
    fun current(): PhoneTrack? = now?.let { track(it, SystemClock.elapsedRealtime()) }

    internal fun track(p: Playing, time: Long) = PhoneTrack(
        title = p.title,
        artists = p.artist.takeIf { it.isNotBlank() }?.let { listOf(it) } ?: emptyList(),
        album = p.album,
        lengthUs = p.lengthMs * 1000L,
        positionUs = p.positionAt(time) * 1000L,
        status = if (p.playing) "Playing" else "Paused",
        rate = 1.0,
        source = p.source
    )

    /** Aperta uma tecla de mídia, como a de um fone: vai para o app que está tocando. */
    fun press(context: Context, key: Int) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
    }
}
