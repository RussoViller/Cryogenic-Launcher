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

package com.russoviller.cryogenic.filemanager.ui.components

import android.text.format.DateUtils
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.filemanager.logic.entry.FmEntry
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.utils.file.formatFileSize
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val PICTURES = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
private val NOT_TEXT = PICTURES + setOf("jar", "apk", "mp3", "wav", "ogg", "flac", "m4a", "aac", "mp4", "mkv", "avi", "mov", "webm", "so", "dll", "exe", "class", "dat", "mca", "nbt", "litematic", "ttf", "otf")

private fun extension(name: String) = name.substringAfterLast('.', "").lowercase()

/** Vale a pena oferecer o editor de texto? Num mod ou numa imagem ele só mostraria letras embaralhadas. */
fun fmOpensAsText(entry: FmEntry) = entry.isFile && entry.archiveType == null && extension(entry.name) !in NOT_TEXT

/** O ícone do tipo; numa imagem, a própria imagem. */
@Composable
fun FmEntryArt(path: String?, name: String, isDirectory: Boolean, modifier: Modifier = Modifier, size: Dp = 36.dp) = Box(modifier.size(size), contentAlignment = Alignment.Center) {
    FmIcons.IconFor(name = name, isDirectory = isDirectory)
    if (path != null && !isDirectory && extension(name) in PICTURES) AsyncImage(File(path), null, Modifier.fillMaxSize().clip(RoundedCornerShape(11.dp)), contentScale = ContentScale.Crop)
}

private val folderSizes = LruCache<String, Pair<Long, Int>>(256)

/** Quantos itens tem na pasta, contado fora da tela e guardado até ela mudar. */
@Composable
private fun folderItems(entry: FmEntry): Int? {
    val key = entry.path.toString()
    val count by produceState(folderSizes.get(key)?.takeIf { it.first == entry.modifiedMs }?.second, key, entry.modifiedMs) {
        if (value == null) value = withContext(Dispatchers.IO) { entry.path.toFile().list()?.size }?.also { folderSizes.put(key, entry.modifiedMs to it) }
    }
    return count
}

/** Tamanho (ou quantos itens) e quando mudou, curto o bastante para caber sempre. */
@Composable
fun fmEntryDetails(entry: FmEntry): String = fmEntryColumns(entry).toList().filter { it.isNotEmpty() }.joinToString("  ·  ")

/** As duas coisas separadas, para as colunas da lista. */
@Composable
fun fmEntryColumns(entry: FmEntry): Pair<String, String> {
    val size = if (entry.isDirectory) folderItems(entry)?.let { stringResource(R.string.fm_trash_items, it) }.orEmpty() else formatFileSize(entry.size)
    return size to fmShortDate(LocalContext.current, entry.modifiedMs)
}

fun fmShortDate(context: android.content.Context, time: Long, withTime: Boolean = false): String =
    DateUtils.formatDateTime(context, time, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_NUMERIC_DATE or DateUtils.FORMAT_SHOW_YEAR or if (withTime) DateUtils.FORMAT_SHOW_TIME else 0)

/**
 * Traz para cima da doca o item que ela taparia. Os outros itens não saem do lugar quando o tocado já está à vista.
 * @param key a chave do item na lista, ou null quando nada foi tocado
 */
@Composable
fun FmKeepInView(list: LazyListState, key: Any?, dock: Dp) {
    val density = LocalDensity.current
    LaunchedEffect(key) {
        if (key == null) return@LaunchedEffect
        val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return@LaunchedEffect
        val hidden = item.offset + item.size - (list.layoutInfo.viewportEndOffset - with(density) { dock.toPx() })
        if (hidden > 0f) { withFrameNanos { }; list.animateScrollBy(hidden) }
    }
}

/** Largura das colunas de tamanho e de data, à direita do nome, e do botão no fim da linha. */
val FM_SIZE_COLUMN = 92.dp
val FM_DATE_COLUMN = 92.dp
val FM_MORE_COLUMN = 42.dp

/**
 * Um arquivo ou pasta, numa linha só: o ícone, o nome e, na tela larga, o tamanho e a data em colunas ([columns]). Na tela estreita eles
 * vão embaixo do nome ([details]). O botão no fim mostra o que dá para fazer com ele.
 */
@Composable
fun FmPlate(
    title: String, details: String, selected: Boolean, selecting: Boolean, modifier: Modifier = Modifier, columns: Pair<String, String>? = null, faded: Boolean = false, swipe: (() -> Unit)? = null,
    onClick: () -> Unit, onHold: () -> Unit, onMore: () -> Unit, art: @Composable () -> Unit
) {
    val pull = rememberFmSwipeTriggerState()
    val alpha by animateFloatAsState(if (faded) 0.5f else 1f, label = "plate")
    Row(
        modifier = modifier.zIndex(if (pull.isDragging) 1f else 0f).fillMaxWidth().then(if (swipe != null) Modifier.fmSwipeTrigger(pull, true, swipe) else Modifier)
            .then(if (selected) Modifier.fmFlat(14.dp, active = true) else Modifier.clip(RoundedCornerShape(14.dp)))
            .combinedClickable(onClick = onClick, onLongClick = onHold).heightIn(min = 48.dp).padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(Modifier.alpha(alpha)) { art() }
        Column(Modifier.weight(1f).alpha(alpha).padding(vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.sp), fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            if (columns == null) Text(details, style = MaterialTheme.typography.labelSmall, color = CryoGlassColors.Frost.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (columns != null) Row(Modifier.alpha(alpha)) {
            for ((text, width) in listOf(columns.first to FM_SIZE_COLUMN, columns.second to FM_DATE_COLUMN)) Text(
                text, Modifier.width(width), textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = CryoGlassColors.Frost.copy(alpha = 0.85f)
            )
        }
        Box(Modifier.width(FM_MORE_COLUMN).height(48.dp).clip(RoundedCornerShape(14.dp)).then(if (selecting) Modifier else Modifier.clickable(onClick = onMore)), contentAlignment = Alignment.Center) {
            if (selecting) FmMark(selected) else Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.generic_more), Modifier.size(21.dp), tint = CryoGlassColors.Ice)
        }
    }
}
