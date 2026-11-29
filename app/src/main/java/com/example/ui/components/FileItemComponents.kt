package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SubdirectoryArrowLeft
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DirectoryLocation
import com.example.data.DragActionMode
import com.example.data.FileCategory
import com.example.data.FileFormatting
import com.example.data.FileItem
import com.example.ui.dragdrop.LocalDragDropController
import com.example.ui.dragdrop.folioDraggable
import com.example.ui.dragdrop.folioDropTarget
import com.example.ui.theme.FolioThemeTokens
import java.io.File

@Composable
fun fileCategoryStyle(category: FileCategory): Pair<ImageVector, Color> {
    val extended = FolioThemeTokens.extended
    val scheme = MaterialTheme.colorScheme
    return when (category) {
        FileCategory.FOLDER -> Icons.Rounded.Folder to extended.folderAccent
        FileCategory.TEXT -> Icons.Rounded.Description to extended.copyAccent
        FileCategory.CODE -> Icons.Rounded.Code to extended.success
        FileCategory.IMAGE -> Icons.Rounded.Image to extended.media
        FileCategory.AUDIO -> Icons.Rounded.AudioFile to extended.cutAccent
        FileCategory.VIDEO -> Icons.Rounded.VideoFile to extended.media
        FileCategory.PDF -> Icons.Rounded.PictureAsPdf to extended.cutAccent
        FileCategory.ARCHIVE -> Icons.Rounded.Archive to extended.folderAccent
        FileCategory.OTHER -> Icons.Rounded.InsertDriveFile to scheme.onSurfaceVariant
    }
}

@Composable
fun FileBadge(
    item: FileItem,
    modifier: Modifier = Modifier,
    sizeDp: Int = 44
) {
    val (icon, tint) = fileCategoryStyle(item.category)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        if (item.isImagePreviewable) {
            val model: Any = if (item.isSaf) item.path else File(item.path)
            AsyncImage(
                model = model,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size((sizeDp * 0.54f).dp)
            )
        }
    }
}

