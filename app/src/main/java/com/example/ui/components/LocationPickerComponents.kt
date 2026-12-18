package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.IndiaLocationDirectory
import com.example.core.IndianCityCoord
import com.example.core.IndianDistrictSpec
import com.example.core.IndianStateOrUt
import com.example.core.LocationHelper
import com.example.core.ResolvedLocation
import com.example.core.StateFilterMode
import com.example.ui.theme.appColors
import kotlinx.coroutines.launch

private enum class LocationPickerStep {
    HOME,
    PICK_STATE,
    PICK_DISTRICT
}

private enum class LocationPickerMode {
    DROPDOWN,
    SEARCH
}

@Composable
fun LocationPickerDialog(
    currentLocation: ResolvedLocation,
    onLocationSelected: (ResolvedLocation) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = MaterialTheme.appColors

    var step by remember { mutableStateOf(LocationPickerStep.HOME) }
    var mode by remember { mutableStateOf(LocationPickerMode.DROPDOWN) }

    var gpsLoading by remember { mutableStateOf(false) }
    var gpsError by remember { mutableStateOf<String?>(null) }

    val initialStateName = remember(currentLocation.state) {
        IndiaLocationDirectory.findState(currentLocation.state)?.name ?: currentLocation.state
    }
    var selectedStateName by remember { mutableStateOf(initialStateName) }
    var selectedDistrict by remember {
        mutableStateOf(
            IndiaLocationDirectory.resolveLocation(
                cityOrDistrict = currentLocation.district.ifBlank { currentLocation.city },
                stateName = initialStateName
            )
        )
    }

    var stateSearchQuery by remember { mutableStateOf("") }
    var stateFilterMode by remember { mutableStateOf(StateFilterMode.ALL) }
    var districtSearchQuery by remember { mutableStateOf("") }
    var quickSearchQuery by remember { mutableStateOf("") }

    val selectedStateObj = remember(selectedStateName) {
        IndiaLocationDirectory.findState(selectedStateName)
    }
    val totalDistricts = remember { IndiaLocationDirectory.totalDistrictCount() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            gpsLoading = true
            gpsError = null
            scope.launch {
                LocationHelper.fetchCurrentGpsLocation(context)
                    .onSuccess { loc ->
                        gpsLoading = false
                        onLocationSelected(loc)
                        onDismiss()
                    }
                    .onFailure { err ->
                        gpsLoading = false
                        gpsError = err.localizedMessage ?: "Unable to obtain GPS fix."
                    }
            }
        } else {
            gpsError = "Location permission declined. Select any Indian State & District below."
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 460.dp)
                .heightIn(max = 680.dp)
                .imePadding()
                .testTag("location_picker_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = semantic.cardSurface,
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, semantic.goldBorder.copy(alpha = 0.5f))
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    if (forward) {
                        (slideInHorizontally(tween(220)) { it / 3 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(220)) { -it / 4 } + fadeOut(tween(140)))
                    } else {
                        (slideInHorizontally(tween(220)) { -it / 3 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(140)))
                    }
                },
                label = "location_picker_step"
            ) { currentStep ->
                when (currentStep) {
                    LocationPickerStep.HOME -> {
                        LocationPickerHomeStep(
                            currentLocation = currentLocation,
                            selectedStateObj = selectedStateObj,
                            selectedDistrict = selectedDistrict,
                            totalDistricts = totalDistricts,
                            mode = mode,
                            onModeChange = { mode = it },
                            gpsLoading = gpsLoading,
                            gpsError = gpsError,
                            onDetectGps = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            onOpenStateDropdown = {
                                stateSearchQuery = ""
                                step = LocationPickerStep.PICK_STATE
                            },
                            onOpenDistrictDropdown = {
                                districtSearchQuery = ""
                                if (selectedStateObj != null) {
                                    step = LocationPickerStep.PICK_DISTRICT
                                } else {
                                    stateSearchQuery = ""
                                    step = LocationPickerStep.PICK_STATE
                                }
                            },
                            quickSearchQuery = quickSearchQuery,
                            onQuickSearchQueryChange = { quickSearchQuery = it },
                            onSelectPopularOrSearch = { loc ->
                                onLocationSelected(
                                    ResolvedLocation(
                                        latitude = loc.latitude,
                                        longitude = loc.longitude,
                                        city = loc.city,
                                        district = loc.district,
                                        state = loc.state,
                                        pinCode = loc.pinCode,
                                        fromGps = false
                                    )
                                )
                                onDismiss()
                            },
                            onApplySelected = {
                                val dist = selectedDistrict ?: return@LocationPickerHomeStep
                                onLocationSelected(
                                    ResolvedLocation(
                                        latitude = dist.latitude,
                                        longitude = dist.longitude,
                                        city = dist.city,
                                        district = dist.district,
                                        state = dist.state,
                                        pinCode = dist.pinCode,
                                        fromGps = false
                                    )
                                )
                                onDismiss()
                            },
                            onDismiss = onDismiss
                        )
                    }

                    LocationPickerStep.PICK_STATE -> {
                        StateSelectorStep(
                            selectedStateName = selectedStateObj?.name,
                            searchQuery = stateSearchQuery,
                            onSearchQueryChange = { stateSearchQuery = it },
                            filterMode = stateFilterMode,
                            onFilterModeChange = { stateFilterMode = it },
                            onSelectState = { pickedState ->
                                if (!pickedState.name.equals(selectedStateName, ignoreCase = true)) {
                                    selectedStateName = pickedState.name
                                    selectedDistrict = null
                                } else {
                                    selectedStateName = pickedState.name
                                }
                                districtSearchQuery = ""
                                // Auto-advance smoothly into Step 2 (District dropdown for the chosen state)
                                step = LocationPickerStep.PICK_DISTRICT
                            },
                            onBack = { step = LocationPickerStep.HOME },
                            onDismiss = onDismiss
                        )
                    }

                    LocationPickerStep.PICK_DISTRICT -> {
                        val stateObj = selectedStateObj
                        if (stateObj == null) {
                            step = LocationPickerStep.PICK_STATE
                        } else {
                            DistrictSelectorStep(
                                state = stateObj,
                                selectedDistrictName = selectedDistrict?.district,
                                searchQuery = districtSearchQuery,
                                onSearchQueryChange = { districtSearchQuery = it },
                                onChangeState = {
                                    stateSearchQuery = ""
                                    step = LocationPickerStep.PICK_STATE
                                },
                                onSelectDistrict = { dist ->
                                    selectedDistrict = IndianCityCoord(
                                        city = dist.name,
                                        district = dist.name,
                                        state = stateObj.name,
                                        pinCode = dist.pinCode,
                                        latitude = dist.latitude,
                                        longitude = dist.longitude
                                    )
                                    step = LocationPickerStep.HOME
                                },
                                onBack = { step = LocationPickerStep.HOME },
                                onDismiss = onDismiss
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationPickerHomeStep(
    currentLocation: ResolvedLocation,
    selectedStateObj: IndianStateOrUt?,
    selectedDistrict: IndianCityCoord?,
    totalDistricts: Int,
    mode: LocationPickerMode,
    onModeChange: (LocationPickerMode) -> Unit,
    gpsLoading: Boolean,
    gpsError: String?,
    onDetectGps: () -> Unit,
    onOpenStateDropdown: () -> Unit,
    onOpenDistrictDropdown: () -> Unit,
    quickSearchQuery: String,
    onQuickSearchQueryChange: (String) -> Unit,
    onSelectPopularOrSearch: (IndianCityCoord) -> Unit,
    onApplySelected: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        // Editorial header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(semantic.heroStart, semantic.heroEnd)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = semantic.goldBright,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Select Discovery Location",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "28 States, 8 UTs • $totalDistricts Districts across India",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("location_close_icon_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close location picker",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Active location chip
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (semantic.isDark) 0.4f else 0.55f),
            border = BorderStroke(0.8.dp, semantic.goldBorder.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (currentLocation.fromGps) Icons.Filled.GpsFixed else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (currentLocation.fromGps) MaterialTheme.colorScheme.primary else semantic.success,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = buildString {
                        append("Current: ")
                        append(currentLocation.city)
                        if (currentLocation.state.isNotBlank()) append(", ${currentLocation.state}")
                        if (currentLocation.pinCode.isNotBlank()) append(" • ${currentLocation.pinCode}")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (currentLocation.fromGps) {
                    PremiumStatusPill(
                        label = "GPS",
                        foreground = MaterialTheme.colorScheme.primary,
                        background = MaterialTheme.colorScheme.surface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // GPS Detection CTA
        Button(
            onClick = onDetectGps,
            enabled = !gpsLoading,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = semantic.heroMid,
                contentColor = semantic.onHero
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("use_gps_location_button")
        ) {
            if (gpsLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = semantic.goldBright,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Fetching GPS Coordinates...",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.MyLocation,
                    contentDescription = null,
                    tint = semantic.goldBright,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Detect Current Location (GPS)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = "Optional GPS is used on-demand only to calculate distance to advocate offices.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        AnimatedVisibility(visible = gpsError != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(10.dp),
                color = semantic.errorBg,
                border = BorderStroke(0.8.dp, semantic.error.copy(alpha = 0.35f))
            ) {
                Text(
                    text = gpsError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.error,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Segmented mode toggle: Cascading State & District vs Quick Search
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(0.8.dp, semantic.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ModeSegmentButton(
                    label = "State & District",
                    icon = Icons.Outlined.Map,
                    selected = mode == LocationPickerMode.DROPDOWN,
                    onClick = { onModeChange(LocationPickerMode.DROPDOWN) },
                    testTag = "location_mode_dropdown",
                    modifier = Modifier.weight(1f)
                )
                ModeSegmentButton(
                    label = "Quick Search",
                    icon = Icons.Outlined.Search,
                    selected = mode == LocationPickerMode.SEARCH,
                    onClick = { onModeChange(LocationPickerMode.SEARCH) },
                    testTag = "location_mode_search",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Mode content
        AnimatedContent(
            targetState = mode,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "location_mode_content",
            modifier = Modifier.weight(1f, fill = false)
        ) { activeMode ->
            if (activeMode == LocationPickerMode.DROPDOWN) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Step 1: State / UT dropdown selector
                    LocationDropdownTrigger(
                        stepLabel = "1. State / Union Territory",
                        valueText = selectedStateObj?.name,
                        placeholder = "Select State or Union Territory",
                        supportingBadge = selectedStateObj?.let {
                            if (it.isUnionTerritory) "UT • ${it.districts.size}" else "STATE • ${it.districts.size}"
                        },
                        supportingSubtext = selectedStateObj?.let { "Capital: ${it.capital}" },
                        leadingIcon = Icons.Outlined.Map,
                        enabled = true,
                        isHighlighted = selectedStateObj != null,
                        testTag = "state_dropdown_trigger",
                        onClick = onOpenStateDropdown
                    )

                    // Step 2: District / City dropdown selector (cascading from selected State/UT)
                    LocationDropdownTrigger(
                        stepLabel = "2. District / City",
                        valueText = selectedDistrict?.city,
                        placeholder = if (selectedStateObj != null) {
                            "Choose from ${selectedStateObj.districts.size} districts in ${selectedStateObj.name}"
                        } else {
                            "Select a State / UT first"
                        },
                        supportingBadge = selectedDistrict?.let { "PIN ${it.pinCode}" },
                        supportingSubtext = when {
                            selectedDistrict != null -> "Ready to apply • ${selectedDistrict.state}"
                            selectedStateObj != null -> "Tap to load ${selectedStateObj.districts.size} districts & cities"
                            else -> "District list loads automatically after selecting a state"
                        },
                        leadingIcon = Icons.Outlined.LocationCity,
                        enabled = selectedStateObj != null,
                        isHighlighted = selectedDistrict != null,
                        testTag = "district_dropdown_trigger",
                        onClick = onOpenDistrictDropdown
                    )

                    // Popular Indian cities 1-tap strip
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Popular Legal Hubs",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(end = 4.dp)
                        ) {
                            items(
                                items = IndiaLocationDirectory.majorCities,
                                key = { "${it.state}_${it.city}" }
                            ) { hub ->
                                val isHubSelected = hub.city.equals(selectedDistrict?.city, ignoreCase = true) &&
                                    hub.state.equals(selectedStateObj?.name, ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable { onSelectPopularOrSearch(hub) }
                                        .testTag("popular_city_chip_${hub.city.lowercase().replace(" ", "_")}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isHubSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isHubSelected) semantic.gold else semantic.cardBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = hub.city,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isHubSelected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Selected preview summary banner
                    if (selectedDistrict != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = semantic.successBg.copy(alpha = if (semantic.isDark) 0.5f else 0.72f),
                            border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = semantic.success,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Selected: ${selectedDistrict.city}, ${selectedDistrict.state} (${selectedDistrict.pinCode})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semantic.success,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                // Quick search mode across all 28 States, 8 UTs, and all districts/cities/PINs
                val searchResults = remember(quickSearchQuery) {
                    IndiaLocationDirectory.searchLocations(quickSearchQuery, limit = 50)
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = quickSearchQuery,
                        onValueChange = onQuickSearchQueryChange,
                        placeholder = { Text("Search city, district, state or PIN...") },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (quickSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onQuickSearchQueryChange("") }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("location_quick_search_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (quickSearchQuery.isBlank()) {
                            "Major Cities • Type to search all $totalDistricts Indian districts"
                        } else {
                            "${searchResults.size} result${if (searchResults.size == 1) "" else "s"} found"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (searchResults.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocationCity,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = "No location matched \"$quickSearchQuery\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Try a district name, state, city alias or 6-digit PIN.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 240.dp)
                                .testTag("location_quick_search_list")
                        ) {
                            items(
                                items = searchResults,
                                key = { "${it.state}|${it.city}|${it.pinCode}" }
                            ) { loc ->
                                val isCurrent = loc.city.equals(currentLocation.city, ignoreCase = true) &&
                                    loc.state.equals(currentLocation.state, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clickable { onSelectPopularOrSearch(loc) }
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isCurrent) semantic.successBg
                                                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.LocationCity,
                                                contentDescription = null,
                                                tint = if (isCurrent) semantic.success else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${loc.city}, ${loc.state}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "PIN ${loc.pinCode}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (isCurrent) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = semantic.success,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = semantic.cardBorder)
        Spacer(modifier = Modifier.height(12.dp))

        // Footer CTA buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = AppDesignTokens.InputShape,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier
                    .weight(0.42f)
                    .height(48.dp)
                    .testTag("location_cancel_button")
            ) {
                Text(
                    text = "Close",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (mode == LocationPickerMode.DROPDOWN) {
                Button(
                    onClick = onApplySelected,
                    enabled = selectedDistrict != null,
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(0.58f)
                        .height(48.dp)
                        .testTag("location_apply_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Apply Location",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StateSelectorStep(
    selectedStateName: String?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    filterMode: StateFilterMode,
    onFilterModeChange: (StateFilterMode) -> Unit,
    onSelectState: (IndianStateOrUt) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val filteredStates = remember(searchQuery, filterMode) {
        IndiaLocationDirectory.filterStates(searchQuery, filterMode)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("state_picker_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Select State / UT",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Step 1 of 2 • 28 States & 8 Union Territories",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search state, UT, capital or district...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = AppDesignTokens.InputShape,
            colors = AppDesignTokens.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("state_search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Filter pills: All (36), States (28), UTs (8)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(StateFilterMode.entries) { entry ->
                val active = filterMode == entry
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { onFilterModeChange(entry) }
                        .testTag("state_filter_${entry.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (active) semantic.gold else semantic.cardBorder
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 420.dp)
                .testTag("state_dropdown_list")
        ) {
            if (filteredStates.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No State or UT matches \"$searchQuery\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(
                    items = filteredStates,
                    key = { it.name }
                ) { st ->
                    val isSelected = st.name.equals(selectedStateName, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .clickable { onSelectState(st) }
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                else Color.Transparent
                            )
                            .padding(horizontal = 8.dp, vertical = 9.dp)
                            .testTag("state_option_${st.code.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (st.isUnionTerritory) semantic.goldBg.copy(alpha = 0.85f)
                                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = st.code,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (st.isUnionTerritory) semantic.onGoldBg else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = st.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (st.isUnionTerritory) {
                                    Surface(
                                        color = semantic.goldBg,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "UT",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.onGoldBg,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Capital: ${st.capital} • ${st.districts.size} district${if (st.districts.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected",
                                tint = semantic.success,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.55f))
                }
            }
        }
    }
}

@Composable
private fun DistrictSelectorStep(
    state: IndianStateOrUt,
    selectedDistrictName: String?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onChangeState: () -> Unit,
    onSelectDistrict: (IndianDistrictSpec) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val filteredDistricts = remember(state.name, searchQuery) {
        val q = IndiaLocationDirectory.normalize(searchQuery)
        val sorted = state.districts.sortedBy { it.name.lowercase() }
        if (q.isEmpty()) {
            sorted
        } else {
            sorted.filter { dist ->
                IndiaLocationDirectory.normalize(dist.name).contains(q) ||
                    dist.pinCode.contains(q) ||
                    dist.aliases.any { IndiaLocationDirectory.normalize(it).contains(q) }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("district_picker_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Step 2 of 2 • ${state.districts.size} district${if (state.districts.size == 1) "" else "s"} loaded",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onChangeState,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("district_change_state_button")
            ) {
                Text("Change", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search district, city or PIN in ${state.code}...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = AppDesignTokens.InputShape,
            colors = AppDesignTokens.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("district_search_input")
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (searchQuery.isBlank()) {
                "Showing all ${filteredDistricts.size} districts in ${state.name}"
            } else {
                "${filteredDistricts.size} matching district${if (filteredDistricts.size == 1) "" else "s"}"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 430.dp)
                .testTag("district_dropdown_list")
        ) {
            if (filteredDistricts.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No district in ${state.name} matches \"$searchQuery\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(
                    items = filteredDistricts,
                    key = { "${state.code}_${it.name}" }
                ) { dist ->
                    val isSelected = dist.name.equals(selectedDistrictName, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { onSelectDistrict(dist) }
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                else Color.Transparent
                            )
                            .padding(horizontal = 8.dp, vertical = 9.dp)
                            .testTag("district_option_${dist.name.lowercase().replace(" ", "_")}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) semantic.successBg
                                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationCity,
                                contentDescription = null,
                                tint = if (isSelected) semantic.success else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = dist.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (dist.isMajorCity) {
                                    Surface(
                                        color = semantic.goldBg,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "HUB",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.onGoldBg,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            val aliasHint = if (dist.aliases.isNotEmpty()) {
                                " • ${dist.aliases.take(2).joinToString(", ")}"
                            } else {
                                ""
                            }
                            Text(
                                text = "PIN ${dist.pinCode}$aliasHint",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected",
                                tint = semantic.success,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.55f))
                }
            }
        }
    }
}

@Composable
private fun ModeSegmentButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) semantic.cardSurface else Color.Transparent,
        shadowElevation = if (selected && !semantic.isDark) 1.5.dp else 0.dp,
        border = if (selected) BorderStroke(0.8.dp, semantic.goldBorder.copy(alpha = 0.6f)) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LocationDropdownTrigger(
    stepLabel: String,
    valueText: String?,
    placeholder: String,
    supportingBadge: String?,
    supportingSubtext: String?,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    isHighlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = if (enabled) {
            if (isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (semantic.isDark) 0.25f else 0.22f)
            else MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        border = BorderStroke(
            width = if (isHighlighted && enabled) 1.4.dp else 1.dp,
            color = when {
                !enabled -> semantic.cardBorder.copy(alpha = 0.55f)
                isHighlighted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                else -> semantic.cardBorder
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (isHighlighted && enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stepLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!supportingBadge.isNullOrBlank()) {
                        Surface(
                            color = semantic.goldBg.copy(alpha = if (semantic.isDark) 0.7f else 0.9f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = supportingBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onGoldBg,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = valueText ?: placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (valueText != null) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        valueText != null -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!supportingSubtext.isNullOrBlank()) {
                    Text(
                        text = supportingSubtext,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Open dropdown",
                tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Reusable cascading State / UT -> District / City selector pair for forms across the app.
 */
@Composable
fun StateDistrictDropdownPair(
    selectedState: String,
    selectedDistrict: String,
    onStateChanged: (String) -> Unit,
    onDistrictChanged: (IndianCityCoord) -> Unit,
    modifier: Modifier = Modifier
) {
    var activePicker by remember { mutableStateOf<LocationPickerStep?>(null) }
    var stateQuery by remember { mutableStateOf("") }
    var stateFilter by remember { mutableStateOf(StateFilterMode.ALL) }
    var districtQuery by remember { mutableStateOf("") }

    val stateObj = remember(selectedState) { IndiaLocationDirectory.findState(selectedState) }
    val districtObj = remember(selectedState, selectedDistrict) {
        if (selectedDistrict.isBlank() || stateObj == null) null
        else stateObj.districts.firstOrNull {
            it.name.equals(selectedDistrict, ignoreCase = true) ||
                it.aliases.any { a -> a.equals(selectedDistrict, ignoreCase = true) }
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LocationDropdownTrigger(
            stepLabel = "State / Union Territory",
            valueText = stateObj?.name ?: selectedState.takeIf { it.isNotBlank() },
            placeholder = "Select State / UT",
            supportingBadge = stateObj?.let { if (it.isUnionTerritory) "UT • ${it.districts.size}" else "${it.districts.size}" },
            supportingSubtext = stateObj?.let { "Capital: ${it.capital}" },
            leadingIcon = Icons.Outlined.Map,
            enabled = true,
            isHighlighted = stateObj != null,
            testTag = "form_state_dropdown",
            onClick = {
                stateQuery = ""
                activePicker = LocationPickerStep.PICK_STATE
            }
        )
        LocationDropdownTrigger(
            stepLabel = "District / City",
            valueText = districtObj?.name ?: selectedDistrict.takeIf { it.isNotBlank() },
            placeholder = if (stateObj != null) "Select District in ${stateObj.name}" else "Select a State first",
            supportingBadge = districtObj?.let { "PIN ${it.pinCode}" },
            supportingSubtext = stateObj?.let { "${it.districts.size} districts available" },
            leadingIcon = Icons.Outlined.LocationCity,
            enabled = stateObj != null,
            isHighlighted = districtObj != null,
            testTag = "form_district_dropdown",
            onClick = {
                districtQuery = ""
                activePicker = LocationPickerStep.PICK_DISTRICT
            }
        )
    }

    val openStep = activePicker
    if (openStep != null) {
        Dialog(
            onDismissRequest = { activePicker = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 460.dp)
                    .heightIn(max = 600.dp)
                    .imePadding(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.appColors.cardSurface,
                border = BorderStroke(1.dp, MaterialTheme.appColors.goldBorder.copy(alpha = 0.5f))
            ) {
                when (openStep) {
                    LocationPickerStep.PICK_STATE -> StateSelectorStep(
                        selectedStateName = stateObj?.name,
                        searchQuery = stateQuery,
                        onSearchQueryChange = { stateQuery = it },
                        filterMode = stateFilter,
                        onFilterModeChange = { stateFilter = it },
                        onSelectState = { st ->
                            onStateChanged(st.name)
                            districtQuery = ""
                            activePicker = LocationPickerStep.PICK_DISTRICT
                        },
                        onBack = { activePicker = null },
                        onDismiss = { activePicker = null }
                    )

                    LocationPickerStep.PICK_DISTRICT -> {
                        val st = stateObj
                        if (st != null) {
                            DistrictSelectorStep(
                                state = st,
                                selectedDistrictName = districtObj?.name,
                                searchQuery = districtQuery,
                                onSearchQueryChange = { districtQuery = it },
                                onChangeState = {
                                    stateQuery = ""
                                    activePicker = LocationPickerStep.PICK_STATE
                                },
                                onSelectDistrict = { dist ->
                                    onDistrictChanged(
                                        IndianCityCoord(
                                            city = dist.name,
                                            district = dist.name,
                                            state = st.name,
                                            pinCode = dist.pinCode,
                                            latitude = dist.latitude,
                                            longitude = dist.longitude
                                        )
                                    )
                                    activePicker = null
                                },
                                onBack = { activePicker = null },
                                onDismiss = { activePicker = null }
                            )
                        } else {
                            activePicker = LocationPickerStep.PICK_STATE
                        }
                    }

                    LocationPickerStep.HOME -> activePicker = null
                }
            }
        }
    }
}
