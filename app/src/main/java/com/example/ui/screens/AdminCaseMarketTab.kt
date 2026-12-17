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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.IndiaLegalDirectoryData
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.BidStatus
import com.example.data.CaseBid
import com.example.data.CaseRequirement
import com.example.data.PlatformComplianceConfig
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
    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var marketEnabled by remember(complianceConfig) { mutableStateOf(complianceConfig.caseMarketEnabled) }
    var requireVerified by remember(complianceConfig) { mutableStateOf(complianceConfig.requireVerifiedAdvocateToBid) }
    var sealedEnabled by remember(complianceConfig) { mutableStateOf(complianceConfig.sealedBidsEnabled) }
    var revealContact by remember(complianceConfig) { mutableStateOf(complianceConfig.revealBidderContactBeforeAward) }
    var maxReqsText by remember(complianceConfig) { mutableStateOf(complianceConfig.maxOpenRequirementsPerClient.toString()) }
    var maxBidsText by remember(complianceConfig) { mutableStateOf(complianceConfig.maxActiveBidsPerAdvocate.toString()) }

    var inspectingReq by remember { mutableStateOf<CaseRequirement?>(null) }
    var moderatingReq by remember { mutableStateOf<Pair<CaseRequirement, RequirementStatus>?>(null) }
    var moderationReason by remember { mutableStateOf("") }
    var deletingReq by remember { mutableStateOf<CaseRequirement?>(null) }

    val advMap = remember(advocates) { advocates.associateBy { it.id } }
    val revMap = remember(reviews) { reviews.groupBy { it.advocateId } }
    val bidsByReq = remember(allBids) { allBids.groupBy { it.requirementId } }

    val q = search.trim().lowercase()
    val filteredReqs = remember(requirements, statusFilter, q) {
        requirements.filter { req ->
            val stOk = statusFilter == "ALL" || req.status == statusFilter
            val qOk = q.isEmpty() ||
                req.title.lowercase().contains(q) ||
                req.clientDisplayName.lowercase().contains(q) ||
                req.city.lowercase().contains(q) ||
                req.practiceArea.lowercase().contains(q)
            stOk && qOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
    ) {
        item {
            PremiumHeroCard(contentPadding = PaddingValues(AppSpacing.md)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Gavel, contentDescription = null, tint = semantic.goldBright)
                        Text(
                            text = "Super Admin Case Market Desk",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onHero
                        )
                    }
                    Text(
                        text = "Manage live Case Market rules, verify advocate eligibility gates, inspect unsealed bids, moderate briefs, or purge test postings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onHeroMuted
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PremiumKpiTile(
                    label = "Open Briefs",
                    value = "${requirements.count { it.status == "OPEN" }}",
                    icon = Icons.Filled.Gavel,
                    tint = MaterialTheme.colorScheme.primary,
                    tintBg = MaterialTheme.colorScheme.primaryContainer,
                    subtitle = "${requirements.size} total",
                    modifier = Modifier.weight(1f)
                )
                PremiumKpiTile(
                    label = "Total Bids",
                    value = "${allBids.size}",
                    icon = Icons.Filled.CheckCircle,
                    tint = semantic.escrow,
                    tintBg = semantic.escrowBg,
                    subtitle = "${requirements.count { it.status == "AWARDED" }} awarded",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Policy, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Live Case Market Governance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    AdminPolicySwitchRow("Enable Case Market & Bidding", "Allows Clients/Agents to post and Advocates to bid (₹0 fee).", marketEnabled) {
                        marketEnabled = it
                    }
                    AdminPolicySwitchRow("Require Bar Verification to Bid", "Recommended ON: restricts bidding to Bar-verified advocates.", requireVerified) {
                        requireVerified = it
                    }
                    AdminPolicySwitchRow("Allow Sealed Bid Privacy (Free ₹0)", "Hides rival bid prices and strategy notes between advocates.", sealedEnabled) {
                        sealedEnabled = it
                    }
                    AdminPolicySwitchRow("Reveal Contact Before Award", "Shows Advocate phone & email on bid cards before Client awards.", revealContact) {
                        revealContact = it
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = maxReqsText,
                            onValueChange = { maxReqsText = it.filter { c -> c.isDigit() } },
                            label = { Text("Max Open/Client (1–50)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxBidsText,
                            onValueChange = { maxBidsText = it.filter { c -> c.isDigit() } },
                            label = { Text("Max Bids/Adv (1–100)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            onSaveCompliance(
                                complianceConfig.copy(
                                    caseMarketEnabled = marketEnabled,
                                    requireVerifiedAdvocateToBid = requireVerified,
                                    sealedBidsEnabled = sealedEnabled,
                                    revealBidderContactBeforeAward = revealContact,
                                    maxOpenRequirementsPerClient = (maxReqsText.toLongOrNull() ?: 10L).coerceIn(1L, 50L),
                                    maxActiveBidsPerAdvocate = (maxBidsText.toLongOrNull() ?: 25L).coerceIn(1L, 100L)
                                )
                            )
                        },
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_save_market_policy_btn")
                    ) {
                        Text("Save Case Market Governance", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Filter requirements by title, owner, city or practice...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = AppDesignTokens.InputShape,
                colors = AppDesignTokens.outlinedTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("ALL" to "All", "OPEN" to "Open", "AWARDED" to "Awarded", "CLOSED" to "Closed", "MODERATED_REMOVED" to "Moderated").forEach { (k, lbl) ->
                    FilterChip(selected = statusFilter == k, onClick = { statusFilter = k }, label = { Text(lbl) })
                }
            }
        }

        if (filteredReqs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Gavel,
                    title = "No matching Case Market requirements",
                    subtitle = "Requirements posted by Clients & Agents appear here in real time for governance & unsealed bid inspection.",
                    illustrationRes = R.drawable.img_empty_chambers_1797421712140
                )
            }
        } else {
            items(filteredReqs, key = { it.id }) { req ->
                val st = RequirementStatus.fromWire(req.status)
                val reqBids = bidsByReq[req.id].orEmpty()
                PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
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
                        Text(
                            text = "${req.practiceArea} • ₹${req.budgetMinInr}–₹${req.budgetMaxInr} • ${reqBids.size} live bid(s)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!req.moderationReason.isNullOrBlank()) {
                            Text(
                                text = "Moderation note: ${req.moderationReason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.error
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { inspectingReq = req },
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
                                        moderatingReq = req to RequirementStatus.MODERATED_REMOVED
                                    },
                                    shape = AppDesignTokens.InputShape,
                                    border = BorderStroke(1.dp, semantic.warning),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.Block, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Moderate", color = semantic.warning, maxLines = 1)
                                }
                            } else if (st == RequirementStatus.CLOSED || st == RequirementStatus.MODERATED_REMOVED) {
                                OutlinedButton(
                                    onClick = {
                                        moderationReason = "Restored by Super Admin"
                                        moderatingReq = req to RequirementStatus.OPEN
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
                                onClick = { deletingReq = req },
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
    }

    val inspectTarget = inspectingReq
    if (inspectTarget != null) {
        val bids = bidsByReq[inspectTarget.id].orEmpty()
        AlertDialog(
            onDismissRequest = { inspectingReq = null },
            title = { Text("Unsealed Bids: ${inspectTarget.title}", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (bids.isEmpty()) {
                        Text("No bids submitted for this requirement yet.")
                    } else {
                        bids.forEach { b ->
                            val adv = advMap[b.advocateId]
                            val revs = revMap[b.advocateId].orEmpty()
                            val rating = if (revs.isNotEmpty()) revs.map { it.rating.toDouble() }.average() else b.advocateRating
                            val dist = IndiaLegalDirectoryData.calculateDistanceKm(
                                inspectTarget.latitude,
                                inspectTarget.longitude,
                                adv?.latitude ?: b.advocateLatitude,
                                adv?.longitude ?: b.advocateLongitude
                            )
                            Surface(
                                shape = AppDesignTokens.InputShape,
                                color = semantic.cardSurface,
                                border = BorderStroke(1.dp, semantic.cardBorder)
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(b.advocateName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        if (adv?.verificationStatus == VerificationStatus.VERIFIED.wireValue || b.advocateVerified) {
                                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    Text(
                                        text = "₹${b.proposedFeeInr} (${b.estimatedDays}d) • ${BidStatus.fromWire(b.status).label} • ${formatDistanceKm(dist)} • ${String.format(Locale.US, "%.1f", rating)}★",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text("Addr: ${b.advocateChamberAddress}", style = MaterialTheme.typography.labelSmall)
                                    Text("Contact: ${b.advocateContactPhone ?: "—"} | ${b.advocateContactEmail ?: "—"}", style = MaterialTheme.typography.labelSmall)
                                    Text(b.proposalSummary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingReq = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
            }
        )
    }

    val modPair = moderatingReq
    if (modPair != null) {
        val (req, targetStatus) = modPair
        AlertDialog(
            onDismissRequest = { moderatingReq = null },
            title = { Text("${if (targetStatus == RequirementStatus.OPEN) "Restore" else "Moderate"} Requirement", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Requirement: ${req.title}")
                    OutlinedTextField(
                        value = moderationReason,
                        onValueChange = { moderationReason = it },
                        label = { Text("Admin Reason / Audit Note") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onModerateRequirement(req, targetStatus, moderationReason.trim().ifBlank { "Updated by Super Admin" })
                        moderatingReq = null
                    },
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { moderatingReq = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
            }
        )
    }

    val delTarget = deletingReq
    if (delTarget != null) {
        AlertDialog(
            onDismissRequest = { deletingReq = null },
            title = { Text("Delete Requirement & Linked Bids?", fontWeight = FontWeight.Bold) },
            text = { Text("Permanently remove \"${delTarget.title}\" and all its submitted bids from Firestore?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRequirement(delTarget)
                        deletingReq = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Delete Forever") }
            },
            dismissButton = {
                TextButton(onClick = { deletingReq = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminPolicySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
