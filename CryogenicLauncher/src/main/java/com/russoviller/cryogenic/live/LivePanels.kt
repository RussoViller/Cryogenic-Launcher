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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import kotlinx.coroutines.delay

// ======================================================================== Painel da Live (jogo)

/**
 * "Painel da Live" do menu do jogo: TikTok (live) e Modo Streamer (sobreposições).
 */
@Composable
fun LivePanel(
    modifier: Modifier,
    onAdjustPositions: () -> Unit,
    onCloseMenu: () -> Unit,
    color: Color,
    contentColor: Color
) {
    var page by remember { mutableIntStateOf(0) }
    when (page) {
        1 -> Column(modifier) {
            com.russoviller.cryogenic.ui.components.PanelBack(stringResource(R.string.cryo_live_tiktok)) { page = 0 }
            TikTokLivePanel(Modifier.fillMaxWidth().weight(1f), color, contentColor, onCloseMenu)
        }
        2 -> Column(modifier) {
            com.russoviller.cryogenic.ui.components.PanelBack(stringResource(R.string.cryo_stream_mode), wide = true) { page = 0 }
            com.russoviller.cryogenic.streamer.StreamerPanel(
                modifier = Modifier.fillMaxWidth().weight(1f),
                onAdjustPositions = onAdjustPositions,
                onCloseMenu = onCloseMenu,
                color = color,
                contentColor = contentColor
            )
        }
        else -> Column(
            modifier = modifier
                .verticalScroll(rememberScrollState())
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiveHomeCard(
                icon = "📡",
                title = stringResource(R.string.cryo_live_tiktok_testing),
                summary = stringResource(R.string.cryo_live_tiktok_summary),
                accent = TikTokPink,
                badge = if (LiveClient.active) stringResource(R.string.cryo_live_status_live) else null,
                onClick = { page = 1 }
            )
            LiveHomeCard(
                icon = "🎛",
                title = stringResource(R.string.cryo_stream_mode),
                summary = stringResource(R.string.cryo_live_streamer_summary),
                accent = CryoGlassColors.Ice,
                badge = null,
                onClick = { page = 2 }
            )
        }
    }
}

@Composable
private fun LiveHomeCard(icon: String, title: String, summary: String, accent: Color, badge: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.18f), Color.White.copy(alpha = 0.03f))))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiveIconBox(icon, accent)
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)
            Text(summary, color = CryoGlassColors.Frost.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
        }
        if (badge != null) {
            Text(
                text = "● $badge",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(TikTokPink)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Text("›", color = accent, fontWeight = FontWeight.Black, fontSize = 22.sp)
    }
}

@Composable
private fun LiveIconBox(icon: String, accent: Color, size: Int = 36) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.9f), accent.copy(alpha = 0.35f))))
            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(icon, fontSize = (size * 0.45f).sp)
    }
}

/** Tempo de live formatado, atualizado a cada segundo. */
@Composable
fun rememberLiveElapsed(startedAt: Long): String {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAt) {
        while (startedAt > 0L) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }
    return if (startedAt > 0L) LiveFloatingWindow.formatElapsed(startedAt).also { now.hashCode() } else ""
}

/**
 * Chat da live por cima do jogo (sem tocar: os controles por baixo continuam funcionando).
 * Também aparece na transmissão, porque a captura é da tela inteira.
 */
@Composable
fun LiveChatOverlay(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        LiveConfigStore.reload(context)
        LiveClient.connect(context)
    }
    val config = LiveConfigStore.config
    if (!LiveClient.active || !config.chatInGame) return
    // recarrega quando o painel muda as opções em outro processo
    LaunchedEffect(LiveClient.status) { LiveConfigStore.reload(context) }
    val elapsed = rememberLiveElapsed(LiveClient.startedAt)
    BoxWithConstraints(modifier = modifier) {
        val align = when (config.chatCorner) {
            LiveChatCorner.TOP_LEFT -> Alignment.TopStart
            LiveChatCorner.TOP_RIGHT -> Alignment.TopEnd
            LiveChatCorner.BOTTOM_LEFT -> Alignment.BottomStart
            LiveChatCorner.BOTTOM_RIGHT -> Alignment.BottomEnd
        }
        val scale = config.chatSize / 100f
        val bg = config.chatOpacity / 100f
        val menuTheme = LiveConfig.menuTheme(config.menuTheme)
        val panelColor = if (config.menuTheme == 0) Color.Black else Color(menuTheme.background)
        val nameColor = if (config.menuTheme == 0) TikTokCyan else Color(menuTheme.accent)
        val iconSize = (13 * scale).sp
        val inline = mapOf(
            "tiktok" to androidx.compose.foundation.text.InlineTextContent(
                androidx.compose.ui.text.Placeholder(iconSize, iconSize, androidx.compose.ui.text.PlaceholderVerticalAlign.TextCenter)
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(R.drawable.ic_live_tiktok),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().alpha(0.5f + 0.5f * bg)
                )
            }
        )
        Column(
            modifier = Modifier
                .align(align)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .width(maxWidth * (config.chatWidth / 100f))
                .clip(RoundedCornerShape(14.dp))
                .background(panelColor.copy(alpha = (if (config.menuTheme == 0) 0.55f else 0.7f) * bg))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = (if (LiveClient.status == LiveStatus.LIVE) "● LIVE $elapsed" else "● …") +
                        (if (LiveClient.viewers.isNotEmpty()) "  👁 ${LiveClient.viewers}" else ""),
                    color = TikTokPink.copy(alpha = 0.5f + 0.5f * bg),
                    fontWeight = FontWeight.Black,
                    fontSize = (11 * scale).sp
                )
                if (!LiveClient.micOn) {
                    Text("  🎙✕", color = Color.White.copy(alpha = bg), fontSize = (11 * scale).sp)
                }
                if (LiveClient.privacy) {
                    Text("  🔒", color = Color.White.copy(alpha = bg), fontSize = (11 * scale).sp)
                }
            }
            // o TikTok encerrou a live (a transmissão daqui continua, mas ninguém está vendo)
            if (LiveClient.chatState == TikTokLiveChat.STATE_ENDED || LiveClient.chatState == TikTokLiveChat.STATE_SUSPENDED) {
                Text(
                    text = "⚠ " + stringResource(R.string.cryo_live_ended_short),
                    color = Color(0xFFFF6B6B),
                    fontWeight = FontWeight.Black,
                    fontSize = (12 * scale).sp
                )
            }
            val messages = LiveClient.chat.takeLast(8)
            if (messages.isEmpty()) {
                Text(
                    text = stringResource(R.string.cryo_live_chat_empty),
                    color = Color.White.copy(alpha = 0.6f * bg + 0.2f),
                    fontSize = (12 * scale).sp
                )
            }
            for (m in messages) {
                Text(
                    text = buildAnnotatedString {
                        if (m.user.isNotEmpty()) {
                            //ícone do TikTok: o comentário veio do TikTok
                            appendInlineContent("tiktok", "♪")
                            append(" ")
                            withStyle(SpanStyle(color = nameColor.copy(alpha = 0.4f + 0.6f * bg), fontWeight = FontWeight.Bold)) { append(m.user) }
                            append("  ")
                        }
                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.4f + 0.6f * bg))) { append(m.text) }
                    },
                    inlineContent = inline,
                    fontSize = (12 * scale).sp,
                    lineHeight = (15 * scale).sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

