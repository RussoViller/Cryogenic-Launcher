package com.russoviller.cryogenic.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.utils.device.CryoUsageMonitor
import com.russoviller.cryogenic.utils.device.rememberGpuReading
import com.russoviller.cryogenic.utils.device.rememberUsagePercent
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Altura do menu do jogo; tudo dentro dele é medido a partir dela. */
internal val DockHeight = 206.dp
private val DockCorner = 34.dp
private val DockPadding = 11.dp
private val HubCorner = DockCorner - DockPadding
private val DotsHeight = 12.dp
private val CellIcon = 46.dp

private val IntroEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** Parte [start]..[end] do progresso de abertura, normalizada para 0..1. */
private fun introStage(p: Float, start: Float, end: Float): Float = ((p - start) / (end - start)).coerceIn(0f, 1f)

/** Sobe e desce dentro de [start]..[end] (0 nas pontas, 1 no meio). */
private fun introBell(p: Float, start: Float, end: Float): Float {
    val t = introStage(p, start, end)
    return if (t <= 0f || t >= 1f) 0f else sin(t * PI.toFloat())
}

/** Saída com pequeno exagero no fim (efeito de "encaixe"). */
private fun backOut(t: Float, overshoot: Float = 1.70158f): Float {
    if (t <= 0f) return 0f
    if (t >= 1f) return 1f
    val u = t - 1f
    return 1f + (overshoot + 1f) * u * u * u + overshoot * u * u
}

/** Floco de neve de seis pontas, centrado na origem. */
internal fun cryoSnowflakePath(radius: Float): Path = Path().apply {
    for (arm in 0 until 6) {
        val a = arm * PI.toFloat() / 3f
        fun at(along: Float, side: Float) = Offset(
            (cos(a) * along - sin(a) * side) * radius,
            (sin(a) * along + cos(a) * side) * radius
        )
        at(0.16f, 0f).let { moveTo(it.x, it.y) }
        at(0.74f, 0f).let { lineTo(it.x, it.y) }
        for ((from, len) in listOf(0.36f to 0.13f, 0.54f to 0.12f)) {
            at(from + len, -len).let { moveTo(it.x, it.y) }
            at(from, 0f).let { lineTo(it.x, it.y) }
            at(from + len, len).let { lineTo(it.x, it.y) }
        }
    }
}

/**
 * O menu do jogo: um painel de cantos redondos com o centro de comando no meio (relógio, bateria, uso da CPU e da GPU,
 * CryoMods e saída) e uma asa de botões de cada lado.
 */
@Composable
internal fun XModeDock(
    intro: () -> Float,
    topLabel: String,
    onTopAction: () -> Unit,
    leftButtons: List<XModeButton>,
    rightButtons: List<XModeButton>,
    rightPageButtons: List<XModeButton>,
    centerButton: XModeButton?,
    modeLabel: String,
    onOpen: (XModeButton, Boolean) -> Unit
) {
    val rise = with(LocalDensity.current) { 46.dp.toPx() }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(DockHeight)
            .graphicsLayer {
                //abre do centro para os lados e sobe, com um leve "respiro" no fim
                val p = intro()
                val t = IntroEase.transform(introStage(p, 0f, 0.55f))
                alpha = introStage(p, 0f, 0.28f)
                scaleX = 0.62f + 0.38f * backOut(introStage(p, 0.04f, 0.6f), 1.1f)
                scaleY = 0.72f + 0.28f * t
                translationY = (1f - t) * rise
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = {}
            )
    ) {
        val hubWidth = (maxWidth * 0.335f).coerceIn(228.dp, 292.dp)
        DockShell(intro)
        Row(
            modifier = Modifier.fillMaxSize().padding(DockPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DockWing(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                buttons = leftButtons,
                onOpen = { onOpen(it, true) },
                intro = intro,
                left = true
            )
            DockHub(
                modifier = Modifier
                    .width(hubWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val t = IntroEase.transform(introStage(intro(), 0.22f, 0.7f))
                        alpha = t
                        scaleX = 0.9f + 0.1f * t
                        scaleY = 0.9f + 0.1f * t
                    },
                modeLabel = modeLabel,
                exitLabel = topLabel,
                onExit = onTopAction,
                centerButton = centerButton,
                onOpenCenter = { centerButton?.let { onOpen(it, true) } }
            )
            DockWing(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                buttons = rightButtons + rightPageButtons,
                onOpen = { onOpen(it, false) },
                intro = intro,
                left = false
            )
        }
    }
}

