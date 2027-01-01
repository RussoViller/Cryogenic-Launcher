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

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.assistant.closet.HyokaCloset
import com.russoviller.cryogenic.assistant.closet.HyokaItem
import com.russoviller.cryogenic.assistant.closet.WearSlot
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoGlass
import com.russoviller.cryogenic.ui.components.cryoGradient

/**
 * O vestiário da Hyoka: fica no lugar do chat, com ela à vista do lado para a pessoa ver a troca na hora. Uma aba de skins e uma para cada
 * parte dela que aceita acessório.
 */
@Composable
internal fun WardrobePanel(modifier: Modifier, onClose: () -> Unit, onShop: () -> Unit) {
    BackHandler(onBack = onClose)
    var tab by rememberSaveable { mutableStateOf(WearSlot.SKIN) }
    Column(
        modifier.cryoGlass(shape = RoundedCornerShape(26.dp), cornerRadius = 26.dp, opaque = true).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(40.dp).clip(CircleShape).cryoBackground(cryoGradient()), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_cryo_shirt), null, Modifier.size(22.dp), tint = CryoGlassColors.Deep)
            }
            Text(
                stringResource(R.string.cryo_closet_title), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black, brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Ice)))
            )
            RoundIcon(R.drawable.ic_cryo_cart, onClick = onShop)
            RoundIcon(R.drawable.ic_close, onClick = onClose)
        }
        SlotTabs(tab) { tab = it }
        AnimatedContent(
            tab, Modifier.weight(1f).fillMaxWidth(), label = "closet",
            transitionSpec = {
                val way = if (targetState.ordinal > initialState.ordinal) 1 else -1
                (slideInHorizontally(tween(240)) { it / 6 * way } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(160)) { -it / 8 * way } + fadeOut(tween(120)))
            }
        ) { slot ->
            val items = HyokaItem.entries.filter { it.slot == slot }
            if (items.isEmpty()) NothingHere(slot)
            else LazyVerticalGrid(
                GridCells.Adaptive(118.dp), Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
            ) { items(items, key = { it.id }) { ClosetCard(it, onShop) } }
        }
    }
}

@Composable
private fun SlotTabs(tab: WearSlot, pick: (WearSlot) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.Black.copy(alpha = 0.22f)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (slot in WearSlot.entries) {
            val on by animateFloatAsState(if (slot == tab) 1f else 0f, tween(200), label = "slot")
            Column(
                Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(20.dp)).then(if (slot == tab) Modifier.cryoBackground(cryoGradient()) else Modifier).clickable { pick(slot) }.padding(horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically)
            ) {
                val color = lerp(CryoGlassColors.Frost, CryoGlassColors.Deep, on)
                Icon(painterResource(slot.icon), null, Modifier.size(20.dp), tint = color)
                Text(stringResource(slot.title), maxLines = 1, overflow = TextOverflow.Ellipsis, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, lineHeight = 13.sp, shadow = null))
            }
        }
    }
}

/** Uma skin ou um acessório. Trancado, o toque leva para a loja, que é onde o código entra. */
@Composable
private fun ClosetCard(item: HyokaItem, onShop: () -> Unit) {
    val mine = HyokaCloset.has(item)
    val wearing = HyokaCloset.wearing(item.slot) == item
    val skin = item.slot == WearSlot.SKIN
    val shape = RoundedCornerShape(20.dp)
    val edge by animateFloatAsState(if (wearing) 1f else 0f, tween(220), label = "wearing")
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f + 0.06f * edge))
            .border((1f + edge).dp, Brush.verticalGradient(listOf(lerp(CryoGlassColors.Ice.copy(alpha = 0.30f), Color.White, edge), lerp(CryoGlassColors.Ice.copy(alpha = 0.18f), CryoGlassColors.Ice, edge))), shape)
            .clickable {
                when {
                    !mine -> onShop()
                    !item.ready -> {}
                    wearing && !skin -> HyokaCloset.takeOff(item.slot)
                    else -> HyokaCloset.wear(item)
                }
            }
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(if (skin) 0.94f else 1.25f).clip(RoundedCornerShape(15.dp))
                .background(Brush.verticalGradient(listOf(lerp(CryoGlassColors.Ice, Color.White, 0.30f).copy(alpha = 0.55f), CryoGlassColors.Navy.copy(alpha = 0.75f)))),
            contentAlignment = Alignment.Center
        ) {
            if (item.picture != null) Image(
                painterResource(item.picture), null, Modifier.fillMaxSize().drawWithContent { drawContent(); if (!mine) drawRect(Color.Black.copy(alpha = 0.38f)) }, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
                colorFilter = if (mine) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.35f) })
            ) else Icon(painterResource(item.slot.icon), null, Modifier.size(44.dp), tint = Color.White.copy(alpha = if (mine) 1f else 0.45f))
            if (!mine) Box(Modifier.size(42.dp).clip(CircleShape).background(CryoGlassColors.Deep.copy(alpha = 0.78f)).border(1.4.dp, Color.White.copy(alpha = 0.8f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_cryo_lock), null, Modifier.size(20.dp), tint = Color.White)
            }
        }
        Text(stringResource(item.title), Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)
        //o que dá para fazer com ela agora
        val (says, strong) = when {
            !mine -> R.string.cryo_closet_locked to false
            !item.ready -> R.string.cryo_closet_soon to false
            wearing -> (if (skin) R.string.cryo_closet_wearing else R.string.cryo_closet_take_off) to true
            else -> R.string.cryo_closet_wear to false
        }
        val button = mine && item.ready
        Box(
            Modifier.fillMaxWidth().height(if (button) 30.dp else 34.dp).clip(RoundedCornerShape(50))
                .then(if (!button) Modifier else if (strong) Modifier.cryoBackground(cryoGradient()) else Modifier.background(Color.White.copy(alpha = 0.10f)).border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.5f), RoundedCornerShape(50))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                stringResource(says), Modifier.padding(horizontal = 6.dp), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                color = if (strong) CryoGlassColors.Deep else if (button) Color.White else CryoGlassColors.Frost.copy(alpha = 0.85f), fontWeight = if (button) FontWeight.Black else FontWeight.Medium,
                style = (if (button) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, lineHeight = 13.sp)).copy(shadow = null)
            )
        }
    }
}

@Composable
private fun NothingHere(slot: WearSlot) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
        Box(Modifier.size(76.dp).clip(CircleShape).background(CryoGlassColors.Ice.copy(alpha = 0.12f)).border(1.4.dp, CryoGlassColors.Ice.copy(alpha = 0.40f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(slot.icon), null, Modifier.size(38.dp), tint = CryoGlassColors.Ice)
        }
        Text(stringResource(R.string.cryo_closet_empty), color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.cryo_closet_empty_hint), Modifier.padding(horizontal = 24.dp), color = CryoGlassColors.Frost.copy(alpha = 0.8f), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
    }
}
