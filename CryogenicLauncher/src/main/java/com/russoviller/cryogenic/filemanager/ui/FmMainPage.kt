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

package com.russoviller.cryogenic.filemanager.ui

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.russoviller.cryogenic.filemanager.ui.components.FM_MORE_COLUMN
import com.russoviller.cryogenic.filemanager.ui.components.FM_DATE_COLUMN
import com.russoviller.cryogenic.filemanager.ui.components.FM_SIZE_COLUMN
import com.russoviller.cryogenic.filemanager.ui.components.fmEntryColumns
import com.russoviller.cryogenic.filemanager.ui.components.FmActionGrid
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.filemanager.config.FmConfig
import com.russoviller.cryogenic.filemanager.config.FmFavorites
import com.russoviller.cryogenic.filemanager.logic.editor.isKnownTextFile
import com.russoviller.cryogenic.filemanager.logic.entry.FmEntry
import com.russoviller.cryogenic.filemanager.logic.ops.ConflictResolution
import com.russoviller.cryogenic.filemanager.os.FmLog
import com.russoviller.cryogenic.filemanager.ui.components.FmAction
import com.russoviller.cryogenic.filemanager.ui.components.FmDock
import com.russoviller.cryogenic.filemanager.ui.components.FmDockContent
import com.russoviller.cryogenic.filemanager.ui.components.FmEntryArt
import com.russoviller.cryogenic.filemanager.ui.components.FmFilterField
import com.russoviller.cryogenic.filemanager.ui.components.FmGem
import com.russoviller.cryogenic.filemanager.ui.components.FmHeader
import com.russoviller.cryogenic.filemanager.ui.components.FmKeepInView
import com.russoviller.cryogenic.filemanager.ui.components.FmMark
import com.russoviller.cryogenic.filemanager.ui.components.FmNotice
import com.russoviller.cryogenic.filemanager.ui.components.FmPill
import com.russoviller.cryogenic.filemanager.ui.components.FmPlacesPanel
import com.russoviller.cryogenic.filemanager.ui.components.FmPlacesRow
import com.russoviller.cryogenic.filemanager.ui.components.FmPlate
import com.russoviller.cryogenic.filemanager.ui.components.FmSheet
import com.russoviller.cryogenic.filemanager.ui.components.FmSheetRow
import com.russoviller.cryogenic.filemanager.ui.components.FmTrail
import com.russoviller.cryogenic.filemanager.ui.components.fmEntryDetails
import com.russoviller.cryogenic.filemanager.ui.components.fmOpensAsText
import com.russoviller.cryogenic.filemanager.ui.components.rememberFmShortcuts
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmCompressDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmCompressOutputChoiceDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmConflictDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmCreateDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmDeleteConfirmDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmExtractDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmExtractPasswordDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmJumpDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmPropertyDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmRenameDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmSearchResultDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmSearchSetupDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmSearchTaskDialog
import com.russoviller.cryogenic.filemanager.ui.theme.FmAnimations
import com.russoviller.cryogenic.filemanager.viewmodel.DialogIntent
import com.russoviller.cryogenic.filemanager.viewmodel.FileManagerUiState
import com.russoviller.cryogenic.filemanager.viewmodel.FileManagerViewModel
import com.russoviller.cryogenic.filemanager.viewmodel.SearchUiState
import com.russoviller.cryogenic.filemanager.viewmodel.SortConfig
import com.russoviller.cryogenic.filemanager.viewmodel.applyVisibility
import com.russoviller.cryogenic.filemanager.viewmodel.entryPathKey
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.PullToRefreshLayout
import com.russoviller.cryogenic.ui.components.SimpleAlertDialog
import com.russoviller.cryogenic.ui.components.cryoSmokedGlass
import com.russoviller.cryogenic.utils.file.formatFileSize
import com.russoviller.cryogenic.utils.formatDate
import java.io.File
import java.nio.file.Path
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

private sealed interface FmOperation {
    data object None : FmOperation
    data class Create(val folder: Boolean) : FmOperation
    data class Jump(val currentPath: String) : FmOperation
    data class Rename(val entry: FmEntry) : FmOperation
    data class Property(val entry: FmEntry) : FmOperation
    data class DeleteConfirm(val count: Int) : FmOperation
    /** 未知格式文件点击编辑时的确认 */
    data class EditConfirm(val entry: FmEntry) : FmOperation
    data object RangeSelectHelp : FmOperation
}

/** O que a folha do lado está mostrando. */
private enum class FmPanel { NEW, SORT, MORE }

internal val WIDE_FROM = 640.dp

/** A altura da doca: o espaço que sobra no fim da lista para o último item não ficar embaixo dela. Na tela em pé ela tem duas linhas. */
internal fun fmDockRoom(wide: Boolean) = if (wide) 84.dp else 134.dp

