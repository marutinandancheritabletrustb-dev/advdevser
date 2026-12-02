package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Report
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.ChatMessage
import com.example.data.EnquiryStatus
import com.example.data.LegalEnquiry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FileComplaintDialog
import com.example.ui.components.formatShortDate
import com.example.ui.theme.VerifiedGreen
import com.example.viewmodel.UiState

fun resolveDisplayFileName(context: Context, uri: Uri): String {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: uri.lastPathSegment ?: "legal_document.pdf"
    } catch (_: Exception) {
        uri.lastPathSegment ?: "document_attachment"
    }
}

@Composable
fun MessagesListScreen(
    enquiriesState: UiState<List<LegalEnquiry>>,
    currentUserId: String,
    onOpenChat: (LegalEnquiry) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Confidential Legal Conversations",
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = "Protected advocate–client channels linked to your active enquiries.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))

        when (enquiriesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                EmptyStateCard(
                    icon = Icons.Filled.Forum,
                    title = "Unable to load messages",
                    subtitle = enquiriesState.message
                )
            }
            is UiState.Success -> {
                if (enquiriesState.data.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Forum,
                        title = "No conversations yet",
                        subtitle = "Submit a legal enquiry to an advocate to start a confidential 1-to-1 conversation and exchange case documents."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(enquiriesState.data, key = { it.id }) { enquiry ->
                            val counterpart = if (enquiry.clientId == currentUserId) {
                                enquiry.advocateName
                            } else {
                                enquiry.clientName
                            }
                            val status = EnquiryStatus.fromWire(enquiry.status)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenChat(enquiry) }
                                    .testTag("chat_thread_${enquiry.id}"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = counterpart,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = enquiry.subject,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${enquiry.practiceArea} • ${status.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = formatShortDate(enquiry.updatedAt ?: enquiry.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnquiryChatScreen(
    enquiry: LegalEnquiry,
    messagesState: UiState<List<ChatMessage>>,
    currentUserId: String,
    onSendMessage: (body: String, attachmentName: String?, attachmentType: String) -> Unit,
    onMarkRead: (messageId: String) -> Unit,
    onReportUser: (targetUid: String, targetName: String, category: String, desc: String) -> Unit,
    onBlockUser: (targetUid: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var draftText by remember { mutableStateOf("") }
    var pendingAttachmentName by remember { mutableStateOf<String?>(null) }
    var pendingAttachmentType by remember { mutableStateOf("NONE") }
    var showReportDialog by remember { mutableStateOf(false) }

    val counterpartUid = if (enquiry.clientId == currentUserId) enquiry.advocateId else enquiry.clientId
    val counterpartName = if (enquiry.clientId == currentUserId) enquiry.advocateName else enquiry.clientName

    // Zero-permission Android Photo Picker for image sharing (Play Policy compliant)
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingAttachmentName = resolveDisplayFileName(context, uri)
            pendingAttachmentType = "IMAGE"
        }
    }

    // Zero-permission Android SAF Document Picker for PDF sharing
    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingAttachmentName = resolveDisplayFileName(context, uri)
            pendingAttachmentType = "PDF"
        }
    }

    // Mark unread incoming messages as read
    LaunchedEffect(messagesState) {
        val list = (messagesState as? UiState.Success)?.data ?: return@LaunchedEffect
        list.filter { it.senderId != currentUserId && !it.readByRecipient }.forEach { msg ->
            onMarkRead(msg.id)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = counterpartName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = enquiry.subject,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showReportDialog = true }) {
                        Icon(Icons.Filled.Report, contentDescription = "Report user")
                    }
                    IconButton(onClick = { onBlockUser(counterpartUid) }) {
                        Icon(Icons.Filled.Block, contentDescription = "Block user")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Confidential legal communication • Participant access strictly scoped",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (messagesState) {
                    is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    is UiState.Error -> Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center).padding(16.dp)
                    )
                    is UiState.Success -> {
                        if (messagesState.data.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Start your confidential discussion about \"${enquiry.subject}\". Attach PDFs or images safely using the toolbar below.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(messagesState.data, key = { it.id }) { msg ->
                                    val isMe = msg.senderId == currentUserId
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
                                    ) {
                                        Surface(
                                            modifier = Modifier.widthIn(max = 290.dp),
                                            shape = RoundedCornerShape(
                                                topStart = 16.dp,
                                                topEnd = 16.dp,
                                                bottomStart = if (isMe) 16.dp else 4.dp,
                                                bottomEnd = if (isMe) 4.dp else 16.dp
                                            ),
                                            color = if (isMe) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surface,
                                            tonalElevation = 1.dp,
                                            border = if (!isMe) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)) else null
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = "${msg.senderName} (${msg.senderRole})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isMe) MaterialTheme.colorScheme.secondary
                                                    else MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                if (!msg.attachmentName.isNullOrBlank() && msg.attachmentType != "NONE") {
                                                    Surface(
                                                        color = if (isMe) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)
                                                        else MaterialTheme.colorScheme.surfaceVariant,
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.padding(bottom = 6.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Icon(
                                                                imageVector = when (msg.attachmentType) {
                                                                    "PDF" -> Icons.Filled.PictureAsPdf
                                                                    "IMAGE" -> Icons.Filled.Image
                                                                    else -> Icons.Filled.Description
                                                                },
                                                                contentDescription = msg.attachmentType,
                                                                tint = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text(
                                                                text = msg.attachmentName,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = msg.body,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.End,
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = formatShortDate(msg.createdAt),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isMe) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    if (isMe) {
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Icon(
                                                            imageVector = Icons.Filled.DoneAll,
                                                            contentDescription = if (msg.readByRecipient) "Read" else "Sent",
                                                            tint = if (msg.readByRecipient) VerifiedGreen else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.65f),
                                                            modifier = Modifier.size(14.dp)
                                                        )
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
            }

            if (pendingAttachmentName != null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Attached ($pendingAttachmentType): $pendingAttachmentName",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Remove",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.clickable {
                                pendingAttachmentName = null
                                pendingAttachmentType = "NONE"
                            }
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }) {
                        Icon(Icons.Filled.AttachFile, contentDescription = "Attach PDF")
                    }
                    IconButton(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = "Attach Image")
                    }
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        placeholder = { Text("Write a secure message...") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            val textToSend = draftText.trim().ifBlank {
                                if (pendingAttachmentName != null) "Shared document: $pendingAttachmentName" else ""
                            }
                            if (textToSend.isNotBlank()) {
                                onSendMessage(textToSend, pendingAttachmentName, pendingAttachmentType)
                                draftText = ""
                                pendingAttachmentName = null
                                pendingAttachmentType = "NONE"
                            }
                        },
                        modifier = Modifier.testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        FileComplaintDialog(
            targetUserId = counterpartUid,
            targetName = counterpartName,
            defaultCategory = "CONDUCT",
            onSubmit = { cat, desc -> onReportUser(counterpartUid, counterpartName, cat, desc) },
            onDismiss = { showReportDialog = false }
        )
    }
}
