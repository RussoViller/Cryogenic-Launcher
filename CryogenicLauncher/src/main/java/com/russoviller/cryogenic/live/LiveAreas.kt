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

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.streamer.CroppedImage
import com.russoviller.cryogenic.streamer.StreamExtrasStore
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.DefaultSwitch
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoDock
import com.russoviller.cryogenic.ui.components.cryoGradient
import kotlinx.coroutines.delay
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.streamer.StreamOverlayStore
import com.russoviller.cryogenic.streamer.StreamTextView
import com.russoviller.cryogenic.streamer.on
import java.util.Locale

/* As sete áreas da live. Cada uma tem dois painéis (ver LivePanes): o que se vê ou se aperta, e os ajustes dele. */

// ======================================================================== ir ao vivo

/** O botão de ir ao vivo com o estado da live; do lado, a conexão com o TikTok ou, no ar, o que o chat está dizendo. */
@Composable
internal fun AirArea(ui: LiveUi, wide: Boolean) = LivePanes(wide, 0.54f, main = { AirHero(ui, if (wide) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(290.dp)) }) {
    if (ui.active) AirChat(ui) else AirConnection(ui)
}

@Composable
private fun AirHero(ui: LiveUi, modifier: Modifier) {
    val status = LiveClient.status; val onAir = status == LiveStatus.LIVE; val accent = liveAccent(status); val elapsed = rememberLiveElapsed(LiveClient.startedAt)
    val shape = RoundedCornerShape(28.dp); val broken = LiveClient.error != null && status != LiveStatus.LIVE
    BoxWithConstraints(modifier) {
        //o botão grande usa a altura que sobra: a escolha de baixo cabe sempre
        val button = (maxHeight - if (broken) 232.dp else if (ui.active && ui.locked) 222.dp else 206.dp).coerceIn(54.dp, 98.dp)
        Column(
            Modifier.fillMaxSize().clip(shape).background(Brush.verticalGradient(listOf(CryoGlassColors.Navy, CryoGlassColors.Deep)))
                .drawBehind { drawRect(Brush.radialGradient(listOf((if (ui.active) accent else TikTokPink).copy(alpha = 0.26f), Color.Transparent), Offset(size.width / 2f, size.height * 0.46f), size.width * 0.60f)) }
                .border(1.5.dp, Brush.verticalGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.15f))), shape).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusPill(status, "", accent)
                if (onAir && LiveClient.viewers.isNotEmpty()) StagePill(LiveClient.viewers, TikTokPink, icon = R.drawable.ic_live_viewer)
                if (onAir && LiveClient.bitrateKbps > 0) StagePill("${LiveClient.bitrateKbps} kbps", CryoGlassColors.Ice)
                if (!ui.active) {
                    StagePill("${ui.config.resolution}p · ${ui.config.fps}", CryoGlassColors.Ice)
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.widthIn(max = 170.dp).clip(CircleShape).background(Amber.copy(alpha = 0.16f)).border(1.dp, Amber.copy(alpha = 0.6f), CircleShape).padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_warning_filled), null, Modifier.size(13.dp), tint = Amber)
                        Text(stringResource(R.string.cryo_live_testing_banner), Modifier.basicMarquee(), color = Amber, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                GoLive(ui, button)
                //no ar, o tempo de live bem grande; o botão já virou o de parar
                val act = stringResource(if (ui.active) R.string.cryo_live_stop else R.string.cryo_live_start)
                Text(
                    if (onAir && elapsed.isNotEmpty()) elapsed else act, Modifier.padding(top = 7.dp), color = Color.White, fontWeight = FontWeight.Black, maxLines = 1,
                    style = (if (onAir) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge).copy(fontFeatureSettings = "tnum")
                )
                AirNote(ui, status)
            }
            Row(Modifier.fillMaxWidth().height(78.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MicTile(ui, Modifier.weight(0.31f).fillMaxHeight())
                LiveView(ui, Modifier.weight(0.69f).fillMaxHeight())
            }
        }
    }
}

/** O microfone da live: um toque liga ou muta. */
@Composable
private fun MicTile(ui: LiveUi, modifier: Modifier) {
    val shape = RoundedCornerShape(24.dp); val accent = if (ui.mic) Good else TikTokPink; val label = stringResource(if (ui.mic) R.string.cryo_live_mic_on else R.string.cryo_live_mic_off).plain()
    Column(
        modifier.alpha(if (ui.canMic) 1f else 0.4f).clip(shape).background(accent.copy(alpha = 0.16f)).border(1.2.dp, accent.copy(alpha = 0.7f), shape)
            .semantics(mergeDescendants = true) { contentDescription = label }.clickable(enabled = ui.canMic, role = Role.Switch) { ui.setMic(!ui.mic) }.padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(accent.copy(alpha = 0.34f)), contentAlignment = Alignment.Center) {
            Icon(
                painterResource(R.drawable.ic_cryo_mic), null,
                Modifier.size(20.dp).drawWithContent { drawContent(); if (!ui.mic) drawLine(accent, Offset(size.width * 0.06f, size.height * 0.06f), Offset(size.width * 0.94f, size.height * 0.94f), 2.4.dp.toPx(), StrokeCap.Round) }, tint = Color.White
            )
        }
        Text(label, color = Color.White, fontWeight = FontWeight.Black, maxLines = 1, textAlign = TextAlign.Center, autoSize = TextAutoSize.StepBased(7.5.sp, 12.sp, 0.5.sp), style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp))
    }
}

@Composable
private fun StatusPill(status: LiveStatus, elapsed: String, accent: Color) = StagePill(
    when (status) {
        LiveStatus.LIVE -> stringResource(R.string.cryo_live_status_live) + if (elapsed.isEmpty()) "" else "  $elapsed"
        LiveStatus.CONNECTING -> stringResource(R.string.cryo_live_status_connecting)
        LiveStatus.RECONNECTING -> stringResource(R.string.cryo_live_status_reconnecting)
        LiveStatus.ERROR -> stringResource(R.string.cryo_live_status_error)
        LiveStatus.IDLE -> stringResource(R.string.cryo_live_status_idle)
    }, accent, filled = status == LiveStatus.LIVE, dot = true
)

