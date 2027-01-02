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

import android.graphics.BitmapFactory
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.russoviller.cryogenic.assistant.closet.HyokaLook
import com.russoviller.cryogenic.assistant.closet.HyokaPack
import com.russoviller.cryogenic.ui.components.CryoSpec
import com.russoviller.cryogenic.ui.components.cryoGlass
import com.russoviller.cryogenic.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/** As cores da sala com a Hyoka de Verão: areia e coral em cima do mar. */
internal val BeachColors = CryoSpec(
    ice = Color(0xFFFFDC92), iceSoft = Color(0xFFFFF0C4), aurora = Color(0xFFFF9F73), frost = Color(0xFFFFF6E2), deep = Color(0xFF05303F), navy = Color(0xFF0E6480),
    gradient = listOf(Color(0xFFFFF0C4), Color(0xFFFFD27A), Color(0xFFFFA873))
)

/** Os desenhos da praia, que vêm no pacote da skin: o cenário, as folhas do coqueiro e o fundo dos painéis. */
@Immutable
internal class BeachArt(val scene: ImageBitmap?, val palm: ImageBitmap?, val panel: ImageBitmap?)

/** A sala está na praia? (null = é a de sempre) */
internal val LocalBeach = staticCompositionLocalOf<BeachArt?> { null }

@Composable
internal fun rememberBeach(look: HyokaLook, pack: HyokaPack?): BeachArt? {
    val art by produceState(BeachArt(null, null, null), pack) {
        fun picture(name: String) = runCatching { pack?.bytes(name)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap() }.onFailure { Logger.warning("CompanionBeach", "$name not decoded", it) }.getOrNull()
        if (pack != null) value = withContext(Dispatchers.IO) { BeachArt(picture("ui/scene.webp"), picture("ui/palm.webp"), picture("ui/panel.webp")) }
    }
    return if (look == HyokaLook.SUMMER) art else null
}

/** O mar, a areia e o coqueiro atrás da sala inteira. As folhas balançam devagar com a brisa. */
@Composable
internal fun BeachScene(art: BeachArt) {
    val wind = rememberInfiniteTransition(label = "wind")
    val sway by wind.animateFloat(-1f, 1f, infiniteRepeatable(tween(3_800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sway")
    BoxWithConstraints(Modifier.fillMaxSize()) {
        art.scene?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.BottomStart) }
        art.palm?.let {
            val tall = maxHeight * 0.62f
            Image(it, null, Modifier.height(tall).aspectRatio(it.width.toFloat() / it.height, matchHeightConstraintsFirst = true).graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0f); rotationZ = sway * 1.1f; scaleX = 1.02f; scaleY = 1.02f + sway * 0.006f
            })
        }
    }
}

/** O painel da sala (chat e vestiário): o vidro de sempre, ou o fundo do mar com a areia embaixo. */
@Composable
internal fun Modifier.roomPanel(radius: Dp): Modifier {
    val shape = RoundedCornerShape(radius); val art = LocalBeach.current ?: return cryoGlass(shape = shape, cornerRadius = radius, opaque = true)
    val sea = art.panel
    return clip(shape).drawBehind {
        drawRect(Brush.verticalGradient(listOf(BeachColors.navy, BeachColors.deep)))
        if (sea != null) {
            //enche o painel sem esticar, com a areia sempre embaixo
            val s = max(size.width / sea.width, size.height / sea.height); val w = (size.width / s).roundToInt().coerceAtMost(sea.width); val h = (size.height / s).roundToInt().coerceAtMost(sea.height)
            drawImage(sea, IntOffset(sea.width - w, sea.height - h), IntSize(w, h), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        }
    }.border(2.dp, Brush.linearGradient(listOf(Color(0xFFFFF3D0), Color(0xFFFFC978), Color(0x88FFE7B8), Color(0xFFFFB98A), Color(0xFFFFF3D0))), shape)
}
