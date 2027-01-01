/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.russoviller.cryogenic.ui.base

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.SubcomposeLayoutState
import androidx.compose.ui.layout.SubcomposeSlotReusePolicy
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import com.russoviller.cryogenic.ui.screens.TitledNavKey
import com.russoviller.cryogenic.utils.animation.SwapClock
import com.russoviller.cryogenic.utils.animation.SwapTimeline
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * 单层级基础屏幕，根据 `currentKey` 判断当前屏幕是否可见
 * @param screenKey 当前屏幕的Key
 * @param currentKey 当前屏幕正在展示的Key
 * @param useClassEquality 是否使用类相等判断
 * @param keep a página continua montada depois de sair: escondida, sem desenhar e com os vídeos parados ([LocalPageShown]). Voltar é só mostrar
 */
@Composable
fun BaseScreen(
    screenKey: TitledNavKey,
    currentKey: TitledNavKey?,
    useClassEquality: Boolean = false,
    keep: Boolean = false,
    content: @Composable (isVisible: Boolean) -> Unit,
) {
    val targetVisible = remember(currentKey, screenKey, useClassEquality) {
        isTagVisible(screenKey, currentKey, useClassEquality)
    }

    PageStage(targetVisible, keep, content)
}

/**
 * 多层级基础屏幕，根据层级列表中的每个层级Key判断当前屏幕是否可见
 * @param levels 层级列表，每个层级包含（Key、当前Key、是否启用引用相等）
 */
@Composable
fun BaseScreen(
    vararg levels: Triple<TitledNavKey, TitledNavKey?, Boolean>,
    content: @Composable (isVisible: Boolean) -> Unit,
) {
    val targetVisible = remember(levels) {
        levels.all { (tag, currentKey, useReferenceEquality) ->
            isTagVisible(tag, currentKey, useReferenceEquality)
        }
    }

    PageStage(targetVisible, false, content)
}

/**
 * 多层级基础屏幕，根据层级列表中的每个层级Key判断当前屏幕是否可见
 */
@Composable
fun BaseScreen(
    levels1: List<Pair<Class<out TitledNavKey>, TitledNavKey?>>,
    vararg levels2: Triple<TitledNavKey, TitledNavKey?, Boolean>,
    content: @Composable (isVisible: Boolean) -> Unit,
) {
    val targetVisible = remember(levels1, levels2) {
        val v1 = levels1.all { (key, currentKey) ->
            isTagVisible(key, currentKey)
        }
        val v2 = levels2.all { (key, currentKey, useClassEquality) ->
            isTagVisible(key, currentKey, useClassEquality)
        }
        v1 && v2
    }

    PageStage(targetVisible, false, content)
}

/** A página em que isto está aparece na tela? Uma página guardada continua montada, mas o que ela toca ou anima sozinha tem que parar. */
val LocalPageShown = compositionLocalOf { true }

/** Uma página entrando no meio de uma troca: a anterior ainda está saindo. */
private fun swapInProgress(): Boolean = SwapClock.enterAtMillis > System.nanoTime() / 1_000_000

/**
 * Onde a página é montada. Montar uma tela inteira num quadro só travava a troca: a página anterior congelava no meio da saída. Aqui ela é
 * montada em pedaços, uma fatia por quadro, enquanto a outra sai; depois é medida, e só então aparece e começa a animação de entrada.
 */
private class PageMount(ready: Boolean) {
    val slots = SubcomposeLayoutState(SubcomposeSlotReusePolicy(0))
    /** já pode entrar no layout (sem troca em andamento, monta direto, como qualquer tela) */
    var mounted by mutableStateOf(ready)
    /** aparece na tela; falso = não é posicionada, então não desenha nem recebe toques */
    var shown by mutableStateOf(ready)
    /** o espaço que ela vai ocupar */
    var room: Constraints? = null

