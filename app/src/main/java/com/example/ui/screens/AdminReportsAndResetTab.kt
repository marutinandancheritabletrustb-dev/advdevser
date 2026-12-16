package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ProDocumentPrintEngine
import com.example.core.ReportKpiItem
import com.example.data.AdminDatabaseTable
import com.example.data.AdminReportType
import com.example.data.AdvocateProfile
import com.example.data.AuditLog
import com.example.data.CaseBid
import com.example.data.CaseRequirement
import com.example.data.ComplaintRecord
import com.example.data.LegalEnquiry
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutWithdrawal
import com.example.data.UserProfile
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.formatShortDate
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import com.google.firebase.Timestamp

private enum class ReportRangeOption(val label: String, val days: Int?) {
    ALL("All Time", null),
    TODAY("Today", 1),
    DAYS_7("Last 7 Days", 7),
    DAYS_30("Last 30 Days", 30),
    DAYS_90("Last 90 Days", 90)
}

private fun Timestamp?.inReportWindow(days: Int?): Boolean {
    if (days == null) return true
    if (this == null) return false
    val cutoff = System.currentTimeMillis() - (days.toLong() * 86_400_000L)
    return this.toDate().time >= cutoff
}

@Composable
fun AdminReportsTab(
    adminDisplayName: String,
    users: List<UserProfile>,
    advocates: List<AdvocateProfile>,
    enquiries: List<LegalEnquiry>,
    payments: List<PaymentRecord>,
    withdrawals: List<PayoutWithdrawal>,
    complaints: List<ComplaintRecord>,
    auditLogs: List<AuditLog>,
    caseRequirements: List<CaseRequirement> = emptyList(),
    caseBids: List<CaseBid> = emptyList(),
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    var selectedReport by remember { mutableStateOf(AdminReportType.EXECUTIVE_SUMMARY) }
    var selectedRange by remember { mutableStateOf(ReportRangeOption.ALL) }
    var searchTerm by remember { mutableStateOf("") }

    val q = searchTerm.trim().lowercase()
    val filteredUsers = remember(users, selectedRange, q) {
        users.filter { it.createdAt.inReportWindow(selectedRange.days) && (q.isEmpty() || it.displayName.lowercase().contains(q) || it.email.lowercase().contains(q)) }
    }
    val filteredAdvocates = remember(advocates, selectedRange, q) {
        advocates.filter { it.createdAt.inReportWindow(selectedRange.days) && (q.isEmpty() || it.fullName.lowercase().contains(q) || it.enrollmentNumber.lowercase().contains(q) || it.city.lowercase().contains(q)) }
    }
    val filteredEnquiries = remember(enquiries, selectedRange, q) {
        enquiries.filter { it.createdAt.inReportWindow(selectedRange.days) && (q.isEmpty() || it.subject.lowercase().contains(q) || it.clientName.lowercase().contains(q) || it.advocateName.lowercase().contains(q)) }
    }
    val filteredPayments = remember(payments, selectedRange, q) {
        payments.filter { it.createdAt.inReportWindow(selectedRange.days) && (q.isEmpty() || it.invoiceNumber.lowercase().contains(q) || it.clientName.lowercase().contains(q) || it.advocateName.lowercase().contains(q)) }
    }
    val filteredWithdrawals = remember(withdrawals, selectedRange, q) {
        withdrawals.filter { it.requestedAt.inReportWindow(selectedRange.days) && (q.isEmpty() || it.advocateName.lowercase().contains(q) || (it.utrNumber ?: "").lowercase().contains(q)) }
    }
    val filteredComplaints = remember(complaints, selectedRange, q) {
        complaints.filter { it.createdAt.inReportWindow(selectedRange.days) && (q.isEmpty() || it.targetName.lowercase().contains(q) || it.category.lowercase().contains(q) || it.reporterName.lowercase().contains(q) || it.description.lowercase().contains(q)) }
    }
    val filteredLogs = remember(auditLogs, selectedRange, q) {
        auditLogs.filter { it.createdAt.inReportWindow(selectedRange.days) && (q.isEmpty() || it.action.lowercase().contains(q) || it.details.lowercase().contains(q)) }
    }
    val filteredReqs = remember(caseRequirements, selectedRange, q) {
        caseRequirements.filter {
            it.createdAt.inReportWindow(selectedRange.days) &&
                (q.isEmpty() || it.title.lowercase().contains(q) || it.clientDisplayName.lowercase().contains(q) || it.city.lowercase().contains(q))
        }
    }
    val filteredBids = remember(caseBids, selectedRange, q) {
        caseBids.filter {
            it.createdAt.inReportWindow(selectedRange.days) &&
                (q.isEmpty() || it.advocateName.lowercase().contains(q) || it.advocateCity.lowercase().contains(q))
        }
    }

    val totalVolumeInr = filteredPayments.sumOf { it.effectiveTotalInr }
    val totalGstInr = filteredPayments.sumOf { it.effectiveGstInr }
    val totalRefundedInr = filteredPayments.sumOf { it.effectiveRefundedInr }
    val totalSettledPayoutsInr = filteredWithdrawals.filter { it.status == "SETTLED" }.sumOf { it.amountInr }

    val reportData = remember(
        selectedReport,
        filteredUsers,
        filteredAdvocates,
        filteredEnquiries,
        filteredPayments,
        filteredWithdrawals,
        filteredComplaints,
        filteredLogs,
        filteredReqs,
        filteredBids,
        totalVolumeInr,
        totalGstInr,
        totalRefundedInr,
        totalSettledPayoutsInr
    ) {
        buildReportPayload(
            reportType = selectedReport,
            users = filteredUsers,
            advocates = filteredAdvocates,
            enquiries = filteredEnquiries,
            payments = filteredPayments,
            withdrawals = filteredWithdrawals,
            complaints = filteredComplaints,
            auditLogs = filteredLogs,
            caseRequirements = filteredReqs,
            caseBids = filteredBids,
            totalVolumeInr = totalVolumeInr,
            totalGstInr = totalGstInr,
            totalRefundedInr = totalRefundedInr,
            totalSettledPayoutsInr = totalSettledPayoutsInr
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth)
                .padding(horizontal = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            contentPadding = PaddingValues(top = AppSpacing.sm, bottom = AppSpacing.xl)
        ) {
            // Executive Report Banner + Export Print/PDF Button
            item {
                PremiumHeroCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Assessment, contentDescription = null, tint = semantic.goldBright)
                            Column {
                                Text(
                                    text = "Executive Report Generator",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = semantic.onHero,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Generate real-time A4 formatted PDF / Print reports with KPIs & audit tables.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHeroMuted
                                )
                            }
                        }
                        Button(
                            onClick = {
                                ProDocumentPrintEngine.printAdminExecutiveReport(
                                    context = context,
                                    reportTitle = "Hire Advocate — ${selectedReport.label} Report",
                                    subtitle = selectedReport.subtitle,
                                    filterSummary = selectedRange.label + if (searchTerm.isNotBlank()) " • Filter: \"$searchTerm\"" else "",
                                    kpis = reportData.kpis.map { (k, v) -> ReportKpiItem(label = k, value = v) },
                                    columns = reportData.headers,
                                    rows = reportData.rows,
                                    generatedByEmail = adminDisplayName.ifBlank { "Super Admin" },
                                    onError = onShowMessage
                                )
                            },
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.gold,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppDesignTokens.ButtonHeight)
                                .testTag("admin_export_pdf_report_btn")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Print / Save PDF — ${selectedReport.label}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Report Configuration Controls
            item {
                PremiumSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Report Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AdminReportType.entries.forEach { rt ->
                                FilterChip(
                                    selected = selectedReport == rt,
                                    onClick = { selectedReport = rt },
                                    label = { Text(rt.label) },
                                    modifier = Modifier.testTag("admin_report_type_${rt.name.lowercase()}")
                                )
                            }
                        }

                        Text("Date Range Window", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReportRangeOption.entries.forEach { rr ->
                                FilterChip(
                                    selected = selectedRange == rr,
                                    onClick = { selectedRange = rr },
                                    label = { Text(rr.label) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = searchTerm,
                            onValueChange = { searchTerm = it },
                            label = { Text("Optional Keyword Filter (Name / Invoice / Action)") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // KPI Summary Cards Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    reportData.kpis.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (label, value) ->
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = AppDesignTokens.CardShape,
                                    color = semantic.cardSurface,
                                    border = BorderStroke(1.dp, semantic.cardBorder),
                                    shadowElevation = if (semantic.isDark) 0.dp else 1.dp
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            value,
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Live Preview Rows
            item {
                PremiumSectionHeader(
                    title = "Live Report Preview (${reportData.rows.size} rows ready for PDF)"
                )
            }

            if (reportData.rows.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Assessment,
                        title = "No matching report rows",
                        subtitle = "No records match the selected report type and date range.",
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                }
            } else {
                items(reportData.rows.take(25)) { row ->
                    PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            reportData.headers.zip(row).forEach { (h, v) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(h, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(8.dp))
                                    Text(v, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class BuiltReportPayload(
    val kpis: List<Pair<String, String>>,
    val headers: List<String>,
    val rows: List<List<String>>
)

private fun buildReportPayload(
    reportType: AdminReportType,
    users: List<UserProfile>,
    advocates: List<AdvocateProfile>,
    enquiries: List<LegalEnquiry>,
    payments: List<PaymentRecord>,
    withdrawals: List<PayoutWithdrawal>,
    complaints: List<ComplaintRecord>,
    auditLogs: List<AuditLog>,
    caseRequirements: List<CaseRequirement>,
    caseBids: List<CaseBid>,
    totalVolumeInr: Long,
    totalGstInr: Long,
    totalRefundedInr: Long,
    totalSettledPayoutsInr: Long
): BuiltReportPayload {
    return when (reportType) {
        AdminReportType.EXECUTIVE_SUMMARY -> BuiltReportPayload(
            kpis = listOf(
                "Total Users" to "${users.size} (${users.count { it.accountStatus == "ACTIVE" }} active)",
                "Advocates" to "${advocates.size} (${advocates.count { it.verificationStatus == "VERIFIED" }} verified)",
                "Legal Matters" to "${enquiries.size}",
                "Escrow Volume" to "₹$totalVolumeInr",
                "GST Collected" to "₹$totalGstInr",
                "Settled Payouts" to "₹$totalSettledPayoutsInr"
            ),
            headers = listOf("Metric Module", "Total Records", "Active / Verified", "Attention / Open"),
            rows = listOf(
                listOf("User Accounts", "${users.size}", "${users.count { it.accountStatus == "ACTIVE" }} Active", "${users.count { it.accountStatus == "SUSPENDED" }} Inactive"),
                listOf("Advocate Directory", "${advocates.size}", "${advocates.count { it.verificationStatus == "VERIFIED" }} Verified", "${advocates.count { it.verificationStatus == "PENDING" }} Pending"),
                listOf("Legal Matters", "${enquiries.size}", "${enquiries.count { it.status == "COMPLETED" }} Completed", "${enquiries.count { it.status !in listOf("COMPLETED", "CLOSED") }} Active"),
                listOf("Escrow Invoices", "${payments.size}", "₹$totalVolumeInr Total", "${payments.count { it.status in listOf("DISPUTED", "REFUND_REQUESTED") }} Issues"),
                listOf("Advocate Payouts", "${withdrawals.size}", "₹$totalSettledPayoutsInr Settled", "${withdrawals.count { it.status in listOf("REQUESTED", "PROCESSING") }} Pending"),
                listOf("Grievances", "${complaints.size}", "${complaints.count { it.status == "RESOLVED" }} Resolved", "${complaints.count { it.status in listOf("OPEN", "INVESTIGATING") }} Open")
            )
        )

        AdminReportType.FINANCIAL_ESCROW -> BuiltReportPayload(
            kpis = listOf(
                "Invoices" to "${payments.size}",
                "Total Billed" to "₹$totalVolumeInr",
                "GST Total" to "₹$totalGstInr",
                "Refunded" to "₹$totalRefundedInr"
            ),
            headers = listOf("Invoice #", "Client -> Advocate", "Total (INR)", "Status", "Date"),
            rows = payments.map { p ->
                listOf(p.invoiceNumber, "${p.clientName} -> ${p.advocateName}", "₹${p.effectiveTotalInr}", PaymentStatus.fromWire(p.status).label, formatShortDate(p.createdAt))
            }
        )

        AdminReportType.USERS_ADVOCATES -> BuiltReportPayload(
            kpis = listOf(
                "Total Users" to "${users.size}",
                "Active Users" to "${users.count { it.accountStatus == "ACTIVE" }}",
                "Inactive Users" to "${users.count { it.accountStatus == "SUSPENDED" }}",
                "Verified Advocates" to "${advocates.count { it.verificationStatus == "VERIFIED" }}"
            ),
            headers = listOf("Name", "Email", "Role", "Status", "Location"),
            rows = users.map { u ->
                listOf(u.displayName, u.email, u.role, u.accountStatus, listOfNotNull(u.city, u.state).joinToString(", ").ifBlank { "India" })
            }
        )

        AdminReportType.MATTERS_CASES -> BuiltReportPayload(
            kpis = listOf(
                "Total Matters" to "${enquiries.size}",
                "Completed" to "${enquiries.count { it.status == "COMPLETED" }}",
                "In Progress" to "${enquiries.count { it.status == "IN_PROGRESS" }}",
                "Dual Signed" to "${enquiries.count { it.agreementStatus == "DUAL_SIGNED" }}"
            ),
            headers = listOf("Subject", "Client", "Advocate", "Area", "Status"),
            rows = enquiries.map { e ->
                listOf(e.subject, e.clientName, e.advocateName, e.practiceArea, e.status)
            }
        )

        AdminReportType.CASE_MARKET -> BuiltReportPayload(
            kpis = listOf(
                "Requirements" to "${caseRequirements.size}",
                "Open Briefs" to "${caseRequirements.count { it.status == "OPEN" }}",
                "Awarded" to "${caseRequirements.count { it.status == "AWARDED" }}",
                "Total Bids" to "${caseBids.size}"
            ),
            headers = listOf("Title", "Poster", "Area / City", "Bids", "Status"),
            rows = caseRequirements.map { r ->
                listOf(r.title, r.clientDisplayName, "${r.practiceArea} • ${r.city}", "${r.bidCount}", r.status)
            }
        )

        AdminReportType.PAYOUTS_UTR -> BuiltReportPayload(
            kpis = listOf(
                "Total Requests" to "${withdrawals.size}",
                "Settled Volume" to "₹$totalSettledPayoutsInr",
                "Pending Queue" to "${withdrawals.count { it.status in listOf("REQUESTED", "PROCESSING") }}",
                "Rejected" to "${withdrawals.count { it.status == "REJECTED" }}"
            ),
            headers = listOf("Advocate", "Amount", "Destination", "UTR Ref", "Status"),
            rows = withdrawals.map { w ->
                listOf(w.advocateName, "₹${w.amountInr}", w.destinationLabel, w.utrNumber ?: "—", w.status)
            }
        )

        AdminReportType.COMPLAINTS_GOVERNANCE -> BuiltReportPayload(
            kpis = listOf(
                "Total Tickets" to "${complaints.size}",
                "Open / Investigating" to "${complaints.count { it.status in listOf("OPEN", "INVESTIGATING") }}",
                "Resolved" to "${complaints.count { it.status == "RESOLVED" }}",
                "Dismissed" to "${complaints.count { it.status == "DISMISSED" }}"
            ),
            headers = listOf("Target", "Category", "Reporter", "Status", "Date"),
            rows = complaints.map { c ->
                listOf(c.targetName, c.category, c.reporterName, c.status, formatShortDate(c.createdAt))
            }
        )

        AdminReportType.AUDIT_SECURITY -> BuiltReportPayload(
            kpis = listOf(
                "Total Events" to "${auditLogs.size}",
                "High / Warning" to "${auditLogs.count { it.severity in listOf("HIGH", "WARNING") }}",
                "Payment Logs" to "${auditLogs.count { it.category == "PAYMENT" }}",
                "Security Logs" to "${auditLogs.count { it.category == "SECURITY" }}"
            ),
            headers = listOf("Action", "Actor", "Category", "Severity", "Date"),
            rows = auditLogs.map { l ->
                val actorLabel = l.actorEmail.ifBlank { l.actorId.take(12) }
                listOf(l.action, "$actorLabel (${l.actorRole})", l.category, l.severity, formatShortDate(l.createdAt))
            }
        )
    }
}

@Composable
fun AdminDatabaseResetTab(
    usersCount: Int,
    tableCounts: Map<AdminDatabaseTable, Int>,
    isLoadingCounts: Boolean,
    isTruncating: Boolean,
    autoBackupBeforeReset: Boolean = true,
    isBackupBusy: Boolean = false,
    onTakePreResetBackup: () -> Unit = {},
    onRefreshCounts: () -> Unit,
    onTruncateSelectedTables: (Set<AdminDatabaseTable>) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var selectedTables by remember { mutableStateOf(setOf<AdminDatabaseTable>()) }
    var showConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshCounts()
    }

    val totalSelectedDocs = selectedTables.sumOf { tableCounts[it] ?: 0 }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth)
                .padding(horizontal = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            contentPadding = PaddingValues(top = AppSpacing.sm, bottom = AppSpacing.xl)
        ) {
            // Protected Users Safety Banner
            item {
                Surface(
                    shape = AppDesignTokens.CardShape,
                    color = semantic.escrowBg,
                    border = BorderStroke(1.5.dp, semantic.escrow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(30.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "PROTECTED & PRESERVED: users ($usersCount records)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = semantic.escrow
                            )
                            Text(
                                text = "The users, admins, and platform_config tables are locked at the code level and will NEVER be truncated or erased.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = semantic.escrow)
                    }
                }
            }

            // Pre-Reset Safety Backup Guard Card
            item {
                Surface(
                    shape = AppDesignTokens.CardShape,
                    color = semantic.warningBg,
                    border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (autoBackupBeforeReset) "Auto-Backup Before Reset: ENABLED" else "Safety Snapshot Recommended",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semantic.warning
                            )
                            Text(
                                text = if (autoBackupBeforeReset) {
                                    "A full SHA-256 safety backup is automatically saved before any table truncate."
                                } else {
                                    "Take a 1-tap safety backup before clearing tables so you can restore anytime."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        OutlinedButton(
                            enabled = !isBackupBusy && !isTruncating,
                            onClick = onTakePreResetBackup,
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.warning),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.warning),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_db_pre_reset_backup_btn")
                        ) {
                            Text(if (isBackupBusy) "Backing up..." else "Backup Now", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Dynamic Selection Toolbar
            item {
                PremiumHeroCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Dynamic Database Reset / Truncate",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = semantic.onHero,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Select specific operational collections to clear without touching user accounts.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHeroMuted
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onRefreshCounts,
                                enabled = !isLoadingCounts && !isTruncating,
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.goldBright),
                                border = BorderStroke(1.dp, semantic.gold),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_db_refresh_counts_btn")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sync")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { selectedTables = AdminDatabaseTable.entries.toSet() },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onHero),
                                border = BorderStroke(1.dp, semantic.onHero.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_db_select_all_btn")
                            ) {
                                Text("Select All (${AdminDatabaseTable.entries.size})")
                            }
                            OutlinedButton(
                                onClick = { selectedTables = emptySet() },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onHero),
                                border = BorderStroke(1.dp, semantic.onHero.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Clear Selection")
                            }
                        }
                    }
                }
            }

            if (isLoadingCounts) {
                item {
                    PremiumShimmerLoadingList(itemCount = 2)
                }
            }

            // Dynamic Table Checkboxes
            items(AdminDatabaseTable.entries, key = { it.collectionName }) { table ->
                val checked = table in selectedTables
                val count = tableCounts[table] ?: 0
                Surface(
                    shape = AppDesignTokens.CardShape,
                    color = if (checked) semantic.errorBg else semantic.cardSurface,
                    border = BorderStroke(1.dp, if (checked) semantic.error else semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            enabled = !isTruncating,
                            onCheckedChange = { isChecked ->
                                selectedTables = if (isChecked) selectedTables + table else selectedTables - table
                            },
                            modifier = Modifier.testTag("admin_db_table_cb_${table.collectionName}")
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                table.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                table.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Collection: /${table.collectionName}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        PremiumStatusPill(
                            label = "$count docs",
                            foreground = if (count > 0) semantic.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                            background = if (count > 0) semantic.warningBg else MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }

            // Execute Truncate Action Card
            item {
                PremiumSurfaceCard(accentBorder = semantic.error.copy(alpha = 0.65f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = semantic.error)
                            Text(
                                text = "Selected: ${selectedTables.size} table(s) • ~$totalSelectedDocs document(s)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semantic.error
                            )
                        }
                        Button(
                            enabled = selectedTables.isNotEmpty() && !isTruncating,
                            onClick = { showConfirmDialog = true },
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppDesignTokens.ButtonHeight)
                                .testTag("admin_db_execute_truncate_btn")
                        ) {
                            if (isTruncating) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Truncating Selected Tables...")
                            } else {
                                Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Truncate Selected Tables (Preserve Users)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmDialog) {
        var confirmPhrase by remember { mutableStateOf("") }
        val phraseMatches = confirmPhrase.trim().equals("TRUNCATE", ignoreCase = false)

        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            shape = AppDesignTokens.CardShape,
            icon = { Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = semantic.error) },
            title = { Text("Confirm Dynamic Database Truncate", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "You are about to permanently clear ${selectedTables.size} collection(s):\n" +
                            selectedTables.joinToString("\n") { "• ${it.displayName} (/${it.collectionName})" },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(
                        shape = AppDesignTokens.InputShape,
                        color = semantic.escrowBg,
                        border = BorderStroke(0.8.dp, semantic.escrow.copy(alpha = 0.28f))
                    ) {
                        Text(
                            text = "User accounts (/users) and Super Admin configuration will remain 100% intact.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.escrow,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = confirmPhrase,
                        onValueChange = { confirmPhrase = it },
                        label = { Text("Type TRUNCATE to confirm *") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_db_confirm_phrase_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = phraseMatches,
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                    onClick = {
                        val targets = selectedTables
                        showConfirmDialog = false
                        selectedTables = emptySet()
                        onTruncateSelectedTables(targets)
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_db_confirm_truncate_btn")
                ) {
                    Text("Truncate Now", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}
