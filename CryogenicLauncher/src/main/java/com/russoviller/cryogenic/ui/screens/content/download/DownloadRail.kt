package com.russoviller.cryogenic.ui.screens.content.download

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoGlow
import com.russoviller.cryogenic.ui.components.cryoGradient
import com.russoviller.cryogenic.ui.screens.content.download.assets.elements.discoverGlass

class DownloadRailItem(
    val iconRes: Int,
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit
)

/**
 * Cryo Discover: as categorias de download num trilho vertical à esquerda (orbes redondos com o
 * nome embaixo), no lugar das abas em cima. Rola quando não cabe tudo.
 */
@Composable
fun DownloadCategoryRail(modifier: Modifier = Modifier, items: List<DownloadRailItem>) {
    Column(
        modifier = modifier
            .padding(start = 12.dp, top = 10.dp, bottom = 12.dp)
            .width(86.dp)
            .discoverGlass(30.dp, strong = true)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { item -> RailButton(item) }
    }
}

@Composable
private fun RailButton(item: DownloadRailItem) {
    val scale by animateFloatAsState(if (item.selected) 1f else 0.9f, label = "rail")
    val labelColor by animateColorAsState(if (item.selected) Color.White else CryoGlassColors.Frost.copy(alpha = 0.7f), label = "railText")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = item.onClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .then(if (item.selected) Modifier.cryoGlow(23.dp, selected = true, strength = 0.8f) else Modifier)
                .clip(CircleShape)
                .then(
                    if (item.selected) Modifier.cryoBackground(cryoGradient())
                    else Modifier.background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.02f))))
                )
                .border(1.dp, CryoGlassColors.Ice.copy(alpha = if (item.selected) 0.95f else 0.28f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                modifier = Modifier.size(22.dp),
                painter = painterResource(item.iconRes),
                contentDescription = item.label,
                tint = if (item.selected) CryoGlassColors.Deep else CryoGlassColors.Ice
            )
        }
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 11.sp),
            fontWeight = if (item.selected) FontWeight.Black else FontWeight.Bold,
            color = labelColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
