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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.filemanager.config.FmConfig
import com.russoviller.cryogenic.filemanager.logic.ops.ConflictResolution
import com.russoviller.cryogenic.filemanager.logic.trash.TrashItem
import com.russoviller.cryogenic.filemanager.ui.components.FmAction
import com.russoviller.cryogenic.filemanager.ui.components.FmDock
import com.russoviller.cryogenic.filemanager.ui.components.FmDockContent
import com.russoviller.cryogenic.filemanager.ui.components.FmEntryArt
import com.russoviller.cryogenic.filemanager.ui.components.FmHeader
import com.russoviller.cryogenic.filemanager.ui.components.FmKeepInView
import com.russoviller.cryogenic.filemanager.ui.components.FmMark
import com.russoviller.cryogenic.filemanager.ui.components.FmNotice
import com.russoviller.cryogenic.filemanager.ui.components.FmPlate
import com.russoviller.cryogenic.filemanager.ui.components.FmSheet
import com.russoviller.cryogenic.filemanager.ui.components.FmSheetRow
import com.russoviller.cryogenic.filemanager.ui.components.fmShortDate
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmConflictDialog
import com.russoviller.cryogenic.filemanager.ui.dialogs.FmTrashPropertyDialog
import com.russoviller.cryogenic.filemanager.viewmodel.DialogIntent
import com.russoviller.cryogenic.filemanager.viewmodel.FileManagerUiState
import com.russoviller.cryogenic.filemanager.viewmodel.FileManagerViewModel
import com.russoviller.cryogenic.filemanager.viewmodel.TrashListView
import com.russoviller.cryogenic.filemanager.viewmodel.TrashViewState
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.SimpleAlertDialog
import com.russoviller.cryogenic.ui.components.cryoSmokedGlass
import com.russoviller.cryogenic.utils.file.formatFileSize
import com.russoviller.cryogenic.utils.formatDate

private sealed interface FmTrashOperation {
    data object None : FmTrashOperation
    data class ItemDetail(val item: TrashItem) : FmTrashOperation
    data class RestoreConfirm(val item: TrashItem) : FmTrashOperation
    data class PurgeConfirm(val item: TrashItem) : FmTrashOperation
    data object RestoreAllConfirm : FmTrashOperation
    data object PurgeAllConfirm : FmTrashOperation
    data object ClearConfirm : FmTrashOperation
}

