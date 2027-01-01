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

import android.content.ClipData
import android.content.Context
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.assistant.closet.HyokaCloset
import com.russoviller.cryogenic.assistant.closet.HyokaCode
import com.russoviller.cryogenic.assistant.closet.HyokaItem
import com.russoviller.cryogenic.assistant.closet.Redeemed
import com.russoviller.cryogenic.assistant.closet.TrueTime
import com.russoviller.cryogenic.assistant.closet.WearSlot
import com.russoviller.cryogenic.ui.components.CryoButton
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoGlass
import com.russoviller.cryogenic.ui.components.cryoGlow
import com.russoviller.cryogenic.ui.components.cryoGradient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * A loja da Hyoka: uma aba inteira por cima da sala, com toldo, vitrine e música. Por enquanto nada é vendido nela: o banner mostra o
 * código da skin do evento, e embaixo fica o lugar de digitar códigos. Os CryoCoins entram numa versão futura.
 */

private val AwningHeight = 46.dp
private val Good = Color(0xFF7CF5B0)
private val Bad = Color(0xFFFF8A96)

@Composable
internal fun HyokaShop(onBack: () -> Unit, onCloset: () -> Unit) {
    BackHandler(onBack = onBack)
    val music = rememberShopMusic()
    HyokaShopContent(musicOn = music.on, onMusic = { music.toggle() }, onWon = { music.won() }, onBack = onBack, onCloset = onCloset)
}

@Composable
internal fun HyokaShopContent(musicOn: Boolean, onMusic: () -> Unit, onWon: () -> Unit, onBack: () -> Unit, onCloset: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val code = HyokaCode.SUMMER_2027
    val mine = code in HyokaCloset.redeemed
    //a contagem usa a hora dos servidores assim que ela chega
    var now by remember { mutableLongStateOf(TrueTime.known ?: System.currentTimeMillis()) }
    LaunchedEffect(Unit) { TrueTime.ask() }
    LaunchedEffect(Unit) { while (true) { now = TrueTime.known ?: System.currentTimeMillis(); delay(1_000L) } }
    val over = now >= code.until

    var typed by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf<Redeemed?>(null) }
    var prize by remember { mutableStateOf<HyokaCode?>(null) }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val redeem: () -> Unit = {
        if (!asking && typed.isNotBlank()) {
            asking = true; answer = null; keyboard?.hide(); focus.clearFocus()
            scope.launch {
                val (result, which) = HyokaCloset.redeem(context, typed)
                asking = false
                if (result == Redeemed.WON) { typed = ""; prize = which; onWon() } else answer = result
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .shopBackground()
            //nada que está atrás da loja recebe os toques dela
            .clickable(remember { MutableInteractionSource() }, null) { keyboard?.hide(); focus.clearFocus() }
    ) {
        Awning(Modifier.fillMaxWidth().height(AwningHeight))
        ShopTop(musicOn, onMusic, onBack)
        BoxWithConstraints(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = AwningHeight + 18.dp, bottom = 12.dp), contentAlignment = Alignment.Center) {
            val tall = maxHeight; val wide = maxWidth
            //numa tela baixa o botão de resgatar vai para dentro do campo, para tudo caber sem rolar
            val low = tall < 300.dp
            val scroll = rememberScrollState()
            LaunchedEffect(answer) { if (answer != null) { delay(180); scroll.animateScrollTo(scroll.maxValue) } }
            val side: @Composable (Modifier) -> Unit = { m ->
                ShopCard(m, low, code, mine, over, now, onCloset) { CodeBox(low, typed, { typed = it; answer = null }, asking, answer, redeem) }
            }
            if (wide > tall * 1.45f) {
                //o banner inteiro, sem cortar nada, o maior que couber; o resto da largura fica para o cartão
                val banner = minOf((wide - 12.dp) * 0.64f, tall * (16f / 9f))
                Row(Modifier.height(minOf(tall, maxOf(banner * (9f / 16f), 340.dp))), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Banner(Modifier.width(banner), code, mine, over)
                    side(Modifier.widthIn(max = 460.dp).fillMaxHeight().cryoGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp, opaque = true).verticalScroll(scroll))
                }
            } else {
                Column(Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Banner(Modifier.fillMaxWidth(), code, mine, over)
                    side(Modifier.fillMaxWidth().cryoGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp, opaque = true))
                }
            }
        }
        AnimatedVisibility(prize != null, enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
            var last by remember { mutableStateOf(prize) }
            prize?.let { last = it }
            last?.let { Prize(it, onClose = { prize = null }, onCloset = { prize = null; onCloset() }) }
        }
    }
}

