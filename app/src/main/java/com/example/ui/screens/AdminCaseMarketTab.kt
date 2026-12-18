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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.core.AdminReportsEngine
import com.example.core.IndiaLegalDirectoryData
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.BidStatus
import com.example.data.CaseBid
import com.example.data.CaseRequirement
import com.example.data.PlatformComplianceConfig
import com.example.data.RequirementBudgetType
import com.example.data.RequirementStatus
import com.example.data.VerificationStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumKpiTile
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.formatDistanceKm
import com.example.ui.components.formatShortDate
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.appColors
import java.util.Locale
import kotlin.math.roundToLong

private enum class AdminMarketSubTab(val label: String) {
    BRIEFS("Briefs"),
    ALL_BIDS("All Bids"),
    FEES_AND_RULES("Fees & Rules")
}

private enum class AdminBriefSort(val label: String) {
    NEWEST("Newest"),
    MOST_BIDS("Most Bids"),
    HIGHEST_BUDGET("Highest Budget")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCaseMarketTab(
    requirements: List<CaseRequirement>,
    allBids: List<CaseBid>,
    advocates: List<AdvocateProfile>,
    reviews: List<AdvocateReview>,
    complianceConfig: PlatformComplianceConfig,
    onSaveCompliance: (PlatformComplianceConfig) -> Unit,
    onModerateRequirement: (CaseRequirement, RequirementStatus, String) -> Unit,
    onDeleteRequirement: (CaseRequirement) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var activeSubTab by remember { mutableStateOf(AdminMarketSubTab.BRIEFS) }
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var briefSort by remember { mutableStateOf(AdminBriefSort.NEWEST) }
    var bidStatusFilter by remember { mutableStateOf("ALL") }

    // Live ID-backed dialog targets so real-time updates keep dialogs fresh
    var inspectingReqId by remember { mutableStateOf<String?>(null) }
    var moderatingReqTarget by remember { mutableStateOf<Pair<String, RequirementStatus>?>(null) }
    var moderationReason by remember { mutableStateOf("") }
    var deletingReqId by remember { mutableStateOf<String?>(null) }

    val advMap = remember(advocates) { advocates.associateBy { it.id } }
    val revMap = remember(reviews) { reviews.groupBy { it.advocateId } }
    val reqMap = remember(requirements) { requirements.associateBy { it.id } }
    val bidsByReq = remember(allBids) { allBids.groupBy { it.requirementId } }

    // Aggregate Metrics
    val openCount = remember(requirements) { requirements.count { it.status == RequirementStatus.OPEN.wireValue } }
    val awardedReqs = remember(requirements) { requirements.filter { it.status == RequirementStatus.AWARDED.wireValue } }
    val activeBidsCount = remember(allBids) { allBids.count { BidStatus.fromWire(it.status).isActive() } }
    val awardedVolumeInr = remember(awardedReqs, allBids) {
        val bidById = allBids.associateBy { it.id }
        awardedReqs.sumOf { req ->
            bidById[req.awardedBidId]?.proposedFeeInr ?: req.budgetMaxInr
        }
    }
    val estPlatformFeesInr = remember(requirements, allBids, complianceConfig) {
        val postFees = requirements.sumOf { it.platformPostingFeeInr }
        val bidFees = allBids.sumOf { it.platformBidFeeInr }
        val awardCut = allBids.filter { it.status == BidStatus.AWARDED.wireValue }.sumOf { b ->
            val pct = if (b.platformFeePercentSnapshot > 0.0) b.platformFeePercentSnapshot else complianceConfig.caseMarketPlatformFeePercent
            (b.proposedFeeInr * (pct / 100.0)).roundToLong()
        }
        postFees + bidFees + awardCut
    }

    val q = search.trim().lowercase()
    val filteredReqs = remember(requirements, statusFilter, briefSort, q, bidsByReq) {
        requirements.filter { req ->
            val stOk = statusFilter == "ALL" || req.status == statusFilter
            val qOk = q.isEmpty() ||
                req.title.lowercase().contains(q) ||
                req.clientDisplayName.lowercase().contains(q) ||
                req.city.lowercase().contains(q) ||
                req.state.lowercase().contains(q) ||
                req.practiceArea.lowercase().contains(q) ||
                req.id.lowercase().contains(q)
            stOk && qOk
        }.let { list ->
            when (briefSort) {
                AdminBriefSort.NEWEST -> list.sortedByDescending { it.createdAt?.seconds ?: 0L }
                AdminBriefSort.MOST_BIDS -> list.sortedByDescending { bidsByReq[it.id]?.size ?: 0 }
                AdminBriefSort.HIGHEST_BUDGET -> list.sortedByDescending { it.budgetMaxInr }
            }
        }
    }

    val filteredBids = remember(allBids, bidStatusFilter, q, reqMap) {
        allBids.filter { bid ->
            val parentTitle = reqMap[bid.requirementId]?.title.orEmpty()
            val stOk = bidStatusFilter == "ALL" || bid.status == bidStatusFilter
            val qOk = q.isEmpty() ||
                bid.advocateName.lowercase().contains(q) ||
                bid.advocateCity.lowercase().contains(q) ||
                bid.advocateEnrollmentNumber.lowercase().contains(q) ||
                parentTitle.lowercase().contains(q)
            stOk && qOk
        }.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
    ) {
        // Hero Header with Live Market & Platform Fee Status
        item {
            PremiumHeroCard(contentPadding = PaddingValues(AppSpacing.md)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Storefront, contentDescription = null, tint = semantic.goldBright)
                            Text(
                                text = "Case Market Desk",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onHero
                            )
                        }
                        PremiumStatusPill(
                            label = if (complianceConfig.caseMarketEnabled) "LIVE" else "PAUSED",
                            foreground = Color.White,
                            background = if (complianceConfig.caseMarketEnabled) semantic.escrow else semantic.error
                        )
                    }
                    Text(
                        text = "Inspect unsealed bids, configure platform fees & rules, moderate briefs, and monitor awards in real time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onHeroMuted
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PremiumStatusPill(
                            label = "Post: ${AdminReportsEngine.formatInr(complianceConfig.caseMarketPostingFeeInr)}",
                            foreground = semantic.goldBright,
                            background = Color.White.copy(alpha = 0.14f)
                        )
                        PremiumStatusPill(
                            label = "Bid: ${AdminReportsEngine.formatInr(complianceConfig.caseMarketBidFeeInr)}",
                            foreground = semantic.goldBright,
                            background = Color.White.copy(alpha = 0.14f)
                        )
                        PremiumStatusPill(
                            label = "Award: ${String.format(Locale.US, "%.1f", complianceConfig.caseMarketPlatformFeePercent)}%",
                            foreground = semantic.goldBright,
                            background = Color.White.copy(alpha = 0.14f)
                        )
                    }
                }
            }
        }

        // 2x2 KPI Summary Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PremiumKpiTile(
                        label = "Open Briefs",
                        value = "$openCount",
                        icon = Icons.Filled.Gavel,
                        tint = MaterialTheme.colorScheme.primary,
                        tintBg = MaterialTheme.colorScheme.primaryContainer,
                        subtitle = "${requirements.size} total briefs",
                        modifier = Modifier.weight(1f)
                    )
                    PremiumKpiTile(
                        label = "Active Bids",
                        value = "$activeBidsCount",
                        icon = Icons.Filled.CheckCircle,
                        tint = semantic.info,
                        tintBg = semantic.infoBg,
                        subtitle = "${allBids.size} all-time bids",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PremiumKpiTile(
                        label = "Awarded Value",
                        value = AdminReportsEngine.formatInr(awardedVolumeInr),
                        icon = Icons.Filled.VerifiedUser,
                        tint = semantic.escrow,
                        tintBg = semantic.escrowBg,
                        subtitle = "${awardedReqs.size} awarded",
                        modifier = Modifier.weight(1f)
                    )
                    PremiumKpiTile(
                        label = "Platform Fees",
                        value = AdminReportsEngine.formatInr(estPlatformFeesInr),
                        icon = Icons.Filled.Payments,
                        tint = semantic.onGoldBg,
                        tintBg = semantic.goldBg,
                        subtitle = if (complianceConfig.hasAnyCaseMarketFee) "Custom fee active" else "₹0 BCI Rule 36",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Clean 3-Tab Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeSubTab == AdminMarketSubTab.BRIEFS,
                    onClick = { activeSubTab = AdminMarketSubTab.BRIEFS },
                    label = { Text("Briefs (${requirements.size})") },
                    modifier = Modifier.testTag("admin_market_subtab_briefs")
                )
                FilterChip(
                    selected = activeSubTab == AdminMarketSubTab.ALL_BIDS,
                    onClick = { activeSubTab = AdminMarketSubTab.ALL_BIDS },
                    label = { Text("All Bids (${allBids.size})") },
                    modifier = Modifier.testTag("admin_market_subtab_bids")
                )
                FilterChip(
                    selected = activeSubTab == AdminMarketSubTab.FEES_AND_RULES,
                    onClick = { activeSubTab = AdminMarketSubTab.FEES_AND_RULES },
                    label = { Text("Fees & Rules") },
                    leadingIcon = { Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("admin_market_subtab_fees")
                )
            }
        }

        if (activeSubTab == AdminMarketSubTab.FEES_AND_RULES) {
            item {
                AdminCaseMarketFeesAndRulesTab(
                    complianceConfig = complianceConfig,
                    onSaveCompliance = onSaveCompliance,
                    onShowMessage = onShowMessage
                )
            }
        } else {
            // Shared Search Bar for Briefs & Bids
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = {
                        Text(
                            if (activeSubTab == AdminMarketSubTab.BRIEFS) {
                                "Search briefs by title, client, city, practice..."
                            } else {
                                "Search bids by advocate, brief title, city, Bar ID..."
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("admin_case_market_search_input")
                )
            }

            if (activeSubTab == AdminMarketSubTab.BRIEFS) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "ALL" to "All (${requirements.size})",
                                "OPEN" to "Open ($openCount)",
                                "AWARDED" to "Awarded (${awardedReqs.size})",
                                "CLOSED" to "Closed (${requirements.count { it.status == RequirementStatus.CLOSED.wireValue }})",
                                "MODERATED_REMOVED" to "Moderated (${requirements.count { it.status == RequirementStatus.MODERATED_REMOVED.wireValue }})"
                            ).forEach { (k, lbl) ->
                                FilterChip(selected = statusFilter == k, onClick = { statusFilter = k }, label = { Text(lbl) })
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sort:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AdminBriefSort.entries.forEach { sortOpt ->
                                FilterChip(selected = briefSort == sortOpt, onClick = { briefSort = sortOpt }, label = { Text(sortOpt.label) })
                            }
                        }
                    }
                }

                if (filteredReqs.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Gavel,
                            title = "No matching Case Market briefs",
                            subtitle = "Requirements posted by Clients & Agents appear here in real time for governance & unsealed bid inspection.",
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    }
                } else {
                    items(filteredReqs, key = { it.id }) { req ->
                        val st = RequirementStatus.fromWire(req.status)
                        val reqBids = bidsByReq[req.id].orEmpty()
                        val reqActiveBidsCount = reqBids.count { BidStatus.fromWire(it.status).isActive() }
                        val budgetText = if (RequirementBudgetType.fromWire(req.budgetType) == RequirementBudgetType.FIXED) {
                            "${AdminReportsEngine.formatInr(req.budgetMinInr)} Fixed"
                        } else {
                            "${AdminReportsEngine.formatInr(req.budgetMinInr)} – ${AdminReportsEngine.formatInr(req.budgetMaxInr)}"
                        }

                        PremiumSurfaceCard(
                            accentBorder = if (st == RequirementStatus.AWARDED) semantic.escrow.copy(alpha = 0.45f) else null,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(req.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${req.clientDisplayName} (${req.postedByRole}) • ${req.city}, ${req.state} • ${formatShortDate(req.createdAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    PremiumStatusPill(
                                        label = st.label,
                                        foreground = when (st) {
                                            RequirementStatus.AWARDED -> semantic.escrow
                                            RequirementStatus.MODERATED_REMOVED -> semantic.error
                                            RequirementStatus.OPEN -> MaterialTheme.colorScheme.primary
                                            else -> semantic.warning
                                        },
                                        background = when (st) {
                                            RequirementStatus.AWARDED -> semantic.escrowBg
                                            RequirementStatus.MODERATED_REMOVED -> semantic.errorBg
                                            RequirementStatus.OPEN -> MaterialTheme.colorScheme.primaryContainer
                                            else -> semantic.warningBg
                                        }
                                    )
                                }
                                Text(req.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PremiumStatusPill(req.practiceArea, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
                                    PremiumStatusPill(budgetText, semantic.escrow, semantic.escrowBg)
                                    PremiumStatusPill(
                                        label = if (reqActiveBidsCount != reqBids.size) "$reqActiveBidsCount active / ${reqBids.size} total bids" else "${reqBids.size} bid(s)",
                                        foreground = semantic.onGoldBg,
                                        background = semantic.goldBg
                                    )
                                    if (req.sealAllBids) {
                                        PremiumStatusPill("Sealed", semantic.onGoldBg, semantic.goldBg, icon = Icons.Filled.Lock)
                                    }
                                }
                                if (!req.moderationReason.isNullOrBlank()) {
                                    Text(
                                        text = "Moderation note: ${req.moderationReason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.error
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { inspectingReqId = req.id },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Bids (${reqBids.size})", maxLines = 1)
                                    }
                                    if (st == RequirementStatus.OPEN) {
                                        OutlinedButton(
                                            onClick = {
                                                moderationReason = "Closed by Super Admin moderation"
                                                moderatingReqTarget = req.id to RequirementStatus.MODERATED_REMOVED
                                            },
                                            shape = AppDesignTokens.InputShape,
                                            border = BorderStroke(1.dp, semantic.warning),
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Block, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Moderate", color = semantic.warning, maxLines = 1)
                                        }
                                    } else if (st == RequirementStatus.CLOSED || st == RequirementStatus.MODERATED_REMOVED || st == RequirementStatus.CANCELLED) {
                                        OutlinedButton(
                                            onClick = {
                                                moderationReason = "Restored by Super Admin"
                                                moderatingReqTarget = req.id to RequirementStatus.OPEN
                                            },
                                            shape = AppDesignTokens.InputShape,
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Restore", maxLines = 1)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { deletingReqId = req.id },
                                        shape = AppDesignTokens.InputShape,
                                        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Filled.DeleteForever, contentDescription = "Delete requirement", tint = semantic.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // ALL BIDS SUB-TAB
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "ALL" to "All (${allBids.size})",
                            BidStatus.PENDING.wireValue to "Submitted",
                            BidStatus.SHORTLISTED.wireValue to "Shortlisted",
                            BidStatus.AWARDED.wireValue to "Awarded",
                            BidStatus.MODERATED_REMOVED.wireValue to "Moderated",
                            BidStatus.WITHDRAWN.wireValue to "Withdrawn"
                        ).forEach { (k, lbl) ->
                            FilterChip(selected = bidStatusFilter == k, onClick = { bidStatusFilter = k }, label = { Text(lbl) })
                        }
                    }
                }

                if (filteredBids.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Gavel,
                            title = "No matching bids found",
                            subtitle = "Submitted Advocate proposals across all Case Market requirements appear here for Super Admin review.",
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    }
                } else {
                    items(filteredBids, key = { it.id }) { bid ->
                        val parentReq = reqMap[bid.requirementId]
                        val bStatus = BidStatus.fromWire(bid.status)
                        val adv = advMap[bid.advocateId]
                        val verified = adv?.verificationStatus == VerificationStatus.VERIFIED.wireValue || bid.advocateVerified
                        val activePct = if (bid.platformFeePercentSnapshot > 0.0) bid.platformFeePercentSnapshot else complianceConfig.caseMarketPlatformFeePercent
                        val feeCut = (bid.proposedFeeInr * (activePct / 100.0)).roundToLong()

                        PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(bid.advocateName.ifBlank { "Enrolled Advocate" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            if (verified) {
                                                Icon(Icons.Filled.VerifiedUser, contentDescription = "Verified", tint = semantic.escrow, modifier = Modifier.size(15.dp))
                                            }
                                            if (bid.isSealed) {
                                                Icon(Icons.Filled.Lock, contentDescription = "Sealed bid", tint = semantic.gold, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                        Text(
                                            text = "Brief: ${parentReq?.title ?: bid.requirementId}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    PremiumStatusPill(
                                        label = bStatus.label,
                                        foreground = when (bStatus) {
                                            BidStatus.AWARDED -> semantic.escrow
                                            BidStatus.SHORTLISTED -> semantic.info
                                            BidStatus.MODERATED_REMOVED -> semantic.error
                                            else -> semantic.onGoldBg
                                        },
                                        background = when (bStatus) {
                                            BidStatus.AWARDED -> semantic.escrowBg
                                            BidStatus.SHORTLISTED -> semantic.infoBg
                                            BidStatus.MODERATED_REMOVED -> semantic.errorBg
                                            else -> semantic.goldBg
                                        }
                                    )
                                }

                                Text(
                                    text = buildString {
                                        append(AdminReportsEngine.formatInr(bid.proposedFeeInr))
                                        append(" • ${bid.estimatedDays}d")
                                        if (activePct > 0.0) {
                                            append(" • Platform ${String.format(Locale.US, "%.1f", activePct)}% (${AdminReportsEngine.formatInr(feeCut)})")
                                        }
                                        append(" • ${bid.advocateCity}, ${bid.advocateState}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(bid.proposalSummary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)

                                if (parentReq != null) {
                                    OutlinedButton(
                                        onClick = { inspectingReqId = parentReq.id },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Inspect Parent Brief & All Bids", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Live-Synced Unsealed Bids Inspector Dialog
    val inspectTarget = inspectingReqId?.let { reqMap[it] }
    if (inspectTarget != null) {
        val bids = bidsByReq[inspectTarget.id].orEmpty()
        AlertDialog(
            onDismissRequest = { inspectingReqId = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Unsealed Bids: ${inspectTarget.title}", fontWeight = FontWeight.Bold)
                    Text(
                        text = "${inspectTarget.clientDisplayName} (${inspectTarget.postedByRole}) • ${inspectTarget.city}, ${inspectTarget.state}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (inspectTarget.status == RequirementStatus.AWARDED.wireValue && !inspectTarget.linkedEnquiryId.isNullOrBlank()) {
                        Surface(
                            shape = AppDesignTokens.InputShape,
                            color = semantic.escrowBg,
                            border = BorderStroke(0.8.dp, semantic.escrow.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Awarded Workspace ID: ${inspectTarget.linkedEnquiryId}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.escrow,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (bids.isEmpty()) {
                        Text("No bids submitted for this requirement yet.")
                    } else {
                        bids.forEach { b ->
                            val bStatus = BidStatus.fromWire(b.status)
                            val adv = advMap[b.advocateId]
                            val revs = revMap[b.advocateId].orEmpty()
                            val rating = if (revs.isNotEmpty()) revs.map { it.rating.toDouble() }.average() else b.advocateRating
                            val dist = IndiaLegalDirectoryData.calculateDistanceKm(
                                inspectTarget.latitude,
                                inspectTarget.longitude,
                                adv?.latitude ?: b.advocateLatitude,
                                adv?.longitude ?: b.advocateLongitude
                            )
                            val resolvedPhone = b.advocateContactPhone?.takeIf { it.isNotBlank() }
                                ?: adv?.professionalContact?.takeUnless { it.contains("@") }
                                ?: "—"
                            val resolvedEmail = b.advocateContactEmail?.takeIf { it.isNotBlank() }
                                ?: adv?.professionalContact?.takeIf { it.contains("@") }
                                ?: "—"

                            Surface(
                                shape = AppDesignTokens.InputShape,
                                color = semantic.cardSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (bStatus == BidStatus.AWARDED) semantic.escrow else semantic.cardBorder
                                )
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(b.advocateName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            if (adv?.verificationStatus == VerificationStatus.VERIFIED.wireValue || b.advocateVerified) {
                                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(14.dp))
                                            }
                                            if (b.isSealed) {
                                                Icon(Icons.Filled.Lock, contentDescription = "Sealed", tint = semantic.gold, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                        PremiumStatusPill(
                                            label = bStatus.label,
                                            foreground = if (bStatus == BidStatus.AWARDED) semantic.escrow else MaterialTheme.colorScheme.primary,
                                            background = if (bStatus == BidStatus.AWARDED) semantic.escrowBg else MaterialTheme.colorScheme.primaryContainer
                                        )
                                    }
                                    Text(
                                        text = "${AdminReportsEngine.formatInr(b.proposedFeeInr)} (${b.estimatedDays}d) • ${formatDistanceKm(dist)} • ${String.format(Locale.US, "%.1f", rating)}★",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (b.advocateChamberAddress.isNotBlank()) {
                                        Text("Chamber: ${b.advocateChamberAddress}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text("Contact: $resolvedPhone | $resolvedEmail", style = MaterialTheme.typography.labelSmall)
                                    Text(b.proposalSummary, style = MaterialTheme.typography.bodySmall)
                                    if (b.proposedMilestones.isNotEmpty()) {
                                        HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.6f))
                                        Text(
                                            text = "Milestones (${b.proposedMilestones.size}):",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        b.proposedMilestones.forEach { ms ->
                                            Text(
                                                text = "• ${ms.orderIndex}. ${ms.title} — ${AdminReportsEngine.formatInr(ms.amountInr)}${ms.dueLabel?.let { " ($it)" }.orEmpty()}",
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
            },
            confirmButton = {
                TextButton(onClick = { inspectingReqId = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
            }
        )
    }

    // Live-Synced Moderation Dialog with Quick Reason Chips
    val modPair = moderatingReqTarget?.let { (id, st) -> reqMap[id]?.let { it to st } }
    if (modPair != null) {
        val (req, targetStatus) = modPair
        AlertDialog(
            onDismissRequest = { moderatingReqTarget = null },
            title = { Text("${if (targetStatus == RequirementStatus.OPEN) "Restore" else "Moderate"} Requirement", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Requirement: ${req.title}", fontWeight = FontWeight.SemiBold)
                    if (targetStatus != RequirementStatus.OPEN) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "Spam / Test Posting",
                                "Incomplete Legal Details",
                                "BCI Rule 36 Policy",
                                "Duplicate Brief"
                            ).forEach { preset ->
                                FilterChip(
                                    selected = moderationReason == preset,
                                    onClick = { moderationReason = preset },
                                    label = { Text(preset) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = moderationReason,
                        onValueChange = { moderationReason = it },
                        label = { Text("Admin Reason / Audit Note") },
                        minLines = 2,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onModerateRequirement(req, targetStatus, moderationReason.trim().ifBlank { "Updated by Super Admin" })
                        moderatingReqTarget = null
                    },
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { moderatingReqTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
            }
        )
    }

    // Live-Synced Delete Confirmation Dialog
    val delTarget = deletingReqId?.let { reqMap[it] }
    if (delTarget != null) {
        val hasLinkedWorkspace = delTarget.status == RequirementStatus.AWARDED.wireValue && !delTarget.linkedEnquiryId.isNullOrBlank()
        AlertDialog(
            onDismissRequest = { deletingReqId = null },
            title = { Text("Delete Requirement & Linked Bids?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Permanently remove \"${delTarget.title}\" and all its submitted bids from Firestore?")
                    if (hasLinkedWorkspace) {
                        Text(
                            text = "Note: This brief is already AWARDED (Workspace ${delTarget.linkedEnquiryId}). Deleting it only removes the Case Market listing & bids, not the active Matter Workspace.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.warning
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRequirement(delTarget)
                        deletingReqId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Delete Forever") }
            },
            dismissButton = {
                TextButton(onClick = { deletingReqId = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
            }
        )
    }
}
