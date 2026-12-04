package com.russoviller.cryogenic.ui.screens.content.download.assets.elements

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.game.download.assets.platform.Platform
import com.russoviller.cryogenic.game.download.assets.platform.PlatformClasses
import com.russoviller.cryogenic.game.download.assets.platform.PlatformDisplayLabel
import com.russoviller.cryogenic.game.download.assets.platform.PlatformFilterCode
import com.russoviller.cryogenic.game.download.assets.platform.PlatformSearchData
import com.russoviller.cryogenic.game.download.assets.platform.PlatformSortField
import com.russoviller.cryogenic.game.version.mod.InstalledMod
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.CryoTag
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoBorderBrush
import com.russoviller.cryogenic.ui.components.cryoGradient
import com.russoviller.cryogenic.ui.components.cryoLiquid
import com.russoviller.cryogenic.ui.components.cryoLiquidRim
import com.russoviller.cryogenic.game.download.assets.favorites.FavoriteProjectsRepository
import com.russoviller.cryogenic.game.download.assets.utils.getMcmodTitle
import com.russoviller.cryogenic.utils.animation.getAnimateTween
import com.russoviller.cryogenic.utils.formatNumberByLocale
import org.jackhuang.hmcl.addon.AddonProjectInfo

/*
 * "Cryo Discover": visual próprio do Cryogenic para as telas de download.
 * Barra de comando em pílula (busca, plataforma, ordem, filtros), resultados em grade de cartões
 * verticais e paginação flutuante. Tudo com cantos redondos por igual.
 */

/** Fundo de vidro arredondado usado pelas peças do Discover. */
@Composable
internal fun Modifier.discoverGlass(radius: androidx.compose.ui.unit.Dp = 24.dp, strong: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    val liquid = cryoLiquid
    return this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(
                    CryoGlassColors.Navy.copy(alpha = if (strong) 0.92f else 0.78f),
                    CryoGlassColors.Deep.copy(alpha = if (strong) 0.95f else 0.85f)
                )
            )
        )
        .border(1.dp, if (liquid) cryoLiquidRim(0.55f) else Brush.linearGradient(listOf(CryoGlassColors.Ice.copy(alpha = 0.45f), CryoGlassColors.Ice.copy(alpha = 0.10f))), shape)
}

/**
 * Barra de comando: campo de busca grande, troca de plataforma, ordem e o botão que abre o painel
 * de filtros (com o número de filtros ativos).
 */
