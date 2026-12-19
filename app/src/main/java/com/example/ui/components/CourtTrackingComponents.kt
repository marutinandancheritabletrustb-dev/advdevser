package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.EcourtsAndSciFramework
import com.example.core.SciSubjectCategory
import com.example.data.LegalEnquiry
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors

private fun openExternalPortal(context: Context, url: String, onError: (String) -> Unit) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onError("No browser available to open official portal.")
    }
}

private fun copyToClipboard(context: Context, label: String, text: String, onCopied: () -> Unit) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cb?.setPrimaryClip(ClipData.newPlainText(label, text))
    onCopied()
}

/**
 * Full-featured eCourts CNR Tracking, State High Court Filing Codes, SC 2025 Subject Category / PIL tag,
 * and BNS/BNSS/BSA <-> IPC/CrPC/IEA quick reference tab for Matter Workspace.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EcourtsTrackingTabContent(
    enquiry: LegalEnquiry,
    canEdit: Boolean,
    onSaveCourtTracking: (
        courtName: String?,
        cnrNumber: String?,
        stateCourtCode: String?,
        sciCategoryCode: String?,
        isPil: Boolean
    ) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    var showEditDialog by remember { mutableStateOf(false) }
    var selectedRefGroup by remember { mutableStateOf("STATE") } // "STATE" or "SCI"
    var bnsSearch by remember { mutableStateOf("") }
    var bnsActFilter by remember { mutableStateOf("ALL") }

    val parsedCnr = remember(enquiry.cnrNumber) {
        enquiry.cnrNumber?.takeIf { it.isNotBlank() }?.let { EcourtsAndSciFramework.parseCnr(it) }
    }
    val sciBadge = remember(enquiry.sciCategoryCode, enquiry.isPil) {
        EcourtsAndSciFramework.formatSciBadge(enquiry.sciCategoryCode, enquiry.isPil)
    }
    val hcGroup = remember(enquiry.state, selectedRefGroup) {
        if (selectedRefGroup == "SCI") EcourtsAndSciFramework.stateHighCourtCodes.last()
        else EcourtsAndSciFramework.courtCodesForState(enquiry.state)
    }
    val filteredBns = remember(bnsSearch, bnsActFilter) {
        EcourtsAndSciFramework.searchCriminalLawMappings(bnsSearch, bnsActFilter)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 0. Synced Next Hearing Date Banner (visible to linked client, agent & advocate; private notes stay hidden)
            if (!enquiry.nextHearingDate.isNullOrBlank()) {
                item(key = "next_hearing_banner") {
                    val rel = remember(enquiry.nextHearingDate) {
                        com.example.core.CaseDiaryHelper.relativeDayLabel(enquiry.nextHearingDate)
                    }
                    val formatted = remember(enquiry.nextHearingDate) {
                        com.example.core.CaseDiaryHelper.formatDisplayDate(enquiry.nextHearingDate)
                    }
                    val overdue = rel.contains("overdue", ignoreCase = true)
                    val today = rel == "Today"
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("matter_next_hearing_banner"),
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            overdue -> semantic.errorBg
                            today -> semantic.warningBg
                            else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                overdue -> semantic.error.copy(alpha = 0.6f)
                                today -> semantic.goldBorder
                                else -> semantic.cardBorder
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "NEXT HEARING DATE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (overdue) semantic.error else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = formatted,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val subLine = listOfNotNull(
                                    enquiry.nextHearingStage?.takeIf { it.isNotBlank() },
                                    enquiry.nextHearingItemNo?.takeIf { it.isNotBlank() }?.let { "Item #$it" }
                                ).joinToString(" • ")
                                if (subLine.isNotBlank()) {
                                    Text(
                                        text = subLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                color = semantic.cardSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, semantic.cardBorder)
                            ) {
                                Text(
                                    text = rel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        overdue -> semantic.error
                                        today -> semantic.warning
                                        else -> semantic.success
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 1. Active Filing & 16-Digit eCourts CNR Card
            item {
                PremiumSurfaceCard(
                    accentBorder = semantic.goldBorder.copy(alpha = 0.7f),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "eCourts & SCI 2025 Tracker",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = enquiry.courtName?.takeIf { it.isNotBlank() }
                                        ?: "${enquiry.district.ifBlank { "India" }}, ${enquiry.state.ifBlank { "Court Forum" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (canEdit) {
                            OutlinedButton(
                                onClick = { showEditDialog = true },
                                shape = AppDesignTokens.InputShape,
                                border = BorderStroke(1.dp, semantic.goldBorder),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("edit_court_tracking_button")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Edit", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // CNR Display
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = if (parsedCnr?.isValid == true) {
                            semantic.successBg.copy(alpha = if (semantic.isDark) 0.45f else 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (parsedCnr?.isValid == true) semantic.success.copy(alpha = 0.35f) else semantic.cardBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "16-Digit eCourts CNR Number",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = enquiry.cnrNumber?.takeIf { it.isNotBlank() } ?: "Not linked yet (Tap Edit to add)",
                                    fontFamily = if (!enquiry.cnrNumber.isNullOrBlank()) MonoFontFamily else null,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (parsedCnr != null) {
                                    Text(
                                        text = parsedCnr.summaryLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (parsedCnr.isValid) semantic.success else semantic.error
                                    )
                                }
                            }
                            if (!enquiry.cnrNumber.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        copyToClipboard(context, "eCourts CNR", enquiry.cnrNumber) {
                                            onShowMessage("CNR ${enquiry.cnrNumber} copied to clipboard.")
                                        }
                                    },
                                    modifier = Modifier.testTag("copy_cnr_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy CNR number",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Pills for Filing Code, SC 2025 Subject Category, and PIL Tag
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!enquiry.stateCourtCode.isNullOrBlank()) {
                            PremiumStatusPill(
                                label = "Filing: ${enquiry.stateCourtCode}",
                                foreground = MaterialTheme.colorScheme.onPrimaryContainer,
                                background = MaterialTheme.colorScheme.primaryContainer,
                                icon = Icons.Filled.Gavel
                            )
                        }
                        if (sciBadge != null) {
                            PremiumStatusPill(
                                label = sciBadge,
                                foreground = semantic.onGoldBg,
                                background = semantic.goldBg,
                                icon = Icons.Filled.Balance
                            )
                        }
                        if (enquiry.isPil == true) {
                            PremiumStatusPill(
                                label = "PIL • Public Interest",
                                foreground = semantic.warning,
                                background = semantic.warningBg
                            )
                        }
                        if (enquiry.stateCourtCode.isNullOrBlank() && sciBadge == null && enquiry.isPil != true) {
                            Text(
                                text = "Add State HC filing code (e.g., SCA 1245/2025), SC 2025 subject code, or PIL tag for structured court tracking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Official portal launchers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!enquiry.cnrNumber.isNullOrBlank()) {
                                    copyToClipboard(context, "eCourts CNR", enquiry.cnrNumber) {}
                                    onShowMessage("CNR copied — paste it on services.ecourts.gov.in")
                                }
                                openExternalPortal(context, EcourtsAndSciFramework.ECOURTS_SERVICES_URL, onShowMessage)
                            },
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_ecourts_portal_button")
                        ) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "eCourts Portal",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                openExternalPortal(context, EcourtsAndSciFramework.SCI_CASE_STATUS_URL, onShowMessage)
                            },
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.goldBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_sci_portal_button")
                        ) {
                            Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "SCI Status",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 2. State High Court / SCI Filing Code Reference
            item {
                PremiumSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = hcGroup.courtName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Standard eCourts / Registry Filing Codes",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = selectedRefGroup == "STATE",
                                onClick = { selectedRefGroup = "STATE" },
                                label = { Text("State HC") }
                            )
                            FilterChip(
                                selected = selectedRefGroup == "SCI",
                                onClick = { selectedRefGroup = "SCI" },
                                label = { Text("SCI") }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        hcGroup.codes.forEach { (code, desc) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                border = BorderStroke(0.8.dp, semantic.cardBorder)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text(
                                        text = code,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. BNS / BNSS / BSA (2023) <-> Legacy IPC / CrPC / IEA Cross-Reference
            item {
                PremiumSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MenuBook,
                            contentDescription = null,
                            tint = semantic.gold,
                            modifier = Modifier.size(19.dp)
                        )
                        Column {
                            Text(
                                text = "BNS / BNSS / BSA ↔ IPC / CrPC / IEA",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Quick section mapping between 2023 criminal laws & legacy codes",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = bnsSearch,
                        onValueChange = { bnsSearch = it },
                        placeholder = { Text("Search bail, 482, 498A, 420, 125, murder...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (bnsSearch.isNotEmpty()) {
                                IconButton(onClick = { bnsSearch = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bns_mapping_search_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("ALL", "BNSS", "BNS", "BSA")) { grp ->
                            FilterChip(
                                selected = bnsActFilter == grp,
                                onClick = { bnsActFilter = grp },
                                label = { Text(if (grp == "ALL") "All Acts" else grp) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    filteredBns.forEachIndexed { idx, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.topic,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${row.newLaw}  ↔  ${row.legacyLaw}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            PremiumStatusPill(
                                label = row.actGroup,
                                foreground = semantic.onGoldBg,
                                background = semantic.goldBg
                            )
                        }
                        if (idx < filteredBns.lastIndex) {
                            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.55f))
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditCourtTrackingDialog(
            enquiry = enquiry,
            onSave = { courtName, cnr, courtCode, sciCode, isPil ->
                onSaveCourtTracking(courtName, cnr, courtCode, sciCode, isPil)
                showEditDialog = false
            },
            onDismiss = { showEditDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditCourtTrackingDialog(
    enquiry: LegalEnquiry,
    onSave: (
        courtName: String?,
        cnrNumber: String?,
        stateCourtCode: String?,
        sciCategoryCode: String?,
        isPil: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var courtName by remember { mutableStateOf(enquiry.courtName.orEmpty()) }
    var cnrInput by remember { mutableStateOf(enquiry.cnrNumber.orEmpty()) }
    var courtCode by remember { mutableStateOf(enquiry.stateCourtCode.orEmpty()) }
    var selectedSciCat by remember {
        mutableStateOf(EcourtsAndSciFramework.findSciCategory(enquiry.sciCategoryCode))
    }
    var isPil by remember {
        mutableStateOf(enquiry.isPil == true || enquiry.sciCategoryCode?.uppercase()?.endsWith("P") == true)
    }
    var showSciDropdown by remember { mutableStateOf(false) }

    val parsedCnr = remember(cnrInput) {
        if (cnrInput.isBlank()) null else EcourtsAndSciFramework.parseCnr(cnrInput)
    }
    val stateHcGroup = remember(enquiry.state) {
        EcourtsAndSciFramework.courtCodesForState(enquiry.state)
    }
    val canSubmit = parsedCnr == null || parsedCnr.isValid

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 460.dp)
                .heightIn(max = 680.dp)
                .imePadding(),
            shape = RoundedCornerShape(24.dp),
            color = semantic.cardSurface,
            border = BorderStroke(1.dp, semantic.goldBorder.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Court & eCourts Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = courtName,
                        onValueChange = { courtName = it.take(150) },
                        label = { Text("Court / Tribunal Name") },
                        placeholder = { Text("e.g., ${stateHcGroup.courtName} / Surat District Court") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = cnrInput,
                        onValueChange = { cnrInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(16) },
                        label = { Text("16-Digit eCourts CNR Number") },
                        placeholder = { Text("e.g., GJHC240012342025") },
                        isError = parsedCnr != null && !parsedCnr.isValid,
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        trailingIcon = {
                            if (parsedCnr != null) {
                                Icon(
                                    imageVector = if (parsedCnr.isValid) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (parsedCnr.isValid) semantic.success else semantic.error
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cnr_number_input")
                    )
                    if (parsedCnr != null) {
                        Text(
                            text = parsedCnr.summaryLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (parsedCnr.isValid) semantic.success else semantic.error
                        )
                    }

                    OutlinedTextField(
                        value = courtCode,
                        onValueChange = { courtCode = it.take(60) },
                        label = { Text("Case / Filing Number (${stateHcGroup.courtName})") },
                        placeholder = { Text("e.g., SCA 1245/2025 or RCS 312/2025") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("state_court_code_input")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(stateHcGroup.codes.take(8)) { (code, _) ->
                            FilterChip(
                                selected = courtCode.startsWith(code, ignoreCase = true),
                                onClick = {
                                    if (!courtCode.startsWith(code, ignoreCase = true)) {
                                        courtCode = "$code "
                                    }
                                },
                                label = { Text(code, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // SC 2025 Subject Category selector
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clickable { showSciDropdown = !showSciDropdown }
                            .testTag("sci_category_dropdown"),
                        shape = AppDesignTokens.InputShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SC 2025 Subject Category (Optional)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = selectedSciCat?.let {
                                        "${it.formattedCode(isPil)} — ${it.shortTitle}"
                                    } ?: "Select official 2-digit subject code (01–18)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (selectedSciCat != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                        }
                    }
                    AnimatedVisibility(visible = showSciDropdown) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .verticalScroll(rememberScrollState())
                                .clip(RoundedCornerShape(12.dp))
                                .borderIfLight(semantic.cardBorder)
                        ) {
                            EcourtsAndSciFramework.sciSubjectCategories.forEach { cat: SciSubjectCategory ->
                                val active = selectedSciCat?.code == cat.code
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            selectedSciCat = if (active) null else cat
                                            showSciDropdown = false
                                        }
                                        .background(if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else androidx.compose.ui.graphics.Color.Transparent)
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PremiumStatusPill(
                                        label = cat.formattedCode(isPil),
                                        foreground = semantic.onGoldBg,
                                        background = semantic.goldBg
                                    )
                                    Text(
                                        text = cat.shortTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (active) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = semantic.success, modifier = Modifier.size(18.dp))
                                    }
                                }
                                HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.5f))
                            }
                        }
                    }

                    // PIL Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Public Interest Litigation (PIL)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Appends official SC 2025 'P' marker (e.g. 18P)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isPil,
                            onCheckedChange = { isPil = it },
                            modifier = Modifier.testTag("pil_toggle_switch")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier
                            .weight(0.42f)
                            .height(48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val normalizedCnr = parsedCnr?.rawNormalized?.takeIf { it.isNotBlank() }
                            val sciCode = selectedSciCat?.formattedCode(isPil)
                            onSave(
                                courtName.trim().ifBlank { null },
                                normalizedCnr,
                                courtCode.trim().ifBlank { null },
                                sciCode,
                                isPil
                            )
                        },
                        enabled = canSubmit,
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier
                            .weight(0.58f)
                            .height(48.dp)
                            .testTag("save_court_tracking_button")
                    ) {
                        Text("Save Details", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun Modifier.borderIfLight(color: androidx.compose.ui.graphics.Color): Modifier =
    this.background(color.copy(alpha = 0.08f))

/**
 * Compact modal showing SC 2025 Subject Codes (01–18 + PIL suffix) and BNS/BNSS/BSA <-> IPC/CrPC/IEA mapping.
 * Launched right from CaseTypePickerDialog so users never lose context while choosing case types.
 */