/** O corpo do painel. A arte fixa é gravada uma vez numa camada; a cada quadro só entram as luzes. */
@Composable
private fun DockShell(intro: () -> Float) {
    val liquid = CryoLiquid.on
    val ice = CryoGlassColors.Ice
    val aurora = CryoGlassColors.Aurora
    val navy = CryoGlassColors.Navy
    val deep = CryoGlassColors.Deep
    val sweep = rememberInfiniteTransition(label = "dock").animateFloat(
        initialValue = -0.15f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "sweep"
    )
    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer()
            .drawWithCache {
                val radius = CornerRadius(DockCorner.toPx())
                val shell = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, radius)) }
                val rim = 1.4.dp.toPx()
                val edge = RoundRect(rim / 2f, rim / 2f, size.width - rim / 2f, size.height - rim / 2f, CornerRadius(DockCorner.toPx() - rim / 2f))
                val rimPath = Path().apply { addRoundRect(edge) }
                val art = obtainGraphicsLayer()
                art.record {
                    drawPath(
                        shell,
                        if (liquid) Brush.verticalGradient(listOf(lerp(navy, Color.White, 0.22f).copy(alpha = 0.80f), navy.copy(alpha = 0.84f), deep.copy(alpha = 0.92f)))
                        else Brush.verticalGradient(listOf(navy.copy(alpha = 0.95f), deep.copy(alpha = 0.97f)))
                    )
                    clipPath(shell) {
                        //claridade do tema nas duas pontas
                        for ((x, c) in listOf(0f to ice, size.width to aurora)) drawCircle(
                            safeRadialGradient(listOf(c.copy(alpha = if (liquid) 0.26f else 0.20f), Color.Transparent), center = Offset(x, size.height), radius = size.height * 1.15f),
                            size.height * 1.15f, Offset(x, size.height)
                        )
                        //reflexo da luz de cima
                        drawRect(
                            Brush.verticalGradient(listOf(Color.White.copy(alpha = if (liquid) 0.20f else 0.08f), Color.Transparent), endY = 34.dp.toPx()),
                            size = Size(size.width, 34.dp.toPx())
                        )
                    }
                    if (!liquid) {
                        drawPath(rimPath, ice.copy(alpha = 0.10f), style = Stroke(rim * 6f))
                        drawPath(rimPath, ice.copy(alpha = 0.22f), style = Stroke(rim * 3f))
                    }
                    drawPath(
                        rimPath,
                        if (liquid) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.22f), ice.copy(alpha = 0.60f)))
                        else Brush.linearGradient(listOf(ice, ice.copy(alpha = 0.55f), aurora)),
                        style = Stroke(rim)
                    )
                }
                onDrawBehind {
                    drawLayer(art)
                    val w = size.width
                    val ip = intro()
                    if (ip < 1f) {
                        //abertura: duas faixas de gelo saem do centro e varrem o painel até as pontas
                        val sc = introStage(ip, 0.16f, 0.82f)
                        if (sc > 0f && sc < 1f) clipPath(shell) {
                            val band = w * 0.10f
                            for (dir in intArrayOf(-1, 1)) {
                                val x = w / 2f + dir * sc * (w / 2f + band)
                                drawRect(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, ice.copy(alpha = 0.45f * (1f - sc)), Color.White.copy(alpha = 0.6f * (1f - sc)), Color.Transparent),
                                        startX = x - band, endX = x + band
                                    ),
                                    topLeft = Offset(x - band, 0f),
                                    size = Size(band * 2f, size.height)
                                )
                            }
                        }
                        val flash = introBell(ip, 0.48f, 0.9f)
                        if (flash > 0f) drawPath(rimPath, Color.White.copy(alpha = 0.55f * flash), style = Stroke(rim * 1.6f))
                    }
                    //brilho que corre pela borda
                    val sx = w * sweep.value
                    drawPath(
                        rimPath,
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = if (liquid) 0.75f else 0.95f), Color.Transparent), startX = sx - w * 0.07f, endX = sx + w * 0.07f),
                        style = Stroke(rim * 1.25f)
                    )
                }
            }
    )
}

