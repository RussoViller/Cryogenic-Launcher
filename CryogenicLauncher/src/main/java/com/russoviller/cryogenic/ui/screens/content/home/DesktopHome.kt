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

package com.russoviller.cryogenic.ui.screens.content.home

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.russoviller.cryogenic.extras.WallpaperSlot
import com.russoviller.cryogenic.game.account.Account
import com.russoviller.cryogenic.game.version.installed.Version
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.ui.components.SideSwap
import com.russoviller.cryogenic.ui.components.SwappablePair
import kotlin.math.roundToInt

/*
 * A tela inicial do Launcher de PC, para o modo desktop (DeX e parecidos). Os cartões são os mesmos do celular; muda o lugar e o tamanho
 * deles: tudo sai da largura da tela, com o principal em 16:9 e o outro wallpaper em 9:16, sem esticar.
 */

private val GAP = 14.dp
private const val HERO_SHARE = 0.635f
private const val PORTRAIT_SHARE = 0.30f
private const val RESTING_ALPHA = 0.55f
/** no descanso a linha é mais baixa: os dois cartões diminuem por igual em vez de espremer os botões */
private const val RESTING_SIZE = 0.78f

@Composable
internal fun DesktopHome(
    account: Account?, version: Version?, versions: List<Version>, isRefreshing: Boolean, latestRelease: String?, actions: CryoHomeActions,
    modifier: Modifier, first: Modifier, second: Modifier, third: Modifier
) = BoxWithConstraints(modifier.fillMaxSize()) {
    val row = maxWidth - 26.dp
    val heroHeight = (row - GAP) * HERO_SHARE * (9f / 16f)
    val portraitHeight = (row - GAP) * PORTRAIT_SHARE * (16f / 9f)
    val page = rememberScrollState()
    //menu dos wallpapers salvos aberto: a página vai para o cartão que foi segurado ficar inteiro na tela
    val portraitTop = with(LocalDensity.current) { (heroHeight + GAP).roundToPx() }
    val savedMenu = SavedWallpapersMenu.open
    LaunchedEffect(savedMenu) {
        when (savedMenu) {
            WallpaperSlot.HERO -> page.animateScrollTo(0, tween(300))
            WallpaperSlot.PORTRAIT -> page.animateScrollTo(portraitTop, tween(300))
            else -> Unit
        }
    }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(page).padding(start = 12.dp, end = 14.dp, top = 4.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(GAP)
    ) {
        //as setinhas do 16:9 mandam ele para o outro lado, no lugar dos cartões da versão e da conta
        SideSwap(
            atStart = !AllSettings.cryoHomeHeroRight.state,
            width = { size, gap -> ((size.width - gap) * HERO_SHARE).roundToInt() },
            modifier = first.fillMaxWidth().height(heroHeight),
            gap = GAP,
            card = { HeroCard(account, version, versions, isRefreshing, actions) },
            rest = { VersionAndAccount(account, version, latestRelease, actions) }
        )
        //e as do 9:16 trocam ele de lado com os outros cartões desta altura
        SideSwap(
            atStart = AllSettings.cryoHomePortraitLeft.state,
            width = { size, gap -> ((size.width - gap) * PORTRAIT_SHARE).roundToInt() },
            modifier = second.fillMaxWidth().height(portraitHeight),
            gap = GAP,
            card = { PortraitWallpaperCard() },
            rest = {
                Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
                    VersionsListCard(versions, version, actions, Modifier.fillMaxWidth().weight(0.56f))
                    HomeFeatures(actions, Modifier.fillMaxWidth().weight(0.44f))
                }
            }
        )
        SwappablePair(
            modifier = third.fillMaxWidth().height((row * 0.2f).coerceIn(176.dp, 320.dp)),
            swapped = AllSettings.cryoHomeSwapExtras.state,
            onSwap = { AllSettings.cryoHomeSwapExtras.save(it) },
            first = { m -> ExtrasCard(m) },
            second = { m -> QuickSettingsCard(actions, m) }
        )
    }
}

@Composable
private fun VersionAndAccount(account: Account?, version: Version?, latestRelease: String?, actions: CryoHomeActions, modifier: Modifier = Modifier) =
    Column(modifier, verticalArrangement = Arrangement.spacedBy(GAP)) {
        MinecraftVersionCard(version, latestRelease, actions, Modifier.fillMaxWidth().weight(1f))
        AccountCard(account, actions.openAccounts, if (account != null) actions.openWardrobe else actions.openAccounts, Modifier.fillMaxWidth().weight(1f))
    }

/** Modo Descanso: o cartão principal e o 9:16 em destaque, o resto some aos poucos e nada responde ao clique. */
@Composable
internal fun DesktopIdleHome(
    account: Account?, version: Version?, versions: List<Version>, isRefreshing: Boolean, latestRelease: String?, actions: CryoHomeActions, modifier: Modifier
) = Box(modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 14.dp)) {
        val portraitWidth = minOf(maxHeight * (9f / 16f), maxWidth * 0.34f)
        val side = maxWidth - portraitWidth - GAP
        val heroWidth = side * HERO_SHARE
        val heroHeight = (heroWidth * (9f / 16f)).coerceAtMost(maxHeight * 0.62f)
        val portraitLeft = AllSettings.cryoHomePortraitLeft.state
        val heroRight = AllSettings.cryoHomeHeroRight.state
        val portrait = @Composable { PortraitWallpaperCard(Modifier.width(portraitWidth).height(portraitWidth * (16f / 9f))) }
        val hero = @Composable { HeroCard(account, version, versions, isRefreshing, actions, Modifier.width(heroWidth).fillMaxHeight()) }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            if (portraitLeft) portrait()
            Column(Modifier.width(side).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(GAP)) {
                Row(Modifier.fillMaxWidth().height(heroHeight), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    if (!heroRight) hero()
                    val base = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(base.density * RESTING_SIZE, base.fontScale)) { VersionAndAccount(account, version, latestRelease, actions, Modifier.weight(1f).fillMaxHeight().alpha(RESTING_ALPHA)) }
                    if (heroRight) hero()
                }
                Box(
                    Modifier.fillMaxWidth().weight(1f).clipToBounds()
                        .graphicsLayer { alpha = RESTING_ALPHA; compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(Brush.verticalGradient(0.3f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                        }
                ) { VersionsListCard(versions, version, actions, Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).height(heroHeight * 0.9f)) }
            }
            if (!portraitLeft) portrait()
        }
    }
    //os cartões continuam visíveis, mas não recebem nada
    Box(Modifier.matchParentSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } })
}
