package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import com.example.R
import com.example.core.CERT_IN_REPORTING_WINDOW
import com.example.core.GRIEVANCE_OFFICER_EMAIL
import com.example.core.GRIEVANCE_OFFICER_NAME
import com.example.core.GRIEVANCE_OFFICE_JURISDICTION
import com.example.core.INDIA_LEGAL_EFFECTIVE_DATE
import com.example.core.INDIA_LEGAL_POLICY_VERSION
import com.example.core.IndiaLegalDocuments
import com.example.core.LegalDocumentItem
import com.example.data.ComplaintRecord
import com.example.data.ComplaintStatus
import com.example.data.ConsentRecord
import com.example.data.GrievanceTrack
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumPrimaryButton
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSubScreenTopBar
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState

private enum class LegalCenterTab(val label: String) {
    POLICIES("12 Legal Policies"),
    DATA_MATRIX("Data & Retention"),
    CONSENTS("DPDP Consents"),
    STATUTES("Indian Laws")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LegalComplianceCenterScreen(
    isAuthenticated: Boolean,
    initialDocumentId: String? = null,
    consentsState: UiState<List<ConsentRecord>> = UiState.Success(emptyList()),
    onRecordConsent: (scope: String) -> Unit = {},
    onWithdrawConsent: (consentId: String, scope: String) -> Unit = { _, _ -> },
    onOpenGrievanceCenter: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(LegalCenterTab.POLICIES) }
    var activeDocument by remember(initialDocumentId) {
        mutableStateOf(
            initialDocumentId?.let { id -> IndiaLegalDocuments.allDocuments.firstOrNull { it.id == id } }
        )
    }
    var searchQuery by remember { mutableStateOf("") }

    BackHandler {
        if (activeDocument != null) {
            activeDocument = null
        } else {
            onBack()
        }
    }

