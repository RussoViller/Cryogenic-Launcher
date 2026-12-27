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

package com.russoviller.cryogenic.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.game.account.wardrobe.toArmModel
import com.russoviller.cryogenic.setting.AllSettings
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/* Roteiro, em segundos (total: 11,4 s). */
private const val T_DARK = 2.0f      // a tela termina de escurecer (limbo preto)
private const val T_STAR = 1.8f      // a estrela cadente cruza o céu (plano 1 da cena 3D)
private const val T_BOOM = 7.4f      // a estrela bate no chão: explosão, a interface troca aqui
private const val T_END = 11.4f

/** Raio da abertura depois da explosão, em fração do maior lado da tela. */
internal fun classicReveal(t: Float): Float {
    val p = t - T_BOOM - 0.35f
    if (p <= 0f) return 0f
    return 1.15f * easeOut(p / 2.3f)
}

/** Força da onda de vidro sobre a interface nessa abertura. */
internal fun classicAmplitude(t: Float): Float {
    val p = t - T_BOOM - 0.35f
    if (p <= 0f || p >= 2.5f) return 0f
    return (p / 0.25f).coerceIn(0f, 1f) * (1f - p / 2.5f)
}

private fun smooth(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun easeOut(x: Float): Float {
    val t = 1f - x.coerceIn(0f, 1f)
    return 1f - t * t * t
}

private class Spark(val angle: Float, val speed: Float, val size: Float, val tint: Int, val drag: Float, val twinkle: Float)
private class Dot(val x: Float, val y: Float, val size: Float, val phase: Float)
private class Burst(val x: Float, val y: Float, val at: Float, val tint: Int, val sparks: List<Spark>)
private class Shard(val angle: Float, val speed: Float, val size: Float, val spin: Float, val tint: Int)
private class Ember(val x: Float, val delay: Float, val speed: Float, val sway: Float, val size: Float, val phase: Float)

/** Sons da cutscene (gerados para o Cryogenic). SoundPool: toca sem travar a animação. */
private class CutsceneSounds(context: android.content.Context) {
    private val pool = android.media.SoundPool.Builder()
        .setMaxStreams(5)
        .setAudioAttributes(
            android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_GAME)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    private val loaded = java.util.Collections.synchronizedSet(HashSet<Int>())
    private val ocean: Int
    private val twinkle: Int
    private val flyby: Int
    private val fall: Int
    private val impact: Int

    init {
        pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) loaded.add(id) }
        ocean = pool.load(context, R.raw.cryo_cutscene_ocean, 1)
        twinkle = pool.load(context, R.raw.cryo_comet_twinkle, 1)
        flyby = pool.load(context, R.raw.cryo_comet_flyby, 1)
        fall = pool.load(context, R.raw.cryo_comet_fall, 1)
        impact = pool.load(context, R.raw.cryo_comet_impact, 1)
    }

    private fun play(id: Int, volume: Float, l: Float = 1f, r: Float = 1f) {
        if (id in loaded) pool.play(id, volume * l, volume * r, 1, 0, 1f)
    }

    /** mar raso + grave no escuro */
    fun ocean() = play(ocean, 0.55f)
    /** o cometa aparece no céu */
    fun twinkle() = play(twinkle, 0.75f)
    /** passa por cima do personagem (da esquerda para a direita) */
    fun flyby() = play(flyby, 0.9f, 0.85f, 1f)
    /** mergulho até a água (termina no impacto) */
    fun fall() = play(fall, 0.85f)
    /** impacto na água */
    fun impact() = play(impact, 1f)
    fun release() = runCatching { pool.release() }
}

/**
 * A primeira abertura do Liquid Glass, que toca com o "Liquid Glass 1.0" ligado. Por cima de qualquer tela:
 * a tela escurece, nasce uma estrela (som de brilho), ela carrega (som subindo) e explode
 * (estrondo, ondas, raios de luz, faíscas, estilhaços, fogos secundários e brasas caindo).
 * O clarão esconde a troca para o Liquid Glass e depois some mostrando a interface nova. Dura 11 segundos.
 */
