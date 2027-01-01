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

package com.russoviller.cryogenic.ui.screens.content.download

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.game.version.installed.VersionsManager
import com.russoviller.cryogenic.ui.components.CryoButton
import com.russoviller.cryogenic.ui.components.CryoDialog
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.CryoTonalButton
import com.russoviller.cryogenic.ui.components.ImePanContainer
import com.russoviller.cryogenic.ui.components.cryoGlass
import com.russoviller.cryogenic.ui.components.cryoGradient
import com.russoviller.cryogenic.ui.components.imePanAnchor
import com.russoviller.cryogenic.ui.components.rememberDialogMaxHeight
import com.russoviller.cryogenic.ui.screens.content.elements.isVersionNameInvalid

/**
 * O nome com que o modpack vai aparecer em Versões. O campo já vem com um nome que dá para usar: se [name] é de uma versão que existe,
 * ele ganha um número no fim, e Instalar funciona com um toque. Antes vinha o nome repetido, e confirmar não fazia nada.
 */
@Composable
fun ModpackVersionNameDialog(
    name: String,
    onConfirmVersionName: (String) -> Unit,
    onCancel: () -> Unit,
    game: String? = null,
    loader: String? = null,
    icon: String? = null
) {
    val suggestion = remember(name) { VersionsManager.freeName(name) }
    var value by remember(name) { mutableStateOf(suggestion) }
    val invalid = key(value) { isVersionNameInvalid(value) }
    val taken = remember(value) { value.isNotEmpty() && VersionsManager.isVersionExists(value, true) }
    val problem = when {
        value.isEmpty() -> stringResource(R.string.generic_cannot_empty)
        invalid != null -> invalid
        taken -> stringResource(R.string.versions_manage_install_exists)
        else -> null
    }
    CryoDialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        ImePanContainer(modifier = Modifier.heightIn(max = rememberDialogMaxHeight()).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier
                    .padding(12.dp)
                    .widthIn(max = 620.dp)
                    .fillMaxWidth(0.9f)
                    //fundo fechado: o texto da instalação não aparece misturado com o daqui
                    .cryoGlass(shape = CARD, cornerRadius = 30.dp, opaque = true)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                PackTile(icon, game, loader)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text(
                            text = stringResource(R.string.cryo_pack_name_title),
                            style = MaterialTheme.typography.titleLarge.copy(brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Ice))),
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = if (suggestion == name) stringResource(R.string.cryo_pack_name_hint) else stringResource(R.string.cryo_pack_name_taken, name),
                            style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp),
                            color = CryoGlassColors.Frost.copy(alpha = 0.8f)
                        )
                    }
                    NameField(value, { value = it }, problem != null, name)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val color = if (problem == null) CryoGlassColors.Aurora else MaterialTheme.colorScheme.error
                        Icon(painterResource(if (problem == null) R.drawable.ic_check else R.drawable.ic_close), null, Modifier.size(16.dp), tint = color)
                        Text(
                            modifier = Modifier.weight(1f, fill = false),
                            text = problem ?: stringResource(R.string.cryo_pack_name_free),
                            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        if (problem != null) Text(
                            modifier = Modifier.clip(CircleShape).background(CryoGlassColors.Ice.copy(alpha = 0.18f)).clickable(role = Role.Button) { value = suggestion }.padding(horizontal = 12.dp, vertical = 5.dp),
                            text = stringResource(R.string.cryo_pack_name_use, suggestion),
                            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black, color = CryoGlassColors.Ice, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CryoTonalButton(onClick = onCancel, modifier = Modifier.weight(1f).height(46.dp)) {
                            Text(stringResource(R.string.generic_cancel), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        CryoButton(onClick = { onConfirmVersionName(value) }, modifier = Modifier.weight(1.5f).height(46.dp), enabled = problem == null) {
                            Icon(painterResource(R.drawable.ic_download_2_filled), null, Modifier.size(20.dp))
                            Text(stringResource(R.string.cryo_install), Modifier.padding(start = 8.dp), fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

/** O que está sendo instalado: o ícone do modpack, a versão do Minecraft e o loader. */
@Composable
private fun PackTile(icon: String?, game: String?, loader: String?) {
    Column(Modifier.width(112.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .size(104.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(CryoGlassColors.Ice.copy(alpha = 0.55f), CryoGlassColors.Aurora.copy(alpha = 0.30f))))
                .border(1.5.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.7f), CryoGlassColors.Ice.copy(alpha = 0.3f))), RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(R.drawable.ic_package_2_outlined), null, Modifier.size(50.dp), tint = Color.White)
            if (icon != null) AsyncImage(model = icon, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        for (text in listOfNotNull(game?.takeIf { it.isNotEmpty() }?.let { "Minecraft $it" }, loader?.takeIf { it.isNotEmpty() })) Text(
            modifier = Modifier.clip(CircleShape).background(CryoGlassColors.Ice.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 3.dp),
            text = text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CryoGlassColors.Frost, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NameField(value: String, onChange: (String) -> Unit, error: Boolean, hint: String) {
    val focus = LocalFocusManager.current
    val edge by animateColorAsState(if (error) MaterialTheme.colorScheme.error else CryoGlassColors.Ice, tween(200), label = "edge")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .imePanAnchor()
            .clip(FIELD)
            .background(CryoGlassColors.Deep.copy(alpha = 0.75f))
            .border(1.5.dp, edge.copy(alpha = 0.85f), FIELD)
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(painterResource(R.drawable.ic_edit_outlined), null, Modifier.size(20.dp), tint = edge)
        BasicTextField(
            modifier = Modifier.weight(1f),
            value = value,
            onValueChange = { onChange(it.replace("\n", "")) },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(color = Color.White, fontWeight = FontWeight.Bold),
            cursorBrush = SolidColor(CryoGlassColors.Ice),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus(true) }),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.titleMedium, color = CryoGlassColors.Frost.copy(alpha = 0.4f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    field()
                }
            }
        )
        if (value.isNotEmpty()) Box(Modifier.size(38.dp).clip(CircleShape).clickable(role = Role.Button) { onChange("") }, contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.generic_clear), Modifier.size(18.dp), tint = CryoGlassColors.Frost.copy(alpha = 0.8f))
        }
    }
}

private val CARD = RoundedCornerShape(30.dp)
private val FIELD = RoundedCornerShape(18.dp)