/** O que falta, o que deu errado ou como a live está, embaixo do botão. */
@Composable
private fun AirNote(ui: LiveUi, status: LiveStatus) {
    val error = LiveClient.error.takeIf { status == LiveStatus.ERROR || status == LiveStatus.RECONNECTING || status == LiveStatus.IDLE }; val missing = !ui.active && error == null && !ui.config.isReady
    val tint = if (error != null) Color(0xFFFFAB91) else if (missing) Amber else if (ui.active && LiveClient.privacy) TikTokPink else if (ui.active) TikTokCyan else Good
    val text = error ?: stringResource(if (ui.active && LiveClient.privacy) R.string.cryo_live_privacy_active else if (ui.active) R.string.cryo_live_streaming else if (missing) R.string.cryo_live_not_ready else R.string.cryo_live_ready)
    Text(
        buildAnnotatedString { withStyle(SpanStyle(color = tint)) { append("●  ") }; append(text) }, Modifier.padding(horizontal = 10.dp), color = CryoGlassColors.Frost, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = if (error != null) 3 else 2, overflow = TextOverflow.Ellipsis
    )
}

/** O botão grande: o miolo cheio de gravar; no ar ele vira o quadrado de parar e as ondas saem dele. */
@Composable
private fun GoLive(ui: LiveUi, side: Dp) {
    val enabled = ui.active || ui.config.isReady; val name = stringResource(if (ui.active) R.string.cryo_live_stop else R.string.cryo_live_start)
    val square by animateFloatAsState(if (ui.active) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 320f), label = "stop")
    val wave = if (ui.active) rememberInfiniteTransition(label = "air").animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "air") else null
    Box(
        Modifier.size(side).drawBehind {
            val r = size.minDimension / 2f
            for (k in 1..3) drawCircle(TikTokPink.copy(alpha = 0.26f / k), r + k * 15.dp.toPx(), style = Stroke(1.3.dp.toPx()))
            wave?.let { w -> for (k in 0..1) { val t = (w.value + k * 0.5f) % 1f; drawCircle(TikTokPink.copy(alpha = 0.7f * (1f - t)), r + 52.dp.toPx() * t, style = Stroke(3.dp.toPx() * (1f - t) + 0.5f)) } }
        }.alpha(if (enabled) 1f else 0.45f).clip(CircleShape).background(Brush.linearGradient(if (ui.active) listOf(Color(0xFF8E1738), Color(0xFF4A0D1D)) else listOf(Color(0xFFFF6B88), TikTokPink, Color(0xFFD3123F))))
            .border(2.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.20f))), CircleShape)
            .semantics { contentDescription = name }.clickable(enabled = enabled, role = Role.Button, onClick = if (ui.active) ui.stop else ui.start)
            .drawBehind {
                drawCircle(Color.White, size.minDimension * 0.27f, style = Stroke(5.dp.toPx()))
                val s = size.minDimension * (0.34f - 0.10f * square); drawRoundRect(Color.White, Offset((size.width - s) / 2f, (size.height - s) / 2f), Size(s, s), CornerRadius(s / 2f * (1f - 0.62f * square)))
            }
    )
}

/** O servidor e a chave, com a explicação de onde eles ficam. */
@Composable
private fun AirConnection(ui: LiveUi) {
    val c = ui.config; val ok = c.isReady
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Image(painterResource(R.drawable.ic_live_tiktok), null, Modifier.size(22.dp))
        Text(stringResource(R.string.cryo_live_connection), Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.size(24.dp).clip(CircleShape).background((if (ok) Good else Amber).copy(alpha = 0.24f)), contentAlignment = Alignment.Center) { Icon(painterResource(if (ok) R.drawable.ic_check else R.drawable.ic_warning_filled), null, Modifier.size(15.dp), tint = if (ok) Good else Amber) }
    }
    LiveField(c.serverUrl, stringResource(R.string.cryo_live_server_hint), R.drawable.ic_link, keyboard = KeyboardType.Uri, enabled = !ui.active) { v -> ui.update { it.copy(serverUrl = v.trim()) } }
    LiveField(c.streamKey, stringResource(R.string.cryo_live_key_hint), R.drawable.ic_star_outlined, secret = true, enabled = !ui.active) { v -> ui.update { it.copy(streamKey = v.trim()) } }
    Note(stringResource(R.string.cryo_live_key_help), R.drawable.ic_help_outlined)
    Note(stringResource(R.string.cryo_live_screen_note), R.drawable.ic_info_outlined)
}

