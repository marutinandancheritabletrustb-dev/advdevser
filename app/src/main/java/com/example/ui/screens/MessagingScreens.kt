package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DocumentAttachmentHelper
import com.example.core.EncodedAttachment
import com.example.data.ChatMessage
import com.example.data.EnquiryStatus
import com.example.data.LegalEnquiry
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.DocumentPreviewDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FileComplaintDialog
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatShortDate
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState
import kotlinx.coroutines.launch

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
    val semantic = MaterialTheme.appColors
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth)
                .padding(horizontal = AppSpacing.md)
        ) {
            Spacer(modifier = Modifier.height(AppSpacing.sm))
            PremiumSectionHeader(
                title = "Confidential Legal Conversations",
                subtitle = "Protected advocate–client channels with document viewing, PDFs, images & block safety."
            )
            Spacer(modifier = Modifier.height(AppSpacing.sm))

            when (enquiriesState) {
                is UiState.Loading -> {
                    PremiumShimmerLoadingList(itemCount = 4)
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
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140,
                            title = "No conversations yet",
                            subtitle = "Submit a legal enquiry to an advocate to start a confidential 1-to-1 conversation and exchange case documents."
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(enquiriesState.data, key = { it.id }) { enquiry ->
                                val isClient = enquiry.clientId == currentUserId
                                val counterpartName = if (isClient) enquiry.advocateName else enquiry.clientName
                                val counterpartPhoto = if (isClient) enquiry.advocatePhotoUrl else enquiry.clientPhotoUrl
                                val status = EnquiryStatus.fromWire(enquiry.status)
                                val isBlocked = enquiry.blockedByUids.isNotEmpty()
                                PremiumSurfaceCard(
                                    modifier = Modifier
                                        .clickable { onOpenChat(enquiry) }
                                        .testTag("chat_thread_${enquiry.id}"),
                                    accentBorder = if (isBlocked) semantic.error.copy(alpha = 0.55f) else null,
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatar(
                                            name = counterpartName,
                                            photoUrl = counterpartPhoto,
                                            sizeDp = 48,
                                            showGoldRing = isClient
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = counterpartName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (isBlocked) {
                                                    PremiumStatusPill(
                                                        label = "BLOCKED",
                                                        foreground = semantic.error,
                                                        background = semantic.errorBg
                                                    )
                                                } else if (status.terminal()) {
                                                    PremiumStatusPill(
                                                        label = if (status == EnquiryStatus.COMPLETED) "COMPLETED" else "ARCHIVED",
                                                        foreground = semantic.onGoldBg,
                                                        background = semantic.goldBg
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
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
                                                color = semantic.gold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnquiryChatScreen(
    enquiry: LegalEnquiry,
    messagesState: UiState<List<ChatMessage>>,
    currentUserId: String,
    onSendMessage: (body: String, attachment: EncodedAttachment?) -> Unit,
    onMarkRead: (messageId: String) -> Unit,
    onReportUser: (targetUid: String, targetName: String, category: String, desc: String) -> Unit,
    onBlockOrUnblockUser: (targetUid: String, targetName: String, block: Boolean) -> Unit,
    onOpenWorkspace: (() -> Unit)? = null,
    onShowToast: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var draftText by remember { mutableStateOf("") }
    var pendingAttachment by remember { mutableStateOf<EncodedAttachment?>(null) }
    var isEncodingAttachment by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showBlockConfirmDialog by remember { mutableStateOf(false) }
    var viewingMessage by remember { mutableStateOf<ChatMessage?>(null) }

    val isClient = enquiry.clientId == currentUserId
    val counterpartUid = if (isClient) enquiry.advocateId else enquiry.clientId
    val counterpartName = if (isClient) enquiry.advocateName else enquiry.clientName
    val counterpartPhoto = if (isClient) enquiry.advocatePhotoUrl else enquiry.clientPhotoUrl

    val blockedByMe = currentUserId in enquiry.blockedByUids
    val blockedByOther = enquiry.blockedByUids.any { it != currentUserId }
    val threadIsBlocked = enquiry.blockedByUids.isNotEmpty()
    val matterStatus = EnquiryStatus.fromWire(enquiry.status)
    val isMatterClosed = matterStatus.terminal()

    fun handlePickedUri(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            isEncodingAttachment = true
            DocumentAttachmentHelper.encodePickedFile(context, uri)
                .onSuccess { encoded ->
                    pendingAttachment = encoded
                    isEncodingAttachment = false
                }
                .onFailure { err ->
                    isEncodingAttachment = false
                    onShowToast(err.localizedMessage ?: "Could not attach selected file.")
                }
        }
    }

    // Zero-permission Android Photo Picker for image sharing (Play Policy compliant)
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> handlePickedUri(uri) }

    // Zero-permission Android SAF Document Picker for PDF / Word / any case file
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> handlePickedUri(uri) }

    val messagesList = (messagesState as? UiState.Success)?.data.orEmpty()

    // Mark unread incoming messages as read
    LaunchedEffect(messagesList.size) {
        messagesList.filter { it.senderId != currentUserId && !it.readByRecipient }.forEach { msg ->
            onMarkRead(msg.id)
        }
        if (messagesList.isNotEmpty()) {
            listState.animateScrollToItem(messagesList.lastIndex)
        }
    }

    val semantic = MaterialTheme.appColors
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UserAvatar(
                                name = counterpartName,
                                photoUrl = counterpartPhoto,
                                sizeDp = 38,
                                showGoldRing = isClient
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = counterpartName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onHero,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = enquiry.subject,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.goldBright,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = semantic.onHero
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showReportDialog = true },
                            modifier = Modifier.testTag("chat_report_button")
                        ) {
                            Icon(
                                Icons.Filled.Report,
                                contentDescription = "Report user",
                                tint = semantic.onHero
                            )
                        }
                        if (!isMatterClosed) {
                            IconButton(
                                onClick = { showBlockConfirmDialog = true },
                                modifier = Modifier.testTag("chat_block_button")
                            ) {
                                Icon(
                                    imageVector = if (blockedByMe) Icons.Filled.CheckCircle else Icons.Filled.Block,
                                    contentDescription = if (blockedByMe) "Unblock user" else "Block user",
                                    tint = if (blockedByMe) semantic.success else semantic.error
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = semantic.heroMid,
                        titleContentColor = semantic.onHero,
                        navigationIconContentColor = semantic.onHero,
                        actionIconContentColor = semantic.onHero
                    )
                )
                HorizontalDivider(
                    thickness = 1.dp,
                    color = semantic.gold.copy(alpha = 0.35f)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth)
                .imePadding()
        ) {
            // Case context banner + Workspace & Case Docs shortcut
            Surface(
                color = semantic.cardElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = semantic.gold,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${enquiry.practiceArea} • ${matterStatus.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (onOpenWorkspace != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            AssistChip(
                                onClick = onOpenWorkspace,
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.WorkOutline,
                                        contentDescription = null,
                                        tint = semantic.gold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        "Workspace & Docs",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                modifier = Modifier.testTag("chat_open_workspace_chip")
                            )
                        }
                    }
                    HorizontalDivider(color = semantic.cardBorder)
                }
            }

            // Messages Stream
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (messagesState) {
                    is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 4)
                    is UiState.Error -> Text(
                        text = messagesState.message,
                        color = semantic.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                    )
                    is UiState.Success -> {
                        if (messagesList.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyStateCard(
                                    icon = Icons.Filled.Forum,
                                    illustrationRes = R.drawable.img_empty_chambers_1797421712140,
                                    title = "Confidential Channel Ready",
                                    subtitle = "Start your discussion about \"${enquiry.subject}\". Attach PDFs, case photos, or legal drafts safely using the toolbar below."
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(messagesList, key = { it.id }) { msg ->
                                    val isMe = msg.senderId == currentUserId
                                    val msgPhoto = msg.senderPhotoUrl ?: if (msg.senderId == enquiry.clientId) enquiry.clientPhotoUrl else enquiry.advocatePhotoUrl
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        if (!isMe) {
                                            UserAvatar(
                                                name = msg.senderName,
                                                photoUrl = msgPhoto,
                                                sizeDp = 30
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }

                                        Surface(
                                            modifier = Modifier.widthIn(max = 292.dp),
                                            shape = RoundedCornerShape(
                                                topStart = 18.dp,
                                                topEnd = 18.dp,
                                                bottomStart = if (isMe) 18.dp else 4.dp,
                                                bottomEnd = if (isMe) 4.dp else 18.dp
                                            ),
                                            color = if (isMe) semantic.heroMid else semantic.cardSurface,
                                            tonalElevation = if (semantic.isDark) 0.dp else 1.dp,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isMe) semantic.gold.copy(alpha = 0.4f) else semantic.cardBorder
                                            )
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = "${msg.senderName} (${msg.senderRole})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isMe) semantic.goldBright
                                                    else MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))

                                                // Real viewable/openable attachment preview
                                                if (!msg.attachmentName.isNullOrBlank() && msg.attachmentType != "NONE") {
                                                    ChatAttachmentBubbleCard(
                                                        msg = msg,
                                                        isMe = isMe,
                                                        onClick = { viewingMessage = msg }
                                                    )
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                }

                                                Text(
                                                    text = msg.body,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isMe) semantic.onHero else MaterialTheme.colorScheme.onSurface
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
                                                        color = if (isMe) semantic.onHeroMuted
                                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    if (isMe) {
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Icon(
                                                            imageVector = Icons.Filled.DoneAll,
                                                            contentDescription = if (msg.readByRecipient) "Read" else "Sent",
                                                            tint = if (msg.readByRecipient) semantic.success else semantic.onHeroMuted,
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

            // Attachment preview chip before sending (disabled once work is completed/closed)
            if (!isMatterClosed && isEncodingAttachment) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Preparing & compressing document for secure transfer...",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            } else if (!isMatterClosed && pendingAttachment != null) {
                val att = pendingAttachment!!
                val previewBmp = remember(att.base64Data, att.attachmentType) {
                    if (att.attachmentType == "IMAGE") DocumentAttachmentHelper.decodeBase64ToBitmap(att.base64Data) else null
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (previewBmp != null) {
                            Image(
                                bitmap = previewBmp.asImageBitmap(),
                                contentDescription = att.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Icon(
                                imageVector = if (att.attachmentType == "PDF") Icons.Filled.PictureAsPdf else Icons.Filled.Description,
                                contentDescription = att.attachmentType,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = att.fileName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${att.attachmentType} • ${DocumentAttachmentHelper.formatFileSize(att.sizeBytes)} • Ready to send",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        IconButton(onClick = { pendingAttachment = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove attachment")
                        }
                    }
                }
            }

            // Bottom Composer OR Archived Read-Only Banner OR Blocked Safety Banner
            if (isMatterClosed) {
                Surface(
                    color = semantic.cardElevated,
                    border = BorderStroke(1.dp, semantic.goldBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_archived_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = semantic.goldBg,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Chat Archived",
                                    tint = semantic.onGoldBg,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Work ${matterStatus.label} • Chat Disabled (Read-Only Archive)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "New messages and attachments are locked after work completion. Past messages and shared files remain permanently viewable.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (threadIsBlocked) {
                Surface(
                    color = semantic.errorBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_blocked_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = "Blocked",
                                tint = semantic.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when {
                                    blockedByMe -> "You blocked $counterpartName on this conversation. Messaging is disabled."
                                    blockedByOther -> "Messaging is currently disabled by the other participant."
                                    else -> "This conversation is currently blocked."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.error,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        if (blockedByMe) {
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { showBlockConfirmDialog = true },
                                border = BorderStroke(1.dp, semantic.error),
                                modifier = Modifier.testTag("chat_unblock_banner_button")
                            ) {
                                Text("Unblock", color = semantic.error, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = semantic.cardElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        HorizontalDivider(color = semantic.cardBorder)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                IconButton(
                                    onClick = { showAttachMenu = true },
                                    enabled = !isEncodingAttachment,
                                    modifier = Modifier.testTag("chat_attach_menu_button")
                                ) {
                                    Icon(Icons.Filled.AttachFile, contentDescription = "Attach document or PDF")
                                }
                                DropdownMenu(
                                    expanded = showAttachMenu,
                                    onDismissRequest = { showAttachMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Attach PDF Document") },
                                        leadingIcon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                                        onClick = {
                                            showAttachMenu = false
                                            documentPicker.launch(arrayOf("application/pdf"))
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Attach Image / Photo") },
                                        leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                                        onClick = {
                                            showAttachMenu = false
                                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Attach Other File (DOC, TXT...)") },
                                        leadingIcon = { Icon(Icons.Filled.FolderOpen, contentDescription = null) },
                                        onClick = {
                                            showAttachMenu = false
                                            documentPicker.launch(arrayOf("*/*"))
                                        }
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = !isEncodingAttachment,
                                modifier = Modifier.testTag("chat_attach_image_button")
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = "Attach Image")
                            }
                            OutlinedTextField(
                                value = draftText,
                                onValueChange = { draftText = it },
                                placeholder = { Text("Write a secure message...") },
                                singleLine = false,
                                maxLines = 3,
                                shape = AppDesignTokens.InputShape,
                                colors = AppDesignTokens.outlinedTextFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_message_input")
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(
                                onClick = {
                                    val att = pendingAttachment
                                    val textToSend = draftText.trim().ifBlank {
                                        if (att != null) "Shared document: ${att.fileName}" else ""
                                    }
                                    if (textToSend.isNotBlank()) {
                                        onSendMessage(textToSend, att)
                                        draftText = ""
                                        pendingAttachment = null
                                    }
                                },
                                enabled = !isEncodingAttachment && (draftText.isNotBlank() || pendingAttachment != null),
                                modifier = Modifier.testTag("chat_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send message",
                                    tint = if (draftText.isNotBlank() || pendingAttachment != null) semantic.gold else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }

    // In-App Document & Image Viewer Dialog
    viewingMessage?.let { msg ->
        DocumentPreviewDialog(
            fileName = msg.attachmentName ?: "Attachment",
            fileType = msg.attachmentType,
            mimeType = msg.attachmentMimeType,
            base64Data = msg.attachmentData,
            sizeBytes = msg.attachmentSizeBytes,
            onDismiss = { viewingMessage = null }
        )
    }

    // Block / Unblock Confirmation Dialog
    if (showBlockConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showBlockConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = if (blockedByMe) Icons.Filled.CheckCircle else Icons.Filled.Block,
                    contentDescription = null,
                    tint = if (blockedByMe) semantic.success else semantic.error
                )
            },
            title = {
                Text(if (blockedByMe) "Unblock $counterpartName?" else "Block $counterpartName?")
            },
            text = {
                Text(
                    if (blockedByMe) {
                        "Unblocking will lift your restriction on \"$counterpartName\" and re-enable confidential messaging for this legal enquiry."
                    } else {
                        "Are you sure you want to block \"$counterpartName\"? Both parties will immediately be prevented from sending messages in this conversation until you unblock them. This action is logged in the security audit trail."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirmDialog = false
                        onBlockOrUnblockUser(counterpartUid, counterpartName, !blockedByMe)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (blockedByMe) semantic.success else semantic.error
                    ),
                    modifier = Modifier.testTag("confirm_block_toggle_button")
                ) {
                    Text(if (blockedByMe) "Yes, Unblock" else "Yes, Block User")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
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

@Composable
private fun ChatAttachmentBubbleCard(
    msg: ChatMessage,
    isMe: Boolean,
    onClick: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val thumbBitmap = remember(msg.attachmentData, msg.attachmentType) {
        if (msg.attachmentType == "IMAGE" && !msg.attachmentData.isNullOrBlank()) {
            DocumentAttachmentHelper.decodeBase64ToBitmap(msg.attachmentData)
        } else null
    }
    val sizeText = DocumentAttachmentHelper.formatFileSize(msg.attachmentSizeBytes)
    val hasPayload = !msg.attachmentData.isNullOrBlank()

    Surface(
        color = if (isMe) semantic.onHero.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (isMe) semantic.gold.copy(alpha = 0.45f) else semantic.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("chat_attachment_${msg.id}")
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap.asImageBitmap(),
                    contentDescription = msg.attachmentName ?: "Attached image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when (msg.attachmentType) {
                        "PDF" -> Icons.Filled.PictureAsPdf
                        "IMAGE" -> Icons.Filled.Image
                        else -> Icons.Filled.Description
                    },
                    contentDescription = msg.attachmentType,
                    tint = if (isMe) semantic.goldBright else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = msg.attachmentName ?: "Attachment",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isMe) semantic.onHero else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(msg.attachmentType)
                            if (sizeText.isNotBlank()) append(" • $sizeText")
                            append(if (hasPayload) " • Tap to open" else " • Metadata only")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isMe) semantic.onHeroMuted
                        else MaterialTheme.colorScheme.primary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Open document",
                    tint = if (isMe) semantic.goldBright else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
