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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
import com.russoviller.cryogenic.streamer.StreamFormatEditor
import com.russoviller.cryogenic.streamer.StreamFormatEditorHost
import com.russoviller.cryogenic.streamer.StreamImage
import com.russoviller.cryogenic.ui.components.CryoDialog
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.DefaultSwitch
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoDock
import com.russoviller.cryogenic.ui.components.cryoGlass
import com.russoviller.cryogenic.ui.components.cryoGradient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/*
 * A tela da live do TikTok, no launcher e no Painel da Live do jogo.
 *
 * O palco é o vídeo como quem assiste vê, no formato escolhido, com o estado e o chat por cima dele. Embaixo fica a mesa: microfone, tela
 * bloqueada, o botão de ir ao vivo, formato e overlays. As configurações ficam no painel do lado, uma bolinha para cada assunto.
 */

internal val TikTokPink = Color(0xFFFE2C55)
internal val TikTokCyan = Color(0xFF25F4EE)
private val Good = Color(0xFF58E6A0)
private val Amber = Color(0xFFFFC94D)

/** Os assuntos da configuração. */
private enum class LiveTab(@param:DrawableRes val icon: Int, val title: Int) {
    STREAM(R.drawable.ic_cryo_on_air, R.string.cryo_live_section_stream),
    QUALITY(R.drawable.ic_video_settings, R.string.cryo_live_section_quality),
    AUDIO(R.drawable.ic_cryo_equalizer, R.string.cryo_live_section_audio),
    PRIVACY(R.drawable.ic_visibility_off_outlined, R.string.cryo_live_section_privacy),
    CHAT(R.drawable.ic_live_comment, R.string.cryo_live_section_chat),
    BUBBLE(R.drawable.ic_cryo_pip, R.string.cryo_live_section_bubble)
}

private class LiveUi(
    val config: LiveConfig,
    val active: Boolean,
    val update: ((LiveConfig) -> LiveConfig) -> Unit,
    val start: () -> Unit,
    val stop: () -> Unit,
    /** abre a galeria para trocar uma das telas de bloqueio */
    val pickImage: (LiveLock) -> Unit,
    /** a última imagem escolhida não abriu */
    val pickFailed: Boolean,
    /** a tela que está recebendo o arquivo escolhido (um vídeo grande demora um pouco para copiar) */
    val saving: LiveLock?,
    val removeImage: (LiveLock) -> Unit
) {
    val locked: Boolean get() = if (active) LiveClient.privacy else config.privacyEnabled
    /** a tela que aparece ao bloquear agora */
    val lock: LiveLock get() = if (active) LiveClient.lock else config.lock
    val mic: Boolean get() = if (active) LiveClient.micOn else config.micEnabled
    val canMic: Boolean get() = !active || LiveClient.hasMic
    val tall: Boolean get() = if (active) LiveClient.tall else config.orientation == LiveOrientation.PORTRAIT

    fun setMic(on: Boolean) { if (active) LiveClient.setMic(on) else update { it.copy(micEnabled = on) } }
    fun setLock(on: Boolean, screen: LiveLock? = null) {
        if (active) LiveClient.changePrivacy(on, screen) else update { it.copy(privacyEnabled = on, lock = screen ?: it.lock) }
    }
}

@Composable
private fun rememberLiveUi(): LiveUi {
    val context = LocalContext.current
    LaunchedEffect(Unit) { LiveClient.connect(context) }
    //a live também grava as opções dela: quando ela começa ou acaba, os botões mostram o que ficou valendo
    LaunchedEffect(LiveClient.active) { LiveConfigStore.reload(context) }
    val start = rememberLiveStarter()
    val scope = rememberCoroutineScope()
    var target by rememberSaveable { mutableStateOf(LiveLock.START) }
    var pickFailed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf<LiveLock?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val screen = target
            saving = screen
            scope.launch {
                try {
                    val path = withContext(Dispatchers.IO) { LiveConfigStore.importLockImage(context, uri) }
                    if (path == null) pickFailed = true else LiveConfigStore.setLockImage(context, screen, path)
                } finally { saving = null }
            }
        }
    }
    return LiveUi(
        config = LiveConfigStore.config,
        active = LiveClient.active,
        update = { change -> LiveConfigStore.update(context, change) },
        start = start,
        stop = { LiveClient.stop(context) },
        pickImage = { screen ->
            if (saving == null) {
                target = screen; pickFailed = false
                runCatching { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
            }
        },
        pickFailed = pickFailed,
        saving = saving,
        removeImage = { screen -> LiveConfigStore.setLockImage(context, screen, "") }
    )
}

@Composable
private fun tabTag(tab: LiveTab, ui: LiveUi): String {
    val c = ui.config
    return when (tab) {
        LiveTab.STREAM -> if (c.isReady) c.serverUrl.substringAfter("://").substringBefore('/').ifEmpty { c.serverUrl } else stringResource(R.string.cryo_live_not_set)
        LiveTab.QUALITY -> "${c.resolution}p · ${c.fps} FPS"
        LiveTab.AUDIO -> stringResource(if (ui.mic) R.string.cryo_live_mic_on else R.string.cryo_live_mic_off).plain()
        LiveTab.PRIVACY -> stringResource(if (ui.locked) ui.lock.title else R.string.cryo_live_off)
        LiveTab.CHAT -> if (c.tiktokUser.isBlank()) stringResource(R.string.cryo_live_not_set) else "@${c.tiktokUser}"
        LiveTab.BUBBLE -> stringResource(if (c.floatingBubble) R.string.cryo_live_on else R.string.cryo_live_off)
    }
}

/** A luzinha de cada assunto: pronto, falta preencher, ou ligado de um jeito que quem assiste percebe. */
private fun tabLight(tab: LiveTab, ui: LiveUi): Color? = when (tab) {
    LiveTab.STREAM -> if (ui.config.isReady) Good else Amber
    LiveTab.AUDIO -> if (ui.mic) Good else TikTokPink
    LiveTab.PRIVACY -> if (ui.locked) TikTokPink else null
    LiveTab.CHAT -> if (ui.config.tiktokUser.isBlank()) Amber else Good
    LiveTab.BUBBLE -> if (ui.config.floatingBubble) Good else null
    LiveTab.QUALITY -> null
}

