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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AdminAuthSecurityState
import com.example.data.AdminRoleDoc
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.appColors

@Composable
internal fun AdminChangeLoginEmailCard(
    effectiveEmail: String,
    isCurrentPrimary: Boolean,
    authSecurityState: AdminAuthSecurityState,
    isBusy: Boolean,
    onRequestEmailChange: (newEmail: String, currentPassword: String?) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var newEmailInput by remember { mutableStateOf("") }
    var emailReauthPassword by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }

    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PremiumSectionHeader(
                title = "Change Current Login Email",
                subtitle = "Firebase sends a verification link to your new email. Click the link, then tap Sync Auth above."
            )
            Surface(
                color = semantic.cardElevated,
                shape = AppDesignTokens.InputShape,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Current Login Email",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(effectiveEmail, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                    PremiumStatusPill(
                        label = if (authSecurityState.isEmailVerified) "Verified" else "Unverified",
                        foreground = if (authSecurityState.isEmailVerified) semantic.success else semantic.warning,
                        background = if (authSecurityState.isEmailVerified) semantic.successBg else semantic.warningBg
                    )
                }
            }
            if (isCurrentPrimary) {
                Surface(
                    color = semantic.warningBg,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Primary Super Admin notice: Changing your login email automatically syncs your Admin Registry record once verified.",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.warning,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            OutlinedTextField(
                value = newEmailInput,
                onValueChange = { newEmailInput = it.take(150) },
                label = { Text("New Login Email Address *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                shape = AppDesignTokens.InputShape,
                colors = AppDesignTokens.outlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_new_email_input")
            )
            if (authSecurityState.isPasswordLinked) {
                OutlinedTextField(
                    value = emailReauthPassword,
                    onValueChange = { emailReauthPassword = it.take(64) },
                    label = { Text("Current Password (Recommended)") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(
                                imageVector = if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPass) "Hide password" else "Show password"
                            )
                        }
                    },
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Button(
                onClick = {
                    onRequestEmailChange(
                        newEmailInput.trim(),
                        emailReauthPassword.ifBlank { null }
                    )
                },
                enabled = !isBusy && newEmailInput.trim().contains("@") && newEmailInput.trim().length >= 5,
                shape = AppDesignTokens.InputShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_change_email_btn")
            ) {
                Icon(Icons.Filled.MarkEmailRead, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Send Verification & Update Email", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun AdminPasswordSecurityCard(
    effectiveEmail: String,
    authSecurityState: AdminAuthSecurityState,
    isBusy: Boolean,
    onLinkPassword: (newPassword: String) -> Unit,
    onChangePassword: (currentPassword: String, newPassword: String) -> Unit,
    onSendPasswordReset: (targetEmail: String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var currentPasswordInput by remember { mutableStateOf("") }
    var newPasswordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }

    val passwordsMatch = newPasswordInput.length >= 6 && newPasswordInput == confirmPasswordInput

    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PremiumSectionHeader(
                title = if (authSecurityState.isPasswordLinked) "Change Login Password" else "Link Email & Password Login",
                subtitle = if (authSecurityState.isPasswordLinked)
                    "Update your login password or send a reset link to $effectiveEmail."
                else
                    "Your account currently uses Google Sign-In. Link a password so you can sign in with Email & Password too."
            )
            if (authSecurityState.isPasswordLinked) {
                OutlinedTextField(
                    value = currentPasswordInput,
                    onValueChange = { currentPasswordInput = it.take(64) },
                    label = { Text("Current Password *") },
                    singleLine = true,
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPasswords = !showPasswords }) {
                            Icon(
                                imageVector = if (showPasswords) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPasswords) "Hide passwords" else "Show passwords"
                            )
                        }
                    },
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_current_password_input")
                )
            }
            OutlinedTextField(
                value = newPasswordInput,
                onValueChange = { newPasswordInput = it.take(64) },
                label = { Text("New Password (min 6 chars) *") },
                singleLine = true,
                visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = if (!authSecurityState.isPasswordLinked) {
                    {
                        IconButton(onClick = { showPasswords = !showPasswords }) {
                            Icon(
                                imageVector = if (showPasswords) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPasswords) "Hide password" else "Show password"
                            )
                        }
                    }
                } else null,
                shape = AppDesignTokens.InputShape,
                colors = AppDesignTokens.outlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_new_password_input")
            )
            OutlinedTextField(
                value = confirmPasswordInput,
                onValueChange = { confirmPasswordInput = it.take(64) },
                label = { Text("Confirm New Password *") },
                singleLine = true,
                visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                shape = AppDesignTokens.InputShape,
                colors = AppDesignTokens.outlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_confirm_password_input")
            )
            if (confirmPasswordInput.isNotEmpty() && !passwordsMatch) {
                Text(
                    text = if (newPasswordInput.length < 6) "Password must be at least 6 characters." else "Passwords do not match.",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.error
                )
            }
            if (!authSecurityState.isPasswordLinked) {
                Button(
                    onClick = {
                        onLinkPassword(newPasswordInput)
                        newPasswordInput = ""
                        confirmPasswordInput = ""
                    },
                    enabled = !isBusy && passwordsMatch,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_link_password_btn")
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Link Email & Password Login", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        onChangePassword(currentPasswordInput, newPasswordInput)
                        currentPasswordInput = ""
                        newPasswordInput = ""
                        confirmPasswordInput = ""
                    },
                    enabled = !isBusy && currentPasswordInput.isNotBlank() && passwordsMatch,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_change_password_btn")
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Update Password", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onSendPasswordReset(effectiveEmail) },
                    enabled = !isBusy && effectiveEmail.isNotBlank(),
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_send_reset_email_btn")
                ) {
                    Text("Send Password Reset Link to $effectiveEmail")
                }
            }
        }
    }
}

