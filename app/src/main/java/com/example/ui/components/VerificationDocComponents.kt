package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DocumentAttachmentHelper
import com.example.core.EncodedAttachment
import com.example.data.AdvocateProfile
import com.example.data.UserProfile
import com.example.data.VERIFICATION_DOC_TYPE_OPTIONS
import com.example.data.VERIFICATION_REVISION_REASON_OPTIONS
import com.example.data.VerificationDocument
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import kotlinx.coroutines.launch

fun formatVerificationFileSize(sizeBytes: Long?): String {
    if (sizeBytes == null || sizeBytes <= 0L) return ""
    return if (sizeBytes < 1024L) "$sizeBytes B"
    else "${(sizeBytes / 1024L).coerceAtLeast(1L)} KB"
}

fun resolveAdvocateContactEmail(advocate: AdvocateProfile, linkedUser: UserProfile?): String? {
    val userEmail = linkedUser?.email?.trim()?.takeIf { it.contains("@") && it.contains(".") }
    if (userEmail != null) return userEmail
    val contact = advocate.professionalContact?.trim() ?: return null
    val token = contact.split(" ", ",", ";", "\n", "|")
        .firstOrNull { it.contains("@") && it.contains(".") }
        ?.trim()
    return token?.takeIf { it.length >= 5 }
}

fun launchRevisionEmailDraft(
    context: Context,
    email: String,
    advocateName: String,
    documentTitle: String,
    reasons: List<String>,
    customNote: String?
) {
    val subject = "Action Needed: Please Re-upload $documentTitle"
    val bullets = if (reasons.isNotEmpty()) {
        reasons.joinToString("\n") { "• $it" }
    } else {
        "• Please upload a clearer copy of your document"
    }
    val extra = customNote?.trim()?.takeIf { it.isNotBlank() }?.let { "\nAdditional note:\n$it\n" } ?: ""
    val body = "Hello $advocateName,\n\n" +
        "We reviewed your uploaded document \"$documentTitle\" for Bar Council verification and need a small update before approval:\n\n" +
        "$bullets\n$extra\n" +
        "Please open the Hire Advocate app, go to your Advocate Dashboard, and tap \"Re-upload\" to submit a clear photo or PDF.\n\n" +
        "Thank you,\nHire Advocate Verification Team"

    runCatching {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Send Revision Email"))
    }.onFailure {
        Toast.makeText(context, "No email app found on this device. In-app alert was sent.", Toast.LENGTH_LONG).show()
    }
}

