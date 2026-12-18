package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.core.IndiaLegalDirectoryData
import com.example.core.ResolvedLocation
import com.example.data.AdvocateProfile
import com.example.data.BidStatus
import com.example.data.CaseBid
import com.example.data.CaseRequirement
import com.example.data.EnrichedCaseBid
import com.example.data.LegalEnquiry
import com.example.data.PlatformComplianceConfig
import com.example.data.ProposedBidMilestone
import com.example.data.RequirementBudgetType
import com.example.data.RequirementUrgency
import com.example.data.VerificationStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumPrimaryButton
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.formatDistanceKm
import com.example.ui.components.formatShortDate
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState

@Composable
fun AdvocateCaseMarketView(
    currentUserId: String,
    activeLocation: ResolvedLocation,
    myAdvocateProfile: AdvocateProfile?,
    openRequirementsState: UiState<List<CaseRequirement>>,
    myBidsState: UiState<List<CaseBid>>,
    myEnquiries: List<LegalEnquiry> = emptyList(),
    complianceConfig: PlatformComplianceConfig,
    requestedSubTab: String? = null,
    onConsumeRequestedSubTab: () -> Unit = {},
    onOpenVerification: () -> Unit,
    onSubmitOrUpdateBid: (
        requirement: CaseRequirement,
        proposedFeeInr: Long,
        estimatedDays: Long,
        proposalSummary: String,
        milestones: List<ProposedBidMilestone>,
        isSealed: Boolean
    ) -> Unit,
    onWithdrawBid: (CaseBid, CaseRequirement?) -> Unit,
    onOpenWorkspace: (String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var subTab by remember { mutableStateOf("FEED") } // "FEED" or "MY_BIDS"
    LaunchedEffect(requestedSubTab) {
        if (requestedSubTab == "FEED" || requestedSubTab == "MY_BIDS") {
            subTab = requestedSubTab
            onConsumeRequestedSubTab()
        }
    }
    var search by remember { mutableStateOf("") }
    var selectedAreaFilters by remember { mutableStateOf<Set<String>>(emptySet()) }
    var radiusFilterKm by remember { mutableStateOf<Int?>(null) }
    var activeBidTarget by remember { mutableStateOf<Pair<CaseRequirement, Double>?>(null) }

    val advVerified = myAdvocateProfile?.verificationStatus == VerificationStatus.VERIFIED.wireValue
    val eligibleToBid = complianceConfig.caseMarketEnabled &&
        (!complianceConfig.requireVerifiedAdvocateToBid || advVerified)

    val myBids = (myBidsState as? UiState.Success)?.data.orEmpty()
    val myBidsByReqId = remember(myBids) { myBids.associateBy { it.requirementId } }
    val openReqs = (openRequirementsState as? UiState.Success)?.data.orEmpty()
    val advLat = myAdvocateProfile?.latitude ?: activeLocation.latitude
    val advLon = myAdvocateProfile?.longitude ?: activeLocation.longitude

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        Spacer(Modifier.height(4.dp))
        PremiumHeroCard(contentPadding = PaddingValues(AppSpacing.md)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Advocate Case Market & Bidding",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = semantic.onHero
                )
                val bidFeeDesc = if (complianceConfig.caseMarketBidFeeInr <= 0L) "₹0 fee" else "₹${complianceConfig.caseMarketBidFeeInr} bid fee"
                Text(
                    text = "Review anonymized Client/Agent briefs, submit $bidFeeDesc proposals with clear milestones, and win confirmed Matter Workspaces.",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.onHeroMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = subTab == "FEED",
                        onClick = { subTab = "FEED" },
                        label = { Text("Open Cases (${openReqs.size})") },
                        modifier = Modifier.testTag("advocate_market_feed_tab")
                    )
                    FilterChip(
                        selected = subTab == "MY_BIDS",
                        onClick = { subTab = "MY_BIDS" },
                        label = { Text("My Bids (${myBids.size})") },
                        modifier = Modifier.testTag("advocate_market_my_bids_tab")
                    )
                }
            }
        }

        if (!eligibleToBid) {
            PremiumSurfaceCard(
                accentBorder = semantic.warning,
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = semantic.warning)
                        Text(
                            text = when {
                                !complianceConfig.caseMarketEnabled -> "Case Market Paused by Super Admin"
                                myAdvocateProfile == null -> "Complete Advocate Profile & Bar Verification to Bid"
                                else -> "Bar Council Verification Required to Submit Bids"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (myAdvocateProfile == null) {
                            "Publish your Advocate particulars and upload your Bar Council enrollment documents to unlock Case Market bidding."
                        } else {
                            "Super Admin policy requires Bar Council verification (${myAdvocateProfile.verificationStatus}) before bidding. Upload your Bar ID & Sanad on your Home Workspace."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (complianceConfig.caseMarketEnabled) {
                        PremiumPrimaryButton(
                            text = if (myAdvocateProfile == null) "Setup Advocate Profile" else "Go to Bar Verification",
                            onClick = onOpenVerification,
                            icon = Icons.Filled.VerifiedUser,
                            modifier = Modifier.fillMaxWidth().testTag("market_open_verification_btn")
                        )
                    }
                }
            }
        }

        if (subTab == "FEED") {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search city, practice area, court or brief...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = AppDesignTokens.InputShape,
                colors = AppDesignTokens.outlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(null to "All India", 15 to "≤15 km", 50 to "≤50 km", 150 to "≤150 km").forEach { (km, lbl) ->
                    FilterChip(
                        selected = radiusFilterKm == km,
                        onClick = { radiusFilterKm = km },
                        label = { Text(lbl) }
                    )
                }
            }
            com.example.ui.components.CaseTypeMultiSelectDropdown(
                label = "Filter Case Types (SC / HC / eCourts)",
                selectedValues = selectedAreaFilters,
                onSelectionChanged = { selectedAreaFilters = it },
                placeholder = "All case types • Tap to search & multi-select",
                compactMode = true,
                testTag = "market_case_type_filter"
            )

            when (openRequirementsState) {
                is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 3)
                is UiState.Error -> EmptyStateCard(
                    title = "Could not load open cases",
                    subtitle = openRequirementsState.message,
                    illustrationRes = R.drawable.img_empty_chambers_1797421712140
                )
                is UiState.Success -> {
                    val q = search.trim().lowercase()
                    val filtered = openReqs
                        .map { req ->
                            val dKm = IndiaLegalDirectoryData.calculateDistanceKm(advLat, advLon, req.latitude, req.longitude)
                            req to dKm
                        }
                        .filter { (req, dKm) ->
                            val matchesQ = q.isEmpty() ||
                                req.title.lowercase().contains(q) ||
                                req.description.lowercase().contains(q) ||
                                req.city.lowercase().contains(q) ||
                                req.state.lowercase().contains(q) ||
                                req.practiceArea.lowercase().contains(q)
                            val matchesArea = com.example.core.IndianCaseTypeCatalog.matchesSingleArea(
                                itemArea = req.practiceArea,
                                selectedFilters = selectedAreaFilters
                            )
                            val matchesRadius = radiusFilterKm == null || dKm <= radiusFilterKm!!
                            matchesQ && matchesArea && matchesRadius
                        }
                        .sortedBy { it.second }

                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.Gavel,
                            title = "No open case requirements match filters",
                            subtitle = "Broaden your distance radius or practice area filter to view open briefs across India.",
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(filtered, key = { it.first.id }) { (req, distKm) ->
                                val myExistingBid = myBidsByReqId[req.id]
                                val isOwnPost = req.clientId == currentUserId
                                val urgency = RequirementUrgency.fromWire(req.urgency)
                                val budgetText = if (RequirementBudgetType.fromWire(req.budgetType) == RequirementBudgetType.FIXED) {
                                    "₹${req.budgetMinInr} Fixed"
                                } else {
                                    "₹${req.budgetMinInr} – ₹${req.budgetMaxInr}"
                                }

                                PremiumSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(req.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Text(
                                                    text = "Verified ${req.postedByRole.lowercase().replaceFirstChar { it.uppercase() }} • ${req.city}, ${req.state} • ${formatDistanceKm(distKm)} away",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            PremiumStatusPill(
                                                label = urgency.label,
                                                foreground = if (urgency == RequirementUrgency.URGENT) semantic.error else semantic.onGoldBg,
                                                background = if (urgency == RequirementUrgency.URGENT) semantic.errorBg else semantic.goldBg
                                            )
                                        }

                                        Text(
                                            text = req.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            PremiumStatusPill(req.practiceArea, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                                            PremiumStatusPill(budgetText, semantic.escrow, semantic.escrowBg)
                                            PremiumStatusPill("${req.bidCount} bid(s)", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
                                            if (req.sealAllBids) {
                                                PremiumStatusPill("Sealed", semantic.onGoldBg, semantic.goldBg, icon = Icons.Filled.Lock)
                                            }
                                        }

                                        if (!req.courtType.isNullOrBlank()) {
                                            Text(
                                                text = "Forum: ${req.courtType}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        if (myExistingBid != null) {
                                            Surface(
                                                shape = AppDesignTokens.InputShape,
                                                color = semantic.infoBg.copy(alpha = 0.55f),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "Your Bid: ₹${myExistingBid.proposedFeeInr} • ${myExistingBid.estimatedDays}d (${BidStatus.fromWire(myExistingBid.status).label})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = semantic.info,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }

                                        if (!isOwnPost) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { activeBidTarget = req to distKm },
                                                    enabled = eligibleToBid && (myExistingBid == null || BidStatus.fromWire(myExistingBid.status).isActive()),
                                                    shape = AppDesignTokens.InputShape,
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("adv_bid_btn_${req.id}")
                                                ) {
                                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    val submitLabel = if (myExistingBid != null) {
                                                        "Update My Bid"
                                                    } else if (complianceConfig.caseMarketBidFeeInr <= 0L) {
                                                        "Submit ₹0 Fee Bid"
                                                    } else {
                                                        "Submit Bid (₹${complianceConfig.caseMarketBidFeeInr} Fee)"
                                                    }
                                                    Text(
                                                        text = submitLabel,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = "You posted this brief.",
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
        } else {
            // MY BIDS TAB
            when (myBidsState) {
                is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 3)
                is UiState.Error -> EmptyStateCard(title = "Unable to load bids", subtitle = myBidsState.message)
                is UiState.Success -> {
                    if (myBids.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.Gavel,
                            title = "No submitted bids yet",
                            subtitle = "Browse the Open Cases tab and submit a structured fee & milestone proposal.",
                            actionLabel = "Browse Open Cases",
                            onAction = { subTab = "FEED" },
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    } else {
                        val reqMap = remember(openReqs) { openReqs.associateBy { it.id } }
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(myBids, key = { it.id }) { bid ->
                                val status = BidStatus.fromWire(bid.status)
                                val matchedReq = reqMap[bid.requirementId]
                                val linkedEnquiry = myEnquiries.firstOrNull {
                                    it.sourceBidId == bid.id || it.sourceRequirementId == bid.requirementId
                                }
                                val linkedWorkspaceId = matchedReq?.linkedEnquiryId ?: linkedEnquiry?.id
                                PremiumSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = matchedReq?.title ?: linkedEnquiry?.subject ?: "Requirement ${bid.requirementId.take(10)}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "Bid ₹${bid.proposedFeeInr} • ${bid.estimatedDays}d • ${formatDistanceKm(bid.distanceKmSnapshot)} • ${formatShortDate(bid.updatedAt)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            PremiumStatusPill(
                                                label = status.label,
                                                foreground = when (status) {
                                                    BidStatus.AWARDED -> semantic.escrow
                                                    BidStatus.SHORTLISTED -> semantic.info
                                                    else -> semantic.onGoldBg
                                                },
                                                background = when (status) {
                                                    BidStatus.AWARDED -> semantic.escrowBg
                                                    BidStatus.SHORTLISTED -> semantic.infoBg
                                                    else -> semantic.goldBg
                                                }
                                            )
                                        }
                                        Text(bid.proposalSummary, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        if (!bid.clientNote.isNullOrBlank()) {
                                            Text(
                                                text = "Client Note: ${bid.clientNote}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (status == BidStatus.AWARDED && !linkedWorkspaceId.isNullOrBlank()) {
                                                Button(
                                                    onClick = { onOpenWorkspace(linkedWorkspaceId) },
                                                    shape = AppDesignTokens.InputShape,
                                                    colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Open Matter Workspace", fontWeight = FontWeight.Bold)
                                                }
                                            } else if (status.isActive()) {
                                                if (matchedReq != null) {
                                                    OutlinedButton(
                                                        onClick = { activeBidTarget = matchedReq to bid.distanceKmSnapshot },
                                                        shape = AppDesignTokens.InputShape,
                                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                    ) {
                                                        Text("Edit Bid")
                                                    }
                                                }
                                                OutlinedButton(
                                                    onClick = { onWithdrawBid(bid, matchedReq) },
                                                    shape = AppDesignTokens.InputShape,
                                                    border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                ) {
                                                    Text("Withdraw", color = semantic.error)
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
    }

    val dialogTarget = activeBidTarget
    if (dialogTarget != null) {
        val (req, distKm) = dialogTarget
        SubmitOrEditBidDialog(
            requirement = req,
            existingBid = myBidsByReqId[req.id],
            distanceKm = distKm,
            sealedBidsEnabled = complianceConfig.sealedBidsEnabled,
            bidFeeInr = complianceConfig.caseMarketBidFeeInr,
            sealedBidFeeInr = complianceConfig.caseMarketSealedBidFeeInr,
            platformFeePercent = complianceConfig.caseMarketPlatformFeePercent,
            onDismiss = { activeBidTarget = null },
            onSubmit = { fee, days, summary, milestones, sealed ->
                onSubmitOrUpdateBid(req, fee, days, summary, milestones, sealed)
                activeBidTarget = null
            }
        )
    }
}
