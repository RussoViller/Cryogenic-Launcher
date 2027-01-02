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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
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
import com.russoviller.cryogenic.assistant.closet.HyokaEvents
import com.russoviller.cryogenic.assistant.closet.HyokaItem
import com.russoviller.cryogenic.assistant.closet.HyokaPacks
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
import java.text.NumberFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * A loja da Hyoka: uma aba inteira por cima da sala, com toldo, vitrine e música. A loja em si é o lado esquerdo: por enquanto só o evento
 * de agora, com os detalhes dele em cima do banner. O lado direito é só para usar códigos. Os CryoCoins entram numa versão futura.
 */

private val AwningHeight = 46.dp
/** largura por altura do banner */
private const val BANNER = 1672f / 941f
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
    //a contagem usa a hora dos servidores e o prazo que está no GitHub assim que eles chegam, e anda de segundo em segundo
    var now by remember { mutableLongStateOf(TrueTime.known ?: System.currentTimeMillis()) }
    LaunchedEffect(Unit) { launch { TrueTime.ask() }; while (true) { HyokaEvents.refresh(); delay(5 * 60_000L) } }
    LaunchedEffect(Unit) { while (true) { now = TrueTime.known ?: System.currentTimeMillis(); delay(1_000L - now % 1_000L + 5L) } }
    val ends = HyokaEvents.ends(code)
    val over = now >= ends || HyokaEvents.closed(code)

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
            //numa tela baixa tudo fica mais juntinho, para caber sem rolar
            val low = tall < 300.dp
            val info = if (low) 66.dp else 86.dp; val gap = if (low) 6.dp else 10.dp
            val event: @Composable (Modifier) -> Unit = { m -> EventDetails(m, low, code, over, ends, now) }
            val codes: @Composable (Modifier) -> Unit = { m -> CodePanel(m, low, typed, { typed = it; answer = null }, asking, answer, redeem) }
            if (wide > tall * 1.45f) {
                //o banner inteiro, sem cortar nada, o maior que couber com os detalhes em cima
                val banner = minOf((wide - 14.dp) * 0.66f, (tall - info - gap) * BANNER)
                Row(Modifier.height(info + gap + banner / BANNER), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.width(banner), verticalArrangement = Arrangement.spacedBy(gap)) {
                        event(Modifier.fillMaxWidth().height(info))
                        Banner(Modifier.fillMaxWidth(), code, mine, over, onCloset)
                    }
                    codes(Modifier.widthIn(max = 370.dp).fillMaxSize())
                }
            } else {
                val scroll = rememberScrollState()
                LaunchedEffect(answer) { if (answer != null) { delay(180); scroll.animateScrollTo(scroll.maxValue) } }
                Column(Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    event(Modifier.fillMaxWidth().height(info))
                    Banner(Modifier.fillMaxWidth(), code, mine, over, onCloset)
                    codes(Modifier.fillMaxWidth().height(290.dp))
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
private fun Banner(modifier: Modifier, code: HyokaCode, mine: Boolean, over: Boolean, onCloset: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    //um brilho passa pela vitrine quando a loja abre
    val shine = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(500); shine.animateTo(1f, tween(1300, easing = FastOutSlowInEasing)) }
    BoxWithConstraints(
        modifier
            .aspectRatio(BANNER)
            .cryoGlow(24.dp, selected = true, strength = 0.9f, maxSpread = 10.dp)
            .clip(shape)
            .border(2.dp, Brush.linearGradient(listOf(Color.White, CryoGlassColors.Ice, CryoGlassColors.Aurora, Color.White.copy(alpha = 0.8f))), shape)
    ) {
        Image(
            painterResource(summerBanner()), stringResource(R.string.cryo_closet_summer), contentScale = ContentScale.Crop,
            //acabou: a vitrine fica apagada
            colorFilter = if (over) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.18f) }) else null, alpha = if (over) 0.55f else 1f,
            modifier = Modifier.fillMaxSize().drawWithContent {
                drawContent()
                val t = shine.value
                if (t > 0f && t < 1f && !over) {
                    val w = size.width * 0.34f; val x = -w + (size.width + w * 2) * t
                    rotate(18f) { drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.42f), Color.Transparent), x - w / 2, x + w / 2), Offset(x - w / 2, -size.height), Size(w, size.height * 3), blendMode = BlendMode.Plus) }
                }
            }
        )
        Tag(Modifier.align(Alignment.TopStart).padding(if (maxHeight < 230.dp) 9.dp else 12.dp), stringResource(if (mine) R.string.cryo_shop_won else R.string.cryo_shop_exclusive))
        val corner = Modifier.align(Alignment.BottomEnd).padding(end = maxWidth * 0.045f, bottom = maxHeight * 0.055f)
        if (mine) Row(
            corner.height(38.dp).clip(RoundedCornerShape(50)).cryoBackground(cryoGradient()).border(1.6.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(50)).clickable(onClick = onCloset).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(painterResource(R.drawable.ic_cryo_shirt), null, Modifier.size(17.dp), tint = CryoGlassColors.Deep)
            Text(stringResource(R.string.cryo_shop_open_closet), maxLines = 1, color = CryoGlassColors.Deep, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge.copy(shadow = null))
        } else if (!over) CodeButton(corner, code.text, maxWidth * 0.48f)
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

