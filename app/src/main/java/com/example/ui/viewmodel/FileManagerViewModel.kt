package com.example.ui.viewmodel

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ClipboardOperation
import com.example.data.ClipboardState
import com.example.data.ConflictResolution
import com.example.data.DirectoryLocation
import com.example.data.DirectoryStats
import com.example.data.DragActionMode
import com.example.data.FileItem
import com.example.data.FileRepository
import com.example.data.MountedUsbDrive
import com.example.data.PendingTransfer
import com.example.data.PreferencesRepository
import com.example.data.QuickLocation
import com.example.data.SortDirection
import com.example.data.SortOption
import com.example.data.TransferResult
import com.example.data.UsbOtgManager
import com.example.data.UsbOtgStatus
import com.example.data.UserPreferences
import com.example.data.ViewMode
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed class ActiveDialog {
    data object CreateMenu : ActiveDialog()
    data object CreateFolder : ActiveDialog()
    data object CreateFile : ActiveDialog()
    data class Rename(val item: FileItem) : ActiveDialog()
    data class ConfirmDelete(val items: List<FileItem>) : ActiveDialog()
    data class Conflict(val pending: PendingTransfer) : ActiveDialog()
    data class TextPreview(val item: FileItem, val content: String, val isLoading: Boolean = false) : ActiveDialog()
    data class ImagePreview(val item: FileItem) : ActiveDialog()
    data class Properties(val item: FileItem) : ActiveDialog()
}

data class FileManagerUiState(
    val currentLocation: DirectoryLocation,
    val breadcrumbs: List<DirectoryLocation> = emptyList(),
    val items: List<FileItem> = emptyList(),
    val quickLocations: List<QuickLocation> = emptyList(),
    val stats: DirectoryStats = DirectoryStats(),
    val usbStatus: UsbOtgStatus = UsbOtgStatus(isOtgSupported = true),
    val isLoading: Boolean = true,
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val selectedIds: Set<String> = emptySet(),
    val clipboard: ClipboardState? = null,
    val preferences: UserPreferences = UserPreferences(),
    val activeDialog: ActiveDialog? = null,
    val isCurrentPinned: Boolean = false
) {
    val isSelectionMode: Boolean
        get() = selectedIds.isNotEmpty()

    val canNavigateUp: Boolean
        get() = breadcrumbs.size > 1

    val parentLocation: DirectoryLocation?
        get() = if (breadcrumbs.size > 1) breadcrumbs[breadcrumbs.size - 2] else null

    val selectedItems: List<FileItem>
        get() = items.filter { it.id in selectedIds }

    val cutItemIds: Set<String>
        get() = if (clipboard?.operation == ClipboardOperation.CUT) {
            clipboard.items.map { it.id }.toSet()
        } else {
            emptySet()
        }
}

sealed class UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent()
    data object ShowOtgNotCompatibleToast : UiEvent()
}

