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
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.streamer.StreamFormatEditor
import com.russoviller.cryogenic.streamer.StreamFormatEditorHost
import com.russoviller.cryogenic.ui.components.CryoDialog
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoDock
import com.russoviller.cryogenic.ui.components.cryoGradient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * A tela da live do TikTok, no launcher e no Painel da Live do jogo.
 *
 * Em cima ficam as áreas, uma para cada assunto, e a escolhida ocupa a tela toda: ir ao vivo, a tela da live, qualidade, áudio, chat,
 * overlays e o botão flutuante. Cada uma tem dois painéis: o que se vê (ou se aperta) e os ajustes dele (ver LiveAreas).
 */

internal val TikTokPink = Color(0xFFFE2C55)
internal val TikTokCyan = Color(0xFF25F4EE)
internal val Good = Color(0xFF58E6A0)
internal val Amber = Color(0xFFFFC94D)

/** As áreas, na ordem de uso. */
internal enum class LiveTab(@param:DrawableRes val icon: Int, val title: Int) {
    AIR(R.drawable.ic_cryo_on_air, R.string.cryo_live_section_air),
    SCREEN(R.drawable.ic_cryo_tv, R.string.cryo_live_section_screen),
    QUALITY(R.drawable.ic_video_settings, R.string.cryo_live_section_quality),
    AUDIO(R.drawable.ic_cryo_equalizer, R.string.cryo_live_section_audio),
    CHAT(R.drawable.ic_live_comment, R.string.cryo_live_section_chat),
    OVERLAYS(R.drawable.ic_cryo_layers, R.string.cryo_live_section_overlays),
    BUBBLE(R.drawable.ic_cryo_pip, R.string.cryo_live_section_bubble)
}

internal class LiveUi(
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
    /** bloqueada para quem assiste agora; sem live, se ela vai começar pela tela inicial */
    val locked: Boolean get() = if (active) LiveClient.privacy else config.startLocked
    /** a tela que aparece no lugar do celular: a inicial até ele ser mostrado, e a pausada depois */
    val lock: LiveLock get() = if (active) LiveClient.lock else LiveLock.START
    val mic: Boolean get() = if (active) LiveClient.micOn else config.micEnabled
    val canMic: Boolean get() = !active || LiveClient.hasMic
    val tall: Boolean get() = if (active) LiveClient.tall else config.orientation == LiveOrientation.PORTRAIT

    fun setMic(on: Boolean) { if (active) LiveClient.setMic(on) else update { it.copy(micEnabled = on) } }
    fun setLock(on: Boolean) { if (active) LiveClient.changePrivacy(on) else update { it.copy(startLocked = on) } }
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

/** A luzinha de cada área: pronta, falta preencher, ou ligada de um jeito que quem assiste percebe. */
private fun tabLight(tab: LiveTab, ui: LiveUi): Color? = when (tab) {
    LiveTab.AIR -> if (ui.active) TikTokPink else if (ui.config.isReady) Good else Amber
    LiveTab.SCREEN -> if (ui.active && ui.locked) TikTokPink else null
    LiveTab.AUDIO -> if (ui.mic) Good else TikTokPink
    LiveTab.CHAT -> if (ui.config.tiktokUser.isBlank()) Amber else Good
    LiveTab.BUBBLE -> if (ui.config.floatingBubble) Good else null
    LiveTab.QUALITY, LiveTab.OVERLAYS -> null
}

/** O texto sem o desenhinho da frente (ele já tem um ícone do lado). */
internal fun String.plain(): String = dropWhile { !it.isLetterOrDigit() }

/** A cor de como a live está. */
internal fun liveAccent(status: LiveStatus): Color = when (status) {
    LiveStatus.LIVE -> TikTokPink
    LiveStatus.ERROR -> Color(0xFFFF8A65)
    LiveStatus.CONNECTING, LiveStatus.RECONNECTING -> TikTokCyan
    LiveStatus.IDLE -> CryoGlassColors.Ice
}

// ======================================================================== as duas telas

/** Tela "Live TikTok" do launcher. */
@Composable
fun TikTokLiveLauncherContent(modifier: Modifier, @Suppress("UNUSED_PARAMETER") color: Color, @Suppress("UNUSED_PARAMETER") contentColor: Color) {
    val ui = rememberLiveUi()
    if (StreamFormatEditor.open) FullScreenDialog({ StreamFormatEditor.close() }) { StreamFormatEditorHost(Modifier.fillMaxSize()) }
    LiveBoard(modifier, ui) { StreamFormatEditor.edit(it) }
}

/** A mesma live dentro do Painel da Live do jogo. */
@Composable
fun TikTokLivePanel(modifier: Modifier, @Suppress("UNUSED_PARAMETER") color: Color, @Suppress("UNUSED_PARAMETER") contentColor: Color, onCloseMenu: () -> Unit = {}) {
    val ui = rememberLiveUi()
    LiveBoard(modifier.padding(horizontal = 4.dp, vertical = 8.dp), ui) { StreamFormatEditor.edit(it); onCloseMenu() }
}

/** As áreas em cima e, embaixo, a escolhida na tela toda. [onEditor] = abrir o editor de overlays num formato (em pé ou deitado). */
@Composable
private fun LiveBoard(modifier: Modifier, ui: LiveUi, onEditor: (Boolean) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(LiveTab.AIR) }
    BoxWithConstraints(modifier) {
        val wide = maxWidth >= 600.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LiveTabs(ui, tab, if (wide) LiveTab.entries.size else 4) { tab = it }
            AnimatedContent(
                tab, Modifier.fillMaxWidth().weight(1f), label = "area",
                transitionSpec = { val side = if (targetState > initialState) 1 else -1; (fadeIn(tween(190)) + slideInHorizontally(tween(240)) { it / 14 * side }) togetherWith fadeOut(tween(90)) }
            ) { t ->
                when (t) {
                    LiveTab.AIR -> AirArea(ui, wide)
                    LiveTab.SCREEN -> ScreenArea(ui, wide)
                    LiveTab.QUALITY -> QualityArea(ui, wide)
                    LiveTab.AUDIO -> AudioArea(ui, wide)
                    LiveTab.CHAT -> ChatArea(ui, wide)
                    LiveTab.OVERLAYS -> OverlaysArea(ui, wide, onEditor)
                    LiveTab.BUBBLE -> BubbleArea(ui, wide)
                }
            }
        }
    }
}