/** No ar: os comentários, o mais novo em cima. */
@Composable
private fun AirChat(ui: LiveUi) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(painterResource(R.drawable.ic_live_comment), null, Modifier.size(20.dp), tint = CryoGlassColors.Ice)
        Text(stringResource(R.string.cryo_live_section_chat), Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (LiveClient.viewers.isNotEmpty()) StagePill(LiveClient.viewers, TikTokPink, icon = R.drawable.ic_live_viewer)
    }
    if (LiveClient.chatState != TikTokLiveChat.STATE_OK) ChatState(ui)
    val messages = LiveClient.chat.takeLast(40).asReversed()
    if (messages.isEmpty() && LiveClient.chatState == TikTokLiveChat.STATE_OK) Note(stringResource(R.string.cryo_live_chat_empty), R.drawable.ic_live_comment)
    messages.forEach { m ->
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.26f)).padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (m.user.isNotBlank()) Text(m.user, color = TikTokCyan, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(m.text, color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ======================================================================== a tela da live

/** O vídeo como quem assiste vê e o formato dele; do lado, a tela que entra no lugar do jogo ao bloquear. */
@Composable
internal fun ScreenArea(ui: LiveUi, wide: Boolean) {
    //a tela de bloqueio que a pessoa está assistindo, no lugar do vídeo da live
    var watching by remember { mutableStateOf<LiveLock?>(null) }
    val watch = watching?.takeIf { ui.config.lockImage(it).isNotEmpty() && ui.saving != it }
    //sem o painel do lado ela ficaria fora da vista: abre na tela toda
    if (!wide && watch != null) LiveFullscreenPreview(ui, watch) { watching = null }
    LivePanes(wide, 0.55f, main = {
        Column(if (wide) Modifier.fillMaxSize() else Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LiveStage(if (wide) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().height(208.dp), ui, watch.takeIf { wide }) { watching = null }
            Row(Modifier.fillMaxWidth().cryoDock(24.dp).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FormatButton(stringResource(R.string.cryo_live_orientation_landscape), !ui.tall, !ui.active, turned = true) { ui.update { it.copy(orientation = LiveOrientation.LANDSCAPE) } }
                FormatButton(stringResource(R.string.cryo_live_orientation_portrait), ui.tall, !ui.active, turned = false) { ui.update { it.copy(orientation = LiveOrientation.PORTRAIT) } }
            }
        }
    }) {
        LiveView(ui, Modifier.fillMaxWidth().height(82.dp))
        LiveLock.entries.forEach { screen -> LiveLockCard(ui, screen, playing = watch == screen) { watching = if (watch == screen) null else screen } }
        if (ui.pickFailed) Note(stringResource(R.string.cryo_stream_image_failed), R.drawable.ic_warning_filled, Color(0xFFFFAB91))
        Note(stringResource(R.string.cryo_live_lock_mute), R.drawable.ic_cryo_volume)
        Note(stringResource(R.string.cryo_live_lock_note), R.drawable.ic_image_outlined)
    }
}

@Composable
private fun RowScope.FormatButton(label: String, on: Boolean, enabled: Boolean, turned: Boolean, onPick: () -> Unit) {
    val ink = if (on) CryoGlassColors.Deep else Color.White; val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.weight(1f).height(40.dp).alpha(if (enabled || on) 1f else 0.4f).clip(shape).background(Color.White.copy(alpha = 0.06f)).then(if (on) Modifier.cryoBackground(cryoGradient()) else Modifier).border(1.dp, Color.White.copy(alpha = if (on) 0.65f else 0.14f), shape)
            .semantics(mergeDescendants = true) { selected = on }.clickable(enabled = enabled && !on, role = Role.RadioButton, onClick = onPick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
    ) {
        Icon(painterResource(R.drawable.ic_cryo_phone), null, Modifier.size(20.dp).rotate(if (turned) 90f else 0f), tint = ink)
        Text(label, Modifier.weight(1f, fill = false), color = ink, fontWeight = FontWeight.Black, maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, 13.sp, 0.5.sp), style = MaterialTheme.typography.labelLarge.copy(shadow = null, letterSpacing = 0.sp))
    }
}

/** O vídeo como quem assiste vê, com o estado da live e o chat por cima. [watch] = a tela de bloqueio aberta para assistir. */
@Composable
private fun LiveStage(modifier: Modifier, ui: LiveUi, watch: LiveLock?, onCloseWatch: () -> Unit) {
    val status = LiveClient.status; val elapsed = rememberLiveElapsed(LiveClient.startedAt); val onAir = status == LiveStatus.LIVE; val accent = liveAccent(status)
    var full by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(CryoGlassColors.Navy, CryoGlassColors.Deep)))
            .drawBehind { drawRect(Brush.radialGradient(listOf(accent.copy(alpha = if (onAir) 0.34f else 0.20f), Color.Transparent), Offset(size.width / 2f, size.height * 1.05f), size.width * 0.62f)) }
            .border(1.5.dp, Brush.verticalGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.15f))), shape)
    ) {
        //na tela cheia quem toca é ela: aqui o vídeo espera, senão os dois tocariam juntos
        LiveMonitor(Modifier.fillMaxSize().padding(8.dp), ui, accent, watch, paused = full)
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (watch != null) StagePill(stringResource(watch.title), CryoGlassColors.Ice, icon = R.drawable.ic_play_arrow_filled)
            else {
                StatusPill(status, elapsed, accent)
                if (onAir && LiveClient.viewers.isNotEmpty()) StagePill(LiveClient.viewers, TikTokPink, icon = R.drawable.ic_live_viewer)
            }
            Spacer(Modifier.weight(1f))
            StageButton(R.drawable.ic_cryo_resize, stringResource(R.string.cryo_live_fullscreen_open)) { full = true }
            if (watch != null) StageButton(R.drawable.ic_close, stringResource(R.string.generic_close), onCloseWatch)
        }
        //como no TikTok: o chat por cima do vídeo, embaixo à esquerda
        if (ui.active && watch == null) Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { LiveClient.chat.takeLast(3).forEach { StageComment(it) } }
    }
    if (full) LiveFullscreenPreview(ui, watch) { full = false }
}

@Composable
private fun StageButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) = Box(
    Modifier.size(38.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape).clickable(onClickLabel = label, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center
) { Icon(painterResource(icon), label, Modifier.size(19.dp), tint = Color.White) }

/** A moldura do vídeo: ela mesma vira de deitada para em pé quando o formato muda. */
@Composable
private fun LiveMonitor(modifier: Modifier, ui: LiveUi, accent: Color, watch: LiveLock?, paused: Boolean) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val turn by animateFloatAsState(if (ui.tall) 1f else 0f, spring(dampingRatio = 0.72f, stiffness = 260f), label = "format")
        val wide = minOf(maxWidth, maxHeight * (16f / 9f)); val tallW = maxHeight * (9f / 16f)
        val w = wide + (tallW - wide) * turn; val h = wide * (9f / 16f) + (maxHeight - wide * (9f / 16f)) * turn
        val shape = RoundedCornerShape(20.dp)
        Box(Modifier.size(w, h).clip(shape).background(Color.Black.copy(alpha = 0.72f)).border(1.dp, accent.copy(alpha = 0.45f), shape), contentAlignment = Alignment.Center) { if (watch == null) LivePicture(ui.tall, big = false, accent = accent) else if (!paused) LiveLockWatch(ui.config.lockImage(watch)) }
    }
}

