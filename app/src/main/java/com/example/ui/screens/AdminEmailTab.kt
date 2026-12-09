package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.EmailNotificationEngine
import com.example.data.EmailDeliveryMode
import com.example.data.EmailDeliveryStatus
import com.example.data.EmailEventCategory
import com.example.data.EmailEventType
import com.example.data.EmailOutboxRecord
import com.example.data.EmailSettings
import com.example.data.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ErrorCrimsonBg
import com.example.ui.theme.EscrowEmerald
import com.example.ui.theme.EscrowEmeraldBg
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.IntegrityTeal
import com.example.ui.theme.IntegrityTealBg
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenBg
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg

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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Premium Navy/Gold Executive Email Control Hero
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(NavyDark, NavyPrimary)))
                        .padding(18.dp)
                ) {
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
                                    shape = RoundedCornerShape(12.dp),
                                    color = GoldAccent.copy(alpha = 0.2f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Email,
                                            contentDescription = "Email Management Console",
                                            tint = GoldAccent,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Transactional Email Control",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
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
                                        color = GoldAccent
                                    )
                                }
                            }
                            Button(
                                onClick = { showTestDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldAccent,
                                    contentColor = NavyDark
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("admin_email_send_test_button")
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
                            EmailKpiTile("Total", outbox.size.toString(), Color.White, Modifier.weight(1f))
                            EmailKpiTile("Queued", queuedCount.toString(), GoldAccent, Modifier.weight(1f))
                            EmailKpiTile("Relay", pendingRelayCount.toString(), Color(0xFFFFB74D), Modifier.weight(1f))
                            EmailKpiTile("Sent", sentCount.toString(), Color(0xFF81C784), Modifier.weight(1f))
                        }

                        // Privilege-Safe Notice
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "BSA 2023 s.132 Guard: Private chats & legal documents are strictly excluded from emails. Only payment, payout, dispute, verification & archival notices are dispatched.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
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
                        shape = RoundedCornerShape(14.dp),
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
                            title = "No Transactional Emails Found",
                            subtitle = "Payment receipts, payout settlements/failures, dispute alerts, verification decisions, and work completion notices will appear here automatically."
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
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${enabledEvents.size} of ${EmailEventType.entries.size} Events Active",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Toggle individual user email triggers across the platform.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                modifier = Modifier.testTag("admin_email_save_events_button")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save")
                            }
                        }
                    }
                }

                EmailEventCategory.entries.forEach { category ->
                    val eventsInCat = EmailEventType.entries.filter { it.category == category }
                    item(key = "cat_${category.name}") {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = NavyPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                        )
                    }
                    items(eventsInCat, key = { it.wireValue }) { ev ->
                        val isOn = ev.wireValue in enabledEvents
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.dp,
                                if (isOn) VerifiedGreen.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = ev.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = IntegrityTealBg
                                    ) {
                                        Text(
                                            text = "Recipients: ${ev.recipientSummary}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = IntegrityTeal,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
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
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "Delivery Mode & Sender Configuration",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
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

                            HorizontalDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Filled.Science, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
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

                            HorizontalDivider()

                            OutlinedTextField(
                                value = senderName,
                                onValueChange = { senderName = it },
                                label = { Text("Sender Display Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = senderEmail,
                                onValueChange = { senderEmail = it },
                                label = { Text("From Email Address") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = replyToEmail,
                                onValueChange = { replyToEmail = it },
                                label = { Text("Reply-To Email Address") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = providerLabel,
                                onValueChange = { providerLabel = it },
                                label = { Text("SMTP / Relay Provider Label") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = footerLegalText,
                                onValueChange = { footerLegalText = it },
                                label = { Text("Legal & Compliance Email Footer") },
                                minLines = 3,
                                maxLines = 5,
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
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_email_save_settings_button")
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save Email Policy")
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = IntegrityTealBg),
                        border = BorderStroke(1.dp, IntegrityTeal.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Firebase Trigger Email (firestore-send-email) Ready",
                                style = MaterialTheme.typography.titleSmall,
                                color = IntegrityTeal,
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

    // Email Inspector Dialog
    inspectedRecord?.let { rec ->
        val lookupEmail = rec.recipientEmail?.takeIf { it.contains("@") }
            ?: rec.to.firstOrNull()?.takeIf { it.contains("@") }
            ?: userEmailByUid[rec.recipientUid]?.takeIf { it.contains("@") }
        var showHtmlSource by remember(rec.id) { mutableStateOf(false) }
        var manualEmailInput by remember(rec.id) { mutableStateOf(lookupEmail.orEmpty()) }

        AlertDialog(
            onDismissRequest = { inspectedRecord = null },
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
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                            color = ErrorCrimson
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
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
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mail App")
                        }
                        Button(
                            onClick = {
                                val nextSt = if (emailSettings.sandboxHoldMode) {
                                    EmailDeliveryStatus.SANDBOX_QUEUED
                                } else {
                                    EmailDeliveryStatus.QUEUED
                                }
                                onUpdateRecord(rec, nextSt, manualEmailInput.trim().takeIf { it.contains("@") }, null, null)
                                inspectedRecord = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            modifier = Modifier.weight(1f)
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
                    }
                ) {
                    Text("Mark Sent", color = VerifiedGreen, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            onDeleteRecord(rec.id)
                            inspectedRecord = null
                        }
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = ErrorCrimson, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete", color = ErrorCrimson)
                    }
                    TextButton(onClick = { inspectedRecord = null }) {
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
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = testRecipientName,
                        onValueChange = { testRecipientName = it },
                        label = { Text("Recipient Name") },
                        singleLine = true,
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
                    onClick = {
                        onSendTestEmail(testRecipientEmail, testRecipientName, selectedTestEvent)
                        showTestDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) {
                    Text("Queue Test Email")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTestDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EmailKpiTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.08f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.Bold)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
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
    val status = EmailDeliveryStatus.fromWire(record.status)
    val event = EmailEventType.fromWire(record.eventType)
    val (bgColor, fgColor) = when (status) {
        EmailDeliveryStatus.SENT, EmailDeliveryStatus.DISPATCHED_VIA_CLIENT -> VerifiedGreenBg to VerifiedGreen
        EmailDeliveryStatus.FAILED -> ErrorCrimsonBg to ErrorCrimson
        EmailDeliveryStatus.PENDING_RELAY -> WarningAmberBg to WarningAmber
        EmailDeliveryStatus.QUEUED -> EscrowEmeraldBg to EscrowEmerald
        else -> IntegrityTealBg to IntegrityTeal
    }

    Card(
        onClick = onInspect,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_email_outbox_card_${record.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = bgColor) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = when (status) {
                                EmailDeliveryStatus.SENT, EmailDeliveryStatus.DISPATCHED_VIA_CLIENT -> Icons.Filled.MarkEmailRead
                                EmailDeliveryStatus.FAILED -> Icons.Filled.ErrorOutline
                                else -> Icons.Filled.CheckCircle
                            },
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = status.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = fgColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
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
                color = NavyPrimary,
                fontWeight = FontWeight.Medium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (status == EmailDeliveryStatus.PENDING_RELAY && !resolvedEmailHint.isNullOrBlank()) {
                    Button(
                        onClick = { onResolveAndQueue(resolvedEmailHint) },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Resolve & Queue", style = MaterialTheme.typography.labelMedium)
                    }
                } else if (status != EmailDeliveryStatus.SENT && status != EmailDeliveryStatus.DISPATCHED_VIA_CLIENT) {
                    OutlinedButton(
                        onClick = onMarkSent,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Mark Sent", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (!resolvedEmailHint.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onOpenMailClient(resolvedEmailHint) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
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
