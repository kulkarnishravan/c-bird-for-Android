package com.example.ui.screens

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DirectoryLocation
import com.example.data.DragActionMode
import com.example.data.FileItem
import com.example.data.MountedUsbDrive
import com.example.data.ViewMode
import com.example.ui.components.BreadcrumbStrip
import com.example.ui.components.ClipboardDock
import com.example.ui.components.ConflictResolutionDialog
import com.example.ui.components.CreateActionBottomSheet
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.ExpandedLocationsRail
import com.example.ui.components.FileGridCard
import com.example.ui.components.FileListRow
import com.example.ui.components.FilePropertiesDialog
import com.example.ui.components.FolioTopHeader
import com.example.ui.components.ImagePreviewDialog
import com.example.ui.components.NameInputDialog
import com.example.ui.components.ParentFolderDropRow
import com.example.ui.components.QuickLocationsStrip
import com.example.ui.components.SelectionActionBar
import com.example.ui.components.TextFileEditorDialog
import com.example.ui.components.UsbDrivesPanel
import com.example.ui.dragdrop.DragDropHost
import com.example.ui.dragdrop.LocalDragDropController
import com.example.ui.theme.FolioThemeTokens
import com.example.ui.viewmodel.ActiveDialog
import com.example.ui.viewmodel.FileManagerUiState
import com.example.ui.viewmodel.FileManagerViewModel
import com.example.ui.viewmodel.UiEvent