/** O texto sem o desenhinho da frente (ele já tem um ícone do lado). */
private fun String.plain(): String = dropWhile { !it.isLetterOrDigit() }

// ======================================================================== as duas telas

/** Tela "Live TikTok" do launcher. */
@Composable
fun TikTokLiveLauncherContent(modifier: Modifier, @Suppress("UNUSED_PARAMETER") color: Color, @Suppress("UNUSED_PARAMETER") contentColor: Color) {
    val ui = rememberLiveUi()
    var tab by rememberSaveable { mutableStateOf(LiveTab.STREAM) }
    if (StreamFormatEditor.open) FullScreenDialog({ StreamFormatEditor.close() }) { StreamFormatEditorHost(Modifier.fillMaxSize()) }
    BoxWithConstraints(modifier) {
        if (maxWidth < 600.dp) LiveColumn(Modifier.fillMaxSize(), ui, tab, { tab = it }) { StreamFormatEditor.choose() }
        else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LiveStage(Modifier.fillMaxWidth().weight(1f), ui) { tab = LiveTab.STREAM }
                LiveDesk(ui) { StreamFormatEditor.choose() }
            }
            Row(Modifier.width((this@BoxWithConstraints.maxWidth * 0.50f).coerceAtMost(480.dp)).fillMaxHeight().cryoDock(28.dp)) {
                //cada assunto com o nome dele, ocupando a altura toda: dá para acertar sem olhar
                BoxWithConstraints(Modifier.width(126.dp).fillMaxHeight().background(Color.Black.copy(alpha = 0.26f))) {
                    val count = LiveTab.entries.size; val tall = ((maxHeight - 16.dp - 5.dp * (count - 1)) / count).coerceIn(42.dp, 60.dp)
                    Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 7.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        LiveTab.entries.forEach { t -> LiveTabButton(Modifier.fillMaxWidth().height(tall), t, ui, t == tab) { tab = t } }
                    }
                }
                LiveTopic(Modifier.weight(1f).fillMaxHeight(), tab, ui, scroll = true)
            }
        }
    }
}

/** A mesma live dentro do Painel da Live do jogo, numa coluna só. */
@Composable
fun TikTokLivePanel(modifier: Modifier, @Suppress("UNUSED_PARAMETER") color: Color, @Suppress("UNUSED_PARAMETER") contentColor: Color, onCloseMenu: () -> Unit = {}) {
    val ui = rememberLiveUi()
    var tab by rememberSaveable { mutableStateOf(LiveTab.STREAM) }
    LiveColumn(modifier, ui, tab, { tab = it }) { StreamFormatEditor.choose(); onCloseMenu() }
}

@Composable
private fun LiveColumn(modifier: Modifier, ui: LiveUi, tab: LiveTab, onTab: (LiveTab) -> Unit, onEditor: () -> Unit) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LiveStage(Modifier.fillMaxWidth().height(214.dp), ui) { onTab(LiveTab.STREAM) }
        LiveDesk(ui, onEditor)
        Column(Modifier.fillMaxWidth().cryoDock(26.dp)) {
            Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.26f)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LiveTab.entries.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { t -> LiveTabButton(Modifier.weight(1f).height(44.dp), t, ui, t == tab) { onTab(t) } } }
                }
            }
            LiveTopic(Modifier.fillMaxWidth(), tab, ui, scroll = false)
        }
    }
}

// ======================================================================== o palco

