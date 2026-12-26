package com.personal.bytepeek.scanner

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Environment
import android.os.SystemClock
import android.os.storage.StorageManager
import com.personal.bytepeek.model.FileNode
import com.personal.bytepeek.model.ScanProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files

object StorageScanner {

    private const val PROGRESS_THROTTLE_MS = 120L

    /**
     * Pulls exact hardware total & free bytes from the OS via StorageStatsManager,
     * matching what Samsung's My Files reports.
     */
    fun getDeviceStorageTotals(context: Context): Pair<Long, Long>? = runCatching {
        val storageStatsManager =
            context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        val uuid = StorageManager.UUID_DEFAULT
        val totalBytes = storageStatsManager.getTotalBytes(uuid)
        val freeBytes = storageStatsManager.getFreeBytes(uuid)
        totalBytes to freeBytes
    }.getOrNull()

    /**
     * Recursively scans external storage on [Dispatchers.IO].
     * - Skips symbolic links (via java.nio.file.Files.isSymbolicLink) and tracks canonical
     *   paths to prevent infinite cycles or double-counting.
     * - Skips unreadable directories (such as /Android/data and /Android/obb on Android 13+).
     * - Emits throttled live [ScanProgress] snapshots and honors coroutine cancellation.
     */
    suspend fun scanExternalStorage(
        rootDir: File = Environment.getExternalStorageDirectory(),
        onProgress: (ScanProgress) -> Unit
    ): FileNode = withContext(Dispatchers.IO) {
        val visitedCanonicalPaths = HashSet<String>(4096)
        var filesScanned = 0L
        var foldersScanned = 0L
        var totalSizeFound = 0L
        var skippedPaths = 0
        var lastEmitMs = 0L

        suspend fun emitThrottled(currentFolder: String, force: Boolean = false) {
            val now = SystemClock.elapsedRealtime()
            if (force || now - lastEmitMs >= PROGRESS_THROTTLE_MS) {
                lastEmitMs = now
                val snapshot = ScanProgress(
                    filesScanned = filesScanned,
                    foldersScanned = foldersScanned,
                    totalSizeFound = totalSizeFound,
                    skippedPaths = skippedPaths,
                    currentFolder = currentFolder
                )
                withContext(Dispatchers.Main.immediate) {
                    onProgress(snapshot)
                }
            }
        }

        suspend fun scanNode(file: File): FileNode? {
            currentCoroutineContext().ensureActive()

            // Skip symbolic links to prevent infinite loops and double-counting
            val isSymlink = runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(true)
            if (isSymlink) {
                skippedPaths++
                return null
            }

            if (!file.canRead()) {
                skippedPaths++
                return null
            }

            if (file.isDirectory) {
                val canonical = runCatching { file.canonicalPath }.getOrNull()
                if (canonical == null || !visitedCanonicalPaths.add(canonical)) {
                    skippedPaths++
                    return null
                }

                val rawChildren = try {
                    file.listFiles()
                } catch (_: SecurityException) {
                    null
                }

                if (rawChildren == null) {
                    // Unreadable system-restricted directory (e.g., /Android/data on Android 13+)
                    skippedPaths++
                    return null
                }

                foldersScanned++
                emitThrottled(file.absolutePath)

                val childNodes = ArrayList<FileNode>(rawChildren.size)
                var dirSize = 0L

                for (child in rawChildren) {
                    val scannedChild = scanNode(child)
                    if (scannedChild != null && scannedChild.size > 0L) {
                        childNodes.add(scannedChild)
                        dirSize += scannedChild.size
                    }
                }

                childNodes.sortByDescending { it.size }
                return FileNode(
                    name = file.name.ifEmpty { "Internal Storage" },
                    path = file.absolutePath,
                    size = dirSize,
                    isDirectory = true,
                    children = childNodes
                )
            } else {
                val length = runCatching { file.length() }.getOrDefault(0L)
                filesScanned++
                totalSizeFound += length
                if ((filesScanned and 63L) == 0L) {
                    emitThrottled(file.parent ?: file.absolutePath)
                }
                return FileNode(
                    name = file.name,
                    path = file.absolutePath,
                    size = length,
                    isDirectory = false
                )
            }
        }

        val root = scanNode(rootDir) ?: FileNode(
            name = "Internal Storage",
            path = rootDir.absolutePath,
            size = 0L,
            isDirectory = true,
            children = emptyList()
        )

        emitThrottled(rootDir.absolutePath, force = true)
        root.copy(name = "Internal Storage")
    }
}