// ---- o que fica em volta

/** Céu de loja: o azul do tema clareando para baixo, com luzes fora de foco. */
private fun Modifier.shopBackground(): Modifier = drawWithCache {
    val deep = CryoGlassColors.Deep; val navy = CryoGlassColors.Navy; val ice = CryoGlassColors.Ice; val aurora = CryoGlassColors.Aurora
    val sky = Brush.verticalGradient(0f to lerp(deep, Color.Black, 0.10f), 0.45f to lerp(navy, deep, 0.25f), 1f to lerp(navy, ice, 0.42f))
    val random = Random(2027)
    val lights = List(26) {
        val r = size.minDimension * (0.02f + 0.10f * random.nextFloat() * random.nextFloat() * 2f)
        Triple(Offset(size.width * random.nextFloat(), size.height * (0.10f + 0.90f * random.nextFloat())), r, lerp(ice, if (it % 3 == 0) Color.White else aurora, random.nextFloat()).copy(alpha = 0.05f + 0.09f * random.nextFloat()))
    }
    val sun = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.20f), ice.copy(alpha = 0.10f), Color.Transparent), Offset(size.width * 0.80f, size.height * 1.05f), size.height * 1.1f)
    onDrawBehind {
        drawRect(sky); drawRect(sun)
        for ((at, r, color) in lights) { drawCircle(color, r, at); drawCircle(color.copy(alpha = color.alpha * 0.9f), r, at, style = Stroke(1.dp.toPx())) }
    }
}

/** O toldo listrado da loja, com a barra em ondinhas. */
@Composable
private fun Awning(modifier: Modifier) {
    val ice = CryoGlassColors.Ice; val aurora = CryoGlassColors.Aurora; val deep = CryoGlassColors.Deep
    Spacer(modifier.drawWithCache {
        val count = (size.width / 52.dp.toPx()).toInt().coerceAtLeast(6) or 1
        val one = size.width / count; val straight = size.height - one * 0.30f
        fun strip(i: Int, drop: Float = 0f) = Path().apply {
            val x = i * one
            moveTo(x, 0f); lineTo(x + one, 0f); lineTo(x + one, straight + drop)
            cubicTo(x + one, straight + drop + one * 0.40f, x, straight + drop + one * 0.40f, x, straight + drop); close()
        }
        val strips = List(count) { strip(it) }; val shade = List(count) { strip(it, 5.dp.toPx()) }
        val blue = Brush.verticalGradient(listOf(lerp(ice, deep, 0.38f), ice, lerp(ice, aurora, 0.55f)), 0f, size.height)
        val white = Brush.verticalGradient(listOf(Color(0xFFD5E3F5), Color.White, Color(0xFFE9F2FF)), 0f, size.height)
        val fold = Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.34f), 0.30f to Color.Transparent, 0.80f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.10f), startY = 0f, endY = size.height)
        onDrawBehind {
            shade.forEach { drawPath(it, Color.Black.copy(alpha = 0.22f)) }
            strips.forEachIndexed { i, p -> drawPath(p, if (i % 2 == 0) blue else white); drawPath(p, fold); drawPath(p, deep.copy(alpha = 0.16f), style = Stroke(1.dp.toPx())) }
        }
    })
}

@Composable
private fun ShopTop(musicOn: Boolean, onMusic: () -> Unit, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(AwningHeight + 14.dp).padding(horizontal = 12.dp)) {
        RoundShopButton(Modifier.align(Alignment.CenterStart), R.drawable.ic_arrow_back, stringResource(R.string.generic_back), onBack)
        //a placa pendurada no toldo
        val plate = RoundedCornerShape(50)
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .height(42.dp)
                .cryoGlow(21.dp, selected = true, strength = 0.8f, maxSpread = 8.dp)
                .clip(plate)
                .background(Brush.verticalGradient(listOf(lerp(CryoGlassColors.Navy, CryoGlassColors.Ice, 0.22f), CryoGlassColors.Deep)))
                .border(1.6.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.85f), CryoGlassColors.Ice.copy(alpha = 0.7f))), plate)
                .padding(start = 6.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(Modifier.size(30.dp).clip(CircleShape).cryoBackground(cryoGradient()), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_cryo_cart), null, Modifier.size(17.dp), tint = CryoGlassColors.Deep)
            }
            Text(
                stringResource(R.string.cryo_shop_title), maxLines = 1,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Ice)))
            )
        }
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CoinPill()
            RoundShopButton(Modifier, if (musicOn) R.drawable.ic_cryo_volume_on else R.drawable.ic_cryo_volume_off, stringResource(R.string.cryo_shop_music), onMusic)
        }
    }
}