/** O vídeo como quem assiste vê, com o estado da live e o chat por cima. [onSetup] = falta o servidor ou a chave. */
@Composable
private fun LiveStage(modifier: Modifier, ui: LiveUi, onSetup: () -> Unit) {
    val status = LiveClient.status
    val elapsed = rememberLiveElapsed(LiveClient.startedAt)
    val onAir = status == LiveStatus.LIVE
    val accent = when (status) {
        LiveStatus.LIVE -> TikTokPink
        LiveStatus.ERROR -> Color(0xFFFF8A65)
        LiveStatus.CONNECTING, LiveStatus.RECONNECTING -> TikTokCyan
        LiveStatus.IDLE -> CryoGlassColors.Ice
    }
    var full by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(CryoGlassColors.Navy, CryoGlassColors.Deep)))
            .drawBehind { drawRect(Brush.radialGradient(listOf(accent.copy(alpha = if (onAir) 0.34f else 0.20f), Color.Transparent), Offset(size.width / 2f, size.height * 1.05f), size.width * 0.62f)) }
            .border(1.5.dp, Brush.verticalGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.15f))), shape)
    ) {
        LiveMonitor(Modifier.fillMaxSize().padding(8.dp), ui, accent)
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            StagePill(
                when (status) {
                    LiveStatus.LIVE -> stringResource(R.string.cryo_live_status_live) + "  " + elapsed
                    LiveStatus.CONNECTING -> stringResource(R.string.cryo_live_status_connecting)
                    LiveStatus.RECONNECTING -> stringResource(R.string.cryo_live_status_reconnecting)
                    LiveStatus.ERROR -> stringResource(R.string.cryo_live_status_error)
                    LiveStatus.IDLE -> stringResource(R.string.cryo_live_status_idle)
                }, accent, filled = onAir, dot = true
            )
            if (onAir && LiveClient.viewers.isNotEmpty()) StagePill(LiveClient.viewers, TikTokPink, icon = R.drawable.ic_live_viewer)
            if (onAir && LiveClient.bitrateKbps > 0) StagePill("${LiveClient.bitrateKbps} kbps", CryoGlassColors.Ice)
            else if (!ui.active) StagePill("${ui.config.resolution}p · ${ui.config.fps}", CryoGlassColors.Ice)
            Spacer(Modifier.weight(1f))
            val label = stringResource(R.string.cryo_live_fullscreen_open)
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape).clickable(onClickLabel = label, role = Role.Button) { full = true },
                contentAlignment = Alignment.Center
            ) { Icon(painterResource(R.drawable.ic_cryo_resize), label, Modifier.size(18.dp), tint = Color.White) }
        }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            //como no TikTok: o chat por cima do vídeo, embaixo à esquerda
            if (ui.active) LiveClient.chat.takeLast(3).forEach { StageComment(it) }
            val error = LiveClient.error.takeIf { status == LiveStatus.ERROR || status == LiveStatus.RECONNECTING || status == LiveStatus.IDLE }
            val missing = !ui.active && error == null && !ui.config.isReady
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.weight(1f, fill = false).clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.55f)).then(if (missing) Modifier.border(1.dp, Amber.copy(alpha = 0.8f), RoundedCornerShape(16.dp)).clickable(onClick = onSetup) else Modifier)
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val tint = if (error != null) Color(0xFFFFAB91) else if (missing) Amber else if (ui.active) TikTokCyan else Good
                    Box(Modifier.size(8.dp).clip(CircleShape).background(tint))
                    Text(
                        error ?: stringResource(if (ui.active && LiveClient.privacy) R.string.cryo_live_privacy_active else if (ui.active) R.string.cryo_live_streaming else if (missing) R.string.cryo_live_not_ready else R.string.cryo_live_ready),
                        Modifier.weight(1f, fill = false), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, maxLines = if (error != null) 4 else 2, overflow = TextOverflow.Ellipsis
                    )
                    if (missing) Icon(painterResource(R.drawable.ic_keyboard_arrow_right), null, Modifier.size(18.dp), tint = Amber)
                }
                if (!ui.active) Row(
                    Modifier.widthIn(max = 190.dp).clip(CircleShape).background(Amber.copy(alpha = 0.16f)).border(1.dp, Amber.copy(alpha = 0.6f), CircleShape).padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(painterResource(R.drawable.ic_warning_filled), null, Modifier.size(13.dp), tint = Amber)
                    Text(stringResource(R.string.cryo_live_testing_banner), Modifier.basicMarquee(), color = Amber, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
    if (full) LiveFullscreenPreview(ui.tall) { full = false }
}

/** A moldura do vídeo: ela mesma vira de deitada para em pé quando o formato muda. */
@Composable
private fun LiveMonitor(modifier: Modifier, ui: LiveUi, accent: Color) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val turn by animateFloatAsState(if (ui.tall) 1f else 0f, spring(dampingRatio = 0.72f, stiffness = 260f), label = "format")
        val wide = minOf(maxWidth, maxHeight * (16f / 9f)); val tallW = maxHeight * (9f / 16f)
        val w = wide + (tallW - wide) * turn; val h = wide * (9f / 16f) + (maxHeight - wide * (9f / 16f)) * turn
        val shape = RoundedCornerShape(20.dp)
        Box(Modifier.size(w, h).clip(shape).background(Color.Black.copy(alpha = 0.72f)).border(1.dp, accent.copy(alpha = 0.45f), shape), contentAlignment = Alignment.Center) { LivePicture(ui.tall, big = false, accent = accent) }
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
private fun LiveFullscreenPreview(tall: Boolean, onClose: () -> Unit) {
    FullScreenDialog(onClose) {
        val elapsed = rememberLiveElapsed(LiveClient.startedAt)
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            val ratio = 16f / 9f
            Box(if (maxWidth / maxHeight > ratio) Modifier.fillMaxHeight().aspectRatio(ratio) else Modifier.fillMaxWidth().aspectRatio(ratio), contentAlignment = Alignment.Center) { LivePicture(tall, big = true, accent = CryoGlassColors.Ice) }
            Row(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (LiveClient.status == LiveStatus.LIVE) {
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

/** Uma janela na tela inteira do celular, sem as barras do sistema. */
@Composable
private fun FullScreenDialog(onClose: () -> Unit, content: @Composable () -> Unit) {
    CryoDialog(onDismissRequest = onClose, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // esconde as barras do sistema: tela cheia de verdade
        val view = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.DisposableEffect(view) {
            val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            window?.let { w ->
                w.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                androidx.core.view.WindowCompat.getInsetsController(w, w.decorView).apply {
                    systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                }
            }
            onDispose { }
        }
        content()
    }
}

// ======================================================================== a mesa

/** Microfone, tela bloqueada, ir ao vivo, formato e overlays. */
@Composable
private fun LiveDesk(ui: LiveUi, onEditor: () -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) { val each = if (maxWidth < 420.dp) 58.dp else 68.dp; Row(
        Modifier.fillMaxWidth().cryoDock(38.dp).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        DeskButton(
            R.drawable.ic_cryo_mic, stringResource(if (ui.mic) R.string.cryo_live_on else R.string.cryo_live_off), stringResource(if (ui.mic) R.string.cryo_live_mic_on else R.string.cryo_live_mic_off).plain(),
            each, on = ui.mic, slashed = !ui.mic, accent = if (ui.mic) Good else TikTokPink, enabled = ui.canMic
        ) { ui.setMic(!ui.mic) }
        DeskButton(
            if (ui.locked) R.drawable.ic_visibility_off_outlined else R.drawable.ic_visibility_outlined, stringResource(if (ui.locked) ui.lock.title else R.string.cryo_live_section_privacy), stringResource(ui.lock.button(ui.locked)).plain(),
            each, on = ui.locked, accent = TikTokPink, onLong = { choosing = true }
        ) { ui.setLock(!ui.locked) }
        GoLive(ui)
        DeskButton(
            R.drawable.ic_cryo_phone, if (ui.tall) "9:16" else "16:9", stringResource(if (ui.tall) R.string.cryo_live_orientation_portrait else R.string.cryo_live_orientation_landscape),
            each, on = false, accent = CryoGlassColors.Ice, enabled = !ui.active, turned = !ui.tall
        ) { ui.update { it.copy(orientation = if (ui.tall) LiveOrientation.LANDSCAPE else LiveOrientation.PORTRAIT) } }
        DeskButton(R.drawable.ic_cryo_layers, "Overlay", stringResource(R.string.cryo_stream_editor_open), each, on = false, accent = CryoGlassColors.Ice, onClick = onEditor)
    } }
    if (choosing) LiveLockMenu(ui) { choosing = false }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DeskButton(
    @DrawableRes icon: Int, label: String, description: String, width: Dp, on: Boolean, accent: Color, enabled: Boolean = true, slashed: Boolean = false, turned: Boolean = false, onLong: (() -> Unit)? = null, onClick: () -> Unit
) {
    Column(
        Modifier.width(width).alpha(if (enabled) 1f else 0.4f).clip(RoundedCornerShape(10.dp)).semantics(mergeDescendants = true) { contentDescription = description }
            .combinedClickable(enabled = enabled, role = Role.Button, onLongClick = onLong, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val turn by animateFloatAsState(if (turned) 90f else 0f, spring(dampingRatio = 0.6f, stiffness = 300f), label = "turn")
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(accent.copy(alpha = if (on) 0.30f else 0.12f)).border(1.5.dp, accent.copy(alpha = if (on) 1f else 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(icon), null,
                Modifier.size(21.dp).rotate(turn).drawWithContent {
                    drawContent()
                    if (slashed) drawLine(accent, Offset(size.width * 0.06f, size.height * 0.06f), Offset(size.width * 0.94f, size.height * 0.94f), 2.4.dp.toPx(), StrokeCap.Round)
                }, tint = Color.White
            )
        }
        Text(
            label, Modifier.fillMaxWidth().padding(horizontal = 3.dp).height(13.dp), color = CryoGlassColors.Frost, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = TextAutoSize.StepBased(7.sp, 9.5.sp, 0.25.sp),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp)
        )
    }
}

/** O botão de gravar: anel com o miolo cheio; ao vivo o miolo vira o quadrado de parar e o anel pulsa. */
@Composable
private fun RowScope.GoLive(ui: LiveUi) {
    val enabled = ui.active || ui.config.isReady
    val square by animateFloatAsState(if (ui.active) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 320f), label = "stop")
    val pulse = if (ui.active) rememberInfiniteTransition(label = "air").animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "air") else null
    Row(
        Modifier.weight(1f).height(58.dp).alpha(if (enabled) 1f else 0.5f).clip(CircleShape)
            .background(Brush.horizontalGradient(if (ui.active) listOf(Color(0xFF4A0D1D), Color(0xFF7A1230)) else listOf(TikTokPink, Color(0xFFFF5C7C))))
            .drawBehind { pulse?.let { drawRoundRect(TikTokPink.copy(alpha = 0.35f + 0.6f * it.value), cornerRadius = CornerRadius(size.height / 2f), style = Stroke(3.dp.toPx())) } }
            .clickable(enabled = enabled, role = Role.Button, onClick = if (ui.active) ui.stop else ui.start).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
    ) {
        Box(
            Modifier.size(32.dp).drawBehind {
                drawCircle(Color.White, size.minDimension / 2f - 1.5.dp.toPx(), style = Stroke(3.dp.toPx()))
                val s = size.minDimension * (0.56f - 0.18f * square); drawRoundRect(Color.White, Offset((size.width - s) / 2f, (size.height - s) / 2f), Size(s, s), CornerRadius(s / 2f * (1f - 0.62f * square)))
            }
        )
        Text(
            stringResource(if (ui.active) R.string.cryo_live_stop else R.string.cryo_live_start), Modifier.weight(1f, fill = false), color = Color.White, fontWeight = FontWeight.Black,
            style = MaterialTheme.typography.titleMedium.copy(shadow = null, lineHeight = 18.sp), maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

// ======================================================================== as configurações

/** Um assunto: o desenho, a luzinha dele e o nome inteiro; o botão todo responde ao toque. */
@Composable
private fun LiveTabButton(modifier: Modifier, tab: LiveTab, ui: LiveUi, selected: Boolean, onClick: () -> Unit) {
    val title = stringResource(tab.title); val shape = RoundedCornerShape(16.dp); val ink = if (selected) CryoGlassColors.Deep else Color.White
    Row(
        modifier.semantics(mergeDescendants = true) { this.selected = selected; contentDescription = title }.clip(shape).background(Color.White.copy(alpha = 0.06f)).then(if (selected) Modifier.cryoBackground(cryoGradient()) else Modifier)
            .border(1.dp, Color.White.copy(alpha = if (selected) 0.7f else 0.14f), shape).clickable(role = Role.Tab, onClick = onClick).padding(start = 7.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(tab.icon), null, Modifier.size(19.dp), tint = if (selected) CryoGlassColors.Deep else CryoGlassColors.Frost)
            tabLight(tab, ui)?.let { c -> Box(Modifier.align(Alignment.TopEnd).size(10.dp).clip(CircleShape).background(CryoGlassColors.Deep).padding(1.5.dp).clip(CircleShape).background(c)) }
        }
        Text(
            title, Modifier.weight(1f), color = ink, fontWeight = FontWeight.Black, maxLines = if (' ' in title) 2 else 1, overflow = TextOverflow.Ellipsis, autoSize = TextAutoSize.StepBased(8.5.sp, 12.sp, 0.5.sp),
            style = MaterialTheme.typography.labelMedium.copy(shadow = if (selected) null else MaterialTheme.typography.labelMedium.shadow, lineHeight = 1.15.em, letterSpacing = 0.sp)
        )
    }
}

@Composable
private fun LiveTopic(modifier: Modifier, tab: LiveTab, ui: LiveUi, scroll: Boolean) {
    AnimatedContent(tab, modifier, transitionSpec = { (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 8 }) togetherWith fadeOut(tween(90)) }, label = "topic") { t ->
        Column((if (scroll) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier.fillMaxWidth()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            //o nome já está aceso do lado: aqui em cima fica só como ele está agora
            Text(tabTag(t, ui), color = CryoGlassColors.Ice, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            when (t) {
                LiveTab.STREAM -> StreamTopic(ui)
                LiveTab.QUALITY -> QualityTopic(ui)
                LiveTab.AUDIO -> AudioTopic(ui)
                LiveTab.PRIVACY -> PrivacyTopic(ui)
                LiveTab.CHAT -> ChatTopic(ui)
                LiveTab.BUBBLE -> BubbleTopic(ui)
            }
        }
    }
}

@Composable
private fun StreamTopic(ui: LiveUi) {
    val c = ui.config
    LiveField(c.serverUrl, stringResource(R.string.cryo_live_server_hint), R.drawable.ic_link, keyboard = KeyboardType.Uri, enabled = !ui.active) { v -> ui.update { it.copy(serverUrl = v.trim()) } }
    LiveField(c.streamKey, stringResource(R.string.cryo_live_key_hint), R.drawable.ic_star_outlined, secret = true, enabled = !ui.active) { v -> ui.update { it.copy(streamKey = v.trim()) } }
    Note(stringResource(R.string.cryo_live_key_help), R.drawable.ic_help_outlined)
    Note(stringResource(R.string.cryo_live_screen_note), R.drawable.ic_info_outlined)
}

@Composable
private fun QualityTopic(ui: LiveUi) {
    val c = ui.config; val free = !ui.active
    Label(stringResource(R.string.cryo_live_resolution))
    Tiles(LiveConfig.RESOLUTIONS.map { "$it" }, LiveConfig.RESOLUTIONS.indexOf(c.resolution), free, small = "p") { i -> ui.update { it.copy(resolution = LiveConfig.RESOLUTIONS[i]) } }
    Label(stringResource(R.string.cryo_live_fps))
    Tiles(LiveConfig.FRAME_RATES.map { "$it" }, LiveConfig.FRAME_RATES.indexOf(c.fps), free, small = " FPS") { i -> ui.update { it.copy(fps = LiveConfig.FRAME_RATES[i]) } }
    Label(stringResource(R.string.cryo_live_bitrate))
    val values = listOf(0, 2000, 3000, 4500, 6000)
    val auto = stringResource(R.string.cryo_live_bitrate_auto, c.copy(bitrateKbps = 0).effectiveBitrateKbps())
    Pills(values.map { if (it == 0) auto else "$it kbps" }, values.indexOf(c.bitrateKbps).coerceAtLeast(0), free) { i -> ui.update { it.copy(bitrateKbps = values[i]) } }
    if (ui.active) Note(stringResource(R.string.cryo_live_quality_locked), R.drawable.ic_info_outlined)
}

@Composable
private fun AudioTopic(ui: LiveUi) {
    val c = ui.config
    Fader(
        R.drawable.ic_cryo_mic, stringResource(R.string.cryo_live_mic_volume), if (ui.active) LiveClient.micVolume else c.micVolume, 0..100, muted = !ui.mic, iconLabel = stringResource(R.string.cryo_live_mic), onIcon = { if (ui.canMic) ui.setMic(!ui.mic) },
        onLive = if (ui.active) LiveClient::changeMicVolume else null
    ) { v -> if (!ui.active) ui.update { it.copy(micVolume = v) } }
    Fader(
        R.drawable.ic_cryo_volume, stringResource(R.string.cryo_live_internal_volume), if (ui.active) LiveClient.internalVolume else c.internalVolume, 0..100,
        onLive = if (ui.active) LiveClient::changeInternalVolume else null
    ) { v -> if (!ui.active) ui.update { it.copy(internalVolume = v) } }
    //Microfone da live: o do sistema, celular, fone Bluetooth ou com fio
    Label(stringResource(R.string.cryo_live_mic_device))
    Pills(
        listOf(R.string.cryo_live_mic_auto, R.string.cryo_live_mic_phone, R.string.cryo_live_mic_bt, R.string.cryo_live_mic_wired).map { stringResource(it) }, c.micDevice.ordinal, !ui.active
    ) { i -> ui.update { it.copy(micDevice = LiveMicDevice.entries[i]) } }
    if (ui.active) {
        if (LiveClient.micNote.isNotEmpty()) Note(LiveClient.micNote, R.drawable.ic_cryo_mic, CryoGlassColors.Ice)
        if (LiveClient.voiceShared) Note(stringResource(R.string.cryo_live_voice_shared).plain(), R.drawable.ic_cryo_mic, TikTokCyan)
    }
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

@Composable
private fun PrivacyTopic(ui: LiveUi) {
    Switcher(stringResource(R.string.cryo_live_privacy), ui.locked) { ui.setLock(it) }
    LiveLock.entries.forEach { screen -> LiveLockCard(ui, screen) { ui.setLock(ui.locked, screen) } }
    if (ui.pickFailed) Note(stringResource(R.string.cryo_stream_image_failed), R.drawable.ic_warning_filled, Color(0xFFFFAB91))
    Note(stringResource(R.string.cryo_live_lock_note), R.drawable.ic_image_outlined)
    Note(stringResource(R.string.cryo_live_lock_auto_note), R.drawable.ic_info_outlined)
}

@Composable
private fun ChatTopic(ui: LiveUi) {
    val c = ui.config
    LiveField(c.tiktokUser, stringResource(R.string.cryo_live_user_hint), R.drawable.ic_person_outlined) { v -> ui.update { it.copy(tiktokUser = LiveConfig.normalizeUser(v)) } }
    val state = LiveClient.chatState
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
    if (LiveClient.chatDetail.isNotEmpty() && ui.active) Text(LiveClient.chatDetail, color = CryoGlassColors.Ice.copy(alpha = 0.8f), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
    Switcher(stringResource(R.string.cryo_live_chat_in_game), c.chatInGame) { v -> ui.update { it.copy(chatInGame = v) } }
    Label(stringResource(R.string.cryo_live_chat_position))
    CornerPicker(c.chatCorner, c.chatWidth / 100f) { v -> ui.update { it.copy(chatCorner = v) } }
    Fader(R.drawable.ic_text_format, stringResource(R.string.cryo_live_chat_size), c.chatSize, 70..160) { v -> ui.update { it.copy(chatSize = v) } }
    Fader(R.drawable.ic_cryo_resize, stringResource(R.string.cryo_live_chat_width), c.chatWidth, 20..60) { v -> ui.update { it.copy(chatWidth = v) } }
    Fader(R.drawable.ic_cryo_opacity, stringResource(R.string.cryo_live_chat_opacity), c.chatOpacity, 10..100) { v -> ui.update { it.copy(chatOpacity = v) } }
    // chave opcional do servidor de assinatura do chat (mais conexões por dia)
    LiveField(c.chatApiKey, stringResource(R.string.cryo_live_chat_key_hint), R.drawable.ic_star_outlined, secret = true, optional = true) { v -> ui.update { it.copy(chatApiKey = v.trim()) } }
    Note(stringResource(R.string.cryo_live_chat_key_note), R.drawable.ic_info_outlined)
}

@Composable
private fun BubbleTopic(ui: LiveUi) {
    val context = LocalContext.current; val c = ui.config
    Switcher(stringResource(R.string.cryo_live_bubble), c.floatingBubble) { v -> ui.update { it.copy(floatingBubble = v) } }
    var granted by remember { mutableStateOf(LiveConfigStore.canDrawOverlays(context)) }
    LaunchedEffect(Unit) { while (true) { granted = LiveConfigStore.canDrawOverlays(context); delay(1500L) } }
    if (c.floatingBubble && !granted) Text(
        stringResource(R.string.cryo_live_bubble_permission),
        Modifier.fillMaxWidth().clip(CircleShape).cryoBackground(cryoGradient()).clickable { runCatching { context.startActivity(LiveConfigStore.overlayPermissionIntent(context)) } }.padding(horizontal = 14.dp, vertical = 12.dp),
        color = CryoGlassColors.Deep, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge.copy(shadow = null), textAlign = TextAlign.Center
    )
    //cor do menu flutuante e do chat na tela
    Label(stringResource(R.string.cryo_live_menu_color))
    MenuColors(c.menuTheme) { i -> ui.update { it.copy(menuTheme = i) } }
    Note(stringResource(R.string.cryo_live_bubble_note), R.drawable.ic_info_outlined)
}

/** Segurar o botão de bloquear: a tela escolhida já entra na hora. */
@Composable
private fun LiveLockMenu(ui: LiveUi, onClose: () -> Unit) {
    CryoDialog(onDismissRequest = onClose) {
        Column(
            Modifier.width(460.dp).cryoGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp, opaque = true).verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.cryo_live_lock_choose), color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
            LiveLockScreens(ui) { ui.setLock(true, it); onClose() }
        }
    }
}

/** Uma das telas de bloqueio, na largura toda: tocar nela escolhe; embaixo, trocar e tirar a imagem, longe um do outro. */
@Composable
private fun LiveLockCard(ui: LiveUi, screen: LiveLock, onPick: () -> Unit) {
    val used = ui.lock == screen; val path = ui.config.lockImage(screen); val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = if (used) 0.10f else 0.04f))
            .border(if (used) 2.dp else 1.dp, if (used) cryoGradient() else SolidColor(CryoGlassColors.Ice.copy(alpha = 0.3f)), shape).clickable(role = Role.RadioButton, onClick = onPick).semantics { selected = used }.padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Box(Modifier.width(112.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                if (ui.saving == screen) CircularProgressIndicator(Modifier.size(30.dp), color = CryoGlassColors.Ice, strokeWidth = 3.dp)
                else if (path.isEmpty()) Text(stringResource(R.string.cryo_live_lock_black), color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
                else LiveLockPicture(path, 30.dp)
            }
            Text(stringResource(screen.title), Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Box(
                Modifier.size(28.dp).clip(CircleShape).then(if (used) Modifier.cryoBackground(cryoGradient()) else Modifier.border(2.dp, CryoGlassColors.Ice.copy(alpha = 0.55f), CircleShape)), contentAlignment = Alignment.Center
            ) { if (used) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp), tint = CryoGlassColors.Deep) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.weight(1f).height(42.dp).clip(CircleShape).background(CryoGlassColors.Ice.copy(alpha = 0.16f)).border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.6f), CircleShape).clickable(role = Role.Button) { ui.pickImage(screen) }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                Icon(painterResource(R.drawable.ic_image_outlined), null, Modifier.size(18.dp), tint = CryoGlassColors.Ice)
                Text(
                    stringResource(if (path.isEmpty()) R.string.cryo_live_privacy_pick else R.string.cryo_live_privacy_change), Modifier.weight(1f, fill = false), color = Color.White, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge, maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 14.sp, 0.5.sp)
                )
            }
            if (path.isNotEmpty()) Box(
                Modifier.size(42.dp).clip(CircleShape).background(Color(0xFFE0314F).copy(alpha = 0.28f)).border(1.dp, Color(0xFFFF6B81), CircleShape).clickable(role = Role.Button) { ui.removeImage(screen) },
                contentAlignment = Alignment.Center
            ) { Icon(painterResource(R.drawable.ic_delete_filled), stringResource(R.string.cryo_live_privacy_remove), Modifier.size(20.dp), tint = Color(0xFFFFC2CB)) }
        }
    }
}

