package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.CourtTier
import com.example.core.IndianCaseType
import com.example.core.IndianCaseTypeCatalog
import com.example.ui.theme.appColors

fun iconForCourtTier(tier: CourtTier): ImageVector = when (tier) {
    CourtTier.ALL -> Icons.Filled.Gavel
    CourtTier.SUPREME_COURT -> Icons.Filled.AccountBalance
    CourtTier.HIGH_COURT -> Icons.Filled.Balance
    CourtTier.DISTRICT_COURT -> Icons.Filled.Description
    CourtTier.CRIMINAL_SPECIAL -> Icons.Filled.Shield
    CourtTier.FAMILY_MACT -> Icons.Filled.Groups
    CourtTier.TRIBUNALS -> Icons.Filled.BusinessCenter
}

/**
 * Premium Home Screen section replacing the legacy flat Civil/Criminal/Family chip grid.
 * Features:
 * - Searchable multi-select dropdown for official Supreme Court (2025) & eCourts case types
 * - Distinct Court Tier quick-launch cards (SCI, High Courts, District eCourts, Criminal, Family/MACT, Tribunals)
 * - Toggleable popular case-type quick picks with instant "Find Matching Counsel" action
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreLegalServicesCard(
    title: String,
    onFindCounselForCaseTypes: (Set<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    var selectedValues by remember { mutableStateOf<Set<String>>(emptySet()) }
    var dialogOpen by remember { mutableStateOf(false) }
    var initialTier by remember { mutableStateOf(CourtTier.ALL) }

    val homeTiers = remember {
        listOf(
            CourtTier.SUPREME_COURT,
            CourtTier.HIGH_COURT,
            CourtTier.DISTRICT_COURT,
            CourtTier.CRIMINAL_SPECIAL,
            CourtTier.FAMILY_MACT,
            CourtTier.TRIBUNALS
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PremiumSectionHeader(
            title = title,
            subtitle = "Supreme Court (2025) & eCourts case classifications",
            trailing = {
                PremiumStatusPill(
                    label = "${IndianCaseTypeCatalog.totalCount} Types",
                    foreground = semantic.onGoldBg,
                    background = semantic.goldBg
                )
            }
        )

        PremiumSurfaceCard(
            accentBorder = semantic.goldBorder.copy(alpha = 0.72f),
            contentPadding = PaddingValues(14.dp)
        ) {
            // Multi-select searchable dropdown trigger
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable {
                        initialTier = CourtTier.ALL
                        dialogOpen = true
                    }
                    .testTag("home_case_type_dropdown"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (selectedValues.isNotEmpty()) 1.4.dp else 1.dp,
                    color = if (selectedValues.isNotEmpty()) MaterialTheme.colorScheme.primary else semantic.cardBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedValues.isEmpty()) {
                                "Select Case Types (Multi-Select)"
                            } else {
                                "${selectedValues.size} case type${if (selectedValues.size == 1) "" else "s"} selected"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (selectedValues.isEmpty()) {
                                "Search SLP(C), WP(C), Bail, HMA, NI 138, RERA, NCLT..."
                            } else {
                                selectedValues.take(3).joinToString(", ") {
                                    IndianCaseTypeCatalog.shortLabelFor(it)
                                } + if (selectedValues.size > 3) " +${selectedValues.size - 3}" else ""
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (selectedValues.isNotEmpty()) {
                        PremiumStatusPill(
                            label = "${selectedValues.size}",
                            foreground = MaterialTheme.colorScheme.onPrimary,
                            background = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Open case type selector",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Court tier quick browser strip
            Text(
                text = "Browse by Court / Forum",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(homeTiers, key = { it.name }) { tier ->
                    val tierCount = remember(tier) { IndianCaseTypeCatalog.countForTier(tier) }
                    val selectedInTier = selectedValues.count { v ->
                        IndianCaseTypeCatalog.findByValue(v)?.tier == tier
                    }
                    Surface(
                        modifier = Modifier
                            .widthIn(min = 128.dp)
                            .heightIn(min = 66.dp)
                            .clickable {
                                initialTier = tier
                                dialogOpen = true
                            }
                            .testTag("home_court_tier_${tier.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selectedInTier > 0) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (semantic.isDark) 0.5f else 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (semantic.isDark) 0.42f else 0.55f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selectedInTier > 0) semantic.gold else semantic.cardBorder
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = iconForCourtTier(tier),
                                    contentDescription = null,
                                    tint = if (selectedInTier > 0) MaterialTheme.colorScheme.primary else semantic.gold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (selectedInTier > 0) "$selectedInTier picked" else "$tierCount types",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedInTier > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = tier.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Selected chips + primary Find Counsel CTA
            AnimatedVisibility(
                visible = selectedValues.isNotEmpty(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = semantic.cardBorder)
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        selectedValues.toList().forEach { raw ->
                            RemovableCaseTypeChip(
                                label = IndianCaseTypeCatalog.shortLabelFor(raw),
                                onRemove = { selectedValues = selectedValues - raw }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { selectedValues = emptySet() },
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("home_case_type_clear")
                        ) {
                            Text("Clear", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = { onFindCounselForCaseTypes(selectedValues) },
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_find_matching_counsel_button")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Find Counsel (${selectedValues.size})",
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
    }

    if (dialogOpen) {
        CaseTypePickerDialog(
            title = "Explore Case Types",
            subtitle = "Multi-select official Supreme Court (2025), High Court & eCourts codes",
            multiSelect = true,
            initialSelected = selectedValues,
            initialTier = initialTier,
            allowEmpty = true,
            confirmLabel = "Apply Selection",
            onConfirm = { picked ->
                selectedValues = picked
                dialogOpen = false
            },
            onDismiss = { dialogOpen = false }
        )
    }
}

/**
 * Reusable searchable MULTI-SELECT dropdown field for Case Types / Practice Areas.
 * Use in Discover filters, Advocate Registration (max 12), Advocate Profile (max 12), Case Market filter, etc.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaseTypeMultiSelectDropdown(
    label: String,
    selectedValues: Set<String>,
    onSelectionChanged: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Tap to search & select case types...",
    maxSelection: Int? = null,
    minSelection: Int = 0,
    showSelectedChips: Boolean = true,
    compactMode: Boolean = false,
    testTag: String = "case_type_multiselect_dropdown"
) {
    val semantic = MaterialTheme.appColors
    var dialogOpen by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compactMode) 48.dp else 58.dp)
                .clickable { dialogOpen = true }
                .testTag(testTag),
            shape = AppDesignTokens.InputShape,
            color = if (selectedValues.isNotEmpty()) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (semantic.isDark) 0.25f else 0.22f)
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                width = if (selectedValues.isNotEmpty()) 1.3.dp else 1.dp,
                color = if (selectedValues.isNotEmpty()) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else semantic.cardBorder
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = if (compactMode) 8.dp else 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.FilterList,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (maxSelection != null) {
                            Text(
                                text = "${selectedValues.size}/$maxSelection",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = if (selectedValues.isEmpty()) {
                            placeholder
                        } else {
                            selectedValues.take(3).joinToString(", ") {
                                IndianCaseTypeCatalog.shortLabelFor(it)
                            } + if (selectedValues.size > 3) " +${selectedValues.size - 3} more" else ""
                        },
                        style = if (compactMode) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selectedValues.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selectedValues.isNotEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selectedValues.isNotEmpty() && minSelection == 0) {
                    IconButton(
                        onClick = { onSelectionChanged(emptySet()) },
                        modifier = Modifier.testTag("${testTag}_clear")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear selected case types",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Open case type dropdown",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (showSelectedChips && selectedValues.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                selectedValues.toList().forEach { raw ->
                    RemovableCaseTypeChip(
                        label = IndianCaseTypeCatalog.shortLabelFor(raw),
                        canRemove = selectedValues.size > minSelection,
                        onRemove = {
                            if (selectedValues.size > minSelection) {
                                onSelectionChanged(selectedValues - raw)
                            }
                        }
                    )
                }
            }
        }
    }

    if (dialogOpen) {
        CaseTypePickerDialog(
            title = label,
            subtitle = buildString {
                append("Search across ${IndianCaseTypeCatalog.totalCount} official SC/HC/eCourts case types")
                if (maxSelection != null) append(" (max $maxSelection)")
            },
            multiSelect = true,
            initialSelected = selectedValues,
            initialTier = CourtTier.ALL,
            maxSelection = maxSelection,
            allowEmpty = minSelection == 0,
            confirmLabel = "Apply",
            onConfirm = { picked ->
                onSelectionChanged(picked)
                dialogOpen = false
            },
            onDismiss = { dialogOpen = false }
        )
    }
}

/**
 * Reusable searchable SINGLE-SELECT dropdown field for Case Types (keeps Firestore strings <= 80 chars).
 * Ideal for Submit Enquiry & Post Case Requirement forms.
 */