/** Centro de comando. */
@Composable
private fun DockHub(
    modifier: Modifier,
    modeLabel: String,
    exitLabel: String,
    onExit: () -> Unit,
    centerButton: XModeButton?,
    onOpenCenter: () -> Unit
) {
    val liquid = CryoLiquid.on
    val shape = RoundedCornerShape(HubCorner)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                if (liquid) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.13f), CryoGlassColors.Deep.copy(alpha = 0.62f)))
                else Brush.verticalGradient(listOf(CryoGlassColors.Ice.copy(alpha = 0.13f), Color(0xC0020407)))
            )
            .border(
                1.dp,
                if (liquid) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.60f), Color.White.copy(alpha = 0.14f)))
                else Brush.verticalGradient(listOf(CryoGlassColors.Ice.copy(alpha = 0.75f), CryoGlassColors.Ice.copy(alpha = 0.25f))),
                shape
            )
            .drawWithCache {
                //floco de neve gravado no vidro, atrás do relógio
                val flake = cryoSnowflakePath(size.height * 0.52f)
                val ink = lerp(CryoGlassColors.Ice, Color.White, 0.4f).copy(alpha = 0.07f)
                onDrawBehind { translate(size.width / 2f, size.height * 0.47f) { rotate(30f, Offset.Zero) { drawPath(flake, ink, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round)) } } }
            }
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        //marca e modo
        Row(modifier = Modifier.fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_cryo_snowflake), null, Modifier.size(17.dp), tint = CryoGlassColors.Ice)
            Spacer(Modifier.width(5.dp))
            Text(
                modifier = Modifier.weight(1f),
                text = "CRYOGENIC",
                style = MaterialTheme.typography.titleSmall.copy(
                    brush = Brush.verticalGradient(listOf(Color.White, CryoGlassColors.Ice)),
                    fontStyle = FontStyle.Italic
                ),
                fontWeight = FontWeight.Black,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 14.sp, stepSize = 0.5.sp)
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .height(24.dp)
                    .clip(CircleShape)
                    .cryoBackground(cryoGradient())
                    .border(1.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = modeLabel,
                    style = MaterialTheme.typography.labelMedium.copy(shadow = null, fontSize = 11.sp, letterSpacing = 0.8.sp),
                    fontWeight = FontWeight.Black,
                    color = CryoGlassColors.Deep,
                    maxLines = 1
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CpuGauge()
            DockClock(Modifier.weight(1f))
            GpuGauge()
        }
        Row(modifier = Modifier.fillMaxWidth().height(38.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (centerButton != null) HubButton(
                iconRes = centerButton.iconRes,
                label = centerButton.label,
                fill = Brush.verticalGradient(listOf(CryoGlassColors.Ice.copy(alpha = if (centerButton.active) 0.50f else 0.26f), CryoGlassColors.Ice.copy(alpha = 0.10f))),
                line = CryoGlassColors.Ice,
                onClick = onOpenCenter
            )
            HubButton(
                iconRes = R.drawable.ic_close,
                label = exitLabel,
                fill = Brush.verticalGradient(listOf(Color(0xFFE8486D), Color(0xFFA3173C))),
                line = Color(0xFFFFB3C4),
                onClick = onExit
            )
        }
    }
}

@Composable
private fun RowScope.HubButton(iconRes: Int, label: String, fill: Brush, line: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, Brush.verticalGradient(listOf(line.copy(alpha = 0.95f), line.copy(alpha = 0.35f))), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(painterResource(iconRes), null, Modifier.size(17.dp), tint = Color.White)
        Spacer(Modifier.width(6.dp))
        Text(
            modifier = Modifier.weight(1f, fill = false),
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Black,
            color = Color.White,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 13.sp, stepSize = 0.5.sp)
        )
    }
}