/** O vídeo da live, ou um desenho dela enquanto não começa. */
@Composable
private fun BoxScope.LivePicture(tall: Boolean, big: Boolean, accent: Color) {
    val streaming = LiveClient.status == LiveStatus.LIVE || LiveClient.status == LiveStatus.RECONNECTING
    if (streaming && !LocalInspectionMode.current) {
        AndroidView(modifier = if (tall) Modifier.fillMaxHeight().aspectRatio(9f / 16f) else Modifier.fillMaxSize(), factory = { ctx -> LivePreview.createView(ctx) })
        return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val s = if (big) 92.dp else 62.dp
        Box(
            Modifier.size(s).drawBehind {
                for (k in 1..3) drawCircle(accent.copy(alpha = 0.34f / k), size.minDimension / 2f * (0.62f + 0.38f * k), style = Stroke(1.5.dp.toPx()))
            }.clip(CircleShape).cryoBackground(cryoGradient()),
            contentAlignment = Alignment.Center
        ) { Icon(painterResource(R.drawable.ic_cryo_stream), null, Modifier.size(s * 0.5f), tint = CryoGlassColors.Deep) }
        if (!tall || big) Text(
            stringResource(R.string.cryo_live_preview_idle), Modifier.padding(top = if (big) 30.dp else 14.dp, start = 16.dp, end = 16.dp), color = CryoGlassColors.Frost.copy(alpha = 0.85f),
            style = if (big) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StagePill(text: String, accent: Color, filled: Boolean = false, dot: Boolean = false, @DrawableRes icon: Int? = null) {
    Row(
        Modifier.clip(CircleShape).background(if (filled) accent else Color.Black.copy(alpha = 0.55f)).border(1.dp, accent.copy(alpha = 0.7f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (dot) Box(Modifier.size(7.dp).clip(CircleShape).background(if (filled) Color.White else accent))
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(14.dp), tint = Color.White)
        Text(text, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum", shadow = null), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StageComment(m: LiveChatMessage) {
    Row(Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 10.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (m.user.isNotBlank()) Text(m.user, Modifier.widthIn(max = 120.dp), color = TikTokCyan, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(m.text, Modifier.weight(1f, fill = false), color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Prévia da live na tela inteira do celular (com a live ligada ou desligada).
 * Enquanto aberta, ela recebe a prévia; ao fechar, a prévia volta para a telinha.
 */
@Composable
private fun LiveFullscreenPreview(ui: LiveUi, watch: LiveLock?, onClose: () -> Unit) {
    FullScreenDialog(onClose) {
        val elapsed = rememberLiveElapsed(LiveClient.startedAt)
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            val ratio = 16f / 9f
            Box(if (maxWidth / maxHeight > ratio) Modifier.fillMaxHeight().aspectRatio(ratio) else Modifier.fillMaxWidth().aspectRatio(ratio), contentAlignment = Alignment.Center) {
                if (watch == null) LivePicture(ui.tall, big = true, accent = CryoGlassColors.Ice)
                else Box(if (ui.tall) Modifier.fillMaxHeight().aspectRatio(9f / 16f) else Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LiveLockWatch(ui.config.lockImage(watch)) }
            }
            Row(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (watch != null) StagePill(stringResource(watch.title), CryoGlassColors.Ice, icon = R.drawable.ic_play_arrow_filled)
                else if (LiveClient.status == LiveStatus.LIVE) {
                    StagePill(stringResource(R.string.cryo_live_status_live) + "  " + elapsed, TikTokPink, filled = true, dot = true)
                    if (LiveClient.viewers.isNotEmpty()) StagePill(LiveClient.viewers, TikTokPink, icon = R.drawable.ic_live_viewer)
                } else StagePill(stringResource(R.string.cryo_live_status_idle), CryoGlassColors.Ice, dot = true)
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape).clickable(onClick = onClose).padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(painterResource(R.drawable.ic_close), null, Modifier.size(16.dp), tint = Color.White)
                    Text(stringResource(R.string.cryo_live_fullscreen_close), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

// ======================================================================== qualidade

@Composable
internal fun QualityArea(ui: LiveUi, wide: Boolean) {
    val c = ui.config; val free = !ui.active
    LivePanes(wide, 0.56f, main = {
        LiveMainPane(wide) {
            val names = listOf(R.string.cryo_live_res_light, R.string.cryo_live_res_mid, R.string.cryo_live_res_max)
            Label(stringResource(R.string.cryo_live_resolution))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { LiveConfig.RESOLUTIONS.forEachIndexed { i, r -> ChoiceCard("$r", "p", stringResource(names[i]), r == c.resolution, free) { ui.update { it.copy(resolution = r) } } } }
            Label(stringResource(R.string.cryo_live_fps))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { LiveConfig.FRAME_RATES.forEach { f -> ChoiceCard("$f", " FPS", stringResource(if (f >= 60) R.string.cryo_live_fps_60 else R.string.cryo_live_fps_30), f == c.fps, free) { ui.update { it.copy(fps = f) } } } }
            if (ui.active) Note(stringResource(R.string.cryo_live_quality_locked), R.drawable.ic_info_outlined)
        }
    }) {
        VideoSummary(c)
        Label(stringResource(R.string.cryo_live_bitrate))
        val values = listOf(0, 2000, 3000, 4500, 6000)
        val auto = stringResource(R.string.cryo_live_bitrate_auto, c.copy(bitrateKbps = 0).effectiveBitrateKbps())
        Pills(values.map { if (it == 0) auto else "$it kbps" }, values.indexOf(c.bitrateKbps).coerceAtLeast(0), free) { i -> ui.update { it.copy(bitrateKbps = values[i]) } }
    }
}

/** O vídeo que sai com essas escolhas, e quanto de internet ele gasta. */
@Composable
private fun VideoSummary(c: LiveConfig) {
    val (w, h) = c.videoSize(); val kbps = c.effectiveBitrateKbps(); val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Brush.linearGradient(listOf(CryoGlassColors.Ice.copy(alpha = 0.26f), CryoGlassColors.Aurora.copy(alpha = 0.08f)))).border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.5f), shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("$w × $h", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { StagePill("${c.fps} FPS", CryoGlassColors.Ice); StagePill("$kbps kbps", CryoGlassColors.Aurora) }
        //o vídeo mais o som (128 kbps)
        Text(stringResource(R.string.cryo_live_data_hour, String.format(Locale.getDefault(), "%.1f", (kbps + 128) * 3600f / 8f / 1_000_000f)), color = CryoGlassColors.Frost, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
    }
}

// ======================================================================== áudio

@Composable
internal fun AudioArea(ui: LiveUi, wide: Boolean) {
    val c = ui.config
    LivePanes(wide, 0.52f, main = {
        LiveMainPane(wide) {
            MicCard(ui)
            Fader(
                R.drawable.ic_cryo_mic, stringResource(R.string.cryo_live_mic_volume), if (ui.active) LiveClient.micVolume else c.micVolume, 0..100, muted = !ui.mic, iconLabel = stringResource(R.string.cryo_live_mic), onIcon = { if (ui.canMic) ui.setMic(!ui.mic) },
                onLive = if (ui.active) LiveClient::changeMicVolume else null
            ) { v -> if (!ui.active) ui.update { it.copy(micVolume = v) } }
            Fader(
                R.drawable.ic_cryo_volume, stringResource(R.string.cryo_live_internal_volume), if (ui.active) LiveClient.internalVolume else c.internalVolume, 0..100, muted = ui.active && ui.locked,
                onLive = if (ui.active) LiveClient::changeInternalVolume else null
            ) { v -> if (!ui.active) ui.update { it.copy(internalVolume = v) } }
            if (ui.locked) Note(stringResource(R.string.cryo_live_lock_mute), R.drawable.ic_cryo_volume)
            if (ui.active && LiveClient.voiceShared) Note(stringResource(R.string.cryo_live_voice_shared).plain(), R.drawable.ic_cryo_mic, TikTokCyan)
        }
    }) {
        //Microfone da live: o do sistema, celular, fone Bluetooth ou com fio
        Label(stringResource(R.string.cryo_live_mic_device))
        val names = listOf(R.string.cryo_live_mic_auto, R.string.cryo_live_mic_phone, R.string.cryo_live_mic_bt, R.string.cryo_live_mic_wired); val icons = listOf(R.drawable.ic_bolt, R.drawable.ic_cryo_phone, R.drawable.ic_cryo_bluetooth, R.drawable.ic_cryo_headset)
        LiveMicDevice.entries.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { d -> DeviceCard(icons[d.ordinal], stringResource(names[d.ordinal]), d == c.micDevice, !ui.active) { ui.update { it.copy(micDevice = d) } } } }
        }
        if (ui.active && LiveClient.micNote.isNotEmpty()) Note(LiveClient.micNote, R.drawable.ic_cryo_mic, CryoGlassColors.Ice)
        Note(
            stringResource(
                when (c.micDevice) {
                    LiveMicDevice.AUTO -> R.string.cryo_live_mic_auto_note
                    LiveMicDevice.PHONE -> R.string.cryo_live_mic_phone_note
                    LiveMicDevice.BLUETOOTH -> R.string.cryo_live_mic_bt_note
                    LiveMicDevice.WIRED -> R.string.cryo_live_mic_wired_note
                }
            ) + if (ui.active) "\n" + stringResource(R.string.cryo_live_mic_next) else "", R.drawable.ic_info_outlined
        )
    }
}

/** O microfone: um toque liga ou muta, e a cor diz como ele está. */
@Composable
private fun MicCard(ui: LiveUi) {
    val accent = if (ui.mic) Good else TikTokPink; val shape = RoundedCornerShape(24.dp); val label = stringResource(if (ui.mic) R.string.cryo_live_mic_on else R.string.cryo_live_mic_off).plain()
    Row(
        Modifier.fillMaxWidth().alpha(if (ui.canMic) 1f else 0.45f).clip(shape).background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.06f)))).border(1.3.dp, accent.copy(alpha = 0.75f), shape)
            .semantics(mergeDescendants = true) { contentDescription = label }.clickable(enabled = ui.canMic, role = Role.Switch) { ui.setMic(!ui.mic) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(58.dp).clip(CircleShape).background(accent.copy(alpha = 0.34f)).border(1.5.dp, accent, CircleShape), contentAlignment = Alignment.Center) {
            Icon(
                painterResource(R.drawable.ic_cryo_mic), null,
                Modifier.size(30.dp).drawWithContent { drawContent(); if (!ui.mic) drawLine(accent, Offset(size.width * 0.06f, size.height * 0.06f), Offset(size.width * 0.94f, size.height * 0.94f), 3.dp.toPx(), StrokeCap.Round) }, tint = Color.White
            )
        }
        Text(label, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, maxLines = 2)
        DefaultSwitch(checked = ui.mic, onCheckedChange = { if (ui.canMic) ui.setMic(it) })
    }
}

@Composable
private fun RowScope.DeviceCard(@DrawableRes icon: Int, title: String, on: Boolean, enabled: Boolean, onPick: () -> Unit) {
    val ink = if (on) CryoGlassColors.Deep else Color.White; val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.weight(1f).alpha(if (enabled || on) 1f else 0.4f).clip(shape).background(Color.White.copy(alpha = 0.06f)).then(if (on) Modifier.cryoBackground(cryoGradient()) else Modifier).border(1.dp, Color.White.copy(alpha = if (on) 0.65f else 0.14f), shape)
            .semantics(mergeDescendants = true) { selected = on }.clickable(enabled = enabled && !on, role = Role.RadioButton, onClick = onPick).padding(horizontal = 8.dp, vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = if (on) CryoGlassColors.Deep else CryoGlassColors.Ice)
        Text(title, color = ink, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, 12.sp, 0.5.sp), style = MaterialTheme.typography.labelMedium.copy(shadow = null, letterSpacing = 0.sp))
    }
}

// ======================================================================== chat

@Composable
internal fun ChatArea(ui: LiveUi, wide: Boolean) {
    val c = ui.config
    //a prévia acompanha o dedo; o que vale é gravado ao soltar
    var size by remember(c.chatSize) { mutableIntStateOf(c.chatSize) }; var width by remember(c.chatWidth) { mutableIntStateOf(c.chatWidth) }; var opacity by remember(c.chatOpacity) { mutableIntStateOf(c.chatOpacity) }
    LivePanes(wide, 0.54f, main = {
        Column((if (wide) Modifier.fillMaxSize() else Modifier.fillMaxWidth()).cryoDock(26.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Label(stringResource(R.string.cryo_live_chat_position)) }
                Text(stringResource(CORNER_NAMES[c.chatCorner.ordinal]), color = CryoGlassColors.Ice, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            ChatLook(Modifier.fillMaxWidth().then(if (wide) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f)), c, size, width, opacity) { v -> ui.update { it.copy(chatCorner = v) } }
            Switcher(stringResource(R.string.cryo_live_chat_in_game), c.chatInGame) { v -> ui.update { it.copy(chatInGame = v) } }
        }
    }) {
        LiveField(c.tiktokUser, stringResource(R.string.cryo_live_user_hint), R.drawable.ic_person_outlined) { v -> ui.update { it.copy(tiktokUser = LiveConfig.normalizeUser(v)) } }
        ChatState(ui)
        if (LiveClient.chatDetail.isNotEmpty() && ui.active) Text(LiveClient.chatDetail, color = CryoGlassColors.Ice.copy(alpha = 0.8f), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
        Fader(R.drawable.ic_text_format, stringResource(R.string.cryo_live_chat_size), c.chatSize, 70..160, onLive = { size = it }) { v -> ui.update { it.copy(chatSize = v) } }
        Fader(R.drawable.ic_cryo_resize, stringResource(R.string.cryo_live_chat_width), c.chatWidth, 20..60, onLive = { width = it }) { v -> ui.update { it.copy(chatWidth = v) } }
        Fader(R.drawable.ic_cryo_opacity, stringResource(R.string.cryo_live_chat_opacity), c.chatOpacity, 10..100, onLive = { opacity = it }) { v -> ui.update { it.copy(chatOpacity = v) } }
        // chave opcional do servidor de assinatura do chat (mais conexões por dia)
        LiveField(c.chatApiKey, stringResource(R.string.cryo_live_chat_key_hint), R.drawable.ic_star_outlined, secret = true, optional = true) { v -> ui.update { it.copy(chatApiKey = v.trim()) } }
        Note(stringResource(R.string.cryo_live_chat_key_note), R.drawable.ic_info_outlined)
    }
}

/** Como a leitura do chat está; com o @usuário posto e a live desligada não tem nada para dizer. */
@Composable
private fun ChatState(ui: LiveUi) {
    val state = LiveClient.chatState
    if (state.isEmpty() && ui.config.tiktokUser.isNotBlank()) return
    Note(
        stringResource(
            when (state) {
                TikTokLiveChat.STATE_LOADING -> R.string.cryo_live_chat_loading
                TikTokLiveChat.STATE_WAITING -> R.string.cryo_live_chat_waiting
                TikTokLiveChat.STATE_OK -> R.string.cryo_live_chat_ok
                TikTokLiveChat.STATE_NOT_FOUND -> R.string.cryo_live_chat_not_found
                TikTokLiveChat.STATE_BLOCKED -> R.string.cryo_live_chat_blocked
                TikTokLiveChat.STATE_LIMIT -> R.string.cryo_live_chat_limit
                TikTokLiveChat.STATE_ENDED -> R.string.cryo_live_chat_ended
                TikTokLiveChat.STATE_SUSPENDED -> R.string.cryo_live_chat_suspended
                else -> R.string.cryo_live_chat_help
            }
        ), R.drawable.ic_live_comment,
        when (state) { TikTokLiveChat.STATE_OK, TikTokLiveChat.STATE_WAITING -> Good; "", TikTokLiveChat.STATE_LOADING -> CryoGlassColors.Frost; else -> Amber }
    )
}

private val CORNER_NAMES = listOf(R.string.cryo_live_corner_top_left, R.string.cryo_live_corner_top_right, R.string.cryo_live_corner_bottom_left, R.string.cryo_live_corner_bottom_right)
private val CORNERS = listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.BottomStart, Alignment.BottomEnd)

/** O chat por cima de um jogo, no canto, na largura, no tamanho e na opacidade de agora. Tocar noutro canto leva ele para lá. */
@Composable
private fun ChatLook(modifier: Modifier, c: LiveConfig, size: Int, width: Int, opacity: Int, onCorner: (LiveChatCorner) -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    BoxWithConstraints(modifier.clip(shape).gameScene().border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.45f), shape)) {
        //as letras saem um pouco maiores que na escala certa, para dar para ler aqui
        val k = maxWidth / GAME_WIDTH * 1.5f
        LiveChatCorner.entries.forEachIndexed { i, corner ->
            val on = corner == c.chatCorner; val name = stringResource(CORNER_NAMES[i])
            Box(
                Modifier.align(CORNERS[i]).fillMaxWidth(0.5f).fillMaxHeight(0.5f).semantics { contentDescription = name; selected = on }.clickable(interactionSource = null, indication = null, role = Role.RadioButton) { onCorner(corner) },
                contentAlignment = CORNERS[i]
            ) {
                if (!on) Box(Modifier.padding(10.dp).size(54.dp, 26.dp).clip(RoundedCornerShape(9.dp)).background(Color.Black.copy(alpha = 0.22f)).border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_live_comment), null, Modifier.size(14.dp), tint = Color.White.copy(alpha = 0.75f))
                }
            }
        }
        ChatSample(Modifier.align(CORNERS[c.chatCorner.ordinal]).padding(horizontal = 12.dp * k, vertical = 10.dp * k).width(maxWidth * (width / 100f)).alpha(if (c.chatInGame) 1f else 0.3f), c, size / 100f, opacity / 100f, k)
    }
}

