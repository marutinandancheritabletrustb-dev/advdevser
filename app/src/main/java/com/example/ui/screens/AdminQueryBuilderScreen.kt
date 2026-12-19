package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AdminQueryBuilder
import com.example.core.AdminQueryFilter
import com.example.core.AdminQueryReportResult
import com.example.core.AdminQueryReportRow
import com.example.core.AdminQueryValidationResult
import com.example.core.GujaratPoliceStationDirectory
import com.example.core.ProDocumentPrintEngine
import com.example.core.QueryCaseDomain
import com.example.core.QueryCaseStatus
import com.example.core.ReportAccentKind
import com.example.core.ReportKpiItem
import com.example.data.AdvocateProfile
import com.example.data.LegalEnquiry
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.CaseTypeSingleSelectDropdown
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GujaratDistrictPickerDialog
import com.example.ui.components.GujaratDistrictPoliceStationDialog
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors

/**
 * Admin-only eCourts / CIS-style Query Builder Reports screen.
 * Accessible exclusively from AdminReportsTab inside the Admin Console.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminQueryBuilderScreen(
    adminDisplayName: String,
    enquiries: List<LegalEnquiry>,
    advocates: List<AdvocateProfile>,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val semantic = MaterialTheme.appColors

    var filter by remember { mutableStateOf(AdminQueryFilter()) }
    var validation by remember { mutableStateOf(AdminQueryValidationResult(isValid = true)) }
    var reportResult by remember { mutableStateOf<AdminQueryReportResult?>(null) }
    var formExpanded by remember { mutableStateOf(true) }
    var showAllRows by remember { mutableStateOf(false) }
    var showAdvocatePicker by remember { mutableStateOf(false) }
    var showDistrictPicker by remember { mutableStateOf(false) }
    var showPoliceStationPicker by remember { mutableStateOf(false) }

    val courtOptions = remember(enquiries) { AdminQueryBuilder.buildCourtOptions(enquiries) }
    val lowerCourtOptions = remember(enquiries) { AdminQueryBuilder.buildLowerCourtOptions(enquiries) }
    val extraDistrictOptions = remember(enquiries) {
        val gjSet = GujaratPoliceStationDirectory.districts.map { it.lowercase() }.toSet()
        enquiries.mapNotNull { e ->
            val raw = e.district.trim()
            if (raw.isEmpty() || GujaratPoliceStationDirectory.matchDistrict(raw) != null) null
            else raw.takeIf { it.lowercase() !in gjSet }
        }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    }
    val selectedDistrictStationCount = remember(filter.district) {
        if (filter.district.isBlank()) 0
        else GujaratPoliceStationDirectory.stationsForDistrict(filter.district).size
    }
    val subPurposeOptions = remember(filter.purpose) { AdminQueryBuilder.subPurposeOptionsFor(filter.purpose) }
    val advocateNames = remember(advocates, enquiries) {
        val fromProfiles = advocates.mapNotNull { it.fullName.trim().takeIf(String::isNotBlank) }
        val fromEnquiries = enquiries.mapNotNull { it.advocateName.trim().takeIf(String::isNotBlank) }
        (fromProfiles + fromEnquiries).distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    }

    val visibleRows = remember(reportResult, showAllRows) {
        val all = reportResult?.rows.orEmpty()
        if (showAllRows) all else all.take(25)
    }

    val titlePresets = remember(filter.caseDomain, filter.district, filter.policeStation) {
        buildList {
            if (filter.caseDomain == QueryCaseDomain.CRIMINAL) {
                if (filter.policeStation.isNotBlank()) {
                    val psShort = filter.policeStation.substringBefore(",").trim()
                    add("$psShort Report")
                }
                if (filter.district.isNotBlank()) {
                    add("Criminal Matters — ${filter.district}")
                }
                add("Criminal Bail & Trials")
            }
            add("Pending Civil Matters")
            add("Overdue Hearing Report")
            add("Full Court Register")
        }.distinct().take(4)
    }

    fun submitQuery() {
        val check = AdminQueryBuilder.validate(filter)
        validation = check
        if (!check.isValid) {
            formExpanded = true
            val msg = check.titleError ?: check.filingDateError ?: check.registrationDateError ?: "Please check filters."
            onShowMessage(msg)
            return
        }
        val generated = AdminQueryBuilder.executeQuery(enquiries = enquiries, filter = filter)
        reportResult = generated
        showAllRows = false
        formExpanded = false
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
            // Top Navigation & Executive Hero Card
            item(key = "qb_hero") {
                PremiumHeroCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("admin_qb_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Reports",
                                    tint = semantic.onHero
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Query Builder Reports",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onHero
                                )
                                Text(
                                    text = "eCourts / CIS custom query over ${enquiries.size} platform matters",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHeroMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            PremiumStatusPill(
                                label = "ADMIN ONLY",
                                foreground = semantic.goldBright,
                                background = semantic.gold.copy(alpha = 0.2f)
                            )
                        }

                        Surface(
                            shape = AppDesignTokens.InputShape,
                            color = semantic.onHero.copy(alpha = 0.08f),
                            border = BorderStroke(0.8.dp, semantic.gold.copy(alpha = 0.28f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = semantic.goldBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Queries platform matters only. Advocates' private external Case Diary entries remain encrypted/owner-only.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHeroMuted
                                )
                            }
                        }
                    }
                }
            }

            // Form Header Toggle (when report already generated)
            if (reportResult != null) {
                item(key = "qb_form_toggle") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { formExpanded = !formExpanded }
                            .testTag("admin_qb_toggle_form_btn"),
                        shape = AppDesignTokens.CardShape,
                        color = semantic.cardSurface,
                        border = BorderStroke(1.dp, semantic.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = if (formExpanded) "Hide Query Builder Form" else "Modify Query Criteria",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            TextButton(
                                onClick = {
                                    filter = AdminQueryFilter()
                                    validation = AdminQueryValidationResult(isValid = true)
                                    reportResult = null
                                    formExpanded = true
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_qb_reset_top_btn")
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reset")
                            }
                        }
                    }
                }
            }

            // Query Builder Form Card
            item(key = "qb_form") {
                AnimatedVisibility(visible = formExpanded) {
                    PremiumSurfaceCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.FilterAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "Query Builder Criteria",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        filter = AdminQueryFilter()
                                        validation = AdminQueryValidationResult(isValid = true)
                                        reportResult = null
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_qb_reset_btn")
                                ) {
                                    Text("Reset")
                                }
                            }

                            // 1. Type (Civil / Criminal / Both)
                            QueryRadioOptionGroup(
                                label = "Type",
                                options = QueryCaseDomain.entries,
                                selected = filter.caseDomain,
                                optionLabel = { it.label },
                                onSelect = { domain ->
                                    filter = if (domain == QueryCaseDomain.CRIMINAL) {
                                        filter.copy(caseDomain = domain)
                                    } else {
                                        filter.copy(
                                            caseDomain = domain,
                                            district = "",
                                            policeStation = ""
                                        )
                                    }
                                },
                                testTagPrefix = "admin_qb_type"
                            )

                            // 1b. Criminal-Only Cascading Jurisdiction Card (District -> Police Station)
                            AnimatedVisibility(
                                visible = filter.caseDomain == QueryCaseDomain.CRIMINAL,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_qb_criminal_jurisdiction_card"),
                                    shape = RoundedCornerShape(16.dp),
                                    color = semantic.errorBg.copy(alpha = 0.42f),
                                    border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.28f))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = semantic.error.copy(alpha = 0.14f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.LocalPolice,
                                                    contentDescription = null,
                                                    tint = semantic.error,
                                                    modifier = Modifier
                                                        .padding(7.dp)
                                                        .size(18.dp)
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Criminal Jurisdiction",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Select District to load its Police Station dropdown",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            PremiumStatusPill(
                                                label = "33 DISTRICTS",
                                                foreground = semantic.error,
                                                background = semantic.errorBg
                                            )
                                        }

                                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                            val twoCol = maxWidth >= 560.dp
                                            val districtPlaceholder = "Select District (Gujarat)"
                                            val psEnabled = filter.district.isNotBlank()
                                            val psPlaceholder = when {
                                                !psEnabled -> "Select District first"
                                                selectedDistrictStationCount > 0 ->
                                                    "All $selectedDistrictStationCount stations in ${filter.district}"
                                                else -> "Tap to enter station manually"
                                            }
                                            val psDisplayValue = filter.policeStation.substringBefore(",").trim()

                                            if (twoCol) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    QuerySelectorTriggerField(
                                                        label = "District",
                                                        value = filter.district,
                                                        placeholder = districtPlaceholder,
                                                        leadingIcon = Icons.Filled.LocationOn,
                                                        onClick = { showDistrictPicker = true },
                                                        onClear = {
                                                            filter = filter.copy(district = "", policeStation = "")
                                                        },
                                                        modifier = Modifier.weight(1f),
                                                        testTag = "admin_qb_district"
                                                    )
                                                    QuerySelectorTriggerField(
                                                        label = "Police Station",
                                                        value = psDisplayValue,
                                                        placeholder = psPlaceholder,
                                                        leadingIcon = Icons.Filled.LocalPolice,
                                                        enabled = psEnabled,
                                                        onClick = { showPoliceStationPicker = true },
                                                        onClear = {
                                                            filter = filter.copy(policeStation = "")
                                                        },
                                                        modifier = Modifier.weight(1f),
                                                        testTag = "admin_qb_police_station"
                                                    )
                                                }
                                            } else {
                                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    QuerySelectorTriggerField(
                                                        label = "District",
                                                        value = filter.district,
                                                        placeholder = districtPlaceholder,
                                                        leadingIcon = Icons.Filled.LocationOn,
                                                        onClick = { showDistrictPicker = true },
                                                        onClear = {
                                                            filter = filter.copy(district = "", policeStation = "")
                                                        },
                                                        testTag = "admin_qb_district"
                                                    )
                                                    QuerySelectorTriggerField(
                                                        label = "Police Station",
                                                        value = psDisplayValue,
                                                        placeholder = psPlaceholder,
                                                        leadingIcon = Icons.Filled.LocalPolice,
                                                        enabled = psEnabled,
                                                        onClick = { showPoliceStationPicker = true },
                                                        onClear = {
                                                            filter = filter.copy(policeStation = "")
                                                        },
                                                        testTag = "admin_qb_police_station"
                                                    )
                                                }
                                            }
                                        }

                                        if (filter.district.isNotBlank()) {
                                            Text(
                                                text = if (selectedDistrictStationCount > 0) {
                                                    "Loaded $selectedDistrictStationCount official police stations for ${filter.district} (City, Taluka, Mahila, Cyber & Special)."
                                                } else {
                                                    "Non-Gujarat district selected — tap Police Station to enter a station name manually."
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            // 2. Case Type (Searchable SC/eCourts Catalog)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                CaseTypeSingleSelectDropdown(
                                    label = "Case Type (Optional — All by default)",
                                    selectedValue = filter.caseType,
                                    onSelected = { filter = filter.copy(caseType = it) },
                                    testTag = "admin_qb_case_type"
                                )
                                if (filter.caseType.isNotBlank()) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(
                                            onClick = { filter = filter.copy(caseType = "") },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Clear Case Type")
                                        }
                                    }
                                }
                            }

                            // 3. Status (Pending / Disposal / All)
                            QueryRadioOptionGroup(
                                label = "Status",
                                options = QueryCaseStatus.entries,
                                selected = filter.caseStatus,
                                optionLabel = { it.label },
                                onSelect = { filter = filter.copy(caseStatus = it) },
                                testTagPrefix = "admin_qb_status"
                            )

                            // 4. Purpose & Sub Purpose (Cascading)
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val twoCol = maxWidth >= 560.dp
                                if (twoCol) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        QuerySelectDropdownField(
                                            label = "Purpose",
                                            selectedValue = filter.purpose,
                                            options = AdminQueryBuilder.purposeOptions,
                                            onSelected = { filter = filter.copy(purpose = it, subPurpose = "") },
                                            modifier = Modifier.weight(1f),
                                            testTag = "admin_qb_purpose"
                                        )
                                        QuerySelectDropdownField(
                                            label = "Sub Purpose",
                                            selectedValue = filter.subPurpose,
                                            options = subPurposeOptions,
                                            enabled = filter.purpose.isNotBlank(),
                                            placeholder = if (filter.purpose.isBlank()) "Select Purpose first" else "Select",
                                            onSelected = { filter = filter.copy(subPurpose = it) },
                                            modifier = Modifier.weight(1f),
                                            testTag = "admin_qb_sub_purpose"
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        QuerySelectDropdownField(
                                            label = "Purpose",
                                            selectedValue = filter.purpose,
                                            options = AdminQueryBuilder.purposeOptions,
                                            onSelected = { filter = filter.copy(purpose = it, subPurpose = "") },
                                            testTag = "admin_qb_purpose"
                                        )
                                        QuerySelectDropdownField(
                                            label = "Sub Purpose",
                                            selectedValue = filter.subPurpose,
                                            options = subPurposeOptions,
                                            enabled = filter.purpose.isNotBlank(),
                                            placeholder = if (filter.purpose.isBlank()) "Select Purpose first" else "Select",
                                            onSelected = { filter = filter.copy(subPurpose = it) },
                                            testTag = "admin_qb_sub_purpose"
                                        )
                                    }
                                }
                            }

                            // 5. Court Name & Lower Court Name
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val twoCol = maxWidth >= 560.dp
                                if (twoCol) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        QuerySelectDropdownField(
                                            label = "Court Name",
                                            selectedValue = filter.courtName,
                                            options = courtOptions,
                                            onSelected = { filter = filter.copy(courtName = it) },
                                            modifier = Modifier.weight(1f),
                                            testTag = "admin_qb_court"
                                        )
                                        QuerySelectDropdownField(
                                            label = "Lower Court Name",
                                            selectedValue = filter.lowerCourtName,
                                            options = lowerCourtOptions,
                                            onSelected = { filter = filter.copy(lowerCourtName = it) },
                                            modifier = Modifier.weight(1f),
                                            testTag = "admin_qb_lower_court"
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        QuerySelectDropdownField(
                                            label = "Court Name",
                                            selectedValue = filter.courtName,
                                            options = courtOptions,
                                            onSelected = { filter = filter.copy(courtName = it) },
                                            testTag = "admin_qb_court"
                                        )
                                        QuerySelectDropdownField(
                                            label = "Lower Court Name",
                                            selectedValue = filter.lowerCourtName,
                                            options = lowerCourtOptions,
                                            onSelected = { filter = filter.copy(lowerCourtName = it) },
                                            testTag = "admin_qb_lower_court"
                                        )
                                    }
                                }
                            }

                            // 6. Act
                            QuerySelectDropdownField(
                                label = "Act (BNS / BNSS / BSA / IPC / CPC / etc.)",
                                selectedValue = filter.act,
                                options = AdminQueryBuilder.commonActs,
                                onSelected = { filter = filter.copy(act = it) },
                                dialogTitle = "Select Act / Statute",
                                testTag = "admin_qb_act"
                            )

                            // 7. Advocate Input with Quick-Pick Dialog
                            OutlinedTextField(
                                value = filter.advocateQuery,
                                onValueChange = { filter = filter.copy(advocateQuery = it) },
                                label = { Text("Advocate Name") },
                                placeholder = { Text("Type or pick registered advocate") },
                                singleLine = true,
                                trailingIcon = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (filter.advocateQuery.isNotEmpty()) {
                                            IconButton(onClick = { filter = filter.copy(advocateQuery = "") }) {
                                                Icon(Icons.Filled.Close, contentDescription = "Clear advocate filter")
                                            }
                                        }
                                        if (advocateNames.isNotEmpty()) {
                                            IconButton(
                                                onClick = { showAdvocatePicker = true },
                                                modifier = Modifier.testTag("admin_qb_pick_advocate_btn")
                                            ) {
                                                Icon(Icons.Filled.PersonSearch, contentDescription = "Pick advocate from list")
                                            }
                                        }
                                    }
                                },
                                shape = AppDesignTokens.InputShape,
                                colors = AppDesignTokens.outlinedTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_qb_advocate_input")
                            )

                            // 8. Party Details Checkbox
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clickable(role = Role.Checkbox) {
                                        filter = filter.copy(includePartyDetails = !filter.includePartyDetails)
                                    }
                                    .testTag("admin_qb_party_details_cb"),
                                shape = AppDesignTokens.InputShape,
                                color = if (filter.includePartyDetails) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (filter.includePartyDetails) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else semantic.cardBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = filter.includePartyDetails,
                                        onCheckedChange = null
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Party Details",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Include Petitioner / Client & Respondent / Opp. Party columns in preview, PDF & CSV",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // 9. Delay Reason
                            QuerySelectDropdownField(
                                label = "Delay Reason",
                                selectedValue = filter.delayReason,
                                options = AdminQueryBuilder.delayReasonOptions,
                                onSelected = { filter = filter.copy(delayReason = it) },
                                testTag = "admin_qb_delay_reason"
                            )

                            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.6f))

                            // 10. Date of Filing (proper From / To pickers)
                            QueryDateFilterSection(
                                title = "Date of Filing",
                                operator = filter.filingDateOp,
                                fromIso = filter.filingFromIso,
                                toIso = filter.filingToIso,
                                errorMessage = validation.filingDateError,
                                onOperatorChange = {
                                    filter = filter.copy(
                                        filingDateOp = it,
                                        filingFromIso = if (!it.requiresFrom) "" else filter.filingFromIso,
                                        filingToIso = if (!it.requiresTo) "" else filter.filingToIso
                                    )
                                    validation = validation.copy(filingDateError = null)
                                },
                                onFromIsoChange = {
                                    filter = filter.copy(filingFromIso = it)
                                    validation = validation.copy(filingDateError = null)
                                },
                                onToIsoChange = {
                                    filter = filter.copy(filingToIso = it)
                                    validation = validation.copy(filingDateError = null)
                                },
                                testTagPrefix = "admin_qb_filing_date"
                            )

                            // 11. Date of Registration (proper From / To pickers)
                            QueryDateFilterSection(
                                title = "Date of Registration",
                                helperNote = "Uses agreement signed date (or latest update) when a filing is registered.",
                                operator = filter.registrationDateOp,
                                fromIso = filter.registrationFromIso,
                                toIso = filter.registrationToIso,
                                errorMessage = validation.registrationDateError,
                                onOperatorChange = {
                                    filter = filter.copy(
                                        registrationDateOp = it,
                                        registrationFromIso = if (!it.requiresFrom) "" else filter.registrationFromIso,
                                        registrationToIso = if (!it.requiresTo) "" else filter.registrationToIso
                                    )
                                    validation = validation.copy(registrationDateError = null)
                                },
                                onFromIsoChange = {
                                    filter = filter.copy(registrationFromIso = it)
                                    validation = validation.copy(registrationDateError = null)
                                },
                                onToIsoChange = {
                                    filter = filter.copy(registrationToIso = it)
                                    validation = validation.copy(registrationDateError = null)
                                },
                                testTagPrefix = "admin_qb_reg_date"
                            )

                            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.6f))

                            // 12. Required *Report Title + Quick Presets
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = filter.reportTitle,
                                    onValueChange = {
                                        filter = filter.copy(reportTitle = it)
                                        if (validation.titleError != null && it.isNotBlank()) {
                                            validation = validation.copy(titleError = null)
                                        }
                                    },
                                    label = { Text("*Report Title (Required)") },
                                    placeholder = { Text("e.g., Pending Civil Matters — Dec 2026") },
                                    isError = validation.titleError != null,
                                    supportingText = validation.titleError?.let { err -> { Text(err) } },
                                    singleLine = true,
                                    shape = AppDesignTokens.InputShape,
                                    colors = AppDesignTokens.outlinedTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_qb_report_title_input")
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    titlePresets.forEach { preset ->
                                        AssistChip(
                                            onClick = {
                                                filter = filter.copy(reportTitle = preset)
                                                validation = validation.copy(titleError = null)
                                            },
                                            label = { Text(preset, maxLines = 1) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }

                            // 13. Submit Button
                            Button(
                                onClick = { submitQuery() },
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(AppDesignTokens.ButtonHeight)
                                    .testTag("admin_qb_submit_btn")
                            ) {
                                Text("Submit & Generate Report", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Generated Report Results
            val result = reportResult
            if (result != null) {
                item(key = "qb_result_header") {
                    PremiumSurfaceCard(accentBorder = semantic.gold.copy(alpha = 0.6f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = result.reportTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Generated ${result.generatedAtLabel} • ${result.totalMatches} match(es)",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                PremiumStatusPill(
                                    label = "${result.totalMatches} CASES",
                                    foreground = accentForegroundColor(ReportAccentKind.PRIMARY),
                                    background = accentBackgroundColor(ReportAccentKind.PRIMARY)
                                )
                            }

                            if (result.activeFilterChips.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    result.activeFilterChips.forEach { chip ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = chip,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // KPI Summary Strip
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QueryKpiTile("Pending", "${result.pendingCount}", ReportAccentKind.WARNING, Modifier.weight(1f))
                                QueryKpiTile("Disposal", "${result.disposedCount}", ReportAccentKind.SUCCESS, Modifier.weight(1f))
                                QueryKpiTile("Civil", "${result.civilCount}", ReportAccentKind.INFO, Modifier.weight(1f))
                                QueryKpiTile("Criminal", "${result.criminalCount}", ReportAccentKind.ERROR, Modifier.weight(1f))
                            }

                            // Export Actions: PDF, CSV, Share Summary
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        ProDocumentPrintEngine.printAdminExecutiveReport(
                                            context = context,
                                            reportTitle = result.reportTitle,
                                            subtitle = "eCourts / CIS Query Builder Report (Platform Matters)",
                                            filterSummary = result.filterSummary,
                                            kpis = listOf(
                                                ReportKpiItem("Total Matches", "${result.totalMatches}", accentPdfHex(ReportAccentKind.PRIMARY)),
                                                ReportKpiItem("Pending", "${result.pendingCount}", accentPdfHex(ReportAccentKind.WARNING)),
                                                ReportKpiItem("Disposal", "${result.disposedCount}", accentPdfHex(ReportAccentKind.SUCCESS)),
                                                ReportKpiItem("Civil / Criminal", "${result.civilCount} / ${result.criminalCount}", accentPdfHex(ReportAccentKind.INFO))
                                            ),
                                            columns = result.columns,
                                            rows = result.tableRows,
                                            generatedByEmail = adminDisplayName.ifBlank { "Super Admin" },
                                            executiveHighlights = listOf(
                                                "Party Details Included" to if (result.includePartyDetails) "Yes" else "No",
                                                "Delayed / Flagged" to "${result.delayedCount}"
                                            ),
                                            onError = onShowMessage
                                        )
                                    },
                                    shape = AppDesignTokens.InputShape,
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .height(48.dp)
                                        .testTag("admin_qb_export_pdf_btn")
                                ) {
                                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("PDF", fontWeight = FontWeight.Bold, maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = {
                                        val csv = AdminQueryBuilder.buildCsvExport(result, adminDisplayName)
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/csv"
                                                putExtra(Intent.EXTRA_SUBJECT, result.reportTitle)
                                                putExtra(Intent.EXTRA_TEXT, csv)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share Query Report CSV"))
                                        }.onFailure { err ->
                                            onShowMessage(err.localizedMessage ?: "Unable to share CSV report.")
                                        }
                                    },
                                    shape = AppDesignTokens.InputShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("admin_qb_export_csv_btn")
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("CSV", fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = {
                                        val text = AdminQueryBuilder.buildShareSummary(result, adminDisplayName)
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, result.reportTitle)
                                                putExtra(Intent.EXTRA_TEXT, text)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share Report Summary"))
                                        }.onFailure { err ->
                                            onShowMessage(err.localizedMessage ?: "Unable to share report summary.")
                                        }
                                    },
                                    shape = AppDesignTokens.InputShape,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("admin_qb_share_text_btn")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share", fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                item(key = "qb_rows_header") {
                    PremiumSectionHeader(
                        title = "Matching Matters (${result.totalMatches})",
                        subtitle = if (result.totalMatches > 25 && !showAllRows) {
                            "Showing top 25 • All ${result.totalMatches} export to PDF & CSV"
                        } else {
                            if (result.includePartyDetails) "Includes Petitioner / Respondent details" else "Toggle Party Details in query to show litigants"
                        },
                        trailing = if (result.totalMatches > 25) {
                            {
                                TextButton(
                                    onClick = { showAllRows = !showAllRows },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (showAllRows) "Top 25" else "Show All", fontWeight = FontWeight.Bold)
                                }
                            }
                        } else null
                    )
                }

                if (visibleRows.isEmpty()) {
                    item(key = "qb_empty") {
                        EmptyStateCard(
                            icon = Icons.Filled.FilterAlt,
                            title = "No matters match this query",
                            subtitle = "Try loosening Status, Court Name, Act, or Date range criteria to see matching platform matters.",
                            actionLabel = "Modify Query",
                            onAction = { formExpanded = true },
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    }
                } else {
                    itemsIndexed(
                        visibleRows,
                        key = { idx, row -> "qb_row_${row.enquiryId.ifBlank { "idx_$idx" }}_${row.filingDateIso}_$idx" }
                    ) { _, row ->
                        QueryResultRowCard(
                            row = row,
                            showPartyDetails = result.includePartyDetails
                        )
                    }
                }
            }
        }
    }

    if (showDistrictPicker) {
        GujaratDistrictPickerDialog(
            selectedDistrict = filter.district,
            extraDistricts = extraDistrictOptions,
            onPicked = { picked ->
                filter = if (picked.equals(filter.district, ignoreCase = true)) {
                    filter.copy(district = picked)
                } else {
                    filter.copy(district = picked, policeStation = "")
                }
                showDistrictPicker = false
            },
            onDismiss = { showDistrictPicker = false }
        )
    }

    if (showPoliceStationPicker && filter.district.isNotBlank()) {
        GujaratDistrictPoliceStationDialog(
            district = filter.district,
            selectedPoliceStation = filter.policeStation,
            onSelected = { station ->
                filter = filter.copy(policeStation = station)
                showPoliceStationPicker = false
            },
            onDismiss = { showPoliceStationPicker = false }
        )
    }

    if (showAdvocatePicker) {
        QueryOptionPickerDialog(
            title = "Select Advocate",
            options = advocateNames,
            selectedValue = filter.advocateQuery,
            allowClear = true,
            onSelected = {
                filter = filter.copy(advocateQuery = it)
                showAdvocatePicker = false
            },
            onDismiss = { showAdvocatePicker = false }
        )
    }
}

@Composable
private fun QueryKpiTile(
    label: String,
    value: String,
    accent: ReportAccentKind,
    modifier: Modifier = Modifier
) {
    val fg = accentForegroundColor(accent)
    val bg = accentBackgroundColor(accent)
    Surface(
        modifier = modifier,
        shape = AppDesignTokens.InputShape,
        color = bg
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = fg,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QueryResultRowCard(
    row: AdminQueryReportRow,
    showPartyDetails: Boolean
) {
    val semantic = MaterialTheme.appColors
    val statusAccent = if (row.statusLabel == "Disposal") ReportAccentKind.SUCCESS else ReportAccentKind.WARNING
    val domainAccent = if (row.domainLabel == "Criminal") ReportAccentKind.ERROR else ReportAccentKind.INFO

    PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                PremiumStatusPill(
                    label = row.statusLabel.uppercase(),
                    foreground = accentForegroundColor(statusAccent),
                    background = accentBackgroundColor(statusAccent)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentBackgroundColor(domainAccent))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = row.domainLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentForegroundColor(domainAccent)
                    )
                }
                Text(
                    text = row.caseType,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.55f))

            QueryDetailLine("Court / Forum", row.courtName)
            if (row.location != "—") QueryDetailLine("District / Location", row.location)
            if (row.cnrNumber != "—") QueryDetailLine("CNR Number", row.cnrNumber, mono = true)
            if (row.sciBadge != "—") QueryDetailLine("SCI Category", row.sciBadge)
            QueryDetailLine("Purpose / Stage", row.purposeLabel)
            QueryDetailLine("Act / Statute", row.actHint)
            QueryDetailLine("Advocate", row.advocateName)
            if (showPartyDetails) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        QueryDetailLine("Petitioner / Client", row.clientName)
                        QueryDetailLine("Respondent / Opp.", row.conflictParty)
                    }
                }
            }
            QueryDetailLine("Filing / Reg. Date", "${row.filingDateIso}  •  ${row.registrationDateIso}", mono = true)
            if (row.nextHearingDateIso != "—") {
                QueryDetailLine("Next Hearing", row.nextHearingDateIso, mono = true)
            }
            if (row.delayReasonTag != "—") {
                QueryDetailLine("Delay Reason", row.delayReasonTag)
            }
        }
    }
}

@Composable
private fun QueryDetailLine(
    label: String,
    value: String,
    mono: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            fontFamily = if (mono) MonoFontFamily else MaterialTheme.typography.labelSmall.fontFamily,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.62f)
        )
    }
}
