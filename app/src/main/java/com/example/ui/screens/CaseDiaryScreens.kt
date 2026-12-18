package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CaseDiaryHelper
import com.example.core.DiaryFilterBucket
import com.example.core.EcourtsAndSciFramework
import com.example.data.CaseDiaryEntry
import com.example.data.DiaryCaseStatus
import com.example.data.DiaryHearingRecord
import com.example.data.DiarySourceType
import com.example.data.LegalEnquiry
import com.example.ui.components.AppDesignTokens
import com.example.viewmodel.UiState
import com.example.ui.components.LegalReferenceQuickDialog
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaseDiaryListScreen(
    diaryState: UiState<List<CaseDiaryEntry>>,
    enquiries: List<LegalEnquiry>,
    initialBucket: DiaryFilterBucket = DiaryFilterBucket.TODAY,
    defaultState: String = "Gujarat",
    defaultDistrict: String = "",
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onSaveEntry: (CaseDiaryEntry, syncToClient: Boolean, onSaved: (String) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors

    var activeBucket by remember(initialBucket) { mutableStateOf(initialBucket) }
    var searchInput by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var showRefDialog by remember { mutableStateOf(false) }

    // 200ms debounce so typing stays butter-smooth even with large diaries
    LaunchedEffect(searchInput) {
        delay(200)
        debouncedQuery = searchInput
    }

    val allEntries = (diaryState as? UiState.Success)?.data.orEmpty()
    val counts by remember(allEntries) {
        derivedStateOf { CaseDiaryHelper.computeCounts(allEntries) }
    }
    val visibleEntries by remember(allEntries, activeBucket, debouncedQuery) {
        derivedStateOf { CaseDiaryHelper.filterAndSort(allEntries, activeBucket, debouncedQuery) }
    }
    val groupedCauseList by remember(visibleEntries, activeBucket) {
        derivedStateOf {
            if (activeBucket == DiaryFilterBucket.TODAY || activeBucket == DiaryFilterBucket.TOMORROW) {
                CaseDiaryHelper.groupCauseListByCourt(visibleEntries)
            } else {
                emptyMap()
            }
        }
    }
    val alreadyLinkedIds by remember(allEntries) {
        derivedStateOf { allEntries.mapNotNull { it.linkedEnquiryId }.toSet() }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Case Diary & Cause List",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "eCourts daily board • ${counts.allActive} active cases",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("case_diary_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showRefDialog = true },
                        modifier = Modifier.testTag("case_diary_bns_ref_button")
                    ) {
                        Icon(Icons.Filled.MenuBook, contentDescription = "BNS / SC 2025 Reference")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = semantic.cardSurface)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showEditor = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("case_diary_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Case to Diary")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = AppDesignTokens.MaxContentWidth)
            ) {
                // Search Bar
                OutlinedTextField(
                    value = searchInput,
                    onValueChange = { searchInput = it },
                    placeholder = { Text("Search party, CNR, case no, FIR, hall, act...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchInput.isNotEmpty()) {
                            IconButton(onClick = { searchInput = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("case_diary_search_input")
                )

                // Bucket Filter Pills
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DiaryFilterBucket.entries, key = { it.name }) { bucket ->
                        val count = when (bucket) {
                            DiaryFilterBucket.TODAY -> counts.today
                            DiaryFilterBucket.TOMORROW -> counts.tomorrow
                            DiaryFilterBucket.UPCOMING -> counts.upcoming
                            DiaryFilterBucket.OVERDUE -> counts.overdue
                            DiaryFilterBucket.ALL -> counts.allActive
                            DiaryFilterBucket.DISPOSED -> counts.disposed
                        }
                        val active = activeBucket == bucket
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { activeBucket = bucket }
                                .testTag("diary_bucket_${bucket.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else semantic.cardSurface,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    active -> semantic.gold
                                    bucket == DiaryFilterBucket.OVERDUE && count > 0 -> semantic.error.copy(alpha = 0.6f)
                                    else -> semantic.cardBorder
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = bucket.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        active -> semantic.goldBright
                                        bucket == DiaryFilterBucket.OVERDUE && count > 0 -> semantic.error
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                when (diaryState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(diaryState.message, color = semantic.error, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is UiState.Success -> {
                        if (visibleEntries.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Gavel,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Text(
                                        text = if (debouncedQuery.isNotBlank()) "No matching cases found"
                                        else "No hearings in ${activeBucket.label}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Track your High Court, District Court & private briefs with CNR decoding, cause lists, and hearing logs.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = { showEditor = true },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Add First Case", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("case_diary_list"),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (groupedCauseList.isNotEmpty()) {
                                    groupedCauseList.forEach { (courtHeader, courtCases) ->
                                        item(key = "hdr_$courtHeader", contentType = "court_header") {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 6.dp, bottom = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = courtHeader,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "${courtCases.size} item${if (courtCases.size == 1) "" else "s"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        items(courtCases, key = { it.id }, contentType = { "diary_card" }) { entry ->
                                            DiaryCauseListCard(
                                                entry = entry,
                                                onOpen = { onOpenDetail(entry.id) },
                                                onAddCalendar = { CaseDiaryHelper.launchCalendarInsert(context, entry, onShowMessage) },
                                                onShare = { CaseDiaryHelper.launchShareOrWhatsApp(context, entry, true, onShowMessage) }
                                            )
                                        }
                                    }
                                } else {
                                    items(visibleEntries, key = { it.id }, contentType = { "diary_card" }) { entry ->
                                        DiaryCauseListCard(
                                            entry = entry,
                                            onOpen = { onOpenDetail(entry.id) },
                                            onAddCalendar = { CaseDiaryHelper.launchCalendarInsert(context, entry, onShowMessage) },
                                            onShare = { CaseDiaryHelper.launchShareOrWhatsApp(context, entry, true, onShowMessage) }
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

    if (showEditor) {
        DiaryCaseEditorDialog(
            initialEntry = CaseDiaryEntry(),
            availableEnquiries = enquiries,
            alreadyLinkedIds = alreadyLinkedIds,
            defaultState = defaultState,
            defaultDistrict = defaultDistrict,
            onSave = { entry, sync ->
                onSaveEntry(entry, sync) {
                    showEditor = false
                }
            },
            onDismiss = { showEditor = false }
        )
    }

    if (showRefDialog) {
        LegalReferenceQuickDialog(onDismiss = { showRefDialog = false })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiaryCauseListCard(
    entry: CaseDiaryEntry,
    onOpen: () -> Unit,
    onAddCalendar: () -> Unit,
    onShare: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val isDisposed = DiaryCaseStatus.fromWire(entry.caseStatus) == DiaryCaseStatus.DISPOSED
    val isAppMatter = DiarySourceType.fromWire(entry.sourceType) == DiarySourceType.APP_MATTER
    val relativeLabel = remember(entry.nextHearingDate, isDisposed) {
        if (isDisposed) "Disposed" else CaseDiaryHelper.relativeDayLabel(entry.nextHearingDate)
    }
    val isOverdue = relativeLabel.contains("overdue", ignoreCase = true)
    val isToday = relativeLabel == "Today"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("diary_case_card_${entry.id}"),
        shape = RoundedCornerShape(16.dp),
        color = semantic.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isOverdue -> semantic.error.copy(alpha = 0.65f)
                isToday -> semantic.goldBorder
                else -> semantic.cardBorder
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!entry.itemNumber.isNullOrBlank()) {
                        Surface(color = semantic.goldBg, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "Item #${entry.itemNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onGoldBg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        color = if (isAppMatter) semantic.infoBg else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isAppMatter) "App Matter" else "External",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isAppMatter) semantic.info else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (entry.pilMatter) {
                        Surface(color = semantic.warningBg, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = "PIL",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.warning,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = when {
                        isDisposed -> semantic.successBg
                        isOverdue -> semantic.errorBg
                        isToday -> semantic.warningBg
                        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = relativeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isDisposed -> semantic.success
                            isOverdue -> semantic.error
                            isToday -> semantic.warning
                            else -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = entry.caseTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val metaParts = remember(entry) {
                listOfNotNull(
                    entry.registrationNumber?.takeIf { it.isNotBlank() }?.let { "Reg. $it${entry.registrationYear?.let { y -> "/$y" }.orEmpty()}" },
                    entry.courtComplex.takeIf { it.isNotBlank() },
                    entry.courtHall?.takeIf { it.isNotBlank() }?.let { "Hall $it" }
                ).joinToString(" • ")
            }
            if (metaParts.isNotBlank()) {
                Text(
                    text = metaParts,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (entry.caseStage.isNotBlank()) {
                        Text(
                            text = entry.caseStage,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!entry.cnrNumber.isNullOrBlank()) {
                        Text(
                            text = entry.cnrNumber,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isDisposed && !entry.nextHearingDate.isNullOrBlank()) {
                        IconButton(onClick = onAddCalendar) {
                            Icon(
                                Icons.Filled.CalendarMonth,
                                contentDescription = "Add hearing to calendar",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = "Share hearing update",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DiaryCaseDetailScreen(
    entry: CaseDiaryEntry,
    availableEnquiries: List<LegalEnquiry>,
    alreadyLinkedIds: Set<String>,
    onBack: () -> Unit,
    onSaveEntry: (CaseDiaryEntry, syncToClient: Boolean) -> Unit,
    onLogHearing: (
        record: DiaryHearingRecord,
        nextStage: String,
        nextDate: String?,
        nextPurpose: String?,
        nextItemNo: String?,
        markDisposed: Boolean,
        syncToClient: Boolean
    ) -> Unit,
    onDelete: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showLogDialog by remember { mutableStateOf(false) }
    var showAddOrderDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showRefDialog by remember { mutableStateOf(false) }

    val parsedCnr = remember(entry.cnrNumber) {
        entry.cnrNumber?.takeIf { it.isNotBlank() }?.let { EcourtsAndSciFramework.parseCnr(it) }
    }
    val isDisposed = DiaryCaseStatus.fromWire(entry.caseStatus) == DiaryCaseStatus.DISPOSED

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = entry.caseTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to diary")
                    }
                },
                actions = {
                    IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("diary_detail_edit_button")) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit case")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("diary_detail_delete_button")) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete case", tint = semantic.error)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = semantic.cardSurface)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showLogDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("diary_log_hearing_fab")
            ) {
                Icon(Icons.Filled.History, contentDescription = "Log Hearing")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = AppDesignTokens.MaxContentWidth)
            ) {
                // Hero Date Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(semantic.heroStart, semantic.heroEnd)))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isDisposed) "CASE DISPOSED" else "NEXT HEARING DATE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.goldBright,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isDisposed) {
                                        CaseDiaryHelper.formatDisplayDate(entry.decisionDate)
                                    } else {
                                        CaseDiaryHelper.formatDisplayDate(entry.nextHearingDate) +
                                            (entry.nextHearingTime?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty())
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onHero
                                )
                            }
                            if (!entry.itemNumber.isNullOrBlank()) {
                                Surface(color = semantic.gold.copy(alpha = 0.25f), shape = RoundedCornerShape(10.dp)) {
                                    Text(
                                        text = "ITEM #${entry.itemNumber}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.goldBright,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { CaseDiaryHelper.launchCalendarInsert(context, entry, onShowMessage) },
                                border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onHero),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Calendar", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { CaseDiaryHelper.launchShareOrWhatsApp(context, entry, true, onShowMessage) },
                                border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.onHero),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                TabRow(selectedTabIndex = selectedTab, containerColor = semantic.cardSurface) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Overview") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("History (${entry.hearingHistory.size})") })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Orders (${entry.orderLinks.size})") })
                }

                when (selectedTab) {
                    0 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            PremiumSurfaceCard(accentBorder = semantic.goldBorder.copy(alpha = 0.6f)) {
                                Text("eCourts Identification", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                DetailMetaRow("CNR Number", entry.cnrNumber ?: "Not added", mono = true)
                                if (parsedCnr?.isValid == true) {
                                    Text(
                                        text = parsedCnr.summaryLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.success,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                                DetailMetaRow("Filing No.", listOfNotNull(entry.filingNumber, entry.filingYear).joinToString("/").ifBlank { "—" }, mono = true)
                                DetailMetaRow("Reg. / Case No.", listOfNotNull(entry.registrationNumber, entry.registrationYear).joinToString("/").ifBlank { "—" }, mono = true)
                                DetailMetaRow("Case Type", entry.practiceArea.ifBlank { "—" })
                                DetailMetaRow("Status", DiaryCaseStatus.fromWire(entry.caseStatus).label)
                                DetailMetaRow("Stage", entry.caseStage.ifBlank { "—" })
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!entry.cnrNumber.isNullOrBlank()) {
                                        OutlinedButton(
                                            onClick = {
                                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cb?.setPrimaryClip(ClipData.newPlainText("CNR", entry.cnrNumber))
                                                onShowMessage("CNR copied. Opening eCourts portal...")
                                                CaseDiaryHelper.openSafeUrl(context, EcourtsAndSciFramework.ECOURTS_SERVICES_URL, onShowMessage)
                                            },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Copy & Check eCourts", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    IconButton(onClick = { showRefDialog = true }) {
                                        Icon(Icons.Filled.MenuBook, contentDescription = "BNS / SC Reference")
                                    }
                                }
                            }
                        }

                        item {
                            PremiumSurfaceCard {
                                Text("Bench & Court Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                DetailMetaRow("Court Complex", entry.courtComplex.ifBlank { "—" })
                                DetailMetaRow("Location", listOf(entry.district, entry.state).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "—" })
                                DetailMetaRow("Court Hall / Room", entry.courtHall ?: "—")
                                DetailMetaRow("Judge / Bench", entry.judgeName ?: "—")
                                DetailMetaRow("Subordinate Court", entry.subordinateCourt ?: "—")
                                DetailMetaRow("IA / Misc. Status", entry.iaStatus ?: "—")
                            }
                        }

                        if (!entry.policeStation.isNullOrBlank() || !entry.firNumber.isNullOrBlank() || !entry.actsAndSections.isNullOrBlank()) {
                            item {
                                PremiumSurfaceCard {
                                    Text("FIR, Acts & Sections", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    DetailMetaRow("Police Station", entry.policeStation ?: "—")
                                    DetailMetaRow("FIR No.", listOfNotNull(entry.firNumber, entry.firYear).joinToString("/").ifBlank { "—" }, mono = true)
                                    DetailMetaRow("Acts & Sections", entry.actsAndSections ?: "—")
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(64.dp)) }
                    }

                    1 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (entry.hearingHistory.isEmpty()) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
                                        Text("No hearings logged yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("Tap the + button to record today's Business on Date and set the next hearing.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        } else {
                            items(entry.hearingHistory.indices.toList()) { idx ->
                                val hr = entry.hearingHistory[idx]
                                PremiumSurfaceCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = CaseDiaryHelper.formatDisplayDate(hr.hearingDate),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (!hr.itemNumber.isNullOrBlank()) {
                                            Text("Item #${hr.itemNumber}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(hr.businessOnDate, style = MaterialTheme.typography.bodyMedium)
                                    val sub = listOfNotNull(hr.stage, hr.courtHall?.let { "Hall $it" }, hr.judgeName).joinToString(" • ")
                                    if (sub.isNotBlank()) {
                                        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (!hr.nextDateSet.isNullOrBlank()) {
                                        Text(
                                            text = "Next date set: ${CaseDiaryHelper.formatDisplayDate(hr.nextDateSet)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = semantic.success
                                        )
                                    }
                                    if (!hr.orderUrl.isNullOrBlank()) {
                                        TextButton(
                                            onClick = { CaseDiaryHelper.openSafeUrl(context, hr.orderUrl, onShowMessage) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Open Order Link")
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(64.dp)) }
                    }

                    2 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            PremiumSurfaceCard {
                                Text("Private Chamber Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = entry.privateNotes?.takeIf { it.isNotBlank() } ?: "No private notes saved yet. Tap Edit above to add case strategy, reminders, or brief notes (visible only to you).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (entry.privateNotes.isNullOrBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Orders & Judgments", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                TextButton(
                                    onClick = { showAddOrderDialog = true },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Link")
                                }
                            }
                        }
                        if (entry.orderLinks.isEmpty()) {
                            item {
                                Text(
                                    text = "Save direct eCourts / High Court PDF order links for quick courtroom access.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(entry.orderLinks.indices.toList()) { idx ->
                                val ol = entry.orderLinks[idx]
                                PremiumSurfaceCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ol.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = CaseDiaryHelper.formatDisplayDate(ol.orderDate),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = MonoFontFamily,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = { CaseDiaryHelper.openSafeUrl(context, ol.url, onShowMessage) }) {
                                                Icon(Icons.Filled.OpenInNew, contentDescription = "Open order", tint = MaterialTheme.colorScheme.primary)
                                            }
                                            IconButton(
                                                onClick = {
                                                    val updatedOrders = entry.orderLinks.filterIndexed { i, _ -> i != idx }
                                                    onSaveEntry(entry.copy(orderLinks = updatedOrders), false)
                                                }
                                            ) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove order link", tint = semantic.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(64.dp)) }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        DiaryCaseEditorDialog(
            initialEntry = entry,
            availableEnquiries = availableEnquiries,
            alreadyLinkedIds = alreadyLinkedIds - setOfNotNull(entry.linkedEnquiryId),
            defaultState = entry.state,
            defaultDistrict = entry.district,
            onSave = { updated, sync ->
                onSaveEntry(updated, sync)
                showEditDialog = false
            },
            onDismiss = { showEditDialog = false }
        )
    }

    if (showLogDialog) {
        LogHearingDialog(
            entry = entry,
            onLog = { rec, nextStage, nextDate, nextPurpose, nextItem, disposed, sync ->
                onLogHearing(rec, nextStage, nextDate, nextPurpose, nextItem, disposed, sync)
                showLogDialog = false
            },
            onDismiss = { showLogDialog = false }
        )
    }

    if (showAddOrderDialog) {
        AddOrderLinkDialog(
            onAdd = { link ->
                val updated = entry.copy(orderLinks = (listOf(link) + entry.orderLinks).take(40))
                onSaveEntry(updated, false)
                showAddOrderDialog = false
            },
            onDismiss = { showAddOrderDialog = false }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Remove Case from Diary?") },
            text = { Text("This deletes '${entry.caseTitle}' and its private hearing log from your Case Diary. Linked client matters will not be deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) { Text("Delete", color = semantic.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showRefDialog) {
        LegalReferenceQuickDialog(onDismiss = { showRefDialog = false })
    }
}

@Composable
private fun DetailMetaRow(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (mono) MonoFontFamily else null,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}
