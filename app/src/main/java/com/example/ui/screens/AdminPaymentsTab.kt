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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.core.PaymentGatewayRegistry
import com.example.core.ProDocumentPrintEngine
import com.example.core.RazorpayBackendClient
import com.example.core.SandboxDiagnosticsReport
import com.example.core.SecurityEngine
import com.example.data.AuditLog
import com.example.data.DisputeStage
import com.example.data.EscrowDispute
import com.example.data.LedgerIntegrityAuditResult
import com.example.data.PaymentGatewayProvider
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutWithdrawal
import com.example.data.PlatformComplianceConfig
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumKpiTile
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState

@Composable
internal fun AdminPaymentsTab(
    paymentsState: UiState<List<PaymentRecord>>,
    withdrawals: List<PayoutWithdrawal>,
    disputes: List<EscrowDispute>,
    auditLogs: List<AuditLog>,
    complianceConfig: PlatformComplianceConfig,
    ledgerAuditResult: LedgerIntegrityAuditResult?,
    onRunLedgerAudit: () -> Unit,
    onSaveGatewayConfig: (PlatformComplianceConfig) -> Unit,
    onResolvePayment: (payment: PaymentRecord, status: PaymentStatus, note: String, refundAmountInr: Long?) -> Unit,
    onFastForwardClearing: (PaymentRecord) -> Unit,
    onJumpToDisputes: () -> Unit,
    onJumpToPayouts: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    var filter by remember { mutableStateOf(AdminPaymentFilter.ALL) }
    var sort by remember { mutableStateOf(AdminPaymentSort.ISSUES_FIRST) }
    var searchQuery by remember { mutableStateOf("") }
    var resolveTargetId by remember { mutableStateOf<String?>(null) }
    var inspectTargetId by remember { mutableStateOf<String?>(null) }
    var diagnosticsReport by remember { mutableStateOf<SandboxDiagnosticsReport?>(null) }
    var showAllFlaggedIds by remember { mutableStateOf(false) }

    val selectedProvider = PaymentGatewayProvider.fromWire(complianceConfig.paymentGatewayProvider)
    val allPayments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val nowMs = remember(allPayments, withdrawals) { System.currentTimeMillis() }

    val inspections = remember(allPayments, nowMs) {
        allPayments.map { AdminPaymentsLogic.inspectPayment(it, nowMs) }
    }
    val summary = remember(allPayments, withdrawals, disputes, nowMs) {
        AdminPaymentsLogic.summarize(allPayments, withdrawals, disputes, nowMs)
    }
    val disputesByPayment = remember(disputes) { disputes.groupBy { it.paymentId } }
    val recentSecurityLogs = remember(auditLogs) {
        auditLogs.filter { it.category in listOf("PAYMENT", "COMPLIANCE", "SECURITY") }.take(3)
    }

    val filtered = remember(inspections, disputesByPayment, filter, sort, searchQuery) {
        AdminPaymentsLogic.filterAndSort(inspections, disputesByPayment, filter, sort, searchQuery)
    }

    val inspectTarget = remember(inspectTargetId, inspections) {
        inspectTargetId?.let { id -> inspections.firstOrNull { it.payment.id == id } }
    }
    val resolveTarget = remember(resolveTargetId, allPayments) {
        resolveTargetId?.let { id -> allPayments.firstOrNull { it.id == id } }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        contentPadding = PaddingValues(top = AppSpacing.sm, bottom = AppSpacing.xl)
    ) {
        // 1. Sovereign Navy Payment Gateway & Cryptographic Security Console
        item {
            PremiumHeroCard {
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
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(22.dp))
                            Column {
                                Text(
                                    "Payments & Security Vault",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = semantic.onHero
                                )
                                Text(
                                    "SHA-256 Ledger Chain • Gateway Safeguards Active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.goldBright
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        PremiumStatusPill(
                            label = if (complianceConfig.paymentsModuleEnabled) "SANDBOX ONLY" else "PAUSED",
                            foreground = if (complianceConfig.paymentsModuleEnabled) semantic.onHero else Color.White,
                            background = if (complianceConfig.paymentsModuleEnabled) semantic.warning else semantic.error
                        )
                    }

                    Surface(shape = AppDesignTokens.InputShape, color = semantic.onHero.copy(alpha = 0.08f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Science, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Live billing stays locked (₹0 real charge). Checkouts & refunds carry unique Order IDs, Idempotency Keys, and SHA-256 seals.",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onHeroMuted
                            )
                        }
                    }

                    Text("Gateway Adapter Slot (Sandbox Emulated):", style = MaterialTheme.typography.labelSmall, color = semantic.goldBright, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentGatewayProvider.entries.forEach { provider ->
                            FilterChip(
                                selected = selectedProvider == provider,
                                onClick = {
                                    onSaveGatewayConfig(
                                        complianceConfig.copy(
                                            paymentEnvironment = "SANDBOX_TESTING",
                                            paymentGatewayProvider = provider.wireValue
                                        )
                                    )
                                },
                                label = {
                                    Text(
                                        text = when (provider) {
                                            PaymentGatewayProvider.SANDBOX_SIMULATOR -> "Sandbox Vault"
                                            PaymentGatewayProvider.RAZORPAY -> "Razorpay (Test)"
                                            PaymentGatewayProvider.CASHFREE -> "Cashfree (Future)"
                                            PaymentGatewayProvider.PHONEPE_PG -> "PhonePe (Future)"
                                            PaymentGatewayProvider.STRIPE_INDIA -> "Stripe IN (Future)"
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_gateway_slot_${provider.wireValue}")
                            )
                        }
                    }

                    if (selectedProvider == PaymentGatewayProvider.RAZORPAY) {
                        val scope = rememberCoroutineScope()
                        var workerUrlInput by remember(complianceConfig.razorpayWorkerUrl) {
                            mutableStateOf(complianceConfig.razorpayWorkerUrl)
                        }
                        var workerStatusText by remember { mutableStateOf<String?>(null) }
                        var workerStatusOk by remember { mutableStateOf(false) }
                        var checkingWorker by remember { mutableStateOf(false) }

                        Surface(
                            shape = AppDesignTokens.InputShape,
                            color = semantic.heroEnd.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, semantic.goldBright.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Razorpay Cloudflare Worker Backend (₹0 Free)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.goldBright
                                )
                                Text(
                                    text = "Paste your deployed HTTPS Worker URL (secrets stay on Cloudflare — never inside APK).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHeroMuted
                                )
                                OutlinedTextField(
                                    value = workerUrlInput,
                                    onValueChange = { workerUrlInput = it.trim().take(240) },
                                    placeholder = { Text("https://hire-advocate-razorpay.xxx.workers.dev") },
                                    singleLine = true,
                                    shape = AppDesignTokens.InputShape,
                                    colors = AppDesignTokens.outlinedTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth().testTag("admin_razorpay_worker_url_input")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            val normalized = RazorpayBackendClient.normalizeAndValidateBaseUrl(workerUrlInput)
                                            if (workerUrlInput.isNotBlank() && normalized == null) {
                                                workerStatusOk = false
                                                workerStatusText = "URL must start with https:// (no localhost/private IP)."
                                            } else {
                                                onSaveGatewayConfig(complianceConfig.copy(razorpayWorkerUrl = normalized.orEmpty()))
                                                workerStatusOk = true
                                                workerStatusText = if (normalized.isNullOrBlank()) "Worker URL cleared." else "Saved Worker URL!"
                                            }
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_save_razorpay_worker_btn")
                                    ) {
                                        Text("Save URL", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        enabled = !checkingWorker && workerUrlInput.isNotBlank(),
                                        onClick = {
                                            checkingWorker = true
                                            workerStatusText = "Checking Worker /health..."
                                            scope.launch {
                                                RazorpayBackendClient.checkHealth(workerUrlInput)
                                                    .onSuccess { st ->
                                                        workerStatusOk = st.ok && st.configured
                                                        workerStatusText = st.message
                                                    }
                                                    .onFailure { err ->
                                                        workerStatusOk = false
                                                        workerStatusText = err.localizedMessage ?: "Health check failed."
                                                    }
                                                checkingWorker = false
                                            }
                                        },
                                        border = BorderStroke(1.dp, semantic.goldBright.copy(alpha = 0.7f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onHero),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_check_razorpay_worker_btn")
                                    ) {
                                        Text(if (checkingWorker) "Checking..." else "Check Health")
                                    }
                                }
                                workerStatusText?.let { msg ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (workerStatusOk) semantic.goldBright else semantic.error
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Enable Escrow & Invoicing Module", style = MaterialTheme.typography.labelMedium, color = semantic.onHero, fontWeight = FontWeight.SemiBold)
                            Text("Master switch for client/advocate escrow checkout", style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted)
                        }
                        Switch(
                            checked = complianceConfig.paymentsModuleEnabled,
                            onCheckedChange = { enabled ->
                                onSaveGatewayConfig(complianceConfig.copy(paymentsModuleEnabled = enabled))
                            },
                            modifier = Modifier.testTag("admin_payments_module_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Mandatory Payment PIN / Biometric Gate", style = MaterialTheme.typography.labelMedium, color = semantic.onHero, fontWeight = FontWeight.SemiBold)
                            Text("Require salted PBKDF2 PIN before escrow lock, release & refund", style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted)
                        }
                        Switch(
                            checked = complianceConfig.requirePaymentPinForAll,
                            onCheckedChange = { enabled ->
                                onSaveGatewayConfig(complianceConfig.copy(requirePaymentPinForAll = enabled))
                            },
                            modifier = Modifier.testTag("admin_payment_pin_switch")
                        )
                    }

                    Button(
                        onClick = onRunLedgerAudit,
                        shape = AppDesignTokens.InputShape,
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.gold, contentColor = MaterialTheme.colorScheme.onSecondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_run_ledger_audit_btn")
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run Full SHA-256 Ledger & Signature Audit", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            diagnosticsReport = PaymentGatewayRegistry.runSandboxDiagnostics(complianceConfig.paymentGatewayProvider)
                        },
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.goldBright.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onHero),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_test_gateway_pipeline_btn")
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run Gateway Pipeline Self-Test (₹0)", fontWeight = FontWeight.SemiBold)
                    }

                    diagnosticsReport?.let { diag ->
                        Surface(
                            shape = AppDesignTokens.InputShape,
                            color = if (diag.allPassed) semantic.escrowBg else semantic.errorBg,
                            border = BorderStroke(0.8.dp, (if (diag.allPassed) semantic.escrow else semantic.error).copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = if (diag.allPassed) "GATEWAY SELF-TEST PASSED (₹0 SANDBOX)" else "GATEWAY SELF-TEST ATTENTION REQUIRED",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (diag.allPassed) semantic.escrow else semantic.error
                                )
                                Text(diag.summary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }

                    ledgerAuditResult?.let { audit ->
                        val allClean = audit.tamperedPayments == 0 &&
                            audit.tamperedWithdrawals == 0 &&
                            audit.failedGatewaySignatures == 0 &&
                            audit.flaggedIds.isEmpty()
                        Surface(
                            shape = AppDesignTokens.InputShape,
                            color = if (allClean) semantic.escrowBg else semantic.errorBg,
                            border = BorderStroke(0.8.dp, (if (allClean) semantic.escrow else semantic.error).copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (allClean) "CRYPTOGRAPHIC AUDIT PASSED — ZERO ANOMALIES" else "AUDIT ALERT: ${audit.flaggedIds.size} RECORD(S) FLAGGED",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (allClean) semantic.escrow else semantic.error
                                )
                                Text(
                                    text = "Payments: ${audit.verifiedPayments}/${audit.totalPaymentsChecked} verified (${audit.unsealedOrLegacyPayments} legacy, ${audit.tamperedPayments} tampered)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Gateway Sigs: ${audit.verifiedGatewaySignatures}/${audit.gatewaySignedPayments} valid • Withdrawals: ${audit.verifiedWithdrawals}/${audit.totalWithdrawalsChecked} verified (${audit.unsealedWithdrawals} legacy)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (audit.flaggedIds.isNotEmpty()) {
                                    val visibleFlags = if (showAllFlaggedIds) audit.flaggedIds else audit.flaggedIds.take(4)
                                    Text(
                                        text = "Flagged: ${visibleFlags.joinToString(" | ")}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.error
                                    )
                                    if (audit.flaggedIds.size > 4) {
                                        TextButton(
                                            onClick = { showAllFlaggedIds = !showAllFlaggedIds },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(if (showAllFlaggedIds) "Show Fewer Flags" else "Show All ${audit.flaggedIds.size} Flags")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Financial & Cryptographic KPI Dashboard Grid
        if (paymentsState is UiState.Success) {
            item {
                val fin = summary.financials
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PremiumKpiTile(
                            label = "Captured Gross",
                            value = "₹${fin.capturedGrossInr}",
                            subtitle = "${fin.fundedInvoicesCount} funded (${fin.unfundedPendingCount} unfunded)",
                            icon = Icons.Filled.Payments,
                            tint = MaterialTheme.colorScheme.primary,
                            tintBg = semantic.infoBg,
                            modifier = Modifier.weight(1f)
                        )
                        PremiumKpiTile(
                            label = "Held in Escrow",
                            value = "₹${fin.escrowHeldInr}",
                            subtitle = "${summary.escrowCount} locked vaults",
                            icon = Icons.Filled.Lock,
                            tint = semantic.escrow,
                            tintBg = semantic.escrowBg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PremiumKpiTile(
                            label = "At-Risk / Disputed",
                            value = "₹${fin.disputedEscrowInr}",
                            subtitle = "${summary.issuesCount} flagged • ${summary.activeDisputesCount} active cases",
                            icon = Icons.Filled.ReportProblem,
                            tint = if (summary.issuesCount > 0 || summary.anomalyCount > 0) semantic.error else semantic.success,
                            tintBg = if (summary.issuesCount > 0 || summary.anomalyCount > 0) semantic.errorBg else semantic.successBg,
                            modifier = Modifier.weight(1f)
                        )
                        PremiumKpiTile(
                            label = "Net Released & GST",
                            value = "₹${fin.netReleasedToAdvocatesInr}",
                            subtitle = "Net GST ₹${fin.netGstLiabilityInr} • Seals ${summary.verifiedSealCount}/${summary.totalCount}",
                            icon = Icons.Filled.AccountBalanceWallet,
                            tint = semantic.teal,
                            tintBg = semantic.tealBg,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (summary.inClearingCount > 0 || summary.activeDisputesCount > 0 || fin.pendingPayoutsInr > 0L) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onJumpToDisputes,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("payments_jump_disputes_btn")
                            ) {
                                Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Disputes (${summary.activeDisputesCount})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onJumpToPayouts,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("payments_jump_payouts_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Payouts (₹${fin.pendingPayoutsInr})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // 3. Search Bar & Filter + Sort Controls
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search invoice #, order ID, dispute #, client, advocate...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("admin_payments_clear_search_btn")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear payment search")
                        }
                    }
                },
                singleLine = true,
                shape = AppDesignTokens.InputShape,
                colors = AppDesignTokens.outlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_payments_search_input")
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminPaymentFilter.entries.forEach { f ->
                        val count = AdminPaymentsLogic.countForFilter(summary, f)
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text("${f.label} ($count)") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_pay_filter_${f.name.lowercase()}")
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sort:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                    AdminPaymentSort.entries.forEach { s ->
                        FilterChip(
                            selected = sort == s,
                            onClick = { sort = s },
                            label = { Text(s.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_pay_sort_${s.name.lowercase()}")
                        )
                    }
                }
            }
        }

        when (paymentsState) {
            is UiState.Loading -> item {
                PremiumShimmerLoadingList(itemCount = 3)
            }
            is UiState.Error -> item {
                EmptyStateCard(
                    title = "Payments unavailable",
                    subtitle = paymentsState.message,
                    illustrationRes = R.drawable.img_empty_chambers_1797421712140
                )
            }
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Payments,
                            title = "No payment records match this view",
                            subtitle = "Adjust the search query or filter chip above to inspect invoices, escrow holds, refunds, and ledger seals.",
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    }
                } else {
                    items(filtered, key = { it.payment.id }) { inspection ->
                        val pay = inspection.payment
                        val st = inspection.status
                        val isIssue = st == PaymentStatus.DISPUTED || st == PaymentStatus.REFUND_REQUESTED
                        val openDispute = disputesByPayment[pay.id].orEmpty().firstOrNull { !DisputeStage.fromWire(it.stage).isClosed }

                        val statusFg = when {
                            inspection.isFlagged || isIssue -> semantic.error
                            st == PaymentStatus.ESCROW_FUNDED -> semantic.escrow
                            st == PaymentStatus.RELEASED || st == PaymentStatus.PAID -> semantic.success
                            st == PaymentStatus.PENDING -> semantic.warning
                            else -> MaterialTheme.colorScheme.primary
                        }
                        val statusBg = when {
                            inspection.isFlagged || isIssue -> semantic.errorBg
                            st == PaymentStatus.ESCROW_FUNDED -> semantic.escrowBg
                            st == PaymentStatus.RELEASED || st == PaymentStatus.PAID -> semantic.successBg
                            st == PaymentStatus.PENDING -> semantic.warningBg
                            else -> semantic.infoBg
                        }

                        PremiumSurfaceCard(
                            accentBorder = when {
                                inspection.isFlagged || isIssue -> semantic.error.copy(alpha = 0.65f)
                                openDispute != null -> semantic.warning.copy(alpha = 0.55f)
                                else -> semantic.cardBorder
                            }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${pay.invoiceNumber} • ₹${pay.effectiveTotalInr}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Base ₹${pay.effectiveBaseInr} + GST ₹${pay.effectiveGstInr} (${pay.gstRatePercent ?: 0L}%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        PremiumStatusPill(
                                            label = st.label,
                                            foreground = statusFg,
                                            background = statusBg
                                        )
                                        IconButton(
                                            onClick = {
                                                ProDocumentPrintEngine.printPaymentReceipt(context, pay) { err ->
                                                    onShowMessage(err)
                                                }
                                            },
                                            modifier = Modifier.testTag("admin_pay_print_${pay.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.Print,
                                                contentDescription = "Print Receipt for ${pay.invoiceNumber}",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                Text("Client: ${pay.clientName} ↔ Advocate: ${pay.advocateName}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text(pay.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)

                                // Cryptographic & Gateway Badges Row
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val sealFg = when (inspection.sealState) {
                                        SealVerificationState.VERIFIED -> semantic.success
                                        SealVerificationState.UNSEALED -> semantic.warning
                                        SealVerificationState.TAMPERED -> semantic.error
                                    }
                                    val sealBg = when (inspection.sealState) {
                                        SealVerificationState.VERIFIED -> semantic.successBg
                                        SealVerificationState.UNSEALED -> semantic.warningBg
                                        SealVerificationState.TAMPERED -> semantic.errorBg
                                    }
                                    PremiumStatusPill(label = inspection.sealState.label, foreground = sealFg, background = sealBg)

                                    inspection.gatewaySignatureValid?.let { sigOk ->
                                        PremiumStatusPill(
                                            label = if (sigOk) "Gateway Sig Valid" else "Gateway Sig Failed",
                                            foreground = if (sigOk) semantic.teal else semantic.error,
                                            background = if (sigOk) semantic.tealBg else semantic.errorBg
                                        )
                                    }
                                    if (openDispute != null) {
                                        PremiumStatusPill(
                                            label = "${openDispute.caseNumber} • ${DisputeStage.fromWire(openDispute.stage).shortLabel}",
                                            foreground = semantic.warning,
                                            background = semantic.warningBg
                                        )
                                    }
                                }

                                inspection.anomalyReason?.let { anomaly ->
                                    Surface(
                                        color = semantic.errorBg,
                                        shape = AppDesignTokens.InputShape,
                                        border = BorderStroke(0.8.dp, semantic.error.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Security Anomaly: $anomaly",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.error,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }

                                if (!pay.gatewayOrderId.isNullOrBlank()) {
                                    Text(
                                        text = "Gateway: ${pay.gatewayProvider ?: "SANDBOX"} • Order: ${pay.gatewayOrderId}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.teal
                                    )
                                }
                                if (pay.effectiveRefundedInr > 0L) {
                                    Text(
                                        "Refunded: ₹${pay.effectiveRefundedInr} (${pay.creditNoteNumber ?: "Credit Note"}) • Net Adv: ₹${pay.netReleasedInr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (!pay.issueNote.isNullOrBlank()) {
                                    Surface(
                                        color = semantic.errorBg,
                                        shape = AppDesignTokens.InputShape,
                                        border = BorderStroke(0.8.dp, semantic.error.copy(alpha = 0.28f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Reported Issue: ${pay.issueNote}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = semantic.error,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }
                                if (!pay.adminResolutionNote.isNullOrBlank()) {
                                    Text("Admin Order: ${pay.adminResolutionNote}", style = MaterialTheme.typography.labelSmall, color = semantic.success)
                                }

                                Text(
                                    text = formatTimestamp(pay.updatedAt ?: pay.createdAt) +
                                        if (inspection.inClearingWindow) " • Clearing: ${AdminPaymentsLogic.formatClearingRemaining(inspection.clearingRemainingMillis)}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.6f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { inspectTargetId = pay.id },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("admin_pay_inspect_${pay.id}")
                                    ) {
                                        Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Inspect", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }

                                    if (inspection.inClearingWindow) {
                                        OutlinedButton(
                                            onClick = { onFastForwardClearing(pay) },
                                            shape = AppDesignTokens.InputShape,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("admin_pay_unlock_${pay.id}")
                                        ) {
                                            Icon(Icons.Filled.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Unlock", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }

                                    Button(
                                        onClick = { resolveTargetId = pay.id },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("admin_pay_arbitrate_${pay.id}")
                                    ) {
                                        Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Arbitrate", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Recent Payment & Security Audit Telemetry
        if (recentSecurityLogs.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                PremiumSectionHeader(
                    title = "Recent Payment Security Events",
                    subtitle = "Latest immutable audit trail entries for payments & gateway changes"
                )
            }
            items(recentSecurityLogs, key = { "sec_${it.id}" }) { log ->
                PremiumSurfaceCard(elevated = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(log.action, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(formatShortDate(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    inspectTarget?.let { insp ->
        PaymentForensicDialog(
            inspection = insp,
            linkedDisputes = disputesByPayment[insp.payment.id].orEmpty(),
            onDismiss = { inspectTargetId = null },
            onOpenArbitrate = {
                val targetId = insp.payment.id
                inspectTargetId = null
                resolveTargetId = targetId
            },
            onFastForwardClearing = onFastForwardClearing,
            onShowMessage = onShowMessage
        )
    }

    resolveTarget?.let { pay ->
        val openDisp = disputesByPayment[pay.id].orEmpty().firstOrNull { !DisputeStage.fromWire(it.stage).isClosed }
        PaymentArbitrationDialog(
            payment = pay,
            openDispute = openDisp,
            onDismiss = { resolveTargetId = null },
            onConfirmArbitration = { nextStatus, cleanNote, splitAmt ->
                onResolvePayment(pay, nextStatus, cleanNote, splitAmt)
                resolveTargetId = null
            }
        )
    }
}
