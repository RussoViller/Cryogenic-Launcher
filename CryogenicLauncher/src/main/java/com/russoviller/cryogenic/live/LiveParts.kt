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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.streamer.CroppedImage
import com.russoviller.cryogenic.streamer.StreamExtrasStore
import com.russoviller.cryogenic.streamer.StreamImage
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.DefaultSwitch
import com.russoviller.cryogenic.ui.components.VideoPlayer
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoGradient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/* As peças das áreas da live: campos, barras, cartões e as telas de bloqueio. */

/**
 * O que quem assiste vê. Antes da live, uma escolha: ela começa pela tela inicial ou já mostrando o celular. No ar, o que está aparecendo
 * agora e o botão que troca.
 */
@Composable
internal fun LiveView(ui: LiveUi, modifier: Modifier) {
    val shape = RoundedCornerShape(24.dp); val accent = if (!ui.active) CryoGlassColors.Ice else if (ui.locked) TikTokPink else Good
    Column(
        modifier.clip(shape).background(Color.Black.copy(alpha = 0.34f)).border(1.2.dp, accent.copy(alpha = 0.55f), shape).padding(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(painterResource(if (ui.active) R.drawable.ic_live_viewer else R.drawable.ic_cryo_stream), null, Modifier.size(15.dp), tint = accent)
            Text(
                if (ui.active) stringResource(R.string.cryo_live_seeing, stringResource(if (ui.locked) ui.lock.title else R.string.cryo_live_my_screen)) else stringResource(R.string.cryo_live_begin),
                Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Black, maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, 12.5.sp, 0.5.sp), style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp)
            )
        }
        Row(Modifier.fillMaxWidth().height(38.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (ui.active) ViewOption(
                if (ui.locked) R.drawable.ic_visibility_outlined else R.drawable.ic_visibility_off_outlined, stringResource(if (ui.locked) R.string.cryo_live_show_screen else R.string.cryo_live_hide_screen), on = ui.locked, role = Role.Button
            ) { ui.setLock(!ui.locked) }
            else {
                ViewOption(R.drawable.ic_visibility_off_outlined, stringResource(R.string.cryo_live_begin_locked), on = ui.locked, role = Role.RadioButton) { ui.setLock(true) }
                ViewOption(R.drawable.ic_cryo_phone, stringResource(R.string.cryo_live_my_screen), on = !ui.locked, role = Role.RadioButton) { ui.setLock(false) }
            }
        }
    }
}

@Composable
private fun RowScope.ViewOption(@DrawableRes icon: Int, label: String, on: Boolean, role: Role, onClick: () -> Unit) {
    val shape = RoundedCornerShape(19.dp); val ink = if (on) CryoGlassColors.Deep else Color.White
    Row(
        Modifier.weight(1f).fillMaxHeight().clip(shape).background(Color.White.copy(alpha = 0.07f)).then(if (on) Modifier.cryoBackground(cryoGradient()) else Modifier).border(1.dp, Color.White.copy(alpha = if (on) 0.7f else 0.22f), shape)
            .semantics(mergeDescendants = true) { if (role == Role.RadioButton) selected = on }.clickable(role = role, onClick = onClick).padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Icon(painterResource(if (on && role == Role.RadioButton) R.drawable.ic_check else icon), null, Modifier.size(17.dp), tint = ink)
        Text(label, Modifier.weight(1f, fill = false), color = ink, fontWeight = FontWeight.Black, maxLines = 1, autoSize = TextAutoSize.StepBased(7.5.sp, 13.sp, 0.5.sp), style = MaterialTheme.typography.labelLarge.copy(shadow = null, letterSpacing = 0.sp))
    }
}

