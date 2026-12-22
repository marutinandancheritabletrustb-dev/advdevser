package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ResolvedLocation
import com.example.data.AdvocateProfile
import com.example.data.BidSortOrder
import com.example.data.BidStatus
import com.example.data.CaseBid
import com.example.data.CaseRequirement
import com.example.data.EnrichedCaseBid
import com.example.data.LegalEnquiry
import com.example.data.PlatformComplianceConfig
import com.example.data.ProposedBidMilestone
import com.example.data.RequirementBudgetType
import com.example.data.RequirementStatus
import com.example.data.RequirementUrgency
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.VerificationStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumPrimaryButton
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.formatShortDate
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState

@Composable
fun CaseMarketHubScreen(
    userProfile: UserProfile,
    activeLocation: ResolvedLocation,
    complianceConfig: PlatformComplianceConfig,
    myAdvocateProfile: AdvocateProfile?,
    openRequirementsState: UiState<List<CaseRequirement>>,
    myRequirementsState: UiState<List<CaseRequirement>>,
    myBidsState: UiState<List<CaseBid>>,
    myEnquiries: List<LegalEnquiry>,
    selectedRequirementId: String?,
    selectedRequirementBidsState: UiState<List<EnrichedCaseBid>>,
    requestedAdvocateSubTab: String? = null,
    hasMoreOpenRequirements: Boolean = false,
    isLoadingMoreOpenRequirements: Boolean = false,
    onLoadMoreOpenRequirements: () -> Unit = {},
    onConsumeRequestedAdvocateSubTab: () -> Unit = {},
    onSelectRequirement: (String?) -> Unit,
    onPostOrUpdateRequirement: (
        editingRequirementId: String?,
        title: String,
        practiceArea: String,
        courtType: String?,
        description: String,
        urgency: RequirementUrgency,
        budgetType: RequirementBudgetType,
        budgetMinInr: Long,
        budgetMaxInr: Long,
        city: String,
        district: String,
        state: String,
        latitude: Double,
        longitude: Double,
        sealAllBids: Boolean
    ) -> Unit,
    onUpdateRequirementStatus: (CaseRequirement, RequirementStatus) -> Unit,
    onSubmitOrUpdateBid: (
        requirement: CaseRequirement,
        proposedFeeInr: Long,
        estimatedDays: Long,
        proposalSummary: String,
        milestones: List<ProposedBidMilestone>,
        isSealed: Boolean
    ) -> Unit,
    onWithdrawBid: (CaseBid, CaseRequirement?) -> Unit,
    onShortlistBid: (CaseBid, CaseRequirement, Boolean) -> Unit,
    onAwardBid: (CaseRequirement, CaseBid, List<CaseBid>) -> Unit,
    onViewAdvocateProfile: (AdvocateProfile) -> Unit,
    onOpenWorkspace: (String) -> Unit,
    onOpenVerification: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDeclineBid: (CaseBid, CaseRequirement, String?) -> Unit = { _, _, _ -> },
    onFetchRequirementForBid: (String, (CaseRequirement?) -> Unit) -> Unit = { _, cb -> cb(null) }
) {
    val role = UserRole.fromWire(userProfile.role)
    if (role == UserRole.ADVOCATE) {
        AdvocateCaseMarketView(
            currentUserId = userProfile.id.ifBlank { userProfile.userId },
            activeLocation = activeLocation,
            myAdvocateProfile = myAdvocateProfile,
            openRequirementsState = openRequirementsState,
            myBidsState = myBidsState,
            myEnquiries = myEnquiries,
            complianceConfig = complianceConfig,
            requestedSubTab = requestedAdvocateSubTab,
            hasMoreOpenRequirements = hasMoreOpenRequirements,
            isLoadingMoreOpenRequirements = isLoadingMoreOpenRequirements,
            onLoadMoreOpenRequirements = onLoadMoreOpenRequirements,
            onConsumeRequestedSubTab = onConsumeRequestedAdvocateSubTab,
            onOpenVerification = onOpenVerification,
            onSubmitOrUpdateBid = onSubmitOrUpdateBid,
            onWithdrawBid = onWithdrawBid,
            onOpenWorkspace = onOpenWorkspace,
            onFetchRequirementForBid = onFetchRequirementForBid
        )
    } else {
        ClientAgentCaseMarketView(
            role = role,
            activeLocation = activeLocation,
            complianceConfig = complianceConfig,
            myRequirementsState = myRequirementsState,
            selectedRequirementId = selectedRequirementId,
            selectedRequirementBidsState = selectedRequirementBidsState,
            onSelectRequirement = onSelectRequirement,
            onPostOrUpdateRequirement = onPostOrUpdateRequirement,
            onUpdateRequirementStatus = onUpdateRequirementStatus,
            onShortlistBid = onShortlistBid,
            onDeclineBid = onDeclineBid,
            onAwardBid = onAwardBid,
            onViewAdvocateProfile = { enriched, req ->
                onViewAdvocateProfile(enriched.toFallbackAdvocateProfile(req))
            },
            onOpenWorkspace = onOpenWorkspace,
            onShowMessage = onShowMessage
        )
    }
}

