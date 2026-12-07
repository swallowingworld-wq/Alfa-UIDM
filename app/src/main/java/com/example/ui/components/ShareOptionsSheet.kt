package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class ShareTargetPayload(
    val title: String,
    val url: String,
    val subtitle: String? = null,
    val hasLocalFile: Boolean = false,
    val windowsTargetPath: String = "C:\\Downloads\\AlfaUDM"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareOptionsSheet(
    payload: ShareTargetPayload,
    onDismiss: () -> Unit,
    onShareFile: (() -> Unit)? = null,
    onShareUrl: () -> Unit,
    onShareMetadata: (() -> Unit)? = null,
    onCopyUrl: () -> Unit,
    onExportDownloads: (() -> Unit)? = null,
    onOpenExternal: (() -> Unit)? = null,
    onSendToWindowsPc: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Share Options",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = payload.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!payload.subtitle.isNullOrBlank()) {
                Text(
                    text = payload.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            HorizontalDivider()

            if (payload.hasLocalFile && onShareFile != null) {
                ShareOptionRow(
                    icon = Icons.Filled.Share,
                    title = "Share Downloaded File",
                    subtitle = "Send file to WhatsApp, Telegram, Nearby Share, or Drive",
                    testTag = "share_option_file",
                    onClick = {
                        onShareFile()
                        onDismiss()
                    }
                )
            }

            ShareOptionRow(
                icon = Icons.Filled.Link,
                title = "Share Download Link (URL)",
                subtitle = payload.url,
                testTag = "share_option_url",
                onClick = {
                    onShareUrl()
                    onDismiss()
                }
            )

            ShareOptionRow(
                icon = Icons.Filled.ContentCopy,
                title = "Copy Link to Clipboard",
                subtitle = "Copy source URL for browsers or other apps",
                testTag = "share_option_copy",
                onClick = {
                    onCopyUrl()
                    onDismiss()
                }
            )

            if (onShareMetadata != null) {
                ShareOptionRow(
                    icon = Icons.Filled.Description,
                    title = "Share File Info & SHA-256 Details",
                    subtitle = "Send title, size, URL, and verification hash",
                    testTag = "share_option_metadata",
                    onClick = {
                        onShareMetadata()
                        onDismiss()
                    }
                )
            }

            if (payload.hasLocalFile && onExportDownloads != null) {
                ShareOptionRow(
                    icon = Icons.Filled.SaveAlt,
                    title = "Save to Public Device Downloads",
                    subtitle = "Export into Downloads/AlfaUDM via MediaStore",
                    testTag = "share_option_export",
                    onClick = {
                        onExportDownloads()
                        onDismiss()
                    }
                )
            }

            if (payload.hasLocalFile && onOpenExternal != null) {
                ShareOptionRow(
                    icon = Icons.Filled.OpenInNew,
                    title = "Open With External App",
                    subtitle = "Choose another installed player or viewer",
                    testTag = "share_option_external",
                    onClick = {
                        onOpenExternal()
                        onDismiss()
                    }
                )
            }

            ShareOptionRow(
                icon = Icons.Filled.Computer,
                title = "Send Transfer Bundle to Windows PC",
                subtitle = "Target: ${payload.windowsTargetPath}",
                testTag = "share_option_windows_pc",
                onClick = {
                    onSendToWindowsPc()
                    onDismiss()
                }
            )

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ShareOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
