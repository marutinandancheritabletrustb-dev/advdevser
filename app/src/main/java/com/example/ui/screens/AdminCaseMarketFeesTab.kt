package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AdminReportsEngine
import com.example.data.PlatformComplianceConfig
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.appColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
fun AdminCaseMarketFeesAndRulesTab(
    complianceConfig: PlatformComplianceConfig,
    onSaveCompliance: (PlatformComplianceConfig) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val fieldColors = AppDesignTokens.outlinedTextFieldColors()

    var marketEnabled by remember(complianceConfig) { mutableStateOf(complianceConfig.caseMarketEnabled) }
    var requireVerified by remember(complianceConfig) { mutableStateOf(complianceConfig.requireVerifiedAdvocateToBid) }
    var sealedEnabled by remember(complianceConfig) { mutableStateOf(complianceConfig.sealedBidsEnabled) }
    var revealContact by remember(complianceConfig) { mutableStateOf(complianceConfig.revealBidderContactBeforeAward) }
    var maxReqsText by remember(complianceConfig) { mutableStateOf(complianceConfig.maxOpenRequirementsPerClient.toString()) }
    var maxBidsText by remember(complianceConfig) { mutableStateOf(complianceConfig.maxActiveBidsPerAdvocate.toString()) }

    var postingFeeText by remember(complianceConfig) { mutableStateOf(complianceConfig.caseMarketPostingFeeInr.toString()) }
    var bidFeeText by remember(complianceConfig) { mutableStateOf(complianceConfig.caseMarketBidFeeInr.toString()) }
    var sealedFeeText by remember(complianceConfig) { mutableStateOf(complianceConfig.caseMarketSealedBidFeeInr.toString()) }
    var platformPercentText by remember(complianceConfig) {
        mutableStateOf(
            if (complianceConfig.caseMarketPlatformFeePercent == 0.0) "0"
            else String.format(Locale.US, "%.1f", complianceConfig.caseMarketPlatformFeePercent).removeSuffix(".0")
        )
    }

    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedPostingFee = postingFeeText.toLongOrNull()
    val parsedBidFee = bidFeeText.toLongOrNull()
    val parsedSealedFee = sealedFeeText.toLongOrNull()
    val parsedPercent = platformPercentText.toDoubleOrNull()
    val parsedMaxReqs = maxReqsText.toLongOrNull()
    val parsedMaxBids = maxBidsText.toLongOrNull()

    val hasUnsavedChanges =
        marketEnabled != complianceConfig.caseMarketEnabled ||
            requireVerified != complianceConfig.requireVerifiedAdvocateToBid ||
            sealedEnabled != complianceConfig.sealedBidsEnabled ||
            revealContact != complianceConfig.revealBidderContactBeforeAward ||
            parsedMaxReqs != complianceConfig.maxOpenRequirementsPerClient ||
            parsedMaxBids != complianceConfig.maxActiveBidsPerAdvocate ||
            parsedPostingFee != complianceConfig.caseMarketPostingFeeInr ||
            parsedBidFee != complianceConfig.caseMarketBidFeeInr ||
            parsedSealedFee != complianceConfig.caseMarketSealedBidFeeInr ||
            abs((parsedPercent ?: -1.0) - complianceConfig.caseMarketPlatformFeePercent) > 0.05

    val previewPct = (parsedPercent ?: 0.0).coerceIn(0.0, 25.0)
    val previewPostFee = (parsedPostingFee ?: 0L).coerceIn(0L, 50_000L)
    val previewBidFee = (parsedBidFee ?: 0L).coerceIn(0L, 50_000L)
    val previewSealedFee = (parsedSealedFee ?: 0L).coerceIn(0L, 25_000L)
    val exampleMatterInr = 10_000L
    val exampleAwardFeeInr = (exampleMatterInr * (previewPct / 100.0)).roundToLong()
    val exampleNetAdvocateInr = (exampleMatterInr - exampleAwardFeeInr).coerceAtLeast(0L)
    val isZeroFeeMode = previewPostFee == 0L && previewBidFee == 0L && previewSealedFee == 0L && previewPct == 0.0

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Platform Fee Studio
        PremiumSurfaceCard(
            accentBorder = if (isZeroFeeMode) semantic.escrow.copy(alpha = 0.45f) else semantic.goldBorder,
            contentPadding = PaddingValues(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        Icon(Icons.Filled.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Column {
                            Text("Case Market Platform Fees", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Updates sync live across Client, Agent & Advocate screens.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    PremiumStatusPill(
                        label = if (isZeroFeeMode) "₹0 BCI SAFE" else "CUSTOM FEES",
                        foreground = if (isZeroFeeMode) semantic.escrow else semantic.onGoldBg,
                        background = if (isZeroFeeMode) semantic.escrowBg else semantic.goldBg
                    )
                }

                // Quick Preset Chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = isZeroFeeMode,
                        onClick = {
                            postingFeeText = "0"
                            bidFeeText = "0"
                            sealedFeeText = "0"
                            platformPercentText = "0"
                            validationError = null
                        },
                        label = { Text("₹0 Free (BCI Rule 36)") }
                    )
                    FilterChip(
                        selected = previewPostFee == 99L && previewBidFee == 49L && previewSealedFee == 99L && abs(previewPct - 2.0) < 0.05,
                        onClick = {
                            postingFeeText = "99"
                            bidFeeText = "49"
                            sealedFeeText = "99"
                            platformPercentText = "2"
                            validationError = null
                        },
                        label = { Text("Light (₹99 / ₹49 / 2%)") }
                    )
                    FilterChip(
                        selected = previewPostFee == 249L && previewBidFee == 99L && previewSealedFee == 199L && abs(previewPct - 5.0) < 0.05,
                        onClick = {
                            postingFeeText = "249"
                            bidFeeText = "99"
                            sealedFeeText = "199"
                            platformPercentText = "5"
                            validationError = null
                        },
                        label = { Text("Standard (₹249 / ₹99 / 5%)") }
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = postingFeeText,
                        onValueChange = {
                            postingFeeText = it.filter(Char::isDigit).take(6)
                            validationError = null
                        },
                        label = { Text("Brief Posting Fee (₹)") },
                        supportingText = { Text("0 – ₹50,000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f).testTag("admin_case_market_posting_fee_input")
                    )
                    OutlinedTextField(
                        value = bidFeeText,
                        onValueChange = {
                            bidFeeText = it.filter(Char::isDigit).take(6)
                            validationError = null
                        },
                        label = { Text("Advocate Bid Fee (₹)") },
                        supportingText = { Text("0 – ₹50,000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f).testTag("admin_case_market_bid_fee_input")
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sealedFeeText,
                        onValueChange = {
                            sealedFeeText = it.filter(Char::isDigit).take(6)
                            validationError = null
                        },
                        label = { Text("Sealed Bid Fee (₹)") },
                        supportingText = { Text("0 – ₹25,000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f).testTag("admin_case_market_sealed_fee_input")
                    )
                    OutlinedTextField(
                        value = platformPercentText,
                        onValueChange = { raw ->
                            val filtered = buildString {
                                var hasDot = false
                                for (ch in raw) {
                                    if (ch.isDigit()) append(ch)
                                    else if (ch == '.' && !hasDot) {
                                        hasDot = true
                                        append(ch)
                                    }
                                }
                            }.take(5)
                            platformPercentText = filtered
                            validationError = null
                        },
                        label = { Text("Award Fee (%)") },
                        supportingText = { Text("0.0% – 25.0%") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f).testTag("admin_case_market_percent_fee_input")
                    )
                }

                // Live Example Preview
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.cardElevated,
                    border = BorderStroke(0.8.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Live Fee Preview (on ${AdminReportsEngine.formatInr(exampleMatterInr)} Awarded Brief)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Client Post Fee: ${AdminReportsEngine.formatInr(previewPostFee)} • Advocate Bid Fee: ${AdminReportsEngine.formatInr(previewBidFee)} • Sealed Privacy: ${AdminReportsEngine.formatInr(previewSealedFee)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Award Platform Fee (${String.format(Locale.US, "%.1f", previewPct)}%): ${AdminReportsEngine.formatInr(exampleAwardFeeInr)} • Advocate Receives: ${AdminReportsEngine.formatInr(exampleNetAdvocateInr)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (exampleAwardFeeInr == 0L) semantic.escrow else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = if (isZeroFeeMode) semantic.escrowBg else semantic.warningBg,
                    border = BorderStroke(0.8.dp, if (isZeroFeeMode) semantic.escrow.copy(alpha = 0.4f) else semantic.warning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isZeroFeeMode) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (isZeroFeeMode) semantic.escrow else semantic.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isZeroFeeMode) {
                                "Zero-commission mode active: complies strictly with Bar Council of India Rule 36."
                            } else {
                                "Custom fees enabled: verify your Bar Council & platform terms compliance before enabling non-zero fees in production."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isZeroFeeMode) semantic.escrow else semantic.warning
                        )
                    }
                }
            }
        }

        // 2. Marketplace Governance Controls
        PremiumSurfaceCard(contentPadding = PaddingValues(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Policy, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Marketplace Rules & Safety Limits", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                AdminMarketSwitchRow(
                    title = "Enable Case Market & Bidding",
                    subtitle = "Allows Clients/Agents to post and Advocates to bid (${AdminReportsEngine.formatInr(previewPostFee)} post / ${AdminReportsEngine.formatInr(previewBidFee)} bid).",
                    checked = marketEnabled,
                    onCheckedChange = { marketEnabled = it }
                )
                HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.5f))
                AdminMarketSwitchRow(
                    title = "Require Bar Verification to Bid",
                    subtitle = "Recommended ON: restricts bidding to Bar-verified advocates.",
                    checked = requireVerified,
                    onCheckedChange = { requireVerified = it }
                )
                HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.5f))
                AdminMarketSwitchRow(
                    title = "Allow Sealed Bid Privacy (${AdminReportsEngine.formatInr(previewSealedFee)})",
                    subtitle = "Hides rival bid prices and strategy notes between advocates.",
                    checked = sealedEnabled,
                    onCheckedChange = { sealedEnabled = it }
                )
                HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.5f))
                AdminMarketSwitchRow(
                    title = "Reveal Contact Before Award",
                    subtitle = "Shows Advocate phone & email on bid cards before Client awards.",
                    checked = revealContact,
                    onCheckedChange = { revealContact = it }
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxReqsText,
                        onValueChange = { maxReqsText = it.filter(Char::isDigit).take(3); validationError = null },
                        label = { Text("Max Open/Client (1–50)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f).testTag("admin_case_market_max_reqs_input")
                    )
                    OutlinedTextField(
                        value = maxBidsText,
                        onValueChange = { maxBidsText = it.filter(Char::isDigit).take(3); validationError = null },
                        label = { Text("Max Bids/Adv (1–100)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f).testTag("admin_case_market_max_bids_input")
                    )
                }
            }
        }

        AnimatedVisibility(visible = validationError != null) {
            Surface(
                shape = AppDesignTokens.InputShape,
                color = semantic.errorBg,
                border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.error,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        AnimatedVisibility(visible = hasUnsavedChanges && validationError == null) {
            Surface(
                shape = AppDesignTokens.InputShape,
                color = semantic.goldBg,
                border = BorderStroke(1.dp, semantic.goldBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "You have unsaved Case Market fee or governance changes. Tap Save below to publish them live.",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = semantic.onGoldBg,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                enabled = hasUnsavedChanges,
                onClick = {
                    marketEnabled = complianceConfig.caseMarketEnabled
                    requireVerified = complianceConfig.requireVerifiedAdvocateToBid
                    sealedEnabled = complianceConfig.sealedBidsEnabled
                    revealContact = complianceConfig.revealBidderContactBeforeAward
                    maxReqsText = complianceConfig.maxOpenRequirementsPerClient.toString()
                    maxBidsText = complianceConfig.maxActiveBidsPerAdvocate.toString()
                    postingFeeText = complianceConfig.caseMarketPostingFeeInr.toString()
                    bidFeeText = complianceConfig.caseMarketBidFeeInr.toString()
                    sealedFeeText = complianceConfig.caseMarketSealedBidFeeInr.toString()
                    platformPercentText = if (complianceConfig.caseMarketPlatformFeePercent == 0.0) "0"
                    else String.format(Locale.US, "%.1f", complianceConfig.caseMarketPlatformFeePercent).removeSuffix(".0")
                    validationError = null
                    onShowMessage("Reverted unsaved Case Market changes.")
                },
                shape = AppDesignTokens.InputShape,
                modifier = Modifier.weight(0.75f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset")
            }
            Button(
                onClick = {
                    val pFee = postingFeeText.toLongOrNull()
                    val bFee = bidFeeText.toLongOrNull()
                    val sFee = sealedFeeText.toLongOrNull()
                    val pct = platformPercentText.toDoubleOrNull()
                    val mReqs = maxReqsText.toLongOrNull()
                    val mBids = maxBidsText.toLongOrNull()
                    when {
                        pFee == null || pFee !in 0L..50_000L -> validationError = "Brief Posting Fee must be between ₹0 and ₹50,000."
                        bFee == null || bFee !in 0L..50_000L -> validationError = "Advocate Bid Fee must be between ₹0 and ₹50,000."
                        sFee == null || sFee !in 0L..25_000L -> validationError = "Sealed Bid Fee must be between ₹0 and ₹25,000."
                        pct == null || pct < 0.0 || pct > 25.0 -> validationError = "Award Platform Fee % must be between 0.0% and 25.0%."
                        mReqs == null || mReqs !in 1L..50L -> validationError = "Max Open Briefs per Client must be between 1 and 50."
                        mBids == null || mBids !in 1L..100L -> validationError = "Max Active Bids per Advocate must be between 1 and 100."
                        else -> {
                            validationError = null
                            onSaveCompliance(
                                complianceConfig.copy(
                                    caseMarketEnabled = marketEnabled,
                                    requireVerifiedAdvocateToBid = requireVerified,
                                    sealedBidsEnabled = sealedEnabled,
                                    revealBidderContactBeforeAward = revealContact,
                                    maxOpenRequirementsPerClient = mReqs,
                                    maxActiveBidsPerAdvocate = mBids,
                                    caseMarketPostingFeeInr = pFee,
                                    caseMarketBidFeeInr = bFee,
                                    caseMarketSealedBidFeeInr = sFee,
                                    caseMarketPlatformFeePercent = (pct * 10.0).roundToLong() / 10.0
                                )
                            )
                        }
                    }
                },
                shape = AppDesignTokens.InputShape,
                modifier = Modifier.weight(1.4f).heightIn(min = 48.dp).testTag("admin_save_market_policy_btn")
            ) {
                Text("Save Fees & Rules", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AdminMarketSwitchRow(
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
