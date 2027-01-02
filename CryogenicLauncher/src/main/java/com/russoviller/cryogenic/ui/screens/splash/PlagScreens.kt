package com.russoviller.cryogenic.ui.screens.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.russoviller.cryogenic.components.InstallableItem
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/* Telas do Plag Launcher: boas-vindas e preparo, no visual do Plag original. */

private fun DrawScope.plagLandscape() {
    val w = size.width
    val h = size.height
    val r = Random(7)
    val b = h / 48f
    drawRect(Brush.verticalGradient(listOf(Color(0xFF414859), Color(0xFF8B94A6), Color(0xFFB9BDC4), Color(0xFF2A3238), Color(0xFF0B1210))))
    repeat(70) { drawOval(Color(0x2AFFFFFF), Offset(r.nextFloat() * w, r.nextFloat() * h * 0.35f), Size(w * 0.11f, h * 0.07f)) }
    var x = 0f
    while (x < w) {
        val edge = abs(x / w - 0.5f) * 2f
        var y = h * (0.66f - 0.32f * edge * edge) + r.nextInt(-3, 4) * b
        while (y < h * 0.69f) {
            val v = r.nextInt(40, 70)
            drawRect(Color(v, v + 9, v + 11), Offset(x, y), Size(b + 1f, b + 1f))
            y += b
        }
        x += b
    }
    repeat(450) {
        val v = r.nextInt(55, 125)
        drawRect(Color(v, v + 5, v + 8), Offset(r.nextFloat() * w * 0.25f, r.nextFloat() * h * 0.33f), Size(b * 1.6f, b * 1.6f))
    }
    repeat(90) { drawRect(Color(0x1EFFFFFF), Offset(r.nextFloat() * w, h * 0.71f + r.nextFloat() * h * 0.29f), Size(b * 3f, b * 0.25f)) }
    drawRect(Color(0x26000000))
}

private fun DrawScope.road(path: Path, k: Float, phase: Float) {
    drawPath(path, Color(0xFFEDEDED), style = Stroke(94f * k))
    drawPath(path, Color(0xFF0D0D0D), style = Stroke(86f * k))
    val dash = PathEffect.dashPathEffect(floatArrayOf(52f * k, 58f * k), phase * 110f * k)
    drawPath(path, Color(0xFFBDBDBD), style = Stroke(21f * k, cap = StrokeCap.Round, pathEffect = dash))
}

private fun DrawScope.roads(phase: Float) {
    val a = size.width / 2400f
    val c = size.height / 1080f
    road(Path().apply { moveTo(192f * a, 0f); lineTo(192f * a, 220f * c); quadraticTo(192f * a, 281f * c, 120f * a, 281f * c); lineTo(0f, 281f * c) }, c, phase)
    road(Path().apply { moveTo(96f * a, size.height); lineTo(96f * a, 885f * c); cubicTo(96f * a, 742f * c, 336f * a, 742f * c, 336f * a, 885f * c); lineTo(336f * a, size.height) }, c, phase)
    road(Path().apply { moveTo(2063f * a, 0f); lineTo(2063f * a, 105f * c); cubicTo(2063f * a, 250f * c, 2303f * a, 250f * c, 2303f * a, 105f * c); lineTo(2303f * a, 0f) }, c, phase)
    road(Path().apply { moveTo(size.width, 821f * c); lineTo(2268f * a, 821f * c); quadraticTo(2207f * a, 821f * c, 2207f * a, 885f * c); lineTo(2207f * a, size.height) }, c, phase)
}

/** O boneco do P, acenando. */
private fun DrawScope.plagGuy(wave: Float) {
    val s = size.height / 1080f
    val ox = size.width * 0.43f - 1064f * s
    fun box(color: Color, x0: Float, y0: Float, x1: Float, y1: Float) =
        drawRect(color, Offset(ox + x0 * s, y0 * s), Size((x1 - x0) * s, (y1 - y0) * s))
    val dark = Color(0xFF121212)
    val white = Color(0xFFF2F2F2)
    val gray = Color(0xFF4A4A4A)
    rotate(36f + wave, Offset(ox + 945f * s, 560f * s)) {
        box(dark, 760f, 518f, 950f, 602f)
        box(white, 700f, 518f, 762f, 602f)
    }
    box(dark, 937f, 344f, 1108f, 388f)
    box(white, 937f, 386f, 1107f, 514f)
    box(dark, 979f, 428f, 1000f, 471f)
    box(dark, 1043f, 428f, 1064f, 471f)
    box(gray, 1000f, 471f, 1043f, 492f)
    box(dark, 938f, 513f, 1191f, 767f)
    box(white, 1106f, 703f, 1191f, 766f)
    box(white, 980f, 576f, 1001f, 703f)
    box(white, 1000f, 576f, 1044f, 597f)
    box(white, 1043f, 596f, 1065f, 640f)
    box(white, 1000f, 639f, 1044f, 661f)
    box(gray, 938f, 766f, 1106f, 978f)
    box(white, 938f, 977f, 1106f, 1019f)
}

