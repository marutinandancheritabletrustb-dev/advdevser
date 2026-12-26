package com.example.ui.screens

import android.Manifest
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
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
import com.example.core.EncodedAttachment
import com.example.data.LegalEnquiry
import com.example.data.VerificationDocument
import com.example.data.VerificationStatus
import com.example.ui.components.AdvocateRatingSummaryPill
import com.example.ui.components.AdvocateVerificationDocCard
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.DocumentPreviewDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerificationBadgeChip
import com.example.ui.components.VerificationDocUploadOrEditDialog
import com.example.ui.components.WithdrawVerificationDocDialog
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
    diaryCounts: com.example.core.DiaryBucketCounts = com.example.core.DiaryBucketCounts(),
    fallbackPhotoUrl: String? = null,
    onEditProfile: () -> Unit,
    onUpdateProfilePhoto: (photoDataUri: String) -> Unit = {},
    onUpdateAvailability: (status: String, workingHours: String) -> Unit,
    onUploadVerificationDoc: (title: String, docType: String, fileName: String, enrollmentRef: String, attachment: EncodedAttachment?) -> Unit,
    onUpdateVerificationDoc: (existingDoc: VerificationDocument, title: String, docType: String, enrollmentRef: String, newAttachment: EncodedAttachment?) -> Unit = { _, _, _, _, _ -> },
    onDeleteVerificationDoc: (doc: VerificationDocument) -> Unit = {},
    onRespondEnquiry: (enquiryId: String, status: EnquiryStatus, response: String, milestone: String, feeEstimateInr: Long?) -> Unit,
    onCreateInvoice: (enquiry: LegalEnquiry, amountInr: Long, description: String) -> Unit,
    onOpenChat: (LegalEnquiry) -> Unit,
    onOpenWorkspace: (LegalEnquiry) -> Unit,
    onOpenCaseDiary: (com.example.core.DiaryFilterBucket) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val semantic = MaterialTheme.appColors
    var respondTarget by remember { mutableStateOf<LegalEnquiry?>(null) }
    var invoiceTarget by remember { mutableStateOf<LegalEnquiry?>(null) }
    var showUploadDocDialog by remember { mutableStateOf(false) }
    var editingDocTarget by remember { mutableStateOf<VerificationDocument?>(null) }
    var previewDocTarget by remember { mutableStateOf<VerificationDocument?>(null) }
    var withdrawDocTarget by remember { mutableStateOf<VerificationDocument?>(null) }
    var missingPreviewDocTarget by remember { mutableStateOf<VerificationDocument?>(null) }
    val advProfile = (myAdvocateState as? UiState.Success)?.data

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                DocumentAttachmentHelper.encodeProfilePhotoDataUri(context, uri)
                    .onSuccess { dataUri -> onUpdateProfilePhoto(dataUri) }
            }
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

            // Lightweight eCourts Case Diary & Daily Cause List summary strip
            item(key = "case_diary_strip", contentType = "case_diary_strip") {
                PremiumSurfaceCard(
                    accentBorder = semantic.goldBorder.copy(alpha = 0.7f),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenCaseDiary(com.example.core.DiaryFilterBucket.TODAY) }
                            .testTag("advocate_open_case_diary_card"),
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
                                    .background(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                        androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Gavel,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Case Diary & Cause List",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${diaryCounts.allActive} active • ${diaryCounts.disposed} disposed • Private & eCourts ready",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        TextButton(
                            onClick = { onOpenCaseDiary(com.example.core.DiaryFilterBucket.TODAY) },
                            modifier = Modifier.testTag("advocate_open_case_diary_button")
                        ) {
                            Text("Open", fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val buckets = listOf(
                            Triple("Today", diaryCounts.today, com.example.core.DiaryFilterBucket.TODAY),
                            Triple("Tomorrow", diaryCounts.tomorrow, com.example.core.DiaryFilterBucket.TOMORROW),
                            Triple("Upcoming", diaryCounts.upcoming, com.example.core.DiaryFilterBucket.UPCOMING),
                            Triple("Overdue", diaryCounts.overdue, com.example.core.DiaryFilterBucket.OVERDUE)
                        )
                        buckets.forEach { (label, count, target) ->
                            val isOverdue = target == com.example.core.DiaryFilterBucket.OVERDUE && count > 0
                            val isToday = target == com.example.core.DiaryFilterBucket.TODAY && count > 0
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenCaseDiary(target) }
                                    .testTag("advocate_diary_stat_${target.name.lowercase()}"),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                color = when {
                                    isOverdue -> semantic.errorBg
                                    isToday -> semantic.warningBg
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        isOverdue -> semantic.error.copy(alpha = 0.5f)
                                        isToday -> semantic.goldBorder
                                        else -> semantic.cardBorder
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            isOverdue -> semantic.error
                                            isToday -> semantic.warning
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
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
                                    onClick = { showUploadDocDialog = true },
                                    shape = AppDesignTokens.InputShape,
                                    border = BorderStroke(1.dp, semantic.goldBorder),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("adv_upload_cert_btn")
                                ) {
                                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Upload")
                                }
                            }
                            if (verificationDocs.isEmpty()) {
                                Text(
                                    "Upload your Bar Council Enrollment Certificate (JPG, PNG or PDF up to 480 KB). You can view, edit, or remove it anytime before Admin approves.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    verificationDocs.forEach { doc ->
                                        AdvocateVerificationDocCard(
                                            doc = doc,
                                            onView = {
                                                if (doc.hasFileContent) {
                                                    previewDocTarget = doc
                                                } else {
                                                    missingPreviewDocTarget = doc
                                                }
                                            },
                                            onEdit = { editingDocTarget = doc },
                                            onWithdraw = { withdrawDocTarget = doc }
                                        )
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

    if (showUploadDocDialog) {
        VerificationDocUploadOrEditDialog(
            existingDoc = null,
            defaultEnrollmentNumber = advProfile?.enrollmentNumber.orEmpty(),
            onSave = { title, docType, enrollmentRef, attachment ->
                if (attachment != null) {
                    onUploadVerificationDoc(title, docType, attachment.fileName, enrollmentRef, attachment)
                    showUploadDocDialog = false
                }
            },
            onDismiss = { showUploadDocDialog = false }
        )
    }

    editingDocTarget?.let { target ->
        VerificationDocUploadOrEditDialog(
            existingDoc = target,
            defaultEnrollmentNumber = advProfile?.enrollmentNumber.orEmpty(),
            onSave = { title, docType, enrollmentRef, newAttachment ->
                onUpdateVerificationDoc(target, title, docType, enrollmentRef, newAttachment)
                editingDocTarget = null
            },
            onDismiss = { editingDocTarget = null }
        )
    }

    withdrawDocTarget?.let { target ->
        WithdrawVerificationDocDialog(
            doc = target,
            onConfirm = {
                onDeleteVerificationDoc(target)
                withdrawDocTarget = null
            },
            onDismiss = { withdrawDocTarget = null }
        )
    }

    previewDocTarget?.let { target ->
        DocumentPreviewDialog(
            fileName = target.fileName,
            fileType = target.resolvedAttachmentType,
            mimeType = target.mimeType,
            base64Data = target.base64Data,
            sizeBytes = target.fileSizeBytes,
            onDismiss = { previewDocTarget = null }
        )
    }

    missingPreviewDocTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { missingPreviewDocTarget = null },
            shape = AppDesignTokens.CardShape,
            title = { Text("No Preview File Saved", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "\"${target.fileName}\" was uploaded before inline previews were enabled. Please tap Re-upload to attach a clear image or PDF.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                if (target.canAdvocateModify) {
                    Button(
                        onClick = {
                            missingPreviewDocTarget = null
                            editingDocTarget = target
                        },
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Re-upload", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = { missingPreviewDocTarget = null },
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("OK")
                    }
                }
            },
            dismissButton = {
                if (target.canAdvocateModify) {
                    TextButton(
                        onClick = { missingPreviewDocTarget = null },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvocateProfileFormScreen(
    existing: AdvocateProfile?,
    defaultName: String,
    isAdminOnboarding: Boolean = false,
    defaultPhone: String? = null,
    defaultCity: String? = null,
    defaultDistrict: String? = null,
    defaultState: String? = null,
    defaultPhotoUrl: String? = null,
    existingEnrollmentNumbers: Set<String> = emptySet(),
    onSave: (AdvocateProfile) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val formKey = existing?.id?.ifBlank { existing.userId } ?: "new_${defaultName}_${defaultCity.orEmpty()}"

    val initialCity = existing?.city?.takeIf { it.isNotBlank() }
        ?: defaultCity?.takeIf { it.isNotBlank() }
        ?: "Surat"
    val initialState = existing?.state?.takeIf { it.isNotBlank() }
        ?: defaultState?.takeIf { it.isNotBlank() }
        ?: "Gujarat"
    val initialDistrict = existing?.district?.takeIf { it.isNotBlank() }
        ?: defaultDistrict?.takeIf { it.isNotBlank() }
        ?: initialCity
    val resolvedInitialCoords = remember(formKey) {
        if (existing != null) {
            existing.latitude to existing.longitude
        } else {
            IndiaLegalDirectoryData.resolveCityCoords(initialCity, initialState)
        }
    }

    var fullName by remember(formKey) {
        mutableStateOf(
            existing?.fullName
                ?: if (defaultName.isBlank()) ""
                else if (defaultName.trim().startsWith("Adv.", ignoreCase = true)) defaultName.trim()
                else "Adv. ${defaultName.trim()}"
        )
    }
    var photoUrl by remember(formKey) { mutableStateOf(existing?.photoUrl ?: defaultPhotoUrl) }
    var chamberLogoUrl by remember(formKey) { mutableStateOf(existing?.chamberLogoUrl) }
    var enrollmentNumber by remember(formKey) { mutableStateOf(existing?.enrollmentNumber ?: "G/") }
    var enrollmentDate by remember(formKey) { mutableStateOf(existing?.enrollmentDate ?: "2018-08-15") }
    var stateBarCouncil by remember(formKey) { mutableStateOf(existing?.stateBarCouncil ?: "Bar Council of Gujarat") }
    var barAssociation by remember(formKey) { mutableStateOf(existing?.barAssociation ?: "Surat District Bar Association") }
    var qualifications by remember(formKey) { mutableStateOf(existing?.qualifications ?: "B.A. LL.B., LL.M.") }
    var officeAddress by remember(formKey) { mutableStateOf(existing?.officeAddress ?: "") }
    var chamberAddress by remember(formKey) { mutableStateOf(existing?.chamberAddress ?: "") }
    var city by remember(formKey) { mutableStateOf(initialCity) }
    var district by remember(formKey) { mutableStateOf(initialDistrict) }
    var state by remember(formKey) { mutableStateOf(initialState) }
    var pinCode by remember(formKey) { mutableStateOf(existing?.pinCode ?: "395001") }
    var lat by remember(formKey) { mutableStateOf(resolvedInitialCoords.first) }
    var lng by remember(formKey) { mutableStateOf(resolvedInitialCoords.second) }
    var hasCustomGpsCoords by remember(formKey) { mutableStateOf(existing != null) }
    var workingHours by remember(formKey) { mutableStateOf(existing?.workingHours ?: "Mon-Sat, 10:00 AM - 6:30 PM") }
    var contact by remember(formKey) { mutableStateOf(existing?.professionalContact ?: defaultPhone.orEmpty()) }
    var yearsStr by remember(formKey) { mutableStateOf((existing?.yearsOfPractice ?: 5L).toString()) }
    var bio by remember(formKey) { mutableStateOf(existing?.bioSummary ?: "") }
    var listedPublicly by remember(formKey) { mutableStateOf(existing?.listedPublicly ?: true) }
    var verificationStatus by remember(formKey) {
        mutableStateOf(
            existing?.verificationStatus
                ?: if (isAdminOnboarding) VerificationStatus.VERIFIED.wireValue else VerificationStatus.PENDING.wireValue
        )
    }
    var verificationNote by remember(formKey) {
        mutableStateOf(
            existing?.verificationNote
                ?: if (isAdminOnboarding && existing == null) "Verified & onboarded by Super Admin." else ""
        )
    }
    var availabilityStatus by remember(formKey) { mutableStateOf(existing?.availabilityStatus ?: "AVAILABLE") }
    var gpsStatus by remember { mutableStateOf<String?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    val advPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                DocumentAttachmentHelper.encodeProfilePhotoDataUri(context, uri)
                    .onSuccess { encoded ->
                        photoUrl = encoded
                        formError = null
                    }
                    .onFailure { err -> formError = err.localizedMessage ?: "Could not load portrait photo." }
            }
        }
    }

    val chamberLogoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                DocumentAttachmentHelper.encodeProfilePhotoDataUri(context, uri)
                    .onSuccess { encoded ->
                        chamberLogoUrl = encoded
                        formError = null
                    }
                    .onFailure { err -> formError = err.localizedMessage ?: "Could not load chamber logo." }
            }
        }
    }

    val areaChoices = remember(formKey) {
        (IndiaLegalDirectoryData.practiceAreas + existing?.practiceAreas.orEmpty()).distinct()
    }
    val courtChoices = remember(formKey) {
        (IndiaLegalDirectoryData.courts + existing?.courts.orEmpty()).distinct()
    }
    val languageChoices = remember(formKey) {
        (IndiaLegalDirectoryData.languages + existing?.languages.orEmpty()).distinct()
    }

    val selectedAreas = remember(formKey) {
        mutableStateListOf<String>().apply {
            addAll(existing?.practiceAreas?.ifEmpty { listOf("Civil", "Property") } ?: listOf("Civil", "Property"))
        }
    }
    val selectedCourts = remember(formKey) {
        mutableStateListOf<String>().apply {
            addAll(existing?.courts?.ifEmpty { listOf("Surat District & Sessions Court") } ?: listOf("Surat District & Sessions Court"))
        }
    }
    val selectedLanguages = remember(formKey) {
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
                        hasCustomGpsCoords = true
                        if (loc.city.isNotBlank()) city = loc.city
                        if (loc.district.isNotBlank()) district = loc.district
                        if (loc.state.isNotBlank()) state = loc.state
                        if (loc.pinCode.isNotBlank()) pinCode = loc.pinCode
                        gpsStatus = "Captured GPS: ${String.format(java.util.Locale.US, "%.4f, %.4f", lat, lng)}"
                    }
                    .onFailure { gpsStatus = it.localizedMessage }
            }
        } else {
            gpsStatus = "GPS denied; select city preset below or enter city & state to auto-resolve coordinates."
        }
    }

    val semantic = MaterialTheme.appColors
    val fieldColors = AppDesignTokens.outlinedTextFieldColors()
    val cleanEnrollment = enrollmentNumber.trim()
    val duplicateEnrollmentConflict = remember(cleanEnrollment, existingEnrollmentNumbers, existing) {
        if (cleanEnrollment.length < 3) false
        else {
            val ownNorm = existing?.enrollmentNumber?.trim()?.lowercase()
            val candidateNorm = cleanEnrollment.lowercase()
            candidateNorm != ownNorm && existingEnrollmentNumbers.any { it.trim().lowercase() == candidateNorm }
        }
    }

    val yearsParsed = yearsStr.toLongOrNull()
    val missingFields = buildList {
        if (fullName.trim().length < 2) add("Full Name (min 2 chars)")
        if (cleanEnrollment.length < 3) add("Bar Enrollment No (min 3 chars)")
        if (enrollmentDate.trim().length < 4) add("Enrollment Date (e.g. 2018-08-15)")
        if (stateBarCouncil.trim().length < 3) add("State Bar Council")
        if (qualifications.trim().length < 2) add("Qualifications")
        if (officeAddress.trim().length < 4) add("Office Address (min 4 chars)")
        if (city.trim().length < 2) add("City (min 2 chars)")
        if (state.trim().length < 2) add("State (min 2 chars)")
        if (pinCode.trim().length < 4) add("PIN Code (min 4 digits)")
        if (yearsParsed != null && yearsParsed > 70L) add("Years of Practice (max 70)")
    }
    val canSave = missingFields.isEmpty()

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
                title = when {
                    isAdminOnboarding && existing != null -> "Edit Advocate Directory Record"
                    isAdminOnboarding -> "Onboard Verified Advocate"
                    else -> "Advocate Professional Profile"
                },
                subtitle = "Only factual professional particulars permitted under Bar Council of India rules are shown publicly."
            )

            if (!formError.isNullOrBlank()) {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.errorBg,
                    border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = formError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            PremiumSurfaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    UserAvatar(
                        name = fullName.ifBlank { "Advocate" },
                        photoUrl = photoUrl,
                        sizeDp = 64,
                        showGoldRing = true
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Advocate Portrait Photo",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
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
                                Text(if (photoUrl.isNullOrBlank()) "Upload Photo" else "Change Photo")
                            }
                            if (!photoUrl.isNullOrBlank()) {
                                TextButton(
                                    onClick = { photoUrl = null },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Remove")
                                }
                            }
                        }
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
                                TextButton(
                                    onClick = { chamberLogoUrl = null },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it.take(120) },
                label = { Text("Full Name * (e.g. Adv. Rajesh Patel)") },
                singleLine = true,
                shape = AppDesignTokens.InputShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("advocate_form_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = enrollmentNumber,
                    onValueChange = { enrollmentNumber = it.take(60) },
                    label = { Text("Bar Enrollment No *") },
                    singleLine = true,
                    isError = duplicateEnrollmentConflict,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f).testTag("advocate_form_enrollment_input")
                )
                OutlinedTextField(
                    value = enrollmentDate,
                    onValueChange = { enrollmentDate = it.take(30) },
                    label = { Text("Enrollment Date *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }
            if (duplicateEnrollmentConflict) {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.warningBg,
                    border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Notice: Another chamber in the directory already uses Bar Enrollment '$cleanEnrollment'. Verify to avoid duplicate profiles.",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.warning,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            OutlinedTextField(
                value = stateBarCouncil,
                onValueChange = { stateBarCouncil = it.take(120) },
                label = { Text("State Bar Council *") },
                singleLine = true,
                shape = AppDesignTokens.InputShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = barAssociation,
                onValueChange = { barAssociation = it.take(140) },
                label = { Text("Bar Association Membership") },
                singleLine = true,
                shape = AppDesignTokens.InputShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = qualifications,
                    onValueChange = { qualifications = it.take(180) },
                    label = { Text("Qualifications *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = yearsStr,
                    onValueChange = { yearsStr = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Years (0-70)") },
                    singleLine = true,
                    isError = yearsParsed != null && yearsParsed > 70L,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.weight(0.6f)
                )
            }

            Text("Case Types / Areas of Practice * (max 12)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            com.example.ui.components.CaseTypeMultiSelectDropdown(
                label = "Case Types (SC / HC / eCourts)",
                selectedValues = selectedAreas.toSet(),
                onSelectionChanged = { picked ->
                    if (picked.isNotEmpty()) {
                        selectedAreas.clear()
                        selectedAreas.addAll(picked.take(12))
                    }
                },
                placeholder = "Search SLP, Writ, Bail, HMA, RCS, RERA, NCLT...",
                maxSelection = 12,
                minSelection = 1,
                testTag = "advocate_case_type_dropdown"
            )

            Text("Court Jurisdictions * (max 12)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                courtChoices.forEach { court ->
                    val checked = court in selectedCourts
                    FilterChip(
                        selected = checked,
                        onClick = {
                            if (checked && selectedCourts.size > 1) selectedCourts.remove(court)
                            else if (!checked && selectedCourts.size < 12) selectedCourts.add(court)
                        },
                        label = { Text(court, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Text("Languages Known * (max 10)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                languageChoices.forEach { lang ->
                    val checked = lang in selectedLanguages
                    FilterChip(
                        selected = checked,
                        onClick = {
                            if (checked && selectedLanguages.size > 1) selectedLanguages.remove(lang)
                            else if (!checked && selectedLanguages.size < 10) selectedLanguages.add(lang)
                        },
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
            Text(
                text = gpsStatus
                    ?: "Map Coordinates: ${String.format(java.util.Locale.US, "%.4f, %.4f", lat, lng)} (${if (hasCustomGpsCoords) "pinned" else "auto-matched from city"})",
                style = MaterialTheme.typography.bodySmall,
                color = if (gpsStatus != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IndiaLegalDirectoryData.majorCities.forEach { preset ->
                    FilterChip(
                        selected = city.equals(preset.city, ignoreCase = true),
                        onClick = {
                            city = preset.city
                            district = preset.district
                            state = preset.state
                            pinCode = preset.pinCode
                            lat = preset.latitude
                            lng = preset.longitude
                            hasCustomGpsCoords = true
                            gpsStatus = "Selected ${preset.city} coordinates (${String.format(java.util.Locale.US, "%.4f, %.4f", lat, lng)})"
                        },
                        label = { Text(preset.city) }
                    )
                }
            }

            OutlinedTextField(
                value = officeAddress,
                onValueChange = { officeAddress = it.take(300) },
                label = { Text("Office Address * (Never private home)") },
                minLines = 2,
                shape = AppDesignTokens.InputShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("advocate_form_office_address_input")
            )
            OutlinedTextField(
                value = chamberAddress,
                onValueChange = { chamberAddress = it.take(250) },
                label = { Text("Court Chamber Address (Optional)") },
                singleLine = true,
                shape = AppDesignTokens.InputShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = city,
                    onValueChange = {
                        city = it.take(80)
                        hasCustomGpsCoords = false
                    },
                    label = { Text("City *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = pinCode,
                    onValueChange = { pinCode = it.take(12) },
                    label = { Text("PIN *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.weight(0.8f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = district,
                    onValueChange = { district = it.take(80) },
                    label = { Text("District *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state,
                    onValueChange = {
                        state = it.take(80)
                        hasCustomGpsCoords = false
                    },
                    label = { Text("State *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = workingHours,
                onValueChange = { workingHours = it.take(120) },
                label = { Text("Chamber / Working Hours") },
                singleLine = true,
                shape = AppDesignTokens.InputShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = contact,
                onValueChange = { contact = it.take(100) },
                label = { Text("Official Professional Contact") },
                singleLine = true,
                shape = AppDesignTokens.InputShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(800) },
                label = { Text("Factual Practice Summary (BCI Rule 36 Compliant)") },
                minLines = 3,
                shape = AppDesignTokens.InputShape,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            if (isAdminOnboarding) {
                PremiumSurfaceCard(
                    accentBorder = semantic.goldBorder,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = semantic.gold, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Super Admin Verification & Status Controls",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text("Verification Status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            VerificationStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = verificationStatus == st.wireValue,
                                    onClick = {
                                        verificationStatus = st.wireValue
                                        if (st == VerificationStatus.REJECTED) {
                                            listedPublicly = false
                                        }
                                    },
                                    label = { Text(st.label) }
                                )
                            }
                        }
                        Text("Chamber Availability", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("AVAILABLE", "BUSY", "IN_COURT", "UNAVAILABLE").forEach { av ->
                                FilterChip(
                                    selected = availabilityStatus == av,
                                    onClick = { availabilityStatus = av },
                                    label = { Text(av.replace('_', ' ')) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = verificationNote,
                            onValueChange = { verificationNote = it.take(400) },
                            label = { Text("Super Admin Verification Note") },
                            minLines = 2,
                            shape = AppDesignTokens.InputShape,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            PremiumSurfaceCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("List in Public Nearby Directory", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (verificationStatus == VerificationStatus.REJECTED.wireValue) {
                                "Rejected profiles stay hidden from public client discovery."
                            } else if (listedPublicly) {
                                "Visible to clients & agents in nearby search."
                            } else {
                                "Hidden from public search while keeping records intact."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = listedPublicly && verificationStatus != VerificationStatus.REJECTED.wireValue,
                        enabled = verificationStatus != VerificationStatus.REJECTED.wireValue,
                        onCheckedChange = { listedPublicly = it }
                    )
                }
            }

            if (missingFields.isNotEmpty()) {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.warningBg,
                    border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Required before saving: ${missingFields.joinToString(" • ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.warning,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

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
                        val finalCoords = if (hasCustomGpsCoords) {
                            lat to lng
                        } else {
                            IndiaLegalDirectoryData.resolveCityCoords(city, state)
                        }
                        val effectiveListed = if (verificationStatus == VerificationStatus.REJECTED.wireValue) false else listedPublicly
                        val cleanDistrict = district.trim().let { if (it.length >= 2) it else city.trim() }
                        onSave(
                            AdvocateProfile(
                                fullName = fullName.trim(),
                                photoUrl = photoUrl,
                                chamberLogoUrl = chamberLogoUrl,
                                enrollmentNumber = cleanEnrollment,
                                enrollmentDate = enrollmentDate.trim(),
                                stateBarCouncil = stateBarCouncil.trim(),
                                barAssociation = barAssociation.trim().takeIf { it.isNotBlank() },
                                qualifications = qualifications.trim(),
                                practiceAreas = selectedAreas.take(12),
                                courts = selectedCourts.take(12),
                                languages = selectedLanguages.take(10),
                                officeAddress = officeAddress.trim(),
                                chamberAddress = chamberAddress.trim().takeIf { it.isNotBlank() },
                                city = city.trim(),
                                district = cleanDistrict,
                                state = state.trim(),
                                pinCode = pinCode.trim().ifBlank { "395001" },
                                latitude = finalCoords.first,
                                longitude = finalCoords.second,
                                workingLocations = listOf(city.trim(), cleanDistrict).distinct(),
                                availabilityStatus = if (isAdminOnboarding) availabilityStatus else (existing?.availabilityStatus ?: "AVAILABLE"),
                                workingHours = workingHours.trim().takeIf { it.isNotBlank() },
                                professionalContact = contact.trim().takeIf { it.isNotBlank() },
                                yearsOfPractice = (yearsStr.toLongOrNull() ?: 0L).coerceIn(0L, 70L),
                                bioSummary = bio.trim().takeIf { it.isNotBlank() },
                                verificationStatus = if (isAdminOnboarding) verificationStatus else (existing?.verificationStatus ?: "PENDING"),
                                verificationNote = if (isAdminOnboarding) verificationNote.trim().takeIf { it.isNotBlank() } else existing?.verificationNote,
                                listedPublicly = effectiveListed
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
                    Text(
                        text = when {
                            existing != null -> "Save Changes"
                            isAdminOnboarding -> "Onboard Verified"
                            else -> "Save Profile"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