/** Relógio e bateria: atualizam sozinhos, sem recompor o resto do menu. */
@Composable
private fun DockClock(modifier: Modifier) {
    val clock = rememberClockText()
    val (battery, charging) = rememberBattery()
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            text = clock,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 25.sp, stepSize = 0.5.sp)
        )
        if (battery >= 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val color = when {
                charging -> Color(0xFF7CF5A8)
                battery <= 15 -> CryoDanger
                else -> CryoGlassColors.Ice
            }
            BatteryPill(battery, color)
            Text(
                text = "$battery%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                color = if (charging || battery <= 15) color else Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BatteryPill(level: Int, color: Color) {
    Canvas(Modifier.size(width = 27.dp, height = 13.dp)) {
        val body = Size(size.width - 3.dp.toPx(), size.height)
        val line = 1.2.dp.toPx()
        drawRoundRect(
            Color.White.copy(alpha = 0.85f), Offset(line / 2f, line / 2f), Size(body.width - line, body.height - line),
            CornerRadius(body.height * 0.36f), Stroke(line)
        )
        drawRoundRect(
            Color.White.copy(alpha = 0.85f), Offset(body.width + 0.8.dp.toPx(), size.height * 0.31f), Size(2.dp.toPx(), size.height * 0.38f),
            CornerRadius(1.dp.toPx())
        )
        val inset = 2.6.dp.toPx()
        val room = body.width - inset * 2f
        val h = body.height - inset * 2f
        drawRoundRect(color, Offset(inset, inset), Size((room * level / 100f).coerceIn(h * 0.5f, room), h), CornerRadius(h * 0.34f))
    }
}

/** 1 leitura por segundo, fora da thread da interface; só o medidor recompõe. */
@Composable
private fun CpuGauge() {
    val cpu by rememberUsagePercent(true) { CryoUsageMonitor.cpuPercent() }
    UsageGauge("CPU", cpu, cpu?.let { "$it%" } ?: "…")
}

@Composable
private fun GpuGauge() {
    val gpu by rememberGpuReading(true)
    val now = gpu
    UsageGauge(
        label = "GPU",
        percent = now?.percent,
        text = when {
            now == null || now.pending -> "…"
            now.percent != null -> "${now.percent}%"
            now.mhz != null -> "${now.mhz}"
            else -> "--"
        },
        unit = if (now?.percent == null && now?.mhz != null) "MHz" else null
    )
}

/** Medidor redondo: um anel aberto embaixo, que enche do gelo para a aurora e fica quente perto do limite. */
@Composable
internal fun UsageGauge(label: String, percent: Int?, text: String, unit: String? = null) {
    val fill = animateFloatAsState((percent ?: 0) / 100f, tween(700), label = "gauge")
    val ice = CryoGlassColors.Ice
    val aurora = CryoGlassColors.Aurora
    Box(modifier = Modifier.size(66.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val line = 5.5.dp.toPx()
            val box = Size(size.width - line, size.height - line)
            val at = Offset(line / 2f, line / 2f)
            drawArc(Color.White.copy(alpha = 0.13f), 135f, 270f, false, at, box, style = Stroke(line, cap = StrokeCap.Round))
            val f = fill.value
            if (f > 0.004f) {
                val hot = introStage(f, 0.78f, 0.95f)
                val brush = Brush.linearGradient(
                    listOf(lerp(ice, CryoDanger, hot), lerp(aurora, Color(0xFFFF9A5A), hot)),
                    start = Offset(0f, size.height), end = Offset(size.width, 0f)
                )
                drawArc(brush, 135f, 270f * f, false, at, box, alpha = 0.28f, style = Stroke(line * 1.7f, cap = StrokeCap.Round))
                drawArc(brush, 135f, 270f * f, false, at, box, style = Stroke(line, cap = StrokeCap.Round))
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
            fontWeight = FontWeight.Black,
            color = Color.White,
            maxLines = 1
        )
        Text(
            modifier = Modifier.align(Alignment.BottomCenter),
            text = unit ?: label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 11.sp),
            fontWeight = FontWeight.Black,
            color = aurora,
            maxLines = 1
        )
    }
}

/**
 * Asa de botões: duas linhas e quantas colunas couberem. O que não cabe vai para outra página, trocada por arraste ou
 * tocando nas bolinhas de baixo (o lugar delas é reservado nas duas asas, para os botões ficarem na mesma altura).
 */
@Composable
private fun DockWing(
    modifier: Modifier,
    buttons: List<XModeButton>,
    onOpen: (XModeButton) -> Unit,
    intro: () -> Float,
    left: Boolean
) {
    //botões parados: a asa inteira fica guardada numa textura e só é refeita quando muda
    BoxWithConstraints(modifier = modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val columns = (maxWidth / 74.dp).toInt().coerceIn(1, 4)
        val cell = maxWidth / columns
        val pages = buttons.chunked(columns * 2)
        val pager = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxWidth().height(maxHeight - DotsHeight),
            beyondViewportPageCount = 1,
            userScrollEnabled = pages.size > 1,
            key = { it }
        ) { page ->
            WingPage(pages.getOrElse(page) { emptyList() }, columns, cell, onOpen, intro, left)
        }
        if (pages.size > 1) PageDots(
            modifier = Modifier.align(Alignment.BottomCenter),
            count = pages.size,
            current = pager.currentPage,
            go = { pager.animateScrollToPage(it) }
        )
    }
}