@Composable
fun FileManagerScreen(
    viewModel: FileManagerViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    BackHandler(enabled = state.canNavigateUp || state.isSelectionMode || state.isSearchActive) {
        viewModel.navigateUp()
    }

    // Listen for live USB OTG attach/detach & media mount/unmount system broadcasts
    DisposableEffect(context) {
        val usbReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val isAttachOrMount = intent?.action == UsbManager.ACTION_USB_DEVICE_ATTACHED ||
                    intent?.action == Intent.ACTION_MEDIA_MOUNTED
                viewModel.refreshUsbDrives(autoOpenIfOnHub = isAttachOrMount)
            }
        }
        val usbFilter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        val mediaFilter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addDataScheme("file")
        }
        ContextCompat.registerReceiver(context, usbReceiver, usbFilter, ContextCompat.RECEIVER_EXPORTED)
        ContextCompat.registerReceiver(context, usbReceiver, mediaFilter, ContextCompat.RECEIVER_EXPORTED)

        onDispose {
            runCatching { context.unregisterReceiver(usbReceiver) }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                UiEvent.ShowOtgNotCompatibleToast -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.error_otg_not_compatible),
                        Toast.LENGTH_LONG
                    ).show()
                }
                is UiEvent.ShowMessage -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    // Zero-permission Android document import picker
    val importFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importUris(uris)
        }
    }

    // Zero-permission Android Photo Picker (Google Play compliant)
    val importMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importUris(uris)
        }
    }

    // Zero-permission SAF Folder Mounting
    val mountFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            viewModel.mountSafTree(uri, fromUsbFlow = state.currentLocation.isUsbHub)
        }
    }

    // Targeted StorageVolume SAF access launcher for mounted USB OTG drives
    val usbVolumeAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@rememberLauncherForActivityResult
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            viewModel.mountSafTree(uri, fromUsbFlow = true)
        }
    }

    val onRequestDriveAccess: (MountedUsbDrive) -> Unit = { drive ->
        val intent = viewModel.createUsbVolumeAccessIntent(drive)
        usbVolumeAccessLauncher.launch(intent)
    }

    DragDropHost(
        dragActionMode = state.preferences.dragActionMode,
        canDrop = { dragged, target -> viewModel.canDropOnTarget(dragged, target) },
        onDropCommitted = { dragged, target -> viewModel.handleDrop(dragged, target) },
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 720.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpanded) {
                    ExpandedLocationsRail(
                        locations = state.quickLocations,
                        currentLocationKey = state.currentLocation.key,
                        onLocationClick = { viewModel.navigateTo(it, resetCrumbs = true) },
                        onMountFolder = { mountFolderLauncher.launch(null) }
                    )
                }

                ExplorerPane(
                    state = state,
                    isExpanded = isExpanded,
                    snackbarHostState = snackbarHostState,
                    viewModel = viewModel,
                    onRequestDriveAccess = onRequestDriveAccess,
                    onMountFolderManually = { mountFolderLauncher.launch(null) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Dialogs & Bottom Sheets
    when (val dialog = state.activeDialog) {
        ActiveDialog.CreateMenu -> {
            CreateActionBottomSheet(
                onDismiss = viewModel::dismissDialog,
                onCreateFolder = { viewModel.showDialog(ActiveDialog.CreateFolder) },
                onCreateFile = { viewModel.showDialog(ActiveDialog.CreateFile) },
                onImportFiles = {
                    viewModel.dismissDialog()
                    importFilesLauncher.launch(arrayOf("*/*"))
                },
                onImportMedia = {
                    viewModel.dismissDialog()
                    importMediaLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                onMountFolder = {
                    viewModel.dismissDialog()
                    mountFolderLauncher.launch(null)
                }
            )
        }

        ActiveDialog.CreateFolder -> {
            NameInputDialog(
                title = stringResource(R.string.action_new_folder),
                label = "Folder name",
                confirmLabel = stringResource(R.string.action_create),
                onDismiss = viewModel::dismissDialog,
                onConfirm = viewModel::createFolder
            )
        }

        ActiveDialog.CreateFile -> {
            NameInputDialog(
                title = stringResource(R.string.action_new_file),
                label = "File name (e.g. notes.md)",
                initialValue = "untitled.txt",
                confirmLabel = stringResource(R.string.action_create),
                onDismiss = viewModel::dismissDialog,
                onConfirm = { name -> viewModel.createTextFile(name) }
            )
        }

        is ActiveDialog.Rename -> {
            NameInputDialog(
                title = stringResource(R.string.action_rename),
                label = "New name",
                initialValue = dialog.item.name,
                confirmLabel = stringResource(R.string.action_save),
                onDismiss = viewModel::dismissDialog,
                onConfirm = { newName -> viewModel.renameItem(dialog.item, newName) }
            )
        }

        is ActiveDialog.ConfirmDelete -> {
            DeleteConfirmDialog(
                items = dialog.items,
                onDismiss = viewModel::dismissDialog,
                onConfirm = { viewModel.confirmDeleteItems(dialog.items) }
            )
        }

        is ActiveDialog.Conflict -> {
            ConflictResolutionDialog(
                pending = dialog.pending,
                onDismiss = viewModel::dismissDialog,
                onResolve = viewModel::resolveConflict
            )
        }

        is ActiveDialog.TextPreview -> {
            TextFileEditorDialog(
                item = dialog.item,
                initialContent = dialog.content,
                isLoading = dialog.isLoading,
                onDismiss = viewModel::dismissDialog,
                onSave = { updated -> viewModel.saveTextFile(dialog.item, updated) }
            )
        }

        is ActiveDialog.ImagePreview -> {
            ImagePreviewDialog(
                item = dialog.item,
                onDismiss = viewModel::dismissDialog
            )
        }

        is ActiveDialog.Properties -> {
            FilePropertiesDialog(
                item = dialog.item,
                onDismiss = viewModel::dismissDialog
            )
        }

        null -> Unit
    }
}

@Composable
private fun ExplorerPane(
    state: FileManagerUiState,
    isExpanded: Boolean,
    snackbarHostState: SnackbarHostState,
    viewModel: FileManagerViewModel,
    onRequestDriveAccess: (MountedUsbDrive) -> Unit,
    onMountFolderManually: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dragController = LocalDragDropController.current
    val extended = FolioThemeTokens.extended

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        },
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                FolioTopHeader(
                    currentLocation = state.currentLocation,
                    stats = state.stats,
                    isOtgSupported = state.usbStatus.isOtgSupported,
                    canNavigateUp = state.canNavigateUp,
                    isSearchActive = state.isSearchActive,
                    searchQuery = state.searchQuery,
                    isSelectionMode = state.isSelectionMode,
                    selectedCount = state.selectedIds.size,
                    viewMode = state.preferences.viewMode,
                    sortOption = state.preferences.sortOption,
                    sortDirection = state.preferences.sortDirection,
                    dragActionMode = state.preferences.dragActionMode,
                    isDarkTheme = state.preferences.isDarkTheme,
                    onNavigateUp = { viewModel.navigateUp() },
                    onOpenSearch = viewModel::openSearch,
                    onCloseSearch = viewModel::closeSearch,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onClearSelection = viewModel::clearSelection,
                    onToggleViewMode = viewModel::toggleViewMode,
                    onSelectSort = viewModel::setSort,
                    onToggleDragMode = viewModel::toggleDragActionMode,
                    onToggleTheme = viewModel::toggleDarkTheme
                )

                if (!isExpanded) {
                    QuickLocationsStrip(
                        locations = state.quickLocations,
                        currentLocationKey = state.currentLocation.key,
                        onLocationClick = { viewModel.navigateTo(it, resetCrumbs = true) }
                    )
                }

                BreadcrumbStrip(
                    breadcrumbs = state.breadcrumbs,
                    onCrumbClick = viewModel::navigateToBreadcrumb
                )

                AnimatedVisibility(
                    visible = dragController.isDragging,
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut() + slideOutVertically()
                ) {
                    val isMove = state.preferences.dragActionMode == DragActionMode.MOVE
                    val tint = if (isMove) MaterialTheme.colorScheme.primary else extended.copyAccent
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = if (isMove) extended.folderContainer else extended.copyContainer,
                        border = BorderStroke(1.dp, tint.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Drop onto any folder, '..' parent row, breadcrumb, or quick location",
                                style = MaterialTheme.typography.labelMedium,
                                color = tint
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = extended.subtleBorder,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AnimatedVisibility(
                    visible = state.isSelectionMode,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    SelectionActionBar(
                        selectedCount = state.selectedIds.size,
                        onCopy = { viewModel.copyItems(state.selectedItems) },
                        onCut = { viewModel.cutItems(state.selectedItems) },
                        onRename = {
                            state.selectedItems.firstOrNull()?.let {
                                viewModel.showDialog(ActiveDialog.Rename(it))
                            }
                        },
                        onDelete = {
                            if (state.selectedItems.isNotEmpty()) {
                                viewModel.showDialog(ActiveDialog.ConfirmDelete(state.selectedItems))
                            }
                        },
                        onSelectAll = viewModel::selectAll
                    )
                }

                AnimatedVisibility(
                    visible = !state.isSelectionMode && state.clipboard != null && !state.currentLocation.isUsbHub,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    state.clipboard?.let { clip ->
                        ClipboardDock(
                            clipboard = clip,
                            onPasteHere = viewModel::pasteHere,
                            onClear = viewModel::clearClipboard
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (!state.isSelectionMode && !state.currentLocation.isUsbHub) {
                FloatingActionButton(
                    onClick = { viewModel.showDialog(ActiveDialog.CreateMenu) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .then(if (state.clipboard == null) Modifier.navigationBarsPadding() else Modifier)
                        .testTag("fab_new_item")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_new_item)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.currentLocation.isUsbHub -> {
                    val workspaceQuick = state.quickLocations.firstOrNull { it.id == "root_workspace" }
                    UsbDrivesPanel(
                        usbStatus = state.usbStatus,
                        onOpenDrive = viewModel::openUsbDrive,
                        onRequestDriveAccess = onRequestDriveAccess,
                        onRefresh = { viewModel.refreshUsbDrives(autoOpenIfOnHub = true) },
                        onMountFolderManually = onMountFolderManually,
                        onOpenWorkspace = {
                            workspaceQuick?.let { viewModel.navigateTo(it.location, resetCrumbs = true) }
                        }
                    )
                }

                state.isLoading && state.items.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                state.items.isEmpty() -> {
                    EmptyDirectoryState(
                        isSearch = state.isSearchActive && state.searchQuery.isNotBlank(),
                        parentLocation = state.parentLocation,
                        dragActionMode = state.preferences.dragActionMode,
                        onNavigateUp = { viewModel.navigateUp() },
                        onCreateFolder = { viewModel.showDialog(ActiveDialog.CreateFolder) },
                        onClearSearch = viewModel::closeSearch
                    )
                }

                state.preferences.viewMode == ViewMode.LIST -> {
                    FileListContent(
                        state = state,
                        viewModel = viewModel
                    )
                }

                else -> {
                    FileGridContent(
                        state = state,
                        isExpanded = isExpanded,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@Composable
private fun FileListContent(
    state: FileManagerUiState,
    viewModel: FileManagerViewModel
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("file_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.parentLocation != null && !state.isSearchActive) {
            item(key = "parent_up_row") {
                ParentFolderDropRow(
                    parentLocation = state.parentLocation!!,
                    dragActionMode = state.preferences.dragActionMode,
                    onNavigateUp = { viewModel.navigateUp() }
                )
            }
        }

        items(state.items, key = { it.id }) { item ->
            val dragItemsProvider: () -> List<FileItem> = {
                if (item.id in state.selectedIds) state.selectedItems else listOf(item)
            }
            FileListRow(
                item = item,
                isSelected = item.id in state.selectedIds,
                isSelectionMode = state.isSelectionMode,
                isCut = item.id in state.cutItemIds,
                isPinned = !item.isSaf && item.path in state.preferences.pinnedPaths,
                dragActionMode = state.preferences.dragActionMode,
                dragItemsProvider = dragItemsProvider,
                onClick = {
                    if (state.isSelectionMode) viewModel.toggleSelection(item)
                    else viewModel.openFolder(item)
                },
                onToggleSelect = { viewModel.toggleSelection(item) },
                onCopy = { viewModel.copyItems(listOf(item)) },
                onCut = { viewModel.cutItems(listOf(item)) },
                onRename = { viewModel.showDialog(ActiveDialog.Rename(item)) },
                onDelete = { viewModel.showDialog(ActiveDialog.ConfirmDelete(listOf(item))) },
                onProperties = { viewModel.showDialog(ActiveDialog.Properties(item)) },
                onTogglePin = if (item.isDirectory && !item.isSaf) {
                    { viewModel.togglePinFolder(item.path) }
                } else null
            )
        }
    }
}

@Composable
private fun FileGridContent(
    state: FileManagerUiState,
    isExpanded: Boolean,
    viewModel: FileManagerViewModel
) {
    val columns = if (isExpanded) GridCells.Adaptive(minSize = 156.dp) else GridCells.Fixed(2)
    LazyVerticalGrid(
        columns = columns,
        modifier = Modifier
            .fillMaxSize()
            .testTag("file_grid"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = 96.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.parentLocation != null && !state.isSearchActive) {
            item(key = "parent_up_grid_row", span = { GridItemSpan(maxLineSpan) }) {
                ParentFolderDropRow(
                    parentLocation = state.parentLocation!!,
                    dragActionMode = state.preferences.dragActionMode,
                    onNavigateUp = { viewModel.navigateUp() }
                )
            }
        }

        items(state.items, key = { it.id }) { item ->
            val dragItemsProvider: () -> List<FileItem> = {
                if (item.id in state.selectedIds) state.selectedItems else listOf(item)
            }
            FileGridCard(
                item = item,
                isSelected = item.id in state.selectedIds,
                isSelectionMode = state.isSelectionMode,
                isCut = item.id in state.cutItemIds,
                isPinned = !item.isSaf && item.path in state.preferences.pinnedPaths,
                dragActionMode = state.preferences.dragActionMode,
                dragItemsProvider = dragItemsProvider,
                onClick = {
                    if (state.isSelectionMode) viewModel.toggleSelection(item)
                    else viewModel.openFolder(item)
                },
                onToggleSelect = { viewModel.toggleSelection(item) },
                onCopy = { viewModel.copyItems(listOf(item)) },
                onCut = { viewModel.cutItems(listOf(item)) },
                onRename = { viewModel.showDialog(ActiveDialog.Rename(item)) },
                onDelete = { viewModel.showDialog(ActiveDialog.ConfirmDelete(listOf(item))) },
                onProperties = { viewModel.showDialog(ActiveDialog.Properties(item)) },
                onTogglePin = if (item.isDirectory && !item.isSaf) {
                    { viewModel.togglePinFolder(item.path) }
                } else null
            )
        }
    }
}

@Composable
private fun EmptyDirectoryState(
    isSearch: Boolean,
    parentLocation: DirectoryLocation?,
    dragActionMode: DragActionMode,
    onNavigateUp: () -> Unit,
    onCreateFolder: () -> Unit,
    onClearSearch: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        if (parentLocation != null && !isSearch) {
            ParentFolderDropRow(
                parentLocation = parentLocation,
                dragActionMode = dragActionMode,
                onNavigateUp = onNavigateUp
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        RoundedCornerShape(22.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSearch) Icons.Rounded.SearchOff else Icons.Rounded.FolderOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (isSearch) {
                    stringResource(R.string.label_no_search_results_title)
                } else {
                    stringResource(R.string.label_empty_folder_title)
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isSearch) {
                    stringResource(R.string.label_no_search_results_subtitle)
                } else {
                    stringResource(R.string.label_empty_folder_subtitle)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            OutlinedButton(
                onClick = if (isSearch) onClearSearch else onCreateFolder,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("empty_state_action_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CreateNewFolder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(if (isSearch) stringResource(R.string.action_clear_search) else stringResource(R.string.action_new_folder))
            }
        }
    }
}