/** A tela inicial e a tela pausada, lado a lado, só para escolher. */
@Composable
private fun LiveLockScreens(ui: LiveUi, onPick: (LiveLock) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (screen in LiveLock.entries) {
            val used = ui.lock == screen; val path = ui.config.lockImage(screen); val shape = RoundedCornerShape(20.dp)
            Column(
                Modifier.weight(1f).clip(shape).background(Color.White.copy(alpha = if (used) 0.10f else 0.04f))
                    .border(if (used) 2.dp else 1.dp, if (used) cryoGradient() else SolidColor(CryoGlassColors.Ice.copy(alpha = 0.3f)), shape).clickable { onPick(screen) }.padding(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                    if (ui.saving == screen) CircularProgressIndicator(Modifier.size(34.dp), color = CryoGlassColors.Ice, strokeWidth = 3.dp)
                    else if (path.isEmpty()) Text(stringResource(R.string.cryo_live_lock_black), color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
                    else LiveLockPicture(path, 42.dp)
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 24.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(screen.title), Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (used) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp), tint = CryoGlassColors.Ice)
                }
            }
        }
    }
}

/** A imagem inteira, como quem assiste vê; o GIF aparece se mexendo e o vídeo mostra um quadro dele. */
@Composable
private fun LiveLockPicture(path: String, play: Dp) {
    if (LiveConfig.isVideo(path)) {
        val frame by produceState<ImageBitmap?>(null, path) { value = withContext(Dispatchers.IO) { LiveConfigStore.lockFrame(path, 640)?.asImageBitmap() } }
        frame?.let { Image(it, null, Modifier.fillMaxSize()) }
        Box(Modifier.size(play).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)).border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_play_arrow_filled), null, Modifier.size(play * 0.62f), tint = Color.White)
        }
        return
    }
    if (!path.endsWith(".gif", ignoreCase = true)) { coil3.compose.AsyncImage(java.io.File(path), null, Modifier.fillMaxSize()); return }
    val ratio = remember(path) { StreamExtrasStore.sizeOf(java.io.File(path))?.let { (w, h) -> w / h.toFloat() } } ?: return
    CroppedImage((if (ratio >= 16f / 9f) Modifier.fillMaxWidth() else Modifier.fillMaxHeight()).aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 16f / 9f), StreamImage(file = path))
}