/**
 * A página de arquivos: o caminho em cima, os atalhos do jogo de um lado e a lista no meio. Tocar num arquivo abre a folha com tudo o que
 * dá para fazer com ele; com vários selecionados (ou algo copiado), as ações ficam embaixo da lista.
 * @param snackHost os avisos, mostrados na barra de cima
 * @param contentAlpha transparência durante o gesto de voltar
 * @param chosenGame a pasta da versão escolhida no Launcher, para os atalhos
 */
@Composable
fun FmMainPage(
    vm: FileManagerViewModel,
    snackHost: SnackbarHostState,
    contentAlpha: Animatable<Float, AnimationVector1D>,
    chosenGame: File?,
    onOpenTrash: () -> Unit,
    onOpenEditor: (Path) -> Unit,
    onExit: () -> Unit,
    onToggleOrientation: () -> Unit
) {
    val uiState by vm.state.collectAsStateWithLifecycle()
    val searchUi by vm.searchUi.collectAsStateWithLifecycle()
    var operation by remember { mutableStateOf<FmOperation>(FmOperation.None) }
    val updateOperation: (FmOperation) -> Unit = { operation = it }
    var showWallpaper by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf<FmPanel?>(null) }
    /** a última folha aberta: o conteúdo dela continua enquanto ela sai da tela */
    var lastPanel by remember { mutableStateOf(FmPanel.NEW) }
    val openPanel: (FmPanel) -> Unit = { lastPanel = it; panel = it }
    /** null = a busca está fechada */
    var filter by remember(uiState.currentDir) { mutableStateOf<String?>(null) }
    /** o item tocado, com as ações dele na folha do lado */
    var focusKey by remember(uiState.currentDir) { mutableStateOf<String?>(null) }
    val focused = focusKey?.takeIf { !uiState.multiSelect }?.let { key -> uiState.rawList?.entries?.firstOrNull { entryPathKey(it) == key } }
    /** o último tocado: a folha dele continua escrita enquanto sai da tela */
    val lastFocused = remember { arrayOfNulls<FmEntry>(1) }
    if (focused != null) lastFocused[0] = focused

    //o voltar do celular fecha primeiro o que está aberto por cima
    val closeTop: (() -> Unit)? = when {
        panel != null -> ({ panel = null })
        focused != null -> ({ focusKey = null })
        filter != null -> ({ filter = null })
        else -> null
    }
    FmCloseOnBack(vm, closeTop)

    val root = uiState.rawList?.rootDir
    val atRoot = root != null && uiState.currentDir == root
    val currentFile = remember(uiState.currentDir) { uiState.currentDir?.toFile() }
    val shortcuts = rememberFmShortcuts(remember(root) { root?.toFile() }, currentFile, chosenGame)

    fun edit(entry: FmEntry) { focusKey = null; if (isKnownTextFile(entry.name)) onOpenEditor(entry.path) else updateOperation(FmOperation.EditConfirm(entry)) }

    BoxWithConstraints(Modifier.fillMaxSize().fmPageInsets()) {
        val wide = maxWidth >= WIDE_FROM
        Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val backLabel = stringResource(if (atRoot) R.string.fm_exit else R.string.fm_nav_back)
            FmHeader(
                backIcon = if (atRoot) R.drawable.ic_exit_to_app else R.drawable.ic_arrow_back, backLabel = backLabel, wide = wide,
                onBack = { if (!vm.goParent()) onExit() },
                actions = listOfNotNull(
                    FmAction(if (filter == null) R.drawable.ic_search else R.drawable.ic_close, stringResource(if (filter == null) R.string.generic_search else R.string.generic_close), enabled = !searchUi.running, active = filter != null) { filter = if (filter == null) "" else null },
                    FmAction(R.drawable.ic_add, stringResource(R.string.cryo_fm_new), main = true) { openPanel(FmPanel.NEW) },
                    FmAction(R.drawable.ic_more_horiz, stringResource(R.string.generic_more)) { openPanel(FmPanel.MORE) },
                    FmAction(R.drawable.ic_exit_to_app, stringResource(R.string.fm_exit), danger = true) { onExit() }.takeIf { wide && !atRoot }
                )
            ) {
                FmNotice(snackHost, Modifier.fillMaxWidth()) {
                    val typed = filter
                    if (typed != null) FmFilterField(typed, { filter = it }, onDeep = { if (typed.isNotBlank()) vm.submitSearch(typed.trim(), false) }, Modifier.fillMaxWidth())
                    else FmTrail(root, uiState.currentDir, stringResource(R.string.cryo_fm_root), vm::navigateTo, Modifier.fillMaxWidth())
                }
            }
            if (!wide) FmPlacesRow(shortcuts, currentFile, { vm.navigateTo(it.toPath()) })
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (wide) FmPlacesPanel(shortcuts, currentFile, { vm.navigateTo(it.toPath()) }, onOpenTrash)
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    Box(Modifier.fillMaxSize().cryoSmokedGlass(24.dp, depth = 0.9f, glow = false)) {
                        FmFiles(vm, uiState, filter.orEmpty(), focused, contentAlpha, fmDockRoom(wide), onFocus = { focusKey = it?.let(::entryPathKey) }, onNew = { openPanel(FmPanel.NEW) })
                    }
                    FmDock(dockContent(vm, uiState, updateOperation), wide)
                }
            }
        }
        val item = focused ?: lastFocused[0]
        FmSheet(focused != null, "", { focusKey = null }, head = { if (item != null) ItemHead(item) }) { if (item != null) FmActionGrid(itemActions(vm, item, ::edit, { focusKey = null }, updateOperation)) }
        FmSheet(panel != null, stringResource(when (lastPanel) { FmPanel.NEW -> R.string.cryo_fm_new; FmPanel.SORT -> R.string.cryo_fm_sort; FmPanel.MORE -> R.string.generic_more }), { panel = null }) {
            /** quase tudo aqui leva para outro lugar: fecha a folha e faz */
            fun leave(action: () -> Unit): () -> Unit = { panel = null; action() }
            when (lastPanel) {
                FmPanel.NEW -> {
                    FmSheetRow(R.drawable.ic_create_new_folder_filled, stringResource(R.string.cryo_fm_new_folder), onClick = leave { updateOperation(FmOperation.Create(folder = true)) })
                    FmSheetRow(R.drawable.ic_draft_filled, stringResource(R.string.cryo_fm_new_file), onClick = leave { updateOperation(FmOperation.Create(folder = false)) })
                    FmSheetRow(R.drawable.ic_upload, stringResource(R.string.fm_import_file), onClick = leave { vm.showImportFilesDialog() })
                    FmSheetRow(R.drawable.ic_folder_filled, stringResource(R.string.fm_import_dir), onClick = leave { vm.showImportDirDialog() })
                }
                FmPanel.SORT -> SortRows(uiState.sortConfig, vm::setSortConfig)
                FmPanel.MORE -> {
                    FmSheetRow(R.drawable.ic_sort, stringResource(R.string.cryo_fm_sort)) { openPanel(FmPanel.SORT) }
                    FmSheetRow(R.drawable.ic_select_all, stringResource(R.string.fm_select_all), onClick = leave { focusKey = null; vm.selectAll() })
                    FmSheetRow(R.drawable.ic_visibility_outlined, stringResource(R.string.fm_show_hidden), active = uiState.showHidden, trailing = { FmMark(uiState.showHidden) }) { vm.toggleHidden() }
                    FmSheetRow(R.drawable.ic_refresh, stringResource(R.string.cryo_fm_refresh), onClick = leave { vm.refresh() })
                    FmSheetRow(R.drawable.ic_delete_filled, stringResource(R.string.fm_trash), onClick = leave(onOpenTrash))
                    FmSheetRow(R.drawable.ic_keyboard_arrow_right, stringResource(R.string.fm_jump_to), onClick = leave { updateOperation(FmOperation.Jump(uiState.currentDir?.toString() ?: "")) })
                    FmSheetRow(R.drawable.ic_image_filled, stringResource(R.string.cryo_fm_wallpaper_tool), onClick = leave { showWallpaper = true })
                    FmSheetRow(R.drawable.ic_mobile_rotate_filled, stringResource(R.string.cryo_fm_rotate), onClick = leave(onToggleOrientation))
                    FmSheetRow(R.drawable.ic_document_search_filled, stringResource(R.string.cryo_fm_external), onClick = leave { vm.browseInExternalManager() })
                    FmSheetRow(R.drawable.ic_swipe, stringResource(R.string.fm_range_select_help), onClick = leave { updateOperation(FmOperation.RangeSelectHelp) })
                    if (!wide) FmSheetRow(R.drawable.ic_exit_to_app, stringResource(R.string.fm_exit), onClick = leave(onExit))
                }
            }
        }
    }

    if (showWallpaper) com.russoviller.cryogenic.filemanager.ui.components.FmWallpaperDialog(onDismiss = { showWallpaper = false })
    FmMainDialogs(vm = vm, uiState = uiState, searchUi = searchUi, operation = operation, updateOperation = updateOperation, onOpenEditor = onOpenEditor)
}

