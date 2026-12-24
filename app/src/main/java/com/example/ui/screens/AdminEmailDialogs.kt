package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.DirectEmailConfig
import com.example.core.DirectEmailSender
import com.example.core.EmailNotificationEngine
import com.example.data.EmailDeliveryMode
import com.example.data.EmailDeliveryStatus
import com.example.data.EmailEventType
import com.example.data.EmailOutboxRecord
import com.example.data.EmailSettings
import com.example.data.UserProfile
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors

private enum class EmailPreviewMode(val label: String) {
    VISUAL("Rich Preview"),
    TEXT("Plain Text"),
    SOURCE("HTML Code")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlEmailWebViewPreview(
    html: String,
    modifier: Modifier = Modifier
) {
    val safeHtml = remember(html) {
        html.ifBlank { "<html><body style='font-family:sans-serif;padding:16px;color:#475569;'>No HTML preview available.</body></html>" }
    }
    var rendererUnavailable by remember(safeHtml) { mutableStateOf(false) }

    if (rendererUnavailable) {
        Box(modifier = modifier.padding(16.dp)) {
            Text(
                text = "HTML preview renderer stopped unexpectedly. Reopen the preview to retry.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.loadsImagesAutomatically = false
                isVerticalScrollBarEnabled = true
                setBackgroundColor(android.graphics.Color.WHITE)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true

                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                        runCatching { view.destroy() }
                        rendererUnavailable = true
                        return true
                    }
                }
                loadDataWithBaseURL(null, safeHtml, "text/html", "utf-8", null)
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL(null, safeHtml, "text/html", "utf-8", null)
        },
        onRelease = { webView ->
            runCatching {
                webView.stopLoading()
                webView.destroy()
            }
        }
    )
}