@Composable
private fun LiveTabs(ui: LiveUi, tab: LiveTab, perRow: Int, onTab: (LiveTab) -> Unit) {
    val elapsed = rememberLiveElapsed(LiveClient.startedAt)
    Column(Modifier.fillMaxWidth().cryoDock(24.dp).padding(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LiveTab.entries.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth().height(46.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { t ->
                    val title = stringResource(t.title)
                    LiveTabButton(Modifier.weight(1f).fillMaxHeight(), t.icon, title, if (t == LiveTab.AIR && elapsed.isNotEmpty()) elapsed else title, tabLight(t, ui), t == tab) { onTab(t) }
                }
            }
        }
    }
}

/** Uma área: o desenho com a luzinha dela e o nome embaixo; no ar, a primeira mostra o tempo de live. */
@Composable
private fun LiveTabButton(modifier: Modifier, @DrawableRes icon: Int, name: String, label: String, light: Color?, on: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp); val ink = if (on) CryoGlassColors.Deep else Color.White
    Column(
        modifier.semantics(mergeDescendants = true) { selected = on; contentDescription = name }.clip(shape).background(Color.White.copy(alpha = 0.06f)).then(if (on) Modifier.cryoBackground(cryoGradient()) else Modifier)
            .border(1.dp, Color.White.copy(alpha = if (on) 0.7f else 0.12f), shape).clickable(role = Role.Tab, onClick = onClick).padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
    ) {
        Box(Modifier.size(width = 30.dp, height = 20.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(19.dp), tint = if (on) CryoGlassColors.Deep else CryoGlassColors.Frost)
            light?.let { c -> Box(Modifier.align(Alignment.TopEnd).size(9.dp).clip(CircleShape).background(CryoGlassColors.Deep).padding(1.5.dp).clip(CircleShape).background(c)) }
        }
        Text(
            label, Modifier.fillMaxWidth(), color = ink, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, autoSize = TextAutoSize.StepBased(7.5.sp, 11.5.sp, 0.5.sp),
            style = MaterialTheme.typography.labelMedium.copy(shadow = if (on) null else MaterialTheme.typography.labelMedium.shadow, letterSpacing = 0.sp, fontFeatureSettings = "tnum")
        )
    }
}

// ======================================================================== os dois painéis de uma área

/** O principal e o de ajustes: lado a lado, cada um com a rolagem dele; em tela estreita, um embaixo do outro. */
@Composable
internal fun LivePanes(wide: Boolean, split: Float, main: @Composable () -> Unit, side: @Composable ColumnScope.() -> Unit) {
    if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(split).fillMaxHeight()) { main() }
        Column(Modifier.weight(1f - split).fillMaxHeight().cryoDock(26.dp).verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp), content = side)
    } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        main()
        Column(Modifier.fillMaxWidth().cryoDock(26.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp), content = side)
    }
}

/** O painel principal das áreas que são só de ajustes. */
@Composable
internal fun LiveMainPane(wide: Boolean, content: @Composable ColumnScope.() -> Unit) = Column(
    (if (wide) Modifier.fillMaxSize().cryoDock(26.dp).verticalScroll(rememberScrollState()) else Modifier.fillMaxWidth().cryoDock(26.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp), content = content
)

/** Uma janela na tela inteira do celular, sem as barras do sistema. */
@Composable
internal fun FullScreenDialog(onClose: () -> Unit, content: @Composable () -> Unit) {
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

