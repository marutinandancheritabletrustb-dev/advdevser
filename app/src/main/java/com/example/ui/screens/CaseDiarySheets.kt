package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.CaseDiaryHelper
import com.example.core.EcourtsAndSciFramework
import com.example.data.CaseDiaryEntry
import com.example.data.DiaryCaseStatus
import com.example.data.DiaryHearingRecord
import com.example.data.DiaryOrderLink
import com.example.data.DiarySourceType
import com.example.data.LegalEnquiry
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.CaseTypeSingleSelectDropdown
import com.example.ui.components.LegalReferenceQuickDialog
import com.example.ui.components.StateDistrictDropdownPair
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryIsoDatePickerDialog(
    initialIso: String?,
    onSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val initialMillis = remember(initialIso) {
        CaseDiaryHelper.parseIsoDate(initialIso)
            ?.atStartOfDay(ZoneOffset.UTC)
            ?.toInstant()
            ?.toEpochMilli()
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        val iso = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .format(DateTimeFormatter.ISO_LOCAL_DATE)
                        onSelected(iso)
                    }
                    onDismiss()
                }
            ) { Text("Select Date") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        DatePicker(state = pickerState)
    }
}

@Composable
fun ImportAppMatterDialog(
    enquiries: List<LegalEnquiry>,
    alreadyLinkedIds: Set<String>,
    onPick: (LegalEnquiry) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 460.dp)
                .heightIn(max = 600.dp)
                .testTag("import_app_matter_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = semantic.cardSurface,
            border = BorderStroke(1.dp, semantic.goldBorder.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Import App Matter",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pre-fill parties, court, case type & CNR from an assigned brief",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close import dialog")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (enquiries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No active app matters available to import.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 420.dp)
                    ) {
                        items(enquiries, key = { it.id }, contentType = { "import_matter" }) { enq ->
                            val isLinked = enq.id in alreadyLinkedIds
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isLinked) { onPick(enq) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isLinked) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, semantic.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = enq.subject,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${enq.clientName} • ${enq.practiceArea.ifBlank { "General" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!enq.cnrNumber.isNullOrBlank()) {
                                            Text(
                                                text = "CNR: ${enq.cnrNumber}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = MonoFontFamily,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isLinked) "Linked" else "Import",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isLinked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiaryCaseEditorDialog(
    initialEntry: CaseDiaryEntry,
    availableEnquiries: List<LegalEnquiry>,
    alreadyLinkedIds: Set<String>,
    defaultState: String,
    defaultDistrict: String,
    onSave: (CaseDiaryEntry, syncToClient: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var linkedEnquiryId by remember { mutableStateOf(initialEntry.linkedEnquiryId) }
    var sourceType by remember { mutableStateOf(initialEntry.sourceType) }
    var caseTitle by remember { mutableStateOf(initialEntry.caseTitle) }
    var petitioner by remember { mutableStateOf(initialEntry.petitioner) }
    var respondent by remember { mutableStateOf(initialEntry.respondent) }
    var clientContactName by remember { mutableStateOf(initialEntry.clientContactName.orEmpty()) }
    var clientContactPhone by remember { mutableStateOf(initialEntry.clientContactPhone.orEmpty()) }
    var cnrInput by remember { mutableStateOf(initialEntry.cnrNumber.orEmpty()) }
    var practiceArea by remember { mutableStateOf(initialEntry.practiceArea) }
    var filingNo by remember { mutableStateOf(initialEntry.filingNumber.orEmpty()) }
    var filingYear by remember { mutableStateOf(initialEntry.filingYear.orEmpty()) }
    var regNo by remember { mutableStateOf(initialEntry.registrationNumber.orEmpty()) }
    var regYear by remember { mutableStateOf(initialEntry.registrationYear.orEmpty()) }
    var stateName by remember { mutableStateOf(initialEntry.state.ifBlank { defaultState.ifBlank { "Gujarat" } }) }
    var districtName by remember { mutableStateOf(initialEntry.district.ifBlank { defaultDistrict }) }
    var courtComplex by remember { mutableStateOf(initialEntry.courtComplex) }
    var courtHall by remember { mutableStateOf(initialEntry.courtHall.orEmpty()) }
    var judgeName by remember { mutableStateOf(initialEntry.judgeName.orEmpty()) }
    var itemNo by remember { mutableStateOf(initialEntry.itemNumber.orEmpty()) }
    var subordinateCourt by remember { mutableStateOf(initialEntry.subordinateCourt.orEmpty()) }
    var iaStatus by remember { mutableStateOf(initialEntry.iaStatus.orEmpty()) }
    var sciCode by remember { mutableStateOf(initialEntry.sciCategoryCode.orEmpty()) }
    var pilMatter by remember { mutableStateOf(initialEntry.pilMatter) }
    var policeStation by remember { mutableStateOf(initialEntry.policeStation.orEmpty()) }
    var firNumber by remember { mutableStateOf(initialEntry.firNumber.orEmpty()) }
    var firYear by remember { mutableStateOf(initialEntry.firYear.orEmpty()) }
    var actsAndSections by remember { mutableStateOf(initialEntry.actsAndSections.orEmpty()) }
    var caseStatus by remember { mutableStateOf(initialEntry.caseStatus) }
    var caseStage by remember { mutableStateOf(initialEntry.caseStage.ifBlank { CaseDiaryHelper.commonCaseStages.first() }) }
    var nextDate by remember { mutableStateOf(initialEntry.nextHearingDate.orEmpty()) }
    var nextTime by remember { mutableStateOf(initialEntry.nextHearingTime.orEmpty()) }
    var nextPurpose by remember { mutableStateOf(initialEntry.nextPurpose.orEmpty()) }
    var privateNotes by remember { mutableStateOf(initialEntry.privateNotes.orEmpty()) }
    var syncNextDateToClient by remember { mutableStateOf(!initialEntry.linkedEnquiryId.isNullOrBlank()) }
    var formError by remember { mutableStateOf<String?>(null) }

    var showImportDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showRefDialog by remember { mutableStateOf(false) }

    val parsedCnr = remember(cnrInput) {
        cnrInput.trim().takeIf { it.isNotBlank() }?.let { EcourtsAndSciFramework.parseCnr(it) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 520.dp)
                .heightIn(max = 740.dp)
                .imePadding()
                .testTag("diary_case_editor_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = semantic.cardSurface,
            border = BorderStroke(1.dp, semantic.goldBorder.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(semantic.heroStart, semantic.heroEnd)))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(semantic.gold.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Gavel,
                            contentDescription = null,
                            tint = semantic.goldBright,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (initialEntry.id.isBlank()) "Add Case to Diary" else "Edit Case Details",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onHero
                        )
                        Text(
                            text = "eCourts India & High Court structured entry",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.onHeroMuted
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close editor", tint = semantic.onHero)
                    }
                }

                // Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (initialEntry.id.isBlank() && availableEnquiries.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showImportDialog = true },
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.goldBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("diary_import_matter_button")
                        ) {
                            Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (linkedEnquiryId.isNullOrBlank()) "Import from Assigned App Matter" else "Linked to App Matter (Change)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Case Title & Parties
                    OutlinedTextField(
                        value = caseTitle,
                        onValueChange = {
                            caseTitle = it
                            formError = null
                        },
                        label = { Text("Case Title * (Petitioner vs Respondent)") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("diary_case_title_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = petitioner,
                            onValueChange = { petitioner = it },
                            label = { Text("Petitioner") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = respondent,
                            onValueChange = { respondent = it },
                            label = { Text("Respondent") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // CNR with live validation
                    OutlinedTextField(
                        value = cnrInput,
                        onValueChange = { cnrInput = it.uppercase().take(18) },
                        label = { Text("16-Digit eCourts CNR (optional)") },
                        placeholder = { Text("e.g. GJHC240012342025") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("diary_cnr_input")
                    )
                    if (parsedCnr != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (parsedCnr.isValid) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = if (parsedCnr.isValid) semantic.success else semantic.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = parsedCnr.summaryLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (parsedCnr.isValid) semantic.success else semantic.error
                            )
                        }
                    }

                    // Case Type Picker
                    CaseTypeSingleSelectDropdown(
                        label = "Case Type / Practice Area",
                        selectedValue = practiceArea,
                        onSelected = { practiceArea = it },
                        testTag = "diary_case_type_picker"
                    )

                    // Filing No & Reg No
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = filingNo,
                            onValueChange = { filingNo = it },
                            label = { Text("Filing No.") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(0.65f)
                        )
                        OutlinedTextField(
                            value = filingYear,
                            onValueChange = { filingYear = it.filter(Char::isDigit).take(4) },
                            label = { Text("Year") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(0.35f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = regNo,
                            onValueChange = { regNo = it },
                            label = { Text("Reg. / Case No.") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(0.65f)
                        )
                        OutlinedTextField(
                            value = regYear,
                            onValueChange = { regYear = it.filter(Char::isDigit).take(4) },
                            label = { Text("Year") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(0.35f)
                        )
                    }

                    // State & District cascading picker
                    StateDistrictDropdownPair(
                        selectedState = stateName,
                        selectedDistrict = districtName,
                        onStateChanged = {
                            stateName = it
                            districtName = ""
                        },
                        onDistrictChanged = { districtObj -> districtName = districtObj.district }
                    )

                    // Court Complex / Hall / Judge / Item No
                    OutlinedTextField(
                        value = courtComplex,
                        onValueChange = { courtComplex = it },
                        label = { Text("Court Complex / Bench") },
                        placeholder = { Text("e.g. Surat District & Sessions Court") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = courtHall,
                            onValueChange = { courtHall = it },
                            label = { Text("Court Hall / Room") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(0.55f)
                        )
                        OutlinedTextField(
                            value = itemNo,
                            onValueChange = { itemNo = it },
                            label = { Text("Item No.") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(0.45f)
                        )
                    }
                    OutlinedTextField(
                        value = judgeName,
                        onValueChange = { judgeName = it },
                        label = { Text("Hon'ble Judge / Magistrate") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Status & Stage
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DiaryCaseStatus.entries.forEach { st ->
                            FilterChip(
                                selected = caseStatus == st.wire,
                                onClick = { caseStatus = st.wire },
                                label = { Text(st.label, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = caseStage,
                        onValueChange = { caseStage = it },
                        label = { Text("Stage of Case") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CaseDiaryHelper.commonCaseStages.take(6)) { st ->
                            FilterChip(
                                selected = caseStage.equals(st, ignoreCase = true),
                                onClick = { caseStage = st },
                                label = { Text(st, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    // Next Hearing Date + quick presets
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = nextDate,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Next Hearing Date") },
                            placeholder = { Text("Tap calendar") },
                            trailingIcon = {
                                IconButton(onClick = { showDatePicker = true }) {
                                    Icon(Icons.Filled.CalendarMonth, contentDescription = "Pick next hearing date")
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier
                                .weight(0.62f)
                                .clickable { showDatePicker = true }
                        )
                        OutlinedTextField(
                            value = nextTime,
                            onValueChange = { nextTime = it },
                            label = { Text("Time") },
                            placeholder = { Text("10:30 AM") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(0.38f)
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Today" to 0L, "Tomorrow" to 1L, "+7d" to 7L, "+14d" to 14L, "+30d" to 30L).forEach { (lbl, days) ->
                            FilterChip(
                                selected = false,
                                onClick = { nextDate = CaseDiaryHelper.plusDaysIso(null, days) },
                                label = { Text(lbl) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = nextPurpose,
                        onValueChange = { nextPurpose = it },
                        label = { Text("Next Purpose / Business") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider(color = semantic.cardBorder)

                    // Criminal / FIR / Acts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "FIR, Acts & Subordinate Court",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = { showRefDialog = true },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("BNS / SC Ref", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedTextField(
                        value = policeStation,
                        onValueChange = { policeStation = it },
                        label = { Text("Police Station (if criminal)") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = firNumber,
                            onValueChange = { firNumber = it },
                            label = { Text("FIR No.") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(0.65f)
                        )
                        OutlinedTextField(
                            value = firYear,
                            onValueChange = { firYear = it.filter(Char::isDigit).take(4) },
                            label = { Text("Year") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(0.35f)
                        )
                    }
                    OutlinedTextField(
                        value = actsAndSections,
                        onValueChange = { actsAndSections = it },
                        label = { Text("Acts & Sections (e.g. 482 BNSS, Sec. 138 NI Act)") },
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subordinateCourt,
                        onValueChange = { subordinateCourt = it },
                        label = { Text("Subordinate Court / Lower Case No.") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = iaStatus,
                        onValueChange = { iaStatus = it },
                        label = { Text("IA / Misc. Application Status") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Private Contact & Notes
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = clientContactName,
                            onValueChange = { clientContactName = it },
                            label = { Text("Client Name") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = clientContactPhone,
                            onValueChange = { clientContactPhone = it },
                            label = { Text("Phone") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mark as PIL", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text("Adds SC 2025 'P' suffix tag", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = pilMatter, onCheckedChange = { pilMatter = it })
                    }

                    if (!linkedEnquiryId.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Share next hearing date with client", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text("Private notes & history stay hidden", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = syncNextDateToClient, onCheckedChange = { syncNextDateToClient = it })
                        }
                    }

                    OutlinedTextField(
                        value = privateNotes,
                        onValueChange = { privateNotes = it },
                        label = { Text("Private Chamber Notes (Advocate only)") },
                        minLines = 2,
                        maxLines = 5,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (formError != null) {
                        Text(
                            text = formError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.error
                        )
                    }
                }

                // Footer
                HorizontalDivider(color = semantic.cardBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier
                            .weight(0.4f)
                            .height(48.dp)
                    ) { Text("Cancel") }
                    Button(
                        onClick = {
                            val cleanTitle = caseTitle.trim()
                            if (cleanTitle.length < 2) {
                                formError = "Enter a case title (at least 2 characters)."
                                return@Button
                            }
                            if (cnrInput.isNotBlank() && parsedCnr?.isValid == false) {
                                formError = parsedCnr.errorMessage ?: "Invalid 16-character CNR number."
                                return@Button
                            }
                            val saved = initialEntry.copy(
                                linkedEnquiryId = linkedEnquiryId,
                                sourceType = if (!linkedEnquiryId.isNullOrBlank()) DiarySourceType.APP_MATTER.wire else sourceType,
                                caseTitle = cleanTitle,
                                petitioner = petitioner.trim(),
                                respondent = respondent.trim(),
                                clientContactName = clientContactName.trim().ifBlank { null },
                                clientContactPhone = clientContactPhone.trim().ifBlank { null },
                                cnrNumber = parsedCnr?.rawNormalized?.takeIf { parsedCnr.isValid },
                                practiceArea = practiceArea.trim(),
                                filingNumber = filingNo.trim().ifBlank { null },
                                filingYear = filingYear.trim().ifBlank { null },
                                registrationNumber = regNo.trim().ifBlank { null },
                                registrationYear = regYear.trim().ifBlank { null },
                                state = stateName.trim(),
                                district = districtName.trim(),
                                courtComplex = courtComplex.trim(),
                                courtHall = courtHall.trim().ifBlank { null },
                                judgeName = judgeName.trim().ifBlank { null },
                                itemNumber = itemNo.trim().ifBlank { null },
                                subordinateCourt = subordinateCourt.trim().ifBlank { null },
                                iaStatus = iaStatus.trim().ifBlank { null },
                                sciCategoryCode = sciCode.trim().uppercase().ifBlank { null },
                                pilMatter = pilMatter,
                                policeStation = policeStation.trim().ifBlank { null },
                                firNumber = firNumber.trim().ifBlank { null },
                                firYear = firYear.trim().ifBlank { null },
                                actsAndSections = actsAndSections.trim().ifBlank { null },
                                caseStatus = caseStatus,
                                caseStage = caseStage.trim(),
                                nextHearingDate = nextDate.trim().ifBlank { null },
                                nextHearingTime = nextTime.trim().ifBlank { null },
                                nextPurpose = nextPurpose.trim().ifBlank { null },
                                privateNotes = privateNotes.trim().ifBlank { null }
                            )
                            onSave(saved, syncNextDateToClient)
                        },
                        shape = AppDesignTokens.InputShape,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(0.6f)
                            .height(48.dp)
                            .testTag("diary_case_save_button")
                    ) {
                        Text("Save Case", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        DiaryIsoDatePickerDialog(
            initialIso = nextDate,
            onSelected = { nextDate = it },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showImportDialog) {
        ImportAppMatterDialog(
            enquiries = availableEnquiries,
            alreadyLinkedIds = alreadyLinkedIds,
            onPick = { enq ->
                linkedEnquiryId = enq.id
                sourceType = DiarySourceType.APP_MATTER.wire
                syncNextDateToClient = true
                if (caseTitle.isBlank()) caseTitle = enq.subject
                if (clientContactName.isBlank()) clientContactName = enq.clientName
                if (petitioner.isBlank()) petitioner = enq.clientName
                if (practiceArea.isBlank()) practiceArea = enq.practiceArea
                if (!enq.cnrNumber.isNullOrBlank()) cnrInput = enq.cnrNumber
                if (!enq.courtName.isNullOrBlank()) courtComplex = enq.courtName
                if (enq.state.isNotBlank()) stateName = enq.state
                if (enq.district.isNotBlank()) districtName = enq.district
                if (!enq.sciCategoryCode.isNullOrBlank()) sciCode = enq.sciCategoryCode
                pilMatter = enq.isPil == true
                if (!enq.nextHearingDate.isNullOrBlank()) nextDate = enq.nextHearingDate
                if (!enq.nextHearingStage.isNullOrBlank()) caseStage = enq.nextHearingStage
                if (!enq.nextHearingItemNo.isNullOrBlank()) itemNo = enq.nextHearingItemNo
                showImportDialog = false
            },
            onDismiss = { showImportDialog = false }
        )
    }

    if (showRefDialog) {
        LegalReferenceQuickDialog(onDismiss = { showRefDialog = false })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogHearingDialog(
    entry: CaseDiaryEntry,
    onLog: (
        record: DiaryHearingRecord,
        nextStage: String,
        nextDate: String?,
        nextPurpose: String?,
        nextItemNo: String?,
        markDisposed: Boolean,
        syncToClient: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var hearingDate by remember { mutableStateOf(entry.nextHearingDate?.takeIf { it.isNotBlank() } ?: CaseDiaryHelper.todayIso()) }
    var businessOnDate by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf(entry.caseStage.ifBlank { CaseDiaryHelper.commonCaseStages.first() }) }
    var courtHall by remember { mutableStateOf(entry.courtHall.orEmpty()) }
    var judgeName by remember { mutableStateOf(entry.judgeName.orEmpty()) }
    var itemNo by remember { mutableStateOf(entry.itemNumber.orEmpty()) }
    var orderUrl by remember { mutableStateOf("") }
    var nextDate by remember { mutableStateOf(CaseDiaryHelper.plusDaysIso(hearingDate, 14L)) }
    var nextPurpose by remember { mutableStateOf("") }
    var markDisposed by remember { mutableStateOf(false) }
    var syncToClient by remember { mutableStateOf(!entry.linkedEnquiryId.isNullOrBlank()) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var pickerTarget by remember { mutableStateOf<String?>(null) } // "HEARING" | "NEXT"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 480.dp)
                .heightIn(max = 700.dp)
                .imePadding()
                .testTag("log_hearing_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = semantic.cardSurface,
            border = BorderStroke(1.dp, semantic.goldBorder.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Log Hearing & Business", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(entry.caseTitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                }
                HorizontalDivider(color = semantic.cardBorder)
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = hearingDate,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Hearing Date *") },
                        trailingIcon = {
                            IconButton(onClick = { pickerTarget = "HEARING" }) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = "Pick hearing date")
                            }
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().clickable { pickerTarget = "HEARING" }
                    )
                    OutlinedTextField(
                        value = businessOnDate,
                        onValueChange = {
                            businessOnDate = it
                            errorText = null
                        },
                        label = { Text("Business on Date / Outcome *") },
                        placeholder = { Text("e.g. Time granted for affidavit / Evidence recorded") },
                        minLines = 2,
                        maxLines = 4,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("log_hearing_business_input")
                    )
                    OutlinedTextField(
                        value = stage,
                        onValueChange = { stage = it },
                        label = { Text("Stage of Case") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = courtHall,
                            onValueChange = { courtHall = it },
                            label = { Text("Court Hall") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(0.55f)
                        )
                        OutlinedTextField(
                            value = itemNo,
                            onValueChange = { itemNo = it },
                            label = { Text("Item No.") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.weight(0.45f)
                        )
                    }
                    OutlinedTextField(
                        value = judgeName,
                        onValueChange = { judgeName = it },
                        label = { Text("Judge / Bench") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = orderUrl,
                        onValueChange = {
                            orderUrl = it
                            errorText = null
                        },
                        label = { Text("Order / Judgment Link (optional https://)") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Mark Case Disposed", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Switch(checked = markDisposed, onCheckedChange = { markDisposed = it })
                    }

                    if (!markDisposed) {
                        OutlinedTextField(
                            value = nextDate,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Next Hearing Date") },
                            trailingIcon = {
                                IconButton(onClick = { pickerTarget = "NEXT" }) {
                                    Icon(Icons.Filled.CalendarMonth, contentDescription = "Pick next hearing date")
                                }
                            },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.fillMaxWidth().clickable { pickerTarget = "NEXT" }
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Tomorrow" to 1L, "+7d" to 7L, "+14d" to 14L, "+30d" to 30L).forEach { (lbl, days) ->
                                FilterChip(
                                    selected = false,
                                    onClick = { nextDate = CaseDiaryHelper.plusDaysIso(hearingDate, days) },
                                    label = { Text(lbl) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = nextPurpose,
                            onValueChange = { nextPurpose = it },
                            label = { Text("Purpose for Next Date") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (!entry.linkedEnquiryId.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Sync next date to client matter", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text("Client sees only next date & stage", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = syncToClient, onCheckedChange = { syncToClient = it })
                        }
                    }

                    if (errorText != null) {
                        Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = semantic.error)
                    }
                }
                HorizontalDivider(color = semantic.cardBorder)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, shape = AppDesignTokens.InputShape, modifier = Modifier.weight(0.4f).height(48.dp)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (businessOnDate.trim().length < 2) {
                                errorText = "Enter brief business/proceedings summary."
                                return@Button
                            }
                            if (orderUrl.isNotBlank() && !CaseDiaryHelper.isValidOrderUrl(orderUrl)) {
                                errorText = "Order link must start with https:// or http://"
                                return@Button
                            }
                            val rec = DiaryHearingRecord(
                                hearingDate = hearingDate,
                                businessOnDate = businessOnDate.trim(),
                                stage = stage.trim().ifBlank { null },
                                courtHall = courtHall.trim().ifBlank { null },
                                judgeName = judgeName.trim().ifBlank { null },
                                itemNumber = itemNo.trim().ifBlank { null },
                                orderUrl = orderUrl.trim().ifBlank { null },
                                nextDateSet = if (markDisposed) null else nextDate.trim().ifBlank { null }
                            )
                            onLog(rec, stage, nextDate.ifBlank { null }, nextPurpose.ifBlank { null }, itemNo.ifBlank { null }, markDisposed, syncToClient)
                        },
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier
                            .weight(0.6f)
                            .height(48.dp)
                            .testTag("log_hearing_submit_button")
                    ) {
                        Text("Save Hearing", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (pickerTarget != null) {
        DiaryIsoDatePickerDialog(
            initialIso = if (pickerTarget == "HEARING") hearingDate else nextDate,
            onSelected = { picked ->
                if (pickerTarget == "HEARING") hearingDate = picked else nextDate = picked
            },
            onDismiss = { pickerTarget = null }
        )
    }
}

@Composable
fun AddOrderLinkDialog(
    onAdd: (DiaryOrderLink) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var title by remember { mutableStateOf("") }
    var orderDate by remember { mutableStateOf(CaseDiaryHelper.todayIso()) }
    var url by remember { mutableStateOf("https://") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().imePadding(),
            shape = RoundedCornerShape(22.dp),
            color = semantic.cardSurface,
            border = BorderStroke(1.dp, semantic.goldBorder.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Add Order / Judgment Link", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorText = null },
                    label = { Text("Order Title *") },
                    placeholder = { Text("e.g. Interim Stay Order") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = orderDate,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Order Date") },
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = "Pick order date")
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().clickable { showDatePicker = true }
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; errorText = null },
                    label = { Text("PDF / Portal URL (https://) *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = semantic.error)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDismiss, shape = AppDesignTokens.InputShape, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (title.trim().length < 2) {
                                errorText = "Enter an order title."
                                return@Button
                            }
                            if (!CaseDiaryHelper.isValidOrderUrl(url)) {
                                errorText = "URL must start with https:// or http://"
                                return@Button
                            }
                            onAdd(DiaryOrderLink(title.trim(), orderDate, url.trim()))
                        },
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Add Link", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    if (showDatePicker) {
        DiaryIsoDatePickerDialog(
            initialIso = orderDate,
            onSelected = { orderDate = it },
            onDismiss = { showDatePicker = false }
        )
    }
}