@Composable
fun CaseTypeSingleSelectDropdown(
    label: String,
    selectedValue: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "case_type_singleselect_dropdown"
) {
    val semantic = MaterialTheme.appColors
    var dialogOpen by remember { mutableStateOf(false) }
    val matched = remember(selectedValue) { IndianCaseTypeCatalog.findByValue(selectedValue) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable { dialogOpen = true }
            .testTag(testTag),
        shape = AppDesignTokens.InputShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.2.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = matched?.let { iconForCourtTier(it.tier) } ?: Icons.Filled.Gavel,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (matched != null) {
                        Surface(
                            color = semantic.goldBg,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = matched.tier.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onGoldBg,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = matched?.storedValue ?: selectedValue.ifBlank { "Select official case type" },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (matched != null && matched.statutoryRef.isNotBlank()) {
                    Text(
                        text = matched.statutoryRef,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Choose case type",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (dialogOpen) {
        CaseTypePickerDialog(
            title = label,
            subtitle = "Select an official Supreme Court, High Court, eCourts or Tribunal case type",
            multiSelect = false,
            initialSelected = if (selectedValue.isNotBlank()) setOf(selectedValue) else emptySet(),
            initialTier = matched?.tier ?: CourtTier.ALL,
            allowEmpty = false,
            confirmLabel = "Select",
            onConfirm = { picked ->
                picked.firstOrNull()?.let(onSelected)
                dialogOpen = false
            },
            onDismiss = { dialogOpen = false }
        )
    }
}

@Composable
private fun RemovableCaseTypeChip(
    label: String,
    canRemove: Boolean = true,
    onRemove: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(enabled = canRemove, onClick = onRemove),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (semantic.isDark) 0.52f else 0.72f),
        border = BorderStroke(0.9.dp, semantic.goldBorder.copy(alpha = 0.75f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (canRemove) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Remove $label",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

/**
 * Full-featured searchable Case Type Picker Dialog supporting both Multi-Select and Single-Select
 * with live search, Court Tier tabs, select-visible/clear actions, and official statutory metadata.
 */
@Composable
fun CaseTypePickerDialog(
    title: String,
    subtitle: String,
    multiSelect: Boolean,
    initialSelected: Set<String>,
    initialTier: CourtTier = CourtTier.ALL,
    maxSelection: Int? = null,
    allowEmpty: Boolean = true,
    confirmLabel: String = "Apply",
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var searchQuery by remember { mutableStateOf("") }
    var activeTier by remember { mutableStateOf(initialTier) }
    var showRefDialog by remember { mutableStateOf(false) }
    val workingSelection = remember {
        mutableStateListOf<String>().apply { addAll(initialSelected) }
    }

    val filteredItems = remember(searchQuery, activeTier) {
        IndianCaseTypeCatalog.filterCaseTypes(searchQuery, activeTier)
    }

    val isSelected: (IndianCaseType) -> Boolean = { ct ->
        workingSelection.any { raw ->
            raw.equals(ct.storedValue, ignoreCase = true) ||
                raw.equals(ct.code, ignoreCase = true) ||
                raw.equals(ct.title, ignoreCase = true)
        }
    }

    val toggleSelection: (IndianCaseType) -> Unit = { ct ->
        val existingKey = workingSelection.firstOrNull { raw ->
            raw.equals(ct.storedValue, ignoreCase = true) ||
                raw.equals(ct.code, ignoreCase = true) ||
                raw.equals(ct.title, ignoreCase = true)
        }
        if (!multiSelect) {
            onConfirm(setOf(ct.storedValue))
        } else {
            if (existingKey != null) {
                workingSelection.remove(existingKey)
            } else if (maxSelection == null || workingSelection.size < maxSelection) {
                workingSelection.add(ct.storedValue)
            }
        }
    }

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
                .testTag("case_type_picker_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = semantic.cardSurface,
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, semantic.goldBorder.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(semantic.heroStart, semantic.heroEnd)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalance,
                            contentDescription = null,
                            tint = semantic.goldBright,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("case_type_dialog_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close case type selector",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Search input for dropdown values
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search code, title, Act (e.g., SLP, Bail, HMA, 138)...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("case_type_search_clear")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("case_type_search_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Court tier filter chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(CourtTier.entries, key = { it.name }) { tier ->
                        val active = activeTier == tier
                        val count = remember(tier) { IndianCaseTypeCatalog.countForTier(tier) }
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { activeTier = tier }
                                .testTag("case_type_tier_${tier.name.lowercase()}"),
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
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = iconForCourtTier(tier),
                                    contentDescription = null,
                                    tint = if (active) semantic.goldBright else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${tier.shortLabel} ($count)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Selection count + BNS/SC reference + bulk actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = buildString {
                            append("${filteredItems.size} shown")
                            if (multiSelect) {
                                append(" • ${workingSelection.size} selected")
                                if (maxSelection != null) append(" (max $maxSelection)")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { showRefDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("case_type_ref_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "BNS / SC Ref",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                if (multiSelect && ((filteredItems.isNotEmpty() && (maxSelection == null || workingSelection.size < maxSelection)) || workingSelection.isNotEmpty())) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (filteredItems.isNotEmpty() && (maxSelection == null || workingSelection.size < maxSelection)) {
                            TextButton(
                                onClick = {
                                    for (ct in filteredItems) {
                                        if (maxSelection != null && workingSelection.size >= maxSelection) break
                                        if (!isSelected(ct)) workingSelection.add(ct.storedValue)
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Select Shown", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (workingSelection.isNotEmpty()) {
                            TextButton(
                                onClick = { workingSelection.clear() },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("case_type_dialog_clear_all")
                            ) {
                                Text(
                                    "Clear",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.error
                                )
                            }
                        }
                    }
                }

                // Limit hint when maxSelection reached
                AnimatedVisibility(visible = multiSelect && maxSelection != null && workingSelection.size >= maxSelection) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.warningBg
                    ) {
                        Text(
                            text = "Maximum $maxSelection case types selected. Uncheck one to add another.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Scrollable official case types list
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 200.dp, max = 380.dp)
                        .testTag("case_type_results_list")
                ) {
                    if (filteredItems.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = "No case type matches \"$searchQuery\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Try searching SLP, Writ, Bail, Divorce, Cheque, RERA, IBC, GST...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = filteredItems,
                            key = { "${it.tier.name}_${it.code}_${it.title}" }
                        ) { ct ->
                            val checked = isSelected(ct)
                            val disabledByCap = multiSelect && !checked && maxSelection != null && workingSelection.size >= maxSelection
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 66.dp)
                                    .clickable(enabled = !disabledByCap) { toggleSelection(ct) }
                                    .background(
                                        if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (semantic.isDark) 0.34f else 0.3f)
                                        else Color.Transparent
                                    )
                                    .padding(horizontal = 6.dp, vertical = 8.dp)
                                    .testTag("case_type_option_${ct.code.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (multiSelect) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = if (disabledByCap) null else { _ -> toggleSelection(ct) },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = MaterialTheme.colorScheme.primary,
                                            checkmarkColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (checked) semantic.successBg
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (checked) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Selected",
                                                tint = semantic.success,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                }

                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            color = if (checked) MaterialTheme.colorScheme.primary else semantic.goldBg,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = ct.code,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (checked) MaterialTheme.colorScheme.onPrimary else semantic.onGoldBg,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = ct.parentDomain,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        if (ct.isPopular) {
                                            Surface(
                                                color = semantic.successBg,
                                                shape = RoundedCornerShape(5.dp)
                                            ) {
                                                Text(
                                                    text = "COMMON",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = semantic.success,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = ct.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (checked) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (disabledByCap) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f) else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ct.statutoryRef} • ${ct.tier.shortLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.55f))
                        }
                    }
                }

                // Footer
                if (multiSelect) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = semantic.cardBorder)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier
                                .weight(0.4f)
                                .height(48.dp)
                        ) {
                            Text("Cancel", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = { onConfirm(workingSelection.toSet()) },
                            enabled = allowEmpty || workingSelection.isNotEmpty(),
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(0.6f)
                                .height(48.dp)
                                .testTag("case_type_dialog_apply_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (workingSelection.isEmpty()) confirmLabel else "$confirmLabel (${workingSelection.size})",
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
    }

    if (showRefDialog) {
        LegalReferenceQuickDialog(onDismiss = { showRefDialog = false })
    }
}