// ---- os detalhes do evento, em cima do banner

/** Em cima: o nome do evento e o que ele dá. Embaixo: quanto falta, e até quando vale. */
@Composable
private fun EventDetails(modifier: Modifier, low: Boolean, code: HyokaCode, over: Boolean, ends: Long, now: Long) {
    Column(
        modifier.cryoGlass(shape = RoundedCornerShape(22.dp), cornerRadius = 22.dp, opaque = true).padding(horizontal = if (low) 11.dp else 14.dp, vertical = if (low) 5.dp else 8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (low) 5.dp else 7.dp)) {
            Text(
                stringResource(R.string.cryo_closet_summer), maxLines = 1, softWrap = false,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black, fontSize = if (low) 16.sp else 20.sp, lineHeight = if (low) 20.sp else 24.sp, brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Ice)))
            )
            //o nome do evento aparece sempre inteiro; os presentes dividem o resto da linha, encostados na direita
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(if (low) 5.dp else 7.dp, Alignment.End)) { code.gives.forEach { Gift(Modifier.weight(1f, fill = false), it, if (low) 23.dp else 28.dp) } }
        }
        Countdown(Modifier.fillMaxWidth(), low, over, ends, ends - now)
    }
}

@Composable
private fun Tag(modifier: Modifier, text: String) {
    Row(
        modifier.height(25.dp).clip(RoundedCornerShape(50)).cryoBackground(cryoGradient()).border(1.2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(50)).padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { Text(text, maxLines = 1, color = CryoGlassColors.Deep, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium.copy(shadow = null)) }
}

@Composable
private fun Gift(modifier: Modifier, item: HyokaItem, tall: Dp = 42.dp) {
    val corner = tall * 0.36f; val inner = if (tall < 40.dp) 3.dp else 5.dp
    Row(
        modifier.height(tall).clip(RoundedCornerShape(corner)).background(Color.White.copy(alpha = 0.08f)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(corner)).padding(inner),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (tall < 40.dp) 6.dp else 8.dp)
    ) {
        Box(Modifier.size(tall - inner * 2).clip(RoundedCornerShape(corner - inner)).cryoBackground(cryoGradient()), contentAlignment = Alignment.Center) {
            if (item.picture != null) Image(painterResource(item.picture), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            else Icon(painterResource(item.slot.icon), null, Modifier.size(tall * 0.48f), tint = CryoGlassColors.Deep)
        }
        Text(
            stringResource(if (item.slot == WearSlot.SKIN) R.string.cryo_shop_skin else item.title), if (tall < 40.dp) Modifier.weight(1f, fill = false).padding(end = 7.dp) else Modifier.weight(1f), maxLines = if (tall < 40.dp) 1 else 2, overflow = TextOverflow.Ellipsis,
            color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium.copy(fontSize = if (tall < 40.dp) 9.5.sp else 12.sp, lineHeight = if (tall < 40.dp) 12.sp else 14.sp)
        )
    }
}

/** Quanto falta para o código acabar, andando de segundo em segundo. O prazo é um só no mundo todo. */
@Composable
private fun Countdown(modifier: Modifier, low: Boolean, over: Boolean, ends: Long, left: Long) {
    val locale = LocalConfiguration.current.locales[0]
    //mostra o último dia em que ele ainda vale
    val day = remember(locale, ends) { DateFormat.getDateInstance(DateFormat.LONG, locale).apply { timeZone = TimeZone.getTimeZone("America/Sao_Paulo") }.format(Date(ends - 60_000L)) }
    val seconds = (left / 1_000L).coerceAtLeast(0)
    val shape = RoundedCornerShape(if (low) 11.dp else 13.dp); val tall = if (low) 28.dp else 34.dp
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (low) 7.dp else 10.dp)) {
        if (over) Box(Modifier.weight(1f).height(tall).clip(shape).background(Bad.copy(alpha = 0.16f)).border(1.dp, Bad.copy(alpha = 0.6f), shape), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.cryo_shop_event_over), color = Bad, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        } else Row(Modifier.weight(if (low) 1.5f else 1.45f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val number = MaterialTheme.typography.titleMedium.copy(fontSize = if (low) 14.sp else 17.sp, lineHeight = if (low) 18.sp else 21.sp, fontFeatureSettings = "tnum")
            val word = MaterialTheme.typography.labelSmall.copy(fontSize = if (low) 8.5.sp else 9.5.sp)
            for ((i, part) in timeLeft(locale, seconds).withIndex()) Box(
                Modifier.weight(if (i == 0) 1.25f else 1f).height(tall).clip(shape).background(CryoGlassColors.Ice.copy(alpha = if (i == 3) 0.24f else 0.14f)).border(1.dp, CryoGlassColors.Ice.copy(alpha = if (i == 3) 0.7f else 0.38f), shape),
                contentAlignment = Alignment.Center
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    AnimatedContent(part.first, Modifier.alignByBaseline(), transitionSpec = { (slideInVertically(tween(220)) { -it / 2 } + fadeIn(tween(220))) togetherWith (slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(140))) }, label = "time") { n ->
                        Text(n, color = Color.White, fontWeight = FontWeight.Black, style = number, maxLines = 1, softWrap = false)
                    }
                    Text(part.second, Modifier.alignByBaseline(), color = CryoGlassColors.Frost, style = word, maxLines = 1, softWrap = false)
                }
            }
        }
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            //a luzinha pisca junto com os segundos: a contagem está viva
            val beat by animateFloatAsState(if (over || seconds % 2L == 0L) 1f else 0.25f, tween(420), label = "beat")
            Spacer(Modifier.size(6.dp).graphicsLayer { alpha = beat }.clip(CircleShape).background(if (over) Bad else Good))
            Text(
                stringResource(R.string.cryo_shop_until, day), color = CryoGlassColors.Frost, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = if (low) 9.sp else 10.sp, lineHeight = if (low) 11.sp else 13.sp)
            )
        }
    }
}

