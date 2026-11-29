package com.example.ui.dragdrop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.DirectoryLocation
import com.example.data.DragActionMode
import com.example.data.FileItem
import com.example.ui.theme.FolioThemeTokens
import kotlin.math.roundToInt

data class DropTargetRegistration(
    val id: String,
    val location: DirectoryLocation,
    val boundsInWindow: Rect
)

@Stable
class DragDropController(
    private val canDrop: (List<FileItem>, DirectoryLocation) -> Boolean,
    private val onDropCommitted: (List<FileItem>, DirectoryLocation) -> Unit
) {
    var isDragging by mutableStateOf(false)
        private set

    var draggedItems by mutableStateOf<List<FileItem>>(emptyList())
        private set

    var pointerInWindow by mutableStateOf(Offset.Zero)
        private set

    var hoveredTarget by mutableStateOf<DropTargetRegistration?>(null)
        private set

    var isHoveredValid by mutableStateOf(false)
        private set

    private val targets = mutableStateMapOf<String, DropTargetRegistration>()

    fun registerDropTarget(id: String, location: DirectoryLocation, boundsInWindow: Rect) {
        targets[id] = DropTargetRegistration(id = id, location = location, boundsInWindow = boundsInWindow)
    }

    fun unregisterDropTarget(id: String) {
        targets.remove(id)
        if (hoveredTarget?.id == id) {
            hoveredTarget = null
            isHoveredValid = false
        }
    }

    fun isTargetHovered(id: String): Boolean = isDragging && hoveredTarget?.id == id

    fun isTargetValidHover(id: String): Boolean = isTargetHovered(id) && isHoveredValid

    fun isTargetInvalidHover(id: String): Boolean = isTargetHovered(id) && !isHoveredValid

    fun isItemBeingDragged(itemId: String): Boolean = isDragging && draggedItems.any { it.id == itemId }

    fun startDrag(items: List<FileItem>, initialWindowPosition: Offset) {
        if (items.isEmpty()) return
        draggedItems = items
        pointerInWindow = initialWindowPosition
        isDragging = true
        updateHitTest()
    }

    fun updateDrag(delta: Offset): Boolean {
        if (!isDragging) return false
        val previousHoverId = hoveredTarget?.id
        pointerInWindow += delta
        updateHitTest()
        val newHoverId = hoveredTarget?.id
        return newHoverId != null && newHoverId != previousHoverId && isHoveredValid
    }

    fun finishDrag() {
        if (!isDragging) return
        val target = hoveredTarget
        val valid = isHoveredValid
        val items = draggedItems
        reset()
        if (target != null && valid && items.isNotEmpty()) {
            onDropCommitted(items, target.location)
        }
    }

    fun cancelDrag() {
        reset()
    }

    private fun reset() {
        isDragging = false
        draggedItems = emptyList()
        hoveredTarget = null
        isHoveredValid = false
    }

    private fun updateHitTest() {
        // Choose the most specific (smallest area) drop target containing the finger
        val hit = targets.values
            .filter { it.boundsInWindow.contains(pointerInWindow) }
            .minByOrNull { it.boundsInWindow.width * it.boundsInWindow.height }
        hoveredTarget = hit
        isHoveredValid = if (hit != null) canDrop(draggedItems, hit.location) else false
    }
}

val LocalDragDropController = compositionLocalOf<DragDropController> {
    error("LocalDragDropController not provided")
}

@Composable
fun DragDropHost(
    dragActionMode: DragActionMode,
    canDrop: (List<FileItem>, DirectoryLocation) -> Boolean,
    onDropCommitted: (List<FileItem>, DirectoryLocation) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val latestCanDrop by rememberUpdatedState(canDrop)
    val latestOnDrop by rememberUpdatedState(onDropCommitted)

    val controller = remember {
        DragDropController(
            canDrop = { items, target -> latestCanDrop(items, target) },
            onDropCommitted = { items, target -> latestOnDrop(items, target) }
        )
    }

    var hostOriginInWindow by remember { mutableStateOf(Offset.Zero) }

    CompositionLocalProvider(LocalDragDropController provides controller) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    hostOriginInWindow = coords.positionInWindow()
                }
        ) {
            content()

            DragGhostOverlay(
                controller = controller,
                dragActionMode = dragActionMode,
                hostOriginInWindow = hostOriginInWindow
            )
        }
    }
}