    suspend fun mount(hz: Float, body: @Composable () -> Unit) {
        val paused = slots.createPausedPrecomposition(Unit, body); var done = false
        try {
            val frame = (1_000_000_000f / hz.coerceIn(30f, 240f)).toLong()
            var last = 0L; var slice = maxOf(frame, 12_000_000L)
            //algo que a página lê pode mudar antes de ela entrar: aí falta refazer esse pedaço, e ela volta a ficar incompleta
            while (!paused.isComplete) {
                while (!paused.isComplete) {
                    val at = withFrameNanos { it }
                    val gap = if (last == 0L) 0L else at - last
                    last = at
                    //com a outra página ainda saindo, sobra metade do quadro para ela. Depois disso não tem nada andando na tela: os pedaços
                    //crescem, para num celular lento a página não demorar mais do que se fosse montada de uma vez
                    val budget = if (swapInProgress()) maxOf(frame * 2 / 5, gap / 2) else maxOf(slice, gap).also { slice = it + it / 2 }
                    val until = System.nanoTime() + budget
                    paused.resume { System.nanoTime() >= until }
                }
                withFrameNanos { }
            }
            val page = paused.apply(); done = true
            withFrameNanos { }
            room?.let { for (i in 0 until page.placeablesCount) page.premeasure(i, it) }
            mounted = true
        } finally { if (!done) paused.cancel() }
    }
}

@Composable
private fun PageStage(targetVisible: Boolean, keep: Boolean, content: @Composable (isVisible: Boolean) -> Unit) {
    //dentro de uma página que ainda está sendo montada, esta espera a vez dela: cada uma com os próprios pedaços
    val inside = LocalPageShown.current
    //só a primeira tela do Launcher (ou com as animações desligadas) é montada de uma vez. Contar pelo relógio da troca não servia: num
    //celular lento a página só é criada depois que ele já venceu, e era justo lá que ela travava. A guardada espera ser aberta
    val page = remember { PageMount((SwapClock.untouched || SwapTimeline.isSwapClosed()) && inside && (targetVisible || !keep)) }
    val visible = remember { mutableStateOf(false) }
    val view = LocalView.current
    //最近一次真实退场的开始时刻，-1 表示当前不在退场流程中
    var exitStartAt by remember { mutableLongStateOf(-1L) }
    val current = rememberUpdatedState(content)
    val body: @Composable () -> Unit = remember { { CompositionLocalProvider(LocalPageShown provides (LocalPageShown.current && page.shown)) { current.value(visible.value) } } }

    //仅在 composition 完成后，才允许更新可见状态
    LaunchedEffect(targetVisible) {
        if (targetVisible) {
            //退场动画仍在播放时被反向打断，立即倒推回归
            val reversingExit = exitStartAt >= 0 &&
                    System.nanoTime() / 1_000_000 - exitStartAt <
                    SwapTimeline.swapTime(SwapTimeline.EXIT_WINDOW)
            exitStartAt = -1L
            if (!page.mounted) page.mount(view.display?.refreshRate ?: 60f, body)
            if (!reversingExit) awaitEnterStart()
            if (!page.shown) {
                //aparece ainda escondida e espera esse quadro passar: a animação de entrada começa depois do trabalho pesado, sem pular quadros
                page.shown = true
                withFrameNanos { }
                withFrameNanos { }
            }
        } else if (visible.value) {
            //记录真实退场的开始时刻
            exitStartAt = System.nanoTime() / 1_000_000
        }
        visible.value = targetVisible
        if (!targetVisible && keep && page.shown) {
            delay((SwapTimeline.swapTime(SwapTimeline.EXIT_WINDOW + SwapTimeline.GAP)).milliseconds)
            page.shown = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        SubcomposeLayout(page.slots, Modifier.fillMaxSize()) { room ->
            val free = room.copy(minWidth = 0, minHeight = 0); page.room = free
            val parts = if (page.mounted) subcompose(Unit, body) else emptyList()
            val placed = if (page.shown) parts.map { it.measure(free) } else emptyList()
            val wide = if (room.hasBoundedWidth) room.maxWidth else placed.maxOfOrNull { it.width } ?: room.minWidth
            val tall = if (room.hasBoundedHeight) room.maxHeight else placed.maxOfOrNull { it.height } ?: room.minHeight
            layout(wide, tall) { placed.forEach { it.place(0, 0) } }
        }

        if (!visible.value && !(keep && !page.shown)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0f)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {}
                    )
            )
        }
    }
}

private suspend fun awaitEnterStart() {
    val waitMillis = SwapClock.enterAtMillis - System.nanoTime() / 1_000_000
    if (waitMillis > 0) delay(waitMillis.milliseconds)
}

private fun isTagVisible(key: Class<out TitledNavKey>, current: TitledNavKey?): Boolean {
    return key.isInstance(current)
}

/**
 * @param useClassEquality 是否使用类相等判断
 */
private fun isTagVisible(key: TitledNavKey, current: TitledNavKey?, useClassEquality: Boolean): Boolean {
    return when {
        current == null -> false
        useClassEquality -> key::class == current::class
        else -> key == current
    }
}