// ======================================================================== peças

@Composable
private fun Label(text: String) = Text(text, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)

@Composable
private fun Note(text: String, @DrawableRes icon: Int, tint: Color = CryoGlassColors.Frost) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.22f)).padding(11.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Icon(painterResource(icon), null, Modifier.size(17.dp), tint = tint)
        Text(text, Modifier.weight(1f), color = tint.copy(alpha = 0.88f), style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp))
    }
}

/** Opções de número grande, lado a lado. */
@Composable
private fun Tiles(options: List<String>, selected: Int, enabled: Boolean, small: String, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label ->
            val on = i == selected; val ink = if (on) CryoGlassColors.Deep else Color.White; val shape = RoundedCornerShape(20.dp)
            Row(
                Modifier.weight(1f).alpha(if (enabled || on) 1f else 0.4f).clip(shape).background(Color.White.copy(alpha = 0.06f)).then(if (on) Modifier.cryoBackground(cryoGradient()) else Modifier).border(1.dp, if (on) Color.White.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.14f), shape)
                    .semantics { this.selected = on }.clickable(enabled = enabled && !on, role = Role.RadioButton) { onSelect(i) }.padding(vertical = 13.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(label, Modifier.alignByBaseline(), color = ink, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineSmall.copy(shadow = null), maxLines = 1)
                Text(small, Modifier.alignByBaseline(), color = ink.copy(alpha = 0.75f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium.copy(shadow = null), maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pills(options: List<String>, selected: Int, enabled: Boolean = true, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Text(
                label,
                Modifier.alpha(if (enabled || on) 1f else 0.4f).clip(CircleShape).background(Color.White.copy(alpha = 0.06f)).then(if (on) Modifier.cryoBackground(cryoGradient()) else Modifier).border(1.dp, if (on) Color.White.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.14f), CircleShape)
                    .semantics { this.selected = on }.clickable(enabled = enabled && !on, role = Role.RadioButton) { onSelect(i) }.padding(horizontal = 14.dp, vertical = 9.dp),
                color = if (on) CryoGlassColors.Deep else Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium.copy(shadow = null), maxLines = 1
            )
        }
    }
}

@Composable
private fun Switcher(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(if (checked) CryoGlassColors.Ice.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f)).clickable { onChange(!checked) }.padding(start = 16.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)
        DefaultSwitch(checked = checked, onCheckedChange = onChange)
    }
}