/** Uma das telas de bloqueio: quando ela aparece, a miniatura que toca ao lado, e trocar e tirar a imagem, longe um do outro. */
@Composable
internal fun LiveLockCard(ui: LiveUi, screen: LiveLock, playing: Boolean, onWatch: () -> Unit) {
    val used = ui.locked && ui.lock == screen; val path = ui.config.lockImage(screen); val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = if (used) 0.10f else 0.04f))
            .border(if (used) 2.dp else 1.dp, if (used) cryoGradient() else SolidColor(CryoGlassColors.Ice.copy(alpha = 0.3f)), shape).padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Box(Modifier.width(124.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                if (ui.saving == screen) CircularProgressIndicator(Modifier.size(30.dp), color = CryoGlassColors.Ice, strokeWidth = 3.dp)
                else if (path.isEmpty()) Text(stringResource(R.string.cryo_live_lock_black), color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
                else LiveLockThumb(path, stringResource(screen.title), playing, onWatch)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(screen.title), color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, maxLines = 1, autoSize = TextAutoSize.StepBased(10.sp, 16.sp, 0.5.sp))
                Text(stringResource(screen.use), color = CryoGlassColors.Frost.copy(alpha = 0.9f), style = MaterialTheme.typography.labelSmall.copy(lineHeight = 15.sp), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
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

/** A miniatura parada da tela de bloqueio, com o botão de assistir (e de parar, enquanto toca). */
@Composable
private fun LiveLockThumb(path: String, name: String, playing: Boolean, onWatch: () -> Unit) {
    val moves = LiveConfig.isVideo(path) || LiveConfig.isGif(path); val label = stringResource(if (playing) R.string.generic_close else R.string.cryo_live_lock_watch) + ": " + name
    val frame by produceState<ImageBitmap?>(null, path) { value = withContext(Dispatchers.IO) { LiveConfigStore.lockFrame(path, 640)?.asImageBitmap() } }
    Box(Modifier.fillMaxSize().semantics { contentDescription = label }.clickable(role = Role.Button, onClick = onWatch), contentAlignment = Alignment.Center) {
        frame?.let { Image(it, null, Modifier.fillMaxSize()) }
        Box(
            Modifier.size(36.dp).clip(CircleShape).then(if (playing) Modifier.cryoBackground(cryoGradient()) else Modifier.background(Color.Black.copy(alpha = 0.5f))).border(1.5.dp, Color.White.copy(alpha = 0.9f), CircleShape), contentAlignment = Alignment.Center
        ) { Icon(painterResource(if (playing) R.drawable.ic_pause_filled else if (moves) R.drawable.ic_play_arrow_filled else R.drawable.ic_cryo_resize), null, Modifier.size(if (moves || playing) 22.dp else 17.dp), tint = if (playing) CryoGlassColors.Deep else Color.White) }
    }
}

/** A tela de bloqueio inteira, como quem assiste vê: o vídeo (com o som dele) e o GIF tocam em loop. */
@Composable
internal fun LiveLockWatch(path: String) {
    val file = java.io.File(path)
    if (LiveConfig.isVideo(path)) VideoPlayer(
        android.net.Uri.fromFile(file), Modifier.fillMaxSize(), muted = false, resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT,
        //durante a live, o som desta prévia é só para quem está com o celular na mão
        recordable = false
    ) else if (LiveConfig.isGif(path)) {
        val ratio = remember(path) { StreamExtrasStore.sizeOf(file)?.let { (w, h) -> w / h.toFloat() } } ?: return
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val wide = ratio >= maxWidth / maxHeight
            CroppedImage((if (wide) Modifier.fillMaxWidth() else Modifier.fillMaxHeight()).aspectRatio(ratio, matchHeightConstraintsFirst = !wide), StreamImage(file = path))
        }
    } else coil3.compose.AsyncImage(file, null, Modifier.fillMaxSize())
}

@Composable
internal fun Label(text: String) = Text(text, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)

@Composable
internal fun Note(text: String, @DrawableRes icon: Int, tint: Color = CryoGlassColors.Frost) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.22f)).padding(11.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Icon(painterResource(icon), null, Modifier.size(17.dp), tint = tint)
        Text(text, Modifier.weight(1f), color = tint.copy(alpha = 0.88f), style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp))
    }
}

/** Uma opção de número grande, com o que ela muda escrito embaixo. */
@Composable
internal fun RowScope.ChoiceCard(big: String, small: String, note: String, on: Boolean, enabled: Boolean, onPick: () -> Unit) {
    val ink = if (on) CryoGlassColors.Deep else Color.White; val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.weight(1f).alpha(if (enabled || on) 1f else 0.4f).clip(shape).background(Color.White.copy(alpha = 0.06f)).then(if (on) Modifier.cryoBackground(cryoGradient()) else Modifier)
            .border(1.dp, Color.White.copy(alpha = if (on) 0.65f else 0.14f), shape).semantics(mergeDescendants = true) { selected = on }.clickable(enabled = enabled && !on, role = Role.RadioButton, onClick = onPick).padding(horizontal = 6.dp, vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Row {
            Text(big, Modifier.alignByBaseline(), color = ink, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineSmall.copy(shadow = null), maxLines = 1)
            Text(small, Modifier.alignByBaseline(), color = ink.copy(alpha = 0.75f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium.copy(shadow = null), maxLines = 1)
        }
        Text(note, color = if (on) ink.copy(alpha = 0.85f) else CryoGlassColors.Ice, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, 11.5.sp, 0.5.sp), style = MaterialTheme.typography.labelSmall.copy(shadow = null, letterSpacing = 0.sp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Pills(options: List<String>, selected: Int, enabled: Boolean = true, onSelect: (Int) -> Unit) {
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
internal fun Switcher(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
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
internal fun Fader(@DrawableRes icon: Int, label: String, value: Int, range: IntRange, muted: Boolean = false, iconLabel: String? = null, onIcon: (() -> Unit)? = null, onLive: ((Int) -> Unit)? = null, onCommit: (Int) -> Unit) {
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

/** Cores do menu flutuante/chat: bolinha com o fundo e o anel na cor de destaque. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MenuColors(selected: Int, onSelect: (Int) -> Unit) {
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
internal fun LiveField(value: String, hint: String, @DrawableRes icon: Int, secret: Boolean = false, optional: Boolean = false, keyboard: KeyboardType = KeyboardType.Text, enabled: Boolean = true, onApply: (String) -> Unit) {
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
internal fun FieldButton(@DrawableRes icon: Int, filled: Boolean, onClick: () -> Unit) = Box(
    Modifier.size(42.dp).clip(CircleShape).then(if (filled) Modifier.cryoBackground(cryoGradient()) else Modifier).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center
) { Icon(painterResource(icon), null, Modifier.size(20.dp), tint = if (filled) CryoGlassColors.Deep else CryoGlassColors.Ice) }