@Composable
private fun RoundShopButton(modifier: Modifier, icon: Int, says: String, onClick: () -> Unit) {
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(lerp(CryoGlassColors.Navy, CryoGlassColors.Ice, 0.18f), CryoGlassColors.Deep)))
            .border(1.4.dp, Color.White.copy(alpha = 0.75f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(painterResource(icon), says, Modifier.size(20.dp), tint = Color.White) }
}

/** O lugar dos CryoCoins: por enquanto só avisa que eles vêm. */
@Composable
private fun CoinPill() {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .height(36.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(CryoGlassColors.Navy, CryoGlassColors.Ice, 0.18f), CryoGlassColors.Deep)))
            .border(1.4.dp, Color.White.copy(alpha = 0.75f), shape)
            .padding(start = 6.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CryoCoin(24.dp)
        Column(verticalArrangement = Arrangement.spacedBy((-3).dp)) {
            Text("CryoCoins", maxLines = 1, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium.copy(lineHeight = 14.sp))
            Text(stringResource(R.string.cryo_shop_soon), maxLines = 1, color = CryoGlassColors.Ice, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 12.sp))
        }
    }
}

/** A moeda: gelo com borda de ouro e o floco no meio. */
@Composable
internal fun CryoCoin(size: Dp, modifier: Modifier = Modifier) {
    val ice = CryoGlassColors.Ice; val aurora = CryoGlassColors.Aurora
    Box(modifier.size(size).drawBehind {
        val r = this.size.minDimension / 2f
        drawCircle(Brush.linearGradient(listOf(Color(0xFFFFE9A8), Color(0xFFF2B138), Color(0xFFFFD97A))), r)
        drawCircle(Brush.linearGradient(listOf(Color.White, ice, aurora)), r * 0.80f)
        drawCircle(Color.White.copy(alpha = 0.7f), r * 0.80f, style = Stroke(r * 0.07f))
    }, contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_cryo_snowflake), null, Modifier.size(size * 0.56f), tint = CryoGlassColors.Deep) }
}

// ---- a vitrine

/** O banner em português é só para o português do Brasil; os outros idiomas veem o inglês. */
@Composable
private fun summerBanner(): Int {
    val locale = LocalConfiguration.current.locales[0]
    return if (locale.language == "pt" && (locale.country.isEmpty() || locale.country == "BR")) R.drawable.img_hyoka_summer_pt else R.drawable.img_hyoka_summer_en
}

@Composable
private fun Banner(modifier: Modifier, code: HyokaCode, mine: Boolean, over: Boolean) {
    val shape = RoundedCornerShape(24.dp)
    //um brilho passa pela vitrine quando a loja abre
    val shine = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(500); shine.animateTo(1f, tween(1300, easing = FastOutSlowInEasing)) }
    BoxWithConstraints(
        modifier
            .aspectRatio(1672f / 941f)
            .cryoGlow(24.dp, selected = true, strength = 0.9f, maxSpread = 10.dp)
            .clip(shape)
            .border(2.dp, Brush.linearGradient(listOf(Color.White, CryoGlassColors.Ice, CryoGlassColors.Aurora, Color.White.copy(alpha = 0.8f))), shape)
    ) {
        Image(
            painterResource(summerBanner()), stringResource(R.string.cryo_closet_summer), contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().drawWithContent {
                drawContent()
                val t = shine.value
                if (t > 0f && t < 1f) {
                    val w = size.width * 0.34f; val x = -w + (size.width + w * 2) * t
                    rotate(18f) { drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.42f), Color.Transparent), x - w / 2, x + w / 2), Offset(x - w / 2, -size.height), Size(w, size.height * 3), blendMode = BlendMode.Plus) }
                }
            }
        )
        Tag(Modifier.align(Alignment.TopStart).padding(12.dp), stringResource(if (mine) R.string.cryo_shop_won else R.string.cryo_shop_exclusive))
        if (!over) CodeButton(Modifier.align(Alignment.BottomEnd).padding(end = maxWidth * 0.045f, bottom = maxHeight * 0.055f), code.text, maxWidth * 0.48f)
    }
}

