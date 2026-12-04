package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.core.AppPreferences
import com.example.core.IndiaLegalDirectoryData
import com.example.core.LocalAppStrings
import com.example.core.ResolvedLocation
import com.example.data.AdvocateProfile
import com.example.data.EnquiryStatus
import com.example.data.LegalEnquiry
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PlatformComplianceConfig
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.ui.components.AdvocateDirectoryCard
import com.example.ui.components.AdvocateInteractiveMapCanvas
import com.example.ui.components.BciComplianceBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EnquiryStatusStepper
import com.example.ui.components.FileComplaintDialog
import com.example.ui.components.VerificationBadgeChip
import com.example.ui.components.formatDistanceKm
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ErrorCrimsonBg
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenBg
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.viewmodel.AdvocateWithDistance
import com.example.viewmodel.SearchFilters
import com.example.viewmodel.UiState

// ==================== CLIENT HOME SCREEN (GPS NEARBY FIRST) ====================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClientHomeScreen(
    userProfile: UserProfile?,
    location: ResolvedLocation,
    nearbyAdvocatesState: UiState<List<AdvocateWithDistance>>,
    enquiriesState: UiState<List<LegalEnquiry>>,
    complianceConfig: PlatformComplianceConfig,
    isAdmin: Boolean,
    onOpenLocationPicker: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onOpenDiscover: () -> Unit,
    onViewAdvocate: (AdvocateProfile) -> Unit,
    onSubmitEnquiry: (AdvocateProfile) -> Unit,
    onOpenEnquiryWork: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenAdminConsole: () -> Unit,
    onSwitchToAdvocateSetup: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showMapOnHome by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        // Navy Hero Greeting + GPS Location Bar
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(NavyPrimary, NavyDark)))
                        .padding(18.dp)
                ) {
                    Text(
                        text = "${strings.goodGreeting} ${userProfile?.displayName?.split(" ")?.firstOrNull() ?: ""}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenLocationPicker)
                            .testTag("home_location_selector"),
                        color = Color.White.copy(alpha = 0.13f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = "Location",
                                    tint = GoldAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (location.fromGps) "${strings.yourLocation} (GPS)" else strings.yourLocation,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldAccent
                                    )
                                    Text(
                                        text = "${location.city}, ${location.state}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White
                                    )
                                }
                            }
                            Text(
                                text = strings.changeLocation,
                                style = MaterialTheme.typography.labelMedium,
                                color = GoldAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenDiscover)
                            .testTag("home_search_bar"),
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search",
                                tint = NavyPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.searchPlaceholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF5A697D),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // BCI Rule 36 Compliance Banner
        item {
            BciComplianceBanner(notice = complianceConfig.complianceNotice)
        }

        // Legal Service Categories
        item {
            Text(
                text = strings.exploreLegalServices,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IndiaLegalDirectoryData.practiceAreas.take(6).forEach { area ->
                    AssistChip(
                        onClick = { onSelectCategory(area) },
                        label = { Text(area) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Gavel,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                }
            }
        }

        // Quick Workspace Actions (My Enquiries + Payments)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val enqCount = (enquiriesState as? UiState.Success)?.data?.size ?: 0
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenEnquiryWork),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.WorkHistory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("$enqCount", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("My Enquiries", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (complianceConfig.paymentsModuleEnabled) {
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenPayments)
                            .testTag("open_payments_card"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Invoices", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Fees & Disputes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Nearby Advocates Header + List/Map Toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.nearbyAdvocates,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Sorted by real coordinate distance from ${location.city}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = !showMapOnHome,
                        onClick = { showMapOnHome = false },
                        label = { Text(strings.listView) },
                        leadingIcon = { Icon(Icons.Filled.ViewList, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    FilterChip(
                        selected = showMapOnHome,
                        onClick = { showMapOnHome = true },
                        label = { Text(strings.mapView) },
                        leadingIcon = { Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }
        }

        when (nearbyAdvocatesState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        title = "Directory Unavailable",
                        subtitle = nearbyAdvocatesState.message
                    )
                }
            }
            is UiState.Success -> {
                val list = nearbyAdvocatesState.data
                if (list.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No Listed Advocates in Current Filter",
                            subtitle = if (isAdmin) {
                                "No advocate profiles are published in Firestore yet. Open the Super Admin Console to onboard verified advocates, or register as an Advocate."
                            } else {
                                "No listed advocates match your current location radius or filters yet. Try expanding to All India or register your Advocate profile."
                            },
                            actionLabel = if (isAdmin) "Open Admin Console" else "Register as Advocate",
                            onAction = if (isAdmin) onOpenAdminConsole else onSwitchToAdvocateSetup
                        )
                    }
                } else if (showMapOnHome) {
                    item {
                        AdvocateInteractiveMapCanvas(
                            userLocation = location,
                            advocates = list,
                            selectedRadiusKm = null,
                            onViewProfile = onViewAdvocate,
                            onSubmitEnquiry = onSubmitEnquiry
                        )
                    }
                } else {
                    items(list.take(10), key = { it.advocate.id }) { item ->
                        AdvocateDirectoryCard(
                            item = item,
                            onViewProfile = { onViewAdvocate(item.advocate) },
                            onSubmitEnquiry = { onSubmitEnquiry(item.advocate) }
                        )
                    }
                }
            }
        }
    }
}