/** Dias, horas, minutos e segundos, cada um com o número e a unidade do jeito que o idioma escreve ("30 dias", "23 h"). */
private fun timeLeft(locale: Locale, seconds: Long): List<Pair<String, String>> {
    val format = runCatching { MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT) }.getOrNull()
    val digits = NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = false }
    return listOf(Triple(seconds / 86_400L, MeasureUnit.DAY, "d"), Triple(seconds / 3_600L % 24L, MeasureUnit.HOUR, "h"), Triple(seconds / 60L % 60L, MeasureUnit.MINUTE, "min"), Triple(seconds % 60L, MeasureUnit.SECOND, "s")).mapIndexed { i, (n, unit, plain) ->
        val rest = runCatching { format?.format(Measure(n, unit)) }.getOrNull().orEmpty().filterNot { it.isDigit() }.trim { it.isWhitespace() || it == '\u00A0' || it == '\u202F' || it == '.' }
        digits.apply { minimumIntegerDigits = if (i == 0) 1 else 2 }.format(n) to rest.ifBlank { plain }
    }
}

// ---- o lado direito: só usar um código

@Composable
private fun CodePanel(modifier: Modifier, low: Boolean, typed: String, write: (String) -> Unit, asking: Boolean, answer: Redeemed?, redeem: () -> Unit) {
    Column(
        modifier.cryoGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp, opaque = true).padding(horizontal = if (low) 16.dp else 20.dp, vertical = if (low) 10.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (low) 8.dp else 12.dp, Alignment.CenterVertically)
    ) {
        //o mesmo espaço da resposta, lá embaixo: o resto fica bem no meio
        if (!low) Spacer(Modifier.height(18.dp))
        val badge = if (low) 46.dp else 64.dp
        Box(
            Modifier.size(badge).cryoGlow(badge / 2, selected = true, strength = 0.7f, maxSpread = 8.dp).clip(CircleShape).cryoBackground(cryoGradient()).border(1.6.dp, Color.White.copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(painterResource(R.drawable.ic_cryo_ticket), null, Modifier.size(badge * 0.5f), tint = CryoGlassColors.Deep) }
        Text(
            stringResource(R.string.cryo_shop_code), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black, fontSize = if (low) 17.sp else 21.sp, lineHeight = if (low) 21.sp else 26.sp, brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Ice)))
        )
        val shape = RoundedCornerShape(50)
        val ready = typed.isNotBlank() && !asking
        val edge = when (answer) { null -> CryoGlassColors.Ice.copy(alpha = 0.55f); Redeemed.MINE -> Good; else -> Bad }
        Box(
            Modifier.fillMaxWidth().height(if (low) 40.dp else 46.dp).clip(shape).background(Color.Black.copy(alpha = 0.30f)).border(1.4.dp, edge, shape).padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            val style = TextStyle(color = Color.White, fontSize = if (low) 13.sp else 14.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            if (typed.isEmpty()) Text(stringResource(R.string.cryo_shop_code_hint), maxLines = 1, overflow = TextOverflow.Ellipsis, color = CryoGlassColors.Frost.copy(alpha = 0.55f), style = MaterialTheme.typography.bodyMedium)
            BasicTextField(
                typed, { write(it.take(40).uppercase(Locale.ROOT)) }, Modifier.fillMaxWidth(), enabled = !asking, singleLine = true, textStyle = style, cursorBrush = SolidColor(CryoGlassColors.Ice),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { redeem() })
            )
        }
        Row(
            Modifier.fillMaxWidth().height(if (low) 38.dp else 44.dp).graphicsLayer { alpha = if (ready || asking) 1f else 0.5f }.clip(shape).cryoBackground(cryoGradient()).border(1.4.dp, Color.White.copy(alpha = 0.6f), shape).clickable(enabled = ready, onClick = redeem),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            if (asking) CircularProgressIndicator(Modifier.size(18.dp), color = CryoGlassColors.Deep, strokeWidth = 2.4.dp)
            Text(stringResource(R.string.cryo_shop_redeem), color = CryoGlassColors.Deep, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge.copy(shadow = null, fontSize = if (low) 13.sp else 15.sp), maxLines = 1)
        }
        //o lugar da resposta já fica guardado: nada pula quando ela chega
        Box(Modifier.fillMaxWidth().height(if (low) 28.dp else 34.dp), contentAlignment = Alignment.TopCenter) {
            androidx.compose.animation.AnimatedVisibility(answer != null, enter = fadeIn(tween(160)), exit = fadeOut(tween(100))) {
                var last by remember { mutableStateOf(answer) }
                answer?.let { last = it }
                last?.let { Text(stringResource(it.says), color = if (it == Redeemed.MINE) Good else Bad, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium.copy(lineHeight = 15.sp)) }
            }
        }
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
                    PackProgress(code)
                    CryoButton(modifier = Modifier.fillMaxWidth(), onClick = onCloset) {
                        Icon(painterResource(R.drawable.ic_cryo_shirt), null, Modifier.size(18.dp)); Text(stringResource(R.string.cryo_shop_open_closet), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** A skin não vem no Launcher: aqui aparece quanto dela já foi baixado. */
@Composable
private fun PackProgress(code: HyokaCode) {
    val context = LocalContext.current; val state = HyokaPacks.state(code)
    if (state == HyokaPacks.State.Here) return
    val getting = state as? HyokaPacks.State.Getting
    Column(Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null, enabled = getting == null) { HyokaCloset.get(context, code) }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(if (getting != null) stringResource(R.string.cryo_closet_getting, (getting.progress * 100).toInt()) else stringResource(R.string.cryo_closet_retry), color = if (getting != null) CryoGlassColors.Ice else Bad, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
        if (getting != null) LinearProgressIndicator(progress = { getting.progress }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)), color = CryoGlassColors.Ice, trackColor = Color.White.copy(alpha = 0.15f), drawStopIndicator = {})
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
