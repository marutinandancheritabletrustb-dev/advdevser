package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ReportRangeOption
import com.example.core.WalletReportExporter
import com.example.core.displayLabel
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutMethod
import com.example.data.PayoutWithdrawal
import com.example.data.RoleWalletReportType
import com.example.data.UserRole
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.appColors

/**
 * Adds the multi-format Wallet Reports section (PDF, Excel .xls, CSV, Share)
 * into EscrowPaymentHubScreen's LazyColumn for Client, Agent, and Advocate.
 */
internal fun LazyListScope.roleWalletReportsItems(
    role: UserRole,
    ownerName: String,
    payments: List<PaymentRecord>,
    withdrawals: List<PayoutWithdrawal>,
    payoutMethods: List<PayoutMethod>,
    selectedRange: ReportRangeOption,
    onSelectRange: (ReportRangeOption) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val visibleReports = RoleWalletReportType.entries.filter {
        !it.advocateOnly || role == UserRole.ADVOCATE
    }

    item {
        RoleWalletReportsSummaryCard(
            role = role,
            payments = payments,
            withdrawals = withdrawals,
            payoutMethods = payoutMethods,
            selectedRange = selectedRange
        )
    }

    item {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReportRangeOption.entries.forEach { range ->
                FilterChip(
                    selected = selectedRange == range,
                    onClick = { onSelectRange(range) },
                    label = { Text(range.label) },
                    modifier = Modifier.testTag("role_wallet_report_range_${range.name.lowercase()}")
                )
            }
        }
    }

    item {
        RoleWalletExportTipBanner(selectedRange = selectedRange)
    }

    items(visibleReports, key = { it.name }) { reportType ->
        RoleWalletReportItemCard(
            reportType = reportType,
            role = role,
            ownerName = ownerName,
            payments = payments,
            withdrawals = withdrawals,
            payoutMethods = payoutMethods,
            selectedRange = selectedRange,
            onShowMessage = onShowMessage
        )
    }
}

@Composable
private fun RoleWalletReportsSummaryCard(
    role: UserRole,
    payments: List<PaymentRecord>,
    withdrawals: List<PayoutWithdrawal>,
    payoutMethods: List<PayoutMethod>,
    selectedRange: ReportRangeOption
) {
    val semantic = MaterialTheme.appColors
    val filtered = remember(payments, selectedRange) {
        payments.filter { WalletReportExporter.isInRange(it.createdAt, selectedRange) }
    }
    val totalVolume = filtered.sumOf { it.effectiveTotalInr }
    val heldInr = filtered
        .filter { it.status == PaymentStatus.ESCROW_FUNDED.wireValue || it.status == PaymentStatus.DISPUTED.wireValue }
        .sumOf { (it.effectiveTotalInr - it.effectiveRefundedInr).coerceAtLeast(0L) }
    val releasedInr = filtered
        .filter { it.status == PaymentStatus.RELEASED.wireValue || it.status == PaymentStatus.PARTIALLY_REFUNDED.wireValue }
        .sumOf { it.netReleasedInr }
    val refundedInr = filtered.sumOf { it.effectiveRefundedInr }

    PremiumSurfaceCard(
        accentBorder = semantic.gold.copy(alpha = 0.5f),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Assessment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = "${role.displayLabel} Wallet Statements & Tax Reports",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Export PDF, Excel (.xls), CSV (UTF-8) or share summary • Fee: ₹0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStatBox("Volume", WalletReportExporter.formatInr(totalVolume), Modifier.weight(1f))
                MiniStatBox("In Escrow", WalletReportExporter.formatInr(heldInr), Modifier.weight(1f))
                MiniStatBox("Released", WalletReportExporter.formatInr(releasedInr), Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStatBox("Refunded", WalletReportExporter.formatInr(refundedInr), Modifier.weight(1f))
                MiniStatBox("Bank / UPI", "${payoutMethods.size} linked", Modifier.weight(1f))
                MiniStatBox(
                    label = if (role == UserRole.ADVOCATE) "Payouts" else "Invoices",
                    value = if (role == UserRole.ADVOCATE) "${withdrawals.size} req" else "${filtered.size} docs",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MiniStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun RoleWalletExportTipBanner(selectedRange: ReportRangeOption) {
    val semantic = MaterialTheme.appColors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = semantic.escrowBg,
        border = BorderStroke(1.dp, semantic.escrow.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(18.dp))
            Text(
                text = "Showing ${selectedRange.label}. Full bank account numbers are never included in exports. Excel & CSV protect against formula injection.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun RoleWalletReportItemCard(
    reportType: RoleWalletReportType,
    role: UserRole,
    ownerName: String,
    payments: List<PaymentRecord>,
    withdrawals: List<PayoutWithdrawal>,
    payoutMethods: List<PayoutMethod>,
    selectedRange: ReportRangeOption,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val reportData = remember(reportType, role, ownerName, payments, withdrawals, payoutMethods, selectedRange) {
        WalletReportExporter.buildRoleWalletReport(
            reportType = reportType,
            role = role,
            ownerName = ownerName,
            payments = payments,
            withdrawals = withdrawals,
            payoutMethods = payoutMethods,
            range = selectedRange
        )
    }

    WalletReportExportCard(
        title = reportType.title,
        subtitle = reportType.subtitle,
        rowCountLabel = "${reportData.sheets.sumOf { it.rows.size }} rows",
        testTagPrefix = "role_report_${reportType.name.lowercase()}",
        onPdf = {
            WalletReportExporter.exportPdf(
                context = context,
                report = reportData,
                generatedByEmail = "$ownerName (${role.displayLabel})",
                onError = onShowMessage
            )
        },
        onExcel = {
            WalletReportExporter.exportExcelXls(context, reportData)
                .onSuccess { onShowMessage("Excel report ready: $it") }
                .onFailure { onShowMessage(it.localizedMessage ?: "Excel export failed") }
        },
        onCsv = {
            WalletReportExporter.exportCsv(context, reportData)
                .onSuccess { onShowMessage("CSV report ready: $it") }
                .onFailure { onShowMessage(it.localizedMessage ?: "CSV export failed") }
        },
        onShare = { WalletReportExporter.shareTextSummary(context, reportData) }
    )
}
