package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class FileRepository(private val context: Context) {

    val safHelper = SafRepositoryHelper(context)

    val workspaceRoot: File by lazy {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        File(base, "FolioWorkspace")
    }

    val workspaceLocation: DirectoryLocation
        get() = DirectoryLocation(name = "Workspace", path = workspaceRoot.absolutePath)

    suspend fun ensureWorkspaceInitialized() = withContext(Dispatchers.IO) {
        if (!workspaceRoot.exists()) {
            workspaceRoot.mkdirs()
            seedInitialDirectoryTree(workspaceRoot)
        }
    }

    private fun seedInitialDirectoryTree(root: File) {
        val documents = File(root, "Documents").apply { mkdirs() }
        val projects = File(root, "Projects").apply { mkdirs() }
        val mobileApp = File(projects, "MobileApp").apply { mkdirs() }
        val downloads = File(root, "Downloads").apply { mkdirs() }
        val media = File(root, "Media").apply { mkdirs() }
        val archive = File(root, "Archive").apply { mkdirs() }

        File(root, "Quick_Guide.txt").writeText(
            """
            C-BIRD — QUICK GUIDE
            ====================

            • Tap any folder to open it, or tap breadcrumbs above to jump back.
            • Drag the grip icon (or long-press & drag) on any file or folder,
              then drop it onto another folder, the Parent row, or any breadcrumb!
            • Toggle "Drag: Move / Copy" in the toolbar to choose drag behavior.
            • Use Copy / Cut from the menu or multi-select bar, navigate anywhere,
              and tap "Paste Here" on the floating clipboard dock.
            • Tap '+' to create folders, text files, import device files, or mount
              any device folder via Android Storage Access Framework.
            """.trimIndent()
        )

        File(documents, "Meeting_Notes.md").writeText(
            """
            # Product Sync — Q4 Roadmap

            - Finalize dark obsidian UI tokens
            - Verify drag-and-drop onto breadcrumb ancestors
            - Support conflict resolution (Replace / Keep Both)
            - Ship SAF external folder mounting
            """.trimIndent()
        )

        File(documents, "Budget_2026.csv").writeText(
            """
            Category,Planned,Actual,Status
            Infrastructure,1200,1140,On Track
            Design Assets,450,380,Under Budget
            Testing Devices,900,900,Completed
            """.trimIndent()
        )

        File(projects, "README.md").writeText(
            """
            # Projects Workspace

            Organize active source trees and specifications here.
            Try dragging files between MobileApp and Archive!
            """.trimIndent()
        )

        File(mobileApp, "ThemeConfig.json").writeText(
            """
            {
              "app": "C-bird",
              "theme": "light-blue-white",
              "accent": "#0EA5E9",
              "secondary": "#0284C7",
              "fontMono": "JetBrains Mono",
              "dragAndDrop": true
            }
            """.trimIndent()
        )

        File(mobileApp, "Main.kt").writeText(
            """
            fun main() {
                println("Ready to build native Android experiences.")
            }
            """.trimIndent()
        )

        File(downloads, "Release_Checklist.txt").writeText(
            """
            [x] Zero broad storage permissions
            [x] Real filesystem copy / cut / paste
            [x] Drag and drop into folders & breadcrumbs
            [ ] Move this file to Archive when done!
            """.trimIndent()
        )

        File(media, "Readme_Media.txt").writeText(
            "Use the '+' button -> Import photos or videos to bring media into this folder."
        )

        File(archive, "2025_Summary.txt").writeText(
            "Archived notes from the previous cycle."
        )
    }

    suspend fun listDirectory(location: DirectoryLocation): List<FileItem> = withContext(Dispatchers.IO) {
        if (location.isSaf) {
            val treeUri = location.treeUriString ?: return@withContext emptyList()
            val docId = location.documentId ?: return@withContext emptyList()
            return@withContext safHelper.listChildren(treeUri, docId)
        }
        val dir = File(location.path)
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
        dir.listFiles()?.map { it.toFileItem() } ?: emptyList()
    }

    suspend fun searchDirectory(location: DirectoryLocation, query: String): List<FileItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return@withContext listDirectory(location)
        if (location.isSaf) {
            val treeUri = location.treeUriString ?: return@withContext emptyList()
            val docId = location.documentId ?: return@withContext emptyList()
            val results = mutableListOf<FileItem>()
            fun walkSaf(currentDocId: String, depth: Int) {
                if (depth > 4 || results.size >= 150) return
                val children = safHelper.listChildren(treeUri, currentDocId)
                for (child in children) {
                    if (child.name.lowercase().contains(trimmed)) {
                        results.add(child)
                    }
                    if (child.isDirectory && child.documentId != null) {
                        walkSaf(child.documentId, depth + 1)
                    }
                }
            }
            walkSaf(docId, 0)
            return@withContext results
        }
        val root = File(location.path)
        if (!root.exists() || !root.isDirectory) return@withContext emptyList()
        root.walkTopDown()
            .maxDepth(6)
            .drop(1)
            .filter { it.name.lowercase().contains(trimmed) }
            .take(150)
            .map { it.toFileItem() }
            .toList()
    }

    suspend fun getQuickLocations(pinnedPaths: Set<String>, mountedSafUris: Set<String>): List<QuickLocation> =
        withContext(Dispatchers.IO) {
            val list = mutableListOf<QuickLocation>()
            list.add(
                QuickLocation(
                    id = "root_usb_drives",
                    name = "USB Drives",
                    location = DirectoryLocation.USB_HUB,
                    isUsbHub = true
                )
            )
            list.add(
                QuickLocation(
                    id = "root_workspace",
                    name = "Workspace",
                    location = workspaceLocation
                )
            )
            val defaultSubs = listOf("Documents", "Projects", "Downloads", "Media", "Archive")
            defaultSubs.forEach { folderName ->
                val sub = File(workspaceRoot, folderName)
                if (sub.exists() && sub.isDirectory) {
                    list.add(
                        QuickLocation(
                            id = "default_$folderName",
                            name = folderName,
                            location = DirectoryLocation(name = folderName, path = sub.absolutePath)
                        )
                    )
                }
            }
            pinnedPaths.forEach { path ->
                val file = File(path)
                if (file.exists() && file.isDirectory && list.none { it.location.path == file.absolutePath }) {
                    list.add(
                        QuickLocation(
                            id = "pin_${file.absolutePath}",
                            name = file.name,
                            location = DirectoryLocation(name = file.name, path = file.absolutePath),
                            isPinned = true
                        )
                    )
                }
            }
            mountedSafUris.forEach { uriStr ->
                safHelper.getRootLocation(uriStr)?.let { safLoc ->
                    list.add(
                        QuickLocation(
                            id = "saf_$uriStr",
                            name = safLoc.name,
                            location = safLoc,
                            isMountedSaf = true
                        )
                    )
                }
            }
            list
        }

    fun buildBreadcrumbsForLocal(location: DirectoryLocation): List<DirectoryLocation> {
        val rootCanonical = workspaceRoot.canonicalPath
        val currentFile = File(location.path)
        val currentCanonical = runCatching { currentFile.canonicalPath }.getOrDefault(location.path)
        if (currentCanonical == rootCanonical || !currentCanonical.startsWith(rootCanonical)) {
            return listOf(workspaceLocation)
        }
        val relative = currentCanonical.removePrefix(rootCanonical).trimStart(File.separatorChar)
        val crumbs = mutableListOf(workspaceLocation)
        if (relative.isNotEmpty()) {
            var running = workspaceRoot
            relative.split(File.separatorChar).forEach { segment ->
                running = File(running, segment)
                crumbs.add(DirectoryLocation(name = segment, path = running.absolutePath))
            }
        }
        return crumbs
    }

    suspend fun createFolder(parent: DirectoryLocation, rawName: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanName = FileFormatting.sanitizeName(rawName)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid folder name"))

        if (parent.isSaf) {
            val treeUri = parent.treeUriString ?: return@withContext Result.failure(IllegalStateException("Missing storage URI"))
            val docId = parent.documentId ?: return@withContext Result.failure(IllegalStateException("Missing folder ID"))
            val existing = safHelper.listChildren(treeUri, docId).map { it.name }.toSet()
            if (cleanName in existing) {
                return@withContext Result.failure(IllegalStateException("A folder named \"$cleanName\" already exists"))
            }
            val created = safHelper.createDirectory(treeUri, docId, cleanName)
            return@withContext if (created != null) Result.success(cleanName) else Result.failure(IllegalStateException("Could not create folder"))
        }

        val target = File(parent.path, cleanName)
        if (target.exists()) {
            return@withContext Result.failure(IllegalStateException("An item named \"$cleanName\" already exists"))
        }
        if (target.mkdirs()) Result.success(cleanName) else Result.failure(IllegalStateException("Failed to create folder"))
    }

    suspend fun createTextFile(parent: DirectoryLocation, rawName: String, content: String = ""): Result<String> =
        withContext(Dispatchers.IO) {
            val cleanName = FileFormatting.sanitizeName(rawName)
                ?: return@withContext Result.failure(IllegalArgumentException("Invalid file name"))
            val finalName = if (cleanName.contains('.')) cleanName else "$cleanName.txt"

            if (parent.isSaf) {
                val treeUri = parent.treeUriString ?: return@withContext Result.failure(IllegalStateException("Missing storage URI"))
                val docId = parent.documentId ?: return@withContext Result.failure(IllegalStateException("Missing folder ID"))
                val mime = FileFormatting.guessMimeType(finalName, false)
                val created = safHelper.createFile(treeUri, docId, finalName, mime, content.toByteArray())
                return@withContext if (created != null) Result.success(finalName) else Result.failure(IllegalStateException("Could not create file"))
            }

            val target = File(parent.path, finalName)
            if (target.exists()) {
                return@withContext Result.failure(IllegalStateException("A file named \"$finalName\" already exists"))
            }
            runCatching {
                target.writeText(content)
                finalName
            }
        }

    suspend fun renameItem(item: FileItem, rawNewName: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanName = FileFormatting.sanitizeName(rawNewName)
            ?: return@withContext Result.failure(IllegalArgumentException("Invalid name"))
        if (cleanName == item.name) return@withContext Result.success(cleanName)

        if (item.isSaf) {
            val tree = item.treeUriString ?: return@withContext Result.failure(IllegalStateException("Missing URI"))
            val docId = item.documentId ?: return@withContext Result.failure(IllegalStateException("Missing ID"))
            return@withContext if (safHelper.renameDocument(tree, docId, cleanName)) {
                Result.success(cleanName)
            } else {
                Result.failure(IllegalStateException("Rename failed"))
            }
        }

        val src = File(item.path)
        val parent = src.parentFile ?: return@withContext Result.failure(IllegalStateException("Invalid parent"))
        val dest = File(parent, cleanName)
        if (dest.exists()) {
            return@withContext Result.failure(IllegalStateException("\"$cleanName\" already exists"))
        }
        if (src.renameTo(dest)) Result.success(cleanName) else Result.failure(IllegalStateException("Could not rename item"))
    }

    suspend fun deleteItems(items: List<FileItem>): Result<Int> = withContext(Dispatchers.IO) {
        var count = 0
        for (item in items) {
            val ok = if (item.isSaf) {
                val tree = item.treeUriString
                val docId = item.documentId
                if (tree != null && docId != null) safHelper.deleteDocument(tree, docId) else false
            } else {
                val file = File(item.path)
                if (file.canonicalPath == workspaceRoot.canonicalPath) false
                else file.deleteRecursively()
            }
            if (ok) count++
        }
        if (count > 0) Result.success(count) else Result.failure(IllegalStateException("Unable to delete selected items"))
    }

    suspend fun transferItems(
        items: List<FileItem>,
        target: DirectoryLocation,
        isMove: Boolean,
        resolution: ConflictResolution = ConflictResolution.ASK
    ): TransferResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext TransferResult.Error("No items selected")

        // Validation: prevent moving/copying a folder into itself or a descendant, or moving to exact same directory
        for (item in items) {
            if (!item.isSaf && !target.isSaf) {
                val srcFile = File(item.path)
                val destDir = File(target.path)
                val srcCanon = runCatching { srcFile.canonicalPath }.getOrDefault(item.path)
                val destCanon = runCatching { destDir.canonicalPath }.getOrDefault(target.path)
                if (item.isDirectory && (destCanon == srcCanon || destCanon.startsWith(srcCanon + File.separator))) {
                    return@withContext TransferResult.Error("Cannot transfer \"${item.name}\" into itself")
                }
                if (isMove && srcFile.parentFile?.canonicalPath == destCanon) {
                    return@withContext TransferResult.Error("\"${item.name}\" is already in ${target.name}")
                }
            } else if (item.isSaf && target.isSaf) {
                if (item.isDirectory && item.documentId == target.documentId) {
                    return@withContext TransferResult.Error("Cannot transfer \"${item.name}\" into itself")
                }
            }
        }

        val existingChildren = listDirectory(target)
        val existingByName = existingChildren.associateBy { it.name }
        val existingNames = existingByName.keys.toMutableSet()

        // Detect conflicts when ASK is requested
        if (resolution == ConflictResolution.ASK) {
            val conflicts = items.mapNotNull { item ->
                if (item.name in existingNames) {
                    // Copying a file into the exact same folder naturally creates a duplicate if Keep Both,
                    // or asks user if they want Keep Both / Replace.
                    item.name
                } else null
            }
            if (conflicts.isNotEmpty()) {
                return@withContext TransferResult.Conflict(conflicts)
            }
        }

        var completed = 0
        for (item in items) {
            val finalName = when {
                item.name !in existingNames -> item.name
                resolution == ConflictResolution.KEEP_BOTH ->
                    FileFormatting.makeUniqueName(item.name, existingNames, item.isDirectory)
                resolution == ConflictResolution.REPLACE -> {
                    // If replacing same exact file on copy, keep both instead of destroying source!
                    val isExactSameLocalFile = !item.isSaf && !target.isSaf &&
                        runCatching { File(item.path).canonicalPath == File(target.path, item.name).canonicalPath }.getOrDefault(false)
                    if (isExactSameLocalFile) {
                        FileFormatting.makeUniqueName(item.name, existingNames, item.isDirectory)
                    } else {
                        existingByName[item.name]?.let { existing ->
                            if (existing.isSaf && existing.treeUriString != null && existing.documentId != null) {
                                safHelper.deleteDocument(existing.treeUriString, existing.documentId)
                            } else if (!existing.isSaf) {
                                File(existing.path).deleteRecursively()
                            }
                        }
                        item.name
                    }
                }
                else -> item.name
            }

            val success = performSingleTransfer(item, target, finalName, isMove)
            if (success) {
                existingNames.add(finalName)
                completed++
            }
        }

        if (completed > 0) {
            TransferResult.Success(completed, target.name, isMove)
        } else {
            TransferResult.Error("Transfer failed for selected items")
        }
    }

    private fun performSingleTransfer(
        item: FileItem,
        target: DirectoryLocation,
        finalName: String,
        isMove: Boolean
    ): Boolean {
        return runCatching {
            when {
                !item.isSaf && !target.isSaf -> {
                    val src = File(item.path)
                    val dest = File(target.path, finalName)
                    if (isMove) {
                        if (src.renameTo(dest)) {
                            true
                        } else {
                            copyLocalRecursive(src, dest) && src.deleteRecursively()
                        }
                    } else {
                        copyLocalRecursive(src, dest)
                    }
                }
                !item.isSaf && target.isSaf -> {
                    val src = File(item.path)
                    val tree = target.treeUriString ?: return false
                    val parentId = target.documentId ?: return false
                    val copied = safHelper.copyLocalToSaf(src, tree, parentId, finalName)
                    if (copied && isMove) src.deleteRecursively()
                    copied
                }
                item.isSaf && !target.isSaf -> {
                    val dest = File(target.path, finalName)
                    val copied = safHelper.copySafToLocal(item, dest)
                    if (copied && isMove && item.treeUriString != null && item.documentId != null) {
                        safHelper.deleteDocument(item.treeUriString, item.documentId)
                    }
                    copied
                }
                else -> {
                    val tree = target.treeUriString ?: return false
                    val parentId = target.documentId ?: return false
                    val copied = safHelper.copySafToSaf(item, tree, parentId, finalName)
                    if (copied && isMove && item.treeUriString != null && item.documentId != null) {
                        safHelper.deleteDocument(item.treeUriString, item.documentId)
                    }
                    copied
                }
            }
        }.getOrDefault(false)
    }

    private fun copyLocalRecursive(source: File, destination: File): Boolean {
        return if (source.isDirectory) {
            if (!destination.exists() && !destination.mkdirs()) return false
            source.listFiles()?.forEach { child ->
                if (!copyLocalRecursive(child, File(destination, child.name))) return false
            }
            true
        } else {
            source.copyTo(destination, overwrite = true)
            true
        }
    }

    suspend fun readTextContent(item: FileItem): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (item.isSaf) {
                safHelper.readText(item.path)
            } else {
                val file = File(item.path)
                if (file.length() > 512 * 1024) {
                    file.inputStream().bufferedReader().use { reader ->
                        val buffer = CharArray(64 * 1024)
                        val read = reader.read(buffer)
                        String(buffer, 0, read.coerceAtLeast(0)) + "\n\n... [Preview truncated for large file]"
                    }
                } else {
                    file.readText()
                }
            }
        }
    }

    suspend fun saveTextContent(item: FileItem, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (item.isSaf) {
                if (!safHelper.writeText(item.path, content)) {
                    throw IllegalStateException("Could not save SAF file")
                }
            } else {
                File(item.path).writeText(content)
            }
        }
    }

    suspend fun importUrisToDirectory(uris: List<Uri>, target: DirectoryLocation): Result<Int> =
        withContext(Dispatchers.IO) {
            var count = 0
            val existingNames = listDirectory(target).map { it.name }.toMutableSet()
            for (uri in uris) {
                val rawName = resolveDisplayName(uri) ?: "imported_${System.currentTimeMillis()}"
                val safeName = FileFormatting.sanitizeName(rawName) ?: "imported_${System.currentTimeMillis()}"
                val uniqueName = FileFormatting.makeUniqueName(safeName, existingNames, false)

                val ok = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        if (target.isSaf) {
                            val tree = target.treeUriString ?: return@use false
                            val parentId = target.documentId ?: return@use false
                            val mime = context.contentResolver.getType(uri)
                                ?: FileFormatting.guessMimeType(uniqueName, false)
                            safHelper.createFileFromStream(tree, parentId, uniqueName, mime, input) != null
                        } else {
                            val dest = File(target.path, uniqueName)
                            dest.outputStream().use { out -> input.copyTo(out) }
                            true
                        }
                    } ?: false
                }.getOrDefault(false)

                if (ok) {
                    existingNames.add(uniqueName)
                    count++
                }
            }
            if (count > 0) Result.success(count)
            else Result.failure(IllegalStateException("No files were imported"))
        }

    private fun resolveDisplayName(uri: Uri): String? {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun File.toFileItem(): FileItem {
        val dir = isDirectory
        val ext = if (dir) "" else extension
        val mime = FileFormatting.guessMimeType(name, dir)
        val children = if (dir) list()?.size ?: 0 else 0
        return FileItem(
            id = "local:$absolutePath",
            name = name,
            path = absolutePath,
            isDirectory = dir,
            sizeBytes = if (dir) 0L else length(),
            lastModifiedMillis = lastModified(),
            childCount = children,
            extension = ext,
            category = FileFormatting.categorize(ext, dir, mime),
            mimeType = mime,
            isSaf = false
        )
    }
}
