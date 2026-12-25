package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.PaymentGatewayRegistry
import com.example.core.ProDocumentPrintEngine
import com.example.core.ReportRangeOption
import com.example.core.SecurityEngine
import com.example.data.AdvocateWalletSummary
import com.example.data.ClientRefundWalletSummary
import com.example.data.DisputeStage
import com.example.data.EnquiryStatus
import com.example.data.EscrowDispute
import com.example.data.LegalEnquiry
import com.example.data.PAYOUT_MIN_AMOUNT_INR
import com.example.data.PaymentGatewayProvider
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutMethod
import com.example.data.PayoutMethodType
import com.example.data.PayoutVerificationStatus
import com.example.data.PayoutWithdrawal
import com.example.data.REFUND_WITHDRAWAL_MIN_AMOUNT_INR
import com.example.data.SandboxCheckoutScenario
import com.example.data.SandboxPaymentMethod
import com.example.data.UserRole
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSubScreenTopBar
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState

private enum class EscrowFilter(val label: String) {
    ALL("All"),
    ESCROW("In Escrow"),
    CLIENT_TO_ADV("Client -> Adv"),
    REFUNDS("Refunds & Splits"),
    DISPUTED("Disputed"),
    PENDING("Pending")
}

private enum class AdvocateHubTab(val label: String) {
    LEDGER("Escrow Ledger"),
    WITHDRAWALS("Withdrawals"),
    BANK_UPI("Bank & UPI"),
    REPORTS("Reports")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EscrowPaymentHubScreen(
    paymentsState: UiState<List<PaymentRecord>>,
    enquiries: List<LegalEnquiry>,
    currentRole: UserRole,
    currentUserId: String,
    onBack: () -> Unit,
    onCreateInvoice: (enquiry: LegalEnquiry, baseAmountInr: Long, description: String, applyGst18: Boolean) -> Unit,
    onFundPendingEscrow: (
        payment: PaymentRecord,
        method: SandboxPaymentMethod,
        scenario: SandboxCheckoutScenario,
        payerHint: String,
        idempotencyKey: String
    ) -> Unit,
    onReleaseEscrow: (payment: PaymentRecord) -> Unit,
    onIssueAdvocateRefund: (payment: PaymentRecord, refundAmountInr: Long, reason: String) -> Unit,
    onClientDisputeOrRefundRequest: (payment: PaymentRecord, status: PaymentStatus, reason: String) -> Unit,
    onAdvocateAcknowledgePaid: (payment: PaymentRecord, reference: String?) -> Unit,
    onRequirePaymentPin: (title: String, subtitle: String, onAuthorized: () -> Unit) -> Unit,
    activeGatewayProvider: PaymentGatewayProvider = PaymentGatewayProvider.SANDBOX_SIMULATOR,
    razorpayWorkerUrl: String = "",
    razorpayBusy: Boolean = false,
    onPayWithRazorpay: (PaymentRecord) -> Unit = {},
    advocateWallet: AdvocateWalletSummary = AdvocateWalletSummary(),
    clientRefundWallet: ClientRefundWalletSummary = ClientRefundWalletSummary(),
    payoutMethodsState: UiState<List<PayoutMethod>> = UiState.Success(emptyList()),
    withdrawalsState: UiState<List<PayoutWithdrawal>> = UiState.Success(emptyList()),
    defaultAccountHolderName: String = "",
    onAddBankPayoutMethod: (holder: String, bankName: String, accountNumber: String, ifsc: String, accountType: String, setDefault: Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onAddUpiPayoutMethod: (holder: String, upiId: String, setDefault: Boolean) -> Unit = { _, _, _ -> },
    onUpdateBankPayoutMethod: (existing: PayoutMethod, holder: String, bankName: String, accountNumber: String, ifsc: String, accountType: String, setDefault: Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onUpdateUpiPayoutMethod: (existing: PayoutMethod, holder: String, upiId: String, setDefault: Boolean) -> Unit = { _, _, _, _ -> },
    onSetDefaultPayoutMethod: (String) -> Unit = {},
    onDeletePayoutMethod: (String) -> Unit = {},
    onRequestWithdrawal: (PayoutMethod, Long) -> Unit = { _, _ -> },
    onCancelWithdrawal: (PayoutWithdrawal) -> Unit = {},
    disputes: List<EscrowDispute> = emptyList(),
    onOpenDisputeCenter: (disputeId: String?, paymentId: String?) -> Unit = { _, _ -> }
) {
    BackHandler(onBack = onBack)
    val hubContext = LocalContext.current
    var selectedFilter by remember { mutableStateOf(EscrowFilter.ALL) }
    var advocateTab by remember { mutableStateOf(AdvocateHubTab.LEDGER) }
    var reportRange by remember { mutableStateOf(ReportRangeOption.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateInvoiceDialog by remember { mutableStateOf(false) }
    var showAddPayoutMethodDialog by remember { mutableStateOf(false) }
    var editingPayoutMethod by remember { mutableStateOf<PayoutMethod?>(null) }
    var showRequestWithdrawalDialog by remember { mutableStateOf(false) }
    var withdrawalReceiptTarget by remember { mutableStateOf<PayoutWithdrawal?>(null) }
    var fundTarget by remember { mutableStateOf<PaymentRecord?>(null) }
    var disputeTarget by remember { mutableStateOf<PaymentRecord?>(null) }
    var refundTarget by remember { mutableStateOf<PaymentRecord?>(null) }
    var invoiceViewerTarget by remember { mutableStateOf<PaymentRecord?>(null) }

    val payoutMethods = (payoutMethodsState as? UiState.Success)?.data.orEmpty()
    val withdrawals = (withdrawalsState as? UiState.Success)?.data.orEmpty()

    val allPayments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val inEscrowTotal = allPayments.filter { PaymentStatus.fromWire(it.status) == PaymentStatus.ESCROW_FUNDED }
        .sumOf { it.effectiveTotalInr }
    val releasedTotal = allPayments.filter {
        val st = PaymentStatus.fromWire(it.status)
        st == PaymentStatus.RELEASED || st == PaymentStatus.PAID || st == PaymentStatus.PARTIALLY_REFUNDED
    }.sumOf { it.netReleasedInr }
    val refundedTotal = allPayments.sumOf { it.effectiveRefundedInr }
    val disputedOrPendingTotal = allPayments.filter {
        val st = PaymentStatus.fromWire(it.status)
        st == PaymentStatus.DISPUTED || st == PaymentStatus.REFUND_REQUESTED || st == PaymentStatus.PENDING
    }.sumOf { it.effectiveTotalInr }

    val filteredPayments = remember(allPayments, selectedFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        val byStatus = when (selectedFilter) {
            EscrowFilter.ALL -> allPayments
            EscrowFilter.ESCROW -> allPayments.filter { PaymentStatus.fromWire(it.status) == PaymentStatus.ESCROW_FUNDED }
            EscrowFilter.CLIENT_TO_ADV -> allPayments.filter { it.direction != "ADVOCATE_TO_CLIENT" || it.isSplitSettlement }
            EscrowFilter.REFUNDS -> allPayments.filter {
                val st = PaymentStatus.fromWire(it.status)
                st == PaymentStatus.REFUNDED ||
                    st == PaymentStatus.PARTIALLY_REFUNDED ||
                    it.direction == "ADVOCATE_TO_CLIENT" ||
                    it.isSplitSettlement
            }
            EscrowFilter.DISPUTED -> allPayments.filter {
                val st = PaymentStatus.fromWire(it.status)
                st == PaymentStatus.DISPUTED || st == PaymentStatus.REFUND_REQUESTED
            }
            EscrowFilter.PENDING -> allPayments.filter { PaymentStatus.fromWire(it.status) == PaymentStatus.PENDING }
        }
        if (q.isBlank()) byStatus else byStatus.filter { p ->
            p.invoiceNumber.lowercase().contains(q) ||
                p.clientName.lowercase().contains(q) ||
                p.advocateName.lowercase().contains(q) ||
                (p.milestoneTitle?.lowercase()?.contains(q) == true) ||
                p.description.lowercase().contains(q) ||
                (p.gatewayOrderId?.lowercase()?.contains(q) == true) ||
                (p.paymentReference?.lowercase()?.contains(q) == true)
        }
    }

    val semantic = MaterialTheme.appColors

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        topBar = {
            PremiumSubScreenTopBar(
                title = "My Wallet & Escrow Vault",
                subtitle = "Escrow • Bank/UPI • PDF, Excel & CSV Reports",
                onBack = onBack,
                backTestTag = "escrow_hub_back_button",
                actions = {
                    if (currentRole == UserRole.ADVOCATE && enquiries.isNotEmpty()) {
                        IconButton(
                            onClick = { showCreateInvoiceDialog = true },
                            modifier = Modifier.testTag("escrow_create_invoice_action")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Create Pro Invoice", tint = semantic.onHero)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth)
                .imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sandbox Mode Ribbon
            item {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.goldBg,
                    border = BorderStroke(1.dp, semantic.goldBorder)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val rzpReady = activeGatewayProvider == PaymentGatewayProvider.RAZORPAY &&
                            razorpayWorkerUrl.trim().startsWith("https://")
                        Icon(
                            imageVector = if (rzpReady) Icons.Filled.Verified else Icons.Filled.Science,
                            contentDescription = if (rzpReady) "Razorpay Test Mode Ready" else "Sandbox Test Mode",
                            tint = semantic.onGoldBg
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (rzpReady) {
                                    "RAZORPAY TEST MODE READY — ₹0 Real Money Charged"
                                } else {
                                    "SANDBOX TESTING ONLY — ₹0 Real Money Charged"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onGoldBg
                            )
                            Text(
                                text = if (rzpReady) {
                                    "Active Slot: ${activeGatewayProvider.displayName} • Server HMAC-SHA256 Verified • PBKDF2 PIN Gate • SHA-256 Tamper-Evident Receipts."
                                } else {
                                    "Active Slot: ${activeGatewayProvider.displayName} • PBKDF2 PIN Gate • Idempotency Protection • SHA-256 Tamper-Evident Receipts. Ready for future live gateway keys."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onGoldBg.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            val verifiedPayoutMethods = payoutMethods.filter {
                it.verifiedByAdmin && it.resolvedVerificationStatus == PayoutVerificationStatus.VERIFIED
            }

            // Role-aware Wallet Hero Card (Advocate Earnings vs Client/Agent Refund Wallet)
            if (currentRole == UserRole.ADVOCATE) {
                item {
                    AdvocateWalletHeroCard(
                        wallet = advocateWallet,
                        payoutMethods = payoutMethods,
                        onClickWithdraw = {
                            if (payoutMethods.isEmpty()) {
                                advocateTab = AdvocateHubTab.BANK_UPI
                                editingPayoutMethod = null
                                showAddPayoutMethodDialog = true
                            } else if (verifiedPayoutMethods.isEmpty()) {
                                advocateTab = AdvocateHubTab.BANK_UPI
                            } else {
                                showRequestWithdrawalDialog = true
                            }
                        },
                        onClickManageAccounts = {
                            advocateTab = AdvocateHubTab.BANK_UPI
                        }
                    )
                }
            } else if (currentRole == UserRole.CLIENT || currentRole == UserRole.AGENT) {
                item {
                    ClientRefundWalletHeroCard(
                        role = currentRole,
                        wallet = clientRefundWallet,
                        payoutMethods = payoutMethods,
                        onClickWithdraw = {
                            if (payoutMethods.isEmpty()) {
                                advocateTab = AdvocateHubTab.BANK_UPI
                                editingPayoutMethod = null
                                showAddPayoutMethodDialog = true
                            } else if (verifiedPayoutMethods.isEmpty()) {
                                advocateTab = AdvocateHubTab.BANK_UPI
                            } else {
                                showRequestWithdrawalDialog = true
                            }
                        },
                        onClickManageAccounts = {
                            advocateTab = AdvocateHubTab.BANK_UPI
                        }
                    )
                }
            }

            // Unified 4-Tab Hub Switcher (Advocate, Client & Agent)
            if (currentRole == UserRole.ADVOCATE || currentRole == UserRole.CLIENT || currentRole == UserRole.AGENT) {
                val visibleTabs = AdvocateHubTab.entries
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        visibleTabs.forEach { tab ->
                            val badgeLabel = when (tab) {
                                AdvocateHubTab.LEDGER -> "${tab.label} (${allPayments.size})"
                                AdvocateHubTab.WITHDRAWALS -> "${tab.label} (${withdrawals.size})"
                                AdvocateHubTab.BANK_UPI -> "${tab.label} (${payoutMethods.size})"
                                AdvocateHubTab.REPORTS -> "Reports (PDF/Excel/CSV)"
                            }
                            FilterChip(
                                selected = advocateTab == tab,
                                onClick = { advocateTab = tab },
                                label = { Text(badgeLabel, fontWeight = if (advocateTab == tab) FontWeight.Bold else FontWeight.Medium) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("advocate_hub_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (advocateTab == AdvocateHubTab.LEDGER || (currentRole != UserRole.ADVOCATE && currentRole != UserRole.CLIENT && currentRole != UserRole.AGENT)) {
                // Executive Sovereign Navy Escrow Vault Summary Card
                item {
                    PremiumHeroCard(goldBorderAlpha = 0.65f, contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_escrow_vault_seal_1797421711468),
                                        contentDescription = "Escrow Vault Seal",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Column {
                                        Text(
                                            text = "Escrow Vault Ledger",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = semantic.onHero,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "SAC 998211 • SHA-256 Tamper-Sealed",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.goldBright
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                VaultKpiBox(
                                    label = "In Escrow Vault",
                                    amount = "₹$inEscrowTotal",
                                    accent = semantic.goldBright,
                                    modifier = Modifier.weight(1f)
                                )
                                VaultKpiBox(
                                    label = if (currentRole == UserRole.ADVOCATE) "Net Released" else "Paid to Adv.",
                                    amount = "₹$releasedTotal",
                                    accent = Color(0xFF7BE3B5),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                VaultKpiBox(
                                    label = "Refunds & Splits",
                                    amount = "₹$refundedTotal",
                                    accent = Color(0xFF8ED8F8),
                                    modifier = Modifier.weight(1f)
                                )
                                VaultKpiBox(
                                    label = "Pending / Disputed",
                                    amount = "₹$disputedOrPendingTotal",
                                    accent = Color(0xFFFFB4AB),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (currentRole == UserRole.ADVOCATE && enquiries.isNotEmpty()) {
                                Button(
                                    onClick = { showCreateInvoiceDialog = true },
                                    shape = AppDesignTokens.InputShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = semantic.goldBright, contentColor = semantic.heroEnd),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(AppDesignTokens.ButtonHeight)
                                        .testTag("escrow_hub_new_invoice_btn")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Create Pro GST Milestone Invoice", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // 4-Stage Privilege-Safe Escrow Dispute Center Banner
                item {
                    val activeDisputesCount = disputes.count { !DisputeStage.fromWire(it.stage).isClosed }
                    PremiumSurfaceCard(
                        elevated = true,
                        accentBorder = semantic.goldBorder,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = semantic.goldBg,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Gavel, contentDescription = null, tint = semantic.onGoldBg, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Column {
                                    Text(
                                        text = if (activeDisputesCount > 0) {
                                            "Escrow Dispute Center ($activeDisputesCount Active)"
                                        } else {
                                            "4-Stage Escrow Dispute Center"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "₹0 Fee (BCI Rule 36) • BSA s.132 Privilege Safe • Exact Rupee Split",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { onOpenDisputeCenter(null, null) },
                                shape = AppDesignTokens.InputShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.height(48.dp).testTag("escrow_open_dispute_center_btn")
                            ) {
                                Text("Open", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Quick-access Bank & UPI Vault prompt for Client & Agent inside Escrow Ledger
                if (currentRole == UserRole.CLIENT || currentRole == UserRole.AGENT) {
                    item {
                        val verifiedMethods = payoutMethods.count { it.resolvedVerificationStatus == PayoutVerificationStatus.VERIFIED }
                        PremiumSurfaceCard(
                            elevated = false,
                            accentBorder = if (payoutMethods.isEmpty()) semantic.warning.copy(alpha = 0.55f) else semantic.escrow.copy(alpha = 0.45f),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (payoutMethods.isEmpty()) semantic.warningBg else semantic.escrowBg,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.AccountBalance,
                                                contentDescription = null,
                                                tint = if (payoutMethods.isEmpty()) semantic.warning else semantic.escrow,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = if (payoutMethods.isEmpty()) {
                                                "Link Bank Account or UPI ID"
                                            } else {
                                                "Saved Bank & UPI Vault (${payoutMethods.size} • $verifiedMethods Verified)"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (payoutMethods.isEmpty()) {
                                                "Required for fast Escrow checkout & receiving refunds securely"
                                            } else {
                                                "Masked storage • SHA-256 sealed • Ready for Escrow & refunds"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { advocateTab = AdvocateHubTab.BANK_UPI },
                                    shape = AppDesignTokens.InputShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("escrow_ledger_manage_bank_upi_btn")
                                ) {
                                    Text(if (payoutMethods.isEmpty()) "Add" else "Manage", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Search Bar inside Escrow Ledger
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search invoice #, order ID, advocate, client...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search Ledger") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("escrow_ledger_search_input")
                    )
                }

                // Filter Chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EscrowFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter.label) },
                                modifier = Modifier.testTag("escrow_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                when (paymentsState) {
                    is UiState.Loading -> item {
                        PremiumShimmerLoadingList(itemCount = 3)
                    }

                    is UiState.Error -> item {
                        Text(paymentsState.message, color = semantic.error)
                    }

                    is UiState.Success -> {
                        if (filteredPayments.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.ReceiptLong,
                                    illustrationRes = R.drawable.img_empty_chambers_1797421712140,
                                    title = "No Matching Payment Records",
                                    subtitle = "Fund a milestone from any Matter Workspace or create a Pro GST Invoice to test Client <-> Advocate escrow and refund flows."
                                )
                            }
                        } else {
                            items(filteredPayments, key = { it.id }) { pay ->
                                val linkedDispute = disputes.firstOrNull { it.paymentId == pay.id }
                                ProPaymentLedgerCard(
                                    payment = pay,
                                    currentUserId = currentUserId,
                                    linkedDispute = linkedDispute,
                                    onViewInvoice = { invoiceViewerTarget = pay },
                                    onFundPendingEscrow = { fundTarget = pay },
                                    onReleaseEscrow = {
                                        onRequirePaymentPin(
                                            "Authorize Escrow Release",
                                            "Release ₹${pay.effectiveTotalInr} from Vault to ${pay.advocateName} (${pay.invoiceNumber})."
                                        ) {
                                            onReleaseEscrow(pay)
                                        }
                                    },
                                    onClientDispute = {
                                        if (linkedDispute != null) {
                                            onOpenDisputeCenter(linkedDispute.id, pay.id)
                                        } else {
                                            onOpenDisputeCenter(null, pay.id)
                                        }
                                    },
                                    onOpenDisputeCase = {
                                        onOpenDisputeCenter(linkedDispute?.id, pay.id)
                                    },
                                    onAdvocateRefund = { refundTarget = pay },
                                    onAdvocateMarkPaid = {
                                        onRequirePaymentPin(
                                            "Confirm Direct Payment Receipt",
                                            "Mark invoice ${pay.invoiceNumber} (₹${pay.effectiveTotalInr}) as PAID in direct chamber ledger."
                                        ) {
                                            onAdvocateAcknowledgePaid(pay, "DIRECT-RCV-${(1000..9999).random()}")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            } else if (advocateTab == AdvocateHubTab.WITHDRAWALS) {
                val isAdvocateRole = currentRole == UserRole.ADVOCATE
                val activeAvailable = if (isAdvocateRole) advocateWallet.availableToWithdrawInr else clientRefundWallet.availableToWithdrawInr
                val activeMin = if (isAdvocateRole) PAYOUT_MIN_AMOUNT_INR else REFUND_WITHDRAWAL_MIN_AMOUNT_INR
                val verifiedCount = payoutMethods.count { it.verifiedByAdmin && it.resolvedVerificationStatus == PayoutVerificationStatus.VERIFIED }
                val canTapWithdraw = activeAvailable >= activeMin && verifiedCount > 0

                item {
                    Button(
                        onClick = {
                            if (payoutMethods.isEmpty()) {
                                advocateTab = AdvocateHubTab.BANK_UPI
                                editingPayoutMethod = null
                                showAddPayoutMethodDialog = true
                            } else if (verifiedCount == 0) {
                                advocateTab = AdvocateHubTab.BANK_UPI
                            } else {
                                showRequestWithdrawalDialog = true
                            }
                        },
                        enabled = canTapWithdraw || payoutMethods.isEmpty(),
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AppDesignTokens.ButtonHeight)
                            .testTag("withdrawals_tab_request_btn")
                    ) {
                        Icon(Icons.Filled.CurrencyRupee, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                payoutMethods.isEmpty() -> "Link Bank/UPI to Withdraw"
                                verifiedCount == 0 -> "Awaiting Admin Bank/UPI Verification"
                                activeAvailable >= activeMin -> if (isAdvocateRole) {
                                    "Withdraw Earnings (Available: ₹$activeAvailable)"
                                } else {
                                    "Withdraw Refund (Available: ₹$activeAvailable)"
                                }
                                else -> "Minimum ₹$activeMin Available Balance Required"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                when (withdrawalsState) {
                    is UiState.Loading -> item {
                        PremiumShimmerLoadingList(itemCount = 3)
                    }
                    is UiState.Error -> item {
                        Text(withdrawalsState.message, color = semantic.error)
                    }
                    is UiState.Success -> {
                        if (withdrawals.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.AccountBalanceWallet,
                                    illustrationRes = R.drawable.img_empty_chambers_1797421712140,
                                    title = "No Withdrawal Requests Yet",
                                    subtitle = if (isAdvocateRole) {
                                        "Once Client/Agent releases Escrow and the 3-day security clearing completes, withdraw to your Admin-verified Bank Account (IFSC) or UPI with ₹0 platform commission."
                                    } else {
                                        "When a dispute split or partial refund is credited to your Refund Wallet, withdraw to your Admin-verified Bank Account (IFSC) or UPI with ₹0 fee (min ₹$REFUND_WITHDRAWAL_MIN_AMOUNT_INR)."
                                    }
                                )
                            }
                        } else {
                            items(withdrawals, key = { it.id }) { wd ->
                                WithdrawalHistoryCard(
                                    withdrawal = wd,
                                    onCancelRequest = { onCancelWithdrawal(wd) },
                                    onViewReceipt = { withdrawalReceiptTarget = wd }
                                )
                            }
                        }
                    }
                }
            } else if (advocateTab == AdvocateHubTab.BANK_UPI) {
                // Role-Aware Bank Account (IFSC) & UPI Vault Tab (Advocate, Client & Agent)
                if (currentRole == UserRole.CLIENT || currentRole == UserRole.AGENT) {
                    item {
                        RolePaymentMethodsHeroCard(
                            role = currentRole,
                            payoutMethods = payoutMethods,
                            onClickAdd = {
                                editingPayoutMethod = null
                                showAddPayoutMethodDialog = true
                            }
                        )
                    }
                } else {
                    item {
                        Button(
                            onClick = {
                                editingPayoutMethod = null
                                showAddPayoutMethodDialog = true
                            },
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppDesignTokens.ButtonHeight)
                                .testTag("bank_upi_tab_add_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Add Bank Account (IFSC) or UPI ID", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Security Protection Summary Banner
                item {
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.tealBg,
                        border = BorderStroke(1.dp, semantic.teal.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = semantic.teal)
                            Text(
                                text = "Vault Security: Full account numbers are NEVER stored (masked last-4 + SHA-256 fingerprint only). Every Add/Edit/Delete is PIN-gated, sealed with SHA-256, and resets Admin verification to Pending.",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.teal
                            )
                        }
                    }
                }

                when (payoutMethodsState) {
                    is UiState.Loading -> item {
                        PremiumShimmerLoadingList(itemCount = 2)
                    }
                    is UiState.Error -> item {
                        Text(payoutMethodsState.message, color = semantic.error)
                    }
                    is UiState.Success -> {
                        if (payoutMethods.isEmpty()) {
                            val emptyTitle = when (currentRole) {
                                UserRole.CLIENT -> "No Payment / Refund Accounts Linked"
                                UserRole.AGENT -> "No Agency Bank / UPI Accounts Linked"
                                else -> "No Payout Accounts Linked"
                            }
                            val emptySubtitle = when (currentRole) {
                                UserRole.CLIENT -> "Add your UPI ID or Indian Bank Account (IFSC) to select quickly during Escrow funding and receive Advocate refunds securely. Verified by Super Admin."
                                UserRole.AGENT -> "Add your Agency Bank Account (IFSC) or UPI ID for Escrow payments, client settlements, and verified refunds. Verified by Super Admin."
                                else -> "Add your Indian Bank Account (NEFT/IMPS with 11-char IFSC) or UPI ID (GPay / PhonePe / BHIM). Account numbers are masked and strictly private to you & Super Admin."
                            }
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.AccountBalance,
                                    illustrationRes = R.drawable.img_empty_chambers_1797421712140,
                                    title = emptyTitle,
                                    subtitle = emptySubtitle
                                )
                            }
                        } else {
                            items(payoutMethods, key = { it.id }) { method ->
                                PayoutMethodCard(
                                    method = method,
                                    onSetDefault = { onSetDefaultPayoutMethod(method.id) },
                                    onEdit = {
                                        onRequirePaymentPin(
                                            "Authorize Account Edit",
                                            "Verify your PIN to edit ${method.destinationLabel}. Verification will reset to Pending until re-reviewed by Admin."
                                        ) {
                                            editingPayoutMethod = method
                                            showAddPayoutMethodDialog = true
                                        }
                                    },
                                    onDelete = {
                                        onRequirePaymentPin(
                                            "Authorize Account Removal",
                                            "Verify your PIN to permanently remove ${method.destinationLabel} from your vault."
                                        ) {
                                            onDeletePayoutMethod(method.id)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            } else if (advocateTab == AdvocateHubTab.REPORTS) {
                roleWalletReportsItems(
                    role = currentRole,
                    ownerName = defaultAccountHolderName,
                    payments = allPayments,
                    withdrawals = withdrawals,
                    payoutMethods = payoutMethods,
                    selectedRange = reportRange,
                    onSelectRange = { reportRange = it },
                    onShowMessage = { msg ->
                        android.widget.Toast.makeText(hubContext, msg, android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
        }
    }

    if (showCreateInvoiceDialog) {
        CreateProGstInvoiceDialog(
            enquiries = enquiries,
            onDismiss = { showCreateInvoiceDialog = false },
            onCreate = { enq, baseAmt, desc, gst18 ->
                onCreateInvoice(enq, baseAmt, desc, gst18)
                showCreateInvoiceDialog = false
            }
        )
    }

    fundTarget?.let { pay ->
        FundPendingEscrowDialog(
            payment = pay,
            activeGatewayProvider = activeGatewayProvider,
            razorpayWorkerUrl = razorpayWorkerUrl,
            razorpayBusy = razorpayBusy,
            savedMethods = payoutMethods,
            onClickManageMethods = {
                fundTarget = null
                advocateTab = AdvocateHubTab.BANK_UPI
            },
            onDismiss = { fundTarget = null },
            onPayWithRazorpay = {
                fundTarget = null
                onRequirePaymentPin(
                    "Authorize Razorpay Checkout",
                    "Open Razorpay Test Checkout for ₹${pay.effectiveTotalInr} (${pay.invoiceNumber})."
                ) {
                    onPayWithRazorpay(pay)
                }
            },
            onProceed = { method, scenario, payerHint, idemKey ->
                fundTarget = null
                onRequirePaymentPin(
                    "Authorize Pro Sandbox Checkout",
                    "Lock ₹${pay.effectiveTotalInr} (₹0 real charge) via ${method.label} [${scenario.label}] for ${pay.invoiceNumber}."
                ) {
                    onFundPendingEscrow(pay, method, scenario, payerHint, idemKey)
                }
            }
        )
    }

    disputeTarget?.let { pay ->
        ClientRefundOrDisputeDialog(
            payment = pay,
            onDismiss = { disputeTarget = null },
            onSubmit = { status, reason ->
                disputeTarget = null
                onClientDisputeOrRefundRequest(pay, status, reason)
            }
        )
    }

    refundTarget?.let { pay ->
        AdvocateIssueRefundDialog(
            payment = pay,
            onDismiss = { refundTarget = null },
            onProceed = { refundAmt, reason ->
                refundTarget = null
                onRequirePaymentPin(
                    "Authorize Advocate -> Client Refund",
                    "Issue Credit Note refund of ₹$refundAmt back to ${pay.clientName} for ${pay.invoiceNumber}."
                ) {
                    onIssueAdvocateRefund(pay, refundAmt, reason)
                }
            }
        )
    }

    invoiceViewerTarget?.let { pay ->
        ProGstInvoiceViewerDialog(
            payment = pay,
            onDismiss = { invoiceViewerTarget = null }
        )
    }

    if (showAddPayoutMethodDialog) {
        val roleTitle = when (currentRole) {
            UserRole.CLIENT -> "Add Payment / Refund Account"
            UserRole.AGENT -> "Add Agency Bank / UPI Account"
            else -> "Add Payout Bank / UPI Account"
        }
        val purposeNote = when (currentRole) {
            UserRole.CLIENT -> "Used for fast Escrow funding and receiving refunds. Only last 4 digits + SHA-256 fingerprint are stored; Super Admin verifies your account."
            UserRole.AGENT -> "Used for agency Escrow funding, settlements, and refunds. Only last 4 digits + SHA-256 fingerprint are stored; Super Admin verifies your account."
            else -> "Used for withdrawing cleared Escrow earnings (₹0 fee). Only last 4 digits + SHA-256 fingerprint are stored; Super Admin verifies your account."
        }
        AddPayoutMethodDialog(
            defaultHolderName = defaultAccountHolderName,
            isFirstMethod = payoutMethods.isEmpty(),
            editingMethod = editingPayoutMethod,
            roleTitle = roleTitle,
            purposeNote = purposeNote,
            onAddBank = { holder, bankName, accNum, ifsc, accType, setDef ->
                showAddPayoutMethodDialog = false
                editingPayoutMethod = null
                onRequirePaymentPin(
                    "Authorize New Bank Account",
                    "Confirm your PIN to save $bankName (•••• ${accNum.takeLast(4)}) securely."
                ) {
                    onAddBankPayoutMethod(holder, bankName, accNum, ifsc, accType, setDef)
                }
            },
            onAddUpi = { holder, upiId, setDef ->
                showAddPayoutMethodDialog = false
                editingPayoutMethod = null
                onRequirePaymentPin(
                    "Authorize New UPI ID",
                    "Confirm your PIN to save $upiId securely."
                ) {
                    onAddUpiPayoutMethod(holder, upiId, setDef)
                }
            },
            onUpdateBank = { existing, holder, bankName, accNum, ifsc, accType, setDef ->
                showAddPayoutMethodDialog = false
                editingPayoutMethod = null
                onUpdateBankPayoutMethod(existing, holder, bankName, accNum, ifsc, accType, setDef)
            },
            onUpdateUpi = { existing, holder, upiId, setDef ->
                showAddPayoutMethodDialog = false
                editingPayoutMethod = null
                onUpdateUpiPayoutMethod(existing, holder, upiId, setDef)
            },
            onDismiss = {
                showAddPayoutMethodDialog = false
                editingPayoutMethod = null
            }
        )
    }

    if (showRequestWithdrawalDialog) {
        val isAdvocateRole = currentRole == UserRole.ADVOCATE
        val activeAvailable = if (isAdvocateRole) advocateWallet.availableToWithdrawInr else clientRefundWallet.availableToWithdrawInr
        val activeMin = if (isAdvocateRole) PAYOUT_MIN_AMOUNT_INR else REFUND_WITHDRAWAL_MIN_AMOUNT_INR
        val activeTitle = if (isAdvocateRole) "Withdraw Net Released Money" else "Withdraw Dispute Refund"
        val activeSource = if (isAdvocateRole) "Fee Earnings" else "Dispute Refund"
        RequestWithdrawalDialog(
            availableBalanceInr = activeAvailable,
            payoutMethods = payoutMethods,
            minAmountInr = activeMin,
            title = activeTitle,
            sourceLabel = activeSource,
            onConfirmWithdrawal = { method, amountInr ->
                showRequestWithdrawalDialog = false
                onRequirePaymentPin(
                    "Authorize Payout Withdrawal",
                    "Confirm withdrawal of ₹$amountInr ($activeSource • ₹0 fee) to ${method.destinationLabel}."
                ) {
                    onRequestWithdrawal(method, amountInr)
                    advocateTab = AdvocateHubTab.WITHDRAWALS
                }
            },
            onDismiss = { showRequestWithdrawalDialog = false }
        )
    }

    withdrawalReceiptTarget?.let { wd ->
        PayoutReceiptDialog(
            withdrawal = wd,
            onDismiss = { withdrawalReceiptTarget = null }
        )
    }
}

@Composable
private fun VaultKpiBox(
    label: String,
    amount: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = semantic.onHero.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, semantic.onHero.copy(alpha = 0.14f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted, maxLines = 1)
            Text(
                text = amount,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ProPaymentLedgerCard(
    payment: PaymentRecord,
    currentUserId: String,
    linkedDispute: EscrowDispute? = null,
    onViewInvoice: () -> Unit,
    onFundPendingEscrow: () -> Unit,
    onReleaseEscrow: () -> Unit,
    onClientDispute: () -> Unit,
    onOpenDisputeCase: () -> Unit = onClientDispute,
    onAdvocateRefund: () -> Unit,
    onAdvocateMarkPaid: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val status = PaymentStatus.fromWire(payment.status)
    val isClient = currentUserId == payment.clientId
    val isAdvocate = currentUserId == payment.advocateId
    val isRefundFlow = payment.direction == "ADVOCATE_TO_CLIENT" ||
        status == PaymentStatus.REFUNDED || status == PaymentStatus.PARTIALLY_REFUNDED
    val integrityOk = remember(payment) { payment.verifyLedgerIntegrity() }

    val (badgeBg, badgeFg) = when (status) {
        PaymentStatus.PENDING -> semantic.goldBg to semantic.onGoldBg
        PaymentStatus.ESCROW_FUNDED -> semantic.tealBg to semantic.teal
        PaymentStatus.RELEASED, PaymentStatus.PAID, PaymentStatus.RESOLVED -> semantic.escrowBg to semantic.escrow
        PaymentStatus.PARTIALLY_REFUNDED, PaymentStatus.REFUNDED -> semantic.infoBg to semantic.info
        PaymentStatus.DISPUTED, PaymentStatus.REFUND_REQUESTED -> semantic.errorBg to semantic.error
    }

    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header: Direction + Invoice # + Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                        contentDescription = null,
                        tint = if (isRefundFlow) semantic.info else semantic.gold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = when {
                            payment.isSplitSettlement -> "SPLIT SETTLEMENT"
                            isRefundFlow -> "ADV -> CLIENT REFUND"
                            else -> "CLIENT -> ADVOCATE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (payment.isSplitSettlement) semantic.teal else if (isRefundFlow) semantic.info else semantic.gold
                    )
                }
                PremiumStatusPill(
                    label = status.label,
                    foreground = badgeFg,
                    background = badgeBg
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = payment.milestoneTitle ?: payment.description,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${payment.invoiceNumber} • ${if (isClient) payment.advocateName else payment.clientName}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "₹${payment.effectiveTotalInr}",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (payment.effectiveGstInr > 0L) {
                        Text(
                            text = "incl. GST ₹${payment.effectiveGstInr}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 4-Stage Visual Escrow Lifecycle Stepper
            EscrowLifecycleStepper(status = status)

            if (!payment.gatewayOrderId.isNullOrBlank() || !payment.gatewayProvider.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!payment.gatewayProvider.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text(
                                text = PaymentGatewayProvider.fromWire(payment.gatewayProvider).wireValue,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (!payment.gatewayOrderId.isNullOrBlank()) {
                        Text(
                            text = "Order: ${payment.gatewayOrderId}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            if (payment.effectiveRefundedInr > 0L) {
                Surface(shape = RoundedCornerShape(8.dp), color = semantic.infoBg) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (payment.isSplitSettlement) {
                                    "Split Refund to Wallet: ₹${payment.effectiveRefundedInr} • Advocate Share: ₹${payment.netReleasedInr} (${payment.creditNoteNumber ?: "Credit Note"})"
                                } else {
                                    "Refunded to Client Wallet: ₹${payment.effectiveRefundedInr} (${payment.creditNoteNumber ?: "Credit Note"})"
                                },
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.info,
                                fontWeight = FontWeight.Bold
                            )
                            if (payment.effectiveGstInr > 0L) {
                                Text(
                                    text = "Credit Note Reversal • Base: ₹${payment.refundedBaseInr} • GST: ₹${payment.refundedGstInr}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.info
                                )
                            }
                            if (!payment.refundReason.isNullOrBlank()) {
                                Text(payment.refundReason, style = MaterialTheme.typography.bodySmall, color = semantic.info)
                            }
                        }
                    }
                }
            }

            if (!payment.issueNote.isNullOrBlank() && (status == PaymentStatus.DISPUTED || status == PaymentStatus.REFUND_REQUESTED)) {
                Surface(shape = RoundedCornerShape(8.dp), color = semantic.errorBg) {
                    Text(
                        text = "Dispute / Refund Note: ${payment.issueNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.error,
                        modifier = Modifier.fillMaxWidth().padding(10.dp)
                    )
                }
            }

            if (!payment.adminResolutionNote.isNullOrBlank()) {
                Surface(shape = RoundedCornerShape(8.dp), color = semantic.escrowBg) {
                    Text(
                        text = "Super Admin Arbitration: ${payment.adminResolutionNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.escrow,
                        modifier = Modifier.fillMaxWidth().padding(10.dp)
                    )
                }
            }

            // Cryptographic Integrity & GST Invoice + Print Row
            val cardContext = LocalContext.current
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
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = "Ledger Integrity",
                        tint = if (integrityOk) semantic.teal else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (integrityOk) "SHA-256 Sealed • ${SecurityEngine.shortHash(payment.ledgerHash)}" else "Pre-V2 Record",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (integrityOk) semantic.teal else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onViewInvoice,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Invoice")
                    }
                    IconButton(
                        onClick = {
                            ProDocumentPrintEngine.printPaymentReceipt(
                                context = cardContext,
                                payment = payment
                            )
                        },
                        modifier = Modifier.testTag("pay_print_receipt_${payment.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Print,
                            contentDescription = "Print or Save PDF Payment Receipt",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            HorizontalDivider(color = semantic.cardBorder)

            // Role-Based Two-Way Payment Actions
            if (isClient && !status.isTerminal()) {
                when (status) {
                    PaymentStatus.PENDING -> {
                        Button(
                            onClick = onFundPendingEscrow,
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pay_fund_escrow_${payment.id}")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Fund Sandbox Escrow (₹${payment.effectiveTotalInr})", fontWeight = FontWeight.Bold)
                        }
                    }

                    PaymentStatus.ESCROW_FUNDED -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onReleaseEscrow,
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                                modifier = Modifier.weight(1.2f).height(48.dp).testTag("pay_release_escrow_${payment.id}")
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Release Escrow", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onClientDispute,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Refund / Dispute")
                            }
                        }
                    }

                    PaymentStatus.RELEASED, PaymentStatus.PAID, PaymentStatus.PARTIALLY_REFUNDED -> {
                        OutlinedButton(
                            onClick = onClientDispute,
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Filled.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Request Refund / Open Dispute")
                        }
                    }

                    else -> Unit
                }
            } else if (isAdvocate && !status.isTerminal()) {
                when (status) {
                    PaymentStatus.PENDING -> {
                        OutlinedButton(
                            onClick = onAdvocateMarkPaid,
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mark Direct Chamber Payment Received")
                        }
                    }

                    PaymentStatus.ESCROW_FUNDED,
                    PaymentStatus.RELEASED,
                    PaymentStatus.PAID,
                    PaymentStatus.PARTIALLY_REFUNDED,
                    PaymentStatus.REFUND_REQUESTED,
                    PaymentStatus.DISPUTED -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onAdvocateRefund,
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.buttonColors(containerColor = semantic.info, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pay_advocate_refund_${payment.id}")
                            ) {
                                Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Issue Full / Partial Refund to Client (Credit Note)", fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = onOpenDisputeCase,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pay_advocate_dispute_${payment.id}")
                            ) {
                                Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (linkedDispute != null) {
                                        "Open Dispute Case ${linkedDispute.caseNumber} (${DisputeStage.fromWire(linkedDispute.stage).shortLabel})"
                                    } else {
                                        "Open 4-Stage Escrow Dispute (₹0 Fee)"
                                    }
                                )
                            }
                        }
                    }

                    else -> Unit
                }
            } else if (!isClient && !isAdvocate) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Read-Only Coordinator View",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Agent Coordinator View — Client authorizes Escrow & Release",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (isClient && (status == PaymentStatus.DISPUTED || status == PaymentStatus.REFUND_REQUESTED)) {
                OutlinedButton(
                    onClick = onOpenDisputeCase,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pay_view_dispute_${payment.id}")
                ) {
                    Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (linkedDispute != null) {
                            "View Dispute ${linkedDispute.caseNumber} (${DisputeStage.fromWire(linkedDispute.stage).shortLabel})"
                        } else {
                            "Open 4-Stage Escrow Dispute (₹0 Fee)"
                        }
                    )
                }
            } else if (linkedDispute != null && status.isTerminal()) {
                OutlinedButton(
                    onClick = onOpenDisputeCase,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pay_view_dispute_${payment.id}")
                ) {
                    Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("View Dispute ${linkedDispute.caseNumber} (${DisputeStage.fromWire(linkedDispute.stage).shortLabel})")
                }
            }
        }
    }
}

@Composable
private fun CreateProGstInvoiceDialog(
    enquiries: List<LegalEnquiry>,
    onDismiss: () -> Unit,
    onCreate: (enquiry: LegalEnquiry, baseAmountInr: Long, description: String, applyGst18: Boolean) -> Unit
) {
    val prioritizedEnquiries = remember(enquiries) {
        enquiries.sortedBy { EnquiryStatus.fromWire(it.status).terminal() }
    }
    var selectedEnquiry by remember(prioritizedEnquiries) { mutableStateOf(prioritizedEnquiries.firstOrNull()) }
    var baseAmountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var applyGst18 by remember { mutableStateOf(false) }

    val baseAmt = baseAmountText.toLongOrNull() ?: 0L
    val breakdown = remember(baseAmt, applyGst18) { SecurityEngine.computeGstBreakdown(baseAmt, applyGst18) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Pro GST Fee Invoice") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Matter:", style = MaterialTheme.typography.labelMedium)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 170.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    prioritizedEnquiries.take(25).forEach { enq ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { selectedEnquiry = enq },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedEnquiry?.id == enq.id, onClick = { selectedEnquiry = enq })
                            Text(
                                text = "${enq.subject} (${enq.clientName})",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = baseAmountText,
                    onValueChange = { baseAmountText = it.filter { ch -> ch.isDigit() }.take(8) },
                    label = { Text("Base Professional Fee (INR) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Invoice / Milestone Description *") },
                    placeholder = { Text("e.g., Drafting & Filing Writ Petition — Stage 1") },
                    minLines = 2,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { applyGst18 = !applyGst18 }
                ) {
                    Checkbox(checked = applyGst18, onCheckedChange = { applyGst18 = it })
                    Text("Apply 18% GST (SAC 998211) instead of 0% RCM", style = MaterialTheme.typography.bodySmall)
                }
                if (baseAmt > 0L) {
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Base Fee: ₹${breakdown.baseAmountInr}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall)
                            Text("GST (${breakdown.gstRatePercent}%): ₹${breakdown.gstAmountInr}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall)
                            Text("Total Invoice: ₹${breakdown.totalAmountInr}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val enq = selectedEnquiry
                    if (enq != null && baseAmt >= 1L && description.trim().length >= 3) {
                        onCreate(enq, baseAmt, description.trim(), applyGst18)
                    }
                },
                enabled = selectedEnquiry != null && baseAmt >= 1L && description.trim().length >= 3
            ) {
                Text("Issue Invoice")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EscrowLifecycleStepper(status: PaymentStatus) {
    val semantic = MaterialTheme.appColors
    val activeStep = when (status) {
        PaymentStatus.PENDING -> 1
        PaymentStatus.ESCROW_FUNDED -> 2
        PaymentStatus.DISPUTED, PaymentStatus.REFUND_REQUESTED -> 3
        PaymentStatus.RELEASED, PaymentStatus.PAID, PaymentStatus.PARTIALLY_REFUNDED, PaymentStatus.REFUNDED, PaymentStatus.RESOLVED -> 4
    }
    val stepLabels = listOf(
        "Issued",
        "Escrow",
        if (status == PaymentStatus.DISPUTED || status == PaymentStatus.REFUND_REQUESTED) "Review" else "Verified",
        if (status == PaymentStatus.REFUNDED || status == PaymentStatus.PARTIALLY_REFUNDED) "Refunded" else "Settled"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        stepLabels.forEachIndexed { idx, label ->
            val stepNum = idx + 1
            val reached = stepNum <= activeStep
            val isAlert = stepNum == 3 && (status == PaymentStatus.DISPUTED || status == PaymentStatus.REFUND_REQUESTED)
            val tint = when {
                isAlert -> semantic.error
                reached -> semantic.escrow
                else -> MaterialTheme.colorScheme.outline
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(tint, RoundedCornerShape(999.dp))
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (reached) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (stepNum == activeStep) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun FundPendingEscrowDialog(
    payment: PaymentRecord,
    activeGatewayProvider: PaymentGatewayProvider,
    razorpayWorkerUrl: String = "",
    razorpayBusy: Boolean = false,
    savedMethods: List<PayoutMethod> = emptyList(),
    onClickManageMethods: () -> Unit = {},
    onDismiss: () -> Unit,
    onPayWithRazorpay: () -> Unit = {},
    onProceed: (
        method: SandboxPaymentMethod,
        scenario: SandboxCheckoutScenario,
        payerHint: String,
        idempotencyKey: String
    ) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val defaultSaved = remember(savedMethods) {
        savedMethods.firstOrNull { it.defaultMethod } ?: savedMethods.firstOrNull()
    }
    var selectedSavedMethodId by remember(savedMethods) { mutableStateOf(defaultSaved?.id) }
    var selected by remember(defaultSaved?.id) {
        mutableStateOf(
            when (defaultSaved?.let { PayoutMethodType.fromWire(it.methodType) }) {
                PayoutMethodType.BANK_ACCOUNT -> SandboxPaymentMethod.SANDBOX_NETBANKING
                else -> SandboxPaymentMethod.SANDBOX_UPI
            }
        )
    }
    var scenario by remember { mutableStateOf(SandboxCheckoutScenario.INSTANT_SUCCESS) }
    var payerHint by remember(defaultSaved?.id) {
        mutableStateOf(defaultSaved?.destinationLabel?.take(32) ?: "client@okaxis")
    }
    val idempotencyKey = remember(payment.id) { PaymentGatewayRegistry.newIdempotencyKey() }

    val rails = listOf(
        SandboxPaymentMethod.SANDBOX_UPI,
        SandboxPaymentMethod.SANDBOX_CARD,
        SandboxPaymentMethod.SANDBOX_NETBANKING
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Shield, contentDescription = null, tint = semantic.gold) },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Pro Sandbox Escrow Checkout", fontWeight = FontWeight.Bold)
                Text(
                    text = "${activeGatewayProvider.displayName} • ₹0 Real Charge",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.warning
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Itemized Summary Card
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.heroEnd,
                    border = BorderStroke(1.dp, semantic.gold)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Invoice", style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted)
                            Text(payment.invoiceNumber, fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = semantic.goldBright)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Base Legal Fee", style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted)
                            Text("₹${payment.effectiveBaseInr}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = semantic.onHero)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("GST (${payment.gstRatePercent ?: 0}%)", style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted)
                            Text("₹${payment.effectiveGstInr}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = semantic.onHero)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Platform Fee (BCI Rule 36)", style = MaterialTheme.typography.labelSmall, color = semantic.onHeroMuted)
                            Text("₹0", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = semantic.goldBright)
                        }
                        HorizontalDivider(color = semantic.onHero.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 2.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Escrow Lock Total", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = semantic.onHero)
                            Text("₹${payment.effectiveTotalInr}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = semantic.goldBright)
                        }
                    }
                }

                if (activeGatewayProvider == PaymentGatewayProvider.RAZORPAY) {
                    val workerReady = razorpayWorkerUrl.startsWith("https://")
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (workerReady) semantic.escrowBg else semantic.warningBg,
                        border = BorderStroke(1.dp, (if (workerReady) semantic.escrow else semantic.warning).copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (workerReady) "Razorpay Official Checkout Ready (UPI / Cards / NetBanking)" else "Razorpay selected — Cloudflare Worker URL pending",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (workerReady) semantic.escrow else semantic.warning
                            )
                            if (workerReady) {
                                Button(
                                    enabled = !razorpayBusy,
                                    onClick = onPayWithRazorpay,
                                    colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("razorpay_checkout_pay_btn")
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (razorpayBusy) "Opening Razorpay..." else "Pay ₹${payment.effectiveTotalInr} via Razorpay")
                                }
                            } else {
                                Text(
                                    text = "Admin → Payments → Razorpay ma Cloudflare Worker URL save karo athva niche Sandbox Vault (₹0) vapro.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Saved Bank & UPI Vault Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Saved Bank & UPI Vault", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    TextButton(
                        onClick = onClickManageMethods,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("checkout_manage_bank_upi_btn")
                    ) {
                        Text(if (savedMethods.isEmpty()) "+ Add" else "Manage")
                    }
                }
                if (savedMethods.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = semantic.warningBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No Bank Account or UPI ID saved yet. Add one in your Vault for faster Escrow payments & verified refunds, or enter a test handle below.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    savedMethods.forEach { pm ->
                        val isUpiPm = PayoutMethodType.fromWire(pm.methodType) == PayoutMethodType.UPI
                        val vStatus = pm.resolvedVerificationStatus
                        val isPicked = selectedSavedMethodId == pm.id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isPicked) semantic.escrowBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, if (isPicked) semantic.escrow else semantic.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    selectedSavedMethodId = pm.id
                                    selected = if (isUpiPm) SandboxPaymentMethod.SANDBOX_UPI else SandboxPaymentMethod.SANDBOX_NETBANKING
                                    payerHint = pm.destinationLabel.take(32)
                                }
                                .testTag("checkout_saved_method_${pm.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RadioButton(
                                    selected = isPicked,
                                    onClick = {
                                        selectedSavedMethodId = pm.id
                                        selected = if (isUpiPm) SandboxPaymentMethod.SANDBOX_UPI else SandboxPaymentMethod.SANDBOX_NETBANKING
                                        payerHint = pm.destinationLabel.take(32)
                                    }
                                )
                                Icon(
                                    imageVector = if (isUpiPm) Icons.Filled.QrCode2 else Icons.Filled.AccountBalance,
                                    contentDescription = null,
                                    tint = if (isUpiPm) semantic.teal else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pm.destinationLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val statusLabel = when (vStatus) {
                                        PayoutVerificationStatus.VERIFIED -> "Admin Verified"
                                        PayoutVerificationStatus.PENDING -> "Pending Verification"
                                        PayoutVerificationStatus.REJECTED -> "Rejected"
                                    }
                                    Text(
                                        text = "${pm.accountHolderName} • $statusLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (vStatus) {
                                            PayoutVerificationStatus.VERIFIED -> semantic.escrow
                                            PayoutVerificationStatus.REJECTED -> semantic.error
                                            else -> semantic.warning
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Text("1. Select Test Payment Rail", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                rails.forEach { rail ->
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                            selected = rail
                            selectedSavedMethodId = null
                            payerHint = when (rail) {
                                SandboxPaymentMethod.SANDBOX_UPI -> "client@okaxis"
                                SandboxPaymentMethod.SANDBOX_CARD -> "VISA •••• 4242"
                                SandboxPaymentMethod.SANDBOX_NETBANKING -> "HDFC Test Bank"
                                else -> ""
                            }
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == rail,
                            onClick = {
                                selected = rail
                                selectedSavedMethodId = null
                            }
                        )
                        Column {
                            Text(rail.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(rail.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                OutlinedTextField(
                    value = payerHint,
                    onValueChange = { payerHint = it.take(32) },
                    label = { Text("Selected / Test Payer Handle (Masked)") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("2. Sandbox Test Outcome Simulator", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                SandboxCheckoutScenario.entries.forEach { sc ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { scenario = sc },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = scenario == sc, onClick = { scenario = sc })
                        Column {
                            Text(sc.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(sc.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Surface(shape = RoundedCornerShape(8.dp), color = semantic.tealBg) {
                    Text(
                        text = "Idempotency Key: $idempotencyKey\nProtected against double-charge • Mandatory PIN/Biometric step next.",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.teal,
                        modifier = Modifier.fillMaxWidth().padding(8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onProceed(selected, scenario, payerHint.trim(), idempotencyKey) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("pro_checkout_authorize_pin_btn")
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Authorize with PIN")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ClientRefundOrDisputeDialog(
    payment: PaymentRecord,
    onDismiss: () -> Unit,
    onSubmit: (PaymentStatus, String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var selectedStatus by remember { mutableStateOf(PaymentStatus.REFUND_REQUESTED) }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request Refund or Open Dispute") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Freezes escrow release on ${payment.invoiceNumber} (₹${payment.effectiveTotalInr}). Advocate may issue a direct refund, or Super Admin will arbitrate.",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { selectedStatus = PaymentStatus.REFUND_REQUESTED }) {
                    RadioButton(selected = selectedStatus == PaymentStatus.REFUND_REQUESTED, onClick = { selectedStatus = PaymentStatus.REFUND_REQUESTED })
                    Text("Request Full / Partial Refund from Advocate", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { selectedStatus = PaymentStatus.DISPUTED }) {
                    RadioButton(selected = selectedStatus == PaymentStatus.DISPUTED, onClick = { selectedStatus = PaymentStatus.DISPUTED })
                    Text("Escalate Formal Escrow Dispute to Super Admin", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Detailed Reason *") },
                    minLines = 3,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedStatus, reason.trim()) },
                enabled = reason.trim().length >= 5,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.error)
            ) {
                Text("Submit")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AdvocateIssueRefundDialog(
    payment: PaymentRecord,
    onDismiss: () -> Unit,
    onProceed: (refundAmountInr: Long, reason: String) -> Unit
) {
    val maxRefund = payment.effectiveTotalInr
    var fullRefund by remember { mutableStateOf(true) }
    var customAmountText by remember { mutableStateOf((maxRefund / 2L).coerceAtLeast(1L).toString()) }
    var reason by remember { mutableStateOf("Mutual scope adjustment / unused escrow balance") }

    val refundAmt = if (fullRefund) maxRefund else (customAmountText.toLongOrNull() ?: 0L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Issue Refund to Client") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Advocate -> Client Sandbox Refund on ${payment.invoiceNumber}. Generates a tamper-evident Credit Note (CN-XXXXXX).",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { fullRefund = true }) {
                    RadioButton(selected = fullRefund, onClick = { fullRefund = true })
                    Text("Full Refund (₹$maxRefund)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { fullRefund = false }) {
                    RadioButton(selected = !fullRefund, onClick = { fullRefund = false })
                    Text("Partial Refund (Custom INR)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
                if (!fullRefund) {
                    OutlinedTextField(
                        value = customAmountText,
                        onValueChange = { customAmountText = it.filter { ch -> ch.isDigit() }.take(8) },
                        label = { Text("Refund Amount (₹1 to ₹$maxRefund)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Credit Note Reason *") },
                    minLines = 2,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onProceed(refundAmt, reason.trim()) },
                enabled = refundAmt in 1L..maxRefund && reason.trim().length >= 5
            ) {
                Text("Authorize Refund (PIN)")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ProGstInvoiceViewerDialog(
    payment: PaymentRecord,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val integrityOk = remember(payment) { payment.verifyLedgerIntegrity() }
    val status = PaymentStatus.fromWire(payment.status)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Gavel, contentDescription = null, tint = semantic.gold) },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (payment.creditNoteNumber != null) "PRO LEGAL CREDIT NOTE" else "PRO GST LEGAL INVOICE",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "SAC 998211 • Legal Consultancy & Representation",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(8.dp), color = semantic.goldBg) {
                    Text(
                        text = "SANDBOX TEST RECEIPT — Non-Monetary Testing Record",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.onGoldBg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().padding(8.dp)
                    )
                }
                InvoiceLine("Invoice No.", payment.invoiceNumber)
                if (!payment.creditNoteNumber.isNullOrBlank()) {
                    InvoiceLine("Credit Note", payment.creditNoteNumber)
                }
                InvoiceLine("Client", payment.clientName)
                InvoiceLine("Advocate", payment.advocateName)
                InvoiceLine("Status", status.label)
                if (!payment.gatewayProvider.isNullOrBlank()) {
                    InvoiceLine("Gateway Slot", payment.gatewayProvider)
                }
                if (!payment.gatewayOrderId.isNullOrBlank()) {
                    InvoiceLine("Order ID", payment.gatewayOrderId)
                }
                if (!payment.gatewayTransactionId.isNullOrBlank()) {
                    InvoiceLine("Transaction ID", payment.gatewayTransactionId)
                }
                if (!payment.paymentReference.isNullOrBlank()) {
                    InvoiceLine("Sandbox Ref", payment.paymentReference)
                }
                HorizontalDivider()
                InvoiceLine("Base Fee", "₹${payment.effectiveBaseInr}")
                InvoiceLine("GST (${payment.gstRatePercent ?: 0}%)", "₹${payment.effectiveGstInr}")
                InvoiceLine("Gross Total", "₹${payment.effectiveTotalInr}", bold = true)
                if (payment.effectiveRefundedInr > 0L) {
                    InvoiceLine(
                        if (payment.isSplitSettlement) "Refunded (Split Settlement)" else "Refunded (Adv->Client)",
                        "- ₹${payment.effectiveRefundedInr}",
                        bold = true
                    )
                    InvoiceLine("Base Fee Reversed", "- ₹${payment.refundedBaseInr}")
                    if (payment.refundedGstInr > 0L) {
                        InvoiceLine("GST Credit Note Reversal", "- ₹${payment.refundedGstInr}")
                    }
                    InvoiceLine("Net Settled to Advocate", "₹${payment.netReleasedInr}", bold = true)
                }
                HorizontalDivider()
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (integrityOk) semantic.escrowBg else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (integrityOk) Icons.Filled.Shield else Icons.Filled.ReportProblem,
                            contentDescription = "Integrity Seal",
                            tint = if (integrityOk) semantic.escrow else semantic.warning
                        )
                        Column {
                            Text(
                                text = if (integrityOk) "Cryptographic Ledger Verified" else "Legacy Unsealed Record",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (integrityOk) semantic.escrow else semantic.warning
                            )
                            Text(
                                text = "SHA-256: ${SecurityEngine.shortHash(payment.ledgerHash)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val dialogContext = LocalContext.current
            Button(
                onClick = {
                    ProDocumentPrintEngine.printPaymentReceipt(
                        context = dialogContext,
                        payment = payment
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("invoice_dialog_print_pdf_button")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Print / Save PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun InvoiceLine(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}