// ==================== DISCOVER & SEARCH SCREEN (LIST + MAP + FILTERS) ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverAdvocatesScreen(
    location: ResolvedLocation,
    filters: SearchFilters,
    advocatesState: UiState<List<AdvocateWithDistance>>,
    onUpdateFilters: ((SearchFilters) -> SearchFilters) -> Unit,
    onOpenLocationPicker: () -> Unit,
    onViewAdvocate: (AdvocateProfile) -> Unit,
    onSubmitEnquiry: (AdvocateProfile) -> Unit
) {
    val strings = LocalAppStrings.current
    var viewMode by remember { mutableStateOf(0) } // 0 = List, 1 = Map
    var showAdvancedFilters by remember { mutableStateOf(false) }

    val radiusOptions = listOf(null to strings.allIndia, 5 to "5 km", 10 to "10 km", 25 to "25 km", 50 to "50 km")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = filters.query,
                onValueChange = { q -> onUpdateFilters { it.copy(query = q) } },
                placeholder = { Text(strings.searchPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("discover_search_input")
            )
            IconButton(
                onClick = { showAdvancedFilters = !showAdvancedFilters },
                modifier = Modifier.testTag("toggle_advanced_filters")
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = "Filters",
                    tint = if (showAdvancedFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Location pill + List/Map Segmented Switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = onOpenLocationPicker,
                label = { Text("${location.city}, ${location.state}") },
                leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(
                    selected = viewMode == 0,
                    onClick = { viewMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) {
                    Text(strings.listView)
                }
                SegmentedButton(
                    selected = viewMode == 1,
                    onClick = { viewMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) {
                    Text(strings.mapView)
                }
            }
        }

        // Distance Radius Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            radiusOptions.forEach { (km, label) ->
                FilterChip(
                    selected = filters.radiusKm == km,
                    onClick = { onUpdateFilters { it.copy(radiusKm = km) } },
                    label = { Text(label) }
                )
            }
            FilterChip(
                selected = filters.verifiedOnly,
                onClick = { onUpdateFilters { it.copy(verifiedOnly = !it.verifiedOnly) } },
                label = { Text("Verified Only") }
            )
        }

        // Practice Area Horizontal Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filters.practiceArea == null,
                onClick = { onUpdateFilters { it.copy(practiceArea = null) } },
                label = { Text("All Areas") }
            )
            IndiaLegalDirectoryData.practiceAreas.forEach { area ->
                FilterChip(
                    selected = filters.practiceArea == area,
                    onClick = {
                        onUpdateFilters {
                            it.copy(practiceArea = if (it.practiceArea == area) null else area)
                        }
                    },
                    label = { Text(area) }
                )
            }
        }

        if (showAdvancedFilters) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = filters.stateFilter,
                            onValueChange = { v -> onUpdateFilters { it.copy(stateFilter = v) } },
                            label = { Text("State") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = filters.languageFilter,
                            onValueChange = { v -> onUpdateFilters { it.copy(languageFilter = v) } },
                            label = { Text("Language") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = filters.courtFilter,
                        onValueChange = { v -> onUpdateFilters { it.copy(courtFilter = v) } },
                        label = { Text("Court Jurisdiction") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onUpdateFilters { SearchFilters() } }) {
                            Text("Clear Filters")
                        }
                    }
                }
            }
        }

        when (advocatesState) {
            is UiState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> EmptyStateCard(title = "Search Error", subtitle = advocatesState.message)
            is UiState.Success -> {
                val results = advocatesState.data
                if (results.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Search,
                        title = "No matching advocates found",
                        subtitle = "Expand your radius to All India or clear search criteria to view all listed advocates.",
                        actionLabel = "Reset Filters",
                        onAction = { onUpdateFilters { SearchFilters() } }
                    )
                } else if (viewMode == 1) {
                    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                        item {
                            AdvocateInteractiveMapCanvas(
                                userLocation = location,
                                advocates = results,
                                selectedRadiusKm = filters.radiusKm,
                                onViewProfile = onViewAdvocate,
                                onSubmitEnquiry = onSubmitEnquiry
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(results, key = { it.advocate.id }) { item ->
                            AdvocateDirectoryCard(
                                item = item,
                                onViewProfile = { onViewAdvocate(item.advocate) },
                                onSubmitEnquiry = { onSubmitEnquiry(item.advocate) }
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==================== SCREEN 07: ADVOCATE PROFILE DETAIL ====================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdvocateDetailScreen(
    advocate: AdvocateProfile,
    currentUserId: String,
    userLocation: ResolvedLocation,
    onSubmitEnquiry: () -> Unit,
    onReportAdvocate: (category: String, description: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var showReportDialog by remember { mutableStateOf(false) }

    val distanceKm = remember(advocate, userLocation) {
        IndiaLegalDirectoryData.calculateDistanceKm(
            userLocation.latitude,
            userLocation.longitude,
            advocate.latitude,
            advocate.longitude
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Advocate Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val shareText = "${advocate.fullName} | Enrollment: ${advocate.enrollmentNumber} | ${advocate.stateBarCouncil} | ${advocate.city}, ${advocate.state} (Hire Advocate Directory)"
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Advocate Profile"))
                        }
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share profile")
                    }
                    IconButton(onClick = { showReportDialog = true }) {
                        Icon(Icons.Filled.Report, contentDescription = "Report profile")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = advocate.fullName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Enrollment No: ${advocate.enrollmentNumber} (Since ${advocate.enrollmentDate})",
                        style = MaterialTheme.typography.bodySmall,
                        color = GoldAccent
                    )
                    Text(
                        text = advocate.stateBarCouncil,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        VerificationBadgeChip(advocate.verificationStatus)
                        Surface(color = Color.White.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "${formatDistanceKm(distanceKm)} from ${userLocation.city}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = strings.verificationBadgeDisclaimer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ProfileSectionCard("Professional Particulars") {
                ProfileRow("Academic Qualifications", advocate.qualifications)
                if (!advocate.professionalQualifications.isNullOrBlank()) {
                    ProfileRow("Professional Qualifications", advocate.professionalQualifications)
                }
                if (!advocate.barAssociation.isNullOrBlank()) {
                    ProfileRow("Bar Association", advocate.barAssociation)
                }
                if (advocate.yearsOfPractice > 0L) {
                    ProfileRow("Years of Practice", "${advocate.yearsOfPractice} years")
                }
                ProfileRow("Availability", "${advocate.availabilityStatus.replace("_", " ")} ${advocate.workingHours?.let { "• $it" } ?: ""}")
                if (!advocate.professionalContact.isNullOrBlank()) {
                    ProfileRow("Official Contact", advocate.professionalContact)
                }
            }

            ProfileSectionCard("Areas of Practice & Jurisdictions") {
                Text("Practice Areas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    advocate.practiceAreas.forEach { area ->
                        AssistChip(onClick = {}, label = { Text(area) })
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                ProfileRow("Courts", advocate.courts.joinToString(", "))
                ProfileRow("Languages", advocate.languages.joinToString(", "))
                if (advocate.workingLocations.isNotEmpty()) {
                    ProfileRow("Working Locations", advocate.workingLocations.joinToString(", "))
                }
            }

            ProfileSectionCard("Office & Chamber Location") {
                ProfileRow("Office Address", advocate.officeAddress)
                if (!advocate.chamberAddress.isNullOrBlank()) {
                    ProfileRow("Chamber Address", advocate.chamberAddress)
                }
                ProfileRow("City / District / State", "${advocate.city}, ${advocate.district}, ${advocate.state} - ${advocate.pinCode}")
                ProfileRow("Office Coordinates", String.format(java.util.Locale.US, "%.4f° N, %.4f° E", advocate.latitude, advocate.longitude))
                ProfileRow("Last Updated", formatTimestamp(advocate.updatedAt ?: advocate.createdAt))
            }

            if (!advocate.bioSummary.isNullOrBlank()) {
                ProfileSectionCard("Permitted Professional Summary") {
                    Text(text = advocate.bioSummary, style = MaterialTheme.typography.bodyMedium)
                }
            }

            val isOwnProfile = advocate.id == currentUserId || advocate.userId == currentUserId
            if (isOwnProfile) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "This is your own Advocate profile. Clients and authorized agents see the Submit Legal Enquiry action here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Button(
                    onClick = onSubmitEnquiry,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("profile_submit_enquiry_button")
                ) {
                    Text(strings.submitEnquiry, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showReportDialog) {
        FileComplaintDialog(
            targetUserId = advocate.userId.ifBlank { advocate.id },
            targetName = advocate.fullName,
            defaultCategory = "SOLICITATION_BCI",
            onSubmit = onReportAdvocate,
            onDismiss = { showReportDialog = false }
        )
    }
}

@Composable
private fun ProfileSectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

// ==================== SCREEN 08: SUBMIT LEGAL ENQUIRY ====================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubmitLegalEnquiryScreen(
    advocate: AdvocateProfile,
    isAgentMode: Boolean,
    defaultState: String,
    defaultDistrict: String,
    onSubmit: (
        subject: String,
        practiceArea: String,
        description: String,
        state: String,
        district: String,
        courtName: String,
        conflictParty: String,
        preferredChannel: String,
        attachmentNames: List<String>,
        onBehalfOfClientName: String?
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var subject by remember { mutableStateOf("") }
    var practiceArea by remember { mutableStateOf(advocate.practiceAreas.firstOrNull() ?: "Civil") }
    var description by remember { mutableStateOf("") }
    var state by remember { mutableStateOf(defaultState.ifBlank { advocate.state }) }
    var district by remember { mutableStateOf(defaultDistrict.ifBlank { advocate.district }) }
    var courtName by remember { mutableStateOf(advocate.courts.firstOrNull() ?: "") }
    var conflictParty by remember { mutableStateOf("") }
    var preferredChannel by remember { mutableStateOf("IN_APP_CHAT") }
    var clientNameForAgent by remember { mutableStateOf("") }
    var consentChecked by remember { mutableStateOf(false) }
    val attachments = remember { mutableStateListOf<String>() }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && attachments.size < 10) {
            attachments.add(resolveDisplayFileName(context, uri))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isAgentMode) "Submit Client Enquiry (Agent)" else "Submit Legal Enquiry") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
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
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Enquiry Recipient", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(advocate.fullName, style = MaterialTheme.typography.titleMedium)
                    Text("${advocate.enrollmentNumber} • ${advocate.city}, ${advocate.state}", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (isAgentMode) {
                OutlinedTextField(
                    value = clientNameForAgent,
                    onValueChange = { clientNameForAgent = it },
                    label = { Text("Authorized Client Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text("Subject of Legal Matter * (min 3 chars)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("enquiry_subject_input")
            )

            Text("Type of Legal Issue", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                IndiaLegalDirectoryData.practiceAreas.forEach { area ->
                    FilterChip(
                        selected = practiceArea == area,
                        onClick = { practiceArea = area },
                        label = { Text(area) }
                    )
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description of Legal Matter * (min 10 chars)") },
                minLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("enquiry_description_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = state,
                    onValueChange = { state = it },
                    label = { Text("State *") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = district,
                    onValueChange = { district = it },
                    label = { Text("District *") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = courtName,
                onValueChange = { courtName = it },
                label = { Text("Relevant Court (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = conflictParty,
                onValueChange = { conflictParty = it },
                label = { Text("Opposing Party Name for Conflict Check (Handled Privately)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Preferred Communication Method", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("IN_APP_CHAT" to "In-App Chat", "OFFICE_VISIT" to "Office Visit", "PHONE_SCHEDULE" to "Call Schedule").forEach { (code, label) ->
                    FilterChip(
                        selected = preferredChannel == code,
                        onClick = { preferredChannel = code },
                        label = { Text(label) }
                    )
                }
            }

            OutlinedButton(
                onClick = { docPicker.launch(arrayOf("application/pdf", "image/*")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.AttachFile, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Attach Supporting Document (${attachments.size}/10)")
            }
            if (attachments.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    attachments.forEach { fileName ->
                        AssistChip(
                            onClick = { attachments.remove(fileName) },
                            label = { Text("$fileName ×", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { consentChecked = !consentChecked },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = consentChecked,
                    onCheckedChange = { consentChecked = it },
                    modifier = Modifier.testTag("enquiry_consent_checkbox")
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "I voluntarily initiate this legal enquiry without solicitation, consent to confidential sharing with this advocate, and acknowledge BCI Rule 36.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val valid = subject.trim().length >= 3 &&
                description.trim().length >= 10 &&
                consentChecked &&
                (!isAgentMode || clientNameForAgent.trim().length >= 2)

            Button(
                onClick = {
                    onSubmit(
                        subject.trim(),
                        practiceArea,
                        description.trim(),
                        state.trim(),
                        district.trim(),
                        courtName.trim(),
                        conflictParty.trim(),
                        preferredChannel,
                        attachments.toList(),
                        if (isAgentMode) clientNameForAgent.trim() else null
                    )
                },
                enabled = valid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_submit_enquiry_button")
            ) {
                Text("Submit Confidential Enquiry", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

// ==================== SCREEN 09 & 11: MY WORK & ENQUIRY TRACKER ====================

@Composable
fun ClientWorkHubScreen(
    enquiriesState: UiState<List<LegalEnquiry>>,
    onOpenChat: (LegalEnquiry) -> Unit,
    onOpenWorkspace: (LegalEnquiry) -> Unit,
    onClientAdvanceStatus: (enquiryId: String, status: EnquiryStatus) -> Unit,
    onOpenPayments: () -> Unit
) {
    var selectedTab by remember { mutableStateOf("ALL") }
    val tabs = listOf("ALL" to "All", "PENDING" to "Pending", "ACTIVE" to "Active", "COMPLETED" to "Completed", "CLOSED" to "Closed")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("My Work & Enquiries", style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = onOpenPayments) {
                Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Payments")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEach { (key, label) ->
                FilterChip(
                    selected = selectedTab == key,
                    onClick = { selectedTab = key },
                    label = { Text(label) }
                )
            }
        }

        when (enquiriesState) {
            is UiState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> EmptyStateCard(title = "Unable to load work hub", subtitle = enquiriesState.message)
            is UiState.Success -> {
                val filtered = enquiriesState.data.filter { enq ->
                    when (selectedTab) {
                        "PENDING" -> enq.status in listOf("SUBMITTED", "UNDER_REVIEW", "MATCHING", "RESPONSE_RECEIVED")
                        "ACTIVE" -> enq.status in listOf("DISCUSSION", "CONFIRMED", "IN_PROGRESS")
                        "COMPLETED" -> enq.status == "COMPLETED"
                        "CLOSED" -> enq.status == "CLOSED"
                        else -> true
                    }
                }
                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.WorkHistory,
                        title = "No enquiries in this tab",
                        subtitle = "Discover nearby advocates and submit a legal enquiry to track progress across all 8 engagement stages."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filtered, key = { it.id }) { enq ->
                            var expanded by remember(enq.id) { mutableStateOf(false) }
                            val st = EnquiryStatus.fromWire(enq.status)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = enq.subject,
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = st.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Advocate: ${enq.advocateName} • ${enq.practiceArea} • ${enq.district}, ${enq.state}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!enq.advocateResponse.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text("Advocate Response", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                Text(enq.advocateResponse, style = MaterialTheme.typography.bodySmall)
                                                if (enq.feeEstimateInr != null && enq.feeEstimateInr > 0L) {
                                                    Text(
                                                        "Estimated Engagement Fee: ₹${enq.feeEstimateInr}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (!enq.milestoneSummary.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Milestone: ${enq.milestoneSummary}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextButton(onClick = { expanded = !expanded }) {
                                        Text(if (expanded) "Hide 8-Stage Tracker" else "Show 8-Stage Enquiry Tracker")
                                    }
                                    if (expanded) {
                                        EnquiryStatusStepper(statusWire = enq.status, modifier = Modifier.padding(vertical = 6.dp))
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Button(
                                        onClick = { onOpenWorkspace(enq) },
                                        modifier = Modifier.fillMaxWidth().testTag("client_open_workspace_${enq.id}")
                                    ) {
                                        Icon(Icons.Filled.WorkHistory, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Open Milestones, Agreement & Escrow")
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = { onOpenChat(enq) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Chat")
                                        }
                                        if (st == EnquiryStatus.RESPONSE_RECEIVED || st == EnquiryStatus.DISCUSSION) {
                                            OutlinedButton(
                                                onClick = { onClientAdvanceStatus(enq.id, EnquiryStatus.CONFIRMED) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Confirm")
                                            }
                                        } else if (!st.terminal()) {
                                            OutlinedButton(
                                                onClick = { onClientAdvanceStatus(enq.id, EnquiryStatus.CLOSED) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Close")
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

// ==================== SCREEN 12: PAYMENTS & INVOICES ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentsAndInvoicesScreen(
    paymentsState: UiState<List<PaymentRecord>>,
    currentUserId: String,
    onClientUpdatePayment: (paymentId: String, status: PaymentStatus, reference: String?, issueNote: String?) -> Unit,
    onAdvocateAcknowledgePayment: (paymentId: String, reference: String?) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var payDialogTarget by remember { mutableStateOf<PaymentRecord?>(null) }
    var advocateAckTarget by remember { mutableStateOf<PaymentRecord?>(null) }
    var disputeDialogTarget by remember { mutableStateOf<PaymentRecord?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Payments, Invoices & Issues") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            BciComplianceBanner(
                notice = "Engagement fee records & invoices are tracked directly between client and advocate. Raise a payment dispute anytime for Super Admin review."
            )
            Spacer(modifier = Modifier.height(12.dp))

            when (paymentsState) {
                is UiState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> EmptyStateCard(title = "Unable to load invoices", subtitle = paymentsState.message)
                is UiState.Success -> {
                    if (paymentsState.data.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Filled.Payments,
                            title = "No Fee Records Yet",
                            subtitle = "When an advocate issues an engagement fee invoice for an active enquiry, it will appear here with receipt & dispute tracking."
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(paymentsState.data, key = { it.id }) { pay ->
                                val st = PaymentStatus.fromWire(pay.status)
                                val (bg, fg) = when (st) {
                                    PaymentStatus.PAID, PaymentStatus.RESOLVED -> VerifiedGreenBg to VerifiedGreen
                                    PaymentStatus.DISPUTED, PaymentStatus.REFUND_REQUESTED -> ErrorCrimsonBg to ErrorCrimson
                                    else -> WarningAmberBg to WarningAmber
                                }
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(pay.invoiceNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
                                                Text(
                                                    text = st.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = fg,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Text("₹${pay.amountInr}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                                        Text(pay.description, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = "Advocate: ${pay.advocateName} • Client: ${pay.clientName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!pay.paymentReference.isNullOrBlank()) {
                                            Text("Receipt Ref: ${pay.paymentReference}", style = MaterialTheme.typography.labelSmall, color = VerifiedGreen)
                                        }
                                        if (!pay.issueNote.isNullOrBlank()) {
                                            Text("Reported Issue: ${pay.issueNote}", style = MaterialTheme.typography.bodySmall, color = ErrorCrimson)
                                        }
                                        if (!pay.adminResolutionNote.isNullOrBlank()) {
                                            Text("Admin Resolution: ${pay.adminResolutionNote}", style = MaterialTheme.typography.bodySmall, color = VerifiedGreen)
                                        }
                                        Text(formatShortDate(pay.updatedAt ?: pay.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                                        if (pay.clientId == currentUserId && st !in listOf(PaymentStatus.REFUNDED, PaymentStatus.RESOLVED)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                                                if (st == PaymentStatus.PENDING) {
                                                    Button(
                                                        onClick = { payDialogTarget = pay },
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text("Record Payment")
                                                    }
                                                }
                                                OutlinedButton(
                                                    onClick = { disputeDialogTarget = pay },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Report Issue")
                                                }
                                            }
                                        } else if (pay.advocateId == currentUserId && st == PaymentStatus.PENDING) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                                                Button(
                                                    onClick = { advocateAckTarget = pay },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("advocate_mark_paid_button")
                                                ) {
                                                    Text("Mark Paid (Received)")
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

    payDialogTarget?.let { pay ->
        var utr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { payDialogTarget = null },
            title = { Text("Record Fee Payment (${pay.invoiceNumber})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Amount: ₹${pay.amountInr}", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = utr,
                        onValueChange = { utr = it },
                        label = { Text("UPI / Bank UTR Reference Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClientUpdatePayment(pay.id, PaymentStatus.PAID, utr.ifBlank { "REC-${System.currentTimeMillis() % 100000}" }, null)
                        payDialogTarget = null
                    }
                ) { Text("Confirm Paid") }
            },
            dismissButton = { TextButton(onClick = { payDialogTarget = null }) { Text("Cancel") } }
        )
    }

    advocateAckTarget?.let { pay ->
        var receiptRef by remember { mutableStateOf(pay.paymentReference ?: "") }
        AlertDialog(
            onDismissRequest = { advocateAckTarget = null },
            title = { Text("Confirm Fee Receipt (${pay.invoiceNumber})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Amount: ₹${pay.amountInr}", fontWeight = FontWeight.Bold)
                    Text(
                        "Confirm that you have received this engagement fee from ${pay.clientName}.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = receiptRef,
                        onValueChange = { receiptRef = it },
                        label = { Text("Receipt / Bank Reference (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdvocateAcknowledgePayment(
                            pay.id,
                            receiptRef.trim().ifBlank { "ADV-REC-${System.currentTimeMillis() % 100000}" }
                        )
                        advocateAckTarget = null
                    }
                ) { Text("Mark Paid") }
            },
            dismissButton = { TextButton(onClick = { advocateAckTarget = null }) { Text("Cancel") } }
        )
    }

    disputeDialogTarget?.let { pay ->
        var note by remember { mutableStateOf("") }
        var requestRefund by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { disputeDialogTarget = null },
            title = { Text("Report Payment Issue (${pay.invoiceNumber})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This issue will be flagged immediately in the Super Admin Payment Issues Console.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Describe payment discrepancy or issue *") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = requestRefund, onCheckedChange = { requestRefund = it })
                        Text("Request refund review", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (note.trim().length >= 5) {
                            onClientUpdatePayment(
                                pay.id,
                                if (requestRefund) PaymentStatus.REFUND_REQUESTED else PaymentStatus.DISPUTED,
                                null,
                                note.trim()
                            )
                            disputeDialogTarget = null
                        }
                    },
                    enabled = note.trim().length >= 5
                ) { Text("Escalate to Admin") }
            },
            dismissButton = { TextButton(onClick = { disputeDialogTarget = null }) { Text("Cancel") } }
        )
    }
}

// ==================== SCREEN 14: PROFILE, SETTINGS, LANGUAGE & DPDP ====================

@Composable
fun ProfileAndSettingsScreen(
    userProfile: UserProfile?,
    preferences: AppPreferences,
    isAdmin: Boolean,
    onUpdateProfile: (name: String, phone: String, city: String, state: String) -> Unit,
    onSwitchRole: (UserRole) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onOpenLocationPicker: () -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onOpenAdminConsole: () -> Unit,
    onFilePlatformComplaint: (category: String, description: String) -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember(userProfile?.displayName) { mutableStateOf(userProfile?.displayName ?: "") }
    var phone by remember(userProfile?.phone) { mutableStateOf(userProfile?.phone ?: "") }
    var city by remember(userProfile?.city) { mutableStateOf(userProfile?.city ?: "Surat") }
    var state by remember(userProfile?.state) { mutableStateOf(userProfile?.state ?: "Gujarat") }
    var showComplaintDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(strings.settings, style = MaterialTheme.typography.headlineSmall)

        if (isAdmin) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAdminConsole)
                    .testTag("settings_open_admin_console"),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Super Admin Console", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            "Manage all users, advocate verifications, escrow arbitration, complaints & security audit logs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = GoldAccent
                        )
                    }
                    Text("OPEN", color = GoldAccent, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Security & Privacy Vault Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenSecurityCenter)
                .testTag("settings_open_security_vault"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.2.dp, GoldAccent)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Security & Privacy Vault", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Biometric / PIN App Lock, Screenshot Shield (FLAG_SECURE), Payment Confirmation PIN & SHA-256 Ledger.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("MANAGE", color = GoldAccent, fontWeight = FontWeight.Bold)
            }
        }

        // Workspace Role Switcher (Client / Advocate / Agent)
        ProfileSectionCard("Active Workspace Role") {
            Text(
                text = "Current role: ${userProfile?.role ?: "CLIENT"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UserRole.entries.forEach { role ->
                    FilterChip(
                        selected = userProfile?.role == role.wireValue,
                        onClick = { onSwitchRole(role) },
                        label = { Text(role.name) }
                    )
                }
            }
        }

        // Personal Details
        ProfileSectionCard("Personal Details & Privacy") {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Full Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Mobile Number") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = state, onValueChange = { state = it }, label = { Text("State") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = { onUpdateProfile(name, phone, city, state) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Profile Changes")
            }
        }

        // Language & Theme
        ProfileSectionCard("Language & Appearance") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("EN" to "English", "GU" to "ગુજરાતી", "HI" to "हिन्दी").forEach { (code, label) ->
                    FilterChip(
                        selected = preferences.languageCode == code,
                        onClick = { onSelectLanguage(code) },
                        label = { Text(label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.DarkMode, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Dark Mode", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(checked = preferences.darkThemeEnabled, onCheckedChange = onToggleDarkTheme)
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(onClick = onOpenLocationPicker, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.LocationOn, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Manage GPS / Manual Location")
            }
        }

        // Help, Complaints & DPDP Account Controls
        ProfileSectionCard("Support, Safety & DPDP Data Rights") {
            OutlinedButton(
                onClick = { showComplaintDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Notifications, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Report Payment or Platform Issue")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sign_out_button")
            ) {
                Text(strings.signOut)
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = { showDeleteDialog = true },
                colors = ButtonDefaults.textButtonColors(contentColor = ErrorCrimson),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.DeleteForever, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete Account Data (DPDP Act)")
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showComplaintDialog) {
        FileComplaintDialog(
            targetUserId = "platform",
            targetName = "Hire Advocate Support",
            defaultCategory = "PAYMENT_ISSUE",
            onSubmit = onFilePlatformComplaint,
            onDismiss = { showComplaintDialog = false }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Your Account Profile?") },
            text = { Text("This deletes your personal profile data under India DPDP Act rights and signs you out.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson)
                ) { Text("Delete & Sign Out") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}
