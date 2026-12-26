package com.personal.bytepeek.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.bytepeek.model.FileCategory
import com.personal.bytepeek.model.FileNode
import com.personal.bytepeek.model.ScanProgress
import com.personal.bytepeek.scanner.StorageScanner
import com.personal.bytepeek.ui.treemap.TreemapCanvas
import com.personal.bytepeek.ui.treemap.TreemapItem
import com.personal.bytepeek.util.formatBytes
import com.personal.bytepeek.util.formatPercent

private const val VIRTUAL_SYSTEM_PATH = "virtual://system"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesTab(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    rootNode: FileNode?,
    currentPathStack: List<String>,
    isScanning: Boolean,
    scanProgress: ScanProgress,
    onStartScan: () -> Unit,
    onCancelScan: () -> Unit,
    onNavigateToPathIndex: (Int) -> Unit,
    onDrillIntoFolder: (FileNode) -> Unit,
    onDeleteFile: (FileNode) -> Unit
) {
    if (!hasPermission) {
        PermissionRequiredCard(
            title = "All Files Access Required",
            description = "Grant All Files Access so BytePeek can scan internal storage and map every folder by disk usage.",
            buttonLabel = "Grant All Files Access",
            onGrantClick = onRequestPermission
        )
        return
    }

    val context = LocalContext.current
    var selectedFile by remember { mutableStateOf<FileNode?>(null) }
    var selectedSmallGroup by remember { mutableStateOf<TreemapItem.SmallGroup?>(null) }
    var filePendingDelete by remember { mutableStateOf<FileNode?>(null) }

    val deviceTotals = remember(rootNode, isScanning) {
        StorageScanner.getDeviceStorageTotals(context)
    }

    val rawCurrentFolder = remember(rootNode, currentPathStack) {
        if (rootNode == null) return@remember null
        val targetPath = currentPathStack.lastOrNull() ?: rootNode.path
        rootNode.findByPath(targetPath) ?: rootNode
    }

    val isAtRoot = rootNode != null && rawCurrentFolder?.path == rootNode.path

    // At the root level, reconcile scanned files with real OS used space
    val currentFolder = remember(rawCurrentFolder, isAtRoot, deviceTotals) {
        if (rawCurrentFolder == null || !isAtRoot || deviceTotals == null) {
            return@remember rawCurrentFolder
        }
        val (totalBytes, freeBytes) = deviceTotals
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(rawCurrentFolder.size)
        val otherSystemBytes = (usedBytes - rawCurrentFolder.size).coerceAtLeast(0L)

        if (otherSystemBytes <= 0L) {
            rawCurrentFolder
        } else {
            val systemNode = FileNode(
                name = "Apps / System / Protected",
                path = VIRTUAL_SYSTEM_PATH,
                size = otherSystemBytes,
                isDirectory = false
            )
            rawCurrentFolder.copy(
                size = usedBytes,
                children = (rawCurrentFolder.children + systemNode).sortedByDescending { it.size }
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Live scanning banner with cancel control
        if (isScanning) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Scanning ${scanProgress.filesScanned} files · ${formatBytes(scanProgress.totalSizeFound)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = scanProgress.currentFolder.ifEmpty { "Starting storage scan..." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = onCancelScan) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cancel")
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        if (currentFolder == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.SdStorage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (isScanning) "Building storage tree..." else "Ready to scan storage",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (!isScanning) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = onStartScan) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scan Internal Storage")
                        }
                    }
                }
            }
            return
        }

        val sizeLabel = if (isAtRoot && deviceTotals != null) {
            "${formatBytes(currentFolder.size)} / ${formatBytes(deviceTotals.first)}"
        } else {
            formatBytes(currentFolder.size)
        }

        // Scrollable breadcrumb navigation bar
        BreadcrumbBar(
            rootNode = rootNode!!,
            pathStack = currentPathStack,
            sizeLabel = sizeLabel,
            onSelectIndex = onNavigateToPathIndex
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Compact category legend strip
        CategoryLegendBar()

        // Main squarified treemap canvas
        if (currentFolder.children.isEmpty() || currentFolder.size <= 0L) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "This folder is empty.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            TreemapCanvas(
                folder = currentFolder,
                onItemClick = { item ->
                    when (item) {
                        is TreemapItem.Node -> {
                            if (item.fileNode.isDirectory) {
                                onDrillIntoFolder(item.fileNode)
                            } else {
                                selectedFile = item.fileNode
                            }
                        }
                        is TreemapItem.SmallGroup -> {
                            selectedSmallGroup = item
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(4.dp)
            )
        }
    }

    // File details ModalBottomSheet
    selectedFile?.let { file ->
        val isVirtualSystem = file.path == VIRTUAL_SYSTEM_PATH
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedFile = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(file.category.fillColor)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (isVirtualSystem) {
                        "${formatBytes(file.size)} · ${formatPercent(file.size, currentFolder?.size ?: file.size)} of used storage"
                    } else {
                        "${file.category.label} · ${formatBytes(file.size)} · ${
                            formatPercent(file.size, currentFolder?.size ?: file.size)
                        } of folder"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isVirtualSystem) {
                            "Includes installed apps, app data/caches (see the Apps & Cache tab), Android OS partitions, and protected folders (/Android/data & /Android/obb) that Android hides from standard file access."
                        } else {
                            file.path
                        },
                        style = if (isVirtualSystem) {
                            MaterialTheme.typography.bodySmall
                        } else {
                            MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { selectedFile = null },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Close")
                    }
                    if (!isVirtualSystem) {
                        Button(
                            onClick = {
                                filePendingDelete = file
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }

    // Small items list ModalBottomSheet so grouped <1.5% items remain reachable
    selectedSmallGroup?.let { group ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(
            onDismissRequest = { selectedSmallGroup = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Text(
                    text = "Small items (${group.items.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Items under 1.5% of this folder · ${formatBytes(group.size)} total",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(group.items, key = { it.path }) { child ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedSmallGroup = null
                                    if (child.isDirectory) {
                                        onDrillIntoFolder(child)
                                    } else {
                                        selectedFile = child
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (child.isDirectory) {
                                    Icons.Rounded.Folder
                                } else {
                                    Icons.AutoMirrored.Rounded.InsertDriveFile
                                },
                                contentDescription = null,
                                tint = child.category.fillColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = child.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatBytes(child.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // Delete confirmation AlertDialog
    filePendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { filePendingDelete = null },
            title = { Text("Delete file?") },
            text = {
                Text(
                    "Permanently delete \"${target.name}\" (${formatBytes(target.size)})? " +
                        "This action cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFile(target)
                        filePendingDelete = null
                        selectedFile = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { filePendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun BreadcrumbBar(
    rootNode: FileNode,
    pathStack: List<String>,
    sizeLabel: String,
    onSelectIndex: (Int) -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(pathStack.size) {
        if (pathStack.isNotEmpty()) {
            listState.animateScrollToItem(pathStack.lastIndex)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(pathStack) { index, path ->
                val segmentLabel = if (index == 0) {
                    rootNode.name
                } else {
                    path.substringAfterLast('/')
                }
                val isCurrent = index == pathStack.lastIndex

                if (index > 0) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Text(
                    text = segmentLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = !isCurrent) { onSelectIndex(index) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = sizeLabel,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CategoryLegendBar() {
    val categories = remember {
        listOf(
            FileCategory.FOLDERS,
            FileCategory.VIDEO,
            FileCategory.IMAGES,
            FileCategory.AUDIO,
            FileCategory.APKS,
            FileCategory.DOCUMENTS,
            FileCategory.OTHER
        )
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(categories) { category ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(category.fillColor)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PermissionRequiredCard(
    title: String,
    description: String,
    buttonLabel: String,
    onGrantClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))
                FilledTonalButton(
                    onClick = onGrantClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(buttonLabel)
                }
            }
        }
    }
}