@Composable
fun EmailComposeDialog(
    users: List<UserProfile>,
    emailSettings: EmailSettings,
    directEmailConfig: DirectEmailConfig,
    emailBusy: Boolean,
    onDismiss: () -> Unit,
    onOpenDeliverySetup: () -> Unit,
    onComposeAndSend: (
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
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    val validUsers = remember(users) {
        users.filter { DirectEmailSender.isValidEmail(it.email) }.sortedBy { it.displayName }
    }

    var selectedUser by remember { mutableStateOf<UserProfile?>(null) }
    var toEmail by remember { mutableStateOf("") }
    var recipientName by remember { mutableStateOf("") }
    var recipientRole by remember { mutableStateOf("CLIENT") }
    var categoryLabel by remember { mutableStateOf("Official Admin Notice") }
    var subject by remember { mutableStateOf("") }
    var referenceId by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var showPreview by remember { mutableStateOf(false) }

    val categories = listOf(
        "Official Admin Notice",
        "Escrow & Payout Notice",
        "Bar Council Verification",
        "Grievance & Compliance",
        "Case Market Notice"
    )

    val previewRendered = remember(emailSettings, recipientName, subject, body, categoryLabel, referenceId) {
        EmailNotificationEngine.buildCustomAdminEmail(
            settings = emailSettings,
            recipientName = recipientName.ifBlank { toEmail.substringBefore("@").ifBlank { "Valued User" } },
            subject = subject.ifBlank { "Official Notice from Hire Advocate" },
            bodyParagraphs = body.ifBlank { "Your composed message body will appear here in crisp executive HTML layout." },
            categoryLabel = categoryLabel,
            referenceId = referenceId.takeIf { it.isNotBlank() }
        )
    }

    AlertDialog(
        onDismissRequest = { if (!emailBusy) onDismiss() },
        shape = AppDesignTokens.CardShape,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Compose & Send Email", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (directEmailConfig.isReadyForDirectSend) {
                            "Direct Send: ${directEmailConfig.transport.label}"
                        } else {
                            "Direct SMTP/API not set — configure or use Outbox/Mail App"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (directEmailConfig.isReadyForDirectSend) semantic.success else semantic.warning
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!directEmailConfig.isReadyForDirectSend) {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.warningBg,
                        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Configure Gmail App Password or Resend/Brevo key to send directly in-app.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onOpenDeliverySetup()
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Setup", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (validUsers.isNotEmpty()) {
                    Text(
                        text = "Quick Select Registered User",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        validUsers.take(15).forEach { u ->
                            val isSel = selectedUser?.id == u.id
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedUser = u
                                    toEmail = u.email.trim()
                                    recipientName = u.displayName.trim()
                                    recipientRole = u.role
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(14.dp))
                                },
                                label = {
                                    Text("${u.displayName.take(16)} (${u.role.take(3)})", maxLines = 1)
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = toEmail,
                    onValueChange = {
                        toEmail = it
                        if (selectedUser?.email?.equals(it.trim(), ignoreCase = true) != true) {
                            selectedUser = null
                        }
                    },
                    label = { Text("Recipient Email Address") },
                    placeholder = { Text("client@example.com") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_email_compose_to")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = recipientName,
                        onValueChange = { recipientName = it },
                        label = { Text("Recipient Name") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = referenceId,
                        onValueChange = { referenceId = it },
                        label = { Text("Ref ID (Opt)") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.weight(0.75f)
                    )
                }

                Text("Notice Category:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = categoryLabel == cat,
                            onClick = { categoryLabel = cat },
                            label = { Text(cat, maxLines = 1) }
                        )
                    }
                }

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Email Subject") },
                    placeholder = { Text("Important update regarding your legal matter") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_email_compose_subject")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showPreview) "Live HTML Email Preview" else "Message Body",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FilterChip(
                        selected = showPreview,
                        onClick = { showPreview = !showPreview },
                        label = { Text(if (showPreview) "Edit Message" else "Preview HTML") }
                    )
                }

                if (showPreview) {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                    ) {
                        HtmlEmailWebViewPreview(
                            html = previewRendered.html,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Message Body") },
                        placeholder = { Text("Write clear transactional notice (exclude confidential legal case secrets per BSA s.132)...") },
                        minLines = 4,
                        maxLines = 7,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_email_compose_body")
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!directEmailConfig.isReadyForDirectSend) {
                    OutlinedButton(
                        enabled = !emailBusy,
                        onClick = {
                            if (!DirectEmailSender.isValidEmail(toEmail)) {
                                onShowMessage("Enter a valid recipient email address.")
                                return@OutlinedButton
                            }
                            EmailNotificationEngine.openInDeviceEmailClient(
                                context = context,
                                toEmail = toEmail,
                                subject = previewRendered.subject,
                                plainTextBody = previewRendered.text
                            ).onSuccess {
                                onComposeAndSend(
                                    toEmail,
                                    recipientName,
                                    selectedUser?.id,
                                    recipientRole,
                                    subject.ifBlank { previewRendered.subject },
                                    body.ifBlank { "Sent via external mail app." },
                                    categoryLabel,
                                    referenceId.takeIf { it.isNotBlank() },
                                    true
                                ) { ok -> if (ok) onDismiss() }
                            }.onFailure { err ->
                                onShowMessage(err.localizedMessage ?: "No mail client found.")
                            }
                        },
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mail App")
                    }
                }
                Button(
                    enabled = !emailBusy,
                    shape = AppDesignTokens.InputShape,
                    onClick = {
                        onComposeAndSend(
                            toEmail,
                            recipientName,
                            selectedUser?.id,
                            recipientRole,
                            subject,
                            body,
                            categoryLabel,
                            referenceId.takeIf { it.isNotBlank() },
                            !directEmailConfig.isReadyForDirectSend
                        ) { ok ->
                            if (ok) onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_email_compose_send_button")
                ) {
                    if (emailBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (directEmailConfig.isReadyForDirectSend) "Send Directly" else "Queue Mail",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                enabled = !emailBusy,
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SendTestEmailDialog(
    adminEmail: String,
    initialEvent: EmailEventType = EmailEventType.WITHDRAWAL_SETTLED,
    emailSettings: EmailSettings,
    directEmailConfig: DirectEmailConfig,
    emailBusy: Boolean,
    onDismiss: () -> Unit,
    onOpenDeliverySetup: () -> Unit,
    onSendTest: (toEmail: String, recipientName: String, eventType: EmailEventType, bypassSandbox: Boolean) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var testRecipientEmail by remember { mutableStateOf(adminEmail) }
    var testRecipientName by remember { mutableStateOf("Super Admin QA") }
    var selectedTestEvent by remember(initialEvent) { mutableStateOf(initialEvent) }
    var sendLiveDirectly by remember(directEmailConfig.isReadyForDirectSend) {
        mutableStateOf(directEmailConfig.isReadyForDirectSend)
    }

    AlertDialog(
        onDismissRequest = { if (!emailBusy) onDismiss() },
        shape = AppDesignTokens.CardShape,
        title = {
            Text("Send Test Transactional Email", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = if (directEmailConfig.isReadyForDirectSend) semantic.successBg else semantic.warningBg,
                    border = BorderStroke(
                        1.dp,
                        (if (directEmailConfig.isReadyForDirectSend) semantic.success else semantic.warning).copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (directEmailConfig.isReadyForDirectSend) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (directEmailConfig.isReadyForDirectSend) semantic.success else semantic.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (directEmailConfig.isReadyForDirectSend) {
                                "Direct Engine Active: ${directEmailConfig.transport.label} (${directEmailConfig.smtpHost})"
                            } else {
                                "Direct SMTP/API not configured yet. Configure Gmail/Brevo/Resend to actually deliver test emails to inbox."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (!directEmailConfig.isReadyForDirectSend) {
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    onOpenDeliverySetup()
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Setup", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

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

                if (directEmailConfig.isReadyForDirectSend && emailSettings.sandboxHoldMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Send Live Now (Bypass Sandbox)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Transmit straight to recipient inbox right now.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = sendLiveDirectly,
                            onCheckedChange = { sendLiveDirectly = it }
                        )
                    }
                }

                Text("Event Template:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EmailEventType.entries.forEach { ev ->
                        FilterChip(
                            selected = selectedTestEvent == ev,
                            onClick = { selectedTestEvent = ev },
                            label = { Text(ev.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !emailBusy,
                shape = AppDesignTokens.InputShape,
                onClick = {
                    onSendTest(testRecipientEmail, testRecipientName, selectedTestEvent, sendLiveDirectly)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (directEmailConfig.isReadyForDirectSend && sendLiveDirectly) "Send Live Test" else "Queue Test",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !emailBusy,
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun EmailInspectorDialog(
    record: EmailOutboxRecord,
    resolvedEmailHint: String?,
    emailSettings: EmailSettings,
    directEmailConfig: DirectEmailConfig,
    emailBusy: Boolean,
    onDismiss: () -> Unit,
    onDirectSend: (EmailOutboxRecord, String?) -> Unit,
    onOpenDeliverySetup: () -> Unit,
    onUpdateRecord: (EmailOutboxRecord, EmailDeliveryStatus, String?, EmailDeliveryMode?, String?) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    var previewMode by remember(record.id) { mutableStateOf(EmailPreviewMode.VISUAL) }
    var manualEmailInput by remember(record.id) { mutableStateOf(resolvedEmailHint.orEmpty()) }

    AlertDialog(
        onDismissRequest = { if (!emailBusy) onDismiss() },
        shape = AppDesignTokens.CardShape,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (record.eventType == "ADMIN_CUSTOM_NOTICE") "Official Admin Notice" else EmailEventType.fromWire(record.eventType).label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "ID: ${record.id} • ${formatTimestamp(record.createdAt)}",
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
                Text(
                    text = record.messageSubject,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Recipient: ${record.recipientName} (${record.recipientRole})",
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
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EmailPreviewMode.entries.forEach { mode ->
                        FilterChip(
                            selected = previewMode == mode,
                            onClick = { previewMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
                when (previewMode) {
                    EmailPreviewMode.VISUAL -> {
                        Surface(
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                        ) {
                            HtmlEmailWebViewPreview(
                                html = record.messageHtml,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    EmailPreviewMode.TEXT -> {
                        Surface(
                            shape = AppDesignTokens.InputShape,
                            color = semantic.cardElevated,
                            border = BorderStroke(1.dp, semantic.cardBorder)
                        ) {
                            Text(
                                text = record.messageText.ifBlank { record.summaryPreview.orEmpty() },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    EmailPreviewMode.SOURCE -> {
                        Surface(
                            shape = AppDesignTokens.InputShape,
                            color = semantic.cardElevated,
                            border = BorderStroke(1.dp, semantic.cardBorder)
                        ) {
                            Text(
                                text = record.messageHtml.ifBlank { "No HTML content." },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = MonoFontFamily,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                if (!record.errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.errorBg,
                        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Delivery Error: ${record.errorMessage}",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.error,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Direct In-App Send CTA
                Button(
                    enabled = !emailBusy,
                    shape = AppDesignTokens.InputShape,
                    onClick = {
                        val targetEmail = manualEmailInput.trim()
                        if (!DirectEmailSender.isValidEmail(targetEmail)) {
                            onShowMessage("Enter a valid recipient email first.")
                            return@Button
                        }
                        if (!directEmailConfig.isReadyForDirectSend) {
                            onDismiss()
                            onOpenDeliverySetup()
                            onShowMessage("Configure Direct SMTP or Resend/Brevo API in Delivery Setup first.")
                            return@Button
                        }
                        onDirectSend(record, targetEmail)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = if (directEmailConfig.isReadyForDirectSend) Icons.AutoMirrored.Filled.Send else Icons.Filled.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (directEmailConfig.isReadyForDirectSend) {
                            if (record.status == EmailDeliveryStatus.FAILED.wireValue) "Retry Direct Send Now" else "Send Directly In-App"
                        } else {
                            "Configure Direct SMTP / API to Send"
                        },
                        fontWeight = FontWeight.Bold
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
                            if (!DirectEmailSender.isValidEmail(targetEmail)) {
                                onShowMessage("Enter a valid recipient email first.")
                            } else {
                                EmailNotificationEngine.openInDeviceEmailClient(
                                    context = context,
                                    toEmail = targetEmail,
                                    subject = record.messageSubject,
                                    plainTextBody = record.messageText
                                ).onSuccess {
                                    onUpdateRecord(
                                        record,
                                        EmailDeliveryStatus.DISPATCHED_VIA_CLIENT,
                                        targetEmail,
                                        EmailDeliveryMode.ADMIN_MANUAL_CLIENT,
                                        ""
                                    )
                                    onDismiss()
                                }.onFailure { err ->
                                    onShowMessage(err.localizedMessage ?: "No mail client available.")
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mail App")
                    }
                    OutlinedButton(
                        shape = AppDesignTokens.InputShape,
                        onClick = {
                            val nextSt = if (emailSettings.sandboxHoldMode) {
                                EmailDeliveryStatus.SANDBOX_QUEUED
                            } else {
                                EmailDeliveryStatus.QUEUED
                            }
                            onUpdateRecord(
                                record,
                                nextSt,
                                manualEmailInput.trim().takeIf { DirectEmailSender.isValidEmail(it) },
                                null,
                                ""
                            )
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Re-Queue")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onUpdateRecord(
                        record,
                        EmailDeliveryStatus.SENT,
                        manualEmailInput.trim().takeIf { DirectEmailSender.isValidEmail(it) },
                        null,
                        ""
                    )
                    onDismiss()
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
                        onDeleteRecord(record.id)
                        onDismiss()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = semantic.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete", color = semantic.error)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close")
                }
            }
        }
    )
}
