package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdvocateProfile
import com.example.data.UserProfile
import com.example.data.VerificationDocument
import com.example.data.VerificationStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerificationBadgeChip
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvocateInspectionAndVerifyDialog(
    advocate: AdvocateProfile,
    linkedUser: UserProfile?,
    mattersCount: Int,
    reviewsCount: Int,
    duplicateEnrollmentCount: Int,
    docsState: UiState<List<VerificationDocument>>,
    onEditProfile: () -> Unit,
    onReviewDoc: (doc: VerificationDocument, nextStatus: String, reviewerNote: String?) -> Unit,
    onSaveDecision: (status: VerificationStatus, note: String, listedPublicly: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val fieldColors = AppDesignTokens.outlinedTextFieldColors()
    val advKey = advocate.id.ifBlank { advocate.userId }

    var selectedStatus by remember(advKey, advocate.verificationStatus) {
        mutableStateOf(VerificationStatus.fromWire(advocate.verificationStatus))
    }
    var remark by remember(advKey, advocate.verificationNote) {
        mutableStateOf(advocate.verificationNote.orEmpty())
    }
    var listedPublicly by remember(advKey, advocate.listedPublicly) {
        mutableStateOf(advocate.listedPublicly)
    }
    var docNoteTarget by remember { mutableStateOf<Pair<VerificationDocument, String>?>(null) }
    var docNoteText by remember { mutableStateOf("") }

    val quickRemarks = listOf(
        "Bar Council enrollment details & practice credentials verified.",
        "Verified alongside uploaded enrollment certificate.",
        "Upload clear State Bar Council certificate for final approval.",
        "Suspended pending verification of active Bar enrollment."
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UserAvatar(
                    name = advocate.fullName,
                    photoUrl = advocate.photoUrl ?: linkedUser?.photoUrl,
                    sizeDp = 46,
                    showGoldRing = true,
                    isVerified = advocate.verificationStatus == VerificationStatus.VERIFIED.wireValue,
                    availabilityStatus = advocate.availabilityStatus
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = advocate.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${advocate.enrollmentNumber} • ${advocate.stateBarCouncil}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButtonEditCompact(onClick = onEditProfile)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VerificationBadgeChip(advocate.verificationStatus)
                    PremiumStatusPill(
                        label = if (advocate.listedPublicly) "PUBLIC DIRECTORY" else "HIDDEN",
                        foreground = if (advocate.listedPublicly) semantic.success else semantic.warning,
                        background = if (advocate.listedPublicly) semantic.successBg else semantic.warningBg
                    )
                    PremiumStatusPill(
                        label = if (linkedUser != null) "LINKED ACCOUNT" else "DIRECTORY ONLY",
                        foreground = if (linkedUser != null) semantic.info else MaterialTheme.colorScheme.onSurfaceVariant,
                        background = if (linkedUser != null) semantic.infoBg else MaterialTheme.colorScheme.surfaceVariant
                    )
                    if (duplicateEnrollmentCount > 1) {
                        PremiumStatusPill(
                            label = "DUPLICATE ENR x$duplicateEnrollmentCount",
                            foreground = semantic.error,
                            background = semantic.errorBg
                        )
                    }
                }

                if (linkedUser?.accountStatus.equals("SUSPENDED", ignoreCase = true)) {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.errorBg,
                        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = semantic.error, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Linked user account (${linkedUser?.email}) is currently SUSPENDED.",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.error
                            )
                        }
                    }
                }

                // Credentials & Practice Particulars Card
                PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text("Bar & Chamber Particulars", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        DetailLine("Enrollment Date", advocate.enrollmentDate.ifBlank { "-" })
                        DetailLine("Bar Association", advocate.barAssociation ?: "-")
                        DetailLine("Qualifications", "${advocate.qualifications} (${advocate.yearsOfPractice} yrs practice)")
                        DetailLine("Practice Areas", advocate.practiceAreas.joinToString(", ").ifBlank { "-" })
                        DetailLine("Courts", advocate.courts.joinToString(", ").ifBlank { "-" })
                        DetailLine("Languages", advocate.languages.joinToString(", ").ifBlank { "-" })
                        DetailLine("Availability", "${advocate.availabilityStatus} • ${advocate.workingHours ?: "Standard hours"}")
                        DetailLine("Contact / Account", listOfNotNull(advocate.professionalContact, linkedUser?.email).joinToString(" • ").ifBlank { "-" })
                        DetailLine("Activity", "$mattersCount matters • $reviewsCount reviews")
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp).padding(top = 2.dp))
                            Text(
                                text = buildString {
                                    append(advocate.officeAddress)
                                    advocate.chamberAddress?.takeIf { it.isNotBlank() }?.let { append(" | Chamber: $it") }
                                    append(" — ${advocate.city}, ${advocate.district}, ${advocate.state} ${advocate.pinCode}")
                                    append(" (${String.format(java.util.Locale.US, "%.4f, %.4f", advocate.latitude, advocate.longitude)})")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!advocate.bioSummary.isNullOrBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = advocate.bioSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (!advocate.chamberLogoUrl.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                UserAvatar(name = "CL", photoUrl = advocate.chamberLogoUrl, sizeDp = 32, showGoldRing = true)
                                Text("Chamber Emblem Attached", style = MaterialTheme.typography.labelSmall, color = semantic.gold)
                            }
                        }
                    }
                }

                // Submitted Verification Documents Section
                PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text("Uploaded Verification Documents", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        when (docsState) {
                            is UiState.Loading -> {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text("Loading uploaded certificates...", style = MaterialTheme.typography.labelSmall)
                            }
                            is UiState.Error -> {
                                Text(
                                    text = "Could not load documents: ${docsState.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.error
                                )
                            }
                            is UiState.Success -> {
                                if (docsState.data.isEmpty()) {
                                    Text(
                                        text = if (advKey.startsWith("adv_")) {
                                            "Admin-onboarded chamber entry (no self-uploaded certificates required)."
                                        } else {
                                            "No verification documents uploaded by this advocate yet."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    docsState.data.forEach { doc ->
                                        val (docFg, docBg) = when (doc.reviewStatus.uppercase()) {
                                            "APPROVED" -> semantic.success to semantic.successBg
                                            "REJECTED" -> semantic.error to semantic.errorBg
                                            else -> semantic.warning to semantic.warningBg
                                        }
                                        Surface(
                                            shape = AppDesignTokens.InputShape,
                                            color = semantic.cardElevated,
                                            border = BorderStroke(1.dp, semantic.cardBorder),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = doc.documentTitle,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    PremiumStatusPill(
                                                        label = doc.reviewStatus,
                                                        foreground = docFg,
                                                        background = docBg
                                                    )
                                                }
                                                Text(
                                                    text = "${doc.documentType} • File: ${doc.fileName}",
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
                                                if (!doc.reviewerNote.isNullOrBlank()) {
                                                    Text(
                                                        text = "Doc Note: ${doc.reviewerNote}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            docNoteTarget = doc to "APPROVED"
                                                            docNoteText = doc.reviewerNote.orEmpty()
                                                        },
                                                        shape = AppDesignTokens.InputShape,
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) {
                                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = semantic.success, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Approve", color = semantic.success)
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            docNoteTarget = doc to "REJECTED"
                                                            docNoteText = doc.reviewerNote.orEmpty()
                                                        },
                                                        shape = AppDesignTokens.InputShape,
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) {
                                                        Icon(Icons.Filled.Cancel, contentDescription = null, tint = semantic.error, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Reject", color = semantic.error)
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

                // Decision Controls
                PremiumSurfaceCard(
                    accentBorder = semantic.goldBorder,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = semantic.gold, modifier = Modifier.size(18.dp))
                            Text("Bar Council Decision", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VerificationStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = selectedStatus == st,
                                    onClick = {
                                        selectedStatus = st
                                        listedPublicly = st != VerificationStatus.REJECTED && (st == VerificationStatus.VERIFIED || listedPublicly)
                                    },
                                    label = { Text(st.label) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Show in Public Directory", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (selectedStatus == VerificationStatus.REJECTED) {
                                        "Rejected profiles are automatically hidden."
                                    } else {
                                        "Toggle client discovery visibility"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = listedPublicly && selectedStatus != VerificationStatus.REJECTED,
                                enabled = selectedStatus != VerificationStatus.REJECTED,
                                onCheckedChange = { listedPublicly = it }
                            )
                        }

                        Text("Quick Remark Templates", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickRemarks.forEachIndexed { idx, preset ->
                                FilterChip(
                                    selected = remark == preset,
                                    onClick = { remark = preset },
                                    label = { Text("Template ${idx + 1}", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = remark,
                            onValueChange = { remark = it.take(400) },
                            label = { Text("Admin Verification Remark") },
                            minLines = 2,
                            shape = AppDesignTokens.InputShape,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth().testTag("admin_advocate_verify_remark_input")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                shape = AppDesignTokens.InputShape,
                onClick = {
                    val effectiveListed = selectedStatus != VerificationStatus.REJECTED && listedPublicly
                    val cleanRemark = remark.trim().ifBlank {
                        when (selectedStatus) {
                            VerificationStatus.VERIFIED -> "State Bar enrollment details reviewed and approved by Super Admin."
                            VerificationStatus.REJECTED -> "Verification rejected by Super Admin. Please update Bar Council records."
                            VerificationStatus.PENDING -> "Marked pending review by Super Admin."
                        }
                    }
                    onSaveDecision(selectedStatus, cleanRemark, effectiveListed)
                },
                modifier = Modifier.height(48.dp).testTag("admin_advocate_save_decision_btn")
            ) {
                Text("Save Decision", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Close")
            }
        }
    )

    docNoteTarget?.let { (doc, targetStatus) ->
        AlertDialog(
            onDismissRequest = { docNoteTarget = null },
            shape = AppDesignTokens.CardShape,
            title = {
                Text(
                    text = if (targetStatus == "APPROVED") "Approve Document" else "Reject Document",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${doc.documentTitle} (${doc.fileName})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = docNoteText,
                        onValueChange = { docNoteText = it.take(400) },
                        label = { Text("Reviewer Remark (Optional)") },
                        minLines = 2,
                        shape = AppDesignTokens.InputShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewDoc(doc, targetStatus, docNoteText.trim().takeIf { it.isNotBlank() })
                        docNoteTarget = null
                    },
                    shape = AppDesignTokens.InputShape,
                    colors = if (targetStatus == "REJECTED") {
                        ButtonDefaults.buttonColors(containerColor = semantic.error)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(if (targetStatus == "APPROVED") "Confirm Approve" else "Confirm Reject", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { docNoteTarget = null },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun IconButtonEditCompact(onClick: () -> Unit) {
    androidx.compose.material3.IconButton(onClick = onClick) {
        Icon(Icons.Filled.Edit, contentDescription = "Edit Advocate Profile", tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.62f)
        )
    }
}

@Composable
fun AdminDeleteAdvocateConfirmDialog(
    advocate: AdvocateProfile,
    mattersCount: Int,
    reviewsCount: Int,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = semantic.error) },
        title = { Text("Delete Advocate Profile?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Remove ${advocate.fullName} (${advocate.enrollmentNumber}) and any uploaded verification documents from the Advocate Directory?",
                    style = MaterialTheme.typography.bodySmall
                )
                if (mattersCount > 0 || reviewsCount > 0) {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.warningBg,
                        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Impact Notice: $mattersCount matter(s) and $reviewsCount review(s) reference this advocate ID. Consider hiding/unlisting instead of deleting if matters are active.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.error),
                modifier = Modifier.height(48.dp).testTag("admin_confirm_delete_advocate_btn")
            ) {
                Text("Delete Advocate", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