class FileManagerViewModel(
    private val fileRepository: FileRepository,
    private val preferencesRepository: PreferencesRepository,
    private val usbOtgManager: UsbOtgManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        FileManagerUiState(
            currentLocation = DirectoryLocation.USB_HUB,
            breadcrumbs = listOf(DirectoryLocation.USB_HUB)
        )
    )
    val uiState: StateFlow<FileManagerUiState> = _uiState.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    private var rawItems: List<FileItem> = emptyList()

    init {
        viewModelScope.launch {
            fileRepository.ensureWorkspaceInitialized()
            val initialPrefs = preferencesRepository.preferencesFlow.first()
            val usbStatus = usbOtgManager.scanUsbStatus(initialPrefs.mountedSafUris)
            val quick = fileRepository.getQuickLocations(initialPrefs.pinnedPaths, initialPrefs.mountedSafUris)

            _uiState.update {
                it.copy(
                    preferences = initialPrefs,
                    usbStatus = usbStatus,
                    quickLocations = quick
                )
            }

            if (!usbStatus.isOtgSupported) {
                // OTG is not available on this device — emit required native error toast
                _events.send(UiEvent.ShowOtgNotCompatibleToast)
                openUsbHub(usbStatus)
            } else {
                // Default to opening directly into the first mounted & accessible USB drive,
                // or the Mounted USB Drives view if none are openable yet.
                val firstOpenable = usbStatus.mountedDrives.firstOrNull { it.isDirectlyOpenable }
                if (firstOpenable != null) {
                    openUsbDrive(firstOpenable)
                } else {
                    openUsbHub(usbStatus)
                }
            }
        }

        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                _uiState.update { state ->
                    val sorted = applySort(rawItems, prefs.sortOption, prefs.sortDirection)
                    state.copy(
                        preferences = prefs,
                        items = sorted,
                        isCurrentPinned = !state.currentLocation.isSaf &&
                            !state.currentLocation.isUsbHub &&
                            state.currentLocation.path in prefs.pinnedPaths
                    )
                }
                refreshQuickLocations(prefs)
            }
        }
    }

    private fun openUsbHub(status: UsbOtgStatus = _uiState.value.usbStatus) {
        rawItems = emptyList()
        _uiState.update {
            it.copy(
                currentLocation = DirectoryLocation.USB_HUB,
                breadcrumbs = listOf(DirectoryLocation.USB_HUB),
                items = emptyList(),
                stats = DirectoryStats(folderCount = status.mountedDrives.size, fileCount = 0, totalBytes = 0L),
                usbStatus = status,
                isLoading = false,
                selectedIds = emptySet(),
                isSearchActive = false,
                searchQuery = "",
                isCurrentPinned = false
            )
        }
    }

    fun refreshUsbDrives(autoOpenIfOnHub: Boolean = false) {
        viewModelScope.launch {
            val prefs = _uiState.value.preferences
            val status = usbOtgManager.scanUsbStatus(prefs.mountedSafUris)
            _uiState.update { it.copy(usbStatus = status) }

            if (!status.isOtgSupported) {
                _events.send(UiEvent.ShowOtgNotCompatibleToast)
                if (_uiState.value.currentLocation.isUsbHub) {
                    openUsbHub(status)
                }
                return@launch
            }

            if (_uiState.value.currentLocation.isUsbHub) {
                val firstOpenable = if (autoOpenIfOnHub) {
                    status.mountedDrives.firstOrNull { it.isDirectlyOpenable }
                } else {
                    null
                }
                if (firstOpenable != null) {
                    openUsbDrive(firstOpenable)
                } else {
                    openUsbHub(status)
                }
            }
            refreshQuickLocations(prefs)
        }
    }

    fun openUsbDrive(drive: MountedUsbDrive) {
        val loc = drive.toDirectoryLocation() ?: return
        loadDirectory(
            location = loc,
            resetCrumbs = false,
            explicitCrumbs = listOf(DirectoryLocation.USB_HUB, loc)
        )
    }

    fun createUsbVolumeAccessIntent(drive: MountedUsbDrive): Intent {
        return usbOtgManager.createVolumeAccessIntent(drive.uuid)
    }

    private fun refreshQuickLocations(prefs: UserPreferences = _uiState.value.preferences) {
        viewModelScope.launch {
            val quick = fileRepository.getQuickLocations(prefs.pinnedPaths, prefs.mountedSafUris)
            _uiState.update { it.copy(quickLocations = quick) }
        }
    }

    fun navigateTo(location: DirectoryLocation, resetCrumbs: Boolean = false) {
        if (location.isUsbHub) {
            refreshUsbDrives(autoOpenIfOnHub = false)
            openUsbHub()
            return
        }
        _uiState.update {
            it.copy(
                selectedIds = emptySet(),
                isSearchActive = false,
                searchQuery = ""
            )
        }
        loadDirectory(location, resetCrumbs)
    }

    fun openFolder(item: FileItem) {
        if (!item.isDirectory) {
            openFile(item)
            return
        }
        val nextLoc = DirectoryLocation(
            name = item.name,
            path = item.path,
            isSaf = item.isSaf,
            treeUriString = item.treeUriString,
            documentId = item.documentId
        )
        val currentCrumbs = _uiState.value.breadcrumbs
        if (nextLoc.isSaf || currentCrumbs.firstOrNull()?.isUsbHub == true) {
            val updatedCrumbs = if (currentCrumbs.lastOrNull()?.key == nextLoc.key) {
                currentCrumbs
            } else {
                currentCrumbs + nextLoc
            }
            loadDirectory(nextLoc, resetCrumbs = false, explicitCrumbs = updatedCrumbs)
        } else {
            loadDirectory(nextLoc, resetCrumbs = true)
        }
    }

    fun navigateToBreadcrumb(index: Int) {
        val crumbs = _uiState.value.breadcrumbs
        if (index !in crumbs.indices) return
        val target = crumbs[index]
        if (target.isUsbHub) {
            refreshUsbDrives(autoOpenIfOnHub = false)
            openUsbHub()
            return
        }
        val truncated = crumbs.take(index + 1)
        _uiState.update { it.copy(selectedIds = emptySet(), isSearchActive = false, searchQuery = "") }
        loadDirectory(target, resetCrumbs = false, explicitCrumbs = truncated)
    }

    fun navigateUp(): Boolean {
        val state = _uiState.value
        if (state.isSelectionMode) {
            clearSelection()
            return true
        }
        if (state.isSearchActive) {
            closeSearch()
            return true
        }
        val parent = state.parentLocation ?: return false
        if (parent.isUsbHub) {
            refreshUsbDrives(autoOpenIfOnHub = false)
            openUsbHub()
            return true
        }
        val truncated = state.breadcrumbs.dropLast(1)
        loadDirectory(parent, resetCrumbs = false, explicitCrumbs = truncated)
        return true
    }

    private fun loadDirectory(
        location: DirectoryLocation,
        resetCrumbs: Boolean,
        explicitCrumbs: List<DirectoryLocation>? = null
    ) {
        if (location.isUsbHub) {
            openUsbHub()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val loaded = fileRepository.listDirectory(location)
            rawItems = loaded
            val prefs = _uiState.value.preferences
            val sorted = applySort(loaded, prefs.sortOption, prefs.sortDirection)
            val crumbs = when {
                explicitCrumbs != null -> explicitCrumbs
                !location.isSaf -> fileRepository.buildBreadcrumbsForLocal(location)
                resetCrumbs -> listOf(location)
                else -> _uiState.value.breadcrumbs.ifEmpty { listOf(location) }
            }
            val stats = DirectoryStats(
                folderCount = loaded.count { it.isDirectory },
                fileCount = loaded.count { !it.isDirectory },
                totalBytes = loaded.sumOf { it.sizeBytes }
            )
            _uiState.update {
                it.copy(
                    currentLocation = location,
                    breadcrumbs = crumbs,
                    items = sorted,
                    stats = stats,
                    isLoading = false,
                    selectedIds = emptySet(),
                    isCurrentPinned = !location.isSaf && location.path in prefs.pinnedPaths
                )
            }
        }
    }

    fun refreshCurrentDirectory() {
        val state = _uiState.value
        if (state.currentLocation.isUsbHub) {
            refreshUsbDrives(autoOpenIfOnHub = false)
            return
        }
        if (state.isSearchActive && state.searchQuery.isNotBlank()) {
            onSearchQueryChange(state.searchQuery)
        } else {
            loadDirectory(state.currentLocation, resetCrumbs = false, explicitCrumbs = state.breadcrumbs)
        }
        refreshQuickLocations()
    }

    // Search
    fun openSearch() {
        if (_uiState.value.currentLocation.isUsbHub) return
        _uiState.update { it.copy(isSearchActive = true, selectedIds = emptySet()) }
    }

    fun closeSearch() {
        _uiState.update { it.copy(isSearchActive = false, searchQuery = "") }
        loadDirectory(_uiState.value.currentLocation, resetCrumbs = false, explicitCrumbs = _uiState.value.breadcrumbs)
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        viewModelScope.launch {
            val loc = _uiState.value.currentLocation
            val results = if (query.isBlank()) {
                fileRepository.listDirectory(loc)
            } else {
                fileRepository.searchDirectory(loc, query)
            }
            rawItems = results
            val prefs = _uiState.value.preferences
            _uiState.update {
                it.copy(
                    items = applySort(results, prefs.sortOption, prefs.sortDirection),
                    stats = DirectoryStats(
                        folderCount = results.count { item -> item.isDirectory },
                        fileCount = results.count { item -> !item.isDirectory },
                        totalBytes = results.sumOf { item -> item.sizeBytes }
                    )
                )
            }
        }
    }

    // Selection
    fun toggleSelection(item: FileItem) {
        _uiState.update { state ->
            val next = state.selectedIds.toMutableSet()
            if (!next.add(item.id)) next.remove(item.id)
            state.copy(selectedIds = next)
        }
    }

    fun selectAll() {
        _uiState.update { state ->
            val allIds = state.items.map { it.id }.toSet()
            val next = if (state.selectedIds.size == allIds.size) emptySet() else allIds
            state.copy(selectedIds = next)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = emptySet()) }
    }

    // Copy / Cut / Paste
    fun copyItems(items: List<FileItem>) {
        if (items.isEmpty()) return
        _uiState.update {
            it.copy(
                clipboard = ClipboardState(items = items, operation = ClipboardOperation.COPY),
                selectedIds = emptySet()
            )
        }
        val label = if (items.size == 1) "\"${items.first().name}\"" else "${items.size} items"
        emitMessage("Copied $label to clipboard")
    }

    fun cutItems(items: List<FileItem>) {
        if (items.isEmpty()) return
        _uiState.update {
            it.copy(
                clipboard = ClipboardState(items = items, operation = ClipboardOperation.CUT),
                selectedIds = emptySet()
            )
        }
        val label = if (items.size == 1) "\"${items.first().name}\"" else "${items.size} items"
        emitMessage("Cut $label — navigate to a folder and tap Paste")
    }

    fun clearClipboard() {
        _uiState.update { it.copy(clipboard = null) }
    }

    fun pasteHere() {
        val clip = _uiState.value.clipboard ?: return
        val target = _uiState.value.currentLocation
        if (target.isUsbHub) {
            emitMessage("Open a USB drive or folder before pasting", isError = true)
            return
        }
        executeTransfer(
            items = clip.items,
            target = target,
            isMove = clip.operation == ClipboardOperation.CUT,
            resolution = ConflictResolution.ASK,
            clearClipboardOnSuccess = clip.operation == ClipboardOperation.CUT
        )
    }

    // Drag and Drop execution
    fun handleDrop(draggedItems: List<FileItem>, target: DirectoryLocation) {
        if (draggedItems.isEmpty() || target.isUsbHub) return
        val isMove = _uiState.value.preferences.dragActionMode == DragActionMode.MOVE
        executeTransfer(
            items = draggedItems,
            target = target,
            isMove = isMove,
            resolution = ConflictResolution.ASK,
            clearClipboardOnSuccess = false
        )
    }

    fun resolveConflict(resolution: ConflictResolution) {
        val pending = (_uiState.value.activeDialog as? ActiveDialog.Conflict)?.pending ?: return
        dismissDialog()
        executeTransfer(
            items = pending.items,
            target = pending.target,
            isMove = pending.isMove,
            resolution = resolution,
            clearClipboardOnSuccess = pending.clearClipboardOnSuccess
        )
    }

    private fun executeTransfer(
        items: List<FileItem>,
        target: DirectoryLocation,
        isMove: Boolean,
        resolution: ConflictResolution,
        clearClipboardOnSuccess: Boolean
    ) {
        viewModelScope.launch {
            when (val result = fileRepository.transferItems(items, target, isMove, resolution)) {
                is TransferResult.Success -> {
                    if (clearClipboardOnSuccess) {
                        _uiState.update { it.copy(clipboard = null) }
                    }
                    _uiState.update { it.copy(selectedIds = emptySet()) }
                    val verb = if (result.isMove) "Moved" else "Copied"
                    val noun = if (result.movedOrCopiedCount == 1) "1 item" else "${result.movedOrCopiedCount} items"
                    emitMessage("$verb $noun to ${result.targetName}")
                    refreshCurrentDirectory()
                }
                is TransferResult.Conflict -> {
                    _uiState.update {
                        it.copy(
                            activeDialog = ActiveDialog.Conflict(
                                PendingTransfer(
                                    items = items,
                                    target = target,
                                    isMove = isMove,
                                    conflictingNames = result.conflictingNames,
                                    clearClipboardOnSuccess = clearClipboardOnSuccess
                                )
                            )
                        )
                    }
                }
                is TransferResult.Error -> {
                    emitMessage(result.message, isError = true)
                }
            }
        }
    }

    // Create / Rename / Delete
    fun showDialog(dialog: ActiveDialog) {
        _uiState.update { it.copy(activeDialog = dialog) }
    }

    fun dismissDialog() {
        _uiState.update { it.copy(activeDialog = null) }
    }

    fun createFolder(name: String) {
        val parent = _uiState.value.currentLocation
        if (parent.isUsbHub) {
            emitMessage("Open a USB drive or folder first", isError = true)
            return
        }
        viewModelScope.launch {
            fileRepository.createFolder(parent, name)
                .onSuccess { created ->
                    dismissDialog()
                    emitMessage("Created folder \"$created\"")
                    refreshCurrentDirectory()
                }
                .onFailure { err ->
                    emitMessage(err.message ?: "Failed to create folder", isError = true)
                }
        }
    }

    fun createTextFile(name: String, initialContent: String = "") {
        val parent = _uiState.value.currentLocation
        if (parent.isUsbHub) {
            emitMessage("Open a USB drive or folder first", isError = true)
            return
        }
        viewModelScope.launch {
            fileRepository.createTextFile(parent, name, initialContent)
                .onSuccess { created ->
                    dismissDialog()
                    emitMessage("Created file \"$created\"")
                    refreshCurrentDirectory()
                }
                .onFailure { err ->
                    emitMessage(err.message ?: "Failed to create file", isError = true)
                }
        }
    }

    fun renameItem(item: FileItem, newName: String) {
        viewModelScope.launch {
            fileRepository.renameItem(item, newName)
                .onSuccess { updated ->
                    dismissDialog()
                    _uiState.update { it.copy(selectedIds = emptySet()) }
                    emitMessage("Renamed to \"$updated\"")
                    refreshCurrentDirectory()
                }
                .onFailure { err ->
                    emitMessage(err.message ?: "Rename failed", isError = true)
                }
        }
    }

    fun confirmDeleteItems(items: List<FileItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            fileRepository.deleteItems(items)
                .onSuccess { count ->
                    dismissDialog()
                    _uiState.update { state ->
                        val deletedIds = items.map { it.id }.toSet()
                        val remainingClip = state.clipboard?.items?.filterNot { it.id in deletedIds }
                        state.copy(
                            selectedIds = emptySet(),
                            clipboard = if (remainingClip.isNullOrEmpty()) null else state.clipboard?.copy(items = remainingClip)
                        )
                    }
                    val noun = if (count == 1) "1 item" else "$count items"
                    emitMessage("Deleted $noun")
                    refreshCurrentDirectory()
                }
                .onFailure { err ->
                    dismissDialog()
                    emitMessage(err.message ?: "Delete failed", isError = true)
                }
        }
    }

    // Preview & Edit
    fun openFile(item: FileItem) {
        when {
            item.isTextEditable -> {
                _uiState.update { it.copy(activeDialog = ActiveDialog.TextPreview(item, "", isLoading = true)) }
                viewModelScope.launch {
                    fileRepository.readTextContent(item)
                        .onSuccess { text ->
                            _uiState.update { it.copy(activeDialog = ActiveDialog.TextPreview(item, text, isLoading = false)) }
                        }
                        .onFailure {
                            dismissDialog()
                            emitMessage("Unable to open \"${item.name}\"", isError = true)
                        }
                }
            }
            item.isImagePreviewable -> {
                _uiState.update { it.copy(activeDialog = ActiveDialog.ImagePreview(item)) }
            }
            else -> {
                _uiState.update { it.copy(activeDialog = ActiveDialog.Properties(item)) }
            }
        }
    }

    fun saveTextFile(item: FileItem, newContent: String) {
        viewModelScope.launch {
            fileRepository.saveTextContent(item, newContent)
                .onSuccess {
                    dismissDialog()
                    emitMessage("Saved \"${item.name}\"")
                    refreshCurrentDirectory()
                }
                .onFailure {
                    emitMessage("Failed to save \"${item.name}\"", isError = true)
                }
        }
    }

    // External Imports & SAF Mounting (Zero Broad Permissions)
    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val target = _uiState.value.currentLocation
        if (target.isUsbHub) {
            emitMessage("Open a USB drive or folder before importing", isError = true)
            return
        }
        viewModelScope.launch {
            fileRepository.importUrisToDirectory(uris, target)
                .onSuccess { count ->
                    val noun = if (count == 1) "1 file" else "$count files"
                    emitMessage("Imported $noun into ${target.name}")
                    refreshCurrentDirectory()
                }
                .onFailure { err ->
                    emitMessage(err.message ?: "Import failed", isError = true)
                }
        }
    }

    fun mountSafTree(uri: Uri, fromUsbFlow: Boolean = false) {
        val uriString = uri.toString()
        viewModelScope.launch {
            preferencesRepository.addMountedSafUri(uriString)
            val updatedUris = _uiState.value.preferences.mountedSafUris + uriString
            val status = usbOtgManager.scanUsbStatus(updatedUris)
            _uiState.update { it.copy(usbStatus = status) }

            val matchedDrive = status.mountedDrives.firstOrNull { it.linkedSafUri == uriString }
            if (matchedDrive != null) {
                emitMessage("Opened USB drive \"${matchedDrive.label}\"")
                openUsbDrive(matchedDrive)
                return@launch
            }

            val root = fileRepository.safHelper.getRootLocation(uriString)
            if (root != null) {
                emitMessage("Mounted \"${root.name}\"")
                if (fromUsbFlow) {
                    loadDirectory(root, resetCrumbs = false, explicitCrumbs = listOf(DirectoryLocation.USB_HUB, root))
                } else {
                    navigateTo(root, resetCrumbs = true)
                }
            } else {
                emitMessage("Could not access mounted folder", isError = true)
            }
        }
    }

    // Preferences
    fun toggleDarkTheme() {
        val next = !_uiState.value.preferences.isDarkTheme
        viewModelScope.launch { preferencesRepository.setDarkTheme(next) }
    }

    fun toggleViewMode() {
        val next = if (_uiState.value.preferences.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
        viewModelScope.launch { preferencesRepository.setViewMode(next) }
    }

    fun toggleDragActionMode() {
        val next = if (_uiState.value.preferences.dragActionMode == DragActionMode.MOVE) {
            DragActionMode.COPY
        } else {
            DragActionMode.MOVE
        }
        viewModelScope.launch { preferencesRepository.setDragActionMode(next) }
        val modeLabel = if (next == DragActionMode.MOVE) "Move" else "Copy"
        emitMessage("Drag-and-drop mode: $modeLabel")
    }

    fun setSort(option: SortOption) {
        val current = _uiState.value.preferences
        val direction = if (current.sortOption == option) {
            if (current.sortDirection == SortDirection.ASC) SortDirection.DESC else SortDirection.ASC
        } else {
            SortDirection.ASC
        }
        viewModelScope.launch { preferencesRepository.setSort(option, direction) }
    }

    fun togglePinFolder(path: String) {
        viewModelScope.launch {
            preferencesRepository.togglePinnedPath(path)
            val wasPinned = path in _uiState.value.preferences.pinnedPaths
            emitMessage(if (wasPinned) "Removed from quick folders" else "Pinned to quick folders")
        }
    }

    fun canDropOnTarget(draggedItems: List<FileItem>, target: DirectoryLocation): Boolean {
        if (target.isUsbHub) return false
        val isMove = _uiState.value.preferences.dragActionMode == DragActionMode.MOVE
        return draggedItems.all { item ->
            if (!item.isSaf && !target.isSaf) {
                val srcFile = File(item.path)
                val destDir = File(target.path)
                val srcPath = srcFile.absolutePath
                val destPath = destDir.absolutePath
                val isSelfOrDescendant = item.isDirectory &&
                    (destPath == srcPath || destPath.startsWith(srcPath + File.separator))
                val isSameParentMove = isMove && srcFile.parentFile?.absolutePath == destPath
                !isSelfOrDescendant && !isSameParentMove
            } else if (item.isSaf && target.isSaf) {
                !(item.isDirectory && item.documentId == target.documentId)
            } else {
                true
            }
        }
    }

    private fun applySort(items: List<FileItem>, option: SortOption, direction: SortDirection): List<FileItem> {
        val comparator = Comparator<FileItem> { a, b ->
            if (a.isDirectory != b.isDirectory) {
                return@Comparator if (a.isDirectory) -1 else 1
            }
            val cmp = when (option) {
                SortOption.NAME -> a.name.lowercase().compareTo(b.name.lowercase())
                SortOption.MODIFIED -> a.lastModifiedMillis.compareTo(b.lastModifiedMillis)
                SortOption.SIZE -> a.sizeBytes.compareTo(b.sizeBytes)
                SortOption.TYPE -> a.extension.lowercase().compareTo(b.extension.lowercase())
            }
            if (direction == SortDirection.ASC) cmp else -cmp
        }
        return items.sortedWith(comparator)
    }

    private fun emitMessage(message: String, isError: Boolean = false) {
        _events.trySend(UiEvent.ShowMessage(message, isError))
    }

    class Factory(
        private val fileRepository: FileRepository,
        private val preferencesRepository: PreferencesRepository,
        private val usbOtgManager: UsbOtgManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FileManagerViewModel(fileRepository, preferencesRepository, usbOtgManager) as T
        }
    }
}
