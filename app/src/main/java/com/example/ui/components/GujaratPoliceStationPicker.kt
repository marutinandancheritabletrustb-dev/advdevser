package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.GujaratPoliceStation
import com.example.core.GujaratPoliceStationDirectory
import com.example.core.PoliceStationUnit
import com.example.ui.theme.appColors

/**
 * Clickable field that opens the searchable Gujarat District -> Police Station picker dialog
 * (with manual entry fallback for rural outposts or non-Gujarat police stations).
 */
@Composable
fun GujaratPoliceStationPickerField(
    label: String = "Police Station (if criminal)",
    selectedValue: String,
    defaultDistrict: String = "",
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "police_station_picker_field"
) {
    val semantic = MaterialTheme.appColors
    var dialogOpen by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable { dialogOpen = true }
            .testTag(testTag),
        shape = AppDesignTokens.InputShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selectedValue.isNotBlank()) 1.3.dp else 1.dp,
            color = if (selectedValue.isNotBlank()) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else semantic.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.LocalPolice,
                contentDescription = null,
                tint = if (selectedValue.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
                Text(
                    text = selectedValue.ifBlank { "Tap to select Gujarat police station or type manually" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selectedValue.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selectedValue.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selectedValue.isNotBlank()) {
                IconButton(
                    onClick = { onSelected("") },
                    modifier = Modifier.testTag("${testTag}_clear")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear police station",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = "Open police station list",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }

    if (dialogOpen) {
        GujaratPoliceStationPickerDialog(
            selectedValue = selectedValue,
            defaultDistrict = defaultDistrict,
            onSelected = {
                onSelected(it)
                dialogOpen = false
            },
            onDismiss = { dialogOpen = false }
        )
    }
}

@Composable
fun GujaratPoliceStationPickerDialog(
    selectedValue: String,
    defaultDistrict: String = "",
    onSelected: (String) -> Unit,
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
                .widthIn(max = 480.dp)
                .heightIn(max = 660.dp)
                .testTag("gujarat_police_station_dialog"),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gujarat Police Stations",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${GujaratPoliceStationDirectory.totalCount} stations across all 33 districts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close police station picker")
                    }
                }

                Spacer(Modifier.height(6.dp))

                GujaratPoliceStationBrowserContent(
                    selectedValue = selectedValue,
                    defaultDistrict = defaultDistrict,
                    allowManualEntry = true,
                    onStationPicked = onSelected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

/**
 * Reusable searchable Gujarat District -> Police Station list browser.
 * Used in both GujaratPoliceStationPickerDialog and LegalReferenceQuickDialog.
 */
@Composable
fun GujaratPoliceStationBrowserContent(
    selectedValue: String = "",
    defaultDistrict: String = "",
    allowManualEntry: Boolean = false,
    onStationPicked: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    var selectedDistrict by remember(defaultDistrict) {
        mutableStateOf(GujaratPoliceStationDirectory.matchDistrict(defaultDistrict).orEmpty())
    }
    var selectedUnit by remember { mutableStateOf<PoliceStationUnit?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showDistrictPicker by remember { mutableStateOf(false) }

    val allUnitsCount = remember(searchQuery, selectedDistrict) {
        GujaratPoliceStationDirectory.search(
            query = searchQuery,
            district = selectedDistrict,
            unit = null
        ).size
    }
    val filteredStations = remember(searchQuery, selectedDistrict, selectedUnit) {
        GujaratPoliceStationDirectory.search(
            query = searchQuery,
            district = selectedDistrict,
            unit = selectedUnit
        )
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // District dropdown selector
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { showDistrictPicker = true }
                .testTag("gj_ps_district_dropdown"),
            shape = AppDesignTokens.InputShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                1.dp,
                if (selectedDistrict.isNotBlank()) MaterialTheme.colorScheme.primary else semantic.cardBorder
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "District (Gujarat)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (selectedDistrict.isBlank()) "All 33 Gujarat Districts" else selectedDistrict,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selectedDistrict.isNotBlank()) {
                    IconButton(onClick = { selectedDistrict = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Show all districts", modifier = Modifier.size(18.dp))
                    }
                }
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = "Select Gujarat district",
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }

        // Unit filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedUnit == null,
                onClick = { selectedUnit = null },
                label = { Text("All ($allUnitsCount)") },
                modifier = Modifier.heightIn(min = 48.dp)
            )
            PoliceStationUnit.entries.forEach { unit ->
                FilterChip(
                    selected = selectedUnit == unit,
                    onClick = { selectedUnit = if (selectedUnit == unit) null else unit },
                    label = { Text(unit.shortLabel) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        // Search box
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search station, town, cyber, mahila...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = AppDesignTokens.InputShape,
            colors = AppDesignTokens.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gj_ps_search_input")
        )

        // Manual / custom station fallback when user types a station not listed
        if (allowManualEntry && onStationPicked != null && searchQuery.trim().length >= 3) {
            OutlinedButton(
                onClick = {
                    val custom = if (selectedDistrict.isNotBlank() && !searchQuery.contains(selectedDistrict, ignoreCase = true)) {
                        "${searchQuery.trim()}, $selectedDistrict"
                    } else {
                        searchQuery.trim()
                    }
                    onStationPicked(custom)
                },
                shape = AppDesignTokens.InputShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("gj_ps_use_custom_btn")
            ) {
                Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Use \"${searchQuery.trim()}\" manually",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (filteredStations.isEmpty()) {
                item(key = "__empty__") {
                    Text(
                        text = "No station matched. Clear filters or tap above to enter manually.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                items(
                    filteredStations,
                    key = { "${it.district}|${it.name}" }
                ) { station ->
                    PoliceStationListRow(
                        station = station,
                        isSelected = selectedValue.isNotBlank() &&
                            (selectedValue.equals(station.storageValue, ignoreCase = true) ||
                                selectedValue.equals(station.name, ignoreCase = true)),
                        clickable = onStationPicked != null,
                        onClick = { onStationPicked?.invoke(station.storageValue) }
                    )
                    HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.45f))
                }
            }
        }

        Text(
            text = "Covers major City, Taluka, GIDC/Marine, Mahila & Cyber Crime stations across all 33 Gujarat districts. Rural outposts or other states can be typed manually.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (showDistrictPicker) {
        GujaratDistrictFilterDialog(
            selectedDistrict = selectedDistrict,
            onPicked = {
                selectedDistrict = it
                showDistrictPicker = false
            },
            onDismiss = { showDistrictPicker = false }
        )
    }
}

@Composable
private fun PoliceStationListRow(
    station: GujaratPoliceStation,
    isSelected: Boolean,
    clickable: Boolean,
    onClick: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .let { if (clickable) it.clickable(onClick = onClick) else it },
        shape = AppDesignTokens.InputShape,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = station.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOf(station.district, station.zoneOrSubDivision).filter { it.isNotBlank() }.distinct().joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            PremiumStatusPill(
                label = station.unit.shortLabel,
                foreground = when (station.unit) {
                    PoliceStationUnit.CYBER -> semantic.info
                    PoliceStationUnit.MAHILA -> semantic.gold
                    PoliceStationUnit.CITY -> MaterialTheme.colorScheme.primary
                    PoliceStationUnit.SPECIAL -> semantic.warning
                    PoliceStationUnit.RURAL -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                background = when (station.unit) {
                    PoliceStationUnit.CYBER -> semantic.infoBg
                    PoliceStationUnit.MAHILA -> semantic.goldBg
                    PoliceStationUnit.CITY -> MaterialTheme.colorScheme.primaryContainer
                    PoliceStationUnit.SPECIAL -> semantic.warningBg
                    PoliceStationUnit.RURAL -> MaterialTheme.colorScheme.surfaceVariant
                }
            )
            if (isSelected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun GujaratDistrictFilterDialog(
    selectedDistrict: String,
    onPicked: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var q by remember { mutableStateOf("") }
    val districts = remember(q) {
        val norm = q.trim().lowercase()
        if (norm.isEmpty()) GujaratPoliceStationDirectory.districts
        else GujaratPoliceStationDirectory.districts.filter { it.lowercase().contains(norm) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .widthIn(max = 420.dp)
                .heightIn(max = 560.dp),
            shape = RoundedCornerShape(24.dp),
            color = semantic.cardSurface,
            border = BorderStroke(1.dp, semantic.goldBorder.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Select Gujarat District",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close district selector")
                    }
                }
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text("Search district...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    item(key = "__all_gj__") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onPicked("") },
                            color = if (selectedDistrict.isBlank()) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                            shape = AppDesignTokens.InputShape
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("All 33 Districts", fontWeight = FontWeight.Bold)
                                Text(
                                    "${GujaratPoliceStationDirectory.totalCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.5f))
                    }
                    items(districts, key = { it }) { dist ->
                        val count = GujaratPoliceStationDirectory.stationsForDistrict(dist).size
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onPicked(dist) },
                            color = if (selectedDistrict.equals(dist, ignoreCase = true)) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                            shape = AppDesignTokens.InputShape
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = dist,
                                    fontWeight = if (selectedDistrict.equals(dist, ignoreCase = true)) FontWeight.Bold else FontWeight.Normal
                                )
                                Text(
                                    text = "$count stations",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Searchable District selector dialog listing all 33 official Gujarat districts with station
 * counts, plus optional extra non-Gujarat districts present in platform matters.
 */
@Composable
fun GujaratDistrictPickerDialog(
    selectedDistrict: String,
    extraDistricts: List<String> = emptyList(),
    onPicked: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var searchQuery by remember { mutableStateOf("") }
    val filteredGujarat = remember(searchQuery) {
        val norm = searchQuery.trim().lowercase()
        if (norm.isEmpty()) GujaratPoliceStationDirectory.districts
        else GujaratPoliceStationDirectory.districts.filter { it.lowercase().contains(norm) }
    }
    val filteredExtras = remember(searchQuery, extraDistricts) {
        val norm = searchQuery.trim().lowercase()
        val gjSet = GujaratPoliceStationDirectory.districts.map { it.lowercase() }.toSet()
        extraDistricts
            .filter { it.isNotBlank() && it.lowercase() !in gjSet }
            .distinctBy { it.lowercase() }
            .filter { norm.isEmpty() || it.lowercase().contains(norm) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 440.dp)
                .heightIn(max = 580.dp)
                .testTag("qb_district_picker_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = semantic.cardSurface,
            border = BorderStroke(1.dp, semantic.goldBorder.copy(alpha = 0.55f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Select District",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "33 Gujarat districts • ${GujaratPoliceStationDirectory.totalCount} police stations",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close district selector")
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search district (e.g., Surat, Ahmedabad)...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("qb_district_search_input")
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    item(key = "__all_districts__") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onPicked("") },
                            color = if (selectedDistrict.isBlank()) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                            shape = AppDesignTokens.InputShape
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("All Districts (No Filter)", fontWeight = FontWeight.Bold)
                                if (selectedDistrict.isBlank()) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.5f))
                    }

                    if (filteredGujarat.isNotEmpty()) {
                        item(key = "__hdr_gj__") {
                            Text(
                                text = "GUJARAT DISTRICTS (${filteredGujarat.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 4.dp)
                            )
                        }
                        items(filteredGujarat, key = { "gj_$it" }) { dist ->
                            val count = GujaratPoliceStationDirectory.stationsForDistrict(dist).size
                            val isSelected = selectedDistrict.equals(dist, ignoreCase = true)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { onPicked(dist) },
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                                shape = AppDesignTokens.InputShape
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = dist,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "$count stations",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredExtras.isNotEmpty()) {
                        item(key = "__hdr_other__") {
                            Text(
                                text = "OTHER DISTRICTS IN MATTERS (${filteredExtras.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 4.dp)
                            )
                        }
                        items(filteredExtras, key = { "ext_$it" }) { dist ->
                            val isSelected = selectedDistrict.equals(dist, ignoreCase = true)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { onPicked(dist) },
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                                shape = AppDesignTokens.InputShape
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = dist,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Manual PS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (filteredGujarat.isEmpty() && filteredExtras.isEmpty()) {
                        item(key = "__empty_dist__") {
                            Text(
                                text = "No matching district found.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

/**
 * District-locked Police Station selector dialog used in Admin Query Builder when Criminal is selected.
 * Automatically shows only the police stations belonging to the selected district, with unit chips,
 * live search, clear option, and manual fallback entry for rural outposts or other states.
 */
@Composable
fun GujaratDistrictPoliceStationDialog(
    district: String,
    selectedPoliceStation: String,
    onSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val matchedDistrict = remember(district) { GujaratPoliceStationDirectory.matchDistrict(district) }
    val districtStations = remember(matchedDistrict) {
        if (matchedDistrict == null) emptyList()
        else GujaratPoliceStationDirectory.stationsForDistrict(matchedDistrict)
    }
    val availableUnits = remember(districtStations) {
        PoliceStationUnit.entries.filter { u -> districtStations.any { it.unit == u } }
    }

    var selectedUnit by remember(district) { mutableStateOf<PoliceStationUnit?>(null) }
    var searchQuery by remember(district) { mutableStateOf("") }

    val filteredStations = remember(searchQuery, matchedDistrict, selectedUnit) {
        if (matchedDistrict == null) emptyList()
        else GujaratPoliceStationDirectory.search(
            query = searchQuery,
            district = matchedDistrict,
            unit = selectedUnit
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 480.dp)
                .heightIn(max = 640.dp)
                .testTag("qb_police_station_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = semantic.cardSurface,
            border = BorderStroke(1.dp, semantic.goldBorder.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${matchedDistrict ?: district} Police Stations",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (districtStations.isNotEmpty()) {
                                "${districtStations.size} official stations in $matchedDistrict"
                            } else {
                                "No offline directory for $district • Enter station manually"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close police station picker")
                    }
                }

                if (availableUnits.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedUnit == null,
                            onClick = { selectedUnit = null },
                            label = { Text("All (${districtStations.size})") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        availableUnits.forEach { unit ->
                            val cnt = districtStations.count { it.unit == unit }
                            FilterChip(
                                selected = selectedUnit == unit,
                                onClick = { selectedUnit = if (selectedUnit == unit) null else unit },
                                label = { Text("${unit.shortLabel} ($cnt)") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            if (districtStations.isNotEmpty()) "Search station in $matchedDistrict..."
                            else "Type police station name..."
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qb_ps_search_input")
                )

                if (searchQuery.trim().length >= 3) {
                    OutlinedButton(
                        onClick = {
                            val label = if (district.isNotBlank() && !searchQuery.contains(district, ignoreCase = true)) {
                                "${searchQuery.trim()}, ${matchedDistrict ?: district}"
                            } else {
                                searchQuery.trim()
                            }
                            onSelected(label)
                        },
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("qb_ps_use_custom_btn")
                    ) {
                        Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Filter by \"${searchQuery.trim()}\"",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    item(key = "__all_ps__") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onSelected("") },
                            shape = AppDesignTokens.InputShape,
                            color = if (selectedPoliceStation.isBlank()) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "All Stations in ${matchedDistrict ?: district}",
                                    fontWeight = FontWeight.Bold
                                )
                                if (selectedPoliceStation.isBlank()) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.5f))
                    }

                    if (filteredStations.isEmpty()) {
                        item(key = "__empty_ps__") {
                            Text(
                                text = if (districtStations.isNotEmpty()) {
                                    "No police station matched. Clear search or tap above to filter manually."
                                } else {
                                    "Type at least 3 characters above to filter by a custom police station name."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        items(
                            filteredStations,
                            key = { "${it.district}|${it.name}" }
                        ) { station ->
                            PoliceStationListRow(
                                station = station,
                                isSelected = selectedPoliceStation.isNotBlank() &&
                                    (selectedPoliceStation.equals(station.storageValue, ignoreCase = true) ||
                                        selectedPoliceStation.equals(station.name, ignoreCase = true)),
                                clickable = true,
                                onClick = { onSelected(station.storageValue) }
                            )
                            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.45f))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}