@Composable
fun AdvocateVerificationDocCard(
    doc: VerificationDocument,
    onView: () -> Unit,
    onEdit: () -> Unit,
    onWithdraw: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val (fg, bg) = when (doc.reviewStatus.uppercase()) {
        "APPROVED", "VERIFIED" -> semantic.success to semantic.successBg
        "REVISION_REQUESTED" -> semantic.warning to semantic.warningBg
        "REJECTED" -> semantic.error to semantic.errorBg
        else -> semantic.info to semantic.infoBg
    }
    val isImage = doc.resolvedAttachmentType == "IMAGE"
    val sizeLabel = formatVerificationFileSize(doc.fileSizeBytes)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("adv_verif_doc_card_${doc.id}"),
        shape = AppDesignTokens.InputShape,
        color = semantic.cardElevated,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                doc.isRevisionRequested -> semantic.warning.copy(alpha = 0.65f)
                doc.isApproved -> semantic.success.copy(alpha = 0.55f)
                doc.isRejected -> semantic.error.copy(alpha = 0.55f)
                else -> semantic.cardBorder
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isImage) Icons.Filled.Image else Icons.Filled.PictureAsPdf,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.documentTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(
                            doc.documentTypeLabel,
                            if (isImage) "Image" else "PDF",
                            sizeLabel.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                PremiumStatusPill(label = doc.statusDisplayLabel, foreground = fg, background = bg)
            }

            if (!doc.enrollmentReference.isNullOrBlank()) {
                Text(
                    text = "Enrollment No: ${doc.enrollmentReference}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Revision / Rejection feedback banner
            AnimatedVisibility(visible = (doc.isRevisionRequested || doc.isRejected) && (doc.revisionReasons.isNotEmpty() || !doc.reviewerNote.isNullOrBlank())) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (doc.isRejected) semantic.errorBg else semantic.warningBg,
                    border = BorderStroke(
                        0.8.dp,
                        if (doc.isRejected) semantic.error.copy(alpha = 0.4f) else semantic.warning.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (doc.isRejected) semantic.error else semantic.warning,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (doc.isRejected) "Verification Issue" else "Admin Requested an Update",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (doc.isRejected) semantic.error else semantic.warning
                            )
                        }
                        if (doc.revisionReasons.isNotEmpty()) {
                            Text(
                                text = doc.revisionReasons.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (doc.isRejected) semantic.error else semantic.warning
                            )
                        }
                        if (!doc.reviewerNote.isNullOrBlank()) {
                            Text(
                                text = doc.reviewerNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Legacy file warning if no binary payload was stored previously
            if (!doc.hasFileContent && doc.canAdvocateModify) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = semantic.goldBg.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No file preview saved yet. Tap Edit to attach a clear photo or PDF.",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.onGoldBg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (doc.isApproved) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Locked",
                            tint = semantic.success,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Verified & locked by Admin",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.success,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    OutlinedButton(
                        onClick = onView,
                        shape = AppDesignTokens.InputShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("adv_doc_view_${doc.id}")
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("View")
                    }
                }
            } else {
                HorizontalDivider(color = semantic.cardBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onView,
                        shape = AppDesignTokens.InputShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("adv_doc_view_${doc.id}")
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("View", maxLines = 1)
                    }
                    Button(
                        onClick = onEdit,
                        shape = AppDesignTokens.InputShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = if (doc.isRevisionRequested) {
                            ButtonDefaults.buttonColors(containerColor = semantic.warning, contentColor = Color.White)
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        modifier = Modifier
                            .weight(1.15f)
                            .height(48.dp)
                            .testTag("adv_doc_edit_${doc.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (doc.isRevisionRequested) "Re-upload" else "Edit", maxLines = 1, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onWithdraw,
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("adv_doc_withdraw_${doc.id}")
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Withdraw document",
                            tint = semantic.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerificationDocUploadOrEditDialog(
    existingDoc: VerificationDocument?,
    defaultEnrollmentNumber: String,
    onSave: (title: String, docType: String, enrollmentRef: String, attachment: EncodedAttachment?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = MaterialTheme.appColors
    val fieldColors = AppDesignTokens.outlinedTextFieldColors()
    val isEdit = existingDoc != null

    var title by remember(existingDoc?.id) {
        mutableStateOf(existingDoc?.documentTitle ?: "Bar Council Enrollment Certificate")
    }
    var docType by remember(existingDoc?.id) {
        mutableStateOf(existingDoc?.documentType ?: "ENROLLMENT_CERTIFICATE")
    }
    var enrollmentRef by remember(existingDoc?.id, defaultEnrollmentNumber) {
        mutableStateOf(existingDoc?.enrollmentReference ?: defaultEnrollmentNumber)
    }
    var pickedAttachment by remember(existingDoc?.id) { mutableStateOf<EncodedAttachment?>(null) }
    var processing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                processing = true
                errorMsg = null
                DocumentAttachmentHelper.encodePickedFile(context, uri)
                    .onSuccess { encoded ->
                        if (encoded.attachmentType !in setOf("IMAGE", "PDF")) {
                            errorMsg = "Please select a JPG/PNG image or a PDF file."
                        } else {
                            pickedAttachment = encoded
                        }
                        processing = false
                    }
                    .onFailure { err ->
                        errorMsg = err.localizedMessage ?: "Could not read selected file."
                        processing = false
                    }
            }
        }
    }

    val previewBitmap = remember(pickedAttachment?.base64Data, pickedAttachment?.attachmentType) {
        if (pickedAttachment?.attachmentType == "IMAGE") {
            DocumentAttachmentHelper.decodeBase64ToBitmap(pickedAttachment?.base64Data)
        } else null
    }

    val canSubmit = !processing &&
        title.trim().length >= 2 &&
        (isEdit || pickedAttachment != null)

    AlertDialog(
        onDismissRequest = { if (!processing) onDismiss() },
        shape = AppDesignTokens.CardShape,
        title = {
            Text(
                text = when {
                    existingDoc?.isRevisionRequested == true -> "Re-upload Certificate"
                    isEdit -> "Edit Certificate"
                    else -> "Upload Certificate"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Attach a clear photo (JPG/PNG) or PDF up to 480 KB so Admin can verify your enrollment number easily.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // File Picker Preview Card
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.cardElevated,
                    border = BorderStroke(1.dp, if (pickedAttachment != null) semantic.success.copy(alpha = 0.6f) else semantic.goldBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !processing) { filePicker.launch(arrayOf("application/pdf", "image/*")) }
                        .testTag("verif_doc_pick_file_area")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when {
                            processing -> {
                                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                                Text("Preparing file securely...", style = MaterialTheme.typography.labelSmall)
                            }
                            previewBitmap != null -> {
                                Image(
                                    bitmap = previewBitmap.asImageBitmap(),
                                    contentDescription = "Selected certificate preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Text(
                                    text = "${pickedAttachment?.fileName} • ${formatVerificationFileSize(pickedAttachment?.sizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.success,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            pickedAttachment != null -> {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, tint = semantic.success, modifier = Modifier.size(34.dp))
                                Text(
                                    text = "${pickedAttachment?.fileName} • ${formatVerificationFileSize(pickedAttachment?.sizeBytes)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semantic.success,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            isEdit && existingDoc != null -> {
                                Icon(
                                    imageVector = if (existingDoc.resolvedAttachmentType == "IMAGE") Icons.Filled.Image else Icons.Filled.PictureAsPdf,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "Current: ${existingDoc.fileName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Tap to replace with a new photo or PDF",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            else -> {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, tint = semantic.gold, modifier = Modifier.size(32.dp))
                                Text(
                                    text = "Tap to choose Photo or PDF",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "JPG, PNG or PDF (max 480 KB)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.errorBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMsg ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.error,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text("Document Type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VERIFICATION_DOC_TYPE_OPTIONS.forEach { (code, label) ->
                        FilterChip(
                            selected = docType == code,
                            onClick = { docType = code },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("Document Title *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = enrollmentRef,
                    onValueChange = { enrollmentRef = it.take(80) },
                    label = { Text("Enrollment Number (Optional)") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title.trim(), docType, enrollmentRef.trim(), pickedAttachment)
                },
                enabled = canSubmit,
                shape = AppDesignTokens.InputShape,
                modifier = Modifier.height(48.dp).testTag("verif_doc_submit_btn")
            ) {
                Text(
                    text = when {
                        existingDoc?.isRevisionRequested == true -> "Resubmit"
                        isEdit -> "Save Changes"
                        else -> "Submit"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !processing,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun WithdrawVerificationDocDialog(
    doc: VerificationDocument,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        icon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = semantic.error) },
        title = { Text("Withdraw Document?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = "Remove \"${doc.documentTitle}\" (${doc.fileName}) from review? You can upload a new copy anytime before approval.",
                style = MaterialTheme.typography.bodySmall
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.error),
                modifier = Modifier.height(48.dp).testTag("confirm_withdraw_doc_btn")
            ) {
                Text("Withdraw", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminVerificationDocCard(
    doc: VerificationDocument,
    onView: () -> Unit,
    onApprove: () -> Unit,
    onRequestRevision: () -> Unit,
    onReject: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val (docFg, docBg) = when (doc.reviewStatus.uppercase()) {
        "APPROVED", "VERIFIED" -> semantic.success to semantic.successBg
        "REVISION_REQUESTED" -> semantic.warning to semantic.warningBg
        "REJECTED" -> semantic.error to semantic.errorBg
        else -> semantic.info to semantic.infoBg
    }
    val isImage = doc.resolvedAttachmentType == "IMAGE"
    val sizeText = formatVerificationFileSize(doc.fileSizeBytes)

    Surface(
        shape = AppDesignTokens.InputShape,
        color = semantic.cardElevated,
        border = BorderStroke(
            1.dp,
            when {
                doc.isApproved -> semantic.success.copy(alpha = 0.45f)
                doc.isRevisionRequested -> semantic.warning.copy(alpha = 0.5f)
                doc.isRejected -> semantic.error.copy(alpha = 0.45f)
                else -> semantic.cardBorder
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isImage) Icons.Filled.Image else Icons.Filled.PictureAsPdf,
                        contentDescription = null,
                        tint = docFg,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = doc.documentTitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                PremiumStatusPill(label = doc.statusDisplayLabel, foreground = docFg, background = docBg)
            }

            Text(
                text = listOfNotNull(
                    doc.documentTypeLabel,
                    if (isImage) "Image" else "PDF",
                    sizeText.takeIf { it.isNotBlank() },
                    if (doc.revisionCount > 0L) "Resubmitted (${doc.revisionCount})" else null
                ).joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!doc.enrollmentReference.isNullOrBlank()) {
                Text(
                    text = "Ref: ${doc.enrollmentReference} • ${formatTimestamp(doc.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (doc.revisionReasons.isNotEmpty() || !doc.reviewerNote.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (doc.isApproved) semantic.successBg else semantic.warningBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (doc.revisionReasons.isNotEmpty()) {
                            Text(
                                text = doc.revisionReasons.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (doc.isApproved) semantic.success else semantic.warning
                            )
                        }
                        if (!doc.reviewerNote.isNullOrBlank()) {
                            Text(
                                text = doc.reviewerNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onView,
                shape = AppDesignTokens.InputShape,
                border = BorderStroke(1.dp, semantic.goldBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_doc_view_${doc.id}")
            ) {
                Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (doc.hasFileContent) "View Full Document" else "No Preview File (Ask Re-upload)",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onApprove,
                    shape = AppDesignTokens.InputShape,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_doc_approve_${doc.id}")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = semantic.success, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Approve", color = semantic.success, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRequestRevision,
                    shape = AppDesignTokens.InputShape,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_doc_revise_${doc.id}")
                ) {
                    Icon(Icons.Filled.RateReview, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Revise", color = semantic.warning, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onReject,
                    shape = AppDesignTokens.InputShape,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_doc_reject_${doc.id}")
                ) {
                    Icon(Icons.Filled.Cancel, contentDescription = null, tint = semantic.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Reject", color = semantic.error, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminRevisionRequestDialog(
    doc: VerificationDocument,
    advocateName: String,
    advocateEmail: String?,
    onConfirm: (reasons: List<String>, customNote: String?, sendEmailAlso: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val fieldColors = AppDesignTokens.outlinedTextFieldColors()
    val selectedReasons = remember(doc.id) {
        mutableStateListOf<String>().apply { addAll(doc.revisionReasons) }
    }
    var customNote by remember(doc.id) { mutableStateOf(doc.reviewerNote.orEmpty()) }
    val hasEmail = !advocateEmail.isNullOrBlank()
    var sendEmail by remember(hasEmail) { mutableStateOf(hasEmail) }

    val canSubmit = selectedReasons.isNotEmpty() || customNote.trim().length >= 4

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        icon = { Icon(Icons.Filled.RateReview, contentDescription = null, tint = semantic.warning) },
        title = { Text("Request Re-upload", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Tell $advocateName what to fix in \"${doc.documentTitle}\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Select issue(s)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VERIFICATION_REVISION_REASON_OPTIONS.forEach { reason ->
                        val selected = reason in selectedReasons
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (selected) selectedReasons.remove(reason) else selectedReasons.add(reason)
                            },
                            label = { Text(reason, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = customNote,
                    onValueChange = { customNote = it.take(500) },
                    label = { Text("Custom Note (Optional)") },
                    placeholder = { Text("e.g., Enrollment number is blurry, please retake in bright light.") },
                    minLines = 2,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = if (hasEmail) semantic.infoBg else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = hasEmail) { sendEmail = !sendEmail }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = sendEmail && hasEmail,
                            onCheckedChange = { if (hasEmail) sendEmail = it },
                            enabled = hasEmail
                        )
                        Icon(
                            imageVector = Icons.Filled.Email,
                            contentDescription = null,
                            tint = if (hasEmail) semantic.info else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Also open pre-filled email",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasEmail) semantic.info else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (hasEmail) advocateEmail ?: "" else "No email on file — in-app alert will be sent",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        selectedReasons.toList(),
                        customNote.trim().takeIf { it.isNotBlank() },
                        sendEmail && hasEmail
                    )
                },
                enabled = canSubmit,
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.warning, contentColor = Color.White),
                modifier = Modifier.height(48.dp).testTag("admin_confirm_revision_btn")
            ) {
                Text("Send Request", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancel") }
        }
    )
}
