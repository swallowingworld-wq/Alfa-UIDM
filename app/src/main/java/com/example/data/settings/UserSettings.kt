package com.example.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.localization.LocalizationCatalog
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "alfa_udm_settings")

enum class StorageLocationType {
    MOBILE_INTERNAL,
    SD_CARD,
    CUSTOM_FOLDER
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val countryCode: String = "US",
    val languageCode: String = "en",
    val autoDetectLanguage: Boolean = false,
    val forceRtl: Boolean? = null,
    val storageLocationType: StorageLocationType = StorageLocationType.MOBILE_INTERNAL,
    val downloadSubdirectory: String = "AlfaUDM",
    val customDownloadTreeUri: String = "",
    val customDownloadFolderLabel: String = "",
    val windowsPcDisk: String = "C:",
    val windowsPcDownloadFolder: String = "Downloads\\AlfaUDM",
    val defaultVideoQuality: String = "1080p",
    val defaultAudioFormat: String = "M4A",
    val defaultSubtitleLanguage: String = "English",
    val maxSimultaneousDownloads: Int = 3,
    val connectionsPerDownload: Int = 4,
    val bandwidthLimitKbps: Int = 0, // 0 = Unlimited
    val clipboardMonitorEnabled: Boolean = true,
    val browserIntegrationEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val autoCategorizeEnabled: Boolean = true,
    val duplicateDetectionEnabled: Boolean = true,
    val autoRetryEnabled: Boolean = true,
    val httpsOnlyEnabled: Boolean = false,
    val autoUpdatesCheckEnabled: Boolean = true,
    val privacyRedactUrlsInLogs: Boolean = true
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COUNTRY_CODE = stringPreferencesKey("country_code")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val AUTO_DETECT_LANGUAGE = booleanPreferencesKey("auto_detect_language")
        val FORCE_RTL = stringPreferencesKey("force_rtl")
        val STORAGE_LOCATION_TYPE = stringPreferencesKey("storage_location_type")
        val DOWNLOAD_DIR = stringPreferencesKey("download_dir")
        val CUSTOM_TREE_URI = stringPreferencesKey("custom_tree_uri")
        val CUSTOM_FOLDER_LABEL = stringPreferencesKey("custom_folder_label")
        val WINDOWS_PC_DISK = stringPreferencesKey("windows_pc_disk")
        val WINDOWS_PC_FOLDER = stringPreferencesKey("windows_pc_folder")
        val DEFAULT_VIDEO_QUALITY = stringPreferencesKey("default_video_quality")
        val DEFAULT_AUDIO_FORMAT = stringPreferencesKey("default_audio_format")
        val DEFAULT_SUBTITLE_LANG = stringPreferencesKey("default_subtitle_lang")
        val MAX_SIMULTANEOUS = intPreferencesKey("max_simultaneous")
        val CONNECTIONS_PER_DOWNLOAD = intPreferencesKey("connections_per_download")
        val BANDWIDTH_LIMIT_KBPS = intPreferencesKey("bandwidth_limit_kbps")
        val CLIPBOARD_MONITOR = booleanPreferencesKey("clipboard_monitor")
        val BROWSER_INTEGRATION = booleanPreferencesKey("browser_integration")
        val NOTIFICATIONS = booleanPreferencesKey("notifications")
        val AUTO_CATEGORIZE = booleanPreferencesKey("auto_categorize")
        val DUPLICATE_DETECTION = booleanPreferencesKey("duplicate_detection")
        val AUTO_RETRY = booleanPreferencesKey("auto_retry")
        val HTTPS_ONLY = booleanPreferencesKey("https_only")
        val AUTO_UPDATES = booleanPreferencesKey("auto_updates")
        val PRIVACY_REDACT = booleanPreferencesKey("privacy_redact")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val autoLang = prefs[Keys.AUTO_DETECT_LANGUAGE] ?: false
        val savedLang = prefs[Keys.LANGUAGE_CODE] ?: "en"
        val effectiveLang = if (autoLang) LocalizationCatalog.detectSystemLanguageCode() else savedLang
        val forceRtlVal = when (prefs[Keys.FORCE_RTL]) {
            "RTL" -> true
            "LTR" -> false
            else -> null
        }
        UserSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            countryCode = prefs[Keys.COUNTRY_CODE] ?: "US",
            languageCode = effectiveLang,
            autoDetectLanguage = autoLang,
            forceRtl = forceRtlVal,
            storageLocationType = runCatching {
                StorageLocationType.valueOf(
                    prefs[Keys.STORAGE_LOCATION_TYPE] ?: StorageLocationType.MOBILE_INTERNAL.name
                )
            }.getOrDefault(StorageLocationType.MOBILE_INTERNAL),
            downloadSubdirectory = prefs[Keys.DOWNLOAD_DIR] ?: "AlfaUDM",
            customDownloadTreeUri = prefs[Keys.CUSTOM_TREE_URI] ?: "",
            customDownloadFolderLabel = prefs[Keys.CUSTOM_FOLDER_LABEL] ?: "",
            windowsPcDisk = prefs[Keys.WINDOWS_PC_DISK] ?: "C:",
            windowsPcDownloadFolder = prefs[Keys.WINDOWS_PC_FOLDER] ?: "Downloads\\AlfaUDM",
            defaultVideoQuality = prefs[Keys.DEFAULT_VIDEO_QUALITY] ?: "1080p",
            defaultAudioFormat = prefs[Keys.DEFAULT_AUDIO_FORMAT] ?: "M4A",
            defaultSubtitleLanguage = prefs[Keys.DEFAULT_SUBTITLE_LANG] ?: "English",
            maxSimultaneousDownloads = (prefs[Keys.MAX_SIMULTANEOUS] ?: 3).coerceIn(1, 5),
            connectionsPerDownload = (prefs[Keys.CONNECTIONS_PER_DOWNLOAD] ?: 4).coerceIn(1, 16),
            bandwidthLimitKbps = (prefs[Keys.BANDWIDTH_LIMIT_KBPS] ?: 0).coerceAtLeast(0),
            clipboardMonitorEnabled = prefs[Keys.CLIPBOARD_MONITOR] ?: true,
            browserIntegrationEnabled = prefs[Keys.BROWSER_INTEGRATION] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            autoCategorizeEnabled = prefs[Keys.AUTO_CATEGORIZE] ?: true,
            duplicateDetectionEnabled = prefs[Keys.DUPLICATE_DETECTION] ?: true,
            autoRetryEnabled = prefs[Keys.AUTO_RETRY] ?: true,
            httpsOnlyEnabled = prefs[Keys.HTTPS_ONLY] ?: false,
            autoUpdatesCheckEnabled = prefs[Keys.AUTO_UPDATES] ?: true,
            privacyRedactUrlsInLogs = prefs[Keys.PRIVACY_REDACT] ?: true
        )
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateCountry(countryCode: String) {
        context.dataStore.edit { it[Keys.COUNTRY_CODE] = countryCode }
    }

    suspend fun updateLanguage(languageCode: String) {
        context.dataStore.edit {
            it[Keys.LANGUAGE_CODE] = languageCode
            it[Keys.AUTO_DETECT_LANGUAGE] = false
        }
    }

    suspend fun setAutoDetectLanguage(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_DETECT_LANGUAGE] = enabled }
    }

    suspend fun setLayoutDirectionOverride(mode: String) {
        context.dataStore.edit { it[Keys.FORCE_RTL] = mode }
    }

    suspend fun updateStorageLocationType(type: StorageLocationType) {
        context.dataStore.edit { it[Keys.STORAGE_LOCATION_TYPE] = type.name }
    }

    suspend fun updateDownloadDirectory(dir: String) {
        val clean = dir.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").ifEmpty { "AlfaUDM" }
        context.dataStore.edit { it[Keys.DOWNLOAD_DIR] = clean }
    }

    suspend fun updateCustomDownloadFolder(treeUri: String, displayLabel: String) {
        context.dataStore.edit {
            it[Keys.CUSTOM_TREE_URI] = treeUri
            it[Keys.CUSTOM_FOLDER_LABEL] = displayLabel
            it[Keys.STORAGE_LOCATION_TYPE] = StorageLocationType.CUSTOM_FOLDER.name
        }
    }

    suspend fun clearCustomDownloadFolder() {
        context.dataStore.edit {
            it[Keys.CUSTOM_TREE_URI] = ""
            it[Keys.CUSTOM_FOLDER_LABEL] = ""
            it[Keys.STORAGE_LOCATION_TYPE] = StorageLocationType.MOBILE_INTERNAL.name
        }
    }

    suspend fun updateWindowsPcDisk(disk: String) {
        val clean = disk.trim().ifEmpty { "C:" }
        context.dataStore.edit { it[Keys.WINDOWS_PC_DISK] = clean }
    }

    suspend fun updateWindowsPcDownloadFolder(folder: String) {
        val clean = folder.trim().trimStart('\\', '/').ifEmpty { "Downloads\\AlfaUDM" }
        context.dataStore.edit { it[Keys.WINDOWS_PC_FOLDER] = clean }
    }

    suspend fun updateDefaultVideoQuality(quality: String) {
        context.dataStore.edit { it[Keys.DEFAULT_VIDEO_QUALITY] = quality }
    }

    suspend fun updateDefaultAudioFormat(format: String) {
        context.dataStore.edit { it[Keys.DEFAULT_AUDIO_FORMAT] = format }
    }

    suspend fun updateDefaultSubtitleLanguage(lang: String) {
        context.dataStore.edit { it[Keys.DEFAULT_SUBTITLE_LANG] = lang }
    }

    suspend fun updateMaxSimultaneous(count: Int) {
        context.dataStore.edit { it[Keys.MAX_SIMULTANEOUS] = count.coerceIn(1, 5) }
    }

    suspend fun updateConnectionsPerDownload(count: Int) {
        context.dataStore.edit { it[Keys.CONNECTIONS_PER_DOWNLOAD] = count.coerceIn(1, 16) }
    }

    suspend fun updateBandwidthLimitKbps(kbps: Int) {
        context.dataStore.edit { it[Keys.BANDWIDTH_LIMIT_KBPS] = kbps.coerceAtLeast(0) }
    }

    suspend fun setClipboardMonitor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CLIPBOARD_MONITOR] = enabled }
    }

    suspend fun setBrowserIntegration(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BROWSER_INTEGRATION] = enabled }
    }

    suspend fun setNotifications(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setAutoCategorize(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CATEGORIZE] = enabled }
    }

    suspend fun setDuplicateDetection(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DUPLICATE_DETECTION] = enabled }
    }

    suspend fun setAutoRetry(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_RETRY] = enabled }
    }

    suspend fun setHttpsOnly(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HTTPS_ONLY] = enabled }
    }

    suspend fun setAutoUpdates(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_UPDATES] = enabled }
    }

    suspend fun setPrivacyRedact(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PRIVACY_REDACT] = enabled }
    }
}
