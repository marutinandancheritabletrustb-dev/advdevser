package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DocumentAttachmentHelper
import com.example.core.IndiaLegalDirectoryData
import com.example.core.LocalAppStrings
import com.example.core.LocationHelper
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.EnquiryStatus
import com.example.data.LegalEnquiry
import com.example.data.VerificationDocument
import com.example.ui.components.AdvocateRatingSummaryPill
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerificationBadgeChip
import com.example.ui.components.formatShortDate
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvocateDashboardScreen(
    myAdvocateState: UiState<AdvocateProfile?>,
    verificationDocs: List<VerificationDocument>,
    enquiriesState: UiState<List<LegalEnquiry>>,
    myReviews: List<AdvocateReview> = emptyList(),
    fallbackPhotoUrl: String? = null,
    onEditProfile: () -> Unit,
    onUpdateProfilePhoto: (photoDataUri: String) -> Unit = {},
    onUpdateAvailability: (status: String, workingHours: String) -> Unit,
    onUploadVerificationDoc: (title: String, docType: String, fileName: String, enrollmentRef: String) -> Unit,
    onRespondEnquiry: (enquiryId: String, status: EnquiryStatus, response: String, milestone: String, feeEstimateInr: Long?) -> Unit,
    onCreateInvoice: (enquiry: LegalEnquiry, amountInr: Long, description: String) -> Unit,
    onOpenChat: (LegalEnquiry) -> Unit,
    onOpenWorkspace: (LegalEnquiry) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val semantic = MaterialTheme.appColors
    var respondTarget by remember { mutableStateOf<LegalEnquiry?>(null) }
    var invoiceTarget by remember { mutableStateOf<LegalEnquiry?>(null) }
    val advProfile = (myAdvocateState as? UiState.Success)?.data

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                DocumentAttachmentHelper.encodeProfilePhotoDataUri(context, uri)
                    .onSuccess { dataUri -> onUpdateProfilePhoto(dataUri) }
            }
        }
    }

    val certPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && advProfile != null) {
            val fileName = resolveDisplayFileName(context, uri)
            onUploadVerificationDoc(
                "State Bar Council Enrollment Certificate",
                "ENROLLMENT_CERTIFICATE",
                fileName,
                advProfile.enrollmentNumber
            )
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppDesignTokens.HeroShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.55f)),
                    shadowElevation = 4.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(semantic.heroStart, semantic.heroMid, semantic.heroEnd)))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_legal_hero_banner_1797421711781),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .alpha(0.16f)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = advProfile?.fullName ?: "Advocate",
                                    photoUrl = advProfile?.photoUrl ?: fallbackPhotoUrl,
                                    sizeDp = 66,
                                    showGoldRing = true,
                                    isVerified = advProfile?.verificationStatus == "VERIFIED",
                                    availabilityStatus = advProfile?.availabilityStatus
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ADVOCATE CHAMBERS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.goldBright,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = advProfile?.fullName ?: "Advocate Workspace",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = semantic.onHero,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (advProfile != null) {
                                        Text(
                                            text = "${advProfile.enrollmentNumber} • ${advProfile.stateBarCouncil}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = semantic.onHeroMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (advProfile == null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    "Complete your Bar Council enrollment profile, office GPS location, and practice details to appear in nearby client discovery.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.onHeroMuted
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = onEditProfile,
                                    shape = AppDesignTokens.InputShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = semantic.gold, contentColor = Color(0xFF1F1400)),
                                    modifier = Modifier.height(48.dp).testTag("create_advocate_profile_button")
                                ) {
                                    Text("Complete Professional Profile", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Spacer(modifier = Modifier.height(12.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    VerificationBadgeChip(advProfile.verificationStatus)
                                    if (myReviews.isNotEmpty()) {
                                        AdvocateRatingSummaryPill(reviews = myReviews)
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = onEditProfile,
                                        shape = AppDesignTokens.InputShape,
                                        border = BorderStroke(1.dp, semantic.goldBright),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Text("Edit Profile", color = semantic.goldBright, fontWeight = FontWeight.SemiBold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        shape = AppDesignTokens.InputShape,
                                        border = BorderStroke(1.dp, semantic.onHero.copy(alpha = 0.45f)),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = semantic.onHero, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Photo", color = semantic.onHero)
                                    }
                                }
                                if (!advProfile.verificationNote.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Verification Note: ${advProfile.verificationNote}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.onHeroMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (advProfile != null) {
                // Availability Quick Control
                item {
                    PremiumSurfaceCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Availability & Chamber Hours",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("AVAILABLE", "IN_COURT", "BUSY", "UNAVAILABLE").forEach { st ->
                                    FilterChip(
                                        selected = advProfile.availabilityStatus == st,
                                        onClick = { onUpdateAvailability(st, advProfile.workingHours ?: "Mon-Sat 10 AM - 6 PM") },
                                        label = { Text(st.replace("_", " "), style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            Text(
                                text = strings.verificationBadgeDisclaimer,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Verification Documents Section (Private subcollection)
                item {
                    PremiumSurfaceCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Bar Enrollment Documents (${verificationDocs.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { certPicker.launch(arrayOf("application/pdf", "image/*")) },
                                    shape = AppDesignTokens.InputShape,
                                    border = BorderStroke(1.dp, semantic.goldBorder),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Upload Cert")
                                }
                            }
                            if (verificationDocs.isEmpty()) {
                                Text(
                                    "Upload your State Bar Council Enrollment Certificate or Bar ID for Super Admin verification.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                verificationDocs.forEach { doc ->
                                    val (docFg, docBg) = when (doc.reviewStatus.uppercase()) {
                                        "VERIFIED", "APPROVED" -> semantic.success to semantic.successBg
                                        "REJECTED" -> semantic.error to semantic.errorBg
                                        else -> semantic.warning to semantic.warningBg
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            doc.fileName,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        PremiumStatusPill(label = doc.reviewStatus, foreground = docFg, background = docBg)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Incoming Enquiries
            item {
                Spacer(modifier = Modifier.height(2.dp))
                PremiumSectionHeader(
                    title = "Incoming Enquiries & Engagements",
                    subtitle = "Respond promptly, manage milestones, and issue invoices"
                )
            }

            when (enquiriesState) {
                is UiState.Loading -> item {
                    PremiumShimmerLoadingList(itemCount = 2)
                }
                is UiState.Error -> item {
                    EmptyStateCard(title = "Could not load enquiries", subtitle = enquiriesState.message)
                }
                is UiState.Success -> {
                    if (enquiriesState.data.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Gavel,
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140,
                                title = "No incoming enquiries yet",
                                subtitle = "Clients and authorized agents searching near your office coordinates will send enquiries here."
                            )
                        }
                    } else {
                        items(enquiriesState.data, key = { it.id }) { enq ->
                            val st = EnquiryStatus.fromWire(enq.status)
                            val (pillBg, pillFg) = when {
                                st == EnquiryStatus.COMPLETED -> semantic.successBg to semantic.success
                                st == EnquiryStatus.CLOSED -> semantic.cardElevated to MaterialTheme.colorScheme.onSurfaceVariant
                                st == EnquiryStatus.CONFIRMED || st == EnquiryStatus.IN_PROGRESS -> semantic.escrowBg to semantic.escrow
                                else -> semantic.infoBg to semantic.info
                            }
                            PremiumSurfaceCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            UserAvatar(
                                                name = enq.clientName,
                                                photoUrl = enq.clientPhotoUrl,
                                                sizeDp = 42
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    enq.subject,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "Client: ${enq.clientName} • ${enq.practiceArea}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        PremiumStatusPill(label = st.label, foreground = pillFg, background = pillBg)
                                    }
                                    Text("${enq.district}, ${enq.state} • ${enq.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (!enq.conflictParty.isNullOrBlank()) {
                                        Text(
                                            "Private Conflict Check Party: ${enq.conflictParty}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Text(formatShortDate(enq.updatedAt ?: enq.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Button(
                                        onClick = { onOpenWorkspace(enq) },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp)
                                            .height(48.dp)
                                            .testTag("advocate_open_workspace_${enq.id}")
                                    ) {
                                        Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(16.dp), tint = semantic.goldBright)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Milestones, Case Docs & Escrow Workspace", fontWeight = FontWeight.SemiBold)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(
                                            onClick = { onOpenChat(enq) },
                                            shape = AppDesignTokens.InputShape,
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (st.terminal()) "Chat Archive" else "Chat", maxLines = 1)
                                        }
                                        if (!st.terminal()) {
                                            OutlinedButton(
                                                onClick = { respondTarget = enq },
                                                shape = AppDesignTokens.InputShape,
                                                modifier = Modifier.weight(1f).height(48.dp)
                                            ) {
                                                Text("Respond / Stage", maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = { invoiceTarget = enq },
                                                shape = AppDesignTokens.InputShape,
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Icon(Icons.Filled.ReceiptLong, contentDescription = "Create Invoice", modifier = Modifier.size(18.dp))
                                            }
                                        } else {
                                            PremiumStatusPill(
                                                label = "Read-Only Archive",
                                                foreground = MaterialTheme.colorScheme.onSurfaceVariant,
                                                background = semantic.cardElevated
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Verified Client Ratings & Reviews Received
            if (myReviews.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    PremiumSectionHeader(
                        title = "Verified Client Reviews (${myReviews.size})",
                        subtitle = "Post-completion feedback under BCI Rule 36"
                    )
                }
                items(myReviews, key = { it.id }) { rev ->
                    AdvocateReviewCard(review = rev)
                }
            }
        }
    }

    respondTarget?.let { enq ->
        var nextStatus by remember { mutableStateOf(EnquiryStatus.RESPONSE_RECEIVED) }
        var responseText by remember { mutableStateOf(enq.advocateResponse ?: "") }
        var milestone by remember { mutableStateOf(enq.milestoneSummary ?: "") }
        var feeText by remember { mutableStateOf(enq.feeEstimateInr?.toString() ?: "") }

        AlertDialog(
            onDismissRequest = { respondTarget = null },
            title = { Text("Respond & Update Stage") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Select Engagement Stage", style = MaterialTheme.typography.labelLarge)
                    listOf(
                        EnquiryStatus.UNDER_REVIEW,
                        EnquiryStatus.RESPONSE_RECEIVED,
                        EnquiryStatus.DISCUSSION,
                        EnquiryStatus.IN_PROGRESS,
                        EnquiryStatus.COMPLETED
                    ).forEach { stage ->
                        FilterChip(
                            selected = nextStatus == stage,
                            onClick = { nextStatus = stage },
                            label = { Text(stage.label) }
                        )
                    }
                    OutlinedTextField(
                        value = responseText,
                        onValueChange = { responseText = it },
                        label = { Text("Professional Response / Assessment") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = milestone,
                        onValueChange = { milestone = it },
                        label = { Text("Milestone / Next Step Summary") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Estimated Engagement Fee in ₹ (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRespondEnquiry(
                            enq.id,
                            nextStatus,
                            responseText,
                            milestone,
                            feeText.toLongOrNull()
                        )
                        respondTarget = null
                    }
                ) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { respondTarget = null }) { Text("Cancel") } }
        )
    }

    invoiceTarget?.let { enq ->
        var amountStr by remember { mutableStateOf(enq.feeEstimateInr?.toString() ?: "5000") }
        var desc by remember { mutableStateOf("Legal consultation & drafting fee — ${enq.subject}") }
        AlertDialog(
            onDismissRequest = { invoiceTarget = null },
            title = { Text("Issue Engagement Fee Invoice") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Fee Amount (INR ₹) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Fee Particulars *") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountStr.toLongOrNull() ?: 0L
                        if (amt >= 1L && desc.trim().length >= 3) {
                            onCreateInvoice(enq, amt, desc.trim())
                            invoiceTarget = null
                        }
                    }
                ) { Text("Issue Invoice") }
            },
            dismissButton = { TextButton(onClick = { invoiceTarget = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvocateProfileFormScreen(
    existing: AdvocateProfile?,
    defaultName: String,
    isAdminOnboarding: Boolean = false,
    onSave: (AdvocateProfile) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by remember(existing) { mutableStateOf(existing?.fullName ?: if (defaultName.startsWith("Adv.")) defaultName else "Adv. $defaultName") }
    var photoUrl by remember(existing) { mutableStateOf(existing?.photoUrl) }
    var chamberLogoUrl by remember(existing) { mutableStateOf(existing?.chamberLogoUrl) }
    var enrollmentNumber by remember(existing) { mutableStateOf(existing?.enrollmentNumber ?: "G/") }
    var enrollmentDate by remember(existing) { mutableStateOf(existing?.enrollmentDate ?: "2018-08-15") }
    var stateBarCouncil by remember(existing) { mutableStateOf(existing?.stateBarCouncil ?: "Bar Council of Gujarat") }
    var barAssociation by remember(existing) { mutableStateOf(existing?.barAssociation ?: "Surat District Bar Association") }
    var qualifications by remember(existing) { mutableStateOf(existing?.qualifications ?: "B.A. LL.B., LL.M.") }
    var officeAddress by remember(existing) { mutableStateOf(existing?.officeAddress ?: "") }
    var chamberAddress by remember(existing) { mutableStateOf(existing?.chamberAddress ?: "") }
    var city by remember(existing) { mutableStateOf(existing?.city ?: "Surat") }
    var district by remember(existing) { mutableStateOf(existing?.district ?: "Surat") }
    var state by remember(existing) { mutableStateOf(existing?.state ?: "Gujarat") }
    var pinCode by remember(existing) { mutableStateOf(existing?.pinCode ?: "395001") }
    var lat by remember(existing) { mutableStateOf(existing?.latitude ?: 21.1702) }
    var lng by remember(existing) { mutableStateOf(existing?.longitude ?: 72.8311) }
    var workingHours by remember(existing) { mutableStateOf(existing?.workingHours ?: "Mon-Sat, 10:00 AM - 6:30 PM") }
    var contact by remember(existing) { mutableStateOf(existing?.professionalContact ?: "") }
    var yearsStr by remember(existing) { mutableStateOf((existing?.yearsOfPractice ?: 5L).toString()) }
    var bio by remember(existing) { mutableStateOf(existing?.bioSummary ?: "") }
    var listedPublicly by remember(existing) { mutableStateOf(existing?.listedPublicly ?: true) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }

    val advPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                DocumentAttachmentHelper.encodeProfilePhotoDataUri(context, uri)
                    .onSuccess { encoded -> photoUrl = encoded }
                    .onFailure { err -> gpsStatus = err.localizedMessage }
            }
        }
    }

    val chamberLogoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                DocumentAttachmentHelper.encodeProfilePhotoDataUri(context, uri)
                    .onSuccess { encoded -> chamberLogoUrl = encoded }
                    .onFailure { err -> gpsStatus = err.localizedMessage }
            }
        }
    }

    val selectedAreas = remember(existing) {
        mutableStateListOf<String>().apply {
            addAll(existing?.practiceAreas?.ifEmpty { listOf("Civil", "Property") } ?: listOf("Civil", "Property"))
        }
    }
    val selectedCourts = remember(existing) {
        mutableStateListOf<String>().apply {
            addAll(existing?.courts?.ifEmpty { listOf("Surat District & Sessions Court") } ?: listOf("Surat District & Sessions Court"))
        }
    }
    val selectedLanguages = remember(existing) {
        mutableStateListOf<String>().apply {
            addAll(existing?.languages?.ifEmpty { listOf("English", "Gujarati", "Hindi") } ?: listOf("English", "Gujarati", "Hindi"))
        }
    }

    val gpsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            scope.launch {
                LocationHelper.fetchCurrentGpsLocation(context)
                    .onSuccess { loc ->
                        lat = loc.latitude
                        lng = loc.longitude
                        if (loc.city.isNotBlank()) city = loc.city
                        if (loc.district.isNotBlank()) district = loc.district
                        if (loc.state.isNotBlank()) state = loc.state
                        if (loc.pinCode.isNotBlank()) pinCode = loc.pinCode
                        gpsStatus = "Captured GPS: ${String.format(java.util.Locale.US, "%.4f, %.4f", lat, lng)}"
                    }
                    .onFailure { gpsStatus = it.localizedMessage }
            }
        } else {
            gpsStatus = "GPS denied; select city preset below to set coordinates."
        }
    }

    val semantic = MaterialTheme.appColors
    val fieldColors = AppDesignTokens.outlinedTextFieldColors()
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PremiumSectionHeader(
                title = if (isAdminOnboarding) "Onboard Verified Advocate" else "Advocate Professional Profile",
                subtitle = "Only professional particulars permitted under Bar Council of India rules are shown publicly."
            )

            PremiumSurfaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    UserAvatar(
                        name = fullName,
                        photoUrl = photoUrl,
                        sizeDp = 64,
                        showGoldRing = true
                    )
                    OutlinedButton(
                        onClick = {
                            advPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.goldBorder),
                        modifier = Modifier.height(48.dp).testTag("advocate_form_photo_button")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (photoUrl.isNullOrBlank()) "Upload Portrait Photo" else "Change Portrait Photo")
                    }
                }
            }

            // Official Chamber / Law Firm Logo for Agreements & Receipts
            Surface(
                shape = AppDesignTokens.CardShape,
                color = semantic.cardElevated,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UserAvatar(
                        name = "CL",
                        photoUrl = chamberLogoUrl,
                        sizeDp = 50,
                        showGoldRing = !chamberLogoUrl.isNullOrBlank()
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Chamber Logo (For Agreements & Receipts)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (chamberLogoUrl.isNullOrBlank()) "Optional official chamber emblem shown on printed Engagement Agreements." else "Chamber logo ready for formal Engagement Agreements.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    chamberLogoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                shape = AppDesignTokens.InputShape,
                                border = BorderStroke(1.dp, semantic.goldBorder),
                                modifier = Modifier.height(48.dp).testTag("advocate_form_chamber_logo_button")
                            ) {
                                Text(if (chamberLogoUrl.isNullOrBlank()) "Upload Logo" else "Change Logo")
                            }
                            if (!chamberLogoUrl.isNullOrBlank()) {
                                TextButton(onClick = { chamberLogoUrl = null }) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name *") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = enrollmentNumber, onValueChange = { enrollmentNumber = it }, label = { Text("Bar Enrollment No *") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.weight(1f))
                OutlinedTextField(value = enrollmentDate, onValueChange = { enrollmentDate = it }, label = { Text("Enrollment Date *") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = stateBarCouncil, onValueChange = { stateBarCouncil = it }, label = { Text("State Bar Council *") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = barAssociation, onValueChange = { barAssociation = it }, label = { Text("Bar Association Membership") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = qualifications, onValueChange = { qualifications = it }, label = { Text("Qualifications *") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.weight(1.4f))
                OutlinedTextField(value = yearsStr, onValueChange = { yearsStr = it.filter { ch -> ch.isDigit() } }, label = { Text("Years") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.weight(0.6f))
            }

            Text("Areas of Practice *", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IndiaLegalDirectoryData.practiceAreas.forEach { area ->
                    val checked = area in selectedAreas
                    FilterChip(
                        selected = checked,
                        onClick = { if (checked && selectedAreas.size > 1) selectedAreas.remove(area) else if (!checked) selectedAreas.add(area) },
                        label = { Text(area) }
                    )
                }
            }

            Text("Court Jurisdictions *", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IndiaLegalDirectoryData.courts.take(8).forEach { court ->
                    val checked = court in selectedCourts
                    FilterChip(
                        selected = checked,
                        onClick = { if (checked && selectedCourts.size > 1) selectedCourts.remove(court) else if (!checked) selectedCourts.add(court) },
                        label = { Text(court, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Text("Languages Known *", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IndiaLegalDirectoryData.languages.take(6).forEach { lang ->
                    val checked = lang in selectedLanguages
                    FilterChip(
                        selected = checked,
                        onClick = { if (checked && selectedLanguages.size > 1) selectedLanguages.remove(lang) else if (!checked) selectedLanguages.add(lang) },
                        label = { Text(lang) }
                    )
                }
            }

            // Office Address & Real GPS Coordinates Capture
            Text("Permitted Office Location & GPS Coordinates", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            OutlinedButton(
                onClick = {
                    gpsLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                },
                shape = AppDesignTokens.InputShape,
                border = BorderStroke(1.dp, semantic.goldBorder),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Capture Office GPS Coordinates")
            }
            if (gpsStatus != null) {
                Text(gpsStatus!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IndiaLegalDirectoryData.majorCities.take(7).forEach { preset ->
                    FilterChip(
                        selected = city.equals(preset.city, ignoreCase = true),
                        onClick = {
                            city = preset.city
                            district = preset.district
                            state = preset.state
                            pinCode = preset.pinCode
                            lat = preset.latitude
                            lng = preset.longitude
                        },
                        label = { Text(preset.city) }
                    )
                }
            }

            OutlinedTextField(value = officeAddress, onValueChange = { officeAddress = it }, label = { Text("Office Address * (Never private home)") }, minLines = 2, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = chamberAddress, onValueChange = { chamberAddress = it }, label = { Text("Court Chamber Address (Optional)") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City *") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.weight(1f))
                OutlinedTextField(value = pinCode, onValueChange = { pinCode = it }, label = { Text("PIN *") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.weight(0.8f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = district, onValueChange = { district = it }, label = { Text("District *") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.weight(1f))
                OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text("State *") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = workingHours, onValueChange = { workingHours = it }, label = { Text("Chamber / Working Hours") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Official Professional Contact") }, singleLine = true, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Factual Practice Summary (BCI Rule 36 Compliant)") }, minLines = 3, shape = AppDesignTokens.InputShape, colors = fieldColors, modifier = Modifier.fillMaxWidth())

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("List in Public Nearby Directory", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = listedPublicly, onCheckedChange = { listedPublicly = it })
            }

            val canSave = fullName.trim().length >= 2 &&
                enrollmentNumber.trim().length >= 3 &&
                enrollmentDate.trim().length >= 4 &&
                stateBarCouncil.trim().length >= 3 &&
                qualifications.trim().length >= 2 &&
                officeAddress.trim().length >= 4 &&
                city.trim().length >= 2 &&
                state.trim().length >= 2 &&
                pinCode.trim().length >= 4

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.weight(1f).height(50.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSave(
                            AdvocateProfile(
                                fullName = fullName.trim(),
                                photoUrl = photoUrl,
                                chamberLogoUrl = chamberLogoUrl,
                                enrollmentNumber = enrollmentNumber.trim(),
                                enrollmentDate = enrollmentDate.trim(),
                                stateBarCouncil = stateBarCouncil.trim(),
                                barAssociation = barAssociation.trim().takeIf { it.isNotBlank() },
                                qualifications = qualifications.trim(),
                                practiceAreas = selectedAreas.toList(),
                                courts = selectedCourts.toList(),
                                languages = selectedLanguages.toList(),
                                officeAddress = officeAddress.trim(),
                                chamberAddress = chamberAddress.trim().takeIf { it.isNotBlank() },
                                city = city.trim(),
                                district = district.trim().ifBlank { city.trim() },
                                state = state.trim(),
                                pinCode = pinCode.trim().ifBlank { "395001" },
                                latitude = lat,
                                longitude = lng,
                                workingLocations = listOf(city.trim(), district.trim()).distinct(),
                                availabilityStatus = existing?.availabilityStatus ?: "AVAILABLE",
                                workingHours = workingHours.trim().takeIf { it.isNotBlank() },
                                professionalContact = contact.trim().takeIf { it.isNotBlank() },
                                yearsOfPractice = yearsStr.toLongOrNull() ?: 0L,
                                bioSummary = bio.trim().takeIf { it.isNotBlank() },
                                verificationStatus = if (isAdminOnboarding) "VERIFIED" else (existing?.verificationStatus ?: "PENDING"),
                                verificationNote = if (isAdminOnboarding) "Verified & onboarded by Super Admin." else existing?.verificationNote,
                                listedPublicly = listedPublicly
                            )
                        )
                    },
                    enabled = canSave,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_advocate_profile_button")
                ) {
                    Text(if (isAdminOnboarding) "Onboard Verified" else "Save Profile", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
