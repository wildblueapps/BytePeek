package com.personal.bytepeek

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.personal.bytepeek.model.AppStorageInfo
import com.personal.bytepeek.model.FileNode
import com.personal.bytepeek.model.ScanProgress
import com.personal.bytepeek.scanner.AppStatsScanner
import com.personal.bytepeek.scanner.StorageScanner
import com.personal.bytepeek.ui.screens.AppsTab
import com.personal.bytepeek.ui.screens.FilesTab
import com.personal.bytepeek.ui.theme.BytePeekTheme
import com.personal.bytepeek.util.PermissionHelper
import com.personal.bytepeek.util.formatBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BytePeekTheme {
                BytePeekApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BytePeekApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var permissions by remember { mutableStateOf(PermissionHelper.checkPermissions(context)) }

    // Tab 1: Files Treemap state
    var rootNode by remember { mutableStateOf<FileNode?>(null) }
    var pathStack by remember { mutableStateOf<List<String>>(emptyList()) }
    var isScanningFiles by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableStateOf(ScanProgress()) }
    var scanJob by remember { mutableStateOf<Job?>(null) }

    // Tab 2: Apps & Cache state
    var appStats by remember { mutableStateOf<List<AppStorageInfo>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(false) }
    var appsJob by remember { mutableStateOf<Job?>(null) }

    fun startStorageScan() {
        scanJob?.cancel()
        scanJob = scope.launch {
            isScanningFiles = true
            scanProgress = ScanProgress()
            try {
                val scannedRoot = StorageScanner.scanExternalStorage { progress ->
                    scanProgress = progress
                }
                rootNode = scannedRoot
                pathStack = listOf(scannedRoot.path)
            } catch (_: CancellationException) {
                snackbarHostState.showSnackbar("Storage scan cancelled")
            } catch (e: Exception) {
                snackbarHostState.showSnackbar("Scan failed: ${e.message ?: "Unknown error"}")
            } finally {
                isScanningFiles = false
            }
        }
    }

    fun refreshAppStats() {
        appsJob?.cancel()
        appsJob = scope.launch {
            isLoadingApps = true
            try {
                appStats = AppStatsScanner.loadInstalledAppStats(context)
            } catch (_: CancellationException) {
                // Cancelled cleanly
            } catch (e: Exception) {
                snackbarHostState.showSnackbar("Failed to load app stats: ${e.message ?: "Unknown error"}")
            } finally {
                isLoadingApps = false
            }
        }
    }

    val currentTab by rememberUpdatedState(selectedTab)

    // Automatically refresh permission states whenever returning from Android Settings (ON_RESUME)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val refreshed = PermissionHelper.checkPermissions(context)
                permissions = refreshed

                // Re-query app stats on resume in case user cleared cache in App Info
                if (refreshed.hasUsageStatsAccess && currentTab == 1) {
                    refreshAppStats()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Auto-start scan when All Files Access becomes granted and no tree is loaded yet
    LaunchedEffect(permissions.hasAllFilesAccess) {
        if (permissions.hasAllFilesAccess && rootNode == null && !isScanningFiles) {
            startStorageScan()
        }
    }

    // Auto-load app stats when Usage Access becomes granted
    LaunchedEffect(permissions.hasUsageStatsAccess) {
        if (permissions.hasUsageStatsAccess && appStats.isEmpty() && !isLoadingApps) {
            refreshAppStats()
        }
    }

    // System back button navigates up the folder hierarchy when inside a subfolder
    BackHandler(enabled = selectedTab == 0 && pathStack.size > 1) {
        pathStack = pathStack.dropLast(1)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (selectedTab == 0) "BytePeek" else "Apps & Cache")
                },
                actions = {
                    val canRefresh = if (selectedTab == 0) {
                        permissions.hasAllFilesAccess && !isScanningFiles
                    } else {
                        permissions.hasUsageStatsAccess && !isLoadingApps
                    }
                    if (canRefresh) {
                        IconButton(
                            onClick = {
                                if (selectedTab == 0) startStorageScan() else refreshAppStats()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = if (selectedTab == 0) "Rescan storage" else "Refresh apps"
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.GridView, contentDescription = null) },
                    label = { Text("Files") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Apps, contentDescription = null) },
                    label = { Text("Apps & Cache") }
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> FilesTab(
                    hasPermission = permissions.hasAllFilesAccess,
                    onRequestPermission = { PermissionHelper.openAllFilesAccessSettings(context) },
                    rootNode = rootNode,
                    currentPathStack = pathStack,
                    isScanning = isScanningFiles,
                    scanProgress = scanProgress,
                    onStartScan = ::startStorageScan,
                    onCancelScan = { scanJob?.cancel() },
                    onNavigateToPathIndex = { index ->
                        if (index in pathStack.indices) {
                            pathStack = pathStack.take(index + 1)
                        }
                    },
                    onDrillIntoFolder = { folder ->
                        pathStack = pathStack + folder.path
                    },
                    onDeleteFile = { fileNode ->
                        scope.launch {
                            val deleted = withContext(Dispatchers.IO) {
                                runCatching { File(fileNode.path).delete() }.getOrDefault(false)
                            }
                            if (deleted) {
                                // Immediately update in-memory tree sizes without forcing a full rescan
                                rootNode = rootNode?.withoutPath(fileNode.path)
                                snackbarHostState.showSnackbar(
                                    "Deleted ${fileNode.name} (freed ${formatBytes(fileNode.size)})"
                                )
                            } else {
                                snackbarHostState.showSnackbar(
                                    "Unable to delete ${fileNode.name}"
                                )
                            }
                        }
                    }
                )

                1 -> AppsTab(
                    hasUsagePermission = permissions.hasUsageStatsAccess,
                    onRequestUsagePermission = { PermissionHelper.openUsageAccessSettings(context) },
                    apps = appStats,
                    isLoading = isLoadingApps,
                    onAppClick = { app ->
                        PermissionHelper.openAppDetailsSettings(context, app.packageName)
                    }
                )
            }
        }
    }
}