/** Entrega ao voltar do celular o que está aberto por cima da página ([close] = null: nada). */
@Composable
internal fun FmCloseOnBack(vm: FileManagerViewModel, close: (() -> Unit)?) {
    val latest by rememberUpdatedState(close)
    DisposableEffect(vm, close != null) {
        val mine: (() -> Unit)? = if (close != null) ({ latest?.invoke() }) else null
        if (mine != null) vm.closeOnBack = mine
        onDispose { if (mine != null && vm.closeOnBack === mine) vm.closeOnBack = null }
    }
}

/**
 * As margens da página. Deitada, as barras do sistema ficam escondidas e só aparecem de passagem: contar com elas fazia a página inteira
 * encolher e os arquivos mudarem de lugar sempre que um menu abria.
 */
@Composable
internal fun Modifier.fmPageInsets(): Modifier {
    val upright = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    return windowInsetsPadding(if (upright) WindowInsets.safeDrawing else WindowInsets.displayCutout.union(WindowInsets.captionBar).union(WindowInsets.ime))
}

@Composable
private fun SortRows(config: SortConfig, onChange: (SortConfig) -> Unit) {
    listOf(
        Triple(FmConfig.SortField.NAME, R.drawable.ic_text_snippet_filled, R.string.fm_sort_name),
        Triple(FmConfig.SortField.SIZE, R.drawable.ic_archive_filled, R.string.fm_sort_size),
        Triple(FmConfig.SortField.MODIFIED, R.drawable.ic_schedule_outlined, R.string.fm_sort_modified)
    ).forEach { (field, icon, label) -> FmSheetRow(icon, stringResource(label), active = config.field == field, trailing = { FmMark(config.field == field) }) { onChange(config.copy(field = field)) } }
    FmSheetRow(R.drawable.ic_arrow_upward, stringResource(R.string.fm_sort_ascending), trailing = { FmMark(config.ascending) }) { onChange(config.copy(ascending = !config.ascending)) }
    FmSheetRow(R.drawable.ic_folder_filled, stringResource(R.string.fm_sort_folder_first), trailing = { FmMark(config.folderFirst) }) { onChange(config.copy(folderFirst = !config.folderFirst)) }
}

