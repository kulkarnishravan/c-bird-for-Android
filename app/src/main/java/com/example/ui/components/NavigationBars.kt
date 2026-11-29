package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DirectoryLocation
import com.example.data.DirectoryStats
import com.example.data.DragActionMode
import com.example.data.FileFormatting
import com.example.data.QuickLocation
import com.example.data.SortDirection
import com.example.data.SortOption
import com.example.data.ViewMode
import com.example.ui.dragdrop.LocalDragDropController
import com.example.ui.dragdrop.folioDropTarget
import com.example.ui.theme.FolioThemeTokens

@Composable
fun FolioTopHeader(
    currentLocation: DirectoryLocation,
    stats: DirectoryStats,
    isOtgSupported: Boolean,
    canNavigateUp: Boolean,
    isSearchActive: Boolean,
    searchQuery: String,
    isSelectionMode: Boolean,
    selectedCount: Int,
    viewMode: ViewMode,
    sortOption: SortOption,
    sortDirection: SortDirection,
    dragActionMode: DragActionMode,
    isDarkTheme: Boolean,
    onNavigateUp: () -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSelection: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onToggleDragMode: () -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryGlow = MaterialTheme.colorScheme.secondary
    val extended = FolioThemeTokens.extended
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = 0.14f),
                            secondaryGlow.copy(alpha = 0.04f),
                            primaryGlow.copy(alpha = 0.0f)
                        ),
                        center = Offset(size.width * 0.15f, 0f),
                        radius = size.width * 0.9f
                    )
                )
            }
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        when {
            isSelectionMode -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClearSelection,
                        modifier = Modifier.testTag("clear_selection_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_clear_selection)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "$selectedCount selected",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    DragModePill(
                        dragActionMode = dragActionMode,
                        onToggle = onToggleDragMode
                    )
                }
            }

            isSearchActive -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onCloseSearch,
                            modifier = Modifier.testTag("close_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_close)
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_input"),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search inside ${currentLocation.name}...",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                inner()
                            }
                        )
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("clear_search_text_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_clear_search)
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canNavigateUp) {
                        IconButton(
                            onClick = onNavigateUp,
                            modifier = Modifier.testTag("header_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_navigate_up)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(extended.folderContainer, RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (currentLocation.isUsbHub) Icons.Rounded.Usb else Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (canNavigateUp) currentLocation.name else stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val headerSubtitle = when {
                            currentLocation.isUsbHub && !isOtgSupported -> "USB OTG · Device not compatible"
                            currentLocation.isUsbHub -> "USB OTG · ${stats.folderCount} ${if (stats.folderCount == 1) "drive" else "drives"} mounted"
                            else -> "${stats.folderCount} folders · ${stats.fileCount} files · ${FileFormatting.formatSize(stats.totalBytes)}"
                        }
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!currentLocation.isUsbHub) {
                        IconButton(
                            onClick = onOpenSearch,
                            modifier = Modifier.testTag("open_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.action_search)
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("toggle_theme_button")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = stringResource(R.string.action_toggle_theme),
                            tint = if (isDarkTheme) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (!currentLocation.isUsbHub) {
                    Spacer(Modifier.height(10.dp))

                    // Precision Controls Row: Drag Mode Pill + Sort + View Mode
                    Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DragModePill(
                        dragActionMode = dragActionMode,
                        onToggle = onToggleDragMode
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, extended.subtleBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { sortMenuExpanded = true }
                                    .testTag("sort_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                                        contentDescription = stringResource(R.string.action_sort),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = sortOption.name.lowercase().replaceFirstChar { it.uppercase() } +
                                            if (sortDirection == SortDirection.ASC) " ↑" else " ↓",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                SortOption.entries.forEach { option ->
                                    val selected = option == sortOption
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.name.lowercase().replaceFirstChar { it.uppercase() },
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        trailingIcon = {
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        },
                                        onClick = {
                                            sortMenuExpanded = false
                                            onSelectSort(option)
                                        }
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, extended.subtleBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onToggleViewMode)
                                .testTag("toggle_view_mode_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                                    contentDescription = stringResource(R.string.action_toggle_view),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
fun DragModePill(
    dragActionMode: DragActionMode,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = FolioThemeTokens.extended
    val isMove = dragActionMode == DragActionMode.MOVE
    val accent = if (isMove) MaterialTheme.colorScheme.primary else extended.copyAccent
    val container = if (isMove) extended.folderContainer else extended.copyContainer

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .testTag("drag_mode_toggle_button"),
        shape = RoundedCornerShape(10.dp),
        color = container,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isMove) Icons.Rounded.DriveFileMove else Icons.Rounded.ContentCopy,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (isMove) stringResource(R.string.label_drag_mode_move) else stringResource(R.string.label_drag_mode_copy),
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }
    }
}

/**
 * Interactive Breadcrumb trail where EVERY ancestor chip is also a live Drag-and-Drop target.
 */
@Composable
fun BreadcrumbStrip(
    breadcrumbs: List<DirectoryLocation>,
    onCrumbClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val dragController = LocalDragDropController.current
    val extended = FolioThemeTokens.extended
    val listState = rememberLazyListState()

    LaunchedEffect(breadcrumbs.size) {
        if (breadcrumbs.isNotEmpty()) {
            listState.animateScrollToItem(breadcrumbs.lastIndex)
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        itemsIndexed(breadcrumbs, key = { idx, item -> "crumb_${idx}_${item.key}" }) { index, crumb ->
            val isCurrent = index == breadcrumbs.lastIndex
            val targetId = "breadcrumb:${crumb.key}"
            val isValidHover = !isCurrent && dragController.isTargetValidHover(targetId)
            val isInvalidHover = !isCurrent && dragController.isTargetInvalidHover(targetId)

            val chipBg by animateColorAsState(
                targetValue = when {
                    isValidHover -> extended.successContainer
                    isInvalidHover -> extended.cutContainer
                    isCurrent -> MaterialTheme.colorScheme.surfaceContainerHigh
                    dragController.isDragging -> MaterialTheme.colorScheme.surfaceVariant
                    else -> MaterialTheme.colorScheme.surface
                },
                label = "crumbBg"
            )
            val chipBorder by animateColorAsState(
                targetValue = when {
                    isValidHover -> extended.success
                    isInvalidHover -> extended.cutAccent
                    isCurrent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    dragController.isDragging -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    else -> extended.subtleBorder
                },
                label = "crumbBorder"
            )

            val dropMod = if (!isCurrent) {
                Modifier.folioDropTarget(targetId = targetId, location = crumb)
            } else {
                Modifier
            }

            Surface(
                modifier = dropMod
                    .clip(RoundedCornerShape(9.dp))
                    .clickable(enabled = !isCurrent) { onCrumbClick(index) }
                    .testTag("breadcrumb_${crumb.name}"),
                shape = RoundedCornerShape(9.dp),
                color = chipBg,
                border = BorderStroke(if (isValidHover) 1.5.dp else 1.dp, chipBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (index == 0) {
                        Icon(
                            imageVector = when {
                                crumb.isUsbHub -> Icons.Rounded.Usb
                                crumb.isSaf -> Icons.Rounded.SdStorage
                                else -> Icons.Rounded.Home
                            },
                            contentDescription = null,
                            tint = if (isValidHover) extended.success else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = crumb.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            isValidHover -> extended.success
                            isCurrent -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1
                    )
                }
            }

            if (!isCurrent) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Compact-screen horizontal quick locations bar. Every folder chip is ALSO a live Drop Target!
 */
@Composable
fun QuickLocationsStrip(
    locations: List<QuickLocation>,
    currentLocationKey: String,
    onLocationClick: (DirectoryLocation) -> Unit,
    modifier: Modifier = Modifier
) {
    val dragController = LocalDragDropController.current
    val extended = FolioThemeTokens.extended

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 6.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(locations, key = { it.id }) { loc ->
            val isActive = loc.location.key == currentLocationKey
            val targetId = "quick_loc:${loc.id}"
            val isValidHover = dragController.isTargetValidHover(targetId)
            val isInvalidHover = dragController.isTargetInvalidHover(targetId)

            val bg by animateColorAsState(
                targetValue = when {
                    isValidHover -> extended.successContainer
                    isInvalidHover -> extended.cutContainer
                    isActive -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surface
                },
                label = "quickBg"
            )
            val border by animateColorAsState(
                targetValue = when {
                    isValidHover -> extended.success
                    isInvalidHover -> extended.cutAccent
                    isActive -> MaterialTheme.colorScheme.primary
                    dragController.isDragging -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    else -> extended.subtleBorder
                },
                label = "quickBorder"
            )

            Surface(
                modifier = Modifier
                    .folioDropTarget(targetId = targetId, location = loc.location)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onLocationClick(loc.location) }
                    .testTag("quick_location_${loc.name}"),
                shape = RoundedCornerShape(10.dp),
                color = bg,
                border = BorderStroke(if (isValidHover || isActive) 1.5.dp else 1.dp, border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = when {
                            loc.isUsbHub -> Icons.Rounded.Usb
                            loc.isMountedSaf -> Icons.Rounded.SdStorage
                            loc.isPinned -> Icons.Rounded.PushPin
                            loc.id == "root_workspace" -> Icons.Rounded.Home
                            else -> Icons.Rounded.Folder
                        },
                        contentDescription = null,
                        tint = when {
                            isValidHover -> extended.success
                            isActive -> MaterialTheme.colorScheme.primary
                            loc.isUsbHub -> MaterialTheme.colorScheme.primary
                            loc.isMountedSaf -> extended.copyAccent
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = loc.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = when {
                            isValidHover -> extended.success
                            isActive -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Expanded-screen (Tablet / Foldable) left navigation rail with live Drop Targets.
 */
@Composable
fun ExpandedLocationsRail(
    locations: List<QuickLocation>,
    currentLocationKey: String,
    onLocationClick: (DirectoryLocation) -> Unit,
    onMountFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dragController = LocalDragDropController.current
    val extended = FolioThemeTokens.extended

    Surface(
        modifier = modifier
            .width(236.dp)
            .fillMaxHeight(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .padding(14.dp)
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.label_locations),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = extended.subtleBorder)
            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(locations, key = { it.id }) { loc ->
                    val isActive = loc.location.key == currentLocationKey
                    val targetId = "rail_loc:${loc.id}"
                    val isValidHover = dragController.isTargetValidHover(targetId)
                    val isInvalidHover = dragController.isTargetInvalidHover(targetId)

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .folioDropTarget(targetId = targetId, location = loc.location)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onLocationClick(loc.location) }
                            .testTag("rail_location_${loc.name}"),
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isValidHover -> extended.successContainer
                            isInvalidHover -> extended.cutContainer
                            isActive -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            width = if (isValidHover || isActive) 1.5.dp else 1.dp,
                            color = when {
                                isValidHover -> extended.success
                                isInvalidHover -> extended.cutAccent
                                isActive -> MaterialTheme.colorScheme.primary
                                else -> extended.subtleBorder
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    loc.isUsbHub -> Icons.Rounded.Usb
                                    loc.isMountedSaf -> Icons.Rounded.SdStorage
                                    loc.isPinned -> Icons.Rounded.PushPin
                                    loc.id == "root_workspace" -> Icons.Rounded.Home
                                    else -> Icons.Rounded.Folder
                                },
                                contentDescription = null,
                                tint = when {
                                    isValidHover -> extended.success
                                    isActive -> MaterialTheme.colorScheme.primary
                                    loc.isUsbHub -> MaterialTheme.colorScheme.primary
                                    loc.isMountedSaf -> extended.copyAccent
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = loc.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isValidHover) extended.success else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onMountFolder)
                    .testTag("rail_mount_folder_button"),
                shape = RoundedCornerShape(12.dp),
                color = extended.copyContainer,
                border = BorderStroke(1.dp, extended.copyAccent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SdStorage,
                        contentDescription = null,
                        tint = extended.copyAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_mount_folder),
                        style = MaterialTheme.typography.labelLarge,
                        color = extended.copyAccent
                    )
                }
            }
        }
    }
}
