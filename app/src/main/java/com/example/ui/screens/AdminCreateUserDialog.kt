package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AdminAccountOnboardingMode
import com.example.data.ProvisionableRole
import com.example.ui.components.AppDesignTokens
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import java.security.SecureRandom

private fun generateStrongTemporaryPassword(length: Int = 12): String {
    val upper = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    val lower = "abcdefghijkmnopqrstuvwxyz"
    val digits = "23456789"
    val symbols = "@#$%&*!"
    val all = upper + lower + digits + symbols
    val rng = SecureRandom()
    val chars = mutableListOf(
        upper[rng.nextInt(upper.length)],
        lower[rng.nextInt(lower.length)],
        digits[rng.nextInt(digits.length)],
        symbols[rng.nextInt(symbols.length)]
    )
    while (chars.size < length) {
        chars.add(all[rng.nextInt(all.length)])
    }
    chars.shuffle(rng)
    return chars.joinToString("")
}

@Composable
fun AdminCreateUserOrAdminDialog(
    initialRole: ProvisionableRole = ProvisionableRole.CLIENT,
    isBusy: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (
        displayName: String,
        email: String,
        phone: String?,
        role: ProvisionableRole,
        accountStatus: String,
        designation: String?,
        city: String?,
        district: String?,
        state: String?,
        preferredLanguage: String,
        onboardingMode: AdminAccountOnboardingMode,
        temporaryPassword: String?
    ) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var selectedRole by remember(initialRole) { mutableStateOf(initialRole) }
    var designation by remember { mutableStateOf("Super Administrator") }
    var accountStatus by remember { mutableStateOf("ACTIVE") }
    var city by remember { mutableStateOf("Surat") }
    var district by remember { mutableStateOf("Surat") }
    var state by remember { mutableStateOf("Gujarat") }
    var preferredLanguage by remember { mutableStateOf("EN") }
    var onboardingMode by remember { mutableStateOf(AdminAccountOnboardingMode.GOOGLE_PRE_REG) }
    var tempPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val trimmedEmail = email.trim()
    val validEmail = trimmedEmail.contains("@") && trimmedEmail.contains(".") && trimmedEmail.length >= 5
    val validPassword = onboardingMode != AdminAccountOnboardingMode.TEMP_PASSWORD || tempPassword.length >= 6
    val canSubmit = !isBusy && displayName.trim().length >= 2 && validEmail && validPassword

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        shape = AppDesignTokens.CardShape,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = if (selectedRole == ProvisionableRole.ADMIN) Icons.Filled.AdminPanelSettings else Icons.Filled.PersonAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (selectedRole == ProvisionableRole.ADMIN) "Create New Super Admin" else "Create User Account",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Account Role *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProvisionableRole.entries.forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(role.label) },
                            modifier = Modifier.testTag("create_user_role_${role.name.lowercase()}")
                        )
                    }
                }

                if (selectedRole == ProvisionableRole.ADMIN) {
                    Surface(
                        color = semantic.goldBg,
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.goldBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Grants full Super Admin Console access. Primary Admin retains exclusive control to revoke Co-Admin rights later.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.onGoldBg,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(100) },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_user_name_input")
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(150) },
                    label = { Text("Email Address *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_user_email_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(25) },
                    label = { Text("Phone Number (Optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedRole == ProvisionableRole.ADMIN) {
                    OutlinedTextField(
                        value = designation,
                        onValueChange = { designation = it.take(80) },
                        label = { Text("Admin Designation") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("First-Time Login Method", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AdminAccountOnboardingMode.entries.forEach { mode ->
                        FilterChip(
                            selected = onboardingMode == mode,
                            onClick = { onboardingMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("create_user_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                if (onboardingMode == AdminAccountOnboardingMode.GOOGLE_PRE_REG) {
                    Surface(
                        color = semantic.infoBg,
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Pre-registers this email for Google Sign-In. When the user logs in with Google using this email, their profile and role activate automatically.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.info,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = tempPassword,
                            onValueChange = { tempPassword = it.take(64) },
                            label = { Text("Temporary Password (min 6) *") },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showPassword) "Hide password" else "Show password"
                                    )
                                }
                            },
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_user_temp_password_input")
                        )
                        OutlinedButton(
                            onClick = {
                                tempPassword = generateStrongTemporaryPassword()
                                showPassword = true
                            },
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("create_user_gen_password_btn")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Gen")
                        }
                    }
                    Surface(
                        color = semantic.warningBg,
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Creates an active Firebase Auth Email/Password user via an isolated session without logging you out. Share the temporary password securely.",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text("Account Status & Language", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ACTIVE" to "Active", "SUSPENDED" to "Suspended").forEach { (wire, label) ->
                        FilterChip(
                            selected = accountStatus == wire,
                            onClick = { accountStatus = wire },
                            label = { Text(label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("EN" to "English", "GU" to "ગુજરાતી", "HI" to "हिन्दी").forEach { (code, label) ->
                        FilterChip(
                            selected = preferredLanguage == code,
                            onClick = { preferredLanguage = code },
                            label = { Text(label) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it.take(80) },
                        label = { Text("City") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = district,
                        onValueChange = { district = it.take(80) },
                        label = { Text("District") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state,
                        onValueChange = { state = it.take(80) },
                        label = { Text("State") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSubmit,
                shape = AppDesignTokens.InputShape,
                onClick = {
                    onSubmit(
                        displayName.trim(),
                        trimmedEmail,
                        phone.trim().ifBlank { null },
                        selectedRole,
                        accountStatus,
                        designation.trim().ifBlank { null },
                        city.trim().ifBlank { null },
                        district.trim().ifBlank { city.trim().ifBlank { null } },
                        state.trim().ifBlank { null },
                        preferredLanguage,
                        onboardingMode,
                        if (onboardingMode == AdminAccountOnboardingMode.TEMP_PASSWORD) tempPassword else null
                    )
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("create_user_submit_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = if (onboardingMode == AdminAccountOnboardingMode.TEMP_PASSWORD) "Create Login Account" else "Pre-Register & Save",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.height(48.dp)
            ) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminProvisionedCredentialDialog(
    summaryTitle: String,
    summaryMessage: String,
    email: String,
    tempPassword: String?,
    onDismiss: () -> Unit,
    onCopied: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Key, contentDescription = null, tint = semantic.success)
                Text(summaryTitle, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(summaryMessage, style = MaterialTheme.typography.bodySmall)
                if (!tempPassword.isNullOrBlank()) {
                    Surface(
                        color = semantic.cardElevated,
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Email: $email", style = MaterialTheme.typography.labelMedium, fontFamily = MonoFontFamily)
                            Text("Temporary Password: $tempPassword", style = MaterialTheme.typography.labelMedium, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!tempPassword.isNullOrBlank()) {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString("Hire Advocate Login\nEmail: $email\nPassword: $tempPassword"))
                        onCopied()
                    },
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Copy Credentials", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onDismiss,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (!tempPassword.isNullOrBlank()) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(48.dp)
                ) { Text("Close") }
            }
        }
    )
}