@Composable
fun DiscoverCommandBar(
    modifier: Modifier = Modifier,
    searchName: String,
    onSearchNameChange: (String) -> Unit,
    onSearch: () -> Unit,
    enablePlatform: Boolean,
    platform: Platform,
    onPlatformChange: (Platform) -> Unit,
    sortField: PlatformSortField,
    onSortFieldChange: (PlatformSortField) -> Unit,
    activeFilters: Int,
    filtersOpen: Boolean,
    onToggleFilters: () -> Unit
) {
    val focus = LocalFocusManager.current
    Row(
        modifier = modifier
            .height(56.dp)
            .discoverGlass(28.dp, strong = true)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        //busca
        Row(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.22f))
                .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.25f), CircleShape)
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(modifier = Modifier.size(20.dp), painter = painterResource(R.drawable.ic_search), contentDescription = null, tint = CryoGlassColors.Ice)
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (searchName.isEmpty()) {
                    Text(
                        text = stringResource(R.string.download_assets_filter_search_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = CryoGlassColors.Frost.copy(alpha = 0.5f),
                        maxLines = 1
                    )
                }
                BasicTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = searchName,
                    onValueChange = onSearchNameChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelLarge.copy(color = Color.White),
                    cursorBrush = SolidColor(CryoGlassColors.Ice),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onSearch() })
                )
            }
            if (searchName.isNotEmpty()) {
                DiscoverOrb(iconRes = R.drawable.ic_close, size = 30, active = false) {
                    onSearchNameChange("")
                    onSearch()
                }
            }
            DiscoverOrb(iconRes = R.drawable.ic_arrow_right_rounded, size = 36, active = true) {
                focus.clearFocus()
                onSearch()
            }
        }
        //plataforma
        if (enablePlatform) {
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.22f))
                    .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.25f), CircleShape)
                    .padding(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Platform.available.forEach { p ->
                    val selected = p == platform
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(CircleShape)
                            .then(if (selected) Modifier.cryoBackground(cryoGradient()) else Modifier)
                            .clickable(enabled = !selected) { onPlatformChange(p) }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = p.displayName,
                            style = MaterialTheme.typography.labelMedium.copy(shadow = null),
                            fontWeight = FontWeight.Black,
                            color = if (selected) CryoGlassColors.Deep else CryoGlassColors.Frost,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        //ordem
        var sortOpen by remember { mutableStateOf(false) }
        Box {
            DiscoverPill(
                iconRes = R.drawable.ic_sort,
                text = stringResource(sortField.getDisplayName()),
                active = false,
                onClick = { sortOpen = true }
            )
            DropdownMenu(
                expanded = sortOpen,
                onDismissRequest = { sortOpen = false },
                shape = RoundedCornerShape(18.dp),
                containerColor = CryoGlassColors.Deep
            ) {
                PlatformSortField.entries.forEach { field ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(field.getDisplayName()),
                                fontWeight = if (field == sortField) FontWeight.Black else FontWeight.Normal,
                                color = if (field == sortField) CryoGlassColors.Ice else Color.White
                            )
                        },
                        onClick = {
                            sortOpen = false
                            if (field != sortField) onSortFieldChange(field)
                        }
                    )
                }
            }
        }
        //filtros
        Box {
            DiscoverPill(
                iconRes = R.drawable.ic_filter_alt_outlined,
                text = stringResource(R.string.cryo_discover_filters),
                active = filtersOpen,
                onClick = onToggleFilters
            )
            if (activeFilters > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(CryoGlassColors.Aurora)
                        .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = activeFilters.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, shadow = null),
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/** Faixa com os filtros ativos (toque no X para tirar). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoverActiveFilters(
    modifier: Modifier = Modifier,
    gameVersion: String,
    onClearVersion: () -> Unit,
    categories: List<PlatformFilterCode>,
    onRemoveCategory: (PlatformFilterCode) -> Unit,
    modloader: PlatformDisplayLabel?,
    onClearLoader: () -> Unit
) {
    if (gameVersion.isBlank() && categories.isEmpty() && modloader == null) return
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (gameVersion.isNotBlank()) RemovableChip(gameVersion, onClearVersion)
        modloader?.let { RemovableChip(it.getDisplayName(), onClearLoader) }
        categories.forEach { c -> RemovableChip(stringResource(c.getDisplayName())) { onRemoveCategory(c) } }
    }
}

@Composable
private fun RemovableChip(text: String, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(CircleShape)
            .background(CryoGlassColors.Ice.copy(alpha = 0.16f))
            .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.6f), CircleShape)
            .clickable(onClick = onRemove)
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
        Icon(modifier = Modifier.size(14.dp), painter = painterResource(R.drawable.ic_close), contentDescription = null, tint = CryoGlassColors.Ice)
    }
}

@Composable
internal fun DiscoverOrb(iconRes: Int, size: Int, active: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .then(
                if (active) Modifier.cryoBackground(cryoGradient())
                else Modifier.background(CryoGlassColors.Ice.copy(alpha = 0.12f))
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            modifier = Modifier.size((size * 0.55f).dp),
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (active) CryoGlassColors.Deep else CryoGlassColors.Ice
        )
    }
}

@Composable
private fun DiscoverPill(iconRes: Int, text: String, active: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(44.dp)
            .clip(CircleShape)
            .then(
                if (active) Modifier.cryoBackground(cryoGradient())
                else Modifier.background(Color.Black.copy(alpha = 0.22f))
            )
            .border(1.dp, CryoGlassColors.Ice.copy(alpha = if (active) 0.9f else 0.3f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(modifier = Modifier.size(18.dp), painter = painterResource(iconRes), contentDescription = null, tint = if (active) CryoGlassColors.Deep else CryoGlassColors.Ice)
        Text(
            modifier = Modifier.widthIn(max = 110.dp),
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(shadow = null),
            fontWeight = FontWeight.Bold,
            color = if (active) CryoGlassColors.Deep else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


/** Grade de resultados (cartões verticais). */
@Composable
fun DiscoverGrid(
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(),
    classes: PlatformClasses,
    data: List<Pair<PlatformSearchData, AddonProjectInfo?>>,
    swapToDownload: (Platform, projectId: String, iconUrl: String?) -> Unit,
    installedInfo: ((Platform, projectId: String) -> InstalledMod?)?
) {
    val context = LocalContext.current
    LazyVerticalGrid(
        modifier = modifier,
        state = state,
        columns = GridCells.Adaptive(250.dp),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(data, key = { it.first.platform().name + it.first.platformId() }) { (item, mcmod) ->
            val platform = remember(item) { item.platform() }
            val iconUrl = remember(item) { item.platformIconUrl() }
            val categories = remember(item, classes) { item.platformCategories(classes)?.sortedWith { o1, o2 -> o1.index() - o2.index() } }
            DiscoverCard(
                platform = platform,
                title = mcmod.getMcmodTitle(item.platformTitle(), context),
                description = item.platformDescription(),
                iconUrl = iconUrl,
                author = item.platformAuthor(),
                downloads = item.platformDownloadCount(),
                modloaders = item.platformModLoaders(),
                categories = categories,
                isInstalled = installedInfo?.invoke(platform, item.platformId()) != null,
                isFavorite = FavoriteProjectsRepository.isFavorite(platform, item.platformId()),
                onFavoriteClick = { FavoriteProjectsRepository.toggle(item, classes) },
                onClick = { swapToDownload(platform, item.platformId(), iconUrl) }
            )
        }
    }
}

/**
 * Cartão vertical do Discover: ícone grande + título/autor em cima, descrição, etiquetas e no
 * rodapé os downloads, instalado e favorito.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoverCard(
    modifier: Modifier = Modifier,
    platform: Platform,
    title: String,
    description: String,
    iconUrl: String?,
    author: String?,
    downloads: Long,
    modloaders: List<PlatformDisplayLabel>?,
    categories: List<PlatformFilterCode>?,
    isInstalled: Boolean,
    isFavorite: Boolean,
    onFavoriteClick: (() -> Unit)?,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val scale = remember { Animatable(0.94f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, getAnimateTween()) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp)
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .discoverGlass(24.dp)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AssetsIcon(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.5.dp, cryoBorderBrush(), RoundedCornerShape(18.dp)),
                size = 56.dp,
                iconUrl = iconUrl
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                author?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = CryoGlassColors.Ice.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            onFavoriteClick?.let { fav ->
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isFavorite) Color(0xFFFF6B8A).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f))
                        .border(1.dp, if (isFavorite) Color(0xFFFF8FA6) else CryoGlassColors.Ice.copy(alpha = 0.3f), CircleShape)
                        .clickable(onClick = fav),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        modifier = Modifier.size(18.dp),
                        painter = painterResource(if (isFavorite) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_outlined),
                        contentDescription = null,
                        tint = if (isFavorite) Color(0xFFFF8FA6) else CryoGlassColors.Frost
                    )
                }
            }
        }
        Text(
            modifier = Modifier.weight(1f),
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = CryoGlassColors.Frost.copy(alpha = 0.78f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            maxLines = 1
        ) {
            modloaders?.take(3)?.forEach { CryoTag(text = it.getDisplayName(), accent = CryoGlassColors.Ice) }
            categories?.take(2)?.forEach { CryoTag(text = stringResource(it.getDisplayName()), muted = true) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .cryoBackground(cryoGradient())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(modifier = Modifier.size(14.dp), painter = painterResource(R.drawable.ic_download_2_outlined), contentDescription = null, tint = CryoGlassColors.Deep)
                Text(
                    text = formatNumberByLocale(context, downloads),
                    style = MaterialTheme.typography.labelMedium.copy(shadow = null),
                    fontWeight = FontWeight.Black,
                    color = CryoGlassColors.Deep
                )
            }
            Spacer(Modifier.weight(1f))
            if (isInstalled) InstalledModBadge()
            Text(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.07f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                text = platform.displayName,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.Bold,
                color = CryoGlassColors.Frost.copy(alpha = 0.8f),
                maxLines = 1
            )
        }
    }
}
