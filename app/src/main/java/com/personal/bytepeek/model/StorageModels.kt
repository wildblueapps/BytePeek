package com.personal.bytepeek.model

import androidx.compose.ui.graphics.Color
import java.util.Locale

enum class FileCategory(
    val label: String,
    val fillColor: Color,
    val borderColor: Color
) {
    VIDEO(
        label = "Video",
        fillColor = Color(0xFFD94662),
        borderColor = Color(0xFFB3324B)
    ),
    AUDIO(
        label = "Audio",
        fillColor = Color(0xFF7C5CE6),
        borderColor = Color(0xFF6143C7)
    ),
    IMAGES(
        label = "Images",
        fillColor = Color(0xFF1A9E78),
        borderColor = Color(0xFF127D5E)
    ),
    APKS(
        label = "APKs",
        fillColor = Color(0xFFD97706),
        borderColor = Color(0xFFB45E04)
    ),
    DOCUMENTS(
        label = "Documents",
        fillColor = Color(0xFF2563EB),
        borderColor = Color(0xFF1D4ED8)
    ),
    FOLDERS(
        label = "Folders",
        fillColor = Color(0xFF0E7490),
        borderColor = Color(0xFF0A566B)
    ),
    OTHER(
        label = "Other",
        fillColor = Color(0xFF475569),
        borderColor = Color(0xFF334155)
    ),
    SMALL_ITEMS(
        label = "Small items",
        fillColor = Color(0xFF374151),
        borderColor = Color(0xFF1F2937)
    );

    companion object {
        private val videoExts = setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v", "ts", "flv")
        private val audioExts = setOf("mp3", "flac", "wav", "aac", "ogg", "m4a", "opus", "wma")
        private val imageExts = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp", "dng", "raw", "svg")
        private val apkExts = setOf("apk", "apks", "apkm", "xapk", "obb", "aab")
        private val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "json", "xml", "epub", "zip", "rar", "7z", "tar", "gz")

        fun fromNode(node: FileNode): FileCategory {
            if (node.isDirectory) return FOLDERS
            val ext = node.name.substringAfterLast('.', "").lowercase(Locale.US)
            return when (ext) {
                in videoExts -> VIDEO
                in audioExts -> AUDIO
                in imageExts -> IMAGES
                in apkExts -> APKS
                in docExts -> DOCUMENTS
                else -> OTHER
            }
        }
    }
}

data class FileNode(
    val name: String,
    val path: String,
    val size: Long,
    val isDirectory: Boolean,
    val children: List<FileNode> = emptyList()
) {
    val category: FileCategory
        get() = FileCategory.fromNode(this)

    /**
     * Locates a descendant node matching [targetPath].
     */
    fun findByPath(targetPath: String): FileNode? {
        if (path == targetPath) return this
        if (!isDirectory) return null
        for (child in children) {
            if (targetPath == child.path || targetPath.startsWith(child.path + "/")) {
                return child.findByPath(targetPath)
            }
        }
        return null
    }

    /**
     * Returns a new tree with [targetPath] removed and every ancestor directory's
     * size immediately recalculated without forcing a full disk rescan.
     */
    fun withoutPath(targetPath: String): FileNode {
        if (!isDirectory) return this
        var modified = false
        val updatedChildren = buildList(children.size) {
            for (child in children) {
                when {
                    child.path == targetPath -> {
                        modified = true
                    }
                    child.isDirectory && targetPath.startsWith(child.path + "/") -> {
                        val updatedChild = child.withoutPath(targetPath)
                        if (updatedChild !== child) {
                            modified = true
                        }
                        add(updatedChild)
                    }
                    else -> add(child)
                }
            }
        }

        if (!modified) return this

        val sorted = updatedChildren.sortedByDescending { it.size }
        val newSize = sorted.sumOf { it.size }
        return copy(size = newSize, children = sorted)
    }
}

data class ScanProgress(
    val filesScanned: Long = 0L,
    val foldersScanned: Long = 0L,
    val totalSizeFound: Long = 0L,
    val skippedPaths: Int = 0,
    val currentFolder: String = ""
)

data class AppStorageInfo(
    val packageName: String,
    val appName: String,
    val appBytes: Long,
    val userDataBytes: Long,
    val cacheBytes: Long,
    val totalBytes: Long
)
