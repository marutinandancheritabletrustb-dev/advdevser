package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Key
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
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DirectEmailConfig
import com.example.core.DirectEmailSender
import com.example.core.DirectEmailTransport
import com.example.core.EmailNotificationEngine
import com.example.core.SmtpSecurityMode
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

private enum class EmailAdminSubTab {
    OUTBOX,
    DELIVERY_SETUP,
    EVENTS
}

private enum class OutboxFilter(val label: String) {
    ALL("All"),
    ACTION_NEEDED("Pending"),
    SENT("Sent"),
    FAILED("Failed"),
    SANDBOX("Sandbox")
}

@Composable
fun AdminEmailTab(
    adminEmail: String,
    emailSettings: EmailSettings,
    directEmailConfig: DirectEmailConfig,
    outbox: List<EmailOutboxRecord>,
    users: List<UserProfile>,
    emailBusy: Boolean,
    feedback: Pair<Boolean, String>?,
    onClearFeedback: () -> Unit,
    onSaveSettings: (EmailSettings) -> Unit,
    onSaveDirectEmailConfig: (DirectEmailConfig, String?, Boolean) -> Unit,
    onTestDirectConnection: (DirectEmailConfig, String?) -> Unit,
    onSendTestEmail: (toEmail: String, recipientName: String, eventType: EmailEventType, bypassSandbox: Boolean) -> Unit,
    onComposeAndSendEmail: (
        toEmail: String,
        recipientName: String,
        recipientUid: String?,
        recipientRole: String,
        subject: String,
        body: String,
        categoryLabel: String,
        referenceId: String?,
        queueOnly: Boolean,
        onComplete: (Boolean) -> Unit
    ) -> Unit,
    onDispatchRecord: (EmailOutboxRecord, String?) -> Unit,
    onDispatchPendingQueue: () -> Unit,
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
    var testDialogInitialEvent by remember { mutableStateOf(EmailEventType.WITHDRAWAL_SETTLED) }
    var showComposeDialog by remember { mutableStateOf(false) }

    // Cloud policy editable state synced with Firestore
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

    // Local encrypted direct delivery draft state synced with DataStore
    var directEnabled by remember { mutableStateOf(directEmailConfig.enabled) }
    var directTransport by remember { mutableStateOf(directEmailConfig.transport) }
    var directPresetId by remember { mutableStateOf(directEmailConfig.presetId) }
    var smtpHost by remember { mutableStateOf(directEmailConfig.smtpHost) }
    var smtpPortText by remember { mutableStateOf(directEmailConfig.smtpPort.toString()) }
    var smtpSecurity by remember { mutableStateOf(directEmailConfig.securityMode) }
    var smtpUser by remember { mutableStateOf(directEmailConfig.username.ifBlank { adminEmail }) }
    var apiEndpoint by remember { mutableStateOf(directEmailConfig.apiEndpoint) }
    var autoDispatchLive by remember { mutableStateOf(directEmailConfig.autoDispatchLiveEmails) }
    var secretInput by remember { mutableStateOf("") }
    var secretVisible by remember { mutableStateOf(false) }
    var showGmailGuide by remember { mutableStateOf(false) }

    LaunchedEffect(directEmailConfig) {
        directEnabled = directEmailConfig.enabled
        directTransport = directEmailConfig.transport
        directPresetId = directEmailConfig.presetId
        smtpHost = directEmailConfig.smtpHost
        smtpPortText = directEmailConfig.smtpPort.toString()
        smtpSecurity = directEmailConfig.securityMode
        smtpUser = directEmailConfig.username.ifBlank { adminEmail }
        apiEndpoint = directEmailConfig.apiEndpoint
        autoDispatchLive = directEmailConfig.autoDispatchLiveEmails
    }

    val draftDirectConfig = remember(
        directEnabled,
        directTransport,
        directPresetId,
        smtpHost,
        smtpPortText,
        smtpSecurity,
        smtpUser,
        directEmailConfig.hasSavedSecret,
        secretInput,
        apiEndpoint,
        autoDispatchLive
    ) {
        DirectEmailConfig(
            enabled = directEnabled,
            transport = directTransport,
            presetId = directPresetId,
            smtpHost = smtpHost.trim(),
            smtpPort = smtpPortText.toIntOrNull()?.coerceIn(1, 65535) ?: smtpSecurity.defaultPort,
            securityMode = smtpSecurity,
            username = smtpUser.trim(),
            hasSavedSecret = directEmailConfig.hasSavedSecret || secretInput.isNotBlank(),
            apiEndpoint = apiEndpoint.trim(),
            autoDispatchLiveEmails = autoDispatchLive
        )
    }

    val userEmailByUid = remember(users) {
        users.associate { it.id to it.email }
    }

    val pendingActionCount = remember(outbox) {
        outbox.count {
            it.status == EmailDeliveryStatus.QUEUED.wireValue ||
                it.status == EmailDeliveryStatus.PENDING_RELAY.wireValue
        }
    }
    val sandboxCount = remember(outbox) {
        outbox.count { it.status == EmailDeliveryStatus.SANDBOX_QUEUED.wireValue }
    }
    val sentCount = remember(outbox) {
        outbox.count {
            it.status == EmailDeliveryStatus.SENT.wireValue ||
                it.status == EmailDeliveryStatus.DISPATCHED_VIA_CLIENT.wireValue
        }
    }
    val failedCount = remember(outbox) {
        outbox.count { it.status == EmailDeliveryStatus.FAILED.wireValue }
    }

    val filteredOutbox = remember(outbox, filter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        outbox.filter { rec ->
            val matchesFilter = when (filter) {
                OutboxFilter.ALL -> true
                OutboxFilter.ACTION_NEEDED -> rec.status == EmailDeliveryStatus.QUEUED.wireValue || rec.status == EmailDeliveryStatus.PENDING_RELAY.wireValue
                OutboxFilter.SENT -> rec.status == EmailDeliveryStatus.SENT.wireValue || rec.status == EmailDeliveryStatus.DISPATCHED_VIA_CLIENT.wireValue
                OutboxFilter.FAILED -> rec.status == EmailDeliveryStatus.FAILED.wireValue
                OutboxFilter.SANDBOX -> rec.status == EmailDeliveryStatus.SANDBOX_QUEUED.wireValue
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

    val eventsDirty = remember(enabledEvents, emailSettings.enabledEvents) {
        enabledEvents != emailSettings.enabledEvents.toSet()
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
                                        text = "Email Delivery Studio",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = semantic.onHero,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = when {
                                            !emailSettings.masterEmailEnabled -> "ENGINE PAUSED • Outgoing paused"
                                            directEmailConfig.isReadyForDirectSend && !emailSettings.sandboxHoldMode ->
                                                "LIVE DIRECT SEND • ${directEmailConfig.transport.label}"
                                            directEmailConfig.isReadyForDirectSend ->
                                                "DIRECT READY + SANDBOX HOLD • Manual / Test Send"
                                            emailSettings.sandboxHoldMode ->
                                                "SANDBOX HOLD • Setup Direct SMTP/API to send live"
                                            else ->
                                                "SETUP REQUIRED • Configure Direct SMTP / API"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.goldBright,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Primary Actions Row: Compose + Test
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showComposeDialog = true },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.gold,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_email_compose_button")
                            ) {
                                Icon(Icons.Filled.Create, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Compose Mail", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    testDialogInitialEvent = EmailEventType.WITHDRAWAL_SETTLED
                                    showTestDialog = true
                                },
                                shape = AppDesignTokens.InputShape,
                                border = BorderStroke(1.dp, semantic.goldBright.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.goldBright),
                                modifier = Modifier
                                    .weight(0.8f)
                                    .height(48.dp)
                                    .testTag("admin_email_send_test_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Test Mail", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        // KPI Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EmailKpiTile("Sent", sentCount.toString(), semantic.success, Modifier.weight(1f))
                            EmailKpiTile("Pending", pendingActionCount.toString(), semantic.goldBright, Modifier.weight(1f))
                            EmailKpiTile("Sandbox", sandboxCount.toString(), semantic.onHero, Modifier.weight(1f))
                            EmailKpiTile("Failed", failedCount.toString(), if (failedCount > 0) semantic.error else semantic.onHeroMuted, Modifier.weight(1f))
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
                                    text = "BSA 2023 s.132 Guard: Private chats & legal files stay out of email. Credentials are Keystore-encrypted on your Admin device only.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHeroMuted
                                )
                            }
                        }
                    }
                }
            }

            if (emailBusy) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = semantic.gold,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }

            // Live Feedback Banner
            if (feedback != null) {
                item {
                    val (isOk, msg) = feedback
                    Surface(
                        shape = AppDesignTokens.CardShape,
                        color = if (isOk) semantic.successBg else semantic.errorBg,
                        border = BorderStroke(1.dp, (if (isOk) semantic.success else semantic.error).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isOk) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = if (isOk) semantic.success else semantic.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onClearFeedback) {
                                Icon(Icons.Filled.Close, contentDescription = "Dismiss status message", modifier = Modifier.size(18.dp))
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
                    FilterChip(
                        selected = activeSubTab == EmailAdminSubTab.OUTBOX,
                        onClick = { activeSubTab = EmailAdminSubTab.OUTBOX },
                        label = {
                            Text(
                                text = "Outbox (${outbox.size})",
                                fontWeight = if (activeSubTab == EmailAdminSubTab.OUTBOX) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.MarkEmailUnread, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("admin_email_subtab_outbox")
                    )
                    FilterChip(
                        selected = activeSubTab == EmailAdminSubTab.DELIVERY_SETUP,
                        onClick = { activeSubTab = EmailAdminSubTab.DELIVERY_SETUP },
                        label = {
                            Text(
                                text = if (directEmailConfig.isReadyForDirectSend) "Delivery Setup ✓" else "Delivery Setup •",
                                fontWeight = if (activeSubTab == EmailAdminSubTab.DELIVERY_SETUP) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("admin_email_subtab_settings")
                    )
                    FilterChip(
                        selected = activeSubTab == EmailAdminSubTab.EVENTS,
                        onClick = { activeSubTab = EmailAdminSubTab.EVENTS },
                        label = {
                            Text(
                                text = "Events (${EmailEventType.entries.size})",
                                fontWeight = if (activeSubTab == EmailAdminSubTab.EVENTS) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("admin_email_subtab_events")
                    )
                }
            }

            when (activeSubTab) {
                EmailAdminSubTab.OUTBOX -> {
                    if (!directEmailConfig.isReadyForDirectSend) {
                        item {
                            PremiumSurfaceCard(accentBorder = semantic.warning.copy(alpha = 0.55f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = semantic.warning)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Activate Direct In-App Sending",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Connect Gmail (App Password), custom SMTP, Resend, or Brevo once so every email sends directly from inside the app.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { activeSubTab = EmailAdminSubTab.DELIVERY_SETUP },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Setup")
                                    }
                                }
                            }
                        }
                    } else if (pendingActionCount > 0) {
                        item {
                            PremiumSurfaceCard(accentBorder = semantic.gold.copy(alpha = 0.6f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "$pendingActionCount Queued / Relay Emails Ready",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Automatically resolve user addresses and dispatch all pending emails directly now.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        enabled = !emailBusy,
                                        onClick = onDispatchPendingQueue,
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("admin_email_dispatch_all_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Send All")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search recipient, subject, event, or reference ID...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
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
                                    OutboxFilter.ACTION_NEEDED -> "$pendingActionCount"
                                    OutboxFilter.SENT -> "$sentCount"
                                    OutboxFilter.FAILED -> "$failedCount"
                                    OutboxFilter.SANDBOX -> "$sandboxCount"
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
                                title = "No Emails Match Filter",
                                subtitle = "Compose a direct message above or trigger any payment, payout, dispute, verification, or Case Market notification.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        items(filteredOutbox, key = { it.id }) { record ->
                            val lookupEmail = record.recipientEmail?.takeIf { DirectEmailSender.isValidEmail(it) }
                                ?: record.to.firstOrNull()?.takeIf { DirectEmailSender.isValidEmail(it) }
                                ?: userEmailByUid[record.recipientUid]?.takeIf { DirectEmailSender.isValidEmail(it) }
                            EmailOutboxCard(
                                record = record,
                                resolvedEmailHint = lookupEmail,
                                directReady = directEmailConfig.isReadyForDirectSend,
                                emailBusy = emailBusy,
                                onInspect = { inspectedRecord = record },
                                onSendDirectly = { email ->
                                    if (!directEmailConfig.isReadyForDirectSend) {
                                        activeSubTab = EmailAdminSubTab.DELIVERY_SETUP
                                        onShowMessage("Configure Direct SMTP or Resend/Brevo API first.")
                                    } else if (email.isNullOrBlank()) {
                                        inspectedRecord = record
                                        onShowMessage("Enter recipient email address to dispatch.")
                                    } else {
                                        onDispatchRecord(record, email)
                                    }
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
                                            ""
                                        )
                                    }.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "No email app found on device.")
                                    }
                                }
                            )
                        }
                    }
                }

                EmailAdminSubTab.DELIVERY_SETUP -> {
                    item {
                        PremiumSurfaceCard(accentBorder = semantic.success.copy(alpha = 0.45f)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "100% Free Stack (₹0 / No Billing)",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "All recommended services work with zero credit card and no Blaze upgrade.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PremiumStatusPill(
                                        label = "FREE ONLY",
                                        foreground = semantic.success,
                                        background = semantic.successBg
                                    )
                                }
                                Surface(
                                    shape = AppDesignTokens.InputShape,
                                    color = semantic.cardElevated,
                                    border = BorderStroke(1.dp, semantic.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            "• Brevo HTTPS API — 300 free emails/day (Best, no DNS needed)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "• Gmail Free SMTP (465/587) — Up to 500 free emails/day (App Password)",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "• Resend HTTPS API — 100 free/day (3,000/month with domain)",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "• Firebase Auth + Spark DB + Hosting App Links — Free tier",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "• Manual UPI / Bank Escrow — ₹0 gateway fee (Razorpay optional later)",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "• Skip Firebase Trigger Email Extension (requires Paid Blaze Plan)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.warning,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val brevo = DirectEmailSender.PRESETS.first { it.id == "BREVO_API" }
                                            directEnabled = true
                                            directPresetId = brevo.id
                                            directTransport = brevo.transport
                                            smtpHost = brevo.host
                                            smtpPortText = brevo.port.toString()
                                            smtpSecurity = brevo.securityMode
                                            apiEndpoint = brevo.apiEndpoint
                                            providerLabel = "Brevo Free API (300/day)"
                                        },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_email_apply_free_brevo_btn")
                                    ) {
                                        Text("Use Brevo Free", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val gmail = DirectEmailSender.PRESETS.first { it.id == "GMAIL_SSL" }
                                            directEnabled = true
                                            directPresetId = gmail.id
                                            directTransport = gmail.transport
                                            smtpHost = gmail.host
                                            smtpPortText = gmail.port.toString()
                                            smtpSecurity = gmail.securityMode
                                            providerLabel = "Gmail Free SMTP (500/day)"
                                            if (smtpUser.isBlank()) smtpUser = adminEmail
                                            showGmailGuide = true
                                        },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_email_apply_free_gmail_btn")
                                    ) {
                                        Text("Use Gmail Free", fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                    item {
                        PremiumSurfaceCard(accentBorder = if (directEmailConfig.isReadyForDirectSend) semantic.success.copy(alpha = 0.5f) else semantic.cardBorder) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "1. Direct In-App Delivery Engine",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Send real emails directly from this app without opening Gmail app.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PremiumStatusPill(
                                        label = if (directEmailConfig.isReadyForDirectSend) "READY" else "NOT SET",
                                        foreground = if (directEmailConfig.isReadyForDirectSend) semantic.success else semantic.warning,
                                        background = if (directEmailConfig.isReadyForDirectSend) semantic.successBg else semantic.warningBg
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text("Enable Direct In-App Sending", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "Transmits mail straight via Direct SMTP (TLS/SSL) or HTTPS API.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = directEnabled,
                                        onCheckedChange = { directEnabled = it },
                                        modifier = Modifier.testTag("admin_email_direct_enable_switch")
                                    )
                                }

                                // Quick 1-Tap Provider Presets
                                Text("Quick Provider Presets:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DirectEmailSender.PRESETS.forEach { preset ->
                                        FilterChip(
                                            selected = directPresetId == preset.id,
                                            onClick = {
                                                directEnabled = true
                                                directPresetId = preset.id
                                                directTransport = preset.transport
                                                smtpHost = preset.host
                                                smtpPortText = preset.port.toString()
                                                smtpSecurity = preset.securityMode
                                                if (preset.apiEndpoint.isNotBlank()) {
                                                    apiEndpoint = preset.apiEndpoint
                                                }
                                                providerLabel = preset.title
                                                if (preset.id.startsWith("GMAIL") && smtpUser.isBlank()) {
                                                    smtpUser = adminEmail
                                                }
                                            },
                                            label = { Text(preset.title, maxLines = 1) }
                                        )
                                    }
                                }

                                val activePreset = DirectEmailSender.PRESETS.firstOrNull { it.id == directPresetId }
                                if (activePreset != null) {
                                    Surface(
                                        shape = AppDesignTokens.InputShape,
                                        color = semantic.tealBg,
                                        border = BorderStroke(1.dp, semantic.teal.copy(alpha = 0.3f))
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${activePreset.title} • ${activePreset.subtitle}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = semantic.teal,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (activePreset.id.startsWith("GMAIL")) {
                                                    TextButton(
                                                        onClick = { showGmailGuide = !showGmailGuide },
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    ) {
                                                        Icon(Icons.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(if (showGmailGuide) "Hide Guide" else "App Password Guide")
                                                    }
                                                }
                                            }
                                            Text(
                                                text = activePreset.helperTip,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            AnimatedVisibility(visible = showGmailGuide && activePreset.id.startsWith("GMAIL")) {
                                                Text(
                                                    text = "1. Open Google Account → Security → turn ON 2-Step Verification.\n2. Search 'App passwords' at myaccount.google.com/apppasswords.\n3. Create app named 'Hire Advocate' & copy the 16-letter password.\n4. Enter your Gmail in Username & paste that 16-letter code below (do not use your regular Gmail login password).",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(top = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (directTransport == DirectEmailTransport.DIRECT_SMTP) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = smtpHost,
                                            onValueChange = { smtpHost = it },
                                            label = { Text("SMTP Host") },
                                            placeholder = { Text("smtp.gmail.com") },
                                            singleLine = true,
                                            shape = AppDesignTokens.InputShape,
                                            colors = AppDesignTokens.outlinedTextFieldColors(),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = smtpPortText,
                                            onValueChange = { smtpPortText = it.filter { ch -> ch.isDigit() }.take(5) },
                                            label = { Text("Port") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = AppDesignTokens.InputShape,
                                            colors = AppDesignTokens.outlinedTextFieldColors(),
                                            modifier = Modifier.width(100.dp)
                                        )
                                    }

                                    Text("Encryption / Security:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        SmtpSecurityMode.entries.forEach { sec ->
                                            FilterChip(
                                                selected = smtpSecurity == sec,
                                                onClick = {
                                                    smtpSecurity = sec
                                                    if (smtpPortText == "465" || smtpPortText == "587" || smtpPortText == "25" || smtpPortText.isBlank()) {
                                                        smtpPortText = sec.defaultPort.toString()
                                                    }
                                                },
                                                label = { Text(sec.label) }
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = smtpUser,
                                        onValueChange = { smtpUser = it },
                                        label = { Text("SMTP Username / Mailbox Email") },
                                        placeholder = { Text("youraccount@gmail.com") },
                                        singleLine = true,
                                        shape = AppDesignTokens.InputShape,
                                        colors = AppDesignTokens.outlinedTextFieldColors(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_email_smtp_user_input")
                                    )
                                } else if (directTransport == DirectEmailTransport.RESEND_API || directTransport == DirectEmailTransport.BREVO_API) {
                                    OutlinedTextField(
                                        value = apiEndpoint,
                                        onValueChange = { apiEndpoint = it },
                                        label = { Text("HTTPS API Endpoint") },
                                        singleLine = true,
                                        shape = AppDesignTokens.InputShape,
                                        colors = AppDesignTokens.outlinedTextFieldColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (directTransport != DirectEmailTransport.FIREBASE_EXTENSION) {
                                    OutlinedTextField(
                                        value = secretInput,
                                        onValueChange = { secretInput = it },
                                        label = {
                                            Text(
                                                if (directTransport == DirectEmailTransport.DIRECT_SMTP) {
                                                    if (directEmailConfig.hasSavedSecret) "App Password / SMTP Password (Saved ✓ — enter to replace)"
                                                    else "App Password / SMTP Password"
                                                } else {
                                                    if (directEmailConfig.hasSavedSecret) "API Secret Key (Saved ✓ — enter to replace)"
                                                    else "API Secret Key"
                                                }
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                                        trailingIcon = {
                                            IconButton(onClick = { secretVisible = !secretVisible }) {
                                                Icon(
                                                    imageVector = if (secretVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                    contentDescription = "Toggle credential visibility"
                                                )
                                            }
                                        },
                                        visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        shape = AppDesignTokens.InputShape,
                                        colors = AppDesignTokens.outlinedTextFieldColors(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_email_secret_input")
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text("Auto-Dispatch Admin Triggers Live", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "Automatically send emails directly when Admin settles payouts, approves advocates, or updates grievances (while Sandbox Hold is OFF).",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = autoDispatchLive,
                                            onCheckedChange = { autoDispatchLive = it }
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            enabled = !emailBusy,
                                            onClick = {
                                                onTestDirectConnection(draftDirectConfig, secretInput.takeIf { it.isNotBlank() })
                                            },
                                            shape = AppDesignTokens.InputShape,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("admin_email_verify_conn_button")
                                        ) {
                                            if (emailBusy) {
                                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                            Spacer(Modifier.width(4.dp))
                                            Text("Verify SMTP/API", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Button(
                                            enabled = !emailBusy,
                                            onClick = {
                                                onSaveDirectEmailConfig(
                                                    draftDirectConfig.copy(enabled = true),
                                                    secretInput.takeIf { it.isNotBlank() },
                                                    false
                                                )
                                                secretInput = ""
                                            },
                                            shape = AppDesignTokens.InputShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("admin_email_save_transport_button")
                                        ) {
                                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Save Transport", fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    if (directEmailConfig.hasSavedSecret) {
                                        TextButton(
                                            onClick = {
                                                onSaveDirectEmailConfig(draftDirectConfig.copy(enabled = false), null, true)
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Clear Saved Credential From Device", color = semantic.error)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        PremiumSurfaceCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "2. Sender Identity & Global Policy",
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
                                            "Turn off to pause all outgoing transactional emails platform-wide.",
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
                                            "ON: Holds auto-events in Sandbox Outbox with [SANDBOX TEST] watermark. OFF: Sends live directly when transport is active.",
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
                                    label = { Text("Relay Provider Display Label") },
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
                                    enabled = !emailBusy,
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
                                    Spacer(Modifier.width(8.dp))
                                    Text("Save Email Policy", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                EmailAdminSubTab.EVENTS -> {
                    item {
                        PremiumSurfaceCard(
                            accentBorder = if (eventsDirty) semantic.gold.copy(alpha = 0.7f) else semantic.cardBorder
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${enabledEvents.size} of ${EmailEventType.entries.size} Triggers Active",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (eventsDirty) "Unsaved trigger changes — tap Save." else "Toggle automated platform notification events.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (eventsDirty) semantic.warning else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Button(
                                        enabled = !emailBusy,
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
                                        Spacer(Modifier.width(6.dp))
                                        Text("Save", fontWeight = FontWeight.Bold)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { enabledEvents = EmailEventType.entries.map { it.wireValue }.toSet() },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Text("Enable All", style = MaterialTheme.typography.labelMedium)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            enabledEvents = setOf(
                                                EmailEventType.PAYMENT_FUNDED.wireValue,
                                                EmailEventType.WITHDRAWAL_SETTLED.wireValue,
                                                EmailEventType.WITHDRAWAL_FAILED.wireValue,
                                                EmailEventType.DISPUTE_OPENED_OR_ESCALATED.wireValue,
                                                EmailEventType.SECURITY_ALERT.wireValue
                                            )
                                        },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Text("Critical Only", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }

                    EmailEventCategory.entries.forEach { category ->
                        val eventsInCat = EmailEventType.entries.filter { it.category == category }
                        item(key = "cat_${category.name}") {
                            PremiumSectionHeader(
                                title = "${category.label} (${eventsInCat.size})",
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(eventsInCat, key = { it.wireValue }) { ev ->
                            val isOn = ev.wireValue in enabledEvents
                            PremiumSurfaceCard(
                                accentBorder = if (isOn) semantic.success.copy(alpha = 0.45f) else semantic.cardBorder
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                                label = "To: ${ev.recipientSummary}",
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
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = {
                                                testDialogInitialEvent = ev
                                                showTestDialog = true
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Test This Template", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showComposeDialog) {
        EmailComposeDialog(
            users = users,
            emailSettings = emailSettings,
            directEmailConfig = directEmailConfig,
            emailBusy = emailBusy,
            onDismiss = { showComposeDialog = false },
            onOpenDeliverySetup = { activeSubTab = EmailAdminSubTab.DELIVERY_SETUP },
            onComposeAndSend = onComposeAndSendEmail,
            onShowMessage = onShowMessage
        )
    }

    if (showTestDialog) {
        SendTestEmailDialog(
            adminEmail = adminEmail,
            initialEvent = testDialogInitialEvent,
            emailSettings = emailSettings,
            directEmailConfig = directEmailConfig,
            emailBusy = emailBusy,
            onDismiss = { showTestDialog = false },
            onOpenDeliverySetup = { activeSubTab = EmailAdminSubTab.DELIVERY_SETUP },
            onSendTest = onSendTestEmail
        )
    }

    inspectedRecord?.let { rec ->
        val lookupEmail = rec.recipientEmail?.takeIf { DirectEmailSender.isValidEmail(it) }
            ?: rec.to.firstOrNull()?.takeIf { DirectEmailSender.isValidEmail(it) }
            ?: userEmailByUid[rec.recipientUid]?.takeIf { DirectEmailSender.isValidEmail(it) }
        EmailInspectorDialog(
            record = rec,
            resolvedEmailHint = lookupEmail,
            emailSettings = emailSettings,
            directEmailConfig = directEmailConfig,
            emailBusy = emailBusy,
            onDismiss = { inspectedRecord = null },
            onDirectSend = onDispatchRecord,
            onOpenDeliverySetup = { activeSubTab = EmailAdminSubTab.DELIVERY_SETUP },
            onUpdateRecord = onUpdateRecord,
            onDeleteRecord = onDeleteRecord,
            onShowMessage = onShowMessage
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
    directReady: Boolean,
    emailBusy: Boolean,
    onInspect: () -> Unit,
    onSendDirectly: (String?) -> Unit,
    onOpenMailClient: (String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val status = EmailDeliveryStatus.fromWire(record.status)
    val eventLabel = if (record.eventType == "ADMIN_CUSTOM_NOTICE") {
        "Official Admin Notice"
    } else {
        EmailEventType.fromWire(record.eventType).label
    }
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
                text = "To: ${record.recipientName} (${record.recipientRole}) • ${resolvedEmailHint ?: "Tap to add email"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = eventLabel + (record.referenceId?.let { " • Ref: $it" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )

            if (!record.errorMessage.isNullOrBlank()) {
                Text(
                    text = record.errorMessage.take(140),
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (status != EmailDeliveryStatus.SENT && status != EmailDeliveryStatus.DISPATCHED_VIA_CLIENT) {
                    Button(
                        enabled = !emailBusy,
                        onClick = { onSendDirectly(resolvedEmailHint) },
                        shape = AppDesignTokens.InputShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = when {
                                !directReady -> "Setup & Send"
                                status == EmailDeliveryStatus.FAILED -> "Retry Direct"
                                status == EmailDeliveryStatus.PENDING_RELAY && resolvedEmailHint != null -> "Resolve & Send"
                                else -> "Send Now"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                OutlinedButton(
                    onClick = onInspect,
                    shape = AppDesignTokens.InputShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Preview", style = MaterialTheme.typography.labelMedium)
                }
                if (!resolvedEmailHint.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onOpenMailClient(resolvedEmailHint) },
                        shape = AppDesignTokens.InputShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInNew,
                            contentDescription = "Open in external Mail App",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
