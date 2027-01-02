package com.russoviller.cryogenic.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import com.russoviller.cryogenic.setting.AllSettings

// Adaptado da moldura PlagPunk do Plag Launcher (TokitoStyle.kt)
val PlagPunkCut = CutCornerShape(topStart = 10.dp, topEnd = 3.dp, bottomEnd = 8.dp, bottomStart = 3.dp)

private val plagLed = listOf(
    Color(0xFFFF8A00), Color(0xFF7B4DFF), Color(0xFFFF5A36),
    Color(0xFFB4FF39), Color(0xFF3EA6FF), Color(0xFFFF8A00)
)

fun Modifier.plagPunkFrame(shape: Shape): Modifier = composed {
    if (!AllSettings.plagPunkFrame.state) return@composed Modifier
    val pulse = rememberInfiniteTransition(label = "punk").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse), label = "punk"
    )
    Modifier.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = Path().apply { addOutline(outline) }
        onDrawWithContent {
            drawContent()
            val p = pulse.value
            val brush = Brush.linearGradient(plagLed, Offset(0f, p * 120f), Offset(280f, (1f - p) * 160f))
            val stroke = 2.dp.toPx()
            clipPath(path) {
                drawPath(path, plagLed[0].copy(alpha = 0.05f + p * 0.08f), style = Stroke(stroke * 5))
                drawPath(path, brush, style = Stroke(stroke * 2))
            }
            // faixas diagonais nos cantos, só em painéis grandes
            if (size.height > 72.dp.toPx()) {
                val band = (size.width * 0.035f).coerceIn(7.dp.toPx(), 15.dp.toPx())
                for (i in 0..4) {
                    val x = size.width * 0.07f + i * band * 0.72f
                    drawLine(brush, Offset(x, size.height * 0.04f), Offset(x + band * 0.72f, size.height * 0.11f), stroke)
                    drawLine(
                        brush,
                        Offset(size.width - x - band * 0.72f, size.height * 0.89f),
                        Offset(size.width - x, size.height * 0.96f),
                        stroke
                    )
                }
            }
        }
    }
}
