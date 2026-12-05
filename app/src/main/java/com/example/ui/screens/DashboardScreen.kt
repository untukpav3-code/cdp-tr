package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.WebsiteCategory
import com.example.data.preferences.MonitoringMode
import com.example.service.QLinkAccessibilityService
import com.example.service.traffic.QLinkVpnService
import com.example.ui.components.AddLinkDialog
import com.example.ui.components.ExportFormat
import com.example.ui.components.ExportReportDialog
import com.example.ui.components.LinkCard
import com.example.ui.components.MonitoringModeDialog
import com.example.ui.components.StatCard
import com.example.ui.viewmodel.DashboardViewModel
import com.example.util.Formatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToDetail: (url: String) -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onExportReport: (format: ExportFormat) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val filteredLinks by viewModel.filteredLinks.collectAsStateWithLifecycle()
    val globalStats by viewModel.globalStats.collectAsStateWithLifecycle()
    val allVisits by viewModel.rawVisits.collectAsStateWithLifecycle()
    val monitoringMode by viewModel.monitoringMode.collectAsStateWithLifecycle()
    val selectedPackages by viewModel.selectedPackages.collectAsStateWithLifecycle()

    val isVpnRunning by QLinkVpnService.isVpnRunning.collectAsStateWithLifecycle()

    var showAddDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showModeDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    var isAccessibilityEnabled by remember { mutableStateOf(false) }

    // Launcher for standard Android VpnService permission dialog
    val vpnPrepareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            QLinkVpnService.startService(context)
            scope.launch {
                snackbarHostState.showSnackbar("Traffic Watcher (Network Packet Inspector) Aktif!")
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Izin koneksi VPN diperlukan untuk memantau paket jaringan.")
            }
        }
    }

    LaunchedEffect(Unit) {
        isAccessibilityEnabled = QLinkAccessibilityService.isAccessibilityEnabled(context)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.NetworkCheck,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "qlinkwatcher",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Network Traffic & Stream Watcher",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showModeDialog = true },
                        modifier = Modifier.testTag("nav_mode_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Pilih Mode Pemantauan (Semua Aplikasi / Fokus)",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = onNavigateToAnalytics,
                        modifier = Modifier.testTag("nav_analytics_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = "Statistik & Pola",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    IconButton(
                        onClick = { showExportDialog = true },
                        modifier = Modifier.testTag("nav_export_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FileDownload,
                            contentDescription = "Ekspor CSV/PDF",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (allVisits.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearConfirmDialog = true },
                            modifier = Modifier.testTag("clear_all_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "Bersihkan Riwayat",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_link")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Catat Tautan Baru"
                )
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Network Traffic Watcher Switcher Banner
            item {
                TrafficWatcherCard(
                    isVpnRunning = isVpnRunning,
                    monitoringMode = monitoringMode,
                    selectedAppsCount = selectedPackages.size,
                    onToggle = { enable ->
                        if (enable) {
                            val prepareIntent = VpnService.prepare(context)
                            if (prepareIntent != null) {
                                vpnPrepareLauncher.launch(prepareIntent)
                            } else {
                                QLinkVpnService.startService(context)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Traffic Watcher (Network Packet Inspector) Aktif!")
                                }
                            }
                        } else {
                            QLinkVpnService.stopService(context)
                            scope.launch {
                                snackbarHostState.showSnackbar("Traffic Watcher dinonaktifkan.")
                            }
                        }
                    },
                    onChangeMode = { showModeDialog = true }
                )
            }

            // Stats Summary Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatCard(
                            title = "Koneksi / Host",
                            value = "${globalStats.totalLinksTracked}",
                            subtitle = "Tujuan trafik terpantau",
                            icon = Icons.Default.Link,
                            iconTint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                            testTag = "stat_unique_links"
                        )
                        StatCard(
                            title = "Total Sesi Trafik",
                            value = "${globalStats.totalVisitsCount}x",
                            subtitle = "${globalStats.todayVisitsCount}x hari ini",
                            icon = Icons.Default.History,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                            testTag = "stat_total_visits"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatCard(
                            title = "Total Waktu",
                            value = Formatters.formatDuration(globalStats.totalDurationSeconds),
                            subtitle = "${Formatters.formatDuration(globalStats.todayDurationSeconds)} hari ini",
                            icon = Icons.Default.Timer,
                            iconTint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f),
                            testTag = "stat_total_duration"
                        )
                        StatCard(
                            title = "Konsumsi Data",
                            value = Formatters.formatBytes(globalStats.totalDataBytes),
                            subtitle = "${Formatters.formatBytes(globalStats.todayDataBytes)} hari ini",
                            icon = Icons.Default.DataUsage,
                            iconTint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                            testTag = "stat_total_data"
                        )
                    }
                }
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.updateSearchQuery(it) },
                    placeholder = { Text("Cari domain, host, stream, atau aplikasi...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Reset pencarian"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_links_input")
                )
            }

            // Category Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { viewModel.selectCategory(null) },
                        label = { Text("Semua") },
                        modifier = Modifier.testTag("chip_category_all")
                    )

                    WebsiteCategory.entries.forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category.displayName,
                            onClick = {
                                if (selectedCategory == category.displayName) {
                                    viewModel.selectCategory(null)
                                } else {
                                    viewModel.selectCategory(category.displayName)
                                }
                            },
                            label = { Text(category.displayName) },
                            modifier = Modifier.testTag("chip_category_${category.name.lowercase()}")
                        )
                    }
                }
            }

            // Section Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Trafik & Stream Terpantau (${filteredLinks.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = "Ketuk untuk melihat riwayat lengkap",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Links List or Empty State
            if (filteredLinks.isEmpty()) {
                item {
                    EmptyLinksCard(
                        searchQuery = searchQuery,
                        isVpnRunning = isVpnRunning,
                        onStartVpn = {
                            val prepareIntent = VpnService.prepare(context)
                            if (prepareIntent != null) {
                                vpnPrepareLauncher.launch(prepareIntent)
                            } else {
                                QLinkVpnService.startService(context)
                            }
                        },
                        onAddManual = { showAddDialog = true }
                    )
                }
            } else {
                items(
                    items = filteredLinks,
                    key = { it.url }
                ) { summary ->
                    LinkCard(
                        summary = summary,
                        onClick = { onNavigateToDetail(summary.url) }
                    )
                }
            }
        }
    }

    // Monitoring Mode Selection Dialog
    if (showModeDialog) {
        MonitoringModeDialog(
            currentMode = monitoringMode,
            selectedPackages = selectedPackages,
            onDismiss = { showModeDialog = false },
            onSave = { newMode, newPackages ->
                viewModel.setMonitoringMode(newMode)
                viewModel.setSelectedPackages(newPackages)
                showModeDialog = false

                // If VPN is currently running, restart service so new per-app filters take effect
                if (isVpnRunning) {
                    QLinkVpnService.stopService(context)
                    QLinkVpnService.startService(context)
                }

                scope.launch {
                    val modeMsg = if (newMode == MonitoringMode.ALL_APPS) {
                        "Mode: Sistem Penuh (Semua Aplikasi dipantau)"
                    } else {
                        "Mode: Fokus (${newPackages.size} aplikasi terpilih)"
                    }
                    snackbarHostState.showSnackbar(modeMsg)
                }
            }
        )
    }

    // Add Link Dialog
    if (showAddDialog) {
        AddLinkDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { url, duration, bytes, title ->
                viewModel.logCustomLink(
                    url = url,
                    durationSeconds = duration,
                    dataBytes = bytes,
                    title = title
                )
                showAddDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar("Tautan berhasil dicatat secara lokal!")
                }
            }
        )
    }

    // Export Dialog
    if (showExportDialog) {
        ExportReportDialog(
            totalVisitsCount = allVisits.size,
            totalLinksCount = filteredLinks.size,
            onDismiss = { showExportDialog = false },
            onExport = { format ->
                showExportDialog = false
                onExportReport(format)
            }
        )
    }

    // Clear All Confirmation Dialog
    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("Hapus Seluruh Riwayat?") },
            text = { Text("Semua log koneksi jaringan dan stream yang tersimpan lokal akan dihapus permanen.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllHistory()
                        showClearConfirmDialog = false
                        scope.launch {
                            snackbarHostState.showSnackbar("Seluruh riwayat trafik telah dibersihkan.")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Hapus Semua")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun TrafficWatcherCard(
    isVpnRunning: Boolean,
    monitoringMode: MonitoringMode,
    selectedAppsCount: Int,
    onToggle: (Boolean) -> Unit,
    onChangeMode: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("service_status_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isVpnRunning) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (isVpnRunning) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isVpnRunning) Icons.Default.NetworkCheck else Icons.Default.Security,
                        contentDescription = null,
                        tint = if (isVpnRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isVpnRunning) "Network Traffic Watcher Aktif" else "Traffic Watcher Nonaktif",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isVpnRunning) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isVpnRunning) {
                            "Memantau paket keluar/masuk (DNS & TLS SNI) dari Facebook, Instagram, YouTube, dll."
                        } else {
                            "Nyalakan saklar untuk memantau paket data & stream secara langsung di level jaringan."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Switch(
                    checked = isVpnRunning,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.testTag("vpn_toggle_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mode Selector Pill inside status card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                    .clickable(onClick = onChangeMode)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (monitoringMode == MonitoringMode.ALL_APPS) Icons.Default.AllInclusive else Icons.Default.CenterFocusStrong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (monitoringMode == MonitoringMode.ALL_APPS) {
                                "Target: Semua Aplikasi (Sistem)"
                            } else {
                                "Target: Fokus ($selectedAppsCount aplikasi terpilih)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = "Ubah Target >",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLinksCard(
    searchQuery: String,
    isVpnRunning: Boolean,
    onStartVpn: () -> Unit,
    onAddManual: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("empty_links_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.NetworkCheck,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = if (searchQuery.isNotBlank()) "Tidak ada koneksi yang cocok" else "Belum Ada Trafik Terpantau",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (searchQuery.isNotBlank()) {
                    "Coba kata kunci lain atau bersihkan filter."
                } else if (!isVpnRunning) {
                    "Aktifkan tombol 'Network Traffic Watcher' di atas, lalu buka Facebook, YouTube, atau Instagram. Seluruh paket dan server media stream yang dihubungi akan tercatat secara real-time."
                } else {
                    "Traffic Watcher sedang aktif mendengarkan di background. Buka aplikasi lain (misal Facebook atau YouTube) dan lakukan scrolling/menonton untuk melihat lalu lintas yang tertangkap."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isVpnRunning) {
                    Button(
                        onClick = onStartVpn,
                        modifier = Modifier.testTag("empty_start_traffic_btn")
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Mulai Pantau Trafik")
                    }
                }

                Button(
                    onClick = onAddManual,
                    colors = ButtonDefaults.outlinedButtonColors(),
                    modifier = Modifier.testTag("empty_add_manual_btn")
                ) {
                    Text("Catat Manual")
                }
            }
        }
    }
}