/**
 * Volume (ou tamanho) numa barra cheia: o nome e o valor ficam dentro dela, e é só arrastar em qualquer lugar. [onIcon] = tocar no desenho
 * (mutar). Salva ao soltar; [onLive] aplica enquanto arrasta.
 */
@Composable
private fun Fader(@DrawableRes icon: Int, label: String, value: Int, range: IntRange, muted: Boolean = false, iconLabel: String? = null, onIcon: (() -> Unit)? = null, onLive: ((Int) -> Unit)? = null, onCommit: (Int) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    var width by remember { mutableIntStateOf(1) }
    val live by rememberUpdatedState(onLive); val commit by rememberUpdatedState(onCommit)
    fun put(to: Float) { val n = to.coerceIn(range.first.toFloat(), range.last.toFloat()); if (n.roundToInt() != v.roundToInt()) live?.invoke(n.roundToInt()); v = n }
    val span = (range.last - range.first).toFloat()
    val colors = listOf(CryoGlassColors.Ice, CryoGlassColors.Aurora); val knob = with(LocalDensity.current) { 50.dp.toPx() }
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(Color.Black.copy(alpha = 0.34f)).onSizeChanged { width = it.width.coerceAtLeast(1) }
            .drawBehind {
                val w = size.height + (size.width - size.height) * ((v - range.first) / span)
                drawRoundRect(Brush.horizontalGradient(colors, 0f, size.width), size = Size(w, size.height), cornerRadius = CornerRadius(size.height / 2f), alpha = if (muted) 0.16f else 0.62f)
            }
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(25.dp))
            .semantics {
                contentDescription = label; progressBarRangeInfo = ProgressBarRangeInfo(v, range.first.toFloat()..range.last.toFloat())
                setProgress { to -> put(to); commit(v.roundToInt()); true }
            }
            .draggable(rememberDraggableState { d -> put(v + d / (width - knob).coerceAtLeast(1f) * span) }, Orientation.Horizontal, onDragStopped = { commit(v.roundToInt()) })
            .pointerInput(range) { detectTapGestures { at -> val h = size.height; put(range.first + (at.x - h) / (size.width - h).coerceAtLeast(1) * span); commit(v.roundToInt()) } }
            .padding(5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(CryoGlassColors.Deep.copy(alpha = 0.82f)).then(if (onIcon != null) Modifier.clickable(onClickLabel = iconLabel, role = Role.Switch, onClick = onIcon) else Modifier), contentAlignment = Alignment.Center
        ) {
            Icon(
                painterResource(icon), iconLabel,
                Modifier.size(20.dp).drawWithContent { drawContent(); if (muted) drawLine(TikTokPink, Offset(size.width * 0.06f, size.height * 0.06f), Offset(size.width * 0.94f, size.height * 0.94f), 2.4.dp.toPx(), StrokeCap.Round) },
                tint = if (muted) Color.White.copy(alpha = 0.6f) else CryoGlassColors.Ice
            )
        }
        Text(label, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${v.roundToInt()}%", Modifier.padding(end = 12.dp), color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), maxLines = 1)
    }
}

