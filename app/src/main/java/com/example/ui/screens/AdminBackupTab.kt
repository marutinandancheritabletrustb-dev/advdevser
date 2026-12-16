package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.BackupEngine
import com.example.core.LocalBackupFileInfo
import com.example.core.ProDocumentPrintEngine
import com.example.core.SecurityEngine
import com.example.data.BackupFrequency
import com.example.data.BackupScheduleConfig
import com.example.data.BackupSnapshotRecord
import com.example.data.BackupTableOption
import com.example.data.BackupType
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun fmtBackupMillis(ms: Long?): String {
    if (ms == null || ms <= 0L) return "Not Scheduled"
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(ms))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminBackupTab(
    scheduleConfig: BackupScheduleConfig,
    snapshots: List<BackupSnapshotRecord>,
    isBusy: Boolean,
    lastExportPayloadJson: String?,
    onCreateBackup: (
        selectedTables: Set<BackupTableOption>,
        label: String,
        backupType: BackupType,
        saveLocalCopy: Boolean,
        passphrase: String?,
        retentionCount: Int,
        onReadyForExport: ((String, String) -> Unit)?
    ) -> Unit,
    onSaveSchedule: (BackupScheduleConfig) -> Unit,
    onVerifySnapshot: (BackupSnapshotRecord, String?, String?) -> Unit,
    onRestoreBackupJson: (String, String?, Set<BackupTableOption>, String?) -> Unit,
    onDeleteSnapshot: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors

    // Local rolling files refresh key
    var localRefreshKey by remember { mutableIntStateOf(0) }
    val localFiles: List<LocalBackupFileInfo> = remember(localRefreshKey, snapshots.size, isBusy) {
        BackupEngine.listLocalBackupFiles(context)
    }

    // Manual backup state
    var customLabel by remember { mutableStateOf("") }
    var encryptionPassphrase by remember { mutableStateOf("") }
    var selectedBackupTables by remember { mutableStateOf(BackupTableOption.defaultSelection) }
    var showTableSelector by remember { mutableStateOf(false) }

    // Schedule editor state synced from Firestore
    var schedEnabled by remember(scheduleConfig.enabled) { mutableStateOf(scheduleConfig.enabled) }
    var schedFrequency by remember(scheduleConfig.frequency) {
        mutableStateOf(BackupFrequency.fromWire(scheduleConfig.frequency))
    }
    var schedHour24 by remember(scheduleConfig.scheduledHour24) {
        mutableIntStateOf(scheduleConfig.scheduledHour24.toInt())
    }
    var schedRetention by remember(scheduleConfig.retentionCount) {
        mutableIntStateOf(scheduleConfig.retentionCount.toInt().coerceIn(1, 30))
    }
    var autoBeforeReset by remember(scheduleConfig.autoBackupBeforeReset) {
        mutableStateOf(scheduleConfig.autoBackupBeforeReset)
    }
    var autoSaveLocal by remember(scheduleConfig.autoSaveLocalCopy) {
        mutableStateOf(scheduleConfig.autoSaveLocalCopy)
    }

    // Pending SAF Export buffer
    var pendingExportJson by remember { mutableStateOf<String?>(null) }

    // Restore dialog state
    var restoreSourceLabel by remember { mutableStateOf<String?>(null) }
    var restoreSourceJson by remember { mutableStateOf<String?>(null) }
    var restoreSnapshotId by remember { mutableStateOf<String?>(null) }
    var restoreEncrypted by remember { mutableStateOf(false) }

    // Delete confirm state
    var deleteConfirmSnapshot by remember { mutableStateOf<BackupSnapshotRecord?>(null) }

    // Zero-Permission SAF Export Launcher
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val payload = pendingExportJson ?: lastExportPayloadJson
        if (uri != null && !payload.isNullOrBlank()) {
            val res = BackupEngine.writeBackupToUri(context, uri, payload)
            if (res.isSuccess) {
                onShowMessage("Backup archive exported safely (${BackupEngine.formatByteSize(payload.toByteArray().size.toLong())}).")
            } else {
                onShowMessage(res.exceptionOrNull()?.localizedMessage ?: "Export failed.")
            }
        }
        pendingExportJson = null
    }

    // Zero-Permission SAF Import Launcher
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val readRes = BackupEngine.readBackupFromUri(context, uri)
            readRes.onSuccess { text ->
                val isEnc = text.contains("\"AES256_GCM_V1\"")
                restoreSourceLabel = "Imported File (${BackupEngine.formatByteSize(text.toByteArray().size.toLong())})"
                restoreSourceJson = text
                restoreSnapshotId = null
                restoreEncrypted = isEnc
            }.onFailure { err ->
                onShowMessage(err.localizedMessage ?: "Failed to read selected backup file.")
            }
        }
    }

    val isDueNow = remember(scheduleConfig) { BackupEngine.isScheduleDue(scheduleConfig) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth)
                .padding(horizontal = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            contentPadding = PaddingValues(top = AppSpacing.sm, bottom = AppSpacing.xl)
        ) {
            // 1. Sovereign Navy Enterprise Backup Vault Hero Card
            item {
                PremiumHeroCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(26.dp))
                                Column {
                                    Text(
                                        text = "Enterprise Backup & Recovery Vault",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = semantic.onHero
                                    )
                                    Text(
                                        text = "Manual • Daily / Scheduled • AES-256-GCM • SHA-256 Verified",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.goldBright
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            PremiumStatusPill(
                                label = if (scheduleConfig.enabled) "AUTO ON" else "MANUAL",
                                foreground = Color.White,
                                background = if (scheduleConfig.enabled) semantic.escrow else semantic.warning
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BackupKpiChip(
                                title = "Cloud Snapshots",
                                value = "${snapshots.size}",
                                modifier = Modifier.weight(1f)
                            )
                            BackupKpiChip(
                                title = "Local Vault",
                                value = "${localFiles.size}",
                                modifier = Modifier.weight(1f)
                            )
                            BackupKpiChip(
                                title = "Retention",
                                value = "Keep ${scheduleConfig.retentionCount}",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(
                            shape = AppDesignTokens.InputShape,
                            color = semantic.onHero.copy(alpha = 0.08f)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Last Backup: ${fmtBackupMillis(scheduleConfig.lastRunAt?.toDate()?.time)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHero
                                )
                                Text(
                                    text = "Next Scheduled (${BackupFrequency.fromWire(scheduleConfig.frequency).label}): ${fmtBackupMillis(scheduleConfig.nextScheduledAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.goldBright
                                )
                                if (isDueNow) {
                                    Text(
                                        text = "Schedule Due Now — tap 'Run Scheduled Backup' or 'Full Backup Now'.",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.goldBright
                                    )
                                }
                            }
                        }

                        // BSA s.132 Privilege Isolation Compliance Badge
                        Surface(
                            shape = AppDesignTokens.InputShape,
                            color = semantic.tealBg,
                            border = BorderStroke(0.8.dp, semantic.teal.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = semantic.teal, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "BSA s.132 Compliant: Attorney-client privileged chats & case files are never accessed or copied into Admin backups.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.teal
                                )
                            }
                        }
                    }
                }
            }

            // 2. Quick Actions Row (Full Backup, SAF Export, SAF Import & Restore)
            item {
                PremiumSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Instant Backup & Portable File Actions",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Button(
                            enabled = !isBusy,
                            onClick = {
                                onCreateBackup(
                                    BackupTableOption.entries.toSet(),
                                    customLabel.ifBlank { "Full Manual Backup" },
                                    BackupType.MANUAL,
                                    autoSaveLocal,
                                    encryptionPassphrase.trim().takeIf { it.isNotBlank() },
                                    schedRetention,
                                    null
                                )
                                localRefreshKey++
                            },
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppDesignTokens.ButtonHeight)
                                .testTag("admin_backup_full_now_btn")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Processing Backup...")
                            } else {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Full Manual Backup Now (All ${BackupTableOption.entries.size} Tables)", fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = {
                                    val pass = encryptionPassphrase.trim().takeIf { it.isNotBlank() }
                                    onCreateBackup(
                                        selectedBackupTables.ifEmpty { BackupTableOption.entries.toSet() },
                                        customLabel.ifBlank { "Portable Export Backup" },
                                        BackupType.MANUAL,
                                        autoSaveLocal,
                                        pass,
                                        schedRetention
                                    ) { suggestedName, json ->
                                        pendingExportJson = json
                                        createDocumentLauncher.launch(suggestedName)
                                    }
                                },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(AppDesignTokens.ButtonHeight)
                                    .testTag("admin_backup_export_saf_btn")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export File", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = {
                                    openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.escrow),
                                border = BorderStroke(1.dp, semantic.escrow),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(AppDesignTokens.ButtonHeight)
                                    .testTag("admin_backup_import_saf_btn")
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import & Restore", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // 3. Custom / Selective Table Backup & AES-256-GCM Encryption Options
            item {
                PremiumSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Selective Backup & AES-256-GCM Vault",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Pick specific tables or add an optional encryption passphrase for portable .enc.json archives.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { showTableSelector = !showTableSelector },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (showTableSelector) "Hide Tables" else "Select (${selectedBackupTables.size}/12)")
                            }
                        }

                        OutlinedTextField(
                            value = customLabel,
                            onValueChange = { customLabel = it.take(80) },
                            label = { Text("Backup Label (Optional)") },
                            placeholder = { Text("e.g., Pre-Release Financial Snapshot") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("admin_backup_label_input")
                        )

                        OutlinedTextField(
                            value = encryptionPassphrase,
                            onValueChange = { encryptionPassphrase = it.take(64) },
                            label = { Text("AES-256-GCM Passphrase (Optional)") },
                            placeholder = { Text("Leave blank for plain SHA-256 JSON archive") },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("admin_backup_passphrase_input")
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedBackupTables.size == BackupTableOption.entries.size,
                                onClick = { selectedBackupTables = BackupTableOption.entries.toSet() },
                                label = { Text("All 12 Tables") }
                            )
                            FilterChip(
                                selected = selectedBackupTables == setOf(
                                    BackupTableOption.PAYMENTS,
                                    BackupTableOption.PAYOUT_METHODS,
                                    BackupTableOption.WITHDRAWALS
                                ),
                                onClick = {
                                    selectedBackupTables = setOf(
                                        BackupTableOption.PAYMENTS,
                                        BackupTableOption.PAYOUT_METHODS,
                                        BackupTableOption.WITHDRAWALS
                                    )
                                },
                                label = { Text("Financial Only") }
                            )
                            FilterChip(
                                selected = selectedBackupTables == setOf(
                                    BackupTableOption.USERS,
                                    BackupTableOption.ADVOCATES,
                                    BackupTableOption.ENQUIRIES
                                ),
                                onClick = {
                                    selectedBackupTables = setOf(
                                        BackupTableOption.USERS,
                                        BackupTableOption.ADVOCATES,
                                        BackupTableOption.ENQUIRIES
                                    )
                                },
                                label = { Text("Core Directory & Cases") }
                            )
                        }

                        if (showTableSelector) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                BackupTableOption.entries.forEach { option ->
                                    val checked = option in selectedBackupTables
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { isChecked ->
                                                selectedBackupTables = if (isChecked) {
                                                    selectedBackupTables + option
                                                } else {
                                                    selectedBackupTables - option
                                                }
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(option.displayName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                            Text(option.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            enabled = !isBusy && selectedBackupTables.isNotEmpty(),
                            onClick = {
                                onCreateBackup(
                                    selectedBackupTables,
                                    customLabel.ifBlank { "Selective Backup (${selectedBackupTables.size} tables)" },
                                    BackupType.MANUAL,
                                    autoSaveLocal,
                                    encryptionPassphrase.trim().takeIf { it.isNotBlank() },
                                    schedRetention,
                                    null
                                )
                                localRefreshKey++
                            },
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_backup_selective_btn")
                        ) {
                            Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Run Selective Backup (${selectedBackupTables.size} Tables)")
                        }
                    }
                }
            }

            // 4. Automated Schedule & Daily Backup Configurator
            item {
                PremiumSurfaceCard(accentBorder = semantic.goldBorder) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(
                                        text = "Automated Daily & Scheduled Backup",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Auto-triggers whenever due & prunes old snapshots per retention policy.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = schedEnabled,
                                onCheckedChange = { schedEnabled = it },
                                modifier = Modifier.testTag("admin_backup_schedule_switch")
                            )
                        }

                        Text("Backup Frequency", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BackupFrequency.entries.forEach { freq ->
                                FilterChip(
                                    selected = schedFrequency == freq,
                                    onClick = { schedFrequency = freq },
                                    label = { Text(freq.label) },
                                    modifier = Modifier.testTag("admin_backup_freq_${freq.wireValue}")
                                )
                            }
                        }

                        if (schedFrequency != BackupFrequency.MANUAL_ONLY) {
                            Text("Preferred Backup Window", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(2 to "02:00 AM", 6 to "06:00 AM", 12 to "12:00 PM", 22 to "10:00 PM").forEach { (hour, label) ->
                                    FilterChip(
                                        selected = schedHour24 == hour,
                                        onClick = { schedHour24 = hour },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        Text("Snapshot Retention Policy", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(5, 7, 14, 30).forEach { count ->
                                FilterChip(
                                    selected = schedRetention == count,
                                    onClick = { schedRetention = count },
                                    label = { Text("Keep $count") }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Auto-Backup Before DB Reset", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("Safety guard recommended before any table truncate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = autoBeforeReset, onCheckedChange = { autoBeforeReset = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Auto-Save Rolling Local Copy", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("Zero-permission private device archive in app vault", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = autoSaveLocal, onCheckedChange = { autoSaveLocal = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = !isBusy,
                                onClick = {
                                    onSaveSchedule(
                                        scheduleConfig.copy(
                                            enabled = schedEnabled,
                                            frequency = schedFrequency.wireValue,
                                            scheduledHour24 = schedHour24.toLong(),
                                            scheduledMinute = 0L,
                                            retentionCount = schedRetention.toLong(),
                                            includedTables = selectedBackupTables.map { it.collectionName }
                                                .ifEmpty { BackupTableOption.entries.map { it.collectionName } },
                                            autoBackupBeforeReset = autoBeforeReset,
                                            autoSaveLocalCopy = autoSaveLocal
                                        )
                                    )
                                },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.gold,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_backup_save_schedule_btn")
                            ) {
                                Text("Save Schedule", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = {
                                    val type = if (schedFrequency == BackupFrequency.DAILY) BackupType.SCHEDULED_DAILY else BackupType.SCHEDULED_RECURRING
                                    onCreateBackup(
                                        selectedBackupTables.ifEmpty { BackupTableOption.entries.toSet() },
                                        "${schedFrequency.label} Snapshot",
                                        type,
                                        autoSaveLocal,
                                        null,
                                        schedRetention,
                                        null
                                    )
                                    localRefreshKey++
                                },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_backup_run_scheduled_btn")
                            ) {
                                Text("Run Now")
                            }
                        }
                    }
                }
            }

            // 5. Cloud Backup Snapshots & Recovery History
            item {
                PremiumSectionHeader(
                    title = "Cloud Backup Snapshots (${snapshots.size})",
                    modifier = Modifier.padding(top = 4.dp),
                    trailing = {
                        PremiumStatusPill(
                            label = "SHA-256 Sealed",
                            foreground = semantic.info,
                            background = semantic.infoBg
                        )
                    }
                )
            }

            if (snapshots.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.CloudDone,
                        title = "No Cloud Snapshots Yet",
                        subtitle = "Tap 'Full Manual Backup Now' above to create your first SHA-256 verified recovery point.",
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                }
            } else {
                items(snapshots, key = { it.id }) { snap ->
                    BackupSnapshotCard(
                        snapshot = snap,
                        isBusy = isBusy,
                        onVerify = {
                            val localFallback = snap.localFileName?.let { BackupEngine.readLocalBackupFile(context, it).getOrNull() }
                            onVerifySnapshot(snap, snap.payloadJson ?: localFallback, encryptionPassphrase.trim().takeIf { it.isNotBlank() })
                        },
                        onExportFile = {
                            val payload = snap.payloadJson
                                ?: snap.localFileName?.let { BackupEngine.readLocalBackupFile(context, it).getOrNull() }
                            if (payload.isNullOrBlank()) {
                                onShowMessage("Archive payload is not cached locally. Create a fresh portable export.")
                            } else {
                                pendingExportJson = payload
                                val isEnc = snap.encryptionFormat == "AES256_GCM_V1"
                                createDocumentLauncher.launch(BackupEngine.generateBackupFileName(snap.label, isEnc))
                            }
                        },
                        onPrintCert = {
                            ProDocumentPrintEngine.printBackupManifestCertificate(context, snap) { err ->
                                onShowMessage(err)
                            }
                        },
                        onRestore = {
                            val payload = snap.payloadJson
                                ?: snap.localFileName?.let { BackupEngine.readLocalBackupFile(context, it).getOrNull() }
                            if (payload.isNullOrBlank()) {
                                onShowMessage("Snapshot payload exceeds inline cloud size and local copy is missing. Use 'Import & Restore' with your exported file.")
                            } else {
                                restoreSourceLabel = snap.label
                                restoreSourceJson = payload
                                restoreSnapshotId = snap.id
                                restoreEncrypted = snap.encryptionFormat == "AES256_GCM_V1"
                            }
                        },
                        onDelete = { deleteConfirmSnapshot = snap }
                    )
                }
            }

            // 6. On-Device Rolling Local Backups
            if (localFiles.isNotEmpty()) {
                item {
                    PremiumSectionHeader(
                        title = "Local On-Device Rolling Vault (${localFiles.size})",
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(localFiles, key = { it.fileName }) { fileInfo ->
                    PremiumSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (fileInfo.encrypted) Icons.Filled.Lock else Icons.Filled.FolderZip,
                                contentDescription = null,
                                tint = if (fileInfo.encrypted) semantic.gold else MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(fileInfo.fileName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${BackupEngine.formatByteSize(fileInfo.sizeBytes)} • ${fmtBackupMillis(fileInfo.lastModifiedMillis)}" +
                                        if (fileInfo.encrypted) " • AES-256" else " • JSON",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                BackupEngine.readLocalBackupFile(context, fileInfo.fileName).onSuccess { json ->
                                    pendingExportJson = json
                                    createDocumentLauncher.launch(fileInfo.fileName)
                                }.onFailure { onShowMessage(it.localizedMessage ?: "Unable to read local file.") }
                            }) {
                                Icon(Icons.Filled.Download, contentDescription = "Export local backup", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = {
                                BackupEngine.readLocalBackupFile(context, fileInfo.fileName).onSuccess { json ->
                                    restoreSourceLabel = fileInfo.fileName
                                    restoreSourceJson = json
                                    restoreSnapshotId = null
                                    restoreEncrypted = fileInfo.encrypted
                                }.onFailure { onShowMessage(it.localizedMessage ?: "Unable to open local file.") }
                            }) {
                                Icon(Icons.Filled.Restore, contentDescription = "Restore local backup", tint = semantic.escrow)
                            }
                            IconButton(onClick = {
                                if (BackupEngine.deleteLocalBackupFile(context, fileInfo.fileName)) {
                                    localRefreshKey++
                                    onShowMessage("Deleted local rolling copy ${fileInfo.fileName}.")
                                }
                            }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete local backup", tint = semantic.error)
                            }
                        }
                    }
                }
            }
        }
    }

    // Safe Restore Confirmation Dialog (SHA-256 verified before any write)
    if (restoreSourceJson != null && restoreSourceLabel != null) {
        var confirmWord by remember { mutableStateOf("") }
        var decryptPass by remember { mutableStateOf(encryptionPassphrase) }
        var restoreTables by remember { mutableStateOf(BackupTableOption.entries.toSet()) }
        val phraseOk = confirmWord.trim() == "RESTORE"

        AlertDialog(
            onDismissRequest = {
                restoreSourceJson = null
                restoreSourceLabel = null
            },
            shape = AppDesignTokens.CardShape,
            icon = { Icon(Icons.Filled.Restore, contentDescription = null, tint = semantic.escrow) },
            title = { Text("Verify & Restore Backup", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Source: $restoreSourceLabel\n\nHire Advocate will verify the SHA-256 cryptographic checksum BEFORE writing any document to Firestore.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (restoreEncrypted) {
                        OutlinedTextField(
                            value = decryptPass,
                            onValueChange = { decryptPass = it },
                            label = { Text("Decryption Passphrase *") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.warningBg,
                        border = BorderStroke(0.8.dp, semantic.warning.copy(alpha = 0.28f))
                    ) {
                        Text(
                            text = "Matching document IDs in selected collections will be restored. Existing immutable audit logs are never overwritten.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = confirmWord,
                        onValueChange = { confirmWord = it },
                        label = { Text("Type RESTORE to confirm *") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("admin_backup_restore_confirm_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = phraseOk && (!restoreEncrypted || decryptPass.isNotBlank()),
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                    onClick = {
                        val json = restoreSourceJson ?: return@Button
                        val snapId = restoreSnapshotId
                        val pass = decryptPass.trim().takeIf { restoreEncrypted && it.isNotBlank() }
                        restoreSourceJson = null
                        restoreSourceLabel = null
                        restoreSnapshotId = null
                        onRestoreBackupJson(json, pass, restoreTables, snapId)
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_backup_restore_execute_btn")
                ) {
                    Text("Verify & Restore", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        restoreSourceJson = null
                        restoreSourceLabel = null
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }

    // Delete Snapshot Confirmation Dialog
    deleteConfirmSnapshot?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmSnapshot = null },
            shape = AppDesignTokens.CardShape,
            icon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = semantic.error) },
            title = { Text("Delete Cloud Snapshot?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Remove snapshot '${target.label}' (${target.totalRecords} records) from cloud backup history? Local copies or exported files remain untouched.")
            },
            confirmButton = {
                Button(
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                    onClick = {
                        val id = target.id
                        deleteConfirmSnapshot = null
                        onDeleteSnapshot(id)
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteConfirmSnapshot = null },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun BackupKpiChip(title: String, value: String, modifier: Modifier = Modifier) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier,
        shape = AppDesignTokens.InputShape,
        color = semantic.onHero.copy(alpha = 0.09f),
        border = BorderStroke(0.6.dp, semantic.onHero.copy(alpha = 0.14f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = semantic.goldBright, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackupSnapshotCard(
    snapshot: BackupSnapshotRecord,
    isBusy: Boolean,
    onVerify: () -> Unit,
    onExportFile: () -> Unit,
    onPrintCert: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val statusBg = when (snapshot.status) {
        "VERIFIED", "RESTORED" -> semantic.escrowBg
        "FAILED" -> semantic.errorBg
        else -> semantic.goldBg
    }
    val statusFg = when (snapshot.status) {
        "VERIFIED", "RESTORED" -> semantic.escrow
        "FAILED" -> semantic.error
        else -> semantic.onGoldBg
    }

    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        snapshot.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${BackupType.fromWire(snapshot.backupType).label} • ${fmtBackupMillis(snapshot.createdAt?.toDate()?.time)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                PremiumStatusPill(
                    label = snapshot.status,
                    foreground = statusFg,
                    background = statusBg
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${snapshot.totalRecords} records • ${BackupEngine.formatByteSize(snapshot.payloadSizeBytes)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (snapshot.encryptionFormat == "AES256_GCM_V1") {
                    PremiumStatusPill(
                        label = "AES-256",
                        foreground = semantic.onGoldBg,
                        background = semantic.goldBg
                    )
                }
            }

            Text(
                text = "SHA-256: ${SecurityEngine.shortHash(snapshot.checksumSha256)}",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = semantic.teal
            )

            if (snapshot.tableCountsSummary.isNotBlank()) {
                Text(
                    text = snapshot.tableCountsSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    enabled = !isBusy,
                    onClick = onVerify,
                    shape = AppDesignTokens.InputShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Verify", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    enabled = !isBusy,
                    onClick = onExportFile,
                    shape = AppDesignTokens.InputShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    enabled = !isBusy,
                    onClick = onPrintCert,
                    shape = AppDesignTokens.InputShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF Cert", style = MaterialTheme.typography.labelSmall)
                }
                Button(
                    enabled = !isBusy,
                    onClick = onRestore,
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Restore", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                IconButton(enabled = !isBusy, onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete snapshot", tint = semantic.error, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