@Composable
private fun Tag(modifier: Modifier, text: String) {
    Row(
        modifier.height(26.dp).clip(RoundedCornerShape(50)).cryoBackground(cryoGradient()).border(1.2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(50)).padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(painterResource(R.drawable.ic_cryo_snowflake), null, Modifier.size(12.dp), tint = CryoGlassColors.Deep)
        Text(text, maxLines = 1, color = CryoGlassColors.Deep, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium.copy(shadow = null))
    }
}

/** O código em cima do banner. Tocar copia. */
@Composable
private fun CodeButton(modifier: Modifier, code: String, widest: Dp) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1_600); copied = false } }
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .widthIn(max = maxOf(widest, 222.dp))
            .height(38.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(CryoGlassColors.Navy.copy(alpha = 0.92f), CryoGlassColors.Deep.copy(alpha = 0.94f))))
            .border(1.6.dp, Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Ice)), shape)
            .clickable { scope.launch { runCatching { clipboard.setClipEntry(ClipData.newPlainText("Cryogenic Launcher", code).toClipEntry()) }; copied = true } }
            .padding(start = 5.dp, end = 15.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(28.dp).clip(CircleShape).cryoBackground(cryoGradient()), contentAlignment = Alignment.Center) {
            Icon(painterResource(if (copied) R.drawable.ic_check else R.drawable.ic_cryo_ticket), stringResource(R.string.cryo_shop_copy_code), Modifier.size(16.dp), tint = CryoGlassColors.Deep)
        }
        AnimatedContent(copied, transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) }, label = "code", contentAlignment = Alignment.Center) { done ->
            Text(
                if (done) stringResource(R.string.generic_copied) else code, maxLines = 1, softWrap = false,
                color = if (done) Good else Color.White, fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = if (done) null else FontFamily.Monospace, fontSize = 12.5.sp, letterSpacing = if (done) 0.sp else 0.3.sp, shadow = null)
            )
        }
    }
}

// ---- o cartão do lado

@Composable
private fun ShopCard(modifier: Modifier, low: Boolean, code: HyokaCode, mine: Boolean, over: Boolean, now: Long, onCloset: () -> Unit, codes: @Composable ColumnScope.() -> Unit) {
    Column(modifier.padding(if (low) 10.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(if (low) 6.dp else 9.dp)) {
        Text(
            stringResource(R.string.cryo_closet_summer), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black, fontSize = if (low) 18.sp else 21.sp, lineHeight = if (low) 22.sp else 26.sp, brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Ice)))
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { code.gives.forEach { Gift(Modifier.weight(1f), it, if (low) 36.dp else 42.dp) } }
        when {
            mine -> CryoButton(modifier = Modifier.fillMaxWidth(), onClick = onCloset) {
                Icon(painterResource(R.drawable.ic_cryo_shirt), null, Modifier.size(18.dp)); Text(stringResource(R.string.cryo_shop_open_closet), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            over -> Text(stringResource(R.string.cryo_shop_over), color = Bad, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
            else -> Countdown(code.until, code.until - now, if (low) 30.dp else 34.dp)
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.24f)).border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.28f), RoundedCornerShape(20.dp)).padding(if (low) 8.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(if (low) 6.dp else 8.dp), content = codes
        )
    }
}

