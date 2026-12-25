package com.personal.bytepeek.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.bytepeek.model.AppStorageInfo
import com.personal.bytepeek.util.formatBytes

private val AppSegmentColor = Color(0xFF0E7490)
private val DataSegmentColor = Color(0xFF2563EB)
private val CacheSegmentColor = Color(0xFFD97706)

@Composable
fun AppsTab(
    hasUsagePermission: Boolean,
    onRequestUsagePermission: () -> Unit,
    apps: List<AppStorageInfo>,
    isLoading: Boolean,
    onAppClick: (AppStorageInfo) -> Unit
) {
    if (!hasUsagePermission) {
        PermissionRequiredCard(
            title = "Usage Access Required",
            description = "Grant Usage Access so BytePeek can read each installed app's App Size, User Data, and Cache Size via StorageStatsManager.",
            buttonLabel = "Grant Usage Access",
            onGrantClick = onRequestUsagePermission
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }

    val filteredApps = remember(apps, searchQuery) {
        if (searchQuery.isBlank()) {
            apps
        } else {
            val q = searchQuery.trim()
            apps.filter {
                it.appName.contains(q, ignoreCase = true) ||
                    it.packageName.contains(q, ignoreCase = true)
            }
        }
    }

    val totalAppBytes = remember(apps) { apps.sumOf { it.appBytes } }
    val totalDataBytes = remember(apps) { apps.sumOf { it.userDataBytes } }
    val totalCacheBytes = remember(apps) { apps.sumOf { it.cacheBytes } }
    val maxSingleApp = remember(apps) { apps.firstOrNull()?.totalBytes?.coerceAtLeast(1L) ?: 1L }

    Column(modifier = Modifier.fillMaxSize()) {
        // Summary strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SummaryMetric(label = "Apps", value = formatBytes(totalAppBytes), color = AppSegmentColor)
            SummaryMetric(label = "User Data", value = formatBytes(totalDataBytes), color = DataSegmentColor)
            SummaryMetric(label = "Cache", value = formatBytes(totalCacheBytes), color = CacheSegmentColor)
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Filter ${apps.size} installed apps...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (isLoading && apps.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Reading app storage stats...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    AppStorageRow(
                        app = app,
                        maxReferenceBytes = maxSingleApp,
                        onClick = { onAppClick(app) }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(label: String, value: String, color: Color) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun AppStorageRow(
    app: AppStorageInfo,
    maxReferenceBytes: Long,
    onClick: () -> Unit
) {
    val barFraction = (app.totalBytes.toFloat() / maxReferenceBytes.toFloat()).coerceIn(0.03f, 1f)
    val appWeight = (app.appBytes.toFloat() / app.totalBytes.coerceAtLeast(1L)).coerceAtLeast(0.001f)
    val dataWeight = (app.userDataBytes.toFloat() / app.totalBytes.coerceAtLeast(1L)).coerceAtLeast(0.001f)
    val cacheWeight = (app.cacheBytes.toFloat() / app.totalBytes.coerceAtLeast(1L)).coerceAtLeast(0.001f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = formatBytes(app.totalBytes),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "Open App Info",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Proportional stacked breakdown bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(barFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
            ) {
                Box(
                    modifier = Modifier
                        .weight(appWeight)
                        .fillMaxHeight()
                        .background(AppSegmentColor)
                )
                Box(
                    modifier = Modifier
                        .weight(dataWeight)
                        .fillMaxHeight()
                        .background(DataSegmentColor)
                )
                Box(
                    modifier = Modifier
                        .weight(cacheWeight)
                        .fillMaxHeight()
                        .background(CacheSegmentColor)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "App ${formatBytes(app.appBytes)} · Data ${formatBytes(app.userDataBytes)} · Cache ${formatBytes(app.cacheBytes)}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