@Composable
fun ParentFolderDropRow(
    parentLocation: DirectoryLocation,
    dragActionMode: DragActionMode,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dragController = LocalDragDropController.current
    val extended = FolioThemeTokens.extended
    val targetId = "parent_row:${parentLocation.key}"
    val isValidHover = dragController.isTargetValidHover(targetId)
    val isInvalidHover = dragController.isTargetInvalidHover(targetId)

    val bgColor by animateColorAsState(
        targetValue = when {
            isValidHover -> extended.successContainer
            isInvalidHover -> extended.cutContainer
            dragController.isDragging -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surface
        },
        label = "parentRowBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isValidHover -> extended.success
            isInvalidHover -> extended.cutAccent
            dragController.isDragging -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else -> extended.subtleBorder
        },
        label = "parentRowBorder"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .folioDropTarget(targetId = targetId, location = parentLocation)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onNavigateUp)
            .testTag("parent_folder_row"),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (isValidHover || dragController.isDragging) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        if (isValidHover) extended.success.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SubdirectoryArrowLeft,
                    contentDescription = stringResource(R.string.action_navigate_up),
                    tint = if (isValidHover) extended.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "..  ${parentLocation.name}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isValidHover) extended.success else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isValidHover -> if (dragActionMode == DragActionMode.MOVE) {
                            stringResource(R.string.label_drop_to_move)
                        } else {
                            stringResource(R.string.label_drop_to_copy)
                        }
                        isInvalidHover -> stringResource(R.string.label_invalid_drop)
                        dragController.isDragging -> "Drop here to send up one level"
                        else -> stringResource(R.string.label_parent_folder)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        isValidHover -> extended.success
                        isInvalidHover -> extended.cutAccent
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
fun FileListRow(
    item: FileItem,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    isCut: Boolean,
    isPinned: Boolean,
    dragActionMode: DragActionMode,
    dragItemsProvider: () -> List<FileItem>,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onProperties: () -> Unit,
    onTogglePin: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val dragController = LocalDragDropController.current
    val extended = FolioThemeTokens.extended
    val isBeingDragged = dragController.isItemBeingDragged(item.id)

    val folderTargetId = "folder_row:${item.id}"
    val isValidDropHover = item.isDirectory && dragController.isTargetValidHover(folderTargetId)
    val isInvalidDropHover = item.isDirectory && dragController.isTargetInvalidHover(folderTargetId)

    val scale by animateFloatAsState(
        targetValue = if (isValidDropHover) 1.02f else 1f,
        animationSpec = spring(stiffness = 450f),
        label = "rowScale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isValidDropHover -> extended.successContainer
            isInvalidDropHover -> extended.cutContainer
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surface
        },
        label = "rowBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isValidDropHover -> extended.success
            isInvalidDropHover -> extended.cutAccent
            isSelected -> MaterialTheme.colorScheme.primary
            isCut -> extended.cutAccent.copy(alpha = 0.55f)
            item.isDirectory && dragController.isDragging && !isBeingDragged ->
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else -> extended.subtleBorder
        },
        label = "rowBorder"
    )

    var menuExpanded by remember { mutableStateOf(false) }

    val dropModifier = if (item.isDirectory) {
        Modifier.folioDropTarget(
            targetId = folderTargetId,
            location = DirectoryLocation(
                name = item.name,
                path = item.path,
                isSaf = item.isSaf,
                treeUriString = item.treeUriString,
                documentId = item.documentId
            )
        )
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .alpha(if (isCut || isBeingDragged) 0.45f else 1f)
            .then(dropModifier)
            .folioDraggable(itemsProvider = dragItemsProvider, requireLongPress = true)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("file_item_${item.name}"),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (isValidDropHover || isSelected || isInvalidDropHover) 1.5.dp else 1.dp,
            color = borderColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Immediate tactile drag handle
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(36.dp)
                    .folioDraggable(itemsProvider = dragItemsProvider, requireLongPress = false)
                    .testTag("drag_handle_${item.name}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragIndicator,
                    contentDescription = stringResource(R.string.action_drag_handle),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp)
                )
            }

            if (isSelectionMode) {
                IconButton(
                    onClick = onToggleSelect,
                    modifier = Modifier.testTag("select_toggle_${item.name}")
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "Selected" else "Not selected",
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                FileBadge(item = item, sizeDp = 42)
                Spacer(Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isCut) {
                        StatusChip(label = "CUT", tint = extended.cutAccent, bg = extended.cutContainer)
                    } else if (isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                val subtitle = when {
                    isValidDropHover -> if (dragActionMode == DragActionMode.MOVE) {
                        stringResource(R.string.label_drop_to_move)
                    } else {
                        stringResource(R.string.label_drop_to_copy)
                    }
                    isInvalidDropHover -> stringResource(R.string.label_invalid_drop)
                    item.isDirectory -> {
                        val countText = if (item.isSaf) "Folder" else "${item.childCount} ${if (item.childCount == 1) "item" else "items"}"
                        "$countText  ·  ${FileFormatting.formatTimestamp(item.lastModifiedMillis)}"
                    }
                    else -> {
                        "${FileFormatting.formatSize(item.sizeBytes)}  ·  ${FileFormatting.formatTimestamp(item.lastModifiedMillis)}"
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        isValidDropHover -> extended.success
                        isInvalidDropHover -> extended.cutAccent
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("item_menu_${item.name}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.action_more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ItemOverflowMenu(
                    expanded = menuExpanded,
                    item = item,
                    isSelected = isSelected,
                    isPinned = isPinned,
                    onDismiss = { menuExpanded = false },
                    onToggleSelect = {
                        menuExpanded = false
                        onToggleSelect()
                    },
                    onCopy = {
                        menuExpanded = false
                        onCopy()
                    },
                    onCut = {
                        menuExpanded = false
                        onCut()
                    },
                    onRename = {
                        menuExpanded = false
                        onRename()
                    },
                    onTogglePin = onTogglePin?.let { cb ->
                        {
                            menuExpanded = false
                            cb()
                        }
                    },
                    onProperties = {
                        menuExpanded = false
                        onProperties()
                    },
                    onDelete = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
fun FileGridCard(
    item: FileItem,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    isCut: Boolean,
    isPinned: Boolean,
    dragActionMode: DragActionMode,
    dragItemsProvider: () -> List<FileItem>,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onProperties: () -> Unit,
    onTogglePin: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val dragController = LocalDragDropController.current
    val extended = FolioThemeTokens.extended
    val isBeingDragged = dragController.isItemBeingDragged(item.id)
    val folderTargetId = "folder_grid:${item.id}"
    val isValidDropHover = item.isDirectory && dragController.isTargetValidHover(folderTargetId)
    val isInvalidDropHover = item.isDirectory && dragController.isTargetInvalidHover(folderTargetId)

    val scale by animateFloatAsState(
        targetValue = if (isValidDropHover) 1.04f else 1f,
        animationSpec = spring(stiffness = 450f),
        label = "gridScale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isValidDropHover -> extended.successContainer
            isInvalidDropHover -> extended.cutContainer
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surface
        },
        label = "gridBg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isValidDropHover -> extended.success
            isInvalidDropHover -> extended.cutAccent
            isSelected -> MaterialTheme.colorScheme.primary
            isCut -> extended.cutAccent.copy(alpha = 0.55f)
            item.isDirectory && dragController.isDragging && !isBeingDragged ->
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else -> extended.subtleBorder
        },
        label = "gridBorder"
    )

    var menuExpanded by remember { mutableStateOf(false) }

    val dropModifier = if (item.isDirectory) {
        Modifier.folioDropTarget(
            targetId = folderTargetId,
            location = DirectoryLocation(
                name = item.name,
                path = item.path,
                isSaf = item.isSaf,
                treeUriString = item.treeUriString,
                documentId = item.documentId
            )
        )
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .alpha(if (isCut || isBeingDragged) 0.45f else 1f)
            .then(dropModifier)
            .folioDraggable(itemsProvider = dragItemsProvider, requireLongPress = true)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("file_grid_${item.name}"),
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(if (isValidDropHover || isSelected) 1.5.dp else 1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .folioDraggable(itemsProvider = dragItemsProvider, requireLongPress = false)
                        .testTag("grid_drag_handle_${item.name}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = stringResource(R.string.action_drag_handle),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (isSelectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "Selected" else "Not selected",
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable(onClick = onToggleSelect)
                    )
                } else {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.action_more_options),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        ItemOverflowMenu(
                            expanded = menuExpanded,
                            item = item,
                            isSelected = isSelected,
                            isPinned = isPinned,
                            onDismiss = { menuExpanded = false },
                            onToggleSelect = { menuExpanded = false; onToggleSelect() },
                            onCopy = { menuExpanded = false; onCopy() },
                            onCut = { menuExpanded = false; onCut() },
                            onRename = { menuExpanded = false; onRename() },
                            onTogglePin = onTogglePin?.let { cb -> { menuExpanded = false; cb() } },
                            onProperties = { menuExpanded = false; onProperties() },
                            onDelete = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            FileBadge(item = item, sizeDp = 50)
            Spacer(Modifier.height(10.dp))

            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = when {
                    isValidDropHover -> if (dragActionMode == DragActionMode.MOVE) "Drop to move" else "Drop to copy"
                    isCut -> "Cut · queued"
                    item.isDirectory -> if (item.isSaf) "Folder" else "${item.childCount} items"
                    else -> FileFormatting.formatSize(item.sizeBytes)
                },
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    isValidDropHover -> extended.success
                    isCut -> extended.cutAccent
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusChip(label: String, tint: Color, bg: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun ItemOverflowMenu(
    expanded: Boolean,
    item: FileItem,
    isSelected: Boolean,
    isPinned: Boolean,
    onDismiss: () -> Unit,
    onToggleSelect: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onTogglePin: (() -> Unit)?,
    onProperties: () -> Unit,
    onDelete: () -> Unit
) {
    val extended = FolioThemeTokens.extended
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        DropdownMenuItem(
            text = { Text(if (isSelected) "Deselect" else "Select") },
            leadingIcon = {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.RadioButtonUnchecked else Icons.Rounded.CheckCircle,
                    contentDescription = null
                )
            },
            onClick = onToggleSelect
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_copy)) },
            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = extended.copyAccent) },
            onClick = onCopy
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_cut)) },
            leadingIcon = { Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = extended.cutAccent) },
            onClick = onCut
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_rename)) },
            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
            onClick = onRename
        )
        if (item.isDirectory && !item.isSaf && onTogglePin != null) {
            DropdownMenuItem(
                text = { Text(if (isPinned) stringResource(R.string.action_unpin_folder) else stringResource(R.string.action_pin_folder)) },
                leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                onClick = onTogglePin
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_details)) },
            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
            onClick = onProperties
        )
        HorizontalDivider(color = extended.subtleBorder)
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_delete), color = extended.cutAccent) },
            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = extended.cutAccent) },
            onClick = onDelete
        )
    }
}
