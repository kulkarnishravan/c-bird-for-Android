package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FileCategory {
    FOLDER,
    TEXT,
    CODE,
    IMAGE,
    AUDIO,
    VIDEO,
    PDF,
    ARCHIVE,
    OTHER
}

enum class ClipboardOperation {
    COPY,
    CUT
}

enum class SortOption {
    NAME,
    MODIFIED,
    SIZE,
    TYPE
}

enum class SortDirection {
    ASC,
    DESC
}

enum class ViewMode {
    LIST,
    GRID
}

enum class DragActionMode {
    MOVE,
    COPY
}

enum class ConflictResolution {
    ASK,
    REPLACE,
    KEEP_BOTH
}

data class FileItem(
    val id: String,
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val childCount: Int = 0,
    val extension: String = "",
    val category: FileCategory = FileCategory.OTHER,
    val mimeType: String = "application/octet-stream",
    val isSaf: Boolean = false,
    val treeUriString: String? = null,
    val documentId: String? = null
) {
    val isTextEditable: Boolean
        get() = !isDirectory && (category == FileCategory.TEXT || category == FileCategory.CODE)

    val isImagePreviewable: Boolean
        get() = !isDirectory && category == FileCategory.IMAGE
}

data class DirectoryLocation(
    val name: String,
    val path: String,
    val isSaf: Boolean = false,
    val treeUriString: String? = null,
    val documentId: String? = null,
    val isUsbHub: Boolean = false
) {
    val key: String
        get() = when {
            isUsbHub -> "usb_hub"
            isSaf -> "saf:${treeUriString.orEmpty()}|${documentId.orEmpty()}"
            else -> "local:$path"
        }

    companion object {
        val USB_HUB = DirectoryLocation(
            name = "USB Drives",
            path = "usb://mounted",
            isUsbHub = true
        )
    }
}

data class QuickLocation(
    val id: String,
    val name: String,
    val location: DirectoryLocation,
    val isPinned: Boolean = false,
    val isMountedSaf: Boolean = false,
    val isUsbHub: Boolean = false
)

data class ClipboardState(
    val items: List<FileItem>,
    val operation: ClipboardOperation
)

data class DirectoryStats(
    val folderCount: Int = 0,
    val fileCount: Int = 0,
    val totalBytes: Long = 0L
)

data class PendingTransfer(
    val items: List<FileItem>,
    val target: DirectoryLocation,
    val isMove: Boolean,
    val conflictingNames: List<String>,
    val clearClipboardOnSuccess: Boolean = false
)

sealed class TransferResult {
    data class Success(val movedOrCopiedCount: Int, val targetName: String, val isMove: Boolean) : TransferResult()
    data class Conflict(val conflictingNames: List<String>) : TransferResult()
    data class Error(val message: String) : TransferResult()
}

object FileFormatting {
    fun formatSize(bytes: Long): String {
        if (bytes < 0) return "—"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return "—"
        val formatter = SimpleDateFormat("MMM d, HH:mm", Locale.US)
        return formatter.format(Date(millis))
    }

    fun categorize(extension: String, isDirectory: Boolean, mimeType: String? = null): FileCategory {
        if (isDirectory) return FileCategory.FOLDER
        val ext = extension.lowercase(Locale.US)
        if (mimeType != null) {
            when {
                mimeType.startsWith("image/") -> return FileCategory.IMAGE
                mimeType.startsWith("audio/") -> return FileCategory.AUDIO
                mimeType.startsWith("video/") -> return FileCategory.VIDEO
                mimeType == "application/pdf" -> return FileCategory.PDF
            }
        }
        return when (ext) {
            "txt", "md", "markdown", "log", "csv", "rtf", "ini", "env", "notes" -> FileCategory.TEXT
            "kt", "kts", "java", "xml", "json", "yaml", "yml", "html", "css", "js", "ts", "py", "sh", "gradle", "sql", "c", "cpp", "h" -> FileCategory.CODE
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "svg" -> FileCategory.IMAGE
            "mp3", "wav", "ogg", "flac", "m4a", "aac" -> FileCategory.AUDIO
            "mp4", "mkv", "mov", "webm", "avi" -> FileCategory.VIDEO
            "pdf" -> FileCategory.PDF
            "zip", "tar", "gz", "7z", "rar", "apk" -> FileCategory.ARCHIVE
            else -> FileCategory.OTHER
        }
    }

    fun guessMimeType(name: String, isDirectory: Boolean): String {
        if (isDirectory) return "vnd.android.document/directory"
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "txt", "log", "notes" -> "text/plain"
            "md", "markdown" -> "text/markdown"
            "csv" -> "text/csv"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "html" -> "text/html"
            "kt", "kts", "java", "js", "ts", "py", "sh", "yaml", "yml" -> "text/plain"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            "mp3" -> "audio/mpeg"
            "mp4" -> "video/mp4"
            else -> "application/octet-stream"
        }
    }

    fun sanitizeName(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed == "." || trimmed == "..") return null
        if (trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains('\u0000')) return null
        return trimmed
    }

    fun makeUniqueName(desiredName: String, existingNames: Set<String>, isDirectory: Boolean): String {
        if (desiredName !in existingNames) return desiredName
        val dotIndex = if (!isDirectory) desiredName.lastIndexOf('.') else -1
        val base = if (dotIndex > 0) desiredName.substring(0, dotIndex) else desiredName
        val ext = if (dotIndex > 0) desiredName.substring(dotIndex) else ""
        var counter = 1
        while (true) {
            val candidate = "$base ($counter)$ext"
            if (candidate !in existingNames) return candidate
            counter++
        }
    }
}