@Composable
internal fun AdminRevokeRoleDialog(
    target: AdminRoleDoc,
    onDismiss: () -> Unit,
    onConfirm: (fallbackRole: String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var fallbackRole by remember(target) { mutableStateOf("CLIENT") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        title = { Text("Revoke Super Admin Access?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${target.displayName} (${target.email}) will immediately lose access to the Super Admin Console. Choose their standard account role:",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("CLIENT", "ADVOCATE", "AGENT").forEach { role ->
                        FilterChip(
                            selected = fallbackRole == role,
                            onClick = { fallbackRole = role },
                            label = { Text(role) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = semantic.error),
                shape = AppDesignTokens.InputShape,
                onClick = { onConfirm(fallbackRole) },
                modifier = Modifier.height(48.dp)
            ) { Text("Revoke Admin", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) { Text("Cancel") }
        }
    )
}

@Composable
internal fun AdminReauthenticateDialog(
    reason: String,
    isPasswordLinked: Boolean,
    isBusy: Boolean,
    onReauthWithPassword: (String) -> Unit,
    onReauthWithGoogle: () -> Unit,
    onDismiss: () -> Unit
) {
    var reauthPass by remember { mutableStateOf("") }
    var showReauthPass by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Verify Admin Identity", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(reason, style = MaterialTheme.typography.bodySmall)
                if (isPasswordLinked) {
                    OutlinedTextField(
                        value = reauthPass,
                        onValueChange = { reauthPass = it.take(64) },
                        label = { Text("Enter Current Password") },
                        singleLine = true,
                        visualTransformation = if (showReauthPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showReauthPass = !showReauthPass }) {
                                Icon(
                                    imageVector = if (showReauthPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showReauthPass) "Hide password" else "Show password"
                                )
                            }
                        },
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedButton(
                    onClick = onReauthWithGoogle,
                    enabled = !isBusy,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Re-Verify with Google Account", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            if (isPasswordLinked) {
                Button(
                    enabled = !isBusy && reauthPass.isNotBlank(),
                    shape = AppDesignTokens.InputShape,
                    onClick = { onReauthWithPassword(reauthPass) },
                    modifier = Modifier.height(48.dp)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Verify Password", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) { Text("Cancel") }
        }
    )
}