/** O item tocado, no alto da folha. */
@Composable
private fun ItemHead(entry: FmEntry) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    FmEntryArt(entry.path.toString(), entry.name, entry.isDirectory, size = 40.dp)
    Column {
        Text(entry.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black, color = Color.White, maxLines = 2, overflow = TextOverflow.MiddleEllipsis)
        Text(fmEntryDetails(entry), style = MaterialTheme.typography.labelSmall, color = CryoGlassColors.Frost.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Tudo o que dá para fazer com [entry]. */
@Composable
private fun itemActions(vm: FileManagerViewModel, entry: FmEntry, onEdit: (FmEntry) -> Unit, done: () -> Unit, updateOperation: (FmOperation) -> Unit): List<FmAction> {
    val context = LocalContext.current
    val favorite = entry.isDirectory && FmFavorites.paths.contains(entry.path.toAbsolutePath().toString())
    return listOfNotNull(
        FmAction(R.drawable.ic_edit_outlined, stringResource(R.string.generic_edit)) { done(); onEdit(entry) }.takeIf { fmOpensAsText(entry) },
        FmAction(R.drawable.ic_unarchive_filled, stringResource(R.string.fm_extract)) { done(); vm.showExtract(entry) }.takeIf { entry.archiveType != null },
        FmAction(R.drawable.ic_content_copy_filled, stringResource(R.string.generic_copy)) { vm.copyEntry(entry); done() },
        FmAction(R.drawable.ic_drive_file_move_filled, stringResource(R.string.cryo_fm_move)) { vm.cutEntry(entry); done() },
        FmAction(R.drawable.ic_edit_filled, stringResource(R.string.generic_rename)) { done(); updateOperation(FmOperation.Rename(entry)) },
        FmAction(R.drawable.ic_share_filled, stringResource(R.string.generic_share)) { done(); vm.showShare(entry) },
        FmAction(R.drawable.ic_archive_filled, stringResource(R.string.fm_archive)) { done(); vm.compressEntry(entry) },
        FmAction(R.drawable.ic_info_filled, stringResource(R.string.fm_property)) { done(); updateOperation(FmOperation.Property(entry)) },
        FmAction(if (favorite) R.drawable.ic_star_filled else R.drawable.ic_star_outlined, stringResource(if (favorite) R.string.cryo_fm_unfavorite else R.string.cryo_fm_favorite), active = favorite) { toggleFavorite(context, vm, entry) }.takeIf { entry.isDirectory },
        FmAction(R.drawable.ic_select_all, stringResource(R.string.cryo_fm_select_more)) { done(); vm.toggleSelection(entry) },
        FmAction(R.drawable.ic_delete_filled, stringResource(R.string.generic_delete), danger = true) { done(); vm.stageSingleDelete(entry); updateOperation(FmOperation.DeleteConfirm(1)) }
    )
}

/** O que a doca mostra: os selecionados, ou o que está copiado esperando um lugar. */
@Composable
private fun dockContent(vm: FileManagerViewModel, uiState: FileManagerUiState, updateOperation: (FmOperation) -> Unit): FmDockContent? {
    val copy = stringResource(R.string.generic_copy); val move = stringResource(R.string.cryo_fm_move); val delete = stringResource(R.string.generic_delete); val pack = stringResource(R.string.fm_archive)
    val picked = remember(uiState.selection, uiState.rawList) { uiState.rawList?.entries?.filter { entryPathKey(it) in uiState.selection }.orEmpty() }
    val clip = uiState.clipboard
    return when {
        uiState.multiSelect -> {
            val size = picked.filter { it.isFile }.sumOf { it.size }
            FmDockContent(
                key = "many", title = stringResource(R.string.fm_count_selected, uiState.selection.size), text = formatFileSize(size), onClose = { vm.clearSelection() }, closeLabel = stringResource(R.string.fm_clear_selection),
                art = { FmMark(true, 34.dp) },
                actions = listOf(
                    FmAction(R.drawable.ic_select_all, stringResource(R.string.fm_select_all)) { vm.selectAll() },
                    FmAction(R.drawable.ic_content_copy_filled, copy) { vm.bulkCopy(); vm.clearSelection() },
                    FmAction(R.drawable.ic_drive_file_move_filled, move) { vm.bulkCut(); vm.clearSelection() },
                    FmAction(R.drawable.ic_archive_filled, pack) { vm.bulkCompress() },
                    FmAction(R.drawable.ic_delete_filled, delete, danger = true) { updateOperation(FmOperation.DeleteConfirm(uiState.selection.size)) }
                )
            )
        }
        clip != null -> FmDockContent(
            key = "clip", onClose = { vm.clearClipboard() }, closeLabel = stringResource(R.string.generic_cancel),
            title = (if (clip.isCut) move else copy) + ": " + (clip.sources.singleOrNull()?.fileName?.toString() ?: stringResource(R.string.fm_trash_items, clip.sources.size)),
            text = stringResource(R.string.cryo_fm_paste_hint), art = { FmGem(if (clip.isCut) R.drawable.ic_drive_file_move_filled else R.drawable.ic_content_copy_filled, "", size = 34.dp, active = true) { } },
            actions = listOf(FmAction(R.drawable.ic_assignment_filled, stringResource(R.string.cryo_fm_paste_here), main = true) { vm.requestPaste() })
        )
        else -> null
    }
}

private fun toggleFavorite(context: android.content.Context, vm: FileManagerViewModel, entry: FmEntry) {
    val result = FmFavorites.toggle(entry.path.toAbsolutePath().toString())
    vm.notice(context.getString(when (result) { FmFavorites.Result.ADDED -> R.string.cryo_fm_favorite_added; FmFavorites.Result.REMOVED -> R.string.cryo_fm_favorite_removed; FmFavorites.Result.FULL -> R.string.cryo_fm_favorite_full }, FmFavorites.MAX))
}

/** A lista da pasta, uma linha por item. Na tela larga, com as colunas de tamanho e data. */
@Composable
private fun FmFiles(vm: FileManagerViewModel, uiState: FileManagerUiState, filter: String, focused: FmEntry?, contentAlpha: Animatable<Float, AnimationVector1D>, dock: Dp, onFocus: (FmEntry?) -> Unit, onNew: () -> Unit) {
    val raw = uiState.rawList
    val content = raw?.takeIf { !uiState.refreshing || it.currentDir == uiState.currentDir }
    PullToRefreshLayout(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = contentAlpha.value }, isRefreshing = false, enabled = !uiState.refreshing, onRefresh = vm::refresh) {
        AnimatedContent(content, contentKey = { it?.currentDir }, transitionSpec = { fadeIn(tween(FmAnimations.FADE_IN_MS)) togetherWith fadeOut(tween(FmAnimations.FADE_OUT_MS)) }, label = "fm-content") { state ->
            if (state == null) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = CryoGlassColors.Ice) }; return@AnimatedContent }
            val entries = remember(state, uiState.sortConfig, uiState.showHidden, filter) {
                applyVisibility(state.entries, uiState.sortConfig, uiState.showHidden).let { all -> if (filter.isBlank()) all else all.filter { it.name.contains(filter.trim(), ignoreCase = true) } }
            }
            if (entries.isEmpty()) FmEmpty(filtered = filter.isNotBlank(), onNew = onNew) else FmGrid(entries, filter, uiState, vm, focused, dock, onFocus)
        }
        //enquanto a pasta é lida de novo, um toque não pode cair num item que está para sair do lugar
        if (uiState.refreshing) Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } })
    }
}

