package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AdminReportDataset
import com.example.core.AdminReportsEngine
import com.example.core.ProDocumentPrintEngine
import com.example.core.ReportAccentKind
import com.example.core.ReportKpiItem
import com.example.core.ReportKpiSpec
import com.example.core.ReportRangeOption
import com.example.data.AdminReportType
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.AuditLog
import com.example.data.CaseBid
import com.example.data.CaseRequirement
import com.example.data.ComplaintRecord
import com.example.data.EmailOutboxRecord
import com.example.data.EscrowDispute
import com.example.data.LegalEnquiry
import com.example.data.PaymentRecord
import com.example.data.PayoutWithdrawal
import com.example.data.UserProfile
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors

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
    disputes: List<EscrowDispute> = emptyList(),
    reviews: List<AdvocateReview> = emptyList(),
    emailOutbox: List<EmailOutboxRecord> = emptyList(),
    isSyncing: Boolean = false,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    var selectedReport by remember { mutableStateOf(AdminReportType.EXECUTIVE_SUMMARY) }
    var selectedRange by remember { mutableStateOf(ReportRangeOption.ALL) }
    var searchTerm by remember { mutableStateOf("") }
    var showAllRows by remember { mutableStateOf(false) }
    var showQueryBuilder by remember { mutableStateOf(false) }

    if (showQueryBuilder) {
        AdminQueryBuilderScreen(
            adminDisplayName = adminDisplayName,
            enquiries = enquiries,
            advocates = advocates,
            onBack = { showQueryBuilder = false },
            onShowMessage = onShowMessage
        )
        return
    }

    val fullDataset = remember(
        users, advocates, enquiries, payments, withdrawals,
        complaints, auditLogs, caseRequirements, caseBids,
        disputes, reviews, emailOutbox
    ) {
        AdminReportDataset(
            users = users,
            advocates = advocates,
            enquiries = enquiries,
            payments = payments,
            withdrawals = withdrawals,
            complaints = complaints,
            auditLogs = auditLogs,
            caseRequirements = caseRequirements,
            caseBids = caseBids,
            disputes = disputes,
            reviews = reviews,
            emailOutbox = emailOutbox
        )
    }

    val filteredDataset = remember(fullDataset, selectedRange, searchTerm) {
        AdminReportsEngine.filterDataset(
            dataset = fullDataset,
            range = selectedRange,
            searchQuery = searchTerm
        )
    }

    val reportData = remember(selectedReport, filteredDataset) {
        AdminReportsEngine.buildReportPayload(
            reportType = selectedReport,
            filtered = filteredDataset
        )
    }

    val filterSummary = remember(selectedRange, searchTerm) {
        buildString {
            append(selectedRange.label)
            if (searchTerm.isNotBlank()) append(" • Keyword: \"${searchTerm.trim()}\"")
        }
    }

    val visibleRows = remember(reportData.rows, showAllRows) {
        if (showAllRows) reportData.rows else reportData.rows.take(25)
    }
    val hasActiveFilter = selectedRange != ReportRangeOption.ALL || searchTerm.isNotBlank()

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
            // 1. Executive Reports Hero Command Card
            item {
                PremiumHeroCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(semantic.gold.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Assessment,
                                        contentDescription = null,
                                        tint = semantic.goldBright,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Executive Analytics & Reports",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = semantic.onHero,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = selectedReport.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.onHeroMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            PremiumStatusPill(
                                label = if (isSyncing) "SYNCING" else selectedRange.shortLabel.uppercase(),
                                foreground = semantic.goldBright,
                                background = semantic.gold.copy(alpha = 0.18f)
                            )
                        }

                        // Headline Financial & Operations Snapshot Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroMetricMiniTile(
                                label = "Captured",
                                value = AdminReportsEngine.formatCompactInr(reportData.financial.capturedGrossInr),
                                modifier = Modifier.weight(1f)
                            )
                            HeroMetricMiniTile(
                                label = "In Escrow",
                                value = AdminReportsEngine.formatCompactInr(reportData.financial.escrowHeldInr),
                                modifier = Modifier.weight(1f)
                            )
                            HeroMetricMiniTile(
                                label = "Net GST",
                                value = AdminReportsEngine.formatCompactInr(reportData.financial.netGstLiabilityInr),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Dual Export Actions: Print/PDF + Share CSV
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    ProDocumentPrintEngine.printAdminExecutiveReport(
                                        context = context,
                                        reportTitle = "Hire Advocate — ${selectedReport.label} Report",
                                        subtitle = selectedReport.subtitle,
                                        filterSummary = filterSummary,
                                        kpis = reportData.kpis.map { k ->
                                            ReportKpiItem(
                                                label = k.label,
                                                value = k.value,
                                                accentHex = accentPdfHex(k.accent),
                                                subtitle = k.subtitle
                                            )
                                        },
                                        columns = reportData.headers,
                                        rows = reportData.rows,
                                        generatedByEmail = adminDisplayName.ifBlank { "Super Admin" },
                                        executiveHighlights = reportData.executiveHighlights,
                                        onError = onShowMessage
                                    )
                                },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.gold,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .height(AppDesignTokens.ButtonHeight)
                                    .testTag("admin_export_pdf_report_btn")
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Print / PDF",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val csvPayload = AdminReportsEngine.buildCsvExport(
                                        reportType = selectedReport,
                                        filterSummary = filterSummary,
                                        generatedBy = adminDisplayName,
                                        payload = reportData
                                    )
                                    runCatching {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/csv"
                                            putExtra(Intent.EXTRA_SUBJECT, "Hire Advocate — ${selectedReport.label} Report (${selectedRange.label})")
                                            putExtra(Intent.EXTRA_TEXT, csvPayload)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, "Export ${selectedReport.label} CSV Report")
                                        )
                                    }.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "Unable to open share sheet for CSV export.")
                                    }
                                },
                                shape = AppDesignTokens.InputShape,
                                border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onHero),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(AppDesignTokens.ButtonHeight)
                                    .testTag("admin_export_csv_report_btn")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share CSV", fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 1b. Admin-Only Query Builder Reports Launcher (eCourts / CIS style)
            item(key = "admin_query_builder_launcher") {
                PremiumSurfaceCard(accentBorder = semantic.gold.copy(alpha = 0.65f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FilterAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Query Builder",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                PremiumStatusPill(
                                    label = "CIS STYLE",
                                    foreground = semantic.gold,
                                    background = semantic.gold.copy(alpha = 0.14f)
                                )
                            }
                            Text(
                                text = "Custom Civil / Criminal, Case Type, Status, Purpose, Court, Act, Advocate, Party Details & Date reports",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { showQueryBuilder = true },
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_open_query_builder_btn")
                        ) {
                            Text("Open", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // 2. Category, Date Window & Search Filter Controls
            item {
                PremiumSurfaceCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Report Module", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            if (hasActiveFilter) {
                                TextButton(
                                    onClick = {
                                        selectedRange = ReportRangeOption.ALL
                                        searchTerm = ""
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_reports_reset_filters_btn")
                                ) {
                                    Text("Reset Filters", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AdminReportType.entries.forEach { rt ->
                                FilterChip(
                                    selected = selectedReport == rt,
                                    onClick = {
                                        selectedReport = rt
                                        showAllRows = false
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = reportTypeIcon(rt),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(rt.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("admin_report_type_${rt.name.lowercase()}")
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text("Reporting Window", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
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
                                    label = { Text(rr.label) },
                                    modifier = Modifier.testTag("admin_report_range_${rr.name.lowercase()}")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = searchTerm,
                            onValueChange = { searchTerm = it },
                            label = { Text("Search Name, Invoice #, Bar Council, Status or City") },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (searchTerm.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchTerm = "" },
                                        modifier = Modifier.testTag("admin_reports_clear_search_btn")
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search keyword")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_reports_search_input")
                        )
                    }
                }
            }

            if (isSyncing && reportData.rows.isEmpty()) {
                item {
                    PremiumShimmerLoadingList(itemCount = 2)
                }
            }

            // 3. Executive KPI Scorecard Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    reportData.kpis.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { kpi ->
                                ReportKpiMetricCard(
                                    kpi = kpi,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // 4. Visual Analytics Charts (Responsive side-by-side on tablets, stacked on phones)
            item {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val dualPane = maxWidth >= 660.dp
                    if (dualPane) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminReportDonutCard(
                                title = reportData.allocationTitle,
                                centerLabel = reportData.allocationCenterLabel,
                                centerValue = reportData.allocationCenterValue,
                                slices = reportData.allocationSlices,
                                modifier = Modifier.weight(1f)
                            )
                            AdminReportHorizontalBarsCard(
                                title = reportData.breakdownTitle,
                                subtitle = reportData.breakdownSubtitle,
                                bars = reportData.breakdownBars,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AdminReportDonutCard(
                                title = reportData.allocationTitle,
                                centerLabel = reportData.allocationCenterLabel,
                                centerValue = reportData.allocationCenterValue,
                                slices = reportData.allocationSlices
                            )
                            AdminReportHorizontalBarsCard(
                                title = reportData.breakdownTitle,
                                subtitle = reportData.breakdownSubtitle,
                                bars = reportData.breakdownBars
                            )
                        }
                    }
                }
            }

            // 5. 7-Day Activity Pulse (Executive Summary)
            if (reportData.dailyPulse.isNotEmpty()) {
                item {
                    AdminReportPulseChartCard(buckets = reportData.dailyPulse)
                }
            }

            // 6. Governance & Ledger Integrity Scorecard
            item {
                PremiumSectionHeader(
                    title = "Governance & Ledger Integrity",
                    subtitle = "Real-time Bar Council, DPDP, Grievance SLA & SHA-256 verification rates"
                )
            }
            item {
                AdminExecutiveScorecardGrid(highlights = reportData.executiveHighlights)
            }

            // 7. Live Register Preview Header
            item {
                PremiumSectionHeader(
                    title = "Data Register (${reportData.rows.size} records)",
                    subtitle = if (reportData.rows.size > 25 && !showAllRows) {
                        "Showing top 25 of ${reportData.rows.size} • All ${reportData.rows.size} export to PDF/CSV"
                    } else {
                        "Synchronized with PDF & CSV export payload"
                    },
                    trailing = if (reportData.rows.size > 25) {
                        {
                            TextButton(
                                onClick = { showAllRows = !showAllRows },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_reports_toggle_rows_btn")
                            ) {
                                Text(
                                    text = if (showAllRows) "Top 25" else "Show All",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else null
                )
            }

            if (visibleRows.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Assessment,
                        title = "No matching report rows",
                        subtitle = if (hasActiveFilter) {
                            "No records matched \"$filterSummary\". Clear filters to view all platform data."
                        } else {
                            "No operational records have been recorded for ${selectedReport.label} yet."
                        },
                        actionLabel = if (hasActiveFilter) "Reset Report Filters" else null,
                        onAction = if (hasActiveFilter) {
                            {
                                selectedRange = ReportRangeOption.ALL
                                searchTerm = ""
                            }
                        } else null,
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                }
            } else {
                itemsIndexed(visibleRows, key = { idx, row -> "${selectedReport.name}_${idx}_${row.firstOrNull().orEmpty()}" }) { _, row ->
                    ReportLedgerRowCard(
                        headers = reportData.headers,
                        row = row,
                        statusColumnIndex = reportData.statusColumnIndex
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricMiniTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier,
        shape = AppDesignTokens.InputShape,
        color = semantic.onHero.copy(alpha = 0.08f),
        border = BorderStroke(0.8.dp, semantic.gold.copy(alpha = 0.32f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = semantic.onHeroMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = semantic.goldBright,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReportKpiMetricCard(
    kpi: ReportKpiSpec,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    val fg = accentForegroundColor(kpi.accent)
    val bg = accentBackgroundColor(kpi.accent)
    Surface(
        modifier = modifier,
        shape = AppDesignTokens.CardShape,
        color = semantic.cardSurface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        shadowElevation = if (semantic.isDark) 0.dp else 1.5.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = 14.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(fg)
                )
                Text(
                    text = kpi.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = kpi.value,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!kpi.subtitle.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = bg
                ) {
                    Text(
                        text = kpi.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportLedgerRowCard(
    headers: List<String>,
    row: List<String>,
    statusColumnIndex: Int?
) {
    val semantic = MaterialTheme.appColors
    val primaryTitle = row.firstOrNull().orEmpty().ifBlank { "Record" }
    val statusText = statusColumnIndex?.let { row.getOrNull(it) }?.takeIf { it.isNotBlank() }

    PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = primaryTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (statusText != null) {
                    Spacer(Modifier.width(8.dp))
                    val accent = inferStatusAccent(statusText)
                    PremiumStatusPill(
                        label = statusText,
                        foreground = accentForegroundColor(accent),
                        background = accentBackgroundColor(accent)
                    )
                }
            }

            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.6f))

            headers.forEachIndexed { idx, header ->
                if (idx == 0 || idx == statusColumnIndex) return@forEachIndexed
                val cellVal = row.getOrNull(idx).orEmpty().ifBlank { "—" }
                val isNumericOrTime = header.contains("INR", true) ||
                    header.contains("Date", true) ||
                    header.contains("Timestamp", true) ||
                    header.contains("Posted", true) ||
                    header.contains("Joined", true) ||
                    header.contains("Requested", true) ||
                    header.contains("Created", true) ||
                    header.contains("UTR", true)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = header,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.38f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = cellVal,
                        fontFamily = if (isNumericOrTime) MonoFontFamily else MaterialTheme.typography.labelSmall.fontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(0.62f)
                    )
                }
            }
        }
    }
}

private fun inferStatusAccent(rawStatus: String): ReportAccentKind {
    val s = rawStatus.uppercase()
    return when {
        s.contains("ALERT") || s.contains("HIGH") || s.contains("DISPUTED") ||
            s.contains("REJECTED") || s.contains("SUSPENDED") || s.contains("OPEN") ||
            s.contains("ACTION") || s.contains("REFUNDED") || s.contains("CANCEL") -> ReportAccentKind.ERROR
        s.contains("PENDING") || s.contains("WAIT") || s.contains("QUEUE") ||
            s.contains("WARNING") || s.contains("ATTENTION") || s.contains("INVESTIGAT") ||
            s.contains("MONITOR") || s.contains("PARTIAL") -> ReportAccentKind.WARNING
        s.contains("HEALTHY") || s.contains("SETTLED") || s.contains("RELEASED") ||
            s.contains("PAID") || s.contains("SEALED") || s.contains("VERIFIED") ||
            s.contains("COMPLIANT") || s.contains("COMPLETED") || s.contains("RESOLVED") ||
            s.contains("AWARDED") || s == "ACTIVE" || s == "CLEAR" || s == "CURRENT" -> ReportAccentKind.SUCCESS
        else -> ReportAccentKind.INFO
    }
}

private fun reportTypeIcon(type: AdminReportType): ImageVector = when (type) {
    AdminReportType.EXECUTIVE_SUMMARY -> Icons.Filled.Assessment
    AdminReportType.FINANCIAL_ESCROW -> Icons.Filled.Payments
    AdminReportType.USERS_ADVOCATES -> Icons.Filled.People
    AdminReportType.MATTERS_CASES -> Icons.Filled.Gavel
    AdminReportType.CASE_MARKET -> Icons.Filled.Storefront
    AdminReportType.PAYOUTS_UTR -> Icons.Filled.AccountBalance
    AdminReportType.COMPLAINTS_GOVERNANCE -> Icons.Filled.Report
    AdminReportType.AUDIT_SECURITY -> Icons.Filled.History
}