    // Full-screen Legal Document Reader
    val readingDoc = activeDocument
    if (readingDoc != null) {
        LegalDocumentReaderScreen(
            document = readingDoc,
            onCopyText = {
                val fullText = buildLegalDocPlainText(readingDoc)
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText(readingDoc.title, fullText))
                onShowMessage("${readingDoc.shortTitle} copied for review or web publishing.")
            },
            onShareText = {
                val fullText = buildLegalDocPlainText(readingDoc)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Hire Advocate — ${readingDoc.title} (${readingDoc.version})")
                    putExtra(Intent.EXTRA_TEXT, fullText)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Export ${readingDoc.shortTitle}"))
            },
            onBack = { activeDocument = null }
        )
        return
    }

    val semantic = MaterialTheme.appColors

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        topBar = {
            PremiumSubScreenTopBar(
                title = "India Legal & DPDP Center",
                subtitle = "Policy $INDIA_LEGAL_POLICY_VERSION • BCI Rule 36 & DPDP Act 2023",
                onBack = onBack,
                backTestTag = "legal_center_back_btn"
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = AppDesignTokens.MaxContentWidth)
            ) {
                // Navigation Chips
                Surface(
                    color = semantic.cardSurface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val visibleTabs = if (isAuthenticated) {
                            LegalCenterTab.entries
                        } else {
                            listOf(LegalCenterTab.POLICIES, LegalCenterTab.DATA_MATRIX, LegalCenterTab.STATUTES)
                        }
                        visibleTabs.forEach { tab ->
                            FilterChip(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("legal_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

            when (selectedTab) {
                LegalCenterTab.POLICIES -> {
                    val filtered = remember(searchQuery) {
                        val q = searchQuery.trim().lowercase()
                        if (q.isEmpty()) IndiaLegalDocuments.allDocuments
                        else IndiaLegalDocuments.allDocuments.filter { doc ->
                            doc.title.lowercase().contains(q) ||
                                doc.category.lowercase().contains(q) ||
                                doc.summary.lowercase().contains(q) ||
                                doc.applicableLaws.any { it.lowercase().contains(q) }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
                    ) {
                        item {
                            PremiumHeroCard(contentPadding = PaddingValues(AppSpacing.md)) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Policy, contentDescription = null, tint = semantic.goldBright)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "12 Indian Law Legal Policies ($INDIA_LEGAL_EFFECTIVE_DATE)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = semantic.onHero,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Drafted specifically for Hire Advocate's 8 data categories, BCI Rule 36 factual directory, Sandbox/RBI PA payment architecture, DPDP Act 2023 & Google Play compliance. Tap any policy to read or export for your public HTTPS website.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.onHeroMuted
                                    )
                                    if (onOpenGrievanceCenter != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        OutlinedButton(
                                            onClick = onOpenGrievanceCenter,
                                            shape = AppDesignTokens.InputShape,
                                            border = BorderStroke(1.dp, semantic.gold),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(AppDesignTokens.ButtonHeight)
                                                .testTag("legal_open_grievance_btn")
                                        ) {
                                            Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Open 3-Track Grievance Redressal Center", color = semantic.goldBright, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search Privacy, BCI Rule 36, Refund, DPDP, Deletion...") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                singleLine = true,
                                shape = AppDesignTokens.InputShape,
                                colors = AppDesignTokens.outlinedTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        items(filtered, key = { it.id }) { doc ->
                            PremiumSurfaceCard(
                                contentPadding = PaddingValues(14.dp),
                                modifier = Modifier
                                    .clickable { activeDocument = doc }
                                    .testTag("legal_doc_card_${doc.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${doc.number}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = doc.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = doc.summary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        PremiumStatusPill(
                                            label = "${doc.category} • ${doc.version}",
                                            foreground = MaterialTheme.colorScheme.onSecondaryContainer,
                                            background = MaterialTheme.colorScheme.secondaryContainer
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Read ${doc.title}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                LegalCenterTab.DATA_MATRIX -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = AppSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
                    ) {
                        item {
                            PremiumSurfaceCard(
                                accentBorder = semantic.escrow.copy(alpha = 0.45f),
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Data Minimization & Attorney–Client Privilege (BSA s.132)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.escrow
                                        )
                                        Text(
                                            text = "Card numbers, CVV, UPI PINs, and unnecessary Aadhaar numbers are NEVER collected. Private Client–Advocate chats and Case Documents are blocked from default Admin read in Firestore Security Rules.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        items(IndiaLegalDocuments.dataRetentionMatrix) { row ->
                            PremiumSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(row.category, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Purpose: ${row.purpose}", style = MaterialTheme.typography.bodySmall)
                                    Text("Security Control: ${row.storageControl}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AccessPill("Client: ${row.clientAccess}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                        AccessPill("Advocate: ${row.advocateAccess}", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                        val isAdminDenied = row.adminAccess.contains("DENIED")
                                        AccessPill(
                                            "Admin: ${row.adminAccess}",
                                            if (isAdminDenied) semantic.successBg else semantic.warningBg,
                                            if (isAdminDenied) semantic.success else semantic.warning
                                        )
                                    }
                                    Text(
                                        text = "Retention: ${row.retentionPeriod}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                LegalCenterTab.CONSENTS -> {
                    DpdpConsentManagerTab(
                        consentsState = consentsState,
                        onRecordConsent = onRecordConsent,
                        onWithdrawConsent = onWithdrawConsent
                    )
                }

                LegalCenterTab.STATUTES -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = AppSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
                    ) {
                        item {
                            PremiumSurfaceCard(
                                accentBorder = semantic.warning.copy(alpha = 0.5f),
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "DPDP Act, 2023 Phased Gazette Enforcement",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.warning
                                    )
                                    Text(
                                        text = "• 13 Nov 2025: Initial institutional provisions commenced.\n• 13 Nov 2026: Subsequent regulatory provisions commenced.\n• 13 May 2027: Core personal data processing & Data Fiduciary obligations take full effect. Until then, IT Act 2000 & IT (SPDI) Rules 2011 remain concurrently applicable.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        items(IndiaLegalDocuments.applicableIndianStatutes) { statute ->
                            PremiumSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Gavel, contentDescription = null, tint = semantic.gold, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(statute.statute, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    Text(statute.applicability, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = statute.statusNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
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

@Composable
private fun DpdpConsentManagerTab(
    consentsState: UiState<List<ConsentRecord>>,
    onRecordConsent: (scope: String) -> Unit,
    onWithdrawConsent: (consentId: String, scope: String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val consentScopes = listOf(
        Triple("CORE_PLATFORM_AND_DPDP", "Core Account, Terms & DPDP Notice", "Required for authenticated profile, directory discovery, and statutory notices."),
        Triple("LOCATION_DISCOVERY", "Approximate / City Location Processing", "Used solely to calculate distance to Advocates in your city/district."),
        Triple("CASE_DOCUMENTS_PROCESSING", "Confidential Case Documents Vault", "Enables participant-scoped PDF/image storage under BSA s.132 privilege."),
        Triple("PAYMENT_LEDGER_PROCESSING", "Sandbox Escrow, GST Invoices & Credit Notes", "Maintains SAC 998211 invoice records and tamper-evident SHA-256 hashes.")
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        item {
            PremiumSurfaceCard(
                accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "DPDP Act Section 6 — Itemised Consent & Withdrawal",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Every consent decision is durably logged in Firestore (/consents) with policy version $INDIA_LEGAL_POLICY_VERSION and server timestamp. You can grant or withdraw any scope below anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        when (consentsState) {
            is UiState.Loading -> item {
                PremiumShimmerLoadingList(itemCount = 3)
            }

            is UiState.Error -> item {
                EmptyStateCard(
                    title = "Consent ledger unavailable",
                    subtitle = consentsState.message,
                    illustrationRes = R.drawable.img_empty_chambers_1797421712140
                )
            }

            is UiState.Success -> {
                val records = consentsState.data
                items(consentScopes) { (scopeKey, title, subtitle) ->
                    val latest = records.firstOrNull { it.consentScope == scopeKey }
                    val isAccepted = latest?.status == "ACCEPTED"
                    PremiumSurfaceCard(
                        accentBorder = if (isAccepted) semantic.success.copy(alpha = 0.5f) else semantic.cardBorder,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                PremiumStatusPill(
                                    label = latest?.status ?: "NOT RECORDED",
                                    foreground = if (isAccepted) semantic.success else semantic.warning,
                                    background = if (isAccepted) semantic.successBg else semantic.warningBg
                                )
                            }
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (latest != null) {
                                Text(
                                    text = "Version ${latest.policyVersion} • Accepted: ${formatTimestamp(latest.acceptedAt)}" +
                                        if (latest.withdrawnAt != null) " • Withdrawn: ${formatTimestamp(latest.withdrawnAt)}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                if (!isAccepted) {
                                    PremiumPrimaryButton(
                                        text = "Record Informed Consent",
                                        icon = Icons.Filled.CheckCircle,
                                        onClick = { onRecordConsent(scopeKey) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("grant_consent_$scopeKey")
                                    )
                                } else {
                                    OutlinedButton(
                                        onClick = { onWithdrawConsent(latest.id, scopeKey) },
                                        shape = AppDesignTokens.InputShape,
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.error),
                                        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(AppDesignTokens.ButtonHeight)
                                            .testTag("withdraw_consent_$scopeKey")
                                    ) {
                                        Text("Withdraw Consent (DPDP s.6(4))", fontWeight = FontWeight.SemiBold)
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LegalDocumentReaderScreen(
    document: LegalDocumentItem,
    onCopyText: () -> Unit,
    onShareText: () -> Unit,
    onBack: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            PremiumSubScreenTopBar(
                title = document.shortTitle,
                subtitle = "${document.version} • Effective ${document.effectiveDate}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onCopyText) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy policy text", tint = semantic.goldBright)
                    }
                    IconButton(onClick = onShareText) {
                        Icon(Icons.Filled.Share, contentDescription = "Export policy text", tint = semantic.goldBright)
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = AppDesignTokens.MaxContentWidth)
                    .verticalScroll(rememberScrollState())
                    .padding(AppSpacing.md),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(document.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(document.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    document.applicableLaws.forEach { law ->
                        PremiumStatusPill(
                            label = law,
                            foreground = MaterialTheme.colorScheme.onSecondaryContainer,
                            background = MaterialTheme.colorScheme.secondaryContainer
                        )
                    }
                }

                HorizontalDivider(color = semantic.cardBorder)

                document.sections.forEach { (heading, body) ->
                    PremiumSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(heading, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(body, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                PremiumSurfaceCard(elevated = true, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Designated Grievance & Privacy Officer", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text("$GRIEVANCE_OFFICER_NAME • $GRIEVANCE_OFFICER_EMAIL • $GRIEVANCE_OFFICE_JURISDICTION", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

private fun buildLegalDocPlainText(doc: LegalDocumentItem): String = buildString {
    appendLine("HIRE ADVOCATE — ${doc.title.uppercase()}")
    appendLine("Policy Version: ${doc.version} | Effective Date: ${doc.effectiveDate}")
    appendLine("Applicable Indian Laws: ${doc.applicableLaws.joinToString("; ")}")
    appendLine()
    doc.sections.forEach { (h, b) ->
        appendLine(h)
        appendLine(b)
        appendLine()
    }
    appendLine("Grievance Officer: $GRIEVANCE_OFFICER_NAME ($GRIEVANCE_OFFICER_EMAIL) — $GRIEVANCE_OFFICE_JURISDICTION")
}

@Composable
private fun AccessPill(text: String, bg: Color, fg: Color) {
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

// ==================== 3-TRACK INDIAN GRIEVANCE REDRESSAL CENTER ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrievanceRedressalScreen(
    complaintsState: UiState<List<ComplaintRecord>>,
    defaultRole: String,
    onFileGrievance: (track: GrievanceTrack, category: String, targetName: String, description: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val semantic = MaterialTheme.appColors
    var showNewDialog by remember { mutableStateOf(false) }
    var trackFilter by remember { mutableStateOf("ALL") }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        topBar = {
            PremiumSubScreenTopBar(
                title = "Grievance Redressal Center",
                subtitle = "IT Rules 2026 (24h/7d) • Consumer E-Commerce (48h/30d)",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = AppDesignTokens.MaxContentWidth)
                    .padding(horizontal = AppSpacing.md)
            ) {
                Spacer(modifier = Modifier.height(AppSpacing.sm))

                // Grievance Officer & CERT-In Disclosure Card
                PremiumHeroCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = semantic.goldBright)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = GRIEVANCE_OFFICER_NAME,
                            style = MaterialTheme.typography.titleSmall,
                            color = semantic.onHero,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Email: $GRIEVANCE_OFFICER_EMAIL • $GRIEVANCE_OFFICE_JURISDICTION\n• IT Rules 2026: 24-Hr Acknowledgement & 7-Day Resolution\n• Consumer E-Commerce: 48-Hr Ack & 30-Day Redressal\n• Cyber Security Incidents: $CERT_IN_REPORTING_WINDOW",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.onHeroMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PremiumPrimaryButton(
                        text = "File New Statutory Grievance",
                        onClick = { showNewDialog = true },
                        icon = Icons.Filled.Add,
                        containerColor = semantic.gold,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("file_new_grievance_button")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to "All Tickets",
                        GrievanceTrack.CLIENT_COMPLAINT.wireValue to "Client",
                        GrievanceTrack.ADVOCATE_COMPLAINT.wireValue to "Advocate",
                        GrievanceTrack.DATA_PRIVACY_SECURITY.wireValue to "Privacy & Security"
                    ).forEach { (key, lbl) ->
                        FilterChip(
                            selected = trackFilter == key,
                            onClick = { trackFilter = key },
                            label = { Text(lbl) }
                        )
                    }
                }

                when (complaintsState) {
                    is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 3)
                    is UiState.Error -> EmptyStateCard(
                        title = "Grievances unavailable",
                        subtitle = complaintsState.message,
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                    is UiState.Success -> {
                        val filtered = complaintsState.data.filter { rec ->
                            trackFilter == "ALL" || (rec.grievanceTrack ?: GrievanceTrack.CLIENT_COMPLAINT.wireValue) == trackFilter
                        }
                        if (filtered.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Filled.VerifiedUser,
                                title = "No grievances filed yet",
                                subtitle = "Use 'File New Statutory Grievance' above for Client, Advocate, or DPDP Data Privacy / Cyber Security escalations.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                items(filtered, key = { it.id }) { item ->
                                    val st = ComplaintStatus.fromWire(item.status)
                                    val track = GrievanceTrack.fromWire(item.grievanceTrack)
                                    val (stFg, stBg) = when (st) {
                                        ComplaintStatus.RESOLVED -> semantic.success to semantic.successBg
                                        ComplaintStatus.OPEN -> semantic.error to semantic.errorBg
                                        else -> semantic.warning to semantic.warningBg
                                    }
                                    PremiumSurfaceCard {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Ticket #${item.id}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                PremiumStatusPill(
                                                    label = st.label,
                                                    foreground = stFg,
                                                    background = stBg
                                                )
                                            }
                                            Text(
                                                text = "${track.label} • ${item.category.replace("_", " ")}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                "Subject: ${item.targetName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                item.description,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Officer: ${item.assignedOfficer ?: GRIEVANCE_OFFICER_NAME}\nSLA: Ack ${item.slaAcknowledgementTarget ?: track.ackSla} • Resolve ${item.slaResolutionTarget ?: track.resolutionSla}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Submitted: ${formatTimestamp(item.createdAt)}" +
                                                    (if (item.resolvedAt != null) " • Resolved: ${formatTimestamp(item.resolvedAt)}" else ""),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (!item.actionTaken.isNullOrBlank() || !item.adminNote.isNullOrBlank()) {
                                                Surface(
                                                    color = semantic.successBg,
                                                    shape = AppDesignTokens.InputShape,
                                                    border = BorderStroke(0.8.dp, semantic.success.copy(alpha = 0.28f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = "Officer Action: ${item.actionTaken ?: item.adminNote}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = semantic.success,
                                                        modifier = Modifier.padding(10.dp)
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

    if (showNewDialog) {
        var selectedTrack by remember {
            mutableStateOf(
                if (defaultRole == "ADVOCATE") GrievanceTrack.ADVOCATE_COMPLAINT else GrievanceTrack.CLIENT_COMPLAINT
            )
        }
        var selectedCategory by remember { mutableStateOf("PAYMENT_ISSUE") }
        var subjectTarget by remember { mutableStateOf("Hire Advocate Platform / Matter") }
        var description by remember { mutableStateOf("") }

        val categories = listOf(
            "PAYMENT_ISSUE" to "Payment / Refund",
            "DATA_PRIVACY_SECURITY" to "DPDP Privacy / Breach",
            "SOLICITATION_BCI" to "BCI Rule 36 Violation",
            "CONDUCT" to "Professional Conduct",
            "FRAUD_SUSPICIOUS" to "Fraud / Impersonation",
            "TECHNICAL" to "Technical / Access",
            "OTHER" to "Other"
        )

        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            shape = AppDesignTokens.CardShape,
            title = { Text("File Statutory Grievance", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("1. Select Grievance Track", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    GrievanceTrack.entries.forEach { track ->
                        FilterChip(
                            selected = selectedTrack == track,
                            onClick = {
                                selectedTrack = track
                                if (track == GrievanceTrack.DATA_PRIVACY_SECURITY) {
                                    selectedCategory = "DATA_PRIVACY_SECURITY"
                                }
                            },
                            label = { Text(track.label) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        text = "SLA: Ack ${selectedTrack.ackSla} • Resolve ${selectedTrack.resolutionSla}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text("2. Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { (code, lbl) ->
                            FilterChip(
                                selected = selectedCategory == code,
                                onClick = { selectedCategory = code },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = subjectTarget,
                        onValueChange = { subjectTarget = it },
                        label = { Text("Subject / Account / Invoice Ref") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Describe Grievance & Relief Requested *") },
                        minLines = 3,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onFileGrievance(selectedTrack, selectedCategory, subjectTarget.trim().ifBlank { "Platform" }, description.trim())
                        showNewDialog = false
                    },
                    enabled = description.trim().length >= 5,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Submit Ticket", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showNewDialog = false },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}
