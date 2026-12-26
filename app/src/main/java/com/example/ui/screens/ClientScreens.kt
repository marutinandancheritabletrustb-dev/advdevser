package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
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
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.BciComplianceBanner
import com.example.ui.components.DocumentPreviewDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EnquiryStatusStepper
import com.example.ui.components.FileComplaintDialog
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumKpiTile
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSubScreenTopBar
import com.example.ui.components.RateAdvocateDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerificationBadgeChip
import com.example.ui.components.formatDistanceKm
import com.example.ui.components.formatShortDate
import com.example.ui.components.formatTimestamp
import com.example.ui.components.openAdvocateDirectionsInMaps
import com.example.ui.theme.appColors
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
    onSelectCaseTypes: (Set<String>) -> Unit = { set -> set.firstOrNull()?.let(onSelectCategory) },
    onOpenDiscover: () -> Unit,
    onOpenFavorites: () -> Unit = {},
    onToggleFavorite: (AdvocateProfile) -> Unit = {},
    onViewAdvocate: (AdvocateProfile) -> Unit,
    onSubmitEnquiry: (AdvocateProfile) -> Unit,
    onOpenEnquiryWork: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenAdminConsole: () -> Unit
) {
    val strings = LocalAppStrings.current
    val semantic = MaterialTheme.appColors
    var showMapOnHome by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        // Calm Sovereign Navy Hero Greeting + Compact City Pill + Search Bar
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = AppDesignTokens.HeroShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.45f)),
                shadowElevation = 4.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(semantic.heroStart, semantic.heroMid, semantic.heroEnd)))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_legal_hero_banner_1797421711781),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.14f)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${strings.goodGreeting} ${userProfile?.displayName?.split(" ")?.firstOrNull() ?: ""}".trim(),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = semantic.onHero,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Find verified lawyers near you",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.onHeroMuted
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

                        // Compact clickable City pill
                        Surface(
                            modifier = Modifier
                                .clickable(onClick = onOpenLocationPicker)
                                .testTag("home_location_selector"),
                            color = Color.White.copy(alpha = 0.14f),
                            shape = AppDesignTokens.PillShape,
                            border = BorderStroke(0.8.dp, semantic.gold.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = "Location",
                                    tint = semantic.goldBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${location.city}, ${location.state}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = semantic.onHero,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "• ${strings.changeLocation}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.goldBright,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Single crisp search bar
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenDiscover)
                                .testTag("home_search_bar"),
                            color = semantic.cardSurface,
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Search",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = strings.searchPlaceholder,
                                    style = MaterialTheme.typography.bodyMedium,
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

        // Quick Workspace Actions (My Cases + Saved + Wallet)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val enqCount = (enquiriesState as? UiState.Success)?.data?.size ?: 0
                PremiumKpiTile(
                    label = "My Cases",
                    value = "$enqCount",
                    icon = Icons.Filled.WorkHistory,
                    tint = MaterialTheme.colorScheme.primary,
                    tintBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenEnquiryWork)
                )
                PremiumKpiTile(
                    label = "Saved",
                    value = "${favoriteAdvocateIds.size}",
                    icon = Icons.Filled.Bookmark,
                    tint = semantic.gold,
                    tintBg = semantic.goldBg,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenFavorites)
                        .testTag("home_favorites_card")
                )
                if (complianceConfig.paymentsModuleEnabled) {
                    PremiumKpiTile(
                        label = "Wallet",
                        value = "₹ Pay",
                        icon = Icons.Filled.AccountBalanceWallet,
                        tint = semantic.escrow,
                        tintBg = semantic.escrowBg,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenPayments)
                            .testTag("open_payments_card")
                    )
                }
            }
        }

        // Browse by legal help (friendly searchable picker)
        item {
            com.example.ui.components.ExploreLegalServicesCard(
                title = "Browse by legal help",
                onFindCounselForCaseTypes = onSelectCaseTypes
            )
        }

        // Nearby Lawyers Header + List/Map Toggle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.nearbyAdvocates,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Nearest in ${location.city}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    PremiumShimmerLoadingList(itemCount = 3)
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        title = "Directory Unavailable",
                        subtitle = nearbyAdvocatesState.message,
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
                    )
                }
            }
            is UiState.Success -> {
                val list = nearbyAdvocatesState.data
                if (list.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No lawyers found nearby",
                            subtitle = if (isAdmin) {
                                "No advocate profiles are published yet. Open the Admin Console to add verified advocates."
                            } else {
                                "Try changing your city or browsing the full directory."
                            },
                            actionLabel = if (isAdmin) "Open Admin Console" else "Browse All Lawyers",
                            onAction = if (isAdmin) onOpenAdminConsole else onOpenDiscover,
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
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

        // Subtle compliance note placed calmly at the bottom instead of crowding the top
        item {
            BciComplianceBanner(notice = complianceConfig.complianceNotice)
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
                shape = AppDesignTokens.InputShape,
                modifier = Modifier
                    .weight(1f)
                    .testTag("discover_search_input")
            )
            val activeAdvancedFilterCount = listOf(
                filters.stateFilter.isNotBlank(),
                filters.languageFilter.isNotBlank(),
                filters.courtFilter.isNotBlank(),
                filters.activeCaseTypeFilters.isNotEmpty()
            ).count { it }
            IconButton(
                onClick = { showAdvancedFilters = !showAdvancedFilters },
                modifier = Modifier.testTag("toggle_advanced_filters")
            ) {
                BadgedBox(
                    badge = {
                        if (activeAdvancedFilterCount > 0) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Text("$activeAdvancedFilterCount")
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Filters",
                        tint = if (showAdvancedFilters || activeAdvancedFilterCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                shape = AppDesignTokens.PillShape,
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

        // Distance Radius, Verified & Saved Chips
        val semantic = MaterialTheme.appColors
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
                label = { Text("Saved (${favoriteAdvocateIds.size})") },
                leadingIcon = {
                    Icon(
                        imageVector = if (filters.favoritesOnly) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = null,
                        tint = if (filters.favoritesOnly) semantic.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("filter_favorites_chip")
            )
            FilterChip(
                selected = filters.verifiedOnly,
                onClick = { onUpdateFilters { it.copy(verifiedOnly = !it.verifiedOnly) } },
                label = { Text("Verified") }
            )
            radiusOptions.forEach { (km, label) ->
                FilterChip(
                    selected = filters.radiusKm == km,
                    onClick = { onUpdateFilters { it.copy(radiusKm = km) } },
                    label = { Text(label) }
                )
            }
        }

        AnimatedVisibility(visible = showAdvancedFilters) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = AppDesignTokens.CardShape,
                colors = CardDefaults.cardColors(containerColor = semantic.cardElevated),
                border = BorderStroke(1.dp, semantic.cardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.example.ui.components.CaseTypeMultiSelectDropdown(
                        label = "Legal Area / Case Type",
                        selectedValues = filters.activeCaseTypeFilters,
                        onSelectionChanged = { selected ->
                            onUpdateFilters {
                                it.copy(
                                    selectedCaseTypes = selected,
                                    practiceArea = selected.firstOrNull()
                                )
                            }
                        },
                        placeholder = "All case types • Tap to choose",
                        compactMode = true,
                        testTag = "discover_case_type_dropdown"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = filters.stateFilter,
                            onValueChange = { v -> onUpdateFilters { it.copy(stateFilter = v) } },
                            label = { Text("State") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = filters.languageFilter,
                            onValueChange = { v -> onUpdateFilters { it.copy(languageFilter = v) } },
                            label = { Text("Language") },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = filters.courtFilter,
                        onValueChange = { v -> onUpdateFilters { it.copy(courtFilter = v) } },
                        label = { Text("Court") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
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
            is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 4)
            is UiState.Error -> EmptyStateCard(
                title = "Search Error",
                subtitle = advocatesState.message,
                illustrationRes = R.drawable.img_empty_chambers_1797421712140
            )
            is UiState.Success -> {
                val results = advocatesState.data
                if (results.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Filled.Search,
                        title = "No matching advocates found",
                        subtitle = "Expand your radius to All India or clear search criteria to view all listed advocates.",
                        actionLabel = "Reset Filters",
                        onAction = { onUpdateFilters { SearchFilters() } },
                        illustrationRes = R.drawable.img_empty_chambers_1797421712140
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

    val semantic = MaterialTheme.appColors
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            PremiumSubScreenTopBar(
                title = "Counsel Dossier",
                subtitle = advocate.stateBarCouncil,
                onBack = onBack,
                actions = {
                    if (!isOwnProfile) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("profile_bookmark_button")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isFavorite) "Remove favorite advocate" else "Bookmark favorite advocate",
                                tint = if (isFavorite) semantic.goldBright else semantic.onHero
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
                        Icon(Icons.Filled.Share, contentDescription = "Share profile", tint = semantic.onHero)
                    }
                    IconButton(onClick = { showReportDialog = true }) {
                        Icon(Icons.Filled.Report, contentDescription = "Report profile", tint = semantic.onHero)
                    }
                }
            )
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
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Executive Sovereign Navy & Burnished Gold Hero Dossier Card
                PremiumHeroCard(goldBorderAlpha = 0.6f) {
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
                                color = semantic.onHero,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = advocate.qualifications,
                                style = MaterialTheme.typography.labelLarge,
                                color = semantic.goldBright,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = advocate.stateBarCouncil,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onHeroMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        color = Color.White.copy(alpha = 0.1f),
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Gavel,
                                    contentDescription = null,
                                    tint = semantic.goldBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Bar Roll: ${advocate.enrollmentNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = semantic.onHero,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = "Since ${advocate.enrollmentDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.goldBright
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
                        Surface(color = Color.White.copy(alpha = 0.14f), shape = AppDesignTokens.PillShape) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = semantic.goldBright,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${formatDistanceKm(distanceKm)} • ${advocate.city}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHero
                                )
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
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    AdvocateStatTile(
                        label = if (publicRatingsEnabled) "Client Rating" else "Bar Council",
                        value = if (publicRatingsEnabled) {
                            if (avgRating != null) "${String.format(Locale.US, "%.1f", avgRating)} ★ (${reviews.size})" else "No Ratings"
                        } else {
                            if (advocate.verificationStatus == "VERIFIED") "Checked" else "Pending"
                        },
                        accentColor = semantic.gold,
                        modifier = Modifier.weight(1f)
                    )
                    AdvocateStatTile(
                        label = "Availability",
                        value = advocate.availabilityStatus.replace("_", " ").lowercase()
                            .replaceFirstChar { it.uppercase() },
                        accentColor = if (advocate.availabilityStatus == "AVAILABLE") semantic.success else semantic.warning,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Primary Action Bar (Submit Legal Enquiry + Save Favorite)
                if (isOwnProfile) {
                    Surface(
                        color = semantic.goldBg.copy(alpha = 0.65f),
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.goldBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "This is your own Advocate dossier. Clients and authorized agents see the Bookmark & Submit Legal Enquiry actions here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onGoldBg,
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
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.2.dp, if (isFavorite) semantic.gold else semantic.cardBorder),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("profile_save_favorite_cta")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                tint = if (isFavorite) semantic.gold else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isFavorite) "Saved" else "Save")
                        }
                        Button(
                            onClick = onSubmitEnquiry,
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("profile_submit_enquiry_button")
                        ) {
                            Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(18.dp), tint = semantic.goldBright)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.submitEnquiry, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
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
                    Text(
                        "Core Practice Areas",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        advocate.practiceAreas.forEach { area ->
                            Surface(
                                color = semantic.goldBg.copy(alpha = 0.72f),
                                shape = AppDesignTokens.PillShape,
                                border = BorderStroke(1.dp, semantic.goldBorder)
                            ) {
                                Text(
                                    text = area,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = semantic.onGoldBg,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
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
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { openAdvocateDirectionsInMaps(context, advocate) },
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.goldBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("profile_open_maps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Directions,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Chamber in Maps", fontWeight = FontWeight.SemiBold)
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
                                    Icon(Icons.Filled.Star, contentDescription = null, tint = semantic.gold, modifier = Modifier.size(22.dp))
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
                            HorizontalDivider(color = semantic.cardBorder)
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
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier,
        color = semantic.cardSurface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        shape = AppDesignTokens.CardShape,
        shadowElevation = if (semantic.isDark) 0.dp else 1.dp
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AdvocateReviewCard(
    review: AdvocateReview,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = semantic.cardElevated,
        shape = AppDesignTokens.InputShape,
        border = BorderStroke(1.dp, semantic.cardBorder)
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
                Surface(
                    color = semantic.goldBg,
                    shape = AppDesignTokens.PillShape,
                    border = BorderStroke(0.8.dp, semantic.goldBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = semantic.gold, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${review.rating}/5",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onGoldBg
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
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = semantic.cardSurface,
        shape = AppDesignTokens.CardShape,
        border = BorderStroke(1.dp, semantic.cardBorder),
        shadowElevation = if (semantic.isDark) 0.dp else 1.5.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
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

    val semantic = MaterialTheme.appColors
    val fieldColors = AppDesignTokens.outlinedTextFieldColors()
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        topBar = {
            PremiumSubScreenTopBar(
                title = if (isAgentMode) "Submit Client Enquiry (Agent)" else "Submit Legal Enquiry",
                subtitle = "Confidential • BCI Rule 36 Compliant",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PremiumHeroCard(contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(
                            name = advocate.fullName,
                            photoUrl = advocate.photoUrl,
                            sizeDp = 50,
                            showGoldRing = advocate.verificationStatus == "VERIFIED",
                            isVerified = advocate.verificationStatus == "VERIFIED"
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ENQUIRY RECIPIENT", style = MaterialTheme.typography.labelSmall, color = semantic.goldBright, fontWeight = FontWeight.Bold)
                            Text(advocate.fullName, style = MaterialTheme.typography.titleMedium, color = semantic.onHero, fontWeight = FontWeight.Bold)
                            Text("${advocate.enrollmentNumber} • ${advocate.city}, ${advocate.state}", style = MaterialTheme.typography.bodySmall, color = semantic.onHeroMuted)
                        }
                    }
                }

                if (isAgentMode) {
                    OutlinedTextField(
                        value = clientNameForAgent,
                        onValueChange = { clientNameForAgent = it },
                        label = { Text("Authorized Client Full Name *") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject of Legal Matter * (min 3 chars)") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("enquiry_subject_input")
                )

                com.example.ui.components.CaseTypeSingleSelectDropdown(
                    label = "Official Case Type / Legal Issue *",
                    selectedValue = practiceArea,
                    onSelected = { practiceArea = it },
                    testTag = "enquiry_case_type_dropdown"
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description of Legal Matter * (min 10 chars)") },
                    minLines = 4,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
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
                        shape = AppDesignTokens.InputShape,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = district,
                        onValueChange = { district = it },
                        label = { Text("District *") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = courtName,
                    onValueChange = { courtName = it },
                    label = { Text("Relevant Court (Optional)") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = conflictParty,
                    onValueChange = { conflictParty = it },
                    label = { Text("Opposing Party Name for Conflict Check (Handled Privately)") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Preferred Communication Method", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("IN_APP_CHAT" to "In-App Chat", "OFFICE_VISIT" to "Office Visit", "PHONE_SCHEDULE" to "Call Schedule").forEach { (code, label) ->
                        FilterChip(
                            selected = preferredChannel == code,
                            onClick = { preferredChannel = code },
                            label = { Text(label) }
                        )
                    }
                }

                // Optional Case Documents Upload (PDF, Image, Other) synced to Case Document Vault
                Text("Supporting Case Documents (Optional • ${encodedAttachments.size}/5)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { docPicker.launch(arrayOf("application/pdf")) },
                        enabled = !encodingFile,
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.goldBorder),
                        modifier = Modifier.weight(1f).height(48.dp)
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
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.goldBorder),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Image", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { docPicker.launch(arrayOf("*/*")) },
                        enabled = !encodingFile,
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.goldBorder),
                        modifier = Modifier.weight(1f).height(48.dp)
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
                    Text(attachmentError!!, style = MaterialTheme.typography.bodySmall, color = semantic.error)
                }
                if (encodedAttachments.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        encodedAttachments.forEach { file ->
                            Surface(
                                color = semantic.cardElevated,
                                shape = AppDesignTokens.InputShape,
                                border = BorderStroke(1.dp, semantic.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { previewAttachment = file }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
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
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(file.fileName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${file.attachmentType} • ${DocumentAttachmentHelper.formatFileSize(file.sizeBytes)} • Tap to preview", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { encodedAttachments.remove(file) }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remove attachment", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Surface(
                    color = semantic.cardSurface,
                    shape = AppDesignTokens.InputShape,
                    border = BorderStroke(1.dp, if (consentChecked) semantic.goldBorder else semantic.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { consentChecked = !consentChecked }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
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
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("confirm_submit_enquiry_button")
                ) {
                    Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(18.dp), tint = semantic.goldBright)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Submit Confidential Enquiry", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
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
    val semantic = MaterialTheme.appColors
    var selectedTab by remember { mutableStateOf("ALL") }
    var ratingTarget by remember { mutableStateOf<LegalEnquiry?>(null) }
    var closeWorkTarget by remember { mutableStateOf<LegalEnquiry?>(null) }
    val tabs = listOf("ALL" to "All", "PENDING" to "Pending", "ACTIVE" to "Active", "COMPLETED" to "Completed", "CLOSED" to "Closed")

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            PremiumSectionHeader(
                title = "My Work & Enquiries",
                subtitle = "Track milestones, case vault, chat & escrow in real time",
                trailing = {
                    OutlinedButton(
                        onClick = onOpenPayments,
                        shape = AppDesignTokens.PillShape,
                        border = BorderStroke(1.dp, semantic.goldBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Payments", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 10.dp),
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
                is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 3)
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
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140,
                            title = "No enquiries in this tab",
                            subtitle = "Discover nearby advocates and submit a legal enquiry to track progress across all 8 engagement stages."
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 28.dp)
                        ) {
                            items(filtered, key = { it.id }) { enq ->
                                var expanded by remember(enq.id) { mutableStateOf(false) }
                                val st = EnquiryStatus.fromWire(enq.status)
                                val existingReview = reviewsByEnquiry[enq.id]
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = semantic.cardSurface,
                                    shape = AppDesignTokens.CardShape,
                                    border = BorderStroke(1.dp, semantic.cardBorder),
                                    shadowElevation = if (semantic.isDark) 0.dp else 1.5.dp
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
                                                    sizeDp = 44,
                                                    showGoldRing = true
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = enq.subject,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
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
                                            Spacer(modifier = Modifier.width(8.dp))
                                            val (pillBg, pillFg) = when {
                                                st == EnquiryStatus.COMPLETED -> semantic.successBg to semantic.success
                                                st == EnquiryStatus.CLOSED -> semantic.cardElevated to MaterialTheme.colorScheme.onSurfaceVariant
                                                st == EnquiryStatus.CONFIRMED || st == EnquiryStatus.IN_PROGRESS -> semantic.escrowBg to semantic.escrow
                                                else -> semantic.infoBg to semantic.info
                                            }
                                            PremiumStatusPill(label = st.label, foreground = pillFg, background = pillBg)
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "${enq.district}, ${enq.state}" + when {
                                                st.terminal() -> " • Read-Only Archived"
                                                enq.blockedByUids.isNotEmpty() -> " • Chat Frozen (Blocked)"
                                                else -> ""
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (enq.blockedByUids.isNotEmpty() && !st.terminal()) semantic.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!enq.advocateResponse.isNullOrBlank()) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Surface(
                                                color = semantic.goldBg.copy(alpha = 0.48f),
                                                shape = AppDesignTokens.InputShape,
                                                border = BorderStroke(1.dp, semantic.goldBorder.copy(alpha = 0.6f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text("Advocate Response", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = semantic.onGoldBg)
                                                    Text(enq.advocateResponse, style = MaterialTheme.typography.bodySmall)
                                                    if (enq.feeEstimateInr != null && enq.feeEstimateInr > 0L) {
                                                        Text(
                                                            "Estimated Engagement Fee: ₹${enq.feeEstimateInr}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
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
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(6.dp))
                                        TextButton(onClick = { expanded = !expanded }) {
                                            Text(if (expanded) "Hide 8-Stage Tracker" else "Show 8-Stage Enquiry Tracker")
                                        }
                                        if (expanded) {
                                            EnquiryStatusStepper(statusWire = enq.status, modifier = Modifier.padding(vertical = 6.dp))
                                        }

                                        Spacer(modifier = Modifier.height(6.dp))
                                        Button(
                                            onClick = { onOpenWorkspace(enq) },
                                            shape = AppDesignTokens.InputShape,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("client_open_workspace_${enq.id}")
                                        ) {
                                            Icon(Icons.Filled.WorkHistory, contentDescription = null, modifier = Modifier.size(16.dp), tint = semantic.goldBright)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Workspace: Milestones, Case Docs & Escrow", fontWeight = FontWeight.SemiBold)
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            OutlinedButton(
                                                onClick = { onOpenChat(enq) },
                                                shape = AppDesignTokens.InputShape,
                                                border = BorderStroke(1.dp, semantic.cardBorder),
                                                modifier = Modifier.weight(1f).height(48.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(if (st.terminal()) "Chat Archive" else "Chat", maxLines = 1)
                                            }
                                            if (st == EnquiryStatus.COMPLETED || st == EnquiryStatus.CLOSED) {
                                                Button(
                                                    onClick = { ratingTarget = enq },
                                                    shape = AppDesignTokens.InputShape,
                                                    colors = ButtonDefaults.buttonColors(containerColor = semantic.gold, contentColor = Color(0xFF1F1400)),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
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
                                                    shape = AppDesignTokens.InputShape,
                                                    modifier = Modifier.weight(1f).height(48.dp)
                                                ) {
                                                    Text("Confirm", maxLines = 1)
                                                }
                                                OutlinedButton(
                                                    onClick = { closeWorkTarget = enq },
                                                    shape = AppDesignTokens.InputShape,
                                                    modifier = Modifier.height(48.dp).testTag("client_close_work_btn_${enq.id}")
                                                ) {
                                                    Text("Close", maxLines = 1)
                                                }
                                            } else if (!st.terminal()) {
                                                OutlinedButton(
                                                    onClick = { closeWorkTarget = enq },
                                                    shape = AppDesignTokens.InputShape,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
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
                        color = semantic.cardElevated,
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.cardBorder)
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
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow),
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
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.error),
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
                            Text("Close Without Completing", color = semantic.error)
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
    val semantic = MaterialTheme.appColors
    var payDialogTarget by remember { mutableStateOf<PaymentRecord?>(null) }
    var advocateAckTarget by remember { mutableStateOf<PaymentRecord?>(null) }
    var disputeDialogTarget by remember { mutableStateOf<PaymentRecord?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        topBar = {
            PremiumSubScreenTopBar(
                title = "Payments, Invoices & Issues",
                subtitle = "Direct receipts & dispute escalation",
                onBack = onBack
            )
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
                    .widthIn(max = 820.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                BciComplianceBanner(
                    notice = "Engagement fee records & invoices are tracked directly between client and advocate. Raise a payment dispute anytime for Super Admin review."
                )
                Spacer(modifier = Modifier.height(12.dp))

                when (paymentsState) {
                    is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 3)
                    is UiState.Error -> EmptyStateCard(title = "Unable to load invoices", subtitle = paymentsState.message)
                    is UiState.Success -> {
                        if (paymentsState.data.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Filled.Payments,
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140,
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
                                        PaymentStatus.PAID, PaymentStatus.RESOLVED -> semantic.successBg to semantic.success
                                        PaymentStatus.DISPUTED, PaymentStatus.REFUND_REQUESTED -> semantic.errorBg to semantic.error
                                        else -> semantic.warningBg to semantic.warning
                                    }
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = semantic.cardSurface,
                                        shape = AppDesignTokens.CardShape,
                                        border = BorderStroke(1.dp, semantic.cardBorder),
                                        shadowElevation = if (semantic.isDark) 0.dp else 1.5.dp
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(pay.invoiceNumber, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                PremiumStatusPill(label = st.label, foreground = fg, background = bg)
                                            }
                                            Text("₹${pay.amountInr}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            Text(pay.description, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                text = "Advocate: ${pay.advocateName} • Client: ${pay.clientName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (!pay.paymentReference.isNullOrBlank()) {
                                                Text("Receipt Ref: ${pay.paymentReference}", style = MaterialTheme.typography.labelSmall, color = semantic.success)
                                            }
                                            if (!pay.issueNote.isNullOrBlank()) {
                                                Text("Reported Issue: ${pay.issueNote}", style = MaterialTheme.typography.bodySmall, color = semantic.error)
                                            }
                                            if (!pay.adminResolutionNote.isNullOrBlank()) {
                                                Text("Admin Resolution: ${pay.adminResolutionNote}", style = MaterialTheme.typography.bodySmall, color = semantic.success)
                                            }
                                            Text(formatShortDate(pay.updatedAt ?: pay.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                                            if (pay.clientId == currentUserId && st !in listOf(PaymentStatus.REFUNDED, PaymentStatus.RESOLVED)) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                                                    if (st == PaymentStatus.PENDING) {
                                                        Button(
                                                            onClick = { payDialogTarget = pay },
                                                            shape = AppDesignTokens.InputShape,
                                                            modifier = Modifier.weight(1f).height(48.dp)
                                                        ) {
                                                            Text("Record Payment")
                                                        }
                                                    }
                                                    OutlinedButton(
                                                        onClick = { disputeDialogTarget = pay },
                                                        shape = AppDesignTokens.InputShape,
                                                        modifier = Modifier.weight(1f).height(48.dp)
                                                    ) {
                                                        Text("Report Issue")
                                                    }
                                                }
                                            } else if (pay.advocateId == currentUserId && st == PaymentStatus.PENDING) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                                                    Button(
                                                        onClick = { advocateAckTarget = pay },
                                                        shape = AppDesignTokens.InputShape,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(48.dp)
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
                        shape = AppDesignTokens.InputShape,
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
                        shape = AppDesignTokens.InputShape,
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
                        shape = AppDesignTokens.InputShape,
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

@OptIn(ExperimentalLayoutApi::class)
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
    onOpenWallet: () -> Unit = {},
    onOpenUserManual: () -> Unit = {},
    onOpenAdminConsole: () -> Unit,
    onFilePlatformComplaint: (category: String, description: String) -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val semantic = MaterialTheme.appColors
    val fieldColors = AppDesignTokens.outlinedTextFieldColors()
    var name by remember(userProfile?.displayName) { mutableStateOf(userProfile?.displayName ?: "") }
    var phone by remember(userProfile?.phone) { mutableStateOf(userProfile?.phone ?: "") }
    var city by remember(userProfile?.city) { mutableStateOf(userProfile?.city ?: "Surat") }
    var state by remember(userProfile?.state) { mutableStateOf(userProfile?.state ?: "Gujarat") }
    var showEditProfile by remember { mutableStateOf(false) }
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

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Clean Profile Hero Card
            PremiumHeroCard(goldBorderAlpha = 0.5f) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        name = userProfile?.displayName ?: "User",
                        photoUrl = userProfile?.photoUrl,
                        sizeDp = 66,
                        showGoldRing = true
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = userProfile?.displayName ?: "Hire Advocate Member",
                            style = MaterialTheme.typography.titleLarge,
                            color = semantic.onHero,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = userProfile?.email ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onHeroMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            PremiumStatusPill(
                                label = (userProfile?.role ?: "CLIENT").lowercase().replaceFirstChar { it.uppercase() },
                                foreground = semantic.goldBright,
                                background = Color.White.copy(alpha = 0.14f)
                            )
                            TextButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = !uploadingPhoto,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.testTag("change_profile_photo_button")
                            ) {
                                if (uploadingPhoto) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), color = semantic.goldBright, strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Saving...", color = semantic.goldBright, style = MaterialTheme.typography.labelMedium)
                                } else {
                                    Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Edit Photo", color = semantic.goldBright, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            if (isAdmin) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAdminConsole)
                        .testTag("settings_open_admin_console"),
                    shape = AppDesignTokens.CardShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .background(Brush.linearGradient(listOf(semantic.heroStart, semantic.heroMid)))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Admin Console", style = MaterialTheme.typography.titleMedium, color = semantic.onHero, fontWeight = FontWeight.Bold)
                            Text(
                                "Verify advocates, manage payouts, disputes & users",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.goldBright
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = semantic.goldBright)
                    }
                }
            }

            // Primary Account & Tools Group (Single clean card with dividers)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = AppDesignTokens.CardShape,
                color = semantic.cardSurface,
                border = BorderStroke(1.dp, semantic.cardBorder)
            ) {
                Column {
                    SettingsMenuRow(
                        icon = Icons.Filled.AccountBalanceWallet,
                        iconTint = semantic.escrow,
                        title = "My Wallet & Reports",
                        subtitle = "Payments, bank/UPI & PDF/Excel downloads",
                        onClick = onOpenWallet,
                        testTag = "settings_open_my_wallet"
                    )
                    HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.Filled.Notifications,
                        iconTint = if (unreadNotificationsCount > 0) semantic.error else MaterialTheme.colorScheme.primary,
                        title = "Notifications",
                        subtitle = "Case, payment & message alerts",
                        onClick = onOpenNotifications,
                        testTag = "settings_open_notifications_center",
                        trailing = if (unreadNotificationsCount > 0) {
                            {
                                PremiumStatusPill(
                                    label = if (unreadNotificationsCount > 99) "99+" else "$unreadNotificationsCount",
                                    foreground = Color.White,
                                    background = semantic.error
                                )
                            }
                        } else null
                    )
                    HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.Filled.AutoStories,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Help & User Guide",
                        subtitle = "Simple step-by-step guide (EN / HI / GU)",
                        onClick = onOpenUserManual,
                        testTag = "settings_open_user_manual"
                    )
                    HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.Filled.Shield,
                        iconTint = semantic.gold,
                        title = "App Lock & Security",
                        subtitle = "PIN, fingerprint & screen privacy",
                        onClick = onOpenSecurityCenter,
                        testTag = "settings_open_security_vault"
                    )
                }
            }

            // Collapsible Personal Details
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = AppDesignTokens.CardShape,
                color = semantic.cardSurface,
                border = BorderStroke(1.dp, semantic.cardBorder)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showEditProfile = !showEditProfile }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("settings_toggle_edit_profile"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Edit Profile", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = listOfNotNull(
                                        userProfile?.displayName?.takeIf { it.isNotBlank() },
                                        userProfile?.city?.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ").ifBlank { "Name, phone & city" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showEditProfile) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (showEditProfile) "Collapse" else "Expand",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AnimatedVisibility(visible = showEditProfile) {
                        Column(
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(bottom = 4.dp))
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Full Name") },
                                singleLine = true,
                                shape = AppDesignTokens.InputShape,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Mobile Number") },
                                singleLine = true,
                                shape = AppDesignTokens.InputShape,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = city,
                                    onValueChange = { city = it },
                                    label = { Text("City") },
                                    singleLine = true,
                                    shape = AppDesignTokens.InputShape,
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = state,
                                    onValueChange = { state = it },
                                    label = { Text("State") },
                                    singleLine = true,
                                    shape = AppDesignTokens.InputShape,
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    onUpdateProfile(name, phone, city, state)
                                    showEditProfile = false
                                },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Save Changes", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            if (isAdmin) {
                ProfileSectionCard("Switch Workspace Role") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserRole.entries.forEach { role ->
                            FilterChip(
                                selected = userProfile?.role == role.wireValue,
                                onClick = { onSwitchRole(role) },
                                label = { Text(role.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }
            }

            // Language, Theme & Location
            ProfileSectionCard("Language & Display") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("EN" to "English", "GU" to "ગુજરાતી", "HI" to "हिन्दी").forEach { (code, label) ->
                        FilterChip(
                            selected = preferences.languageCode == code,
                            onClick = { onSelectLanguage(code) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DarkMode, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Dark Mode", style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(checked = preferences.darkThemeEnabled, onCheckedChange = onToggleDarkTheme)
                }
                HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(vertical = 6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenLocationPicker)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Change City / Location", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Blocked Accounts (shown only if non-empty)
            val blockedIds = userProfile?.blockedUserIds.orEmpty()
            if (blockedIds.isNotEmpty()) {
                ProfileSectionCard("Blocked Accounts (${blockedIds.size})") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        blockedIds.forEach { uid ->
                            Surface(
                                color = semantic.errorBg,
                                shape = AppDesignTokens.InputShape,
                                border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.28f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.Block, contentDescription = null, tint = semantic.error, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "User ${uid.take(10)}…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = semantic.error,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    TextButton(onClick = { onUnblockUser(uid) }) {
                                        Text("Unblock", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Support, Legal & Sign Out Group
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = AppDesignTokens.CardShape,
                color = semantic.cardSurface,
                border = BorderStroke(1.dp, semantic.cardBorder)
            ) {
                Column {
                    SettingsMenuRow(
                        icon = Icons.Filled.Description,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Legal & Privacy Policies",
                        subtitle = "Terms, privacy & data permissions",
                        onClick = onOpenLegalCenter,
                        testTag = "settings_open_legal_center"
                    )
                    HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.Filled.SupportAgent,
                        iconTint = semantic.teal,
                        title = "Help Desk & Complaints",
                        subtitle = "Track tickets or get support",
                        onClick = onOpenGrievanceCenter,
                        testTag = "settings_open_grievance_center"
                    )
                    HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.Filled.Report,
                        iconTint = semantic.warning,
                        title = "Report a Problem",
                        subtitle = "Payment or conduct issue",
                        onClick = { showComplaintDialog = true }
                    )
                    HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsMenuRow(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = strings.signOut,
                        subtitle = "Sign out from this device",
                        onClick = onSignOut,
                        testTag = "sign_out_button"
                    )
                }
            }

            TextButton(
                onClick = { showDeleteDialog = true },
                colors = ButtonDefaults.textButtonColors(contentColor = semantic.error),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("settings_delete_account_button")
            ) {
                Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Delete Account Data")
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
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
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.error)
                ) { Text("Delete & Sign Out") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(iconTint.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (trailing != null) {
            trailing()
        } else {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