@Composable
fun LegalReferenceQuickDialog(onDismiss: () -> Unit) {
    val semantic = MaterialTheme.appColors
    var tab by remember { mutableStateOf(0) } // 0 = BNS/BNSS, 1 = SC 2025 Codes
    var query by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 460.dp)
                .heightIn(max = 640.dp)
                .imePadding(),
            shape = RoundedCornerShape(24.dp),
            color = semantic.cardSurface,
            border = BorderStroke(1.dp, semantic.goldBorder.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "SC 2025 & BNS/BNSS Reference",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close reference")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = tab == 0,
                        onClick = { tab = 0; query = "" },
                        label = { Text("BNS/BNSS ↔ IPC/CrPC") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = tab == 1,
                        onClick = { tab = 1; query = "" },
                        label = { Text("SC 2025 Codes (18)") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = tab == 2,
                        onClick = { tab = 2; query = "" },
                        label = { Text("GJ Police (33 Dist.)") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (tab == 2) {
                    GujaratPoliceStationBrowserContent(
                        allowManualEntry = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                    )
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(if (tab == 0) "Search bail, 482, 498A, 302, 65B..." else "Search arbitration, tax, IBC, PIL...")
                        },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(min = 200.dp, max = 400.dp)) {
                        if (tab == 0) {
                            val list = EcourtsAndSciFramework.searchCriminalLawMappings(query)
                            items(list, key = { it.topic }) { row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(row.topic, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("${row.newLaw} ↔ ${row.legacyLaw}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                    PremiumStatusPill(row.actGroup, semantic.onGoldBg, semantic.goldBg)
                                }
                                HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.5f))
                            }
                        } else {
                            val q = query.trim().lowercase()
                            val list = EcourtsAndSciFramework.sciSubjectCategories.filter { cat ->
                                q.isEmpty() || cat.code.contains(q) || cat.title.lowercase().contains(q) ||
                                    cat.keywords.any { it.contains(q) }
                            }
                            items(list, key = { it.code }) { cat ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PremiumStatusPill(cat.code, semantic.onGoldBg, semantic.goldBg)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cat.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("PIL tag: ${cat.pilCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }
}
