package com.russoviller.cryogenic.ui.components

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.*
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.game.account.AccountsManager
import java.io.File

@Composable
fun PlagTopBar(entries: List<CryoNavEntry>) {
    Row(
        Modifier.fillMaxWidth().padding(6.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        entries.forEach { e ->
            val colors = MaterialTheme.colorScheme
            Surface(
                onClick = e.onClick,
                shape = PlagPunkCut,
                color = if (e.selected) colors.primary else colors.surface.copy(alpha = 0.8f),
                contentColor = if (e.selected) colors.onPrimary else colors.onSurface,
                modifier = Modifier.plagPunkFrame(PlagPunkCut)
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(e.icon, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(e.label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

// Toque: escolher o fundo do cartão. Segurar: voltar ao padrão.
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlagPlayerCard() {
    val context = LocalContext.current
    val custom = File(context.filesDir, "plag_card_bg")
    var version by remember { mutableIntStateOf(0) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { i -> custom.outputStream().use { o -> i.copyTo(o) } }
            }
            version++
        }
    }
    val account by AccountsManager.currentAccountFlow.collectAsState()
    val background = remember(version) { BitmapFactory.decodeFile(custom.path)?.asImageBitmap() }
    val skin = account?.getSkinFile()?.let { f -> remember(f.path, f.lastModified()) { BitmapFactory.decodeFile(f.path)?.asImageBitmap() } }
    val cape = account?.getCapeFile()?.let { f -> remember(f.path, f.lastModified()) { BitmapFactory.decodeFile(f.path)?.asImageBitmap() } }
    Box(
        Modifier.width(150.dp).fillMaxHeight().padding(8.dp).plagPunkFrame(PlagPunkCut).clip(PlagPunkCut)
            .combinedClickable(onClick = { picker.launch("image/*") }, onLongClick = { custom.delete(); version++ })
    ) {
        if (background != null) Image(background, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Image(painterResource(R.drawable.img_cryo_card_wallpapers), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Canvas(Modifier.fillMaxSize().padding(12.dp)) { if (skin != null) drawPlayer(skin, cape) }
    }
}

private fun DrawScope.drawPlayer(skin: ImageBitmap, cape: ImageBitmap?) {
    val u = minOf(size.width / (if (cape != null) 27f else 16f), size.height / 32f)
    val x0 = (size.width - (if (cape != null) 27 else 16) * u) / 2
    val y0 = (size.height - 32 * u) / 2
    fun part(img: ImageBitmap, sx: Int, sy: Int, w: Int, h: Int, x: Int, y: Int) {
        val f = maxOf(img.width / 64, 1)
        drawImage(
            img,
            srcOffset = IntOffset(sx * f, sy * f),
            srcSize = IntSize(w * f, h * f),
            dstOffset = IntOffset((x0 + x * u).toInt(), (y0 + y * u).toInt()),
            dstSize = IntSize((w * u).toInt() + 1, (h * u).toInt() + 1),
            filterQuality = FilterQuality.None
        )
    }
    part(skin, 8, 8, 8, 8, 4, 0)
    part(skin, 20, 20, 8, 12, 4, 8)
    part(skin, 44, 20, 4, 12, 0, 8)
    part(skin, 44, 20, 4, 12, 12, 8)
    part(skin, 4, 20, 4, 12, 4, 20)
    part(skin, 4, 20, 4, 12, 8, 20)
    if (cape != null) part(cape, 1, 1, 10, 16, 17, 8)
}
