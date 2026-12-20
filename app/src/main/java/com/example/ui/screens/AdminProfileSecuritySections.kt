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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.auth.EMAIL_RESEND_COOLDOWN_SECONDS
import com.example.auth.EmailActionMode
import com.example.auth.isValidEmailAddress
import com.example.auth.openEmailInboxApp
import com.example.data.AdminAuthSecurityState
import com.example.data.AdminRoleDoc
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.theme.appColors
import kotlinx.coroutines.delay

@Composable
internal fun AdminChangeLoginEmailCard(
    effectiveEmail: String,
    isCurrentPrimary: Boolean,
    authSecurityState: AdminAuthSecurityState,
    pendingEmailChangeTarget: String?,
    sessionReloginRequiredMessage: String?,
    isBusy: Boolean,
    onSendCurrentEmailVerification: () -> Unit,
    onVerifyAndSyncEmail: () -> Unit,
    onClearPendingEmailChange: () -> Unit,
    onSignOutAndRelogin: () -> Unit,
    onRequestEmailChange: (newEmail: String, currentPassword: String?, onSuccess: () -> Unit) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var newEmailInput by remember { mutableStateOf("") }
    var emailReauthPassword by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var verifyCooldownSec by remember { mutableIntStateOf(0) }
    var showPasteLinkDialog by remember { mutableStateOf(false) }
    var inboxHintError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(verifyCooldownSec) {
        if (verifyCooldownSec > 0) {
            delay(1_000L)
            verifyCooldownSec -= 1
        }
    }

    val trimmedNewEmail = newEmailInput.trim()
    val isSameAsCurrent = trimmedNewEmail.isNotEmpty() && trimmedNewEmail.equals(effectiveEmail, ignoreCase = true)
    val emailLooksValid = isValidEmailAddress(trimmedNewEmail) && !isSameAsCurrent
    val showEmailError = trimmedNewEmail.isNotEmpty() && !emailLooksValid

    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PremiumSectionHeader(
                title = "Change Current Login Email",
                subtitle = "Firebase sends a verification link to your new email. Open the link, then tap Verify & Sync."
            )
            Surface(
                color = semantic.cardElevated,
                shape = AppDesignTokens.InputShape,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                    if (!authSecurityState.isEmailVerified) {
                        OutlinedButton(
                            onClick = {
                                inboxHintError = null
                                onSendCurrentEmailVerification()
                                verifyCooldownSec = EMAIL_RESEND_COOLDOWN_SECONDS
                            },
                            enabled = !isBusy && verifyCooldownSec == 0,
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_send_current_email_verification_btn")
                        ) {
                            Icon(Icons.Filled.MarkEmailRead, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (verifyCooldownSec > 0) "Resend available in ${verifyCooldownSec}s" else "Send Verification Link to Current Email",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    openEmailInboxApp(context).onFailure { err ->
                                        inboxHintError = err.message ?: "Open Gmail manually."
                                    }
                                },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_verify_open_gmail_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Gmail")
                            }
                            OutlinedButton(
                                onClick = { showPasteLinkDialog = true },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_verify_paste_link_btn")
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Paste Link")
                            }
                        }
                        if (!inboxHintError.isNullOrBlank()) {
                            Text(inboxHintError.orEmpty(), style = MaterialTheme.typography.labelSmall, color = semantic.error)
                        }
                    }
                }
            }
            if (!sessionReloginRequiredMessage.isNullOrBlank()) {
                Surface(
                    color = semantic.errorBg,
                    shape = AppDesignTokens.InputShape,
                    border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_relogin_required_banner")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Re-Login Required After Verification",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = semantic.error
                        )
                        Text(
                            text = sessionReloginRequiredMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.error
                        )
                        Button(
                            onClick = onSignOutAndRelogin,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.error),
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_sign_out_relogin_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Out & Sign In with Updated Email", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (!pendingEmailChangeTarget.isNullOrBlank()) {
                Surface(
                    color = semantic.infoBg,
                    shape = AppDesignTokens.InputShape,
                    border = BorderStroke(1.dp, semantic.info.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_pending_email_change_banner")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Verification Pending: $pendingEmailChangeTarget",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = semantic.info
                        )
                        Text(
                            text = "1. Open the newest verification email sent to $pendingEmailChangeTarget (check Spam/Promotions).\n2. Tap the link OR long-press → Copy link → tap 'Paste Link' below.\n3. Tap 'Verify & Sync Now' to refresh your session.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.info
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    openEmailInboxApp(context).onFailure { err ->
                                        inboxHintError = err.message ?: "Open Gmail manually."
                                    }
                                },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_pending_open_gmail_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Gmail")
                            }
                            OutlinedButton(
                                onClick = { showPasteLinkDialog = true },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_pending_paste_link_btn")
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Paste Link")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = onVerifyAndSyncEmail,
                                enabled = !isBusy,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("admin_verify_sync_email_btn")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Verify & Sync Now", fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = onClearPendingEmailChange,
                                enabled = !isBusy,
                                modifier = Modifier.height(48.dp)
                            ) { Text("Dismiss") }
                        }
                    }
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
            if (!authSecurityState.isPasswordLinked) {
                Surface(
                    color = semantic.infoBg,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tip: Link an Email & Password below before changing email so you can sign in with your new email address and password after verification.",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.info,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            OutlinedTextField(
                value = newEmailInput,
                onValueChange = { newEmailInput = it.take(150) },
                label = { Text("New Login Email Address *") },
                placeholder = { Text("new.admin@example.com") },
                singleLine = true,
                isError = showEmailError,
                supportingText = {
                    Text(
                        text = when {
                            isSameAsCurrent -> "New email must differ from your current login email."
                            showEmailError -> "Enter a valid email address (e.g., admin@domain.com)."
                            else -> "A verification link will be sent to this address."
                        }
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    autoCorrectEnabled = false,
                    imeAction = if (authSecurityState.isPasswordLinked) ImeAction.Next else ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    onDone = { focusManager.clearFocus() }
                ),
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                trailingIcon = if (newEmailInput.isNotEmpty()) {
                    {
                        IconButton(onClick = { newEmailInput = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear email")
                        }
                    }
                } else null,
                shape = AppDesignTokens.InputShape,
                colors = AppDesignTokens.outlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus(180f)
                    .testTag("admin_new_email_input")
            )
            if (authSecurityState.isPasswordLinked) {
                OutlinedTextField(
                    value = emailReauthPassword,
                    onValueChange = { emailReauthPassword = it.take(64) },
                    label = { Text("Current Password (Recommended)") },
                    placeholder = { Text("Enter current password") },
                    singleLine = true,
                    supportingText = { Text("Verifies your active session before changing email.") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus(180f)
                )
            }
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onRequestEmailChange(
                        trimmedNewEmail,
                        emailReauthPassword.ifBlank { null }
                    ) {
                        newEmailInput = ""
                        emailReauthPassword = ""
                    }
                },
                enabled = !isBusy && emailLooksValid,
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

    if (showPasteLinkDialog) {
        EmailActionLinkDialog(
            suggestedEmail = pendingEmailChangeTarget ?: effectiveEmail,
            preferredResendMode = if (!pendingEmailChangeTarget.isNullOrBlank()) {
                EmailActionMode.VERIFY_AND_CHANGE_EMAIL
            } else {
                EmailActionMode.VERIFY_EMAIL
            },
            isUserSignedIn = true,
            onDismiss = { showPasteLinkDialog = false },
            onActionCompleted = { _, _ ->
                onVerifyAndSyncEmail()
            }
        )
    }
}

@Composable
internal fun AdminPasswordSecurityCard(
    effectiveEmail: String,
    authSecurityState: AdminAuthSecurityState,
    isBusy: Boolean,
    onLinkPassword: (newPassword: String, onSuccess: () -> Unit) -> Unit,
    onChangePassword: (currentPassword: String, newPassword: String, onSuccess: () -> Unit) -> Unit,
    onSendPasswordReset: (targetEmail: String) -> Unit
) {
    val semantic = MaterialTheme.appColors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var currentPasswordInput by remember { mutableStateOf("") }
    var newPasswordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var resetCooldownSec by remember { mutableIntStateOf(0) }
    var showPasteResetDialog by remember { mutableStateOf(false) }
    var resetHintError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resetCooldownSec) {
        if (resetCooldownSec > 0) {
            delay(1_000L)
            resetCooldownSec -= 1
        }
    }

    val sameAsCurrent = authSecurityState.isPasswordLinked &&
        currentPasswordInput.isNotEmpty() &&
        newPasswordInput == currentPasswordInput
    val showNewPassTooShort = newPasswordInput.isNotEmpty() && newPasswordInput.length < 8
    val passwordsMatch = newPasswordInput.length >= 8 &&
        newPasswordInput == confirmPasswordInput &&
        !sameAsCurrent
    val showMismatchError = confirmPasswordInput.isNotEmpty() && newPasswordInput != confirmPasswordInput

    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    placeholder = { Text("Enter current password") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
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
                        .bringIntoViewOnFocus(180f)
                        .testTag("admin_current_password_input")
                )
            }
            OutlinedTextField(
                value = newPasswordInput,
                onValueChange = { newPasswordInput = it.take(64) },
                label = { Text("New Password *") },
                placeholder = { Text("Minimum 8 characters") },
                singleLine = true,
                isError = showNewPassTooShort || sameAsCurrent,
                supportingText = {
                    Text(
                        when {
                            sameAsCurrent -> "New password must differ from your current password."
                            showNewPassTooShort -> "Password must be at least 8 characters."
                            else -> "Minimum 8 characters recommended with letters & digits."
                        }
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPasswords = !showPasswords }) {
                        Icon(
                            imageVector = if (showPasswords) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showPasswords) "Hide password" else "Show password"
                        )
                    }
                },
                shape = AppDesignTokens.InputShape,
                colors = AppDesignTokens.outlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus(180f)
                    .testTag("admin_new_password_input")
            )
            OutlinedTextField(
                value = confirmPasswordInput,
                onValueChange = { confirmPasswordInput = it.take(64) },
                label = { Text("Confirm New Password *") },
                placeholder = { Text("Re-enter new password") },
                singleLine = true,
                isError = showMismatchError,
                supportingText = when {
                    confirmPasswordInput.isEmpty() -> null
                    showMismatchError -> {
                        { Text("Passwords do not match.") }
                    }
                    newPasswordInput.length < 8 -> {
                        { Text("Use at least 8 characters for the new password.") }
                    }
                    sameAsCurrent -> {
                        { Text("Choose a new password different from your current one.") }
                    }
                    passwordsMatch -> {
                        { Text("Passwords match.", color = semantic.success) }
                    }
                    else -> null
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPasswords = !showPasswords }) {
                        Icon(
                            imageVector = if (showPasswords) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showPasswords) "Hide password" else "Show password"
                        )
                    }
                },
                shape = AppDesignTokens.InputShape,
                colors = AppDesignTokens.outlinedTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus(200f)
                    .testTag("admin_confirm_password_input")
            )
            if (!authSecurityState.isPasswordLinked) {
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        onLinkPassword(newPasswordInput) {
                            newPasswordInput = ""
                            confirmPasswordInput = ""
                        }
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
                        focusManager.clearFocus()
                        onChangePassword(currentPasswordInput, newPasswordInput) {
                            currentPasswordInput = ""
                            newPasswordInput = ""
                            confirmPasswordInput = ""
                        }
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
                    onClick = {
                        resetHintError = null
                        onSendPasswordReset(effectiveEmail)
                        resetCooldownSec = EMAIL_RESEND_COOLDOWN_SECONDS
                    },
                    enabled = !isBusy && effectiveEmail.isNotBlank() && resetCooldownSec == 0,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_send_reset_email_btn")
                ) {
                    Text(
                        if (resetCooldownSec > 0) {
                            "Resend Reset Link in ${resetCooldownSec}s"
                        } else {
                            "Send Password Reset Link to $effectiveEmail"
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            openEmailInboxApp(context).onFailure { err ->
                                resetHintError = err.message ?: "Open Gmail manually."
                            }
                        },
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_reset_open_gmail_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Gmail")
                    }
                    OutlinedButton(
                        onClick = { showPasteResetDialog = true },
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_reset_paste_link_btn")
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Paste Reset Link")
                    }
                }
                if (!resetHintError.isNullOrBlank()) {
                    Text(resetHintError.orEmpty(), style = MaterialTheme.typography.labelSmall, color = semantic.error)
                }
            }
        }
    }

    if (showPasteResetDialog) {
        EmailActionLinkDialog(
            suggestedEmail = effectiveEmail,
            preferredResendMode = EmailActionMode.RESET_PASSWORD,
            isUserSignedIn = true,
            onDismiss = { showPasteResetDialog = false }
        )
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
    isGoogleLinked: Boolean,
    isBusy: Boolean,
    reauthError: String?,
    onClearReauthError: () -> Unit,
    onReauthWithPassword: (String) -> Unit,
    onReauthWithGoogle: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val focusManager = LocalFocusManager.current
    var reauthPass by remember { mutableStateOf("") }
    var showReauthPass by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = AppDesignTokens.CardShape,
            color = semantic.cardSurface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .widthIn(max = 480.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Verify Admin Identity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!reauthError.isNullOrBlank()) {
                    Surface(
                        color = semantic.errorBg,
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_reauth_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = "Re-authentication error",
                                tint = semantic.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = reauthError,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.error,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onClearReauthError) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss error",
                                    tint = semantic.error,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                if (isPasswordLinked) {
                    OutlinedTextField(
                        value = reauthPass,
                        onValueChange = {
                            if (reauthError != null) onClearReauthError()
                            reauthPass = it.take(64)
                        },
                        label = { Text("Enter Current Password") },
                        placeholder = { Text("Current password") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        singleLine = true,
                        isError = !reauthError.isNullOrBlank(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = {
                            focusManager.clearFocus()
                            if (reauthPass.isNotBlank() && !isBusy) onReauthWithPassword(reauthPass)
                        }),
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewOnFocus()
                            .testTag("admin_reauth_password_input")
                    )
                }
                if (isGoogleLinked) {
                    OutlinedButton(
                        onClick = {
                            if (reauthError != null) onClearReauthError()
                            onReauthWithGoogle()
                        },
                        enabled = !isBusy,
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_reauth_google_btn")
                    ) {
                        Text("Re-Verify with Google Account", fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        modifier = Modifier.height(48.dp)
                    ) { Text("Cancel") }
                    if (isPasswordLinked) {
                        Spacer(Modifier.width(8.dp))
                        Button(
                            enabled = !isBusy && reauthPass.isNotBlank(),
                            shape = AppDesignTokens.InputShape,
                            onClick = {
                                focusManager.clearFocus()
                                onReauthWithPassword(reauthPass)
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("admin_reauth_verify_password_btn")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(6.dp))
                            }
                            Text("Verify Password", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