@Composable
private fun Gift(modifier: Modifier, item: HyokaItem, tall: Dp = 42.dp) {
    Row(
        modifier.height(tall).clip(RoundedCornerShape(15.dp)).background(Color.White.copy(alpha = 0.08f)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(15.dp)).padding(5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(tall - 10.dp).clip(RoundedCornerShape(11.dp)).cryoBackground(cryoGradient()), contentAlignment = Alignment.Center) {
            if (item.picture != null) Image(painterResource(item.picture), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            else Icon(painterResource(item.slot.icon), null, Modifier.size(20.dp), tint = CryoGlassColors.Deep)
        }
        Text(
            stringResource(if (item.slot == WearSlot.SKIN) R.string.cryo_shop_skin else item.title), Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium.copy(lineHeight = 14.sp)
        )
    }
}

/** Quanto falta para o código acabar. O prazo é um só no mundo todo; a data aparece no fuso do celular. */
@Composable
private fun Countdown(until: Long, left: Long, tall: Dp) {
    val locale = LocalConfiguration.current.locales[0]
    //mostra o último minuto em que ele ainda vale
    val day = remember(locale) { DateFormat.getDateInstance(DateFormat.LONG, locale).apply { timeZone = TimeZone.getTimeZone("America/Sao_Paulo") }.format(Date(until - 60_000L)) }
    val minutes = (left / 60_000L).coerceAtLeast(0)
    val parts = remember(locale, minutes) { timeLeft(locale, minutes) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            for ((n, unit) in parts) Box(
                Modifier.weight(1f).height(tall).clip(RoundedCornerShape(13.dp)).background(CryoGlassColors.Ice.copy(alpha = 0.14f)).border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.38f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(n, Modifier.alignByBaseline(), color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 22.sp), maxLines = 1)
                    Text(unit, Modifier.alignByBaseline(), color = CryoGlassColors.Frost, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
        Text(stringResource(R.string.cryo_shop_until, day), color = CryoGlassColors.Frost, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Dias, horas e minutos, cada um com o número e a unidade do jeito que o idioma escreve ("30 dias", "23 h"). */
private fun timeLeft(locale: Locale, minutes: Long): List<Pair<String, String>> {
    val format = runCatching { MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT) }.getOrNull()
    return listOf(Triple(minutes / 1440, MeasureUnit.DAY, "d"), Triple(minutes / 60 % 24, MeasureUnit.HOUR, "h"), Triple(minutes % 60, MeasureUnit.MINUTE, "min")).map { (n, unit, plain) ->
        val text = runCatching { format?.format(Measure(n, unit)) }.getOrNull().orEmpty()
        val (digits, rest) = text.partition { it.isDigit() }
        if (digits.isEmpty() || rest.isBlank()) "$n" to plain else digits to rest.trim { it.isWhitespace() || it == '\u00A0' || it == '\u202F' || it == '.' }
    }
}

@Composable
private fun ColumnScope.CodeBox(low: Boolean, typed: String, write: (String) -> Unit, asking: Boolean, answer: Redeemed?, redeem: () -> Unit) {
    //o título vira a resposta: assim nada pula de lugar
    AnimatedContent(answer, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(100)) }, label = "answer") { said ->
        Row(Modifier.fillMaxWidth().heightIn(min = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            val color = when (said) { null -> Color.White; Redeemed.MINE -> Good; else -> Bad }
            Icon(painterResource(R.drawable.ic_cryo_ticket), null, Modifier.size(17.dp), tint = if (said == null) CryoGlassColors.Ice else color)
            Text(stringResource(said?.says ?: R.string.cryo_shop_code), Modifier.weight(1f), color = color, fontWeight = FontWeight.Bold, style = if (said == null) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium, maxLines = 3)
        }
    }
    val shape = RoundedCornerShape(50)
    val ready = typed.isNotBlank() && !asking
    Box { Box(
        Modifier.fillMaxWidth().height(if (low) 38.dp else 40.dp).clip(shape).background(Color.Black.copy(alpha = 0.28f)).border(1.2.dp, CryoGlassColors.Ice.copy(alpha = 0.55f), shape).padding(start = 16.dp, end = if (low) 44.dp else 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val style = TextStyle(color = Color.White, fontSize = 13.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        if (typed.isEmpty()) Text(stringResource(R.string.cryo_shop_code_hint), maxLines = 1, overflow = TextOverflow.Ellipsis, color = CryoGlassColors.Frost.copy(alpha = 0.55f), style = MaterialTheme.typography.bodyMedium)
        BasicTextField(
            typed, { write(it.take(40).uppercase(Locale.ROOT)) }, Modifier.fillMaxWidth(), enabled = !asking, singleLine = true, textStyle = style, cursorBrush = SolidColor(CryoGlassColors.Ice),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { redeem() })
        )
    }
        if (low) Box(
            Modifier.align(Alignment.CenterEnd).padding(4.dp).size(30.dp).graphicsLayer { alpha = if (ready || asking) 1f else 0.5f }.clip(CircleShape).cryoBackground(cryoGradient()).clickable(enabled = ready, onClick = redeem),
            contentAlignment = Alignment.Center
        ) {
            if (asking) CircularProgressIndicator(Modifier.size(16.dp), color = CryoGlassColors.Deep, strokeWidth = 2.2.dp)
            else Icon(painterResource(R.drawable.ic_check), stringResource(R.string.cryo_shop_redeem), Modifier.size(18.dp), tint = CryoGlassColors.Deep)
        }
    }
    if (!low) Row(
        Modifier.fillMaxWidth().height(38.dp).graphicsLayer { alpha = if (ready || asking) 1f else 0.5f }.clip(shape).cryoBackground(cryoGradient()).border(1.4.dp, Color.White.copy(alpha = 0.6f), shape).clickable(enabled = ready, onClick = redeem),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        if (asking) CircularProgressIndicator(Modifier.size(18.dp), color = CryoGlassColors.Deep, strokeWidth = 2.4.dp)
        Text(stringResource(R.string.cryo_shop_redeem), color = CryoGlassColors.Deep, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge.copy(shadow = null), maxLines = 1)
    }
}

// ---- deu certo

/** A skin aparece grande, com confete de gelo. */
@Composable
private fun Prize(code: HyokaCode, onClose: () -> Unit, onCloset: () -> Unit) {
    BackHandler(onBack = onClose)
    val pop = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(0.52f, Spring.StiffnessMediumLow)) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.76f)).clickable(remember { MutableInteractionSource() }, null, onClick = onClose), contentAlignment = Alignment.Center) {
        Confetti()
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            val picture = minOf(maxHeight - 40.dp, 380.dp, (maxWidth - 338.dp) * (4f / 3f) + 28.dp).coerceAtLeast(150.dp)
            Row(
                Modifier
                    .padding(20.dp)
                    .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                    .cryoGlass(shape = RoundedCornerShape(28.dp), cornerRadius = 28.dp, opaque = true)
                    .clickable(remember { MutableInteractionSource() }, null) {}
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                val shape = RoundedCornerShape(20.dp)
                code.gives.firstNotNullOfOrNull { it.picture }?.let {
                    Image(painterResource(it), null, Modifier.height(picture - 28.dp).aspectRatio(3f / 4f).clip(shape).border(2.dp, Brush.verticalGradient(listOf(Color.White, CryoGlassColors.Ice)), shape), contentScale = ContentScale.Crop)
                }
                Column(Modifier.width(250.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.cryo_shop_won), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black, brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Ice))))
                    Text(stringResource(R.string.cryo_closet_summer), color = CryoGlassColors.Frost, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { code.gives.forEach { Gift(Modifier.weight(1f), it) } }
                    if (code.gives.any { !it.ready }) Text(stringResource(R.string.cryo_closet_soon), color = CryoGlassColors.Ice, style = MaterialTheme.typography.labelMedium)
                    CryoButton(modifier = Modifier.fillMaxWidth(), onClick = onCloset) {
                        Icon(painterResource(R.drawable.ic_cryo_shirt), null, Modifier.size(18.dp)); Text(stringResource(R.string.cryo_shop_open_closet), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private class Flake(random: Random) {
    val x = random.nextFloat(); val start = random.nextFloat() * 0.35f; val speed = 0.75f + random.nextFloat() * 0.7f; val sway = 0.02f + random.nextFloat() * 0.05f
    val turn = (random.nextFloat() - 0.5f) * 900f; val size = 5f + random.nextFloat() * 8f; val kind = random.nextInt(3); val color = random.nextInt(4); val phase = random.nextFloat() * 6.28f
}

@Composable
private fun Confetti() {
    val fall = remember { Animatable(0f) }
    LaunchedEffect(Unit) { fall.animateTo(1f, tween(3600, easing = LinearEasing)) }
    val flakes = remember { Random(System.nanoTime()).let { r -> List(70) { Flake(r) } } }
    val colors = listOf(Color.White, CryoGlassColors.Ice, CryoGlassColors.Aurora, Color(0xFFFFC857))
    Spacer(Modifier.fillMaxSize().clipToBounds().drawBehind {
        val t = fall.value; if (t >= 1f) return@drawBehind
        for (f in flakes) {
            val p = ((t - f.start * 0.5f) * f.speed * 1.6f); if (p <= 0f || p > 1.1f) continue
            val at = Offset((f.x + f.sway * sin(p * 9f + f.phase)) * size.width, (p * 1.15f - 0.08f) * size.height); val s = f.size.dp.toPx(); val color = colors[f.color].copy(alpha = ((1.1f - p) * 3f).coerceIn(0f, 1f))
            rotate(f.turn * p, at) {
                when (f.kind) {
                    0 -> drawRoundRect(color, at - Offset(s / 2, s / 4), Size(s, s / 2), CornerRadius(s / 4))
                    1 -> drawCircle(color, s * 0.36f, at)
                    else -> for (k in 0..2) { val a = k * PI.toFloat() / 3f; val d = Offset(cos(a), sin(a)) * (s * 0.55f); drawLine(color, at - d, at + d, s * 0.16f, androidx.compose.ui.graphics.StrokeCap.Round) }
                }
            }
        }
    })
}