@Composable
internal fun ClassicCutscene(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = androidx.compose.ui.platform.LocalView.current
    val time = CryoInterface2.time
    val palette = listOf(Color.White, CryoGlassColors.Ice, CryoGlassColors.Aurora, Color(0xFFFF8AD8), Color(0xFFFFE08A))
    val sparks = remember {
        val r = Random(2026)
        List(260) {
            Spark(
                angle = r.nextFloat() * 6.2832f,
                speed = 0.25f + r.nextFloat() * 1.05f,
                size = 1.0f + r.nextFloat() * 2.8f,
                tint = r.nextInt(5),
                drag = 1.4f + r.nextFloat() * 2.2f,
                twinkle = r.nextFloat() * 6.2832f
            )
        }
    }
    val bursts = remember {
        val r = Random(91)
        List(7) { i ->
            Burst(
                x = 0.12f + r.nextFloat() * 0.76f,
                y = 0.12f + r.nextFloat() * 0.66f,
                at = 0.35f + i * 0.17f + r.nextFloat() * 0.1f,
                tint = 1 + r.nextInt(4),
                sparks = List(34) { Spark(it / 34f * 6.2832f + r.nextFloat() * 0.2f, 0.6f + r.nextFloat() * 0.5f, 1.2f + r.nextFloat() * 1.4f, 0, 2.6f, r.nextFloat() * 6.2832f) }
            )
        }
    }
    val shards = remember {
        val r = Random(33)
        List(46) { Shard(r.nextFloat() * 6.2832f, 0.3f + r.nextFloat() * 0.8f, 5f + r.nextFloat() * 9f, (r.nextFloat() - 0.5f) * 900f, r.nextInt(3)) }
    }
    val embers = remember {
        val r = Random(12)
        List(130) { Ember(r.nextFloat(), r.nextFloat() * 1.6f, 0.12f + r.nextFloat() * 0.22f, 8f + r.nextFloat() * 22f, 0.8f + r.nextFloat() * 2f, r.nextFloat() * 6.2832f) }
    }
    val dots = remember {
        val r = Random(57)
        List(130) { Dot(r.nextFloat(), r.nextFloat(), 0.8f + r.nextFloat() * 2.2f, r.nextFloat() * 6.2832f) }
    }
    //ninguém toca nem volta durante a cutscene
    BackHandler(enabled = true) {}
    val sounds = remember { runCatching { CutsceneSounds(context.applicationContext) }.getOrNull() }
    DisposableEffect(Unit) {
        //saiu da tela no meio (app fechado, tela trocada): a interface nova entra mesmo assim
        onDispose {
            sounds?.release()
            if (CryoInterface2.playing) CryoInterface2.finish()
        }
    }
    LaunchedEffect(Unit) {
        var start = -1L
        var switched = false
        var playedOcean = false
        var playedFlyby = false
        var playedAppear = false
        var playedCharge = false
        var playedBoom = false
        while (true) {
            val now = withFrameNanos { it }
            if (start < 0) start = now
            val t = (now - start) / 1_000_000_000f
            time.floatValue = t
            //som do fundo: abaixa no mesmo ritmo da tela escurecendo, fica mudo na estrela e na
            //explosão e volta devagar enquanto a interface nova aparece
            val pb = t - T_BOOM
            CryoInterface2.audioScale.floatValue = when {
                t < T_DARK -> 1f - smooth(t / T_DARK)
                pb < 1.2f -> 0f
                else -> smooth((pb - 1.2f) / (T_END - T_BOOM - 1.2f))
            }
            if (!playedOcean && t >= T_DARK - 0.6f) { playedOcean = true; sounds?.ocean() }
            if (!playedAppear && t >= T_STAR) {
                playedAppear = true
                sounds?.twinkle()
                view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
            }
            //o pico do som de passagem bate com o cometa passando por cima da cabeça (4,7 s)
            if (!playedFlyby && t >= 4.05f) { playedFlyby = true; sounds?.flyby() }
            //o mergulho termina exatamente no impacto
            if (!playedCharge && t >= T_BOOM - 2.0f) { playedCharge = true; sounds?.fall() }
            if (!playedBoom && t >= T_BOOM) {
                playedBoom = true
                sounds?.impact()
                view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            }
            if (!switched && t >= T_BOOM + 0.2f) {
                switched = true
                AllSettings.cryoInterface2.save(true)
            }
            if (t >= T_END) break
        }
        CryoInterface2.finish()
    }

    val ice = CryoGlassColors.Ice
    val aurora = CryoGlassColors.Aurora
    //cena 3D: personagem com a skin da conta (cubos por pixel) e a câmera de cinema
    val account by com.russoviller.cryogenic.game.account.AccountsManager.currentAccountFlow.collectAsState()
    val scene by androidx.compose.runtime.produceState<CutsceneScene?>(null, account) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val arm = account?.skinModelType?.toArmModel()
                val skin = account?.getSkinFile()?.takeIf { it.exists() }?.readBytes()
                val fallback = context.assets.open(if (arm == com.russoviller.petlib.ArmModel.Slim) "skin/alex.png" else "skin/steve.png").use { it.readBytes() }
                CutsceneScene(PlayerModel.from(skin, fallback, arm?.let { it == com.russoviller.petlib.ArmModel.Slim }))
            }.getOrElse { CutsceneScene(null) }
        }
    }
    var canvasPos by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent().changes.forEach { it.consume() }
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().onGloballyPositioned {
            canvasPos = it.positionInWindow()
            val sz = Size(it.size.width.toFloat(), it.size.height.toFloat())
            CryoInterface2.cutsceneImpact = canvasPos + (scene?.impactOnScreen(sz, T_BOOM) ?: Offset(sz.width / 2f, sz.height / 2f))
        }) {
            val t = time.floatValue
            val p = t - T_BOOM                       // tempo desde a explosão
            val unit = size.minDimension
            val reach = size.maxDimension * 0.75f
            //tremor da tela na explosão
            val quake = if (p in 0f..0.9f) (1f - p / 0.9f) * unit * 0.018f else 0f
            val impact = scene?.impactOnScreen(size, T_BOOM) ?: Offset(size.width / 2f, size.height / 2f)
            val center = Offset(impact.x + sin(t * 97f) * quake, impact.y + cos(t * 83f) * quake)

            // 1) a tela escurece; depois da explosão a interface nova aparece por um círculo de
            //    vidro que cresce do centro (a onda entorta a interface na borda dele)
            val night = Color(0xFF02040A)
            if (p < 0.35f) {
                drawRect(color = night.copy(alpha = smooth(t / T_DARK).coerceIn(0f, 1f)))
            } else {
                val fade = 1f - smooth((p - 2.2f) / 0.6f)
                if (fade > 0f) {
                    val hole = CryoInterface2.revealFraction() * size.maxDimension
                    val feather = unit * 0.22f
                    val outer = hole + feather
                    drawRect(
                        brush = Brush.radialGradient(
                            0f to Color.Transparent,
                            (hole / outer).coerceIn(0f, 0.999f) to Color.Transparent,
                            1f to night.copy(alpha = fade),
                            center = impact,
                            radius = outer.coerceAtLeast(1f)
                        )
                    )
                    //aro de luz na borda da abertura
                    if (hole > 0f) drawCircle(
                        brush = Brush.radialGradient(
                            0f to Color.Transparent,
                            ((hole - feather * 0.25f) / outer).coerceIn(0f, 0.999f) to Color.Transparent,
                            (hole / outer).coerceIn(0f, 0.999f) to ice.copy(alpha = 0.55f * fade),
                            1f to Color.Transparent,
                            center = impact,
                            radius = outer.coerceAtLeast(1f)
                        ),
                        radius = outer.coerceAtLeast(1f),
                        center = impact
                    )
                }
            }

            // 2) poeira de estrelas no fundo; é puxada para a estrela enquanto ela carrega
            //poeira 2D só enquanto escurece; depois a cena 3D tem a própria poeira
            val dustAlpha = smooth((t - 0.6f) / 1.0f) * (1f - smooth((t - 1.4f) / 0.4f))
            if (dustAlpha > 0f) {
                val pull = 0f
                for (d in dots) {
                    val x = d.x * size.width + (center.x - d.x * size.width) * pull
                    val y = d.y * size.height + (center.y - d.y * size.height) * pull
                    val twinkle = 0.45f + 0.55f * sin(t * 2.4f + d.phase)
                    val a = (dustAlpha * twinkle).coerceIn(0f, 1f)
                    val rr = d.size.dp.toPx() * (1f - pull * 0.5f)
                    //gotinhas de vidro: corpo gelado translúcido, aro claro e um ponto de brilho
                    drawCircle(color = ice.copy(alpha = a * 0.35f), radius = rr, center = Offset(x, y))
                    drawCircle(color = Color.White.copy(alpha = a * 0.7f), radius = rr, center = Offset(x, y), style = Stroke(rr * 0.25f))
                    drawCircle(color = Color.White.copy(alpha = a), radius = rr * 0.32f, center = Offset(x - rr * 0.35f, y - rr * 0.35f))
                }
            }

            // 3) cena 3D: céu com a estrela, close de baixo do personagem olhando para cima, e a
            //    estrela descendo até bater no chão do limbo (some no clarão da explosão)
            scene?.draw(this, t, T_BOOM, 1f - smooth(p / 0.12f), ice, aurora)

            // 5) explosão: no ponto em que a estrela bateu no chão
            if (p >= 0f) {
                // núcleo de plasma que se expande
                val core = (p / 0.9f).coerceIn(0f, 1f)
                if (core < 1f) {
                    val cr = reach * 0.55f * easeOut(core)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color.White.copy(alpha = 1f - core), ice.copy(alpha = 0.7f * (1f - core)), aurora.copy(alpha = 0.35f * (1f - core)), Color.Transparent),
                            center = center,
                            radius = cr.coerceAtLeast(1f)
                        ),
                        radius = cr.coerceAtLeast(1f),
                        center = center
                    )
                }
                // raios de luz girando
                val rays = (p / 1.8f).coerceIn(0f, 1f)
                if (rays < 1f) {
                    val a = (1f - rays) * 0.5f
                    rotate(degrees = p * 40f, pivot = center) {
                        for (i in 0 until 18) {
                            val ang = i * 20f * (3.14159f / 180f)
                            val len = reach * (0.6f + 0.4f * ((i * 7) % 5) / 5f) * easeOut(rays * 2f)
                            val w = (if (i % 2 == 0) 0.07f else 0.035f)
                            val path = Path().apply {
                                moveTo(center.x, center.y)
                                lineTo(center.x + cos(ang - w) * len, center.y + sin(ang - w) * len)
                                lineTo(center.x + cos(ang + w) * len, center.y + sin(ang + w) * len)
                                close()
                            }
                            drawPath(
                                path,
                                brush = Brush.radialGradient(listOf(Color.White.copy(alpha = a), (if (i % 3 == 0) aurora else ice).copy(alpha = a * 0.5f), Color.Transparent), center = center, radius = len.coerceAtLeast(1f))
                            )
                        }
                    }
                }
                // ondas de choque (5, cores alternadas)
                for (i in 0 until 5) {
                    val k = ((p - i * 0.13f) / (1.5f + i * 0.15f)).coerceIn(0f, 1f)
                    if (k > 0f && k < 1f) {
                        val color = when (i % 3) { 0 -> ice; 1 -> aurora; else -> Color(0xFFFF8AD8) }
                        drawCircle(
                            color = color.copy(alpha = (1f - k) * 0.85f),
                            radius = reach * easeOut(k) * (1f - i * 0.06f),
                            center = center,
                            style = Stroke(width = (12f - i * 2f).dp.toPx() * (1f - k * 0.7f))
                        )
                    }
                }
                // reflexo de lente horizontal
                val flare = (p / 1.2f).coerceIn(0f, 1f)
                if (flare < 1f) {
                    val fw = size.width * (0.3f + 0.9f * easeOut(flare))
                    val fh = 6.dp.toPx() * (1f - flare)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, ice.copy(alpha = 0.8f * (1f - flare)), Color.White.copy(alpha = 1f - flare), ice.copy(alpha = 0.8f * (1f - flare)), Color.Transparent),
                            startX = center.x - fw / 2f,
                            endX = center.x + fw / 2f
                        ),
                        topLeft = Offset(center.x - fw / 2f, center.y - fh / 2f),
                        size = Size(fw, fh.coerceAtLeast(0.5f))
                    )
                }
                // faíscas principais: saem rápido, freiam no ar e caem com gravidade
                val pk = (p / 3.4f).coerceIn(0f, 1f)
                if (pk < 1f) {
                    val gravity = unit * 0.16f
                    for (s in sparks) {
                        val dist = reach * s.speed * (1f - kotlin.math.exp(-s.drag * p)) / s.drag * 2.2f
                        val dir = Offset(cos(s.angle), sin(s.angle))
                        val fall = gravity * p * p * 0.5f
                        val pos = Offset(center.x + dir.x * dist, center.y + dir.y * dist + fall)
                        val vel = kotlin.math.exp(-s.drag * p)
                        val tail = Offset(pos.x - dir.x * reach * 0.06f * vel * s.speed, pos.y - dir.y * reach * 0.06f * vel * s.speed - gravity * p * 0.03f)
                        val blink = 0.55f + 0.45f * sin(p * 18f + s.twinkle)
                        val a = ((1f - pk) * (if (p > 1f) blink else 1f)).coerceIn(0f, 1f)
                        val color = palette[s.tint].copy(alpha = a)
                        drawLine(color = color, start = tail, end = pos, strokeWidth = s.size.dp.toPx() * 0.7f, cap = StrokeCap.Round)
                        drawCircle(color = color, radius = s.size.dp.toPx() * (1f - pk * 0.6f), center = pos)
                    }
                }
                // estilhaços de vidro girando
                val sk = (p / 2.4f).coerceIn(0f, 1f)
                if (sk < 1f) {
                    for (sh in shards) {
                        val dist = reach * sh.speed * easeOut(sk) * 0.9f
                        val pos = Offset(center.x + cos(sh.angle) * dist, center.y + sin(sh.angle) * dist + unit * 0.1f * sk * sk)
                        val sz = sh.size.dp.toPx()
                        rotate(degrees = sh.spin * p, pivot = pos) {
                            val path = Path().apply {
                                moveTo(pos.x, pos.y - sz)
                                lineTo(pos.x + sz * 0.55f, pos.y + sz * 0.6f)
                                lineTo(pos.x - sz * 0.5f, pos.y + sz * 0.35f)
                                close()
                            }
                            drawPath(path, color = palette[sh.tint].copy(alpha = 0.55f * (1f - sk)))
                            drawPath(path, color = Color.White.copy(alpha = 0.9f * (1f - sk)), style = Stroke(1.dp.toPx()))
                        }
                    }
                }
                // fogos secundários espalhados pela tela
                for (b in bursts) {
                    val bp = p - b.at
                    if (bp < 0f || bp > 1.4f) continue
                    val bk = bp / 1.4f
                    val bc = Offset(b.x * size.width, b.y * size.height)
                    val br = unit * 0.16f
                    if (bp < 0.25f) {
                        drawCircle(color = Color.White.copy(alpha = 1f - bp / 0.25f), radius = br * 0.3f * (bp / 0.25f), center = bc)
                    }
                    drawCircle(color = palette[b.tint].copy(alpha = (1f - bk) * 0.7f), radius = br * easeOut(bk), center = bc, style = Stroke(2.dp.toPx() * (1f - bk)))
                    for (s in b.sparks) {
                        val d = br * s.speed * (1f - kotlin.math.exp(-s.drag * bp)) / s.drag * 3f
                        val pos = Offset(bc.x + cos(s.angle) * d, bc.y + sin(s.angle) * d + unit * 0.05f * bp * bp)
                        drawCircle(color = palette[b.tint].copy(alpha = (1f - bk).coerceIn(0f, 1f)), radius = s.size.dp.toPx() * (1f - bk * 0.5f), center = pos)
                    }
                }
                // brasas brilhantes caindo devagar enquanto a interface nova aparece
                for (e in embers) {
                    val ep = p - 0.6f - e.delay
                    if (ep < 0f || ep > 2.6f) continue
                    val ek = ep / 2.6f
                    val x = e.x * size.width + sin(ep * 2.2f + e.phase) * e.sway.dp.toPx()
                    val y = size.height * (-0.05f + e.speed * ep * 1.6f) + (e.phase * 30f)
                    val a = (sin(ek * 3.14159f) * (0.6f + 0.4f * sin(ep * 9f + e.phase))).coerceIn(0f, 1f)
                    drawCircle(color = palette[(e.phase * 10).toInt() % 5].copy(alpha = a), radius = e.size.dp.toPx(), center = Offset(x, y))
                    drawCircle(color = Color.White.copy(alpha = a * 0.25f), radius = e.size.dp.toPx() * 3f, center = Offset(x, y))
                }
                // clarão branco: sobe em 0,12 s, segura (a interface troca por baixo) e some
                //clarão curto: as faíscas aparecem logo depois, sobre o fundo ainda escuro
                val flash = when {
                    p < 0.12f -> p / 0.12f
                    p < 0.4f -> 1f
                    else -> 1f - smooth((p - 0.4f) / 0.75f)
                }
                if (flash > 0f) drawRect(color = Color.White.copy(alpha = (flash * 0.96f).coerceIn(0f, 1f)))
            }
        }

        // 6) título
        Column(
            modifier = Modifier.graphicsLayer {
                val p = time.floatValue - T_BOOM
                alpha = (smooth((p - 0.9f) / 0.7f) * (1f - smooth((p - 3.0f) / 0.7f))).coerceIn(0f, 1f)
                val s = 0.92f + 0.08f * easeOut((p - 0.9f) / 1.4f)
                scaleX = s
                scaleY = s
            },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val shadow = Shadow(color = Color.Black.copy(alpha = 0.75f), blurRadius = 24f)
            Text(
                text = "LIQUID GLASS 1.0",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 6.sp,
                    shadow = shadow
                ),
                color = Color.White
            )
            Text(
                text = "CRYOGENIC LAUNCHER",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 8.sp,
                    shadow = shadow
                ),
                color = ice
            )
        }
    }
}
