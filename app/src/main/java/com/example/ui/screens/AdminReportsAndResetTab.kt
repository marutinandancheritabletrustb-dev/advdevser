package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AdminDatabaseTable
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors


@Composable
fun AdminDatabaseResetTab(
    usersCount: Int,
    tableCounts: Map<AdminDatabaseTable, Int>,
    isLoadingCounts: Boolean,
    isTruncating: Boolean,
    autoBackupBeforeReset: Boolean = true,
    isBackupBusy: Boolean = false,
    onTakePreResetBackup: () -> Unit = {},
    onRefreshCounts: () -> Unit,
    onTruncateSelectedTables: (Set<AdminDatabaseTable>) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var selectedTables by remember { mutableStateOf(setOf<AdminDatabaseTable>()) }
    var showConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshCounts()
    }

    val totalSelectedDocs = selectedTables.sumOf { tableCounts[it] ?: 0 }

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
            // Protected Users Safety Banner
            item {
                Surface(
                    shape = AppDesignTokens.CardShape,
                    color = semantic.escrowBg,
                    border = BorderStroke(1.5.dp, semantic.escrow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(30.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "PROTECTED & PRESERVED: users ($usersCount records)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = semantic.escrow
                            )
                            Text(
                                text = "The users, admins, and platform_config tables are locked at the code level and will NEVER be truncated or erased.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = semantic.escrow)
                    }
                }
            }

            // Pre-Reset Safety Backup Guard Card
            item {
                Surface(
                    shape = AppDesignTokens.CardShape,
                    color = semantic.warningBg,
                    border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (autoBackupBeforeReset) "Auto-Backup Before Reset: ENABLED" else "Safety Snapshot Recommended",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semantic.warning
                            )
                            Text(
                                text = if (autoBackupBeforeReset) {
                                    "A full SHA-256 safety backup is automatically saved before any table truncate."
                                } else {
                                    "Take a 1-tap safety backup before clearing tables so you can restore anytime."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        OutlinedButton(
                            enabled = !isBackupBusy && !isTruncating,
                            onClick = onTakePreResetBackup,
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.warning),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.warning),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_db_pre_reset_backup_btn")
                        ) {
                            Text(if (isBackupBusy) "Backing up..." else "Backup Now", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Dynamic Selection Toolbar
            item {
                PremiumHeroCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Dynamic Database Reset / Truncate",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = semantic.onHero,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Select specific operational collections to clear without touching user accounts.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHeroMuted
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onRefreshCounts,
                                enabled = !isLoadingCounts && !isTruncating,
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.goldBright),
                                border = BorderStroke(1.dp, semantic.gold),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_db_refresh_counts_btn")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sync")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { selectedTables = AdminDatabaseTable.entries.toSet() },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onHero),
                                border = BorderStroke(1.dp, semantic.onHero.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_db_select_all_btn")
                            ) {
                                Text("Select All (${AdminDatabaseTable.entries.size})")
                            }
                            OutlinedButton(
                                onClick = { selectedTables = emptySet() },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onHero),
                                border = BorderStroke(1.dp, semantic.onHero.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Clear Selection")
                            }
                        }
                    }
                }
            }

            if (isLoadingCounts) {
                item {
                    PremiumShimmerLoadingList(itemCount = 2)
                }
            }

            // Dynamic Table Checkboxes
            items(AdminDatabaseTable.entries, key = { it.collectionName }) { table ->
                val checked = table in selectedTables
                val count = tableCounts[table] ?: 0
                Surface(
                    shape = AppDesignTokens.CardShape,
                    color = if (checked) semantic.errorBg else semantic.cardSurface,
                    border = BorderStroke(1.dp, if (checked) semantic.error else semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            enabled = !isTruncating,
                            onCheckedChange = { isChecked ->
                                selectedTables = if (isChecked) selectedTables + table else selectedTables - table
                            },
                            modifier = Modifier.testTag("admin_db_table_cb_${table.collectionName}")
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                table.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                table.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Collection: /${table.collectionName}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        PremiumStatusPill(
                            label = "$count docs",
                            foreground = if (count > 0) semantic.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            background = if (count > 0) semantic.warningBg else MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }

            // Execute Truncate Action Card
            item {
                PremiumSurfaceCard(accentBorder = semantic.error.copy(alpha = 0.65f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = semantic.error)
                            Text(
                                text = "Selected: ${selectedTables.size} table(s) • ~$totalSelectedDocs document(s)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semantic.error
                            )
                        }
                        Button(
                            enabled = selectedTables.isNotEmpty() && !isTruncating,
                            onClick = { showConfirmDialog = true },
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppDesignTokens.ButtonHeight)
                                .testTag("admin_db_execute_truncate_btn")
                        ) {
                            if (isTruncating) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Truncating Selected Tables...")
                            } else {
                                Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Truncate Selected Tables (Preserve Users)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmDialog) {
        var confirmPhrase by remember { mutableStateOf("") }
        val phraseMatches = confirmPhrase.trim().equals("TRUNCATE", ignoreCase = false)

        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            shape = AppDesignTokens.CardShape,
            icon = { Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = semantic.error) },
            title = { Text("Confirm Dynamic Database Truncate", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "You are about to permanently clear ${selectedTables.size} collection(s):\n" +
                            selectedTables.joinToString("\n") { "• ${it.displayName} (/${it.collectionName})" },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.escrowBg,
                        border = BorderStroke(0.8.dp, semantic.escrow.copy(alpha = 0.28f))
                    ) {
                        Text(
                            text = "User accounts (/users) and Super Admin configuration will remain 100% intact.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.escrow,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = confirmPhrase,
                        onValueChange = { confirmPhrase = it },
                        label = { Text("Type TRUNCATE to confirm *") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_db_confirm_phrase_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = phraseMatches,
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                    onClick = {
                        val targets = selectedTables
                        showConfirmDialog = false
                        selectedTables = emptySet()
                        onTruncateSelectedTables(targets)
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_db_confirm_truncate_btn")
                ) {
                    Text("Truncate Now", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}
