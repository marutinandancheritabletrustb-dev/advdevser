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
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ErrorCrimsonBg
import com.example.ui.theme.EscrowEmerald
import com.example.ui.theme.EscrowEmeraldBg
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenBg
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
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

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "India Legal & DPDP Center",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Policy $INDIA_LEGAL_POLICY_VERSION • BCI Rule 36 & DPDP Act 2023",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("legal_center_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyPrimary)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Navigation Chips
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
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
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Brush.linearGradient(listOf(NavyElevated, NavyPrimary, NavyDark)))
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Policy, contentDescription = null, tint = GoldAccent)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "12 Indian Law Legal Policies ($INDIA_LEGAL_EFFECTIVE_DATE)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Drafted specifically for Hire Advocate's 8 data categories, BCI Rule 36 factual directory, Sandbox/RBI PA payment architecture, DPDP Act 2023 & Google Play compliance. Tap any policy to read or export for your public HTTPS website.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.86f)
                                    )
                                    if (onOpenGrievanceCenter != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        OutlinedButton(
                                            onClick = onOpenGrievanceCenter,
                                            border = BorderStroke(1.dp, GoldAccent),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("legal_open_grievance_btn")
                                        ) {
                                            Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Open 3-Track Grievance Redressal Center", color = GoldAccent)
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
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        items(filtered, key = { it.id }) { doc ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeDocument = doc }
                                    .testTag("legal_doc_card_${doc.id}"),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = NavyPrimary.copy(alpha = 0.1f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${doc.number}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = NavyPrimary
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "${doc.category} • ${doc.version}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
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
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
                    ) {
                        item {
                            Surface(
                                color = EscrowEmeraldBg,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, EscrowEmerald.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = EscrowEmerald, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Data Minimization & Attorney–Client Privilege (BSA s.132)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = EscrowEmerald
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
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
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
                                            if (isAdminDenied) VerifiedGreenBg else WarningAmberBg,
                                            if (isAdminDenied) VerifiedGreen else WarningAmber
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
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
                    ) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = WarningAmberBg),
                                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "DPDP Act, 2023 Phased Gazette Enforcement",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = WarningAmber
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
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Gavel, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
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

@Composable
private fun DpdpConsentManagerTab(
    consentsState: UiState<List<ConsentRecord>>,
    onRecordConsent: (scope: String) -> Unit,
    onWithdrawConsent: (consentId: String, scope: String) -> Unit
) {
    val consentScopes = listOf(
        Triple("CORE_PLATFORM_AND_DPDP", "Core Account, Terms & DPDP Notice", "Required for authenticated profile, directory discovery, and statutory notices."),
        Triple("LOCATION_DISCOVERY", "Approximate / City Location Processing", "Used solely to calculate distance to Advocates in your city/district."),
        Triple("CASE_DOCUMENTS_PROCESSING", "Confidential Case Documents Vault", "Enables participant-scoped PDF/image storage under BSA s.132 privilege."),
        Triple("PAYMENT_LEDGER_PROCESSING", "Sandbox Escrow, GST Invoices & Credit Notes", "Maintains SAC 998211 invoice records and tamper-evident SHA-256 hashes.")
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "DPDP Act Section 6 — Itemised Consent & Withdrawal",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Every consent decision is durably logged in Firestore (/consents) with policy version $INDIA_LEGAL_POLICY_VERSION and server timestamp. You can grant or withdraw any scope below anytime.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        when (consentsState) {
            is UiState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> item {
                EmptyStateCard(title = "Consent ledger unavailable", subtitle = consentsState.message)
            }

            is UiState.Success -> {
                val records = consentsState.data
                items(consentScopes) { (scopeKey, title, subtitle) ->
                    val latest = records.firstOrNull { it.consentScope == scopeKey }
                    val isAccepted = latest?.status == "ACCEPTED"
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (isAccepted) VerifiedGreen.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Surface(
                                    color = if (isAccepted) VerifiedGreenBg else WarningAmberBg,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = latest?.status ?: "NOT RECORDED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isAccepted) VerifiedGreen else WarningAmber,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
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
                                    Button(
                                        onClick = { onRecordConsent(scopeKey) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("grant_consent_$scopeKey")
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Record Informed Consent")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onWithdrawConsent(latest.id, scopeKey) },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorCrimson),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("withdraw_consent_$scopeKey")
                                    ) {
                                        Text("Withdraw Consent (DPDP s.6(4))")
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
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = document.shortTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${document.version} • Effective ${document.effectiveDate}",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = onCopyText) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy policy text", tint = GoldAccent)
                    }
                    IconButton(onClick = onShareText) {
                        Icon(Icons.Filled.Share, contentDescription = "Export policy text", tint = GoldAccent)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyPrimary)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(document.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(document.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                document.applicableLaws.forEach { law ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = law,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            HorizontalDivider()

            document.sections.forEach { (heading, body) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(heading, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        Text(body, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Designated Grievance & Privacy Officer", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text("$GRIEVANCE_OFFICER_NAME • $GRIEVANCE_OFFICER_EMAIL • $GRIEVANCE_OFFICE_JURISDICTION", style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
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
    var showNewDialog by remember { mutableStateOf(false) }
    var trackFilter by remember { mutableStateOf("ALL") }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Grievance Redressal Center",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "IT Rules 2026 (24h/7d) • Consumer E-Commerce (48h/30d)",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyPrimary)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Grievance Officer & CERT-In Disclosure Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(NavyElevated, NavyPrimary, NavyDark)))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = GoldAccent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = GRIEVANCE_OFFICER_NAME,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Email: $GRIEVANCE_OFFICER_EMAIL • $GRIEVANCE_OFFICE_JURISDICTION\n• IT Rules 2026: 24-Hr Acknowledgement & 7-Day Resolution\n• Consumer E-Commerce: 48-Hr Ack & 30-Day Redressal\n• Cyber Security Incidents: $CERT_IN_REPORTING_WINDOW",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { showNewDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = NavyDark),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("file_new_grievance_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("File New Statutory Grievance", fontWeight = FontWeight.Bold)
                    }
                }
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
                is UiState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> EmptyStateCard(title = "Grievances unavailable", subtitle = complaintsState.message)
                is UiState.Success -> {
                    val filtered = complaintsState.data.filter { rec ->
                        trackFilter == "ALL" || (rec.grievanceTrack ?: GrievanceTrack.CLIENT_COMPLAINT.wireValue) == trackFilter
                    }
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.VerifiedUser,
                            title = "No grievances filed yet",
                            subtitle = "Use 'File New Statutory Grievance' above for Client, Advocate, or DPDP Data Privacy / Cyber Security escalations."
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(filtered, key = { it.id }) { item ->
                                val st = ComplaintStatus.fromWire(item.status)
                                val track = GrievanceTrack.fromWire(item.grievanceTrack)
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Ticket #${item.id}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = NavyPrimary
                                            )
                                            Surface(
                                                color = when (st) {
                                                    ComplaintStatus.RESOLVED -> VerifiedGreenBg
                                                    ComplaintStatus.OPEN -> ErrorCrimsonBg
                                                    else -> WarningAmberBg
                                                },
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = st.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = when (st) {
                                                        ComplaintStatus.RESOLVED -> VerifiedGreen
                                                        ComplaintStatus.OPEN -> ErrorCrimson
                                                        else -> WarningAmber
                                                    },
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${track.label} • ${item.category.replace("_", " ")}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text("Subject: ${item.targetName}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text(item.description, style = MaterialTheme.typography.bodyMedium)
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
                                                color = VerifiedGreenBg.copy(alpha = 0.65f),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = "Officer Action: ${item.actionTaken ?: item.adminNote}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = VerifiedGreen,
                                                    modifier = Modifier.padding(8.dp)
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
            title = { Text("File Statutory Grievance") },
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
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Describe Grievance & Relief Requested *") },
                        minLines = 3,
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
                    enabled = description.trim().length >= 5
                ) {
                    Text("Submit Ticket")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewDialog = false }) { Text("Cancel") }
            }
        )
    }
}