/** A largura da tela do jogo que as prévias imitam. */
private val GAME_WIDTH = 880.dp

@Composable
private fun ChatSample(modifier: Modifier, c: LiveConfig, scale: Float, opacity: Float, k: Float) {
    val theme = LiveConfig.menuTheme(c.menuTheme); val plain = c.menuTheme == 0
    val name = if (plain) TikTokCyan else Color(theme.accent); val font = with(LocalDensity.current) { (12.dp * scale * k).toSp() }; val mine = LiveClient.chat.takeLast(3)
    val lines = mine.ifEmpty { listOf(LiveChatMessage(1, "mari.pvp", stringResource(R.string.cryo_live_chat_sample)), LiveChatMessage(2, "joaozinho", stringResource(R.string.cryo_live_chat_sample2))) }
    Column(
        modifier.clip(RoundedCornerShape(14.dp * k)).background((if (plain) Color.Black else Color(theme.background)).copy(alpha = (if (plain) 0.55f else 0.7f) * opacity)).padding(horizontal = 10.dp * k, vertical = 6.dp * k), verticalArrangement = Arrangement.spacedBy(2.dp * k)
    ) {
        val style = TextStyle(fontSize = font, lineHeight = font * 1.25f)
        Text("● LIVE 12:34", color = TikTokPink.copy(alpha = 0.5f + 0.5f * opacity), fontWeight = FontWeight.Black, style = style, maxLines = 1)
        lines.forEach { m ->
            Text(
                buildAnnotatedString {
                    if (m.user.isNotEmpty()) withStyle(SpanStyle(color = name.copy(alpha = 0.4f + 0.6f * opacity), fontWeight = FontWeight.Bold)) { append(m.user + "  ") }
                    withStyle(SpanStyle(color = Color.White.copy(alpha = 0.4f + 0.6f * opacity))) { append(m.text) }
                }, style = style, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val FAR = intArrayOf(3, 3, 4, 5, 5, 4, 4, 3, 2, 2, 3, 4, 6, 7, 7, 6, 5, 4, 3, 3, 2, 3, 4, 4, 5, 6, 6, 5, 4, 3, 2, 2, 3)
private val NEAR = intArrayOf(2, 2, 1, 1, 0, 0, 0, 1, 1, 2, 2, 1, 0, 0, 0, 0, 1, 1, 1, 0, 0, 1, 2, 3, 3, 2, 2, 1, 1, 0, 0, 1, 1)

/** Um cenário de blocos no frio, para as prévias do que fica por cima do jogo. */
private fun Modifier.gameScene(): Modifier = drawWithCache {
    val b = size.width / 32f; val sky = Brush.verticalGradient(listOf(Color(0xFF14264A), Color(0xFF2F68A6), Color(0xFF93CBEA)), endY = size.height * 0.75f)
    onDrawBehind {
        drawRect(sky)
        drawRect(Color(0xFFF4FAFF), Offset(b * 23.5f, b * 2.2f), Size(b * 2.2f, b * 2.2f))
        for (i in 0..32) { val y = size.height * 0.66f - FAR[i] * b * 0.8f; drawRect(Color(0xFF2B557F), Offset(i * b, y), Size(b + 1f, size.height - y)); drawRect(Color(0xFF7FB6D8), Offset(i * b, y), Size(b + 1f, b * 0.35f)) }
        for (i in 0..32) { val y = size.height * 0.82f - NEAR[i] * b * 0.9f; drawRect(Color(0xFF234058), Offset(i * b, y), Size(b + 1f, size.height - y)); drawRect(Color(0xFFE8F6FF), Offset(i * b, y), Size(b + 1f, b * 0.6f)) }
        val s = size.width * 0.036f; val x0 = (size.width - s * 9f) / 2f; val y0 = size.height - s * 1.35f
        drawRect(Color.Black.copy(alpha = 0.45f), Offset(x0, y0), Size(s * 9f, s))
        for (i in 0..8) drawRect(Color.White.copy(alpha = if (i == 0) 0.95f else 0.35f), Offset(x0 + i * s, y0), Size(s, s), style = Stroke(if (i == 0) s * 0.10f else s * 0.05f))
    }
}

// ======================================================================== overlays

/** Os dois formatos, cada um com os overlays no lugar em que eles saem na live; tocar num deles abre o editor. */
@Composable
internal fun OverlaysArea(ui: LiveUi, wide: Boolean, onEditor: (Boolean) -> Unit) {
    StreamOverlayStore.ensureLoaded(); StreamExtrasStore.ensureLoaded()
    LivePanes(wide, 0.60f, main = {
        Row((if (wide) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(230.dp)).cryoDock(26.dp).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OverlayCard(Modifier.weight(1.75f).fillMaxHeight(), false, ui.config, onEditor)
            OverlayCard(Modifier.weight(1f).fillMaxHeight(), true, ui.config, onEditor)
        }
    }) {
        Label(stringResource(R.string.cryo_live_streamer_summary))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CountCard(R.drawable.ic_link, StreamOverlayStore.slots.count { it.enabled && it.url.isNotBlank() }, stringResource(R.string.cryo_stream_tab_links))
            CountCard(R.drawable.ic_image_outlined, StreamExtrasStore.images.count { it.enabled && it.hasImage }, stringResource(R.string.cryo_stream_tab_images))
            CountCard(R.drawable.ic_text_format, StreamExtrasStore.texts.count { it.enabled && it.text.isNotBlank() }, stringResource(R.string.cryo_stream_tab_texts))
        }
        val outside = AllSettings.cryoStreamOutside
        Switcher(stringResource(R.string.cryo_stream_outside), outside.state) { outside.save(it) }
        Note(stringResource(R.string.cryo_stream_outside_note), R.drawable.ic_info_outlined)
        Fader(R.drawable.ic_cryo_volume, stringResource(R.string.cryo_stream_volume), StreamOverlayStore.volume, 0..100) { StreamOverlayStore.changeVolume(it) }
    }
}

@Composable
private fun RowScope.CountCard(@DrawableRes icon: Int, count: Int, label: String) = Column(
    Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = if (count > 0) 0.10f else 0.04f)).border(1.dp, CryoGlassColors.Ice.copy(alpha = if (count > 0) 0.5f else 0.18f), RoundedCornerShape(20.dp)).semantics(mergeDescendants = true) { }.padding(vertical = 10.dp, horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(painterResource(icon), null, Modifier.size(18.dp), tint = CryoGlassColors.Ice)
        Text("$count", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge, maxLines = 1)
    }
    Text(label, color = CryoGlassColors.Frost.copy(alpha = 0.85f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun OverlayCard(modifier: Modifier, tall: Boolean, c: LiveConfig, onEditor: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(20.dp); val title = stringResource(if (tall) R.string.cryo_stream_format_tall else R.string.cryo_stream_format_wide); val open = stringResource(R.string.cryo_stream_editor_open)
    Column(
        modifier.clip(shape).background(Color.Black.copy(alpha = 0.28f)).border(1.2.dp, CryoGlassColors.Ice.copy(alpha = 0.45f), shape).semantics(mergeDescendants = true) { contentDescription = "$open: $title" }.clickable(role = Role.Button) { onEditor(tall) }.padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val ratio = if (tall) 9f / 16f else 16f / 9f; val w = minOf(maxWidth, maxHeight * ratio)
            VideoSketch(Modifier.size(w, w / ratio), tall, c)
        }
        Text("$title · " + if (tall) "9:16" else "16:9", color = Color.White, fontWeight = FontWeight.Black, maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, 13.sp, 0.5.sp), style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.sp))
        Row(
            Modifier.fillMaxWidth().height(36.dp).clip(CircleShape).cryoBackground(cryoGradient()).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            Icon(painterResource(R.drawable.ic_cryo_layers), null, Modifier.size(17.dp), tint = CryoGlassColors.Deep)
            Text(stringResource(R.string.cryo_stream_place), Modifier.weight(1f, fill = false), color = CryoGlassColors.Deep, fontWeight = FontWeight.Black, maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, 13.sp, 0.5.sp), style = MaterialTheme.typography.labelLarge.copy(shadow = null, letterSpacing = 0.sp))
        }
    }
}