@Composable
private fun PageDots(modifier: Modifier, count: Int, current: Int, go: suspend (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    Row(
        modifier = modifier
            .height(DotsHeight)
            .clip(CircleShape)
            .clickable { scope.launch { go((current + 1) % count) } }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        repeat(count) { i ->
            val on = i == current
            val w by animateDpAsState(if (on) 20.dp else 6.dp, label = "dot")
            Box(
                Modifier
                    .size(width = w, height = 6.dp)
                    .clip(CircleShape)
                    .background(if (on) CryoGlassColors.Ice else Color.White.copy(alpha = 0.35f))
            )
        }
    }
}

/** Uma página: os botões descem em colunas; se couberem numa linha só, ficam no meio da altura. */
@Composable
private fun WingPage(
    buttons: List<XModeButton>,
    columns: Int,
    cell: Dp,
    onOpen: (XModeButton) -> Unit,
    intro: () -> Float,
    left: Boolean
) {
    val pop = with(LocalDensity.current) { 14.dp.toPx() }
    val stacks = if (buttons.size <= columns) buttons.map { listOf(it) } else buttons.chunked(2)
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center) {
        stacks.forEachIndexed { col, stack ->
            //os botões acendem do centro para as pontas
            val order = if (left) stacks.size - 1 - col else col
            Column(
                modifier = Modifier.width(cell).fillMaxHeight(),
                verticalArrangement = if (buttons.size <= columns) Arrangement.Center else Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                stack.forEachIndexed { row, button ->
                    val start = 0.34f + order * 0.06f + row * 0.035f
                    DockButton(
                        modifier = Modifier.graphicsLayer {
                            val ip = intro()
                            val t = backOut(introStage(ip, start, start + 0.3f), 2.2f)
                            alpha = introStage(ip, start, start + 0.16f)
                            scaleX = 0.35f + 0.65f * t
                            scaleY = 0.35f + 0.65f * t
                            translationY = (1f - t) * pop
                        },
                        button = button,
                        onClick = { onOpen(button) }
                    )
                }
                //coluna incompleta: o lugar de baixo continua reservado, para o de cima não descer
                if (stack.size == 1 && buttons.size > columns) Spacer(Modifier.height(DockButtonHeight))
            }
        }
    }
}

/** espaço em volta do ícone, para o brilho do botão ligado não ser cortado */
private val GlowRoom = 5.dp
private val DockButtonHeight = GlowRoom + CellIcon + 28.dp

@Composable
private fun DockButton(button: XModeButton, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val accent = if (button.danger) CryoDanger else CryoGlassColors.Ice
    val fade = if (button.enabled) 1f else 0.35f
    val liquid = CryoLiquid.on
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(DockButtonHeight)
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = button.enabled, onClick = onClick)
            .padding(top = GlowRoom),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(CellIcon)
                .drawBehind { if (button.active) glow(accent) }
                .padding(2.dp)
                .clip(CircleShape)
                .cryoBackground(
                    when {
                        button.active -> cryoGradient()
                        liquid -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f * fade), Color.White.copy(alpha = 0.07f * fade)))
                        else -> Brush.verticalGradient(listOf(accent.copy(alpha = 0.20f * fade), Color.Black.copy(alpha = 0.35f)))
                    }
                )
                .border(
                    1.2.dp,
                    when {
                        button.active -> Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0.55f)))
                        liquid -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.80f * fade), Color.White.copy(alpha = 0.16f * fade)))
                        else -> Brush.verticalGradient(listOf(accent.copy(alpha = 0.95f * fade), accent.copy(alpha = 0.35f * fade)))
                    },
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                modifier = Modifier.size(21.dp),
                painter = painterResource(button.iconRes),
                contentDescription = null,
                tint = if (button.active) CryoGlassColors.Deep else Color.White.copy(alpha = fade)
            )
        }
        //duas linhas reservadas para todos: um nome comprido não tira o ícone do alinhamento
        Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(start = 3.dp, end = 3.dp, top = 2.dp), contentAlignment = Alignment.TopCenter) {
            Text(
                text = button.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 11.5.sp),
                fontWeight = FontWeight.Bold,
                color = (if (button.active) accent else Color.White).copy(alpha = fade),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun DrawScope.glow(color: Color) {
    val r = size.minDimension / 2f + GlowRoom.toPx()
    drawCircle(safeRadialGradient(0.72f to color.copy(alpha = 0.75f), 1f to Color.Transparent, center = center, radius = r), r)
}