@Composable
private fun PlagButton(text: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (enabled) Color(0xFFEDEDED) else Color(0x33FFFFFF))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 34.dp, vertical = 14.dp)
    ) {
        Text(text, color = if (enabled) Color.Black else Color(0x88FFFFFF), fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun PlagWelcome(canStart: Boolean, onStart: () -> Unit, terms: @Composable (Modifier) -> Unit) {
    val loop = rememberInfiniteTransition(label = "plag")
    val wave by loop.animateFloat(-7f, 7f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "wave")
    val phase by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "road")
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Canvas(Modifier.fillMaxSize()) { plagLandscape() }
        Canvas(Modifier.fillMaxSize()) {
            roads(phase)
            plagGuy(wave)
        }
        Column(Modifier.align(Alignment.CenterStart).padding(start = 30.dp)) {
            Text("BEM-VINDO!", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black)
            Text("Plag Launcher", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("Venha e experimente algo novo.", color = Color(0xFFE0E0E0), fontSize = 12.sp)
        }
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 14.dp).fillMaxWidth(0.42f).fillMaxHeight(0.95f)
                .clip(RoundedCornerShape(20.dp)).background(Color(0xEB101010)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Bem-vindo ao Plag Launcher, um launcher de terceiros de Minecraft: Java Edition projetado para dispositivos Android.\nBaseado no PojavLauncher, ele oferece uma experiência moderna de lançamento e gerenciamento de jogos.",
                color = Color(0xFFBDBDBD), fontSize = 11.sp, lineHeight = 15.sp
            )
            terms(Modifier.fillMaxWidth().weight(1f))
            PlagButton("Começar", canStart, Modifier.align(Alignment.End), onStart)
        }
    }
}

/** Preparo dos arquivos em tubos que enchem. */
@Composable
internal fun PlagSetup(items: List<InstallableItem>, onInstall: () -> Unit) {
    val setup = remember(items) { SetupState(items) }
    LaunchedEffect(setup) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            setup.step(((now - last) / 1e9f).coerceIn(0f, 0.05f))
            last = now
        }
    }
    val states = items.map { it.state.collectAsStateWithLifecycle().value }
    var asked by remember { mutableStateOf(false) }
    val shown = items.indices.filter { states[it] != InstallableItem.State.NOT_EXISTS }
    val done = shown.count { states[it] == InstallableItem.State.FINISHED }
    val ready = shown.isNotEmpty() && done == shown.size
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Canvas(Modifier.fillMaxSize()) { plagLandscape() }
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                "Preparando o Launcher  •  $done de ${shown.size}",
                color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Row(
                Modifier.weight(1f).fillMaxWidth().padding(vertical = 10.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                shown.forEach { i ->
                    Column(Modifier.width(76.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(Modifier.width(48.dp).weight(1f)) {
                            val tube = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(size.width / 2f))) }
                            val level = setup.level[i].floatValue
                            val top = size.height * (1f - level)
                            drawPath(tube, Color(0xB3000000))
                            clipPath(tube) {
                                val liquid = Path().apply {
                                    moveTo(0f, size.height)
                                    var x = 0f
                                    while (x <= size.width + 4f) {
                                        lineTo(x, top + sin(x / size.width * 6.28f + setup.time * 4f + i) * 4.dp.toPx() * (1f - level))
                                        x += 4f
                                    }
                                    lineTo(size.width, size.height)
                                    close()
                                }
                                drawPath(liquid, Brush.verticalGradient(listOf(Color.White, Color(0xFF777777), Color(0xFF2B2B2B))))
                                repeat(7) { n ->
                                    val y = size.height - ((setup.time * (0.08f + n * 0.015f) + n * 0.17f + i * 0.09f) % 1f) * (size.height - top)
                                    drawCircle(Color(0x99FFFFFF), (2 + n % 3).dp.toPx(), Offset(size.width * (0.2f + (n * 37 % 60) / 100f), y))
                                }
                            }
                            drawPath(tube, Color(0xFFE6E6E6), style = Stroke(2.dp.toPx()))
                        }
                        Text(items[i].name, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            when {
                                states[i] == InstallableItem.State.FINISHED -> "Pronto ✓"
                                asked -> "Desempacotando..."
                                else -> "Aguardando"
                            },
                            color = Color(0xFFBDBDBD), fontSize = 9.sp, maxLines = 1
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "O Launcher está extraindo esses arquivos.\nAssim que terminar, ele entrará automaticamente na tela principal. Aguarde pacientemente.",
                    color = Color(0xFFBDBDBD), fontSize = 10.sp, modifier = Modifier.weight(1f)
                )
                PlagButton("Instalar", !asked && !ready, Modifier) {
                    asked = true
                    onInstall()
                }
            }
        }
    }
}