@Composable
private fun FmGrid(entries: List<FmEntry>, filter: String, uiState: FileManagerUiState, vm: FileManagerViewModel, focused: FmEntry?, dock: Dp, onFocus: (FmEntry?) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val table = maxWidth >= TABLE_FROM
    val clip = uiState.clipboard
    val cut = remember(clip) { if (clip?.isCut == true) clip.sources.map { it.normalize().toAbsolutePath().toString() }.toSet() else emptySet() }
    val list = rememberLazyListState()
    //veio de um resultado da busca: vai até ele e deixa aceso um instante
    val found = uiState.locateHighlightPath?.normalize()?.toAbsolutePath()?.toString()
    LaunchedEffect(found, entries) {
        val at = found?.let { key -> entries.indexOfFirst { entryPathKey(it) == key } } ?: return@LaunchedEffect
        if (at >= 0) { list.scrollToItem(at); delay(FmAnimations.LOCATE_HIGHLIGHT_MS.milliseconds); vm.consumeLocateHighlight() }
    }
    //mudou o que se procura ou a ordem: a lista recomeça do alto
    val order = filter to uiState.sortConfig; val shown = remember { arrayOf(order) }
    LaunchedEffect(order) { if (shown[0] != order) { shown[0] = order; list.scrollToItem(0) } }
    val focusKey = focused?.let(::entryPathKey)
    FmKeepInView(list, uiState.selection.singleOrNull(), dock)
    Column(Modifier.fillMaxSize()) {
        if (table) FmColumnTitles(uiState.sortConfig, vm::setSortConfig)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(), state = list,
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = if (table) 4.dp else 8.dp, bottom = if (uiState.multiSelect || clip != null) dock else 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            items(entries, key = { it.path.toString() }, contentType = { "item" }) { entry ->
                val key = entryPathKey(entry)
                FmPlate(
                    title = entry.name, details = if (table) "" else fmEntryDetails(entry), columns = if (table) fmEntryColumns(entry) else null, faded = key in cut,
                    selected = key in uiState.selection || key == focusKey || key == found, selecting = uiState.multiSelect, swipe = { onFocus(null); vm.swipeRangeSelect(entry) },
                    onClick = { if (uiState.multiSelect) vm.toggleSelection(entry) else if (entry.isDirectory) { onFocus(null); vm.enterDirectory(entry) } else onFocus(entry) },
                    onHold = { if (!uiState.multiSelect) onFocus(null); vm.toggleSelection(entry) },
                    onMore = { onFocus(entry) },
                    art = { FmEntryArt(entry.path.toString(), entry.name, entry.isDirectory) }
                )
            }
            if (entries.size > 1 && !uiState.multiSelect) item(contentType = "hint") {
                Text(stringResource(R.string.cryo_fm_select_hint), Modifier.fillMaxWidth().padding(vertical = 8.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = CryoGlassColors.Frost.copy(alpha = 0.6f))
            }
        }
    }
}

