package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.settings.StorageLocationType
import com.example.data.settings.UserSettings
import com.example.download.FileCategorizer
import com.example.localization.LocalizationCatalog
import com.example.media.StorageVolumeInfo
import com.example.ui.theme.ThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    storageVolumes: StorageVolumeInfo,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetCountry: (String) -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetAutoDetectLanguage: (Boolean) -> Unit,
    onSetLayoutDirection: (String) -> Unit,
    onSetStorageLocationType: (StorageLocationType) -> Unit,
    onPickCustomFolder: (Uri) -> Unit,
    onResetCustomFolder: () -> Unit,
    onClearAppCache: () -> Unit,
    onRefreshStorage: () -> Unit,
    onSetDownloadDir: (String) -> Unit,
    onSetWindowsPcDisk: (String) -> Unit,
    onSetWindowsPcDownloadFolder: (String) -> Unit,
    onExportWindowsPcProfile: () -> Unit,
    onSetDefaultVideoQuality: (String) -> Unit,
    onSetDefaultAudioFormat: (String) -> Unit,
    onSetDefaultSubtitleLang: (String) -> Unit,
    onSetMaxSimultaneous: (Int) -> Unit,
    onSetConnectionsPerDownload: (Int) -> Unit,
    onSetBandwidthLimitKbps: (Int) -> Unit,
    onSetClipboardMonitor: (Boolean) -> Unit,
    onSetBrowserIntegration: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetAutoCategorize: (Boolean) -> Unit,
    onSetDuplicateDetection: (Boolean) -> Unit,
    onSetAutoRetry: (Boolean) -> Unit,
    onSetHttpsOnly: (Boolean) -> Unit,
    onSetAutoUpdates: (Boolean) -> Unit,
    onSetPrivacyRedact: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var dirInput by remember(settings.downloadSubdirectory) { mutableStateOf(settings.downloadSubdirectory) }
    val directionMode = when (settings.forceRtl) {
        true -> "RTL"
        false -> "LTR"
        null -> "AUTO"
    }

    var showDownloadFolderFurtherDialog by remember { mutableStateOf(false) }
    var showStorageFurtherDialog by remember { mutableStateOf(false) }
    var showPcDiskDialog by remember { mutableStateOf(false) }
    var showPcFolderDialog by remember { mutableStateOf(false) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            uri?.let(onPickCustomFolder)
        }
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Appearance
        item {
            SettingsCard("Appearance & Theme") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Storage & Download Folder (Mobile Storage & SD Card + Further Options)
        item {
            SettingsCard("Storage & Download Location (Mobile & SD Card)") {
                Text(
                    "Choose whether Alfa UDM saves files to Mobile Internal Storage, SD Card, or a custom system folder.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Mobile Storage vs SD Card cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StorageOptionTile(
                        title = "Mobile Storage",
                        subtitle = "${FileCategorizer.formatBytes(storageVolumes.mobileFreeBytes)} free / ${
                            FileCategorizer.formatBytes(storageVolumes.mobileTotalBytes)
                        }",
                        icon = Icons.Filled.PhoneAndroid,
                        selected = settings.storageLocationType == StorageLocationType.MOBILE_INTERNAL,
                        onClick = { onSetStorageLocationType(StorageLocationType.MOBILE_INTERNAL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("storage_mobile_button")
                    )

                    StorageOptionTile(
                        title = "SD Card",
                        subtitle = if (storageVolumes.sdCardAvailable) {
                            "${FileCategorizer.formatBytes(storageVolumes.sdCardFreeBytes)} free / ${
                                FileCategorizer.formatBytes(storageVolumes.sdCardTotalBytes)
                            }"
                        } else {
                            "Not mounted / Pick folder"
                        },
                        icon = Icons.Filled.SdStorage,
                        selected = settings.storageLocationType == StorageLocationType.SD_CARD,
                        onClick = {
                            if (storageVolumes.sdCardAvailable) {
                                onSetStorageLocationType(StorageLocationType.SD_CARD)
                            } else {
                                folderPickerLauncher.launch(null)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("storage_sdcard_button")
                    )
                }

                // Active Path Summary
                val activePathSummary = when (settings.storageLocationType) {
                    StorageLocationType.CUSTOM_FOLDER -> "Custom Folder: ${settings.customDownloadFolderLabel.ifBlank { settings.customDownloadTreeUri }}"
                    StorageLocationType.SD_CARD -> "SD Card: ${storageVolumes.sdCardPath ?: "Removable Volume"}/${settings.downloadSubdirectory}"
                    StorageLocationType.MOBILE_INTERNAL -> "Mobile Internal: .../Downloads/${settings.downloadSubdirectory}"
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = activePathSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Download Folder Change + Further Options
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { folderPickerLauncher.launch(null) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("change_download_folder_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Change Folder")
                    }
                    FilledTonalButton(
                        onClick = { showDownloadFolderFurtherDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("download_folder_further_button")
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Folder Options")
                    }
                }

                // Storage Further Button
                OutlinedButton(
                    onClick = {
                        onRefreshStorage()
                        showStorageFurtherDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("storage_further_button")
                ) {
                    Icon(Icons.Filled.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Storage Options & Volume Inspector")
                }
            }
        }

        // Windows PC Disk & Download Folder Configuration
        item {
            SettingsCard("Windows PC Storage & Disk Profile") {
                Text(
                    "Configure target Drive/Disk and Download Folder for Windows 10/11 companion sync & transfer bundles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "PC Target Disk: ${settings.windowsPcDisk}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "PC Full Path: ${settings.windowsPcDisk.trimEnd('\\', '/')}\\${settings.windowsPcDownloadFolder}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showPcDiskDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("windows_pc_disk_change_button")
                    ) {
                        Icon(Icons.Filled.Computer, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Change PC Disk")
                    }
                    FilledTonalButton(
                        onClick = { showPcFolderDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("windows_pc_folder_change_button")
                    ) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("PC Folder")
                    }
                }

                OutlinedButton(
                    onClick = onExportWindowsPcProfile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_windows_pc_profile_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Export & Share Windows PC Config (.json)")
                }
            }
        }

        // Worldwide Localization & RTL/LTR
        item {
            SettingsCard("Localization, Country & Direction") {
                SettingSwitchRow(
                    title = "Automatic Language Detection",
                    subtitle = "Match Android system locale automatically",
                    checked = settings.autoDetectLanguage,
                    onCheckedChange = onSetAutoDetectLanguage
                )
                Text("Layout Direction (RTL / LTR)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("AUTO" to "Auto", "LTR" to "LTR", "RTL" to "RTL").forEach { (key, label) ->
                        FilterChip(
                            selected = directionMode == key,
                            onClick = { onSetLayoutDirection(key) },
                            label = { Text(label) }
                        )
                    }
                }
                Text("Language (${LocalizationCatalog.supportedLanguages.size} supported)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LocalizationCatalog.supportedLanguages.forEach { lang ->
                        FilterChip(
                            selected = settings.languageCode == lang.code,
                            onClick = { onSetLanguage(lang.code) },
                            label = { Text("${lang.englishName} (${lang.nativeName})") }
                        )
                    }
                }
                Text("Country / Region", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LocalizationCatalog.supportedCountries.forEach { country ->
                        FilterChip(
                            selected = settings.countryCode == country.code,
                            onClick = { onSetCountry(country.code) },
                            label = { Text("${country.code} • ${country.name}") }
                        )
                    }
                }
            }
        }

        // Download Engine & Connection Optimization
        item {
            SettingsCard("Download Engine & Bandwidth") {
                Text("Simultaneous Downloads: ${settings.maxSimultaneousDownloads}", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.maxSimultaneousDownloads.toFloat(),
                    onValueChange = { onSetMaxSimultaneous(it.toInt().coerceIn(1, 5)) },
                    valueRange = 1f..5f,
                    steps = 3
                )
                Text("Connections per Download: ${settings.connectionsPerDownload}x", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.connectionsPerDownload.toFloat(),
                    onValueChange = { onSetConnectionsPerDownload(it.toInt().coerceIn(1, 16)) },
                    valueRange = 1f..16f,
                    steps = 14
                )
                Text("Bandwidth Speed Limit", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        0 to "Unlimited",
                        256 to "256 KB/s",
                        512 to "512 KB/s",
                        1024 to "1 MB/s",
                        2048 to "2 MB/s",
                        5120 to "5 MB/s",
                        10240 to "10 MB/s"
                    ).forEach { (kbps, label) ->
                        FilterChip(
                            selected = settings.bandwidthLimitKbps == kbps,
                            onClick = { onSetBandwidthLimitKbps(kbps) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // Media Defaults
        item {
            SettingsCard("Default Video, Audio & Subtitle Preferences") {
                Text("Default Video Quality", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("4320p", "2160p", "1440p", "1080p", "720p", "480p", "360p").forEach { q ->
                        FilterChip(
                            selected = settings.defaultVideoQuality == q,
                            onClick = { onSetDefaultVideoQuality(q) },
                            label = { Text(q) }
                        )
                    }
                }
                Text("Default Audio Format", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("M4A", "MP3", "AAC", "FLAC", "OPUS", "OGG", "WAV", "WMA", "AIFF").forEach { fmt ->
                        FilterChip(
                            selected = settings.defaultAudioFormat == fmt,
                            onClick = { onSetDefaultAudioFormat(fmt) },
                            label = { Text(fmt) }
                        )
                    }
                }
                Text("Default Subtitle Language", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("English", "Urdu", "Arabic", "Hindi", "Spanish", "French", "Chinese", "Japanese").forEach { lang ->
                        FilterChip(
                            selected = settings.defaultSubtitleLanguage == lang,
                            onClick = { onSetDefaultSubtitleLang(lang) },
                            label = { Text(lang) }
                        )
                    }
                }
            }
        }

        // Automation, Browser & Security
        item {
            SettingsCard("Automation, Integration & Security") {
                SettingSwitchRow(
                    title = "Clipboard Link Monitoring",
                    subtitle = "Detect copied HTTP/HTTPS URLs on foreground resume",
                    checked = settings.clipboardMonitorEnabled,
                    onCheckedChange = onSetClipboardMonitor
                )
                SettingSwitchRow(
                    title = "Browser Share Integration",
                    subtitle = "Accept links shared from Chrome, Firefox, and Edge",
                    checked = settings.browserIntegrationEnabled,
                    onCheckedChange = onSetBrowserIntegration
                )
                SettingSwitchRow(
                    title = "Download Notifications",
                    subtitle = "Display foreground transfer progress notification",
                    checked = settings.notificationsEnabled,
                    onCheckedChange = onSetNotifications
                )
                SettingSwitchRow(
                    title = "Automatic File Categorization",
                    subtitle = "Sort into Video, Audio, Documents, Archives, Other",
                    checked = settings.autoCategorizeEnabled,
                    onCheckedChange = onSetAutoCategorize
                )
                SettingSwitchRow(
                    title = "Duplicate File Detection",
                    subtitle = "Warn before re-queueing an existing URL",
                    checked = settings.duplicateDetectionEnabled,
                    onCheckedChange = onSetDuplicateDetection
                )
                SettingSwitchRow(
                    title = "Automatic Retries",
                    subtitle = "Retry transient connection drops up to 3 times",
                    checked = settings.autoRetryEnabled,
                    onCheckedChange = onSetAutoRetry
                )
                SettingSwitchRow(
                    title = "HTTPS-Only Security Mode",
                    subtitle = "Block unencrypted HTTP downloads",
                    checked = settings.httpsOnlyEnabled,
                    onCheckedChange = onSetHttpsOnly
                )
                SettingSwitchRow(
                    title = "Automatic Updates Check",
                    subtitle = "Check release manifest channel on startup",
                    checked = settings.autoUpdatesCheckEnabled,
                    onCheckedChange = onSetAutoUpdates
                )
                SettingSwitchRow(
                    title = "Privacy: Redact URLs in Diagnostics",
                    subtitle = "Strip query parameters from internal diagnostic logs",
                    checked = settings.privacyRedactUrlsInLogs,
                    onCheckedChange = onSetPrivacyRedact
                )
            }
        }
    }

    // Dialog 1: Download Folder Further Options
    if (showDownloadFolderFurtherDialog) {
        AlertDialog(
            onDismissRequest = { showDownloadFolderFurtherDialog = false },
            title = { Text("Download Folder Further Options") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = dirInput,
                        onValueChange = {
                            dirInput = it
                            onSetDownloadDir(it)
                        },
                        label = { Text("Subfolder Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("AlfaUDM", "Downloads_Pro", "MediaHub", "WorkFiles").forEach { preset ->
                            FilterChip(
                                selected = dirInput == preset,
                                onClick = {
                                    dirInput = preset
                                    onSetDownloadDir(preset)
                                },
                                label = { Text(preset) }
                            )
                        }
                    }
                    SettingSwitchRow(
                        title = "Auto-Create Category Subfolders",
                        subtitle = "Video, Audio, Documents, Archives, Other",
                        checked = settings.autoCategorizeEnabled,
                        onCheckedChange = onSetAutoCategorize
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                showDownloadFolderFurtherDialog = false
                                folderPickerLauncher.launch(null)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("System Picker")
                        }
                        OutlinedButton(
                            onClick = {
                                onResetCustomFolder()
                                dirInput = "AlfaUDM"
                                onSetDownloadDir("AlfaUDM")
                                showDownloadFolderFurtherDialog = false
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDownloadFolderFurtherDialog = false }) { Text("Done") }
            }
        )
    }

    // Dialog 2: Storage Further Options & Volume Inspector
    if (showStorageFurtherDialog) {
        AlertDialog(
            onDismissRequest = { showStorageFurtherDialog = false },
            title = { Text("Storage Options (Mobile & SD Card)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Mobile Internal Storage",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "Free: ${FileCategorizer.formatBytes(storageVolumes.mobileFreeBytes)} / Total: ${FileCategorizer.formatBytes(storageVolumes.mobileTotalBytes)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider()
                    Text(
                        "SD Card / External Storage",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        if (storageVolumes.sdCardAvailable) {
                            "Mounted — Free: ${FileCategorizer.formatBytes(storageVolumes.sdCardFreeBytes)} / Total: ${FileCategorizer.formatBytes(storageVolumes.sdCardTotalBytes)}"
                        } else {
                            "No removable SD Card mounted in slot. You can still select an external folder via System Folder Picker."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider()
                    Text(
                        "Temporary Cache: ${FileCategorizer.formatBytes(storageVolumes.appCacheBytes)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onClearAppCache,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear Cache")
                        }
                        Button(
                            onClick = {
                                showStorageFurtherDialog = false
                                folderPickerLauncher.launch(null)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Pick SD / Folder")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStorageFurtherDialog = false }) { Text("Close") }
            }
        )
    }

    // Dialog 3: Windows PC Disk Change + Further Options
    if (showPcDiskDialog) {
        var customDisk by remember(settings.windowsPcDisk) { mutableStateOf(settings.windowsPcDisk) }
        AlertDialog(
            onDismissRequest = { showPcDiskDialog = false },
            title = { Text("Change Windows PC Disk / Drive") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Select a local Windows drive letter or enter a custom drive / network UNC path:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("C:", "D:", "E:", "F:", "G:", "H:", "\\\\NAS\\Media").forEach { drive ->
                            FilterChip(
                                selected = customDisk.equals(drive, ignoreCase = true),
                                onClick = { customDisk = drive },
                                label = { Text(drive) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customDisk,
                        onValueChange = { customDisk = it },
                        label = { Text("Drive or Network Share (e.g. D: or \\\\PC\\Share)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetWindowsPcDisk(customDisk)
                    showPcDiskDialog = false
                }) {
                    Text("Apply Disk")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPcDiskDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Dialog 4: Windows PC Download Folder Change + Further Options
    if (showPcFolderDialog) {
        var customPcFolder by remember(settings.windowsPcDownloadFolder) {
            mutableStateOf(settings.windowsPcDownloadFolder)
        }
        AlertDialog(
            onDismissRequest = { showPcFolderDialog = false },
            title = { Text("Change Windows PC Download Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Choose a preset or enter a custom Windows folder inside ${settings.windowsPcDisk}:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "Downloads\\AlfaUDM",
                            "Users\\Public\\Downloads\\AlfaUDM",
                            "Videos\\AlfaUDM",
                            "Music\\AlfaUDM",
                            "AlfaUDM_Archive"
                        ).forEach { folder ->
                            FilterChip(
                                selected = customPcFolder == folder,
                                onClick = { customPcFolder = folder },
                                label = { Text(folder) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customPcFolder,
                        onValueChange = { customPcFolder = it },
                        label = { Text("Windows Subfolder Path") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Preview: ${settings.windowsPcDisk.trimEnd('\\', '/')}\\${customPcFolder.trimStart('\\', '/')}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetWindowsPcDownloadFolder(customPcFolder)
                    showPcFolderDialog = false
                }) {
                    Text("Save Folder")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPcFolderDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StorageOptionTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
