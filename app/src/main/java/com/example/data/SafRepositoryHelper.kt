package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.io.InputStream

/**
 * Native Android Storage Access Framework (SAF) helper built directly on DocumentsContract
 * with zero broad storage permissions required.
 */
class SafRepositoryHelper(private val context: Context) {

    private val resolver = context.contentResolver

    fun getRootLocation(treeUriString: String): DirectoryLocation? {
        return runCatching {
            val treeUri = Uri.parse(treeUriString)
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            val name = queryDisplayName(docUri) ?: rootDocId.substringAfterLast(':').ifBlank { "Mounted Folder" }
            DirectoryLocation(
                name = name,
                path = docUri.toString(),
                isSaf = true,
                treeUriString = treeUriString,
                documentId = rootDocId
            )
        }.getOrNull()
    }

    fun listChildren(treeUriString: String, parentDocId: String): List<FileItem> {
        val treeUri = Uri.parse(treeUriString)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        val items = mutableListOf<FileItem>()
        runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "Unnamed" else "Unnamed"
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "application/octet-stream" else "application/octet-stream"
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val ext = if (isDir) "" else name.substringAfterLast('.', "")
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                    items.add(
                        FileItem(
                            id = "saf:$treeUriString|$docId",
                            name = name,
                            path = docUri.toString(),
                            isDirectory = isDir,
                            sizeBytes = if (isDir) 0L else size,
                            lastModifiedMillis = modified,
                            childCount = 0,
                            extension = ext,
                            category = FileFormatting.categorize(ext, isDir, mime),
                            mimeType = mime,
                            isSaf = true,
                            treeUriString = treeUriString,
                            documentId = docId
                        )
                    )
                }
            }
        }
        return items
    }

    fun createDirectory(treeUriString: String, parentDocId: String, name: String): String? {
        val treeUri = Uri.parse(treeUriString)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val created = DocumentsContract.createDocument(
            resolver,
            parentUri,
            DocumentsContract.Document.MIME_TYPE_DIR,
            name
        ) ?: return null
        return DocumentsContract.getDocumentId(created)
    }

    fun createFile(treeUriString: String, parentDocId: String, name: String, mimeType: String, content: ByteArray = ByteArray(0)): Uri? {
        val treeUri = Uri.parse(treeUriString)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val created = DocumentsContract.createDocument(resolver, parentUri, mimeType, name) ?: return null
        if (content.isNotEmpty()) {
            resolver.openOutputStream(created, "wt")?.use { out ->
                out.write(content)
            }
        }
        return created
    }

    fun createFileFromStream(treeUriString: String, parentDocId: String, name: String, mimeType: String, input: InputStream): Uri? {
        val treeUri = Uri.parse(treeUriString)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val created = DocumentsContract.createDocument(resolver, parentUri, mimeType, name) ?: return null
        resolver.openOutputStream(created, "wt")?.use { out ->
            input.copyTo(out)
        }
        return created
    }

    fun deleteDocument(treeUriString: String, docId: String): Boolean {
        val treeUri = Uri.parse(treeUriString)
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        return runCatching { DocumentsContract.deleteDocument(resolver, docUri) }.getOrDefault(false)
    }

    fun renameDocument(treeUriString: String, docId: String, newName: String): Boolean {
        val treeUri = Uri.parse(treeUriString)
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        return runCatching { DocumentsContract.renameDocument(resolver, docUri, newName) != null }.getOrDefault(false)
    }

    fun readText(uriString: String): String {
        val uri = Uri.parse(uriString)
        return resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
    }

    fun writeText(uriString: String, content: String): Boolean {
        val uri = Uri.parse(uriString)
        return runCatching {
            resolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(content) }
            true
        }.getOrDefault(false)
    }

    fun copyLocalToSaf(source: File, targetTreeUri: String, targetParentDocId: String, targetName: String): Boolean {
        return if (source.isDirectory) {
            val newDirId = createDirectory(targetTreeUri, targetParentDocId, targetName) ?: return false
            source.listFiles()?.forEach { child ->
                if (!copyLocalToSaf(child, targetTreeUri, newDirId, child.name)) return false
            }
            true
        } else {
            val mime = FileFormatting.guessMimeType(targetName, false)
            source.inputStream().use { input ->
                createFileFromStream(targetTreeUri, targetParentDocId, targetName, mime, input) != null
            }
        }
    }

    fun copySafToLocal(sourceItem: FileItem, targetFile: File): Boolean {
        val treeUri = sourceItem.treeUriString ?: return false
        val docId = sourceItem.documentId ?: return false
        return if (sourceItem.isDirectory) {
            if (!targetFile.exists() && !targetFile.mkdirs()) return false
            val children = listChildren(treeUri, docId)
            children.forEach { child ->
                if (!copySafToLocal(child, File(targetFile, child.name))) return false
            }
            true
        } else {
            val srcUri = Uri.parse(sourceItem.path)
            resolver.openInputStream(srcUri)?.use { input ->
                targetFile.outputStream().use { out -> input.copyTo(out) }
                true
            } ?: false
        }
    }

    fun copySafToSaf(sourceItem: FileItem, targetTreeUri: String, targetParentDocId: String, targetName: String): Boolean {
        val srcTree = sourceItem.treeUriString ?: return false
        val srcDocId = sourceItem.documentId ?: return false
        return if (sourceItem.isDirectory) {
            val newDirId = createDirectory(targetTreeUri, targetParentDocId, targetName) ?: return false
            listChildren(srcTree, srcDocId).forEach { child ->
                if (!copySafToSaf(child, targetTreeUri, newDirId, child.name)) return false
            }
            true
        } else {
            val srcUri = Uri.parse(sourceItem.path)
            resolver.openInputStream(srcUri)?.use { input ->
                createFileFromStream(targetTreeUri, targetParentDocId, targetName, sourceItem.mimeType, input) != null
            } ?: false
        }
    }

    fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }
}