/** a partir de que largura a lista tem colunas */
private val TABLE_FROM = 520.dp

/** Os nomes das colunas. Tocar num deles ordena por ele; tocar de novo inverte a ordem. */
@Composable
private fun FmColumnTitles(config: SortConfig, onChange: (SortConfig) -> Unit) = Row(
    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp).height(28.dp), verticalAlignment = Alignment.CenterVertically
) {
    @Composable
    fun title(field: FmConfig.SortField, label: Int, modifier: Modifier, end: Boolean) {
        val on = config.field == field
        Row(
            modifier.fillMaxHeight().clip(RoundedCornerShape(10.dp)).clickable { onChange(if (on) config.copy(ascending = !config.ascending) else config.copy(field = field)) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp, if (end) Alignment.End else Alignment.Start)
        ) {
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium, fontWeight = if (on) FontWeight.Black else FontWeight.SemiBold, color = if (on) CryoGlassColors.Ice else CryoGlassColors.Frost.copy(alpha = 0.75f), maxLines = 1)
            if (on) Icon(painterResource(R.drawable.ic_arrow_upward), null, Modifier.size(13.dp).graphicsLayer { rotationZ = if (config.ascending) 0f else 180f }, tint = CryoGlassColors.Ice)
        }
    }
    title(FmConfig.SortField.NAME, R.string.fm_sort_name, Modifier.weight(1f), end = false)
    title(FmConfig.SortField.SIZE, R.string.fm_sort_size, Modifier.width(FM_SIZE_COLUMN), end = true)
    title(FmConfig.SortField.MODIFIED, R.string.fm_sort_modified, Modifier.width(FM_DATE_COLUMN), end = true)
    Box(Modifier.width(FM_MORE_COLUMN + 11.dp))
}

@Composable
private fun FmEmpty(filtered: Boolean, onNew: () -> Unit) = Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
    Icon(painterResource(if (filtered) R.drawable.ic_search else R.drawable.ic_cryo_snowflake), null, Modifier.size(46.dp), tint = CryoGlassColors.Ice.copy(alpha = 0.7f))
    Text(stringResource(if (filtered) R.string.fm_search_empty else R.string.fm_empty_dir), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
    if (!filtered) FmPill(R.drawable.ic_add, stringResource(R.string.cryo_fm_new), onClick = onNew)
}