/** Uma telinha deitada: tocar num canto põe o chat ali. */
@Composable
private fun CornerPicker(now: LiveChatCorner, chatWidth: Float, onPick: (LiveChatCorner) -> Unit) {
    val names = listOf(R.string.cryo_live_corner_top_left, R.string.cryo_live_corner_top_right, R.string.cryo_live_corner_bottom_left, R.string.cryo_live_corner_bottom_right)
    val places = listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.BottomStart, Alignment.BottomEnd)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(190.dp, 94.dp).clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.45f)).border(1.5.dp, CryoGlassColors.Ice.copy(alpha = 0.6f), RoundedCornerShape(20.dp)).padding(7.dp)) {
            LiveChatCorner.entries.forEachIndexed { i, corner ->
                val on = corner == now; val name = stringResource(names[i])
                Column(
                    Modifier.align(places[i]).size((176.dp * chatWidth).coerceIn(44.dp, 84.dp), 36.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.08f)).then(if (on) Modifier.cryoBackground(cryoGradient()) else Modifier)
                        .semantics { contentDescription = name; selected = on }.clickable(role = Role.RadioButton) { onPick(corner) }.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                ) { for (k in listOf(1f, 0.7f)) Box(Modifier.fillMaxWidth(k).height(4.dp).clip(CircleShape).background(if (on) CryoGlassColors.Deep.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.25f))) }
            }
        }
        Text(stringResource(names[now.ordinal]), Modifier.weight(1f), color = CryoGlassColors.Ice, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge, maxLines = 2)
    }
}

