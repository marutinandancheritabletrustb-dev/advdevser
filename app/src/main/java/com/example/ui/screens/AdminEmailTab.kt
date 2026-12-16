package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.EmailNotificationEngine
import com.example.data.EmailDeliveryMode
import com.example.data.EmailDeliveryStatus
import com.example.data.EmailEventCategory
import com.example.data.EmailEventType
import com.example.data.EmailOutboxRecord
import com.example.data.EmailSettings
import com.example.data.UserProfile
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors

private enum class EmailAdminSubTab(val label: String) {
    OUTBOX("Outbox Queue"),
    EVENTS("Event Triggers (13)"),
    SETTINGS("Sender & SMTP")
}

private enum class OutboxFilter(val label: String) {
    ALL("All"),
    QUEUED("Queued"),
    PENDING_RELAY("Pending Relay"),
    SENT("Sent"),
    FAILED("Failed")
}

@Composable
fun AdminEmailTab(
    adminEmail: String,
    emailSettings: EmailSettings,
    outbox: List<EmailOutboxRecord>,
    users: List<UserProfile>,
    onSaveSettings: (EmailSettings) -> Unit,
    onSendTestEmail: (toEmail: String, recipientName: String, eventType: EmailEventType) -> Unit,
    onUpdateRecord: (
        record: EmailOutboxRecord,
        nextStatus: EmailDeliveryStatus,
        resolvedEmail: String?,
        deliveryMode: EmailDeliveryMode?,
        errorMessage: String?
    ) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    var activeSubTab by remember { mutableStateOf(EmailAdminSubTab.OUTBOX) }
    var filter by remember { mutableStateOf(OutboxFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var inspectedRecord by remember { mutableStateOf<EmailOutboxRecord?>(null) }
    var showTestDialog by remember { mutableStateOf(false) }

    // Editable settings state synced with Firestore
    var masterEnabled by remember { mutableStateOf(emailSettings.masterEmailEnabled) }
    var sandboxHold by remember { mutableStateOf(emailSettings.sandboxHoldMode) }
    var senderName by remember { mutableStateOf(emailSettings.senderName) }
    var senderEmail by remember { mutableStateOf(emailSettings.senderEmail) }
    var replyToEmail by remember { mutableStateOf(emailSettings.replyToEmail) }
    var providerLabel by remember { mutableStateOf(emailSettings.smtpProviderLabel) }
    var footerLegalText by remember { mutableStateOf(emailSettings.footerLegalText) }
    var enabledEvents by remember { mutableStateOf(emailSettings.enabledEvents.toSet()) }

    LaunchedEffect(emailSettings) {
        masterEnabled = emailSettings.masterEmailEnabled
        sandboxHold = emailSettings.sandboxHoldMode
        senderName = emailSettings.senderName
        senderEmail = emailSettings.senderEmail
        replyToEmail = emailSettings.replyToEmail
        providerLabel = emailSettings.smtpProviderLabel
        footerLegalText = emailSettings.footerLegalText
        enabledEvents = emailSettings.enabledEvents.toSet()
    }

    val userEmailByUid = remember(users) {
        users.associate { it.id to it.email }
    }

    val queuedCount = remember(outbox) {
        outbox.count { it.status == EmailDeliveryStatus.SANDBOX_QUEUED.wireValue || it.status == EmailDeliveryStatus.QUEUED.wireValue }
    }
    val pendingRelayCount = remember(outbox) {
        outbox.count { it.status == EmailDeliveryStatus.PENDING_RELAY.wireValue }
    }
    val sentCount = remember(outbox) {
        outbox.count { it.status == EmailDeliveryStatus.SENT.wireValue || it.status == EmailDeliveryStatus.DISPATCHED_VIA_CLIENT.wireValue }
    }
    val failedCount = remember(outbox) {
        outbox.count { it.status == EmailDeliveryStatus.FAILED.wireValue }
    }

    val filteredOutbox = remember(outbox, filter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        outbox.filter { rec ->
            val matchesFilter = when (filter) {
                OutboxFilter.ALL -> true
                OutboxFilter.QUEUED -> rec.status == EmailDeliveryStatus.SANDBOX_QUEUED.wireValue || rec.status == EmailDeliveryStatus.QUEUED.wireValue
                OutboxFilter.PENDING_RELAY -> rec.status == EmailDeliveryStatus.PENDING_RELAY.wireValue
                OutboxFilter.SENT -> rec.status == EmailDeliveryStatus.SENT.wireValue || rec.status == EmailDeliveryStatus.DISPATCHED_VIA_CLIENT.wireValue
                OutboxFilter.FAILED -> rec.status == EmailDeliveryStatus.FAILED.wireValue
            }
            val matchesQuery = q.isEmpty() ||
                rec.subjectPreview.lowercase().contains(q) ||
                rec.recipientName.lowercase().contains(q) ||
                rec.recipientEmail.orEmpty().lowercase().contains(q) ||
                rec.eventType.lowercase().contains(q) ||
                rec.referenceId.orEmpty().lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth),
            contentPadding = PaddingValues(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            // 1. Premium Navy/Gold Executive Email Control Hero
            item {
                PremiumHeroCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = AppDesignTokens.InputShape,
                                    color = semantic.gold.copy(alpha = 0.2f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Email,
                                            contentDescription = "Email Management Console",
                                            tint = semantic.goldBright,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Transactional Email Control",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = semantic.onHero,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (!emailSettings.masterEmailEnabled) {
                                            "Master Engine PAUSED • No emails queued"
                                        } else if (emailSettings.sandboxHoldMode) {
                                            "SANDBOX OUTBOX HOLD • Testing mode active"
                                        } else {
                                            "LIVE TRIGGER EMAIL • Auto-dispatch via /mail"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.goldBright
                                    )
                                }
                            }
                            Button(
                                onClick = { showTestDialog = true },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.gold,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_email_send_test_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test", fontWeight = FontWeight.Bold)
                            }
                        }

                        // KPI Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EmailKpiTile("Total", outbox.size.toString(), semantic.onHero, Modifier.weight(1f))
                            EmailKpiTile("Queued", queuedCount.toString(), semantic.goldBright, Modifier.weight(1f))
                            EmailKpiTile("Relay", pendingRelayCount.toString(), semantic.warning, Modifier.weight(1f))
                            EmailKpiTile("Sent", sentCount.toString(), semantic.success, Modifier.weight(1f))
                        }

                        // Privilege-Safe Notice
                        Surface(
                            shape = AppDesignTokens.InputShape,
                            color = semantic.onHero.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "BSA 2023 s.132 Guard: Private chats & legal documents are strictly excluded from emails. Only payment, payout, dispute, verification & archival notices are dispatched.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHeroMuted
                                )
                            }
                        }
                    }
                }
            }

            // 2. Sub-Tab Selector
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EmailAdminSubTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeSubTab == tab,
                            onClick = { activeSubTab = tab },
                            label = { Text(tab.label, fontWeight = if (activeSubTab == tab) FontWeight.SemiBold else FontWeight.Normal) },
                            leadingIcon = {
                                Icon(
                                    imageVector = when (tab) {
                                        EmailAdminSubTab.OUTBOX -> Icons.Filled.MarkEmailUnread
                                        EmailAdminSubTab.EVENTS -> Icons.Filled.Tune
                                        EmailAdminSubTab.SETTINGS -> Icons.Filled.Settings
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("admin_email_subtab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            when (activeSubTab) {
                EmailAdminSubTab.OUTBOX -> {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search recipient, subject, event, or reference ID...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_email_search_input")
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutboxFilter.entries.forEach { f ->
                                val countLabel = when (f) {
                                    OutboxFilter.ALL -> "${outbox.size}"
                                    OutboxFilter.QUEUED -> "$queuedCount"
                                    OutboxFilter.PENDING_RELAY -> "$pendingRelayCount"
                                    OutboxFilter.SENT -> "$sentCount"
                                    OutboxFilter.FAILED -> "$failedCount"
                                }
                                FilterChip(
                                    selected = filter == f,
                                    onClick = { filter = f },
                                    label = { Text("${f.label} ($countLabel)") }
                                )
                            }
                        }
                    }
                    if (filteredOutbox.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Email,
                                title = "No Transactional Emails Found",
                                subtitle = "Payment receipts, payout settlements/failures, dispute alerts, verification decisions, and work completion notices will appear here automatically.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        items(filteredOutbox, key = { it.id }) { record ->
                            val lookupEmail = record.recipientEmail?.takeIf { it.contains("@") }
                                ?: record.to.firstOrNull()?.takeIf { it.contains("@") }
                                ?: userEmailByUid[record.recipientUid]?.takeIf { it.contains("@") }
                            EmailOutboxCard(
                                record = record,
                                resolvedEmailHint = lookupEmail,
                                onInspect = { inspectedRecord = record },
                                onResolveAndQueue = { email ->
                                    val nextSt = if (emailSettings.sandboxHoldMode) {
                                        EmailDeliveryStatus.SANDBOX_QUEUED
                                    } else {
                                        EmailDeliveryStatus.QUEUED
                                    }
                                    onUpdateRecord(record, nextSt, email, null, null)
                                },
                                onMarkSent = {
                                    onUpdateRecord(record, EmailDeliveryStatus.SENT, lookupEmail, null, null)
                                },
                                onOpenMailClient = { email ->
                                    EmailNotificationEngine.openInDeviceEmailClient(
                                        context = context,
                                        toEmail = email,
                                        subject = record.messageSubject,
                                        plainTextBody = record.messageText
                                    ).onSuccess {
                                        onUpdateRecord(
                                            record,
                                            EmailDeliveryStatus.DISPATCHED_VIA_CLIENT,
                                            email,
                                            EmailDeliveryMode.ADMIN_MANUAL_CLIENT,
                                            null
                                        )
                                    }.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "No email app found on device.")
                                    }
                                }
                            )
                        }
                    }
                }

                EmailAdminSubTab.EVENTS -> {
                    item {
                        PremiumSurfaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${enabledEvents.size} of ${EmailEventType.entries.size} Events Active",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Toggle individual user email triggers across the platform.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        onSaveSettings(
                                            emailSettings.copy(
                                                masterEmailEnabled = masterEnabled,
                                                sandboxHoldMode = sandboxHold,
                                                senderName = senderName,
                                                senderEmail = senderEmail,
                                                replyToEmail = replyToEmail,
                                                smtpProviderLabel = providerLabel,
                                                footerLegalText = footerLegalText,
                                                enabledEvents = enabledEvents.toList()
                                            )
                                        )
                                    },
                                    shape = AppDesignTokens.InputShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("admin_email_save_events_button")
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    EmailEventCategory.entries.forEach { category ->
                        val eventsInCat = EmailEventType.entries.filter { it.category == category }
                        item(key = "cat_${category.name}") {
                            PremiumSectionHeader(
                                title = category.label,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(eventsInCat, key = { it.wireValue }) { ev ->
                            val isOn = ev.wireValue in enabledEvents
                            PremiumSurfaceCard(
                                accentBorder = if (isOn) semantic.success.copy(alpha = 0.45f) else semantic.cardBorder
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = ev.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        PremiumStatusPill(
                                            label = "Recipients: ${ev.recipientSummary}",
                                            foreground = semantic.teal,
                                            background = semantic.tealBg
                                        )
                                        Text(
                                            text = ev.triggerDescription,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = isOn,
                                        onCheckedChange = { checked ->
                                            enabledEvents = if (checked) enabledEvents + ev.wireValue else enabledEvents - ev.wireValue
                                        },
                                        modifier = Modifier.testTag("admin_email_event_switch_${ev.wireValue.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                EmailAdminSubTab.SETTINGS -> {
                    item {
                        PremiumSurfaceCard {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(
                                    text = "Delivery Mode & Sender Configuration",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text("Master Transactional Email Engine", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "Turn off to pause all outgoing transactional emails globally.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = masterEnabled,
                                        onCheckedChange = { masterEnabled = it },
                                        modifier = Modifier.testTag("admin_email_master_switch")
                                    )
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Filled.Science, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(16.dp))
                                            Text("Sandbox Hold Mode (Testing)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        }
                                        Text(
                                            "ON: Queues emails with [SANDBOX TEST] watermark for inspection. OFF: Queues as Live for Firebase Trigger Email (firestore-send-email) auto-SMTP delivery.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = sandboxHold,
                                        onCheckedChange = { sandboxHold = it },
                                        modifier = Modifier.testTag("admin_email_sandbox_switch")
                                    )
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                OutlinedTextField(
                                    value = senderName,
                                    onValueChange = { senderName = it },
                                    label = { Text("Sender Display Name") },
                                    singleLine = true,
                                    shape = AppDesignTokens.InputShape,
                                    colors = AppDesignTokens.outlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = senderEmail,
                                    onValueChange = { senderEmail = it },
                                    label = { Text("From Email Address") },
                                    singleLine = true,
                                    shape = AppDesignTokens.InputShape,
                                    colors = AppDesignTokens.outlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = replyToEmail,
                                    onValueChange = { replyToEmail = it },
                                    label = { Text("Reply-To Email Address") },
                                    singleLine = true,
                                    shape = AppDesignTokens.InputShape,
                                    colors = AppDesignTokens.outlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = providerLabel,
                                    onValueChange = { providerLabel = it },
                                    label = { Text("SMTP / Relay Provider Label") },
                                    singleLine = true,
                                    shape = AppDesignTokens.InputShape,
                                    colors = AppDesignTokens.outlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = footerLegalText,
                                    onValueChange = { footerLegalText = it },
                                    label = { Text("Legal & Compliance Email Footer") },
                                    minLines = 3,
                                    maxLines = 5,
                                    shape = AppDesignTokens.InputShape,
                                    colors = AppDesignTokens.outlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Button(
                                    onClick = {
                                        onSaveSettings(
                                            emailSettings.copy(
                                                masterEmailEnabled = masterEnabled,
                                                sandboxHoldMode = sandboxHold,
                                                senderName = senderName,
                                                senderEmail = senderEmail,
                                                replyToEmail = replyToEmail,
                                                smtpProviderLabel = providerLabel,
                                                footerLegalText = footerLegalText,
                                                enabledEvents = enabledEvents.toList()
                                            )
                                        )
                                    },
                                    shape = AppDesignTokens.InputShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(AppDesignTokens.ButtonHeight)
                                        .testTag("admin_email_save_settings_button")
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Save Email Policy", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = AppDesignTokens.CardShape,
                            color = semantic.tealBg,
                            border = BorderStroke(1.dp, semantic.teal.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(AppSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Firebase Trigger Email (firestore-send-email) Ready",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = semantic.teal,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Every queued document in Firestore /mail/{mailId} already follows the official Trigger Email schema (to, replyTo, message.subject, message.text, message.html). When you go live, install the Firebase Trigger Email extension pointing to /mail with your SMTP/SendGrid/SES credentials and toggle Sandbox Hold Mode OFF.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Email Inspector Dialog
    inspectedRecord?.let { rec ->
        val lookupEmail = rec.recipientEmail?.takeIf { it.contains("@") }
            ?: rec.to.firstOrNull()?.takeIf { it.contains("@") }
            ?: userEmailByUid[rec.recipientUid]?.takeIf { it.contains("@") }
        var showHtmlSource by remember(rec.id) { mutableStateOf(false) }
        var manualEmailInput by remember(rec.id) { mutableStateOf(lookupEmail.orEmpty()) }

        AlertDialog(
            onDismissRequest = { inspectedRecord = null },
            shape = AppDesignTokens.CardShape,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = EmailEventType.fromWire(rec.eventType).label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "ID: ${rec.id} • ${formatTimestamp(rec.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = MonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Subject: ${rec.messageSubject}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Recipient: ${rec.recipientName} (${rec.recipientRole})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = manualEmailInput,
                        onValueChange = { manualEmailInput = it },
                        label = { Text("Recipient Email Address") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showHtmlSource,
                            onClick = { showHtmlSource = false },
                            label = { Text("Formatted Text") }
                        )
                        FilterChip(
                            selected = showHtmlSource,
                            onClick = { showHtmlSource = true },
                            label = { Text("HTML Template") }
                        )
                    }
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.cardElevated,
                        border = BorderStroke(1.dp, semantic.cardBorder)
                    ) {
                        Text(
                            text = if (showHtmlSource) rec.messageHtml.ifBlank { "No HTML content." } else rec.messageText.ifBlank { rec.summaryPreview.orEmpty() },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = if (showHtmlSource) MonoFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    if (!rec.errorMessage.isNullOrBlank()) {
                        Text(
                            text = "Error: ${rec.errorMessage}",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.error
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            shape = AppDesignTokens.InputShape,
                            onClick = {
                                val targetEmail = manualEmailInput.trim()
                                if (!targetEmail.contains("@")) {
                                    onShowMessage("Enter a valid recipient email first.")
                                } else {
                                    EmailNotificationEngine.openInDeviceEmailClient(
                                        context = context,
                                        toEmail = targetEmail,
                                        subject = rec.messageSubject,
                                        plainTextBody = rec.messageText
                                    ).onSuccess {
                                        onUpdateRecord(
                                            rec,
                                            EmailDeliveryStatus.DISPATCHED_VIA_CLIENT,
                                            targetEmail,
                                            EmailDeliveryMode.ADMIN_MANUAL_CLIENT,
                                            null
                                        )
                                        inspectedRecord = null
                                    }.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "No mail client available.")
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mail App")
                        }
                        Button(
                            shape = AppDesignTokens.InputShape,
                            onClick = {
                                val nextSt = if (emailSettings.sandboxHoldMode) {
                                    EmailDeliveryStatus.SANDBOX_QUEUED
                                } else {
                                    EmailDeliveryStatus.QUEUED
                                }
                                onUpdateRecord(rec, nextSt, manualEmailInput.trim().takeIf { it.contains("@") }, null, null)
                                inspectedRecord = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Re-Queue")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateRecord(
                            rec,
                            EmailDeliveryStatus.SENT,
                            manualEmailInput.trim().takeIf { it.contains("@") },
                            null,
                            null
                        )
                        inspectedRecord = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Mark Sent", color = semantic.success, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            onDeleteRecord(rec.id)
                            inspectedRecord = null
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = semantic.error, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete", color = semantic.error)
                    }
                    TextButton(
                        onClick = { inspectedRecord = null },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        )
    }

    // Send Test Email Dialog
    if (showTestDialog) {
        var testRecipientEmail by remember { mutableStateOf(adminEmail) }
        var testRecipientName by remember { mutableStateOf("Super Admin QA") }
        var selectedTestEvent by remember { mutableStateOf(EmailEventType.WITHDRAWAL_SETTLED) }

        AlertDialog(
            onDismissRequest = { showTestDialog = false },
            shape = AppDesignTokens.CardShape,
            title = { Text("Send Test Transactional Email", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Generates a full XSS-escaped HTML + text record in Firestore /mail to test your template & outbox pipeline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = testRecipientEmail,
                        onValueChange = { testRecipientEmail = it },
                        label = { Text("Recipient Email") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = testRecipientName,
                        onValueChange = { testRecipientName = it },
                        label = { Text("Recipient Name") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Event Template:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            EmailEventType.PAYMENT_FUNDED,
                            EmailEventType.PAYMENT_RELEASED,
                            EmailEventType.WITHDRAWAL_SETTLED,
                            EmailEventType.WITHDRAWAL_FAILED,
                            EmailEventType.DISPUTE_OPENED_OR_ESCALATED,
                            EmailEventType.MATTER_COMPLETED_CLOSED
                        ).forEach { ev ->
                            FilterChip(
                                selected = selectedTestEvent == ev,
                                onClick = { selectedTestEvent = ev },
                                label = { Text(ev.label.substringBefore(" "), maxLines = 1) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    shape = AppDesignTokens.InputShape,
                    onClick = {
                        onSendTestEmail(testRecipientEmail, testRecipientName, selectedTestEvent)
                        showTestDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Queue Test Email", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showTestDialog = false },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EmailKpiTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    val semantic = MaterialTheme.appColors
    Surface(
        shape = AppDesignTokens.InputShape,
        color = semantic.onHero.copy(alpha = 0.08f),
        border = BorderStroke(0.6.dp, semantic.onHero.copy(alpha = 0.14f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.Bold)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted)
        }
    }
}

@Composable
private fun EmailOutboxCard(
    record: EmailOutboxRecord,
    resolvedEmailHint: String?,
    onInspect: () -> Unit,
    onResolveAndQueue: (String) -> Unit,
    onMarkSent: () -> Unit,
    onOpenMailClient: (String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val status = EmailDeliveryStatus.fromWire(record.status)
    val event = EmailEventType.fromWire(record.eventType)
    val (bgColor, fgColor) = when (status) {
        EmailDeliveryStatus.SENT, EmailDeliveryStatus.DISPATCHED_VIA_CLIENT -> semantic.successBg to semantic.success
        EmailDeliveryStatus.FAILED -> semantic.errorBg to semantic.error
        EmailDeliveryStatus.PENDING_RELAY -> semantic.warningBg to semantic.warning
        EmailDeliveryStatus.QUEUED -> semantic.escrowBg to semantic.escrow
        else -> semantic.tealBg to semantic.teal
    }

    Surface(
        onClick = onInspect,
        shape = AppDesignTokens.CardShape,
        color = semantic.cardSurface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        shadowElevation = if (semantic.isDark) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_email_outbox_card_${record.id}")
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PremiumStatusPill(
                    label = status.label,
                    foreground = fgColor,
                    background = bgColor,
                    icon = when (status) {
                        EmailDeliveryStatus.SENT, EmailDeliveryStatus.DISPATCHED_VIA_CLIENT -> Icons.Filled.MarkEmailRead
                        EmailDeliveryStatus.FAILED -> Icons.Filled.ErrorOutline
                        else -> Icons.Filled.CheckCircle
                    }
                )
                Text(
                    text = formatTimestamp(record.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = record.messageSubject,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "To: ${record.recipientName} (${record.recipientRole}) • ${resolvedEmailHint ?: "Email pending lookup"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = event.label + (record.referenceId?.let { " • Ref: $it" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (status == EmailDeliveryStatus.PENDING_RELAY && !resolvedEmailHint.isNullOrBlank()) {
                    Button(
                        onClick = { onResolveAndQueue(resolvedEmailHint) },
                        shape = AppDesignTokens.InputShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Resolve & Queue", style = MaterialTheme.typography.labelMedium)
                    }
                } else if (status != EmailDeliveryStatus.SENT && status != EmailDeliveryStatus.DISPATCHED_VIA_CLIENT) {
                    OutlinedButton(
                        onClick = onMarkSent,
                        shape = AppDesignTokens.InputShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Mark Sent", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (!resolvedEmailHint.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onOpenMailClient(resolvedEmailHint) },
                        shape = AppDesignTokens.InputShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Send via App", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