@Composable
private fun FmMainDialogs(
    vm: FileManagerViewModel,
    uiState: FileManagerUiState,
    searchUi: SearchUiState,
    operation: FmOperation,
    updateOperation: (FmOperation) -> Unit,
    onOpenEditor: (Path) -> Unit
) {
    val intent = uiState.dialogIntent

    fun grantReadPermissions(uris: List<Uri>) {
        val resolver = vm.appContext().contentResolver
        for (uri in uris) {
            runCatching {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    // 处理 SAF 选择导入完整目录
    val safDirLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        if (uri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                vm.appContext().contentResolver.takePersistableUriPermission(uri, flags)
            }.onFailure {
                FmLog.warn("FmMainDialogs", "takePersistableUriPermission failed for $uri", it)
            }
            when (intent) {
                DialogIntent.CompressOutputPick -> vm.onCompressOutputPicked(uri)
                DialogIntent.ExtractOutputPick -> vm.onExtractOutputPicked(uri)
                DialogIntent.ImportDir -> vm.onImportDir(uri)
                else -> Unit
            }
        } else {
            when (intent) {
                DialogIntent.CompressOutputPick -> vm.onCompressOutputPickedCancelled()
                DialogIntent.ExtractOutputPick -> vm.onExtractOutputPickedCancelled()
                DialogIntent.ImportDir -> vm.onImportCancelled()
                else -> Unit
            }
        }
    }

    // 处理 SAF 导入文件
    val safFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (data != null) {
            val uris = ArrayList<Uri>()
            val clipData = data.clipData
            if (clipData != null) {
                for (i in 0 until clipData.itemCount) {
                    clipData.getItemAt(i)?.uri?.let { uris.add(it) }
                }
            } else {
                data.data?.let { uris.add(it) }
            }
            grantReadPermissions(uris)
            vm.onImportFiles(uris)
        } else {
            vm.onImportCancelled()
        }
    }
    LaunchedEffect(intent) {
        when (intent) {
            DialogIntent.CompressOutputPick,
            DialogIntent.ExtractOutputPick,
            DialogIntent.ImportDir -> {
                val pickIntent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                    addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    )
                }
                safDirLauncher.launch(pickIntent)
            }
            DialogIntent.ImportFiles -> {
                val pickIntent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                safFilesLauncher.launch(pickIntent)
            }
            else -> Unit
        }
    }

    when (intent) {
        is DialogIntent.Search -> FmSearchSetupDialog(
            initialKeyword = searchUi.lastKeyword,
            onDismiss = { vm.dismissDialog() },
            onSearch = { keyword, caseSensitive -> vm.submitSearch(keyword, caseSensitive) }
        )

        is DialogIntent.SearchTask -> FmSearchTaskDialog(
            searchUi = searchUi,
            onCancel = { vm.cancelCurrentTask() }
        )

        is DialogIntent.SearchResult -> FmSearchResultDialog(
            searchUi = searchUi,
            onDismiss = { vm.dismissDialog() },
            onClear = { vm.clearSearch() },
            onResumeSearch = { vm.backToSearchSetup() },
            onSelect = { hit -> vm.navigateToSearchHit(hit) }
        )

        is DialogIntent.CompressSetup -> FmCompressDialog(
            defaultName = intent.defaultName,
            onDismiss = { vm.dismissDialog() },
            onConfirm = { name, options -> vm.onCompressSetupConfirmed(name, intent.sources, options) }
        )

        DialogIntent.CompressOutputChoice -> FmCompressOutputChoiceDialog(
            onDismiss = { vm.dismissDialog() },
            onCurrentDir = { vm.onCompressOutputChoiceCurrent() },
            onSaf = { vm.onCompressOutputChoiceSaf() }
        )

        DialogIntent.CompressOutputPick -> {
            // SAF 选择器已由 LaunchedEffect 启动
        }

        is DialogIntent.CompressConflict -> FmConflictDialog(
            conflictName = intent.fileName,
            totalConflicts = 1,
            onSkip = { vm.resolveCompressConflict(ConflictResolution.SKIP) },
            onOverwrite = { vm.resolveCompressConflict(ConflictResolution.OVERWRITE) },
            onKeepBoth = { vm.resolveCompressConflict(ConflictResolution.KEEP_BOTH) }
        )

        is DialogIntent.ExtractSetup -> FmExtractDialog(
            archiveName = intent.archiveName,
            onDismiss = { vm.dismissDialog() },
            onConfirm = { independent -> vm.onExtractSetupConfirmed(independent) }
        )

        is DialogIntent.ExtractPassword -> FmExtractPasswordDialog(
            errorText = intent.errorText,
            onDismiss = { vm.dismissDialog() },
            onConfirm = { password -> vm.onExtractPasswordConfirmed(password) }
        )

        DialogIntent.ExtractOutputChoice -> FmCompressOutputChoiceDialog(
            onDismiss = { vm.dismissDialog() },
            onCurrentDir = { vm.onExtractOutputChoiceCurrent() },
            onSaf = { vm.onExtractOutputChoiceSaf() }
        )

        DialogIntent.ExtractOutputPick -> {
            // SAF 选择器已由 LaunchedEffect 启动
        }

        is DialogIntent.ExtractConflict -> FmConflictDialog(
            conflictName = intent.name,
            totalConflicts = 1,
            onSkip = { vm.resolveExtractConflict(ConflictResolution.SKIP) },
            onOverwrite = { vm.resolveExtractConflict(ConflictResolution.OVERWRITE) },
            onKeepBoth = { vm.resolveExtractConflict(ConflictResolution.KEEP_BOTH) }
        )

        DialogIntent.ImportFiles -> {
            // SAF 选择器已由 LaunchedEffect 启动
        }
        DialogIntent.ImportDir -> {
            // SAF 选择器已由 LaunchedEffect 启动
        }

        is DialogIntent.PasteConflict -> {
            val req = intent.request
            val idx = intent.currentIndex
            val conflict = req.conflicts.getOrNull(idx)
            if (conflict == null) {
                vm.dismissDialog()
            } else {
                FmConflictDialog(
                    conflictName = conflict.source.fileName?.toString() ?: "",
                    totalConflicts = req.conflicts.count { it != null },
                    onSkip = { vm.resolvePasteConflict(ConflictResolution.SKIP) },
                    onOverwrite = { vm.resolvePasteConflict(ConflictResolution.OVERWRITE) },
                    onKeepBoth = { vm.resolvePasteConflict(ConflictResolution.KEEP_BOTH) }
                )
            }
        }

        is DialogIntent.TrashRestoreConflict -> {
            // 由回收站页分派
        }

        else -> {}
    }

    when (operation) {
        FmOperation.None -> Unit

        is FmOperation.Create -> FmCreateDialog(
            folder = operation.folder,
            onDismiss = { updateOperation(FmOperation.None) },
            onConfirm = { name -> vm.submitCreate(name, isFolder = operation.folder) { success -> if (success) updateOperation(FmOperation.None) } }
        )

        is FmOperation.Jump -> FmJumpDialog(
            currentPath = operation.currentPath,
            onDismiss = { updateOperation(FmOperation.None) },
            onConfirm = { target ->
                updateOperation(FmOperation.None)
                vm.submitJump(target)
            }
        )

        is FmOperation.Rename -> FmRenameDialog(
            entry = operation.entry,
            initialName = operation.entry.name,
            isFile = operation.entry.isDirectory.not(),
            onDismiss = { updateOperation(FmOperation.None) },
            onConfirm = { newName ->
                vm.submitRename(operation.entry, newName) {
                    updateOperation(FmOperation.None)
                }
            },
            validate = { _, candidate -> vm.validateRename(operation.entry, candidate) }
        )

        is FmOperation.Property -> {
            val entry = operation.entry
            if (entry.isDirectory) {
                // 启动异步扫描，对话框关闭时停止
                LaunchedEffect(entry.path) {
                    vm.startDirectoryScan(entry.path)
                }
            }
            DisposableEffect(entry.path) {
                onDispose { vm.stopDirectoryScan() }
            }
            val dirScan by vm.dirScan.collectAsStateWithLifecycle()
            FmPropertyDialog(
                name = entry.name,
                path = entry.path.toString(),
                isDirectory = entry.isDirectory,
                sizeText = formatFileSize(entry.size),
                modifiedText = formatDate(entry.modifiedMs),
                dirScan = if (entry.isDirectory) dirScan else null,
                onDismiss = { updateOperation(FmOperation.None) }
            )
        }

        is FmOperation.DeleteConfirm -> FmDeleteConfirmDialog(
            count = operation.count,
            onDismiss = {
                vm.cancelStagedDelete()
                updateOperation(FmOperation.None)
            },
            onConfirm = { toTrash ->
                vm.deleteSelected(toTrash)
                updateOperation(FmOperation.None)
            }
        )

        FmOperation.RangeSelectHelp -> SimpleAlertDialog(
            title = stringResource(R.string.fm_range_select_help),
            text = stringResource(R.string.fm_range_select_help_text),
            onDismiss = { updateOperation(FmOperation.None) }
        )

        is FmOperation.EditConfirm -> SimpleAlertDialog(
            title = stringResource(R.string.fm_edit_unknown_title),
            text = stringResource(R.string.fm_edit_unknown_message),
            onConfirm = {
                updateOperation(FmOperation.None)
                onOpenEditor(operation.entry.path)
            },
            onDismiss = { updateOperation(FmOperation.None) }
        )
    }
}
