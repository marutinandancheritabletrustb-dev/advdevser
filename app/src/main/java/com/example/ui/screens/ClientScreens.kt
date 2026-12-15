package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material.icons.outlined.BookmarkBorder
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.core.DocumentAttachmentHelper
import com.example.core.EncodedAttachment
import com.example.core.IndiaLegalDirectoryData
import com.example.core.LocalAppStrings
import com.example.core.ResolvedLocation
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.EnquiryStatus
import com.example.data.LegalEnquiry
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PlatformComplianceConfig
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.ui.components.AdvocateDirectoryCard
import com.example.ui.components.AdvocateInteractiveMapCanvas
import com.example.ui.components.AdvocateRatingSummaryPill
import com.example.ui.components.BciComplianceBanner
import com.example.ui.components.DocumentPreviewDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EnquiryStatusStepper
import com.example.ui.components.FileComplaintDialog
import com.example.ui.components.RateAdvocateDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerificationBadgeChip
import com.example.ui.components.formatDistanceKm
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatTimestamp
import com.example.ui.components.openAdvocateDirectionsInMaps
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ErrorCrimsonBg
import com.example.ui.theme.EscrowEmerald
import com.example.ui.theme.EscrowEmeraldBg
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnGoldContainer
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenBg
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.viewmodel.AdvocateWithDistance
import com.example.viewmodel.SearchFilters
import com.example.viewmodel.UiState
import kotlinx.coroutines.launch
import java.util.Locale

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
    favoriteAdvocateIds: Set<String> = emptySet(),
    reviewsByAdvocate: Map<String, List<AdvocateReview>> = emptyMap(),
    onOpenLocationPicker: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenFavorites: () -> Unit = {},
    onToggleFavorite: (AdvocateProfile) -> Unit = {},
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.goodGreeting} ${userProfile?.displayName?.split(" ")?.firstOrNull() ?: ""}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Trusted Legal Discovery & Protected Escrow",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldAccent
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        UserAvatar(
                            name = userProfile?.displayName ?: "Client",
                            photoUrl = userProfile?.photoUrl,
                            sizeDp = 46,
                            showGoldRing = true
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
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

        // Quick Workspace Actions (My Enquiries + Saved Favorites + Payments)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val enqCount = (enquiriesState as? UiState.Success)?.data?.size ?: 0
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenEnquiryWork),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Icon(Icons.Filled.WorkHistory, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("$enqCount", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Enquiries", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenFavorites)
                        .testTag("home_favorites_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("${favoriteAdvocateIds.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Favorites", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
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
                        Column(modifier = Modifier.padding(12.dp)) {
                            Icon(Icons.Filled.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Escrow", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Invoices", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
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
                            onSubmitEnquiry = onSubmitEnquiry,
                            favoriteIds = favoriteAdvocateIds,
                            onToggleFavorite = onToggleFavorite,
                            reviewsByAdvocate = reviewsByAdvocate,
                            onOpenLocationPicker = onOpenLocationPicker
                        )
                    }
                } else {
                    items(list.take(10), key = { it.advocate.id }) { item ->
                        AdvocateDirectoryCard(
                            item = item,
                            onViewProfile = { onViewAdvocate(item.advocate) },
                            onSubmitEnquiry = { onSubmitEnquiry(item.advocate) },
                            isFavorite = item.advocate.id in favoriteAdvocateIds,
                            onToggleFavorite = { onToggleFavorite(item.advocate) },
                            reviews = reviewsByAdvocate[item.advocate.id].orEmpty()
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
    favoriteAdvocateIds: Set<String> = emptySet(),
    reviewsByAdvocate: Map<String, List<AdvocateReview>> = emptyMap(),
    onUpdateFilters: ((SearchFilters) -> SearchFilters) -> Unit,
    onOpenLocationPicker: () -> Unit,
    onToggleFavorite: (AdvocateProfile) -> Unit = {},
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

        // Distance Radius, Verified & Favorites Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filters.favoritesOnly,
                onClick = { onUpdateFilters { it.copy(favoritesOnly = !it.favoritesOnly) } },
                label = { Text("Favorites (${favoriteAdvocateIds.size})") },
                leadingIcon = {
                    Icon(
                        imageVector = if (filters.favoritesOnly) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = null,
                        tint = if (filters.favoritesOnly) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("filter_favorites_chip")
            )
            FilterChip(
                selected = filters.verifiedOnly,
                onClick = { onUpdateFilters { it.copy(verifiedOnly = !it.verifiedOnly) } },
                label = { Text("Verified Only") }
            )
            radiusOptions.forEach { (km, label) ->
                FilterChip(
                    selected = filters.radiusKm == km,
                    onClick = { onUpdateFilters { it.copy(radiusKm = km) } },
                    label = { Text(label) }
                )
            }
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
                                onSubmitEnquiry = onSubmitEnquiry,
                                favoriteIds = favoriteAdvocateIds,
                                onToggleFavorite = onToggleFavorite,
                                reviewsByAdvocate = reviewsByAdvocate,
                                onRadiusChanged = { km -> onUpdateFilters { it.copy(radiusKm = km) } },
                                onOpenLocationPicker = onOpenLocationPicker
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
                                onSubmitEnquiry = { onSubmitEnquiry(item.advocate) },
                                isFavorite = item.advocate.id in favoriteAdvocateIds,
                                onToggleFavorite = { onToggleFavorite(item.advocate) },
                                reviews = reviewsByAdvocate[item.advocate.id].orEmpty()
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
    isFavorite: Boolean = false,
    reviews: List<AdvocateReview> = emptyList(),
    publicRatingsEnabled: Boolean = false,
    onToggleFavorite: () -> Unit = {},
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
    val avgRating = remember(reviews) {
        if (reviews.isEmpty()) null else reviews.map { it.rating.toDouble() }.average()
    }
    val isOwnProfile = advocate.id == currentUserId || advocate.userId == currentUserId

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Counsel Dossier", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (!isOwnProfile) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("profile_bookmark_button")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isFavorite) "Remove favorite advocate" else "Bookmark favorite advocate",
                                tint = if (isFavorite) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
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
            // Executive Sovereign Navy & Burnished Gold Hero Dossier Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                border = BorderStroke(1.2.dp, GoldAccent.copy(alpha = 0.6f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(NavyElevated, NavyPrimary, NavyDark)))
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            name = advocate.fullName,
                            photoUrl = advocate.photoUrl,
                            sizeDp = 76,
                            showGoldRing = true,
                            isVerified = advocate.verificationStatus == "VERIFIED",
                            availabilityStatus = advocate.availabilityStatus
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = advocate.fullName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = advocate.qualifications,
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldAccent,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = advocate.stateBarCouncil,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        color = Color.White.copy(alpha = 0.11f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Gavel,
                                    contentDescription = null,
                                    tint = GoldAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Bar Roll: ${advocate.enrollmentNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "Since ${advocate.enrollmentDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldAccent
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VerificationBadgeChip(advocate.verificationStatus)
                        if (publicRatingsEnabled && reviews.isNotEmpty()) {
                            AdvocateRatingSummaryPill(reviews = reviews)
                        }
                        Surface(color = Color.White.copy(alpha = 0.15f), shape = RoundedCornerShape(8.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = GoldAccent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${formatDistanceKm(distanceKm)} • ${advocate.city}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Executive 3-Column Credential Highlights Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdvocateStatTile(
                    label = "Experience",
                    value = if (advocate.yearsOfPractice > 0L) "${advocate.yearsOfPractice} Yrs" else "Active",
                    accentColor = NavyPrimary,
                    modifier = Modifier.weight(1f)
                )
                AdvocateStatTile(
                    label = if (publicRatingsEnabled) "Client Rating" else "Bar Council",
                    value = if (publicRatingsEnabled) {
                        if (avgRating != null) "${String.format(Locale.US, "%.1f", avgRating)} ★ (${reviews.size})" else "No Ratings"
                    } else {
                        if (advocate.verificationStatus == "VERIFIED") "Checked" else "Pending"
                    },
                    accentColor = GoldAccent,
                    modifier = Modifier.weight(1f)
                )
                AdvocateStatTile(
                    label = "Availability",
                    value = advocate.availabilityStatus.replace("_", " ").lowercase()
                        .replaceFirstChar { it.uppercase() },
                    accentColor = if (advocate.availabilityStatus == "AVAILABLE") VerifiedGreen else WarningAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            // Primary Action Bar (Submit Legal Enquiry + Save Favorite)
            if (isOwnProfile) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "This is your own Advocate dossier. Clients and authorized agents see the Bookmark & Submit Legal Enquiry actions here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleFavorite,
                        border = BorderStroke(1.2.dp, if (isFavorite) GoldAccent else MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("profile_save_favorite_cta")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            tint = if (isFavorite) GoldAccent else MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isFavorite) "Saved" else "Save")
                    }
                    Button(
                        onClick = onSubmitEnquiry,
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("profile_submit_enquiry_button")
                    ) {
                        Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(18.dp), tint = GoldAccent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.submitEnquiry, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Text(
                text = strings.verificationBadgeDisclaimer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ProfileSectionCard("Bar Credentials & Professional Particulars") {
                ProfileRow("Academic Qualifications", advocate.qualifications)
                if (!advocate.professionalQualifications.isNullOrBlank()) {
                    ProfileRow("Professional Qualifications", advocate.professionalQualifications)
                }
                if (!advocate.barAssociation.isNullOrBlank()) {
                    ProfileRow("Bar Association Membership", advocate.barAssociation)
                }
                if (advocate.yearsOfPractice > 0L) {
                    ProfileRow("Standing at the Bar", "${advocate.yearsOfPractice} years of practice")
                }
                ProfileRow("Chamber Hours & Status", "${advocate.availabilityStatus.replace("_", " ")} ${advocate.workingHours?.let { "• $it" } ?: ""}")
                if (!advocate.professionalContact.isNullOrBlank()) {
                    ProfileRow("Official Chambers Contact", advocate.professionalContact)
                }
            }

            ProfileSectionCard("Areas of Practice & Court Jurisdictions") {
                Text("Core Practice Areas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    advocate.practiceAreas.forEach { area ->
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.3f))
                        ) {
                            Text(
                                text = area,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                ProfileRow("Regular Courts & Tribunals", advocate.courts.joinToString(", "))
                ProfileRow("Languages Spoken", advocate.languages.joinToString(", "))
                if (advocate.workingLocations.isNotEmpty()) {
                    ProfileRow("Practice Locations", advocate.workingLocations.joinToString(", "))
                }
            }

            ProfileSectionCard("Office & Chamber Location") {
                ProfileRow("Office Address", advocate.officeAddress)
                if (!advocate.chamberAddress.isNullOrBlank()) {
                    ProfileRow("Court Chamber Address", advocate.chamberAddress)
                }
                ProfileRow("City / District / State", "${advocate.city}, ${advocate.district}, ${advocate.state} - ${advocate.pinCode}")
                ProfileRow("Verified Coordinates", String.format(Locale.US, "%.4f° N, %.4f° E", advocate.latitude, advocate.longitude))
                ProfileRow("Profile Updated", formatTimestamp(advocate.updatedAt ?: advocate.createdAt))
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { openAdvocateDirectionsInMaps(context, advocate) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_open_maps_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Directions,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Chamber in Maps")
                }
            }

            if (!advocate.bioSummary.isNullOrBlank()) {
                ProfileSectionCard("Permitted Professional Summary") {
                    Text(text = advocate.bioSummary, style = MaterialTheme.typography.bodyMedium)
                }
            }

            // Verified Client Ratings & Reviews Section (BCI Rule 36 Governed)
            if (publicRatingsEnabled || isOwnProfile) {
                ProfileSectionCard("Verified Client Feedback (${reviews.size})") {
                    if (!publicRatingsEnabled) {
                        Text(
                            text = "BCI Rule 36 Mode: Public ratings are hidden from directory visitors and shown privately only to you on your own dossier.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    if (reviews.isEmpty()) {
                        Text(
                            text = "No post-completion feedback submitted yet. Clients can submit private feedback after completing an engagement.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = String.format(Locale.US, "%.1f / 5.0", avgRating ?: 0.0),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${reviews.size} completed matter${if (reviews.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            reviews.forEach { review ->
                                AdvocateReviewCard(review = review)
                            }
                        }
                    }
                }
            } else {
                ProfileSectionCard("BCI Rule 36 Professional Ethics Compliance") {
                    Text(
                        text = "Public star ratings, promotional rankings, and solicited testimonials are disabled by default under Bar Council of India Rule 36. Only factual, verified Bar Council enrollment particulars are displayed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
private fun AdvocateStatTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun AdvocateReviewCard(
    review: AdvocateReview,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    UserAvatar(
                        name = review.clientName,
                        photoUrl = review.clientPhotoUrl,
                        sizeDp = 34
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = review.clientName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${review.practiceArea} • ${formatShortDate(review.updatedAt ?: review.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(color = GoldContainer, shape = RoundedCornerShape(8.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${review.rating}/5",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = OnGoldContainer
                        )
                    }
                }
            }
            if (!review.comment.isNullOrBlank()) {
                Text(
                    text = review.comment,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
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
        attachments: List<EncodedAttachment>,
        onBehalfOfClientName: String?
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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
    val encodedAttachments = remember { mutableStateListOf<EncodedAttachment>() }
    var encodingFile by remember { mutableStateOf(false) }
    var attachmentError by remember { mutableStateOf<String?>(null) }
    var previewAttachment by remember { mutableStateOf<EncodedAttachment?>(null) }

    fun addPickedUri(uri: android.net.Uri?) {
        if (uri == null) return
        if (encodedAttachments.size >= 5) {
            attachmentError = "Up to 5 supporting documents can be attached at enquiry creation. You can upload more inside the Case Vault anytime."
            return
        }
        scope.launch {
            encodingFile = true
            attachmentError = null
            DocumentAttachmentHelper.encodePickedFile(context, uri)
                .onSuccess { encoded ->
                    encodedAttachments.add(encoded)
                    encodingFile = false
                }
                .onFailure { err ->
                    attachmentError = err.localizedMessage ?: "Unable to read selected file."
                    encodingFile = false
                }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        addPickedUri(uri)
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        addPickedUri(uri)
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
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        name = advocate.fullName,
                        photoUrl = advocate.photoUrl,
                        sizeDp = 48,
                        showGoldRing = advocate.verificationStatus == "VERIFIED"
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Enquiry Recipient", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(advocate.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${advocate.enrollmentNumber} • ${advocate.city}, ${advocate.state}", style = MaterialTheme.typography.bodySmall)
                    }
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

            // Optional Case Documents Upload (PDF, Image, Other) synced to Case Document Vault
            Text("Supporting Case Documents (Optional • ${encodedAttachments.size}/5)", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { docPicker.launch(arrayOf("application/pdf")) },
                    enabled = !encodingFile,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = !encodingFile,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Image", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { docPicker.launch(arrayOf("*/*")) },
                    enabled = !encodingFile,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Other", maxLines = 1)
                }
            }
            if (encodingFile) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Preparing file for secure upload...", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (attachmentError != null) {
                Text(attachmentError!!, style = MaterialTheme.typography.bodySmall, color = ErrorCrimson)
            }
            if (encodedAttachments.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    encodedAttachments.forEach { file ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { previewAttachment = file }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when (file.attachmentType) {
                                        "PDF" -> Icons.Filled.PictureAsPdf
                                        "IMAGE" -> Icons.Filled.Image
                                        else -> Icons.Filled.Description
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.fileName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${file.attachmentType} • ${DocumentAttachmentHelper.formatFileSize(file.sizeBytes)} • Tap to preview", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(
                                    onClick = { encodedAttachments.remove(file) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove attachment", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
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
                !encodingFile &&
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
                        encodedAttachments.toList(),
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

    previewAttachment?.let { file ->
        DocumentPreviewDialog(
            fileName = file.fileName,
            fileType = file.attachmentType,
            mimeType = file.mimeType,
            base64Data = file.base64Data,
            sizeBytes = file.sizeBytes,
            onDismiss = { previewAttachment = null }
        )
    }
}

// ==================== SCREEN 09 & 11: MY WORK & ENQUIRY TRACKER ====================

@Composable
fun ClientWorkHubScreen(
    enquiriesState: UiState<List<LegalEnquiry>>,
    reviewsByEnquiry: Map<String, AdvocateReview> = emptyMap(),
    onOpenChat: (LegalEnquiry) -> Unit,
    onOpenWorkspace: (LegalEnquiry) -> Unit,
    onClientAdvanceStatus: (enquiryId: String, status: EnquiryStatus) -> Unit,
    onSubmitReview: (enquiry: LegalEnquiry, rating: Int, comment: String?) -> Unit = { _, _, _ -> },
    onOpenPayments: () -> Unit
) {
    var selectedTab by remember { mutableStateOf("ALL") }
    var ratingTarget by remember { mutableStateOf<LegalEnquiry?>(null) }
    var closeWorkTarget by remember { mutableStateOf<LegalEnquiry?>(null) }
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
                            val existingReview = reviewsByEnquiry[enq.id]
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
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            UserAvatar(
                                                name = enq.advocateName,
                                                photoUrl = enq.advocatePhotoUrl,
                                                sizeDp = 42,
                                                showGoldRing = true
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = enq.subject,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${enq.advocateName} • ${enq.practiceArea}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        val (pillBg, pillFg) = when {
                                            st == EnquiryStatus.COMPLETED -> VerifiedGreenBg to VerifiedGreen
                                            st == EnquiryStatus.CLOSED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                            st == EnquiryStatus.CONFIRMED || st == EnquiryStatus.IN_PROGRESS -> EscrowEmeraldBg to EscrowEmerald
                                            else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                        }
                                        Surface(
                                            color = pillBg,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = st.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = pillFg,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "${enq.district}, ${enq.state}" + when {
                                            st.terminal() -> " • Read-Only Archived"
                                            enq.blockedByUids.isNotEmpty() -> " • Chat Frozen (Blocked)"
                                            else -> ""
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (enq.blockedByUids.isNotEmpty() && !st.terminal()) ErrorCrimson else MaterialTheme.colorScheme.onSurfaceVariant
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
                                        Text("Workspace: Milestones, Case Docs & Escrow")
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = { onOpenChat(enq) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (st.terminal()) "Chat Archive" else "Chat", maxLines = 1)
                                        }
                                        if (st == EnquiryStatus.COMPLETED || st == EnquiryStatus.CLOSED) {
                                            Button(
                                                onClick = { ratingTarget = enq },
                                                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = NavyDark),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("rate_advocate_btn_${enq.id}")
                                            ) {
                                                Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    if (existingReview != null) "Rated ${existingReview.rating}★" else "Rate Counsel",
                                                    maxLines = 1,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        } else if (st == EnquiryStatus.RESPONSE_RECEIVED || st == EnquiryStatus.DISCUSSION) {
                                            OutlinedButton(
                                                onClick = { onClientAdvanceStatus(enq.id, EnquiryStatus.CONFIRMED) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("Confirm", maxLines = 1)
                                            }
                                            OutlinedButton(
                                                onClick = { closeWorkTarget = enq },
                                                modifier = Modifier.testTag("client_close_work_btn_${enq.id}")
                                            ) {
                                                Text("Close", maxLines = 1)
                                            }
                                        } else if (!st.terminal()) {
                                            OutlinedButton(
                                                onClick = { closeWorkTarget = enq },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("client_close_work_btn_${enq.id}")
                                            ) {
                                                Text(
                                                    if (st == EnquiryStatus.CONFIRMED || st == EnquiryStatus.IN_PROGRESS) "Finish / Close" else "Close Work",
                                                    maxLines = 1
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

    closeWorkTarget?.let { enq ->
        val enqSt = EnquiryStatus.fromWire(enq.status)
        val allowComplete = enqSt == EnquiryStatus.CONFIRMED || enqSt == EnquiryStatus.IN_PROGRESS || enqSt == EnquiryStatus.DISCUSSION
        AlertDialog(
            onDismissRequest = { closeWorkTarget = null },
            title = { Text("Finalize or Close Work?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Finalize \"${enq.subject}\" with ${enq.advocateName}.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "After completion/closure:\n• Chat becomes Read-Only Archive (new messages disabled)\n• Document upload & deletion are permanently locked\n• Active escrow or disputes must be settled first\n• Both parties receive an email confirmation notice",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                if (allowComplete) {
                    Button(
                        onClick = {
                            onClientAdvanceStatus(enq.id, EnquiryStatus.COMPLETED)
                            closeWorkTarget = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EscrowEmerald),
                        modifier = Modifier.testTag("confirm_complete_work_dialog_btn")
                    ) {
                        Text("Mark Completed")
                    }
                } else {
                    Button(
                        onClick = {
                            onClientAdvanceStatus(enq.id, EnquiryStatus.CLOSED)
                            closeWorkTarget = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                        modifier = Modifier.testTag("confirm_close_work_dialog_btn")
                    ) {
                        Text("Close Matter")
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (allowComplete) {
                        TextButton(
                            onClick = {
                                onClientAdvanceStatus(enq.id, EnquiryStatus.CLOSED)
                                closeWorkTarget = null
                            }
                        ) {
                            Text("Close Without Completing", color = ErrorCrimson)
                        }
                    }
                    TextButton(onClick = { closeWorkTarget = null }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    ratingTarget?.let { enq ->
        RateAdvocateDialog(
            advocateName = enq.advocateName,
            advocatePhotoUrl = enq.advocatePhotoUrl,
            matterSubject = enq.subject,
            existingReview = reviewsByEnquiry[enq.id],
            onSubmit = { rating, comment -> onSubmitReview(enq, rating, comment) },
            onDismiss = { ratingTarget = null }
        )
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
    onUpdateProfilePhoto: (photoDataUri: String) -> Unit = {},
    onUnblockUser: (targetUid: String) -> Unit = {},
    onShowToast: (String) -> Unit = {},
    onSwitchRole: (UserRole) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onOpenLocationPicker: () -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onOpenLegalCenter: () -> Unit = {},
    onOpenGrievanceCenter: () -> Unit = {},
    unreadNotificationsCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    onOpenUserManual: () -> Unit = {},
    onOpenAdminConsole: () -> Unit,
    onFilePlatformComplaint: (category: String, description: String) -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    var name by remember(userProfile?.displayName) { mutableStateOf(userProfile?.displayName ?: "") }
    var phone by remember(userProfile?.phone) { mutableStateOf(userProfile?.phone ?: "") }
    var city by remember(userProfile?.city) { mutableStateOf(userProfile?.city ?: "Surat") }
    var state by remember(userProfile?.state) { mutableStateOf(userProfile?.state ?: "Gujarat") }
    var showComplaintDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var uploadingPhoto by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                uploadingPhoto = true
                DocumentAttachmentHelper.encodeProfilePhotoDataUri(context, uri)
                    .onSuccess { dataUri ->
                        onUpdateProfilePhoto(dataUri)
                        uploadingPhoto = false
                    }
                    .onFailure { err ->
                        uploadingPhoto = false
                        onShowToast(err.localizedMessage ?: "Could not process selected photo.")
                    }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(strings.settings, style = MaterialTheme.typography.headlineSmall)

        // Profile Photo & Identity Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = NavyPrimary),
            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(NavyElevated, NavyPrimary, NavyDark)))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    name = userProfile?.displayName ?: "User",
                    photoUrl = userProfile?.photoUrl,
                    sizeDp = 70,
                    showGoldRing = true
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userProfile?.displayName ?: "Hire Advocate Member",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = userProfile?.email ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !uploadingPhoto,
                        border = BorderStroke(1.dp, GoldAccent),
                        modifier = Modifier.testTag("change_profile_photo_button")
                    ) {
                        if (uploadingPhoto) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = GoldAccent, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Updating...", color = GoldAccent)
                        } else {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Change Profile Photo", color = GoldAccent)
                        }
                    }
                }
            }
        }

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

        // Real-Time Notifications Inbox Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenNotifications)
                .testTag("settings_open_notifications_center"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
                width = 1.2.dp,
                color = if (unreadNotificationsCount > 0) ErrorCrimson else MaterialTheme.colorScheme.outline
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = null,
                        tint = if (unreadNotificationsCount > 0) ErrorCrimson else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Notifications Center",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Payment demands, Escrow funding/releases, refunds, case milestones, agreements & chat alerts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (unreadNotificationsCount > 0) {
                    Surface(
                        color = ErrorCrimson,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (unreadNotificationsCount > 99) "99+" else "$unreadNotificationsCount NEW",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Text("OPEN", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Trilingual User Manual, App Flow & Payment Flow Guide Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenUserManual)
                .testTag("settings_open_user_manual"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoStories,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "User Manual, App Flow & Payment Guide",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Step-by-step guide for Client, Advocate, Agent & Admin in English, हिन्दी & ગુજરાતી.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("READ", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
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

        // Blocked Accounts Management
        val blockedIds = userProfile?.blockedUserIds.orEmpty()
        if (blockedIds.isNotEmpty()) {
            ProfileSectionCard("Blocked Accounts (${blockedIds.size})") {
                Text(
                    text = "Unblocking here removes the account from your block list. To resume a specific case chat, you can also tap Unblock inside that conversation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    blockedIds.forEach { uid ->
                        Surface(
                            color = ErrorCrimsonBg.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.Block, contentDescription = null, tint = ErrorCrimson, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "User ${uid.take(10)}…",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                TextButton(onClick = { onUnblockUser(uid) }) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
            }
        }

        // India Legal Policies, DPDP Consent Manager & 3-Track Grievance Redressal
        ProfileSectionCard("India Legal Policies, DPDP Rights & Grievance Desk") {
            Button(
                onClick = onOpenLegalCenter,
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_open_legal_center")
            ) {
                Icon(Icons.Filled.Shield, contentDescription = null, tint = GoldAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text("12 Legal Policies, Data Matrix & DPDP Consents")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenGrievanceCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_open_grievance_center")
            ) {
                Icon(Icons.Filled.Notifications, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("3-Track Grievance Redressal & Ticket Tracker")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showComplaintDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Quick Report Payment or BCI Rule 36 Issue")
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
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_delete_account_button")
            ) {
                Icon(Icons.Filled.DeleteForever, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete Account Data (DPDP Act Section 12)")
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
            title = { Text("Delete Your Account Profile (DPDP Act)?") },
            text = {
                Text(
                    "This immediately deletes your private profile (/users), removes any Advocate directory listing (/advocates), withdraws active DPDP consents, and signs you out.\n\n" +
                        "Statutory note: Tax invoices (GST Act, 2017) and minimum 180-day ICT security audit logs (CERT-In Directions, 2022) are retained strictly as mandated by Indian law.\n\n" +
                        "Out-of-app deletion requests can also be emailed to marutinandancheritabletrustb@gmail.com."
                )
            },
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