/** O vídeo pequeno: o jogo no lugar dele e cada overlay ligado onde ele fica nesse formato. */
@Composable
private fun VideoSketch(modifier: Modifier, tall: Boolean, c: LiveConfig) {
    val shape = RoundedCornerShape(12.dp); val video = if (tall) 9f / 16f else 16f / 9f
    BoxWithConstraints(modifier.clip(shape).background(Color.Black).border(1.dp, Color.White.copy(alpha = 0.35f), shape)) {
        val wide = maxWidth; val high = maxHeight; val k = if (tall) high / GAME_WIDTH else wide / GAME_WIDTH
        fun at(x: Float, y: Float, w: Float, h: Float) = Modifier.offset(wide * x, high * y).size((wide * w).coerceAtLeast(1.dp), (high * h).coerceAtLeast(1.dp))
        val game = c.screen(tall).on(video, 16f / 9f)
        Box(at(game[0], game[1], game[2], game[3]).gameScene())
        StreamExtrasStore.images.forEachIndexed { i, image -> if (image.enabled && image.hasImage && image.screens.has(tall)) { val p = image.on(tall, i); CroppedImage(at(p.x, p.y, p.w, p.heightOn(video, 1f)), p) } }
        StreamOverlayStore.slots.forEachIndexed { i, slot ->
            if (!slot.enabled || slot.url.isBlank() || !slot.screens.has(tall)) return@forEachIndexed
            val p = slot.on(tall, i)
            Box(at(p.x, p.y, p.w, p.heightOn(video, 1f)).clip(RoundedCornerShape(5.dp)).background(CryoGlassColors.Ice.copy(alpha = 0.34f)).border(1.dp, CryoGlassColors.Ice, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_link), null, Modifier.size(14.dp), tint = Color.White)
            }
        }
        val base = LocalDensity.current
        StreamExtrasStore.texts.forEachIndexed { i, text ->
            if (!text.enabled || text.text.isBlank() || !text.screens.has(tall)) return@forEachIndexed
            val p = text.on(tall, i)
            Box(Modifier.offset(wide * p.x, high * p.y)) { androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(base.density * k, 1f)) { StreamTextView(item = p) } }
        }
    }
}