/** A lixeira, com o mesmo desenho da página de arquivos: tocar num item mostra o que dá para fazer com ele. */
@Composable
fun FmTrashScreen(
    vm: FileManagerViewModel,
    snackHost: SnackbarHostState,
    contentAlpha: Animatable<Float, AnimationVector1D>,
    onBack: () -> Unit,
    onExit: () -> Unit
) {
    val uiState by vm.state.collectAsStateWithLifecycle()
    var operation by remember { mutableStateOf<FmTrashOperation>(FmTrashOperation.None) }
    var sheet by remember { mutableStateOf(false) }
    val context = LocalContext.current; val grid = rememberLazyGridState()
    var focusId by remember { mutableStateOf<String?>(null) }
    val trash = uiState.trashView as? TrashViewState.Opened
    val list = trash?.trashListView ?: TrashListView()
    val raw = remember(trash?.rawItems) { trash?.rawItems.orEmpty().associateBy { it.uuid } }
    val picked = if (list.multiSelect) list.selection else setOfNotNull(focusId)
    LaunchedEffect(Unit) { vm.loadTrashList() }
    FmKeepInView(grid, picked.singleOrNull(), 92.dp)
    FmCloseOnBack(vm, when { sheet -> ({ sheet = false }); list.multiSelect -> ({ vm.clearTrashSelection() }); focusId != null -> ({ focusId = null }); else -> null })

    BoxWithConstraints(Modifier.fillMaxSize().fmPageInsets()) {
        val wide = maxWidth >= WIDE_FROM
        Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FmHeader(
                backIcon = R.drawable.ic_arrow_back, backLabel = stringResource(R.string.fm_nav_back), onBack = onBack, wide = wide,
                actions = listOf(
                    FmAction(R.drawable.ic_sort, stringResource(R.string.cryo_fm_sort)) { sheet = true },
                    FmAction(R.drawable.ic_refresh, stringResource(R.string.cryo_fm_refresh)) { vm.refreshTrashList() },
                    FmAction(R.drawable.ic_close, stringResource(R.string.fm_exit), danger = true) { onExit() }
                )
            ) {
                FmNotice(snackHost, Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(start = 6.dp)) {
                        Text(stringResource(R.string.fm_trash), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1)
                        Text(
                            stringResource(R.string.fm_trash_items, list.total) + "  ·  " + stringResource(R.string.fm_trash_size, formatFileSize(list.totalSize)),
                            style = MaterialTheme.typography.labelSmall, color = CryoGlassColors.Frost.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f).cryoSmokedGlass(24.dp, depth = 0.9f, glow = false).graphicsLayer { alpha = contentAlpha.value }) {
                when {
                    trash == null || list.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = CryoGlassColors.Ice)
                    list.items.isEmpty() -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(painterResource(R.drawable.ic_delete_outlined), null, Modifier.size(46.dp), tint = CryoGlassColors.Ice.copy(alpha = 0.7f))
                        Text(stringResource(R.string.fm_trash_empty), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(COLUMN_FROM), modifier = Modifier.fillMaxSize(), state = grid, contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = if (picked.isNotEmpty()) fmDockRoom(wide) else 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FmSheetRow(R.drawable.ic_restore_from_trash_filled, stringResource(R.string.fm_trash_restore_all_title), Modifier.weight(1f)) { operation = FmTrashOperation.RestoreAllConfirm }
                                FmSheetRow(R.drawable.ic_delete_forever_filled, stringResource(R.string.fm_trash_clear), Modifier.weight(1f)) { operation = FmTrashOperation.ClearConfirm }
                            }
                        }
                        items(list.items, key = { it.uuid }) { item ->
                            FmPlate(
                                title = if (item.corrupted) "${item.name} (${stringResource(R.string.fm_trash_corrupted)})" else item.name, details = stringResource(R.string.fm_trash_deleted_at, fmShortDate(context, item.deletedAt, withTime = true)),
                                selected = item.uuid in picked, selecting = list.multiSelect, swipe = { focusId = null; raw[item.uuid]?.let(vm::trashRangeSelect) },
                                onClick = { if (list.multiSelect) vm.toggleTrashSelection(item.uuid) else focusId = item.uuid.takeIf { it != focusId } },
                                onHold = { focusId = null; vm.toggleTrashSelection(item.uuid) }, onMore = { focusId = item.uuid.takeIf { it != focusId } },
                                art = { FmEntryArt(null, item.name, item.isFolder) }
                            )
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize().padding(8.dp)) {
            val one = picked.singleOrNull()?.let { raw[it] }
            val close = { if (list.multiSelect) vm.clearTrashSelection() else focusId = null }
            FmDock(
                when {
                    one != null -> FmDockContent(
                        key = one.uuid, title = one.meta.name, text = listOf(formatFileSize(one.size), fmShortDate(context, one.deletedAt, withTime = true)).joinToString("  ·  "), onClose = close, closeLabel = stringResource(R.string.generic_close),
                        art = { FmEntryArt(null, one.meta.name, one.isFolder) },
                        actions = listOfNotNull(
                            FmAction(R.drawable.ic_restore_from_trash_filled, stringResource(R.string.fm_trash_restore)) { close(); operation = FmTrashOperation.RestoreConfirm(one) },
                            FmAction(R.drawable.ic_info_filled, stringResource(R.string.fm_property)) { close(); operation = FmTrashOperation.ItemDetail(one) },
                            FmAction(R.drawable.ic_select_all, stringResource(R.string.cryo_fm_select_more)) { focusId = null; vm.toggleTrashSelection(one.uuid) }.takeIf { !list.multiSelect },
                            FmAction(R.drawable.ic_delete_forever_filled, stringResource(R.string.fm_trash_purge), danger = true) { close(); operation = FmTrashOperation.PurgeConfirm(one) }
                        )
                    )
                    picked.isNotEmpty() -> FmDockContent(
                        key = "many", title = stringResource(R.string.fm_count_selected, picked.size), text = formatFileSize(picked.sumOf { raw[it]?.size ?: 0L }), onClose = close, closeLabel = stringResource(R.string.fm_clear_selection),
                        art = { FmMark(true, 40.dp) },
                        actions = listOf(
                            FmAction(R.drawable.ic_select_all, stringResource(R.string.fm_select_all)) { vm.selectAllTrash() },
                            FmAction(R.drawable.ic_restore_from_trash_filled, stringResource(R.string.fm_trash_restore)) { operation = FmTrashOperation.RestoreAllConfirm },
                            FmAction(R.drawable.ic_delete_forever_filled, stringResource(R.string.fm_trash_purge), danger = true) { operation = FmTrashOperation.PurgeAllConfirm }
                        )
                    )
                    else -> null
                },
                wide
            )
        }
        FmSheet(sheet, stringResource(R.string.cryo_fm_sort), { sheet = false }) {
            val config = uiState.trashSortConfig
            listOf(Triple(FmConfig.TrashSortField.NAME, R.drawable.ic_text_snippet_filled, R.string.fm_sort_name), Triple(FmConfig.TrashSortField.DELETED, R.drawable.ic_schedule_outlined, R.string.fm_trash_sort_deleted)).forEach { (field, icon, label) ->
                FmSheetRow(icon, stringResource(label), active = config.field == field, trailing = { FmMark(config.field == field) }) { vm.setTrashSortConfig(config.copy(field = field)) }
            }
            FmSheetRow(R.drawable.ic_arrow_upward, stringResource(R.string.fm_sort_ascending), trailing = { FmMark(config.ascending) }) { vm.setTrashSortConfig(config.copy(ascending = !config.ascending)) }
            FmSheetRow(R.drawable.ic_folder_filled, stringResource(R.string.fm_sort_folder_first), trailing = { FmMark(config.folderFirst) }) { vm.setTrashSortConfig(config.copy(folderFirst = !config.folderFirst)) }
        }
    }

    TrashDialogs(vm = vm, uiState = uiState, trashOperation = operation, updateTrashOperation = { operation = it })
}

@Composable
private fun TrashDialogs(
    vm: FileManagerViewModel,
    uiState: FileManagerUiState,
    trashOperation: FmTrashOperation,
    updateTrashOperation: (FmTrashOperation) -> Unit
) {
    when (val intent = uiState.dialogIntent) {
        is DialogIntent.TrashRestoreConflict -> {
            val cur = intent.conflictItems.getOrNull(intent.pendingIndex)
            if (cur == null) {
                vm.dismissDialog()
                vm.trashRestore(intent.trashItems, intent.resolutions)
            } else {
                FmConflictDialog(
                    conflictName = cur.first.meta.name,
                    totalConflicts = intent.conflictItems.size,
                    onSkip = { vm.resolveTrashRestoreConflict(ConflictResolution.SKIP) },
                    onOverwrite = { vm.resolveTrashRestoreConflict(ConflictResolution.OVERWRITE) },
                    onKeepBoth = { vm.resolveTrashRestoreConflict(ConflictResolution.KEEP_BOTH) }
                )
            }
        }

        else -> {}
    }

    when (trashOperation) {
        FmTrashOperation.None -> {}

        is FmTrashOperation.ItemDetail -> {
            val item = trashOperation.item
            if (item.isFolder) {
                LaunchedEffect(item.uuid) {
                    vm.startDirectoryScan(item.contentDir)
                }
            }
            DisposableEffect(item.uuid) {
                onDispose { vm.stopDirectoryScan() }
            }

            val dirScan by vm.dirScan.collectAsStateWithLifecycle()
            FmTrashPropertyDialog(
                name = item.meta.name,
                sourcePath = item.meta.originalPath,
                isDirectory = item.isFolder,
                sizeText = formatFileSize(item.size),
                deletedText = formatDate(item.deletedAt),
                dirScan = if (item.isFolder) dirScan else null,
                onDismiss = { updateTrashOperation(FmTrashOperation.None) }
            )
        }

        is FmTrashOperation.RestoreConfirm -> SimpleAlertDialog(
            title = stringResource(R.string.fm_trash_restore_confirm_title),
            text = stringResource(R.string.fm_trash_restore_confirm_text, trashOperation.item.meta.name),
            onConfirm = {
                updateTrashOperation(FmTrashOperation.None)
                vm.restoreTrashItem(trashOperation.item)
            },
            onDismiss = { updateTrashOperation(FmTrashOperation.None) }
        )

        is FmTrashOperation.PurgeConfirm -> SimpleAlertDialog(
            title = stringResource(R.string.fm_trash_purge_confirm_title),
            text = stringResource(R.string.fm_trash_purge_confirm_text, trashOperation.item.meta.name),
            confirmText = stringResource(R.string.generic_delete),
            onConfirm = {
                updateTrashOperation(FmTrashOperation.None)
                vm.purgeTrashItem(trashOperation.item)
            },
            onDismiss = { updateTrashOperation(FmTrashOperation.None) }
        )

        FmTrashOperation.RestoreAllConfirm -> {
            val total = (uiState.trashView as? TrashViewState.Opened)?.trashListView?.total ?: 0
            val selected = vm.selectedTrashItems()
            SimpleAlertDialog(
                title = stringResource(R.string.fm_trash_restore_all_title),
                text = if (selected.isNotEmpty()) {
                    stringResource(R.string.fm_trash_restore_selected_text, selected.size)
                } else {
                    stringResource(R.string.fm_trash_restore_all_text, total)
                },
                onConfirm = {
                    updateTrashOperation(FmTrashOperation.None)
                    if (selected.isNotEmpty()) {
                        vm.beginTrashRestore(selected)
                    } else {
                        vm.trashRestoreAll()
                    }
                },
                onDismiss = { updateTrashOperation(FmTrashOperation.None) }
            )
        }

        FmTrashOperation.PurgeAllConfirm -> {
            val selected = vm.selectedTrashItems()
            SimpleAlertDialog(
                title = stringResource(R.string.fm_trash_purge_confirm_title),
                text = stringResource(R.string.fm_trash_purge_selected_text, selected.size),
                confirmText = stringResource(R.string.generic_delete),
                onConfirm = {
                    updateTrashOperation(FmTrashOperation.None)
                    vm.trashPurge(selected)
                },
                onDismiss = { updateTrashOperation(FmTrashOperation.None) }
            )
        }

        FmTrashOperation.ClearConfirm -> SimpleAlertDialog(
            title = stringResource(R.string.fm_trash_clear),
            text = stringResource(
                R.string.fm_trash_confirm_purge,
                (uiState.trashView as? TrashViewState.Opened)?.trashListView?.total ?: 0
            ),
            confirmText = stringResource(R.string.generic_delete),
            onConfirm = {
                updateTrashOperation(FmTrashOperation.None)
                vm.trashClear()
            },
            onDismiss = { updateTrashOperation(FmTrashOperation.None) }
        )
    }
}
