package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.LegalEnquiry
import com.example.data.PlatformComplianceConfig
import com.example.data.ProposedBidMilestone
import com.example.data.RequirementBudgetType
import com.example.data.RequirementStatus
import com.example.data.RequirementUrgency
import com.example.data.VerificationStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.CaseTypeMultiSelectDropdown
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

@OptIn(ExperimentalLayoutApi::class)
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
    hasMoreOpenRequirements: Boolean = false,
    isLoadingMoreOpenRequirements: Boolean = false,
    onLoadMoreOpenRequirements: () -> Unit = {},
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
    onOpenWorkspace: (String) -> Unit,
    onFetchRequirementForBid: (String, (CaseRequirement?) -> Unit) -> Unit = { _, cb -> cb(null) }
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
    var myBidFilter by remember { mutableStateOf("ALL") }
    var activeBidTarget by remember { mutableStateOf<Pair<CaseRequirement, Double>?>(null) }
    var withdrawConfirmTarget by remember { mutableStateOf<Triple<CaseBid, CaseRequirement?, String>?>(null) }
    var loadingBidReqId by remember { mutableStateOf<String?>(null) }

    val advVerified = myAdvocateProfile?.verificationStatus == VerificationStatus.VERIFIED.wireValue
    val eligibleToBid = complianceConfig.caseMarketEnabled &&
        (!complianceConfig.requireVerifiedAdvocateToBid || advVerified)

    val myBids = (myBidsState as? UiState.Success)?.data.orEmpty()
    val myBidsByReqId = remember(myBids) { myBids.associateBy { it.requirementId } }
    val openReqs = (openRequirementsState as? UiState.Success)?.data.orEmpty()
    val advLat = myAdvocateProfile?.latitude ?: activeLocation.latitude
    val advLon = myAdvocateProfile?.longitude ?: activeLocation.longitude

    val filteredOpenReqs = remember(openReqs, search, selectedAreaFilters, radiusFilterKm, advLat, advLon) {
        val q = search.trim().lowercase()
        openReqs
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
    }

    val reqMap = remember(openReqs) { openReqs.associateBy { it.id } }

    // Unified LazyColumn: Hero, Admin-policy status banner, and compact filters scroll smoothly
    // away with the incoming Client/Agent briefs so posts occupy nearly the entire viewport.
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .testTag("advocate_market_feed_list"),
        contentPadding = PaddingValues(
            start = AppSpacing.md,
            end = AppSpacing.md,
            top = AppSpacing.sm,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "market_hero_header") {
            PremiumHeroCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Advocate Case Market",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onHero,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val bidFeeDesc = if (complianceConfig.caseMarketBidFeeInr <= 0L) "₹0 fee" else "₹${complianceConfig.caseMarketBidFeeInr} bid fee"
                            Text(
                                text = "Anonymized briefs • $bidFeeDesc • Direct milestones",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onHeroMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = subTab == "FEED",
                            onClick = { subTab = "FEED" },
                            label = {
                                val countLabel = if (hasMoreOpenRequirements) "${openReqs.size}+" else "${openReqs.size}"
                                Text("Open Cases ($countLabel)")
                            },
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
        }

        if (!eligibleToBid) {
            item(key = "market_eligibility_banner") {
                PremiumSurfaceCard(
                    accentBorder = semantic.warning,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = semantic.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when {
                                    !complianceConfig.caseMarketEnabled -> "Case Market Paused by Super Admin"
                                    myAdvocateProfile == null -> "Complete Advocate Profile to Bid"
                                    else -> "Bar Verification Required (${myAdvocateProfile.verificationStatus})"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (!complianceConfig.caseMarketEnabled) {
                                "Bidding is temporarily paused by platform policy. You can still browse existing briefs and track submitted bids."
                            } else if (myAdvocateProfile == null) {
                                "Set up your Advocate profile and Bar enrollment details to unlock Case Market bidding."
                            } else {
                                "Admin policy requires Bar Council verification before submitting bids. Upload your Bar ID & Sanad on your Home Workspace."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (complianceConfig.caseMarketEnabled) {
                            PremiumPrimaryButton(
                                text = if (myAdvocateProfile == null) "Setup Advocate Profile" else "Go to Bar Verification",
                                onClick = onOpenVerification,
                                icon = Icons.Filled.VerifiedUser,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("market_open_verification_btn")
                            )
                        }
                    }
                }
            }
        }

        if (subTab == "FEED") {
            item(key = "market_compact_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search city, area, court or brief...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("market_search_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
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
                    CaseTypeMultiSelectDropdown(
                        label = "Case Types (SC / HC / eCourts)",
                        selectedValues = selectedAreaFilters,
                        onSelectionChanged = { selectedAreaFilters = it },
                        placeholder = "All case types • Tap to filter",
                        compactMode = true,
                        testTag = "market_case_type_filter"
                    )
                    if (openRequirementsState is UiState.Success && openReqs.isNotEmpty()) {
                        Text(
                            text = "Showing ${filteredOpenReqs.size} of ${openReqs.size}${if (hasMoreOpenRequirements) "+" else ""} open case brief(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }

            when (openRequirementsState) {
                is UiState.Loading -> {
                    item(key = "market_feed_loading") {
                        PremiumShimmerLoadingList(itemCount = 3)
                    }
                }

                is UiState.Error -> {
                    item(key = "market_feed_error") {
                        EmptyStateCard(
                            title = "Could not load open cases",
                            subtitle = openRequirementsState.message,
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    }
                }

                is UiState.Success -> {
                    if (filteredOpenReqs.isEmpty()) {
                        item(key = "market_feed_empty") {
                            EmptyStateCard(
                                icon = Icons.Filled.Gavel,
                                title = "No open case requirements match filters",
                                subtitle = "Broaden your distance radius or practice area filter to view open briefs across India.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        items(filteredOpenReqs, key = { it.first.id }) { (req, distKm) ->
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
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = req.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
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
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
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
                                        val existingBidStatus = myExistingBid?.let { BidStatus.fromWire(it.status) }
                                        val linkedFeedEnquiry = myExistingBid?.let { b ->
                                            myEnquiries.firstOrNull { it.sourceBidId == b.id || it.sourceRequirementId == req.id }
                                        }
                                        val feedWorkspaceId = req.linkedEnquiryId ?: linkedFeedEnquiry?.id

                                        when {
                                            existingBidStatus == BidStatus.AWARDED -> {
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Surface(
                                                        shape = AppDesignTokens.InputShape,
                                                        color = semantic.escrowBg.copy(alpha = 0.6f),
                                                        border = BorderStroke(0.8.dp, semantic.escrow.copy(alpha = 0.4f)),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Icon(Icons.Filled.Lock, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(14.dp))
                                                            Text(
                                                                text = "Awarded — bid editing & withdrawal locked.",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = semantic.escrow
                                                            )
                                                        }
                                                    }
                                                    if (!feedWorkspaceId.isNullOrBlank()) {
                                                        Button(
                                                            onClick = { onOpenWorkspace(feedWorkspaceId) },
                                                            shape = AppDesignTokens.InputShape,
                                                            colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                                        ) {
                                                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(6.dp))
                                                            Text("Open Matter Workspace", fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                            }
                                            existingBidStatus == BidStatus.NOT_SELECTED || existingBidStatus == BidStatus.MODERATED_REMOVED -> {
                                                Text(
                                                    text = "Proposal status: ${existingBidStatus.label}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            myExistingBid != null && existingBidStatus?.isActive() == true && req.status == RequirementStatus.OPEN.wireValue -> {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Button(
                                                        onClick = { activeBidTarget = req to distKm },
                                                        shape = AppDesignTokens.InputShape,
                                                        modifier = Modifier
                                                            .weight(1.1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("adv_bid_btn_${req.id}")
                                                    ) {
                                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Edit My Bid", fontWeight = FontWeight.Bold, maxLines = 1)
                                                    }
                                                    OutlinedButton(
                                                        onClick = { withdrawConfirmTarget = Triple(myExistingBid, req, req.title) },
                                                        shape = AppDesignTokens.InputShape,
                                                        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.55f)),
                                                        modifier = Modifier
                                                            .weight(0.9f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("adv_withdraw_feed_btn_${req.id}")
                                                    ) {
                                                        Text("Withdraw", color = semantic.error, maxLines = 1)
                                                    }
                                                }
                                            }
                                            else -> {
                                                val isResubmit = existingBidStatus == BidStatus.WITHDRAWN
                                                Button(
                                                    onClick = { activeBidTarget = req to distKm },
                                                    enabled = eligibleToBid && req.status == RequirementStatus.OPEN.wireValue,
                                                    shape = AppDesignTokens.InputShape,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .testTag("adv_bid_btn_${req.id}")
                                                ) {
                                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    val submitLabel = when {
                                                        isResubmit -> "Re-Submit Bid"
                                                        complianceConfig.caseMarketBidFeeInr <= 0L -> "Submit ₹0 Fee Bid"
                                                        else -> "Submit Bid (₹${complianceConfig.caseMarketBidFeeInr} Fee)"
                                                    }
                                                    Text(text = submitLabel, fontWeight = FontWeight.Bold)
                                                }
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

                        if (hasMoreOpenRequirements) {
                            item(key = "market_load_more") {
                                OutlinedButton(
                                    onClick = onLoadMoreOpenRequirements,
                                    enabled = !isLoadingMoreOpenRequirements,
                                    shape = AppDesignTokens.InputShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("market_load_more_btn")
                                ) {
                                    if (isLoadingMoreOpenRequirements) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Loading more cases...")
                                    } else {
                                        Icon(Icons.Filled.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Load More Open Cases", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // MY BIDS TAB (same unified scrollable LazyColumn for maximum vertical space)
            when (myBidsState) {
                is UiState.Loading -> {
                    item(key = "my_bids_loading") {
                        PremiumShimmerLoadingList(itemCount = 3)
                    }
                }

                is UiState.Error -> {
                    item(key = "my_bids_error") {
                        EmptyStateCard(title = "Unable to load bids", subtitle = myBidsState.message)
                    }
                }

                is UiState.Success -> {
                    if (myBids.isEmpty()) {
                        item(key = "my_bids_empty") {
                            EmptyStateCard(
                                icon = Icons.Filled.Gavel,
                                title = "No submitted bids yet",
                                subtitle = "Browse the Open Cases tab and submit a structured fee & milestone proposal.",
                                actionLabel = "Browse Open Cases",
                                onAction = { subTab = "FEED" },
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        val activeCount = myBids.count { BidStatus.fromWire(it.status).isActive() }
                        val shortlistedCount = myBids.count { BidStatus.fromWire(it.status) == BidStatus.SHORTLISTED }
                        val awardedCount = myBids.count { BidStatus.fromWire(it.status) == BidStatus.AWARDED }
                        val withdrawnCount = myBids.count { BidStatus.fromWire(it.status) == BidStatus.WITHDRAWN }
                        val notSelectedCount = myBids.count { BidStatus.fromWire(it.status) == BidStatus.NOT_SELECTED }

                        item(key = "my_bids_filter_row") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "ALL" to "All (${myBids.size})",
                                    "ACTIVE" to "Active ($activeCount)",
                                    "SHORTLISTED" to "Shortlisted ($shortlistedCount)",
                                    "AWARDED" to "Awarded ($awardedCount)",
                                    "WITHDRAWN" to "Withdrawn ($withdrawnCount)",
                                    "NOT_SELECTED" to "Declined ($notSelectedCount)"
                                ).forEach { (key, label) ->
                                    FilterChip(
                                        selected = myBidFilter == key,
                                        onClick = { myBidFilter = key },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("my_bids_filter_$key")
                                    )
                                }
                            }
                        }

                        val filteredMyBids = myBids.filter { b ->
                            val st = BidStatus.fromWire(b.status)
                            when (myBidFilter) {
                                "ACTIVE" -> st.isActive()
                                "SHORTLISTED" -> st == BidStatus.SHORTLISTED
                                "AWARDED" -> st == BidStatus.AWARDED
                                "WITHDRAWN" -> st == BidStatus.WITHDRAWN
                                "NOT_SELECTED" -> st == BidStatus.NOT_SELECTED
                                else -> true
                            }
                        }

                        if (filteredMyBids.isEmpty()) {
                            item(key = "my_bids_filtered_empty") {
                                EmptyStateCard(
                                    icon = Icons.Filled.Gavel,
                                    title = "No bids in this filter",
                                    subtitle = "Select 'All' to view every submitted, withdrawn, or awarded proposal."
                                )
                            }
                        } else {
                            items(filteredMyBids, key = { it.id }) { bid ->
                                val status = BidStatus.fromWire(bid.status)
                                val matchedReq = reqMap[bid.requirementId]
                                val linkedEnquiry = myEnquiries.firstOrNull {
                                    it.sourceBidId == bid.id || it.sourceRequirementId == bid.requirementId
                                }
                                val linkedWorkspaceId = matchedReq?.linkedEnquiryId ?: linkedEnquiry?.id
                                val displayTitle = matchedReq?.title ?: linkedEnquiry?.subject ?: "Requirement ${bid.requirementId.take(10)}"
                                val reqIsOpenOrUnknown = matchedReq == null || matchedReq.status == RequirementStatus.OPEN.wireValue
                                val isLoadingThisReq = loadingBidReqId == bid.requirementId

                                val openBidEditor: () -> Unit = {
                                    if (matchedReq != null) {
                                        activeBidTarget = matchedReq to bid.distanceKmSnapshot
                                    } else {
                                        loadingBidReqId = bid.requirementId
                                        onFetchRequirementForBid(bid.requirementId) { loadedReq ->
                                            loadingBidReqId = null
                                            if (loadedReq != null) {
                                                val loadedStatus = RequirementStatus.fromWire(loadedReq.status)
                                                if (loadedStatus == RequirementStatus.OPEN) {
                                                    activeBidTarget = loadedReq to bid.distanceKmSnapshot
                                                }
                                            }
                                        }
                                    }
                                }

                                PremiumSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    text = displayTitle,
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
                                                    BidStatus.WITHDRAWN, BidStatus.NOT_SELECTED, BidStatus.MODERATED_REMOVED -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    BidStatus.PENDING -> semantic.onGoldBg
                                                },
                                                background = when (status) {
                                                    BidStatus.AWARDED -> semantic.escrowBg
                                                    BidStatus.SHORTLISTED -> semantic.infoBg
                                                    BidStatus.WITHDRAWN, BidStatus.NOT_SELECTED, BidStatus.MODERATED_REMOVED -> MaterialTheme.colorScheme.surfaceVariant
                                                    BidStatus.PENDING -> semantic.goldBg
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
                                        if (status == BidStatus.AWARDED) {
                                            Surface(
                                                shape = AppDesignTokens.InputShape,
                                                color = semantic.escrowBg.copy(alpha = 0.6f),
                                                border = BorderStroke(0.8.dp, semantic.escrow.copy(alpha = 0.35f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(14.dp))
                                                    Text(
                                                        text = "Awarded — editing & withdrawal locked.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = semantic.escrow
                                                    )
                                                }
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            when {
                                                status == BidStatus.AWARDED && !linkedWorkspaceId.isNullOrBlank() -> {
                                                    Button(
                                                        onClick = { onOpenWorkspace(linkedWorkspaceId) },
                                                        shape = AppDesignTokens.InputShape,
                                                        colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("my_bid_workspace_btn_${bid.id}")
                                                    ) {
                                                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Open Matter Workspace", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                                status.isActive() && reqIsOpenOrUnknown -> {
                                                    OutlinedButton(
                                                        onClick = openBidEditor,
                                                        enabled = !isLoadingThisReq,
                                                        shape = AppDesignTokens.InputShape,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("my_bid_edit_btn_${bid.id}")
                                                    ) {
                                                        if (isLoadingThisReq) {
                                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                            Spacer(Modifier.width(6.dp))
                                                            Text("Loading...")
                                                        } else {
                                                            Text("Edit Bid")
                                                        }
                                                    }
                                                    OutlinedButton(
                                                        onClick = { withdrawConfirmTarget = Triple(bid, matchedReq, displayTitle) },
                                                        shape = AppDesignTokens.InputShape,
                                                        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("my_bid_withdraw_btn_${bid.id}")
                                                    ) {
                                                        Text("Withdraw", color = semantic.error)
                                                    }
                                                }
                                                status == BidStatus.WITHDRAWN && reqIsOpenOrUnknown -> {
                                                    OutlinedButton(
                                                        onClick = openBidEditor,
                                                        enabled = eligibleToBid && !isLoadingThisReq,
                                                        shape = AppDesignTokens.InputShape,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 48.dp)
                                                            .testTag("my_bid_resubmit_btn_${bid.id}")
                                                    ) {
                                                        if (isLoadingThisReq) {
                                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                            Spacer(Modifier.width(6.dp))
                                                            Text("Loading...")
                                                        } else {
                                                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(6.dp))
                                                            Text("Re-Submit Bid", fontWeight = FontWeight.SemiBold)
                                                        }
                                                    }
                                                }
                                                status.isActive() && !reqIsOpenOrUnknown -> {
                                                    Text(
                                                        text = "Bidding closed on this requirement.",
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

    val withdrawTarget = withdrawConfirmTarget
    if (withdrawTarget != null) {
        val (bid, req, title) = withdrawTarget
        WithdrawBidConfirmDialog(
            bid = bid,
            requirementTitle = title,
            onDismiss = { withdrawConfirmTarget = null },
            onConfirmWithdraw = {
                onWithdrawBid(bid, req)
                withdrawConfirmTarget = null
            }
        )
    }
}