// ======================================================================== botão flutuante

@Composable
internal fun BubbleArea(ui: LiveUi, wide: Boolean) {
    val context = LocalContext.current; val c = ui.config
    LivePanes(wide, 0.52f, main = {
        Column((if (wide) Modifier.fillMaxSize() else Modifier.fillMaxWidth()).cryoDock(26.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BubbleLook(Modifier.fillMaxWidth().then(if (wide) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f)), c)
            Switcher(stringResource(R.string.cryo_live_bubble), c.floatingBubble) { v -> ui.update { it.copy(floatingBubble = v) } }
        }
    }) {
        var granted by remember { mutableStateOf(LiveConfigStore.canDrawOverlays(context)) }
        LaunchedEffect(Unit) { while (true) { granted = LiveConfigStore.canDrawOverlays(context); delay(1500L) } }
        if (c.floatingBubble && !granted) Text(
            stringResource(R.string.cryo_live_bubble_permission),
            Modifier.fillMaxWidth().clip(CircleShape).cryoBackground(cryoGradient()).clickable(role = Role.Button) { runCatching { context.startActivity(LiveConfigStore.overlayPermissionIntent(context)) } }.padding(horizontal = 14.dp, vertical = 12.dp),
            color = CryoGlassColors.Deep, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge.copy(shadow = null), textAlign = TextAlign.Center
        )
        //cor do menu flutuante e do chat na tela
        Label(stringResource(R.string.cryo_live_menu_color))
        MenuColors(c.menuTheme) { i -> ui.update { it.copy(menuTheme = i) } }
        Note(stringResource(R.string.cryo_live_bubble_note), R.drawable.ic_info_outlined)
    }
}

