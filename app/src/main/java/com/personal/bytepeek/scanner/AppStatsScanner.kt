package com.personal.bytepeek.scanner

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import com.personal.bytepeek.model.AppStorageInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

object AppStatsScanner {

    /**
     * Queries [StorageStatsManager] and [PackageManager] for all installed applications
     * and returns App Size, User Data Size, and Cache Size sorted largest-first.
     */
    suspend fun loadInstalledAppStats(context: Context): List<AppStorageInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val storageStatsManager =
                context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
            val userHandle = Process.myUserHandle()
            val storageUuid = StorageManager.UUID_DEFAULT

            val installedApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(PackageManager.GET_META_DATA)
            }

            val results = ArrayList<AppStorageInfo>(installedApps.size)

            for (appInfo in installedApps) {
                currentCoroutineContext().ensureActive()

                val stats = try {
                    storageStatsManager.queryStatsForPackage(
                        storageUuid,
                        appInfo.packageName,
                        userHandle
                    )
                } catch (_: Exception) {
                    continue
                }

                // Per Android StorageStats docs, dataBytes includes cacheBytes.
                val appBytes = stats.appBytes.coerceAtLeast(0L)
                val cacheBytes = stats.cacheBytes.coerceAtLeast(0L)
                val userDataBytes = (stats.dataBytes - cacheBytes).coerceAtLeast(0L)
                val totalBytes = appBytes + userDataBytes + cacheBytes

                if (totalBytes <= 0L) continue

                val label = runCatching {
                    pm.getApplicationLabel(appInfo).toString()
                }.getOrDefault(appInfo.packageName)

                results.add(
                    AppStorageInfo(
                        packageName = appInfo.packageName,
                        appName = label,
                        appBytes = appBytes,
                        userDataBytes = userDataBytes,
                        cacheBytes = cacheBytes,
                        totalBytes = totalBytes
                    )
                )
            }

            results.sortedByDescending { it.totalBytes }
        }
}
