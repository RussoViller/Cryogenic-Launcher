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

package com.russoviller.cryogenic.ui.screens.content.companion

import android.animation.ValueAnimator
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import com.russoviller.cryogenic.music.CryoPlayer
import com.russoviller.cryogenic.utils.logging.Logger

/** A música da loja: toca em laço enquanto ela está aberta, entra e sai aos poucos, e o botão dela fica lembrado. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class ShopMusic(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("hyoka_closet", Context.MODE_PRIVATE)
    private var player: ExoPlayer? = null
    private var fade: ValueAnimator? = null
    private var level = 0f

    var on by mutableStateOf(prefs.getBoolean("shop_music", true))
        private set

    fun toggle() {
        on = !on
        prefs.edit().putBoolean("shop_music", on).apply()
        if (on) play() else hush()
    }

    /** Com o player de música do Launcher tocando, quem manda é a música que a pessoa escolheu. */
    fun play() {
        if (!on || CryoPlayer.playing) return
        val p = player ?: runCatching { open("companion/shop/loop.ogg", loop = true) }
            .onFailure { Logger.warning("ShopMusic", "Shop music not loaded", it) }.getOrNull()?.also { player = it; it.volume = 0f; level = 0f } ?: return
        p.playWhenReady = true
        glide(LOUD, 900) {}
    }

    fun hush() = glide(0f, 260) { player?.playWhenReady = false }

    /** O "tcharam" do código que deu certo; a música abaixa um pouco por baixo dele. */
    fun won() {
        if (!on) return
        glide(LOUD * 0.30f, 120) {}
        runCatching {
            open("companion/shop/won.ogg", loop = false).apply {
                volume = 0.85f
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) done() }
                    override fun onPlayerError(error: PlaybackException) = done()
                    private fun done() { release(); if (on && player?.playWhenReady == true) glide(LOUD, 900) {} }
                })
                playWhenReady = true
            }
        }.onFailure { Logger.warning("ShopMusic", "Shop sound not loaded", it) }
    }

    /** Fechando a loja: some em um instante e solta o player. */
    fun close() {
        val p = player ?: return
        glide(0f, 320) { p.release(); if (player === p) player = null }
    }

    private fun glide(to: Float, ms: Long, then: () -> Unit) {
        fade?.cancel()
        val p = player ?: return
        fade = ValueAnimator.ofFloat(level, to).apply {
            duration = ms
            addUpdateListener { level = it.animatedValue as Float; runCatching { p.volume = level } }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var stopped = false
                override fun onAnimationCancel(animation: android.animation.Animator) { stopped = true }
                override fun onAnimationEnd(animation: android.animation.Animator) { if (!stopped) then() }
            })
            start()
        }
    }

    private fun open(asset: String, loop: Boolean): ExoPlayer {
        //só áudio: nada de criar decodificador de vídeo
        val renderers = RenderersFactory { handler, _, audio, _, _ -> arrayOf<Renderer>(MediaCodecAudioRenderer(app, MediaCodecSelector.DEFAULT, handler, audio)) }
        return ExoPlayer.Builder(app, renderers).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_GAME).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), false)
            repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            setMediaItem(MediaItem.fromUri(Uri.parse("asset:///$asset")))
            prepare()
        }
    }

    private companion object { const val LOUD = 0.62f }
}

/** A música acompanha a loja: para com o Launcher fora da tela e volta com ele. */
@Composable
internal fun rememberShopMusic(): ShopMusic {
    val context = LocalContext.current
    val music = remember { ShopMusic(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val watch = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> music.play()
                Lifecycle.Event.ON_STOP -> music.hush()
                else -> {}
            }
        }
        lifecycle.addObserver(watch)
        onDispose { lifecycle.removeObserver(watch); music.close() }
    }
    LaunchedEffect(CryoPlayer.playing) { if (CryoPlayer.playing) music.hush() else if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) music.play() }
    return music
}