/** Cores do menu flutuante/chat: bolinha com o fundo e o anel na cor de destaque. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuColors(selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LiveConfig.MENU_THEMES.forEachIndexed { i, t ->
            val on = i == selected; val accent = Color(t.accent)
            Box(
                Modifier.size(42.dp).clip(CircleShape).border(if (on) 3.dp else 1.5.dp, if (on) Color.White else accent.copy(alpha = 0.7f), CircleShape).padding(if (on) 5.dp else 3.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(t.background), accent.copy(alpha = 0.85f)))).clickable(enabled = !on) { onSelect(i) },
                contentAlignment = Alignment.Center
            ) { if (on) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp), tint = Color.White) }
        }
    }
}

/** Um campo: vale quando a pessoa confirma ou sai dele. */
@Composable
private fun LiveField(value: String, hint: String, @DrawableRes icon: Int, secret: Boolean = false, optional: Boolean = false, keyboard: KeyboardType = KeyboardType.Text, enabled: Boolean = true, onApply: (String) -> Unit) {
    val ice = CryoGlassColors.Ice; val focus = LocalFocusManager.current
    var text by remember(value) { mutableStateOf(value) }
    var reveal by remember { mutableStateOf(false) }
    val dirty = text.trim() != value.trim()
    val apply = { onApply(text); focus.clearFocus() }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).alpha(if (enabled) 1f else 0.55f).clip(RoundedCornerShape(26.dp)).background(Color.Black.copy(alpha = 0.36f)).border(1.dp, if (value.isBlank() && !optional) Amber.copy(alpha = 0.55f) else ice.copy(alpha = 0.35f), RoundedCornerShape(26.dp)).padding(5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(if (value.isBlank()) Color.White.copy(alpha = 0.08f) else ice.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) { Icon(painterResource(icon), null, Modifier.size(20.dp), tint = if (value.isBlank()) CryoGlassColors.Frost else ice) }
        Column(Modifier.weight(1f)) {
            if (text.isNotEmpty()) Text(hint, color = ice.copy(alpha = 0.85f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box {
                if (text.isEmpty()) Text(hint, color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicTextField(
                    modifier = Modifier.fillMaxWidth(), value = text, enabled = enabled, onValueChange = { text = it.replace("\n", "") }, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 13.sp), cursorBrush = SolidColor(ice),
                    visualTransformation = if (secret && !reveal) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else keyboard, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { apply() })
                )
            }
        }
        if (dirty && enabled) FieldButton(R.drawable.ic_check, filled = true, onClick = apply)
        else if (secret && text.isNotEmpty()) FieldButton(if (reveal) R.drawable.ic_visibility_off_outlined else R.drawable.ic_visibility_outlined, filled = false) { reveal = !reveal }
    }
}

@Composable
private fun FieldButton(@DrawableRes icon: Int, filled: Boolean, onClick: () -> Unit) = Box(
    Modifier.size(42.dp).clip(CircleShape).then(if (filled) Modifier.cryoBackground(cryoGradient()) else Modifier).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center
) { Icon(painterResource(icon), null, Modifier.size(20.dp), tint = if (filled) CryoGlassColors.Deep else CryoGlassColors.Ice) }