/** O botão LIVE e o menu dele por cima de um jogo, na cor escolhida. */
@Composable
private fun BubbleLook(modifier: Modifier, c: LiveConfig) {
    val theme = LiveConfig.menuTheme(c.menuTheme); val back = Color(theme.background); val accent = Color(theme.accent); val shape = RoundedCornerShape(20.dp)
    Box(modifier.clip(shape).gameScene().border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.45f), shape).padding(12.dp)) {
        Row(Modifier.align(Alignment.CenterEnd).alpha(if (c.floatingBubble) 1f else 0.3f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Column(
                Modifier.width(176.dp).clip(RoundedCornerShape(18.dp)).background(back.copy(alpha = 0.92f)).border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp)).padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val small = MaterialTheme.typography.labelSmall
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("● LIVE 12:34", Modifier.weight(1f), color = TikTokPink, fontWeight = FontWeight.Black, style = small, maxLines = 1)
                    Icon(painterResource(R.drawable.ic_live_viewer), null, Modifier.size(12.dp), tint = accent); Text("120", color = Color.White, fontWeight = FontWeight.Bold, style = small)
                }
                listOf("mari.pvp" to R.string.cryo_live_chat_sample, "joaozinho" to R.string.cryo_live_chat_sample2).forEach { (user, text) ->
                    Text(buildAnnotatedString { withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) { append("$user  ") }; withStyle(SpanStyle(color = Color.White)) { append(stringResource(text)) } }, style = small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(painterResource(R.drawable.ic_cryo_mic), null, Modifier.size(14.dp), tint = accent)
                    Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))) { Box(Modifier.fillMaxWidth(0.72f).fillMaxHeight().clip(CircleShape).background(accent)) }
                }
            }
            Row(
                Modifier.clip(CircleShape).background(back.copy(alpha = 0.90f)).border(1.dp, accent.copy(alpha = 0.5f), CircleShape).padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(TikTokPink))
                Text("LIVE", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
