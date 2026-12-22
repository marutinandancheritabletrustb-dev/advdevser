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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.IndiaLegalDirectoryData
import com.example.core.ResolvedLocation
import com.example.data.BidStatus
import com.example.data.CaseBid
import com.example.data.CaseRequirement
import com.example.data.EnrichedCaseBid
import com.example.data.ProposedBidMilestone
import com.example.data.RequirementBudgetType
import com.example.data.RequirementUrgency
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.formatDistanceKm
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.appColors
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostOrEditRequirementDialog(
    existing: CaseRequirement?,
    activeLocation: ResolvedLocation,
    sealedBidsEnabled: Boolean,
    postingFeeInr: Long = 0L,
    sealedBidFeeInr: Long = 0L,
    platformFeePercent: Double = 0.0,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var practiceArea by remember(existing) { mutableStateOf(existing?.practiceArea ?: IndiaLegalDirectoryData.practiceAreas.first()) }
    var courtType by remember(existing) { mutableStateOf(existing?.courtType.orEmpty()) }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var urgency by remember(existing) {
        mutableStateOf(existing?.let { RequirementUrgency.fromWire(it.urgency) } ?: RequirementUrgency.STANDARD)
    }
    var budgetType by remember(existing) {
        mutableStateOf(existing?.let { RequirementBudgetType.fromWire(it.budgetType) } ?: RequirementBudgetType.RANGE)
    }
    var minBudgetText by remember(existing) { mutableStateOf((existing?.budgetMinInr ?: 5000L).toString()) }
    var maxBudgetText by remember(existing) { mutableStateOf((existing?.budgetMaxInr ?: 25000L).toString()) }
    var city by remember(existing) { mutableStateOf(existing?.city?.ifBlank { activeLocation.city } ?: activeLocation.city) }
    var district by remember(existing) { mutableStateOf(existing?.district?.ifBlank { activeLocation.district } ?: activeLocation.district) }
    var state by remember(existing) { mutableStateOf(existing?.state?.ifBlank { activeLocation.state } ?: activeLocation.state) }
    var lat by remember(existing) { mutableStateOf(existing?.latitude ?: activeLocation.latitude) }
    var lon by remember(existing) { mutableStateOf(existing?.longitude ?: activeLocation.longitude) }
    var sealAllBids by remember(existing) { mutableStateOf(existing?.sealAllBids ?: false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val postFeeBadge = if (postingFeeInr <= 0L) "₹0" else "₹$postingFeeInr Fee"
    val feePctText = if (platformFeePercent <= 0.0) "0% commission" else String.format(Locale.US, "%.1f%% platform fee on award", platformFeePercent)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (existing == null) "Post Case Requirement ($postFeeBadge)" else "Edit Case Requirement",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Describe your legal requirement clearly. Posting fee: ${if (postingFeeInr <= 0L) "₹0" else "₹$postingFeeInr"} • $feePctText.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("Requirement Title *") },
                    placeholder = { Text("e.g., Commercial Lease Review & Registration") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("req_title_input")
                )

                com.example.ui.components.CaseTypeSingleSelectDropdown(
                    label = "Official Case Type / Practice Area *",
                    selectedValue = practiceArea,
                    onSelected = { practiceArea = it },
                    testTag = "req_case_type_dropdown"
                )

                OutlinedTextField(
                    value = courtType,
                    onValueChange = { courtType = it },
                    label = { Text("Court / Forum (Optional)") },
                    placeholder = { Text("e.g., Surat District Court / NCLT") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; errorMsg = null },
                    label = { Text("Scope & Case Summary *") },
                    placeholder = { Text("Key dates, jurisdiction, required filings, or consultation focus...") },
                    minLines = 3,
                    maxLines = 5,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("req_description_input")
                )

                Text("Urgency", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RequirementUrgency.entries.forEach { u ->
                        FilterChip(selected = urgency == u, onClick = { urgency = u }, label = { Text(u.label) })
                    }
                }

                Text("Estimated Fee Budget (INR)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RequirementBudgetType.entries.forEach { bt ->
                        FilterChip(selected = budgetType == bt, onClick = { budgetType = bt }, label = { Text(bt.label) })
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minBudgetText,
                        onValueChange = { minBudgetText = it.filter { ch -> ch.isDigit() }; errorMsg = null },
                        label = { Text(if (budgetType == RequirementBudgetType.FIXED) "Budget (₹)" else "Min (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    if (budgetType == RequirementBudgetType.RANGE) {
                        OutlinedTextField(
                            value = maxBudgetText,
                            onValueChange = { maxBudgetText = it.filter { ch -> ch.isDigit() }; errorMsg = null },
                            label = { Text("Max (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Location Preset Bar + Custom City/State
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Jurisdiction Location", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    TextButton(
                        onClick = {
                            city = activeLocation.city
                            district = activeLocation.district
                            state = activeLocation.state
                            lat = activeLocation.latitude
                            lon = activeLocation.longitude
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Use My Location")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IndiaLegalDirectoryData.majorCities.take(8).forEach { c ->
                        FilterChip(
                            selected = city.equals(c.city, ignoreCase = true),
                            onClick = {
                                city = c.city
                                district = c.district
                                state = c.state
                                lat = c.latitude
                                lon = c.longitude
                            },
                            label = { Text(c.city) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City *") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state,
                        onValueChange = { state = it },
                        label = { Text("State *") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (sealedBidsEnabled) {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.goldBg.copy(alpha = 0.55f),
                        border = BorderStroke(0.8.dp, semantic.goldBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                val sealedLabel = if (sealedBidFeeInr <= 0L) "Free Privacy" else "₹$sealedBidFeeInr Fee"
                                Text("Seal All Bids ($sealedLabel)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Keeps competitor bid prices & strategies hidden from other advocates.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onGoldBg
                                )
                            }
                            Switch(checked = sealAllBids, onCheckedChange = { sealAllBids = it })
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanDesc = description.trim()
                    val minVal = minBudgetText.toLongOrNull() ?: 0L
                    val maxVal = if (budgetType == RequirementBudgetType.FIXED) minVal else (maxBudgetText.toLongOrNull() ?: minVal)
                    when {
                        cleanTitle.length < 5 -> errorMsg = "Please enter a clear title (min 5 characters)."
                        cleanDesc.length < 15 -> errorMsg = "Please add at least 15 characters describing the legal scope."
                        minVal < 500L -> errorMsg = "Minimum legal fee budget is ₹500."
                        maxVal < minVal -> errorMsg = "Maximum budget cannot be less than minimum budget."
                        city.trim().length < 2 || state.trim().length < 2 -> errorMsg = "City and State must be at least 2 characters."
                        else -> {
                            onSave(
                                cleanTitle,
                                practiceArea,
                                courtType.trim().ifBlank { null },
                                cleanDesc,
                                urgency,
                                budgetType,
                                minVal,
                                maxVal,
                                city.trim(),
                                district.trim().ifBlank { city.trim() },
                                state.trim(),
                                lat,
                                lon,
                                sealAllBids
                            )
                        }
                    }
                },
                shape = AppDesignTokens.InputShape,
                modifier = Modifier.heightIn(min = 48.dp).testTag("publish_requirement_confirm_btn")
            ) {
                Text(if (existing == null) "Publish Requirement" else "Save Changes", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SubmitOrEditBidDialog(
    requirement: CaseRequirement,
    existingBid: CaseBid?,
    distanceKm: Double,
    sealedBidsEnabled: Boolean,
    bidFeeInr: Long = 0L,
    sealedBidFeeInr: Long = 0L,
    platformFeePercent: Double = 0.0,
    onDismiss: () -> Unit,
    onSubmit: (
        proposedFeeInr: Long,
        estimatedDays: Long,
        proposalSummary: String,
        milestones: List<ProposedBidMilestone>,
        isSealed: Boolean
    ) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var feeText by remember(existingBid) {
        mutableStateOf((existingBid?.proposedFeeInr ?: requirement.budgetMinInr.coerceAtLeast(1000L)).toString())
    }
    var daysText by remember(existingBid) { mutableStateOf((existingBid?.estimatedDays ?: 7L).toString()) }
    var summary by remember(existingBid) { mutableStateOf(existingBid?.proposalSummary.orEmpty()) }
    var isSealed by remember(existingBid, requirement) {
        mutableStateOf(existingBid?.isSealed ?: requirement.sealAllBids)
    }

    val milestones = remember(existingBid) {
        mutableStateListOf<ProposedBidMilestone>().apply {
            val existingMs = existingBid?.proposedMilestones.orEmpty()
            if (existingMs.isNotEmpty()) {
                addAll(existingMs)
            } else {
                val initAmt = existingBid?.proposedFeeInr ?: requirement.budgetMinInr.coerceAtLeast(1000L)
                add(
                    ProposedBidMilestone(
                        orderIndex = 1L,
                        title = "Initial Consultation, Review & Filing",
                        scopeDescription = "Complete case study, document vetting & first formal filing.",
                        amountInr = initAmt,
                        dueLabel = "Stage 1"
                    )
                )
            }
        }
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedFee = feeText.toLongOrNull() ?: 0L
    val estPlatformCut = kotlin.math.round(parsedFee * (platformFeePercent.coerceIn(0.0, 25.0) / 100.0)).toLong()
    val bidFeeTag = if (bidFeeInr <= 0L) "₹0" else "₹$bidFeeInr Fee"
    val existingStatus = existingBid?.let { BidStatus.fromWire(it.status) }
    val isResubmit = existingStatus == BidStatus.WITHDRAWN
    val milestoneTotal = milestones.sumOf { it.amountInr }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = when {
                        existingBid == null -> "Submit Bid Proposal ($bidFeeTag)"
                        isResubmit -> "Re-Submit Withdrawn Bid"
                        else -> "Update Your Bid"
                    },
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${requirement.title} • ${formatDistanceKm(distanceKm)} away",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it.filter { ch -> ch.isDigit() }; errorMsg = null },
                        label = { Text("Total Fee (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.weight(1f).testTag("bid_fee_input")
                    )
                    OutlinedTextField(
                        value = daysText,
                        onValueChange = { daysText = it.filter { ch -> ch.isDigit() }; errorMsg = null },
                        label = { Text("Est. Days *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.weight(0.8f).testTag("bid_days_input")
                    )
                }

                if (platformFeePercent > 0.0 && parsedFee > 0L) {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.infoBg.copy(alpha = 0.65f),
                        border = BorderStroke(0.8.dp, semantic.info.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Platform Fee (${String.format(Locale.US, "%.1f", platformFeePercent)}%): ₹$estPlatformCut • Net Est.: ₹${(parsedFee - estPlatformCut).coerceAtLeast(0L)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.info,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it; errorMsg = null },
                    label = { Text("Factual Scope & Legal Approach *") },
                    placeholder = { Text("Explain court procedure, filing timeline & deliverables objectively...") },
                    minLines = 3,
                    maxLines = 5,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("bid_summary_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Proposed Milestones (${milestones.size}/4)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (milestones.size < 4) {
                        TextButton(
                            onClick = {
                                milestones.add(
                                    ProposedBidMilestone(
                                        orderIndex = (milestones.size + 1).toLong(),
                                        title = "Stage ${milestones.size + 1} Deliverable",
                                        scopeDescription = "Hearing / drafting deliverable",
                                        amountInr = 2500L,
                                        dueLabel = "Stage ${milestones.size + 1}"
                                    )
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Stage")
                        }
                    }
                }

                milestones.forEachIndexed { idx, ms ->
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.cardSurface,
                        border = BorderStroke(0.8.dp, semantic.cardBorder)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Milestone ${idx + 1}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                if (milestones.size > 1) {
                                    IconButton(onClick = { milestones.removeAt(idx) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove milestone", tint = semantic.error)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = ms.title,
                                onValueChange = { v -> milestones[idx] = ms.copy(title = v) },
                                label = { Text("Title") },
                                singleLine = true,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = ms.amountInr.toString(),
                                    onValueChange = { v ->
                                        val amt = v.filter { it.isDigit() }.toLongOrNull() ?: 0L
                                        milestones[idx] = ms.copy(amountInr = amt)
                                    },
                                    label = { Text("₹ Amount") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = AppDesignTokens.InputShape,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = ms.dueLabel.orEmpty(),
                                    onValueChange = { v -> milestones[idx] = ms.copy(dueLabel = v) },
                                    label = { Text("Due") },
                                    singleLine = true,
                                    shape = AppDesignTokens.InputShape,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                if (parsedFee >= 500L && milestones.isNotEmpty()) {
                    val isMatched = milestoneTotal == parsedFee
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = if (isMatched) semantic.escrowBg.copy(alpha = 0.55f) else semantic.warningBg.copy(alpha = 0.65f),
                        border = BorderStroke(0.8.dp, if (isMatched) semantic.escrow.copy(alpha = 0.4f) else semantic.warning.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isMatched) {
                                    "Milestones match fee (₹$milestoneTotal)"
                                } else {
                                    "Milestones: ₹$milestoneTotal vs Fee: ₹$parsedFee"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isMatched) semantic.escrow else semantic.warning,
                                modifier = Modifier.weight(1f)
                            )
                            if (!isMatched) {
                                TextButton(
                                    onClick = {
                                        val priorSum = milestones.dropLast(1).sumOf { it.amountInr }
                                        val lastIdx = milestones.lastIndex
                                        val remainder = (parsedFee - priorSum).coerceAtLeast(500L)
                                        if (parsedFee - priorSum >= 500L) {
                                            milestones[lastIdx] = milestones[lastIdx].copy(amountInr = remainder)
                                        } else {
                                            val count = milestones.size
                                            val base = (parsedFee / count).coerceAtLeast(500L)
                                            for (i in 0 until count) {
                                                val amt = if (i == count - 1) (parsedFee - base * (count - 1)).coerceAtLeast(500L) else base
                                                milestones[i] = milestones[i].copy(amountInr = amt)
                                            }
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("bid_match_milestones_btn")
                                ) {
                                    Text("Match Total", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (sealedBidsEnabled) {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.goldBg.copy(alpha = 0.55f),
                        border = BorderStroke(0.8.dp, semantic.goldBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = semantic.onGoldBg, modifier = Modifier.size(14.dp))
                                    val sealedFeeLabel = if (sealedBidFeeInr <= 0L) "₹0" else "₹$sealedBidFeeInr Fee"
                                    Text("Sealed Bid Privacy ($sealedFeeLabel)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    "Only the posting Client/Agent & Super Admin can read this proposal.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onGoldBg
                                )
                            }
                            Switch(
                                checked = isSealed || requirement.sealAllBids,
                                enabled = !requirement.sealAllBids,
                                onCheckedChange = { isSealed = it }
                            )
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = semantic.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val fee = feeText.toLongOrNull() ?: 0L
                    val days = daysText.toLongOrNull() ?: 0L
                    val cleanSummary = summary.trim()
                    val cleanMilestones = milestones.mapIndexed { i, m ->
                        m.copy(
                            orderIndex = (i + 1).toLong(),
                            title = m.title.trim().let { if (it.length < 3) "Stage ${i + 1} Deliverable" else it }
                        )
                    }.filter { it.amountInr > 0L }
                    when {
                        fee < 500L -> errorMsg = "Minimum proposed fee is ₹500."
                        days <= 0L -> errorMsg = "Estimated timeline must be at least 1 day."
                        cleanSummary.length < 15 -> errorMsg = "Please provide at least 15 characters describing your factual scope."
                        cleanMilestones.isEmpty() -> errorMsg = "At least one milestone with ₹ amount ≥ ₹500 is required."
                        cleanMilestones.any { it.amountInr < 500L } -> errorMsg = "Each active milestone must be at least ₹500."
                        milestones.any { it.title.trim().isNotEmpty() && it.title.trim().length < 3 } ->
                            errorMsg = "Each milestone title needs at least 3 characters."
                        else -> onSubmit(fee, days, cleanSummary, cleanMilestones, isSealed || requirement.sealAllBids)
                    }
                },
                shape = AppDesignTokens.InputShape,
                modifier = Modifier.heightIn(min = 48.dp).testTag("submit_bid_confirm_btn")
            ) {
                Text(
                    text = when {
                        existingBid == null -> "Submit Proposal"
                        isResubmit -> "Re-Submit Bid"
                        else -> "Update Bid"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun AwardBidConfirmDialog(
    requirement: CaseRequirement,
    enrichedBid: EnrichedCaseBid,
    platformFeePercent: Double = 0.0,
    onDismiss: () -> Unit,
    onConfirmAward: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val bid = enrichedBid.bid
    val activePct = if (platformFeePercent > 0.0) platformFeePercent else bid.platformFeePercentSnapshot
    val feeShare = kotlin.math.round(bid.proposedFeeInr * (activePct.coerceIn(0.0, 25.0) / 100.0)).toLong()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = semantic.escrow)
                Text("Award Matter & Create Workspace", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "You are awarding \"${requirement.title}\" to ${bid.advocateName}.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.cardSurface,
                    border = BorderStroke(1.dp, semantic.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("• Proposed Fee: ₹${bid.proposedFeeInr} (${bid.estimatedDays} days)", style = MaterialTheme.typography.bodySmall)
                        if (activePct > 0.0) {
                            Text("• Platform Facilitation Fee (${String.format(Locale.US, "%.1f", activePct)}%): ₹$feeShare", style = MaterialTheme.typography.bodySmall, color = semantic.gold)
                        } else {
                            Text("• Platform Fee: ₹0 (BCI Rule 36 Compliant)", style = MaterialTheme.typography.bodySmall, color = semantic.escrow)
                        }
                        Text("• Distance: ${formatDistanceKm(enrichedBid.liveDistanceKm)} • Rating: ${String.format(Locale.US, "%.1f", enrichedBid.liveRating)}★ (${enrichedBid.liveReviewCount})", style = MaterialTheme.typography.bodySmall)
                        Text("• Milestones: ${bid.proposedMilestones.size.coerceAtLeast(1)} stage(s) auto-created", style = MaterialTheme.typography.bodySmall)
                        Text("• Address: ${enrichedBid.liveChamberAddress}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    text = "On confirmation, the app atomically creates a Confirmed Matter Workspace, opens the Digital Engagement Agreement (IT Act 2000 s.10A), populates Milestones, closes bidding, and unlocks Sandbox Escrow & Private Chat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmAward,
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_award_bid_btn")
            ) {
                Text("Confirm Award & Open Workspace", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun WithdrawBidConfirmDialog(
    bid: CaseBid,
    requirementTitle: String,
    onDismiss: () -> Unit,
    onConfirmWithdraw: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Withdraw Bid Proposal?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "You are withdrawing your ₹${bid.proposedFeeInr} (${bid.estimatedDays}d) proposal for \"$requirementTitle\".",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "The client or agent will no longer consider this proposal. You can re-submit a revised bid later anytime while the requirement remains Open. Once a case is awarded, bids cannot be withdrawn.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmWithdraw,
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_withdraw_bid_btn")
            ) {
                Text("Withdraw Bid", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Keep Bid")
            }
        }
    )
}

@Composable
fun DeclineBidDialog(
    enrichedBid: EnrichedCaseBid,
    requirementTitle: String,
    onDismiss: () -> Unit,
    onConfirmDecline: (String?) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Decline Proposal?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Mark ${enrichedBid.bid.advocateName}'s ₹${enrichedBid.bid.proposedFeeInr} bid on \"$requirementTitle\" as Not Selected? Your brief stays Open for other Advocates.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(600) },
                    label = { Text("Optional feedback note") },
                    placeholder = { Text("e.g., Looking for closer district court presence or different fee range") },
                    minLines = 2,
                    maxLines = 4,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("decline_bid_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmDecline(note.trim().ifBlank { null }) },
                shape = AppDesignTokens.InputShape,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_decline_bid_btn")
            ) {
                Text("Mark Not Selected", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        }
    )
}
