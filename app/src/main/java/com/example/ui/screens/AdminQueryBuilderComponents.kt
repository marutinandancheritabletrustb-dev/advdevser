package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.DateFilterOperator
import com.example.ui.components.AppDesignTokens
import com.example.ui.theme.appColors

@Composable
internal fun <T> QueryRadioOptionGroup(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    testTagPrefix: String
) {
    val semantic = MaterialTheme.appColors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { opt ->
                val isSelected = opt == selected
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.RadioButton) { onSelect(opt) }
                        .testTag("${testTagPrefix}_${optionLabel(opt).lowercase()}"),
                    shape = AppDesignTokens.InputShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else semantic.cardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = optionLabel(opt),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuerySelectorTriggerField(
    label: String,
    value: String,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    allowClear: Boolean = true,
    onClear: (() -> Unit)? = null,
    testTag: String
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        shape = AppDesignTokens.InputShape,
        color = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
        border = BorderStroke(
            width = if (value.isNotBlank() && enabled) 1.4.dp else 1.dp,
            color = if (value.isNotBlank() && enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f) else semantic.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = when {
                        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        value.isNotBlank() -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value.ifBlank { placeholder },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (value.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        value.isNotBlank() -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (allowClear && enabled && value.isNotBlank() && onClear != null) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("${testTag}_clear")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear $label",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = "Open $label selector",
                tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}

@Composable
internal fun QuerySelectDropdownField(
    label: String,
    selectedValue: String,
    options: List<String>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Select",
    allowClear: Boolean = true,
    enabled: Boolean = true,
    dialogTitle: String = label,
    testTag: String
) {
    val semantic = MaterialTheme.appColors
    var showDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled) { showDialog = true }
            .testTag(testTag),
        shape = AppDesignTokens.InputShape,
        color = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = selectedValue.ifBlank { placeholder },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selectedValue.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        selectedValue.isNotBlank() -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (allowClear && enabled && selectedValue.isNotBlank()) {
                IconButton(
                    onClick = { onSelected("") },
                    modifier = Modifier.testTag("${testTag}_clear")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear $label",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = "Open $label options",
                tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }

    if (showDialog) {
        QueryOptionPickerDialog(
            title = dialogTitle,
            options = options,
            selectedValue = selectedValue,
            allowClear = allowClear,
            onSelected = {
                onSelected(it)
                showDialog = false
            },
            onDismiss = { showDialog = false }
        )
    }
}

@Composable
internal fun QueryOptionPickerDialog(
    title: String,
    options: List<String>,
    selectedValue: String,
    allowClear: Boolean,
    onSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    var query by remember { mutableStateOf("") }
    val filtered = remember(options, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) options else options.filter { it.lowercase().contains(q) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 460.dp)
                .heightIn(max = 560.dp),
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
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close options")
                    }
                }

                if (options.size > 6) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search $title...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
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
                    )
                } else {
                    Spacer(Modifier.height(6.dp))
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (allowClear) {
                        item(key = "__all__") {
                            OptionDialogRow(
                                text = "All / Not Filtered",
                                isSelected = selectedValue.isBlank(),
                                onClick = { onSelected("") }
                            )
                            HorizontalDivider(color = semantic.cardBorder.copy(alpha = 0.5f))
                        }
                    }
                    if (filtered.isEmpty()) {
                        item(key = "__empty__") {
                            Text(
                                text = "No matching options found.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        items(filtered, key = { it }) { item ->
                            OptionDialogRow(
                                text = item,
                                isSelected = item.equals(selectedValue, ignoreCase = true),
                                onClick = { onSelected(item) }
                            )
                        }
                    }
                }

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

@Composable
private fun OptionDialogRow(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        shape = AppDesignTokens.InputShape,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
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
internal fun QueryDateFilterSection(
    title: String,
    helperNote: String? = null,
    operator: DateFilterOperator,
    fromIso: String,
    toIso: String,
    errorMessage: String?,
    onOperatorChange: (DateFilterOperator) -> Unit,
    onFromIsoChange: (String) -> Unit,
    onToIsoChange: (String) -> Unit,
    testTagPrefix: String
) {
    val semantic = MaterialTheme.appColors
    var pickingFrom by remember { mutableStateOf(false) }
    var pickingTo by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (!helperNote.isNullOrBlank()) {
            Text(
                text = helperNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        QuerySelectDropdownField(
            label = "$title Filter",
            selectedValue = operator.label,
            options = DateFilterOperator.entries.map { it.label },
            allowClear = false,
            onSelected = { label ->
                val matched = DateFilterOperator.entries.firstOrNull { it.label == label } ?: DateFilterOperator.ANY
                onOperatorChange(matched)
            },
            dialogTitle = title,
            testTag = "${testTagPrefix}_op"
        )

        if (operator.requiresFrom) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wide = maxWidth >= 420.dp && operator.requiresTo
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ClickableDateField(
                            label = "From Date",
                            value = fromIso,
                            placeholder = "YYYY-MM-DD",
                            onClick = { pickingFrom = true },
                            onClear = { onFromIsoChange("") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("${testTagPrefix}_from")
                        )
                        ClickableDateField(
                            label = "To Date",
                            value = toIso,
                            placeholder = "YYYY-MM-DD",
                            onClick = { pickingTo = true },
                            onClear = { onToIsoChange("") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("${testTagPrefix}_to")
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClickableDateField(
                            label = if (operator.requiresTo) "From Date" else "Select Date",
                            value = fromIso,
                            placeholder = "YYYY-MM-DD",
                            onClick = { pickingFrom = true },
                            onClear = { onFromIsoChange("") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("${testTagPrefix}_from")
                        )
                        if (operator.requiresTo) {
                            ClickableDateField(
                                label = "To Date",
                                value = toIso,
                                placeholder = "YYYY-MM-DD",
                                onClick = { pickingTo = true },
                                onClear = { onToIsoChange("") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("${testTagPrefix}_to")
                            )
                        }
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = semantic.error,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    if (pickingFrom) {
        DiaryIsoDatePickerDialog(
            initialIso = fromIso.takeIf { it.isNotBlank() },
            onSelected = onFromIsoChange,
            onDismiss = { pickingFrom = false }
        )
    }
    if (pickingTo) {
        DiaryIsoDatePickerDialog(
            initialIso = toIso.takeIf { it.isNotBlank() },
            onSelected = onToIsoChange,
            onDismiss = { pickingTo = false }
        )
    }
}