@Composable
private fun ClientAgentCaseMarketView(
    role: UserRole,
    activeLocation: ResolvedLocation,
    complianceConfig: PlatformComplianceConfig,
    myRequirementsState: UiState<List<CaseRequirement>>,
    selectedRequirementId: String?,
    selectedRequirementBidsState: UiState<List<EnrichedCaseBid>>,
    onSelectRequirement: (String?) -> Unit,
    onPostOrUpdateRequirement: (
        editingRequirementId: String?,
        title: String,
        practiceArea: String,
        courtType: String?,
        description: String,
        urgency: RequirementUrgency,
        budgetType: RequirementBudgetType,
        budgetMinInr: Long,
        budgetMaxInr: Long,
        city: String,
        district: String,
        state: String,
        latitude: Double,
        longitude: Double,
        sealAllBids: Boolean
    ) -> Unit,
    onUpdateRequirementStatus: (CaseRequirement, RequirementStatus) -> Unit,
    onShortlistBid: (CaseBid, CaseRequirement, Boolean) -> Unit,
    onDeclineBid: (CaseBid, CaseRequirement, String?) -> Unit,
    onAwardBid: (CaseRequirement, CaseBid, List<CaseBid>) -> Unit,
    onViewAdvocateProfile: (EnrichedCaseBid, CaseRequirement) -> Unit,
    onOpenWorkspace: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var statusFilter by remember { mutableStateOf("ALL") }
    var showPostDialog by remember { mutableStateOf(false) }
    var editingRequirement by remember { mutableStateOf<CaseRequirement?>(null) }

    val myRequirements = (myRequirementsState as? UiState.Success)?.data.orEmpty()
    val selectedRequirement = remember(myRequirements, selectedRequirementId) {
        selectedRequirementId?.let { id -> myRequirements.firstOrNull { it.id == id } }
    }

    if (selectedRequirement != null) {
        BackHandler { onSelectRequirement(null) }
        RequirementBidsInspector(
            requirement = selectedRequirement,
            bidsState = selectedRequirementBidsState,
            complianceConfig = complianceConfig,
            onBack = { onSelectRequirement(null) },
            onEditRequirement = { editingRequirement = selectedRequirement; showPostDialog = true },
            onUpdateStatus = { next -> onUpdateRequirementStatus(selectedRequirement, next) },
            onShortlistBid = { bid, shortlist -> onShortlistBid(bid, selectedRequirement, shortlist) },
            onDeclineBid = { bid, note -> onDeclineBid(bid, selectedRequirement, note) },
            onAwardBid = { bid, allBids -> onAwardBid(selectedRequirement, bid, allBids) },
            onViewAdvocateProfile = { enriched -> onViewAdvocateProfile(enriched, selectedRequirement) },
            onOpenWorkspace = onOpenWorkspace,
            onShowMessage = onShowMessage
        )
    } else {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Spacer(Modifier.height(4.dp))
            PremiumHeroCard(contentPadding = PaddingValues(AppSpacing.md)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Case Market • Post & Receive Advocate Bids",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = semantic.onHero
                    )
                    val postFeeLabel = if (complianceConfig.caseMarketPostingFeeInr <= 0L) "₹0" else "₹${complianceConfig.caseMarketPostingFeeInr}"
                    Text(
                        text = if (role == UserRole.AGENT) {
                            "Publish authorized client briefs to invite nearby Advocate bids ($postFeeLabel posting fee). Compare map distance, rating, address, and contact before awarding."
                        } else {
                            "Post your legal requirement ($postFeeLabel posting fee). Advocates submit transparent proposals with fees, timelines & milestones."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onHeroMuted
                    )
                    PremiumPrimaryButton(
                        text = "Post New Case Requirement ($postFeeLabel)",
                        onClick = { editingRequirement = null; showPostDialog = true },
                        enabled = complianceConfig.caseMarketEnabled,
                        icon = Icons.Filled.Add,
                        containerColor = semantic.gold,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.fillMaxWidth().testTag("post_case_requirement_btn")
                    )
                }
            }

            if (!complianceConfig.caseMarketEnabled) {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.warningBg,
                    border = BorderStroke(1.dp, semantic.warning)
                ) {
                    Text(
                        text = "New Case Requirement postings are temporarily paused by Super Admin governance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.warning,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            val openCount = myRequirements.count { it.status == RequirementStatus.OPEN.wireValue }
            val awardedCount = myRequirements.count { it.status == RequirementStatus.AWARDED.wireValue }
            val closedCount = myRequirements.count { it.status == RequirementStatus.CLOSED.wireValue }
            val cancelledCount = myRequirements.count { it.status == RequirementStatus.CANCELLED.wireValue }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "ALL" to "All (${myRequirements.size})",
                    "OPEN" to "Open ($openCount)",
                    "AWARDED" to "Awarded ($awardedCount)",
                    "CLOSED" to "Closed ($closedCount)",
                    "CANCELLED" to "Cancelled ($cancelledCount)"
                ).forEach { (key, label) ->
                    FilterChip(selected = statusFilter == key, onClick = { statusFilter = key }, label = { Text(label) })
                }
            }

            when (myRequirementsState) {
                is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 3)
                is UiState.Error -> EmptyStateCard(title = "Could not load requirements", subtitle = myRequirementsState.message)
                is UiState.Success -> {
                    val filtered = myRequirements.filter { req ->
                        statusFilter == "ALL" || req.status == statusFilter
                    }
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.Gavel,
                            title = "No case requirements posted yet",
                            subtitle = if (complianceConfig.caseMarketPlatformFeePercent <= 0.0) {
                                "Post a legal brief to receive competitive ₹0-commission fee proposals from nearby enrolled Advocates."
                            } else {
                                "Post a legal brief to receive competitive fee proposals from nearby enrolled Advocates."
                            },
                            actionLabel = if (complianceConfig.caseMarketEnabled) "Post Case Requirement" else null,
                            onAction = if (complianceConfig.caseMarketEnabled) { { editingRequirement = null; showPostDialog = true } } else null,
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(filtered, key = { it.id }) { req ->
                                val st = RequirementStatus.fromWire(req.status)
                                Surface(
                                    onClick = { onSelectRequirement(req.id) },
                                    shape = AppDesignTokens.CardShape,
                                    color = semantic.cardSurface,
                                    border = BorderStroke(1.dp, semantic.cardBorder),
                                    modifier = Modifier.fillMaxWidth().testTag("client_req_card_${req.id}")
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(req.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Text(
                                                    text = "${req.practiceArea} • ${req.city}, ${req.state} • ${formatShortDate(req.createdAt)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                if (st == RequirementStatus.OPEN) {
                                                    IconButton(
                                                        onClick = { editingRequirement = req; showPostDialog = true },
                                                        modifier = Modifier.testTag("client_req_edit_btn_${req.id}")
                                                    ) {
                                                        Icon(Icons.Filled.Edit, contentDescription = "Edit requirement", tint = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                                PremiumStatusPill(
                                                    label = st.label,
                                                    foreground = when (st) {
                                                        RequirementStatus.AWARDED -> semantic.escrow
                                                        RequirementStatus.OPEN -> MaterialTheme.colorScheme.primary
                                                        else -> semantic.warning
                                                    },
                                                    background = when (st) {
                                                        RequirementStatus.AWARDED -> semantic.escrowBg
                                                        RequirementStatus.OPEN -> MaterialTheme.colorScheme.primaryContainer
                                                        else -> semantic.warningBg
                                                    }
                                                )
                                            }
                                        }
                                        Text(req.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                PremiumStatusPill(
                                                    label = "${req.bidCount} Advocate Bid(s)",
                                                    foreground = semantic.onGoldBg,
                                                    background = semantic.goldBg
                                                )
                                                if (req.sealAllBids) {
                                                    PremiumStatusPill("Sealed", semantic.onGoldBg, semantic.goldBg, icon = Icons.Filled.Lock)
                                                }
                                            }
                                            Text(
                                                text = "Inspect Bids & Map →",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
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

    if (showPostDialog) {
        PostOrEditRequirementDialog(
            existing = editingRequirement,
            activeLocation = activeLocation,
            sealedBidsEnabled = complianceConfig.sealedBidsEnabled,
            postingFeeInr = complianceConfig.caseMarketPostingFeeInr,
            sealedBidFeeInr = complianceConfig.caseMarketSealedBidFeeInr,
            platformFeePercent = complianceConfig.caseMarketPlatformFeePercent,
            onDismiss = { showPostDialog = false },
            onSave = { title, area, court, desc, urg, bt, minB, maxB, city, dist, st, lat, lon, sealed ->
                onPostOrUpdateRequirement(editingRequirement?.id, title, area, court, desc, urg, bt, minB, maxB, city, dist, st, lat, lon, sealed)
                showPostDialog = false
            }
        )
    }
}

@Composable
private fun RequirementBidsInspector(
    requirement: CaseRequirement,
    bidsState: UiState<List<EnrichedCaseBid>>,
    complianceConfig: PlatformComplianceConfig,
    onBack: () -> Unit,
    onEditRequirement: () -> Unit,
    onUpdateStatus: (RequirementStatus) -> Unit,
    onShortlistBid: (CaseBid, Boolean) -> Unit,
    onDeclineBid: (CaseBid, String?) -> Unit,
    onAwardBid: (CaseBid, List<CaseBid>) -> Unit,
    onViewAdvocateProfile: (EnrichedCaseBid) -> Unit,
    onOpenWorkspace: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var viewMode by remember { mutableStateOf("LIST") } // "LIST" | "MAP"
    var sortOrder by remember { mutableStateOf(BidSortOrder.NEAREST) }
    var bidFilter by remember { mutableStateOf("ALL") } // "ALL" | "SHORTLISTED" | "VERIFIED" | "WITHDRAWN" | "NOT_SELECTED"
    var selectedMapBidId by remember(requirement.id) { mutableStateOf<String?>(null) }
    var awardConfirmBid by remember { mutableStateOf<EnrichedCaseBid?>(null) }
    var declineTargetBid by remember { mutableStateOf<EnrichedCaseBid?>(null) }

    val reqStatus = RequirementStatus.fromWire(requirement.status)
    val allEnriched = (bidsState as? UiState.Success)?.data.orEmpty()
    val visibleActiveBids = remember(allEnriched) {
        allEnriched.filter {
            val st = BidStatus.fromWire(it.bid.status)
            st.isActive() || st == BidStatus.AWARDED
        }
    }
    val shortlistedCount = remember(allEnriched) { allEnriched.count { BidStatus.fromWire(it.bid.status) == BidStatus.SHORTLISTED } }
    val withdrawnCount = remember(allEnriched) { allEnriched.count { BidStatus.fromWire(it.bid.status) == BidStatus.WITHDRAWN } }
    val declinedCount = remember(allEnriched) { allEnriched.count { BidStatus.fromWire(it.bid.status) == BidStatus.NOT_SELECTED } }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("inspector_back_to_reqs")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to requirements")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(requirement.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${requirement.city}, ${requirement.state} • ${reqStatus.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (reqStatus == RequirementStatus.OPEN) {
                    IconButton(onClick = onEditRequirement) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit requirement")
                    }
                }
            }
        }

        item {
            PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(requirement.description, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (reqStatus == RequirementStatus.AWARDED && !requirement.linkedEnquiryId.isNullOrBlank()) {
                            PremiumPrimaryButton(
                                text = "Open Awarded Matter Workspace",
                                onClick = { onOpenWorkspace(requirement.linkedEnquiryId) },
                                icon = Icons.Filled.FolderOpen,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (reqStatus == RequirementStatus.OPEN) {
                            OutlinedButton(
                                onClick = { onUpdateStatus(RequirementStatus.CLOSED) },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Close Bidding") }
                            OutlinedButton(
                                onClick = { onUpdateStatus(RequirementStatus.CANCELLED) },
                                shape = AppDesignTokens.InputShape,
                                border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text("Cancel Brief", color = semantic.error) }
                        } else if (reqStatus == RequirementStatus.CLOSED || reqStatus == RequirementStatus.CANCELLED) {
                            OutlinedButton(
                                onClick = { onUpdateStatus(RequirementStatus.OPEN) },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text("Reopen Requirement for Bids") }
                        }
                    }
                }
            }
        }

        if (visibleActiveBids.isNotEmpty()) {
            item(key = "bids_compare_summary") {
                val minFee = visibleActiveBids.minOf { it.bid.proposedFeeInr }
                val avgFee = visibleActiveBids.map { it.bid.proposedFeeInr }.average().toLong()
                val minDays = visibleActiveBids.minOf { it.bid.estimatedDays }
                PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${visibleActiveBids.size}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text("Bids", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("₹$minFee", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = semantic.escrow)
                            Text("Lowest", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("₹$avgFee", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Average", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${minDays}d", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Fastest", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$shortlistedCount", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = semantic.info)
                            Text("Shortlisted", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = viewMode == "LIST",
                    onClick = { viewMode = "LIST" },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Bids List (${visibleActiveBids.size})") },
                    modifier = Modifier.weight(1f).testTag("bids_view_list_chip")
                )
                FilterChip(
                    selected = viewMode == "MAP",
                    onClick = { viewMode = "MAP" },
                    leadingIcon = { Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Distance Map (${visibleActiveBids.size})") },
                    modifier = Modifier.weight(1f).testTag("bids_view_map_chip")
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BidSortOrder.entries.forEach { order ->
                    FilterChip(selected = sortOrder == order, onClick = { sortOrder = order }, label = { Text(order.label) })
                }
                listOf(
                    "ALL" to "Active (${visibleActiveBids.size})",
                    "SHORTLISTED" to "Shortlisted ($shortlistedCount)",
                    "VERIFIED" to "Verified Only",
                    "NOT_SELECTED" to "Declined ($declinedCount)",
                    "WITHDRAWN" to "Withdrawn ($withdrawnCount)"
                ).forEach { (k, lbl) ->
                    FilterChip(
                        selected = bidFilter == k,
                        onClick = { bidFilter = k },
                        label = { Text(lbl) },
                        modifier = Modifier.testTag("inspector_bid_filter_$k")
                    )
                }
            }
        }

        when (bidsState) {
            is UiState.Loading -> item { PremiumShimmerLoadingList(itemCount = 2) }
            is UiState.Error -> item { EmptyStateCard(title = "Unable to load bids", subtitle = bidsState.message) }
            is UiState.Success -> {
                val filteredBids = allEnriched
                    .filter { item ->
                        val st = BidStatus.fromWire(item.bid.status)
                        when (bidFilter) {
                            "SHORTLISTED" -> st == BidStatus.SHORTLISTED
                            "VERIFIED" -> item.liveVerified && st != BidStatus.WITHDRAWN
                            "WITHDRAWN" -> st == BidStatus.WITHDRAWN
                            "NOT_SELECTED" -> st == BidStatus.NOT_SELECTED
                            else -> st.isActive() || st == BidStatus.AWARDED
                        }
                    }
                    .let { list ->
                        when (sortOrder) {
                            BidSortOrder.NEAREST -> list.sortedBy { it.liveDistanceKm }
                            BidSortOrder.HIGHEST_RATING -> list.sortedByDescending { it.liveRating }
                            BidSortOrder.LOWEST_FEE -> list.sortedBy { it.bid.proposedFeeInr }
                            BidSortOrder.FASTEST_DELIVERY -> list.sortedBy { it.bid.estimatedDays }
                        }
                    }

                if (filteredBids.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Gavel,
                            title = if (bidFilter == "ALL") "No active advocate bids yet" else "No bids match this filter",
                            subtitle = if (bidFilter == "ALL") {
                                "Verified Advocates matching your jurisdiction will appear here with distance, rating, address & contact details."
                            } else {
                                "Switch back to 'Active' to inspect available proposals."
                            },
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    }
                } else if (viewMode == "MAP") {
                    item {
                        BidderRadarMapView(
                            requirement = requirement,
                            bids = filteredBids,
                            revealContactBeforeAward = complianceConfig.revealBidderContactBeforeAward,
                            selectedBidId = selectedMapBidId ?: filteredBids.firstOrNull()?.bid?.id,
                            onSelectBid = { selectedMapBidId = it },
                            onViewAdvocateProfile = onViewAdvocateProfile,
                            onShortlistBid = { enriched, shortlist -> onShortlistBid(enriched.bid, shortlist) },
                            onAwardBid = { enriched -> awardConfirmBid = enriched },
                            onShowMessage = onShowMessage
                        )
                    }
                } else {
                    items(filteredBids, key = { it.bid.id }) { item ->
                        EnrichedCaseBidCard(
                            requirement = requirement,
                            item = item,
                            revealContactBeforeAward = complianceConfig.revealBidderContactBeforeAward,
                            canMutateBids = true,
                            platformFeePercent = complianceConfig.caseMarketPlatformFeePercent,
                            onViewAdvocateProfile = { onViewAdvocateProfile(item) },
                            onShortlistBid = { shortlist -> onShortlistBid(item.bid, shortlist) },
                            onDeclineBid = { declineTargetBid = item },
                            onAwardBid = { awardConfirmBid = item },
                            onOpenWorkspace = onOpenWorkspace,
                            onShowMessage = onShowMessage
                        )
                    }
                }
            }
        }
    }

    val confirmTarget = awardConfirmBid
    if (confirmTarget != null) {
        AwardBidConfirmDialog(
            requirement = requirement,
            enrichedBid = confirmTarget,
            platformFeePercent = complianceConfig.caseMarketPlatformFeePercent,
            onDismiss = { awardConfirmBid = null },
            onConfirmAward = {
                onAwardBid(confirmTarget.bid, allEnriched.map { it.bid })
                awardConfirmBid = null
            }
        )
    }

    val declineTarget = declineTargetBid
    if (declineTarget != null) {
        DeclineBidDialog(
            enrichedBid = declineTarget,
            requirementTitle = requirement.title,
            onDismiss = { declineTargetBid = null },
            onConfirmDecline = { note ->
                onDeclineBid(declineTarget.bid, note)
                declineTargetBid = null
            }
        )
    }
}

private fun EnrichedCaseBid.toFallbackAdvocateProfile(requirement: CaseRequirement): AdvocateProfile {
    val fallbackAddr = liveChamberAddress.ifBlank { "${bid.advocateCity}, ${bid.advocateState}" }
    return advocateProfile ?: AdvocateProfile(
        id = bid.advocateId,
        userId = bid.advocateId,
        fullName = bid.advocateName.ifBlank { "Enrolled Advocate" },
        enrollmentNumber = bid.advocateEnrollmentNumber.ifBlank { "Listed" },
        enrollmentDate = "Verified Roll",
        stateBarCouncil = "Bar Council of ${bid.advocateState.ifBlank { "India" }}",
        qualifications = "Enrolled Advocate",
        practiceAreas = listOfNotNull(requirement.practiceArea.takeIf { it.isNotBlank() }).ifEmpty { listOf("Civil") },
        courts = listOfNotNull(requirement.courtType?.takeIf { it.isNotBlank() }).ifEmpty { listOf("${bid.advocateCity.ifBlank { "District" }} Court") },
        languages = listOf("English", "Hindi"),
        yearsOfPractice = 1L,
        photoUrl = bid.advocatePhotoUrl,
        officeAddress = fallbackAddr,
        chamberAddress = fallbackAddr,
        city = bid.advocateCity,
        district = bid.advocateDistrict,
        state = bid.advocateState,
        latitude = bid.advocateLatitude,
        longitude = bid.advocateLongitude,
        professionalContact = listOfNotNull(
            liveContactPhone ?: bid.advocateContactPhone,
            liveContactEmail ?: bid.advocateContactEmail
        ).joinToString(" | ").ifBlank { null },
        verificationStatus = if (liveVerified) VerificationStatus.VERIFIED.wireValue else VerificationStatus.PENDING.wireValue
    )
}