/**
 * Registers a composable as a live Drag-and-Drop target for a specific folder location.
 */
fun Modifier.folioDropTarget(
    targetId: String,
    location: DirectoryLocation
): Modifier = composed {
    val controller = LocalDragDropController.current
    DisposableEffect(targetId) {
        onDispose { controller.unregisterDropTarget(targetId) }
    }
    this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            controller.registerDropTarget(targetId, location, coords.boundsInWindow())
        }
    }
}

/**
 * Enables immediate drag-and-drop when grabbing a dedicated drag handle,
 * or long-press-and-drag when [requireLongPress] is true.
 */
fun Modifier.folioDraggable(
    itemsProvider: () -> List<FileItem>,
    requireLongPress: Boolean = false
): Modifier = composed {
    val controller = LocalDragDropController.current
    val haptic = LocalHapticFeedback.current
    val latestItems by rememberUpdatedState(itemsProvider)
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    this
        .onGloballyPositioned { coordinates = it }
        .pointerInput(requireLongPress) {
            if (requireLongPress) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        val items = latestItems()
                        val coords = coordinates
                        if (items.isNotEmpty() && coords != null && coords.isAttached) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            controller.startDrag(items, coords.localToWindow(localOffset))
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (controller.updateDrag(dragAmount)) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragEnd = { controller.finishDrag() },
                    onDragCancel = { controller.cancelDrag() }
                )
            } else {
                detectDragGestures(
                    onDragStart = { localOffset ->
                        val items = latestItems()
                        val coords = coordinates
                        if (items.isNotEmpty() && coords != null && coords.isAttached) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            controller.startDrag(items, coords.localToWindow(localOffset))
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (controller.updateDrag(dragAmount)) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragEnd = { controller.finishDrag() },
                    onDragCancel = { controller.cancelDrag() }
                )
            }
        }
}

@Composable
private fun DragGhostOverlay(
    controller: DragDropController,
    dragActionMode: DragActionMode,
    hostOriginInWindow: Offset
) {
    val density = LocalDensity.current
    val extended = FolioThemeTokens.extended
    val isMove = dragActionMode == DragActionMode.MOVE

    val localOffset = controller.pointerInWindow - hostOriginInWindow
    val verticalLiftPx = with(density) { 64.dp.toPx() }
    val horizontalCenterPx = with(density) { 108.dp.toPx() }

    AnimatedVisibility(
        visible = controller.isDragging && controller.draggedItems.isNotEmpty(),
        enter = fadeIn() + scaleIn(initialScale = 0.88f),
        exit = fadeOut() + scaleOut(targetScale = 0.88f)
    ) {
        val primaryItem = controller.draggedItems.firstOrNull() ?: return@AnimatedVisibility
        val extraCount = controller.draggedItems.size - 1
        val hovered = controller.hoveredTarget
        val accentColor = when {
            hovered != null && controller.isHoveredValid -> extended.success
            hovered != null && !controller.isHoveredValid -> extended.cutAccent
            isMove -> MaterialTheme.colorScheme.primary
            else -> extended.copyAccent
        }

        Column(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (localOffset.x - horizontalCenterPx).roundToInt(),
                        y = (localOffset.y - verticalLiftPx).roundToInt()
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 180.dp, max = 250.dp)
                    .shadow(16.dp, RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                border = BorderStroke(1.5.dp, accentColor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(accentColor.copy(alpha = 0.18f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (primaryItem.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = primaryItem.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isMove) Icons.Rounded.DriveFileMove else Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (extraCount > 0) {
                                    "${if (isMove) "Moving" else "Copying"} ${extraCount + 1} items"
                                } else {
                                    if (isMove) "Moving item" else "Copying item"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor
                            )
                        }
                    }
                    if (extraCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(accentColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+$extraCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }

            if (hovered != null) {
                Spacer(Modifier.padding(top = 4.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (controller.isHoveredValid) extended.successContainer else extended.cutContainer,
                    border = BorderStroke(1.dp, accentColor)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!controller.isHoveredValid) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = extended.cutAccent,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = when {
                                !controller.isHoveredValid -> "Cannot drop here"
                                isMove -> "Move into ${hovered.location.name}"
                                else -> "Copy into ${hovered.location.name}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
