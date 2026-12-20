package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.auth.EMAIL_RESEND_COOLDOWN_SECONDS
import com.example.auth.EmailActionMode
import com.example.auth.PasswordStrengthLevel
import com.example.auth.applyEmailActionCode
import com.example.auth.confirmResetPasswordWithCode
import com.example.auth.evaluatePasswordStrength
import com.example.auth.inspectEmailActionCode
import com.example.auth.isActionCodeExpiredOrUsedThrowable
import com.example.auth.isValidEmailAddress
import com.example.auth.openEmailInboxApp
import com.example.auth.parseFirebaseEmailActionLink
import com.example.auth.sendCurrentEmailVerification
import com.example.auth.sendPasswordResetEmailTo
import com.example.auth.verifyResetPasswordCode
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.theme.appColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface EmailActionDialogStage {
    data object InputLink : EmailActionDialogStage
    data class Verifying(val mode: EmailActionMode) : EmailActionDialogStage
    data class ResetPasswordForm(
        val oobCode: String,
        val accountEmail: String
    ) : EmailActionDialogStage
    data class ConfirmEmailAction(
        val oobCode: String,
        val mode: EmailActionMode,
        val targetEmail: String?,
        val previousEmail: String?
    ) : EmailActionDialogStage
    data class Success(
        val mode: EmailActionMode,
        val accountEmail: String?
    ) : EmailActionDialogStage
    data class Failed(
        val mode: EmailActionMode,
        val title: String,
        val message: String,
        val isExpiredOrUsed: Boolean
    ) : EmailActionDialogStage
}

/**
 * Premium in-app handler for ALL Firebase Auth email links:
 * Password Reset, Email Verification, Change Login Email, and Recover Email.
 * Supports both automatic deep-link opening AND manual Paste Link / Code fallback.
 */
@Composable
fun EmailActionLinkDialog(
    initialRawLink: String? = null,
    suggestedEmail: String = "",
    preferredResendMode: EmailActionMode = EmailActionMode.RESET_PASSWORD,
    isUserSignedIn: Boolean = false,
    onDismiss: () -> Unit,
    onActionCompleted: (mode: EmailActionMode, accountEmail: String?) -> Unit = { _, _ -> }
) {
    val semantic = MaterialTheme.appColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var stage by remember {
        mutableStateOf<EmailActionDialogStage>(
            if (!initialRawLink.isNullOrBlank()) {
                EmailActionDialogStage.Verifying(EmailActionMode.UNKNOWN)
            } else {
                EmailActionDialogStage.InputLink
            }
        )
    }
    var rawInput by remember { mutableStateOf(initialRawLink.orEmpty()) }
    var inputError by remember { mutableStateOf<String?>(null) }

    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var isActionBusy by remember { mutableStateOf(false) }

    var resendEmail by remember(suggestedEmail) { mutableStateOf(suggestedEmail.trim()) }
    var resendBusy by remember { mutableStateOf(false) }
    var resendFeedback by remember { mutableStateOf<String?>(null) }
    var resendError by remember { mutableStateOf<String?>(null) }
    var resendCooldownSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(resendCooldownSec) {
        if (resendCooldownSec > 0) {
            delay(1_000L)
            resendCooldownSec -= 1
        }
    }

    val liveParsed = remember(rawInput) { parseFirebaseEmailActionLink(rawInput) }

    fun readClipboardText(): String {
        return try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    fun startVerification(linkOrCode: String) {
        val parsed = parseFirebaseEmailActionLink(linkOrCode)
        if (parsed == null) {
            inputError = "Please paste a valid Hire Advocate email link from Gmail (starts with https://.../__/auth/action) or a verification code."
            stage = EmailActionDialogStage.InputLink
            return
        }
        inputError = null
        actionError = null
        stage = EmailActionDialogStage.Verifying(parsed.mode)

        scope.launch {
            when (parsed.mode) {
                EmailActionMode.RESET_PASSWORD -> {
                    verifyResetPasswordCode(parsed.oobCode)
                        .onSuccess { accountEmail ->
                            if (resendEmail.isBlank()) resendEmail = accountEmail
                            stage = EmailActionDialogStage.ResetPasswordForm(
                                oobCode = parsed.oobCode,
                                accountEmail = accountEmail
                            )
                        }
                        .onFailure { err ->
                            stage = EmailActionDialogStage.Failed(
                                mode = EmailActionMode.RESET_PASSWORD,
                                title = "Password Reset Link Expired",
                                message = err.message ?: "This link has expired or was already used.",
                                isExpiredOrUsed = isActionCodeExpiredOrUsedThrowable(err)
                            )
                        }
                }

                EmailActionMode.VERIFY_EMAIL,
                EmailActionMode.VERIFY_AND_CHANGE_EMAIL,
                EmailActionMode.RECOVER_EMAIL -> {
                    inspectEmailActionCode(parsed.oobCode)
                        .onSuccess { info ->
                            val resolvedMode = if (info.mode != EmailActionMode.UNKNOWN) info.mode else parsed.mode
                            if (!info.email.isNullOrBlank() && resendEmail.isBlank()) {
                                resendEmail = info.email
                            }
                            stage = EmailActionDialogStage.ConfirmEmailAction(
                                oobCode = parsed.oobCode,
                                mode = resolvedMode,
                                targetEmail = info.email,
                                previousEmail = info.previousEmail
                            )
                        }
                        .onFailure { err ->
                            stage = EmailActionDialogStage.Failed(
                                mode = parsed.mode,
                                title = "${parsed.mode.shortLabel} Link Expired",
                                message = err.message ?: "This verification link has expired or was already used.",
                                isExpiredOrUsed = isActionCodeExpiredOrUsedThrowable(err)
                            )
                        }
                }

                EmailActionMode.SIGN_IN -> {
                    stage = EmailActionDialogStage.Failed(
                        mode = EmailActionMode.SIGN_IN,
                        title = "Use Google or Password Sign-In",
                        message = "This app uses Google Sign-In or Email & Password rather than passwordless email links. Return to Sign In to access your account.",
                        isExpiredOrUsed = false
                    )
                }

                EmailActionMode.UNKNOWN -> {
                    // Auto-detect operation via checkActionCode (safe — does not consume the single-use code!)
                    inspectEmailActionCode(parsed.oobCode)
                        .onSuccess { info ->
                            if (!info.email.isNullOrBlank() && resendEmail.isBlank()) {
                                resendEmail = info.email
                            }
                            stage = when (info.mode) {
                                EmailActionMode.RESET_PASSWORD -> EmailActionDialogStage.ResetPasswordForm(
                                    oobCode = parsed.oobCode,
                                    accountEmail = info.email.orEmpty()
                                )
                                EmailActionMode.VERIFY_EMAIL,
                                EmailActionMode.VERIFY_AND_CHANGE_EMAIL,
                                EmailActionMode.RECOVER_EMAIL -> EmailActionDialogStage.ConfirmEmailAction(
                                    oobCode = parsed.oobCode,
                                    mode = info.mode,
                                    targetEmail = info.email,
                                    previousEmail = info.previousEmail
                                )
                                else -> EmailActionDialogStage.Failed(
                                    mode = EmailActionMode.UNKNOWN,
                                    title = "Unsupported Email Link",
                                    message = "We could not determine the action for this email link. Please request a fresh link and try again.",
                                    isExpiredOrUsed = false
                                )
                            }
                        }
                        .onFailure { err ->
                            stage = EmailActionDialogStage.Failed(
                                mode = preferredResendMode,
                                title = "Email Link Expired or Used",
                                message = err.message ?: "This link has expired or was already used.",
                                isExpiredOrUsed = isActionCodeExpiredOrUsedThrowable(err)
                            )
                        }
                }
            }
        }
    }

    // Automatically inspect deep-linked URL on launch
    LaunchedEffect(initialRawLink) {
        if (!initialRawLink.isNullOrBlank()) {
            startVerification(initialRawLink)
        }
    }

    val openInboxSafely: () -> Unit = {
        openEmailInboxApp(context).onFailure { err ->
            resendError = err.message ?: "Open Gmail manually to check your inbox."
        }
    }

    // NOTE: No .imePadding() inside Dialog — platform window already resizes cleanly without blank gap
    Dialog(
        onDismissRequest = { if (!isActionBusy && !resendBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = AppDesignTokens.CardShape,
            color = semantic.cardSurface,
            border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.45f)),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .widthIn(max = 500.dp)
                .testTag("email_action_link_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(semantic.heroStart),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (stage) {
                                    is EmailActionDialogStage.Success -> Icons.Filled.CheckCircle
                                    is EmailActionDialogStage.Failed -> Icons.Filled.ErrorOutline
                                    is EmailActionDialogStage.ResetPasswordForm -> Icons.Filled.Key
                                    else -> Icons.Filled.MarkEmailRead
                                },
                                contentDescription = null,
                                tint = when (stage) {
                                    is EmailActionDialogStage.Success -> semantic.success
                                    is EmailActionDialogStage.Failed -> semantic.warning
                                    else -> semantic.goldBright
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = when (val s = stage) {
                                    EmailActionDialogStage.InputLink -> "Open Email Link in App"
                                    is EmailActionDialogStage.Verifying -> "Checking ${s.mode.shortLabel}…"
                                    is EmailActionDialogStage.ResetPasswordForm -> "Set New Password"
                                    is EmailActionDialogStage.ConfirmEmailAction -> s.mode.displayTitle
                                    is EmailActionDialogStage.Success -> "${s.mode.shortLabel} Complete"
                                    is EmailActionDialogStage.Failed -> s.title
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Secure in-app verification",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = { if (!isActionBusy && !resendBusy) onDismiss() },
                        modifier = Modifier.testTag("email_action_dialog_close_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close dialog")
                    }
                }

                HorizontalDivider(color = semantic.cardBorder)

                when (val s = stage) {
                    EmailActionDialogStage.InputLink -> {
                        Surface(
                            color = semantic.infoBg,
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.info.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = semantic.info,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "In Gmail, long-press the Reset / Verify link → tap \"Copy link address\" → Paste below. Opening directly in the app avoids expired browser pages and Gmail link pre-scanning.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.info
                                )
                            }
                        }

                        OutlinedTextField(
                            value = rawInput,
                            onValueChange = {
                                rawInput = it.take(2048)
                                inputError = null
                            },
                            label = { Text("Email Link or Verification Code") },
                            placeholder = { Text("https://...firebaseapp.com/__/auth/action?...") },
                            minLines = 2,
                            maxLines = 4,
                            isError = inputError != null,
                            supportingText = if (inputError != null) {
                                { Text(inputError.orEmpty()) }
                            } else null,
                            leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                            trailingIcon = if (rawInput.isNotEmpty()) {
                                {
                                    IconButton(onClick = {
                                        rawInput = ""
                                        inputError = null
                                    }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear link")
                                    }
                                }
                            } else null,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewOnFocus()
                                .testTag("email_action_link_input")
                        )

                        if (liveParsed != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremiumStatusPill(
                                    label = "Detected: ${if (liveParsed.isRawCode) "Action Code" else liveParsed.mode.shortLabel}",
                                    foreground = semantic.success,
                                    background = semantic.successBg
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val clip = readClipboardText()
                                    if (clip.isBlank()) {
                                        inputError = "Clipboard is empty. Copy the link from Gmail first."
                                    } else {
                                        rawInput = clip
                                        inputError = null
                                    }
                                },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("email_action_paste_clipboard_btn")
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Paste Link", fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = openInboxSafely,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("email_action_open_gmail_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Gmail", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                startVerification(rawInput)
                            },
                            enabled = rawInput.trim().isNotEmpty(),
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("email_action_verify_btn")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Verify Link & Continue", fontWeight = FontWeight.Bold)
                        }
                    }

                    is EmailActionDialogStage.Verifying -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 3.dp
                            )
                            Text(
                                text = "Validating your secure email link with Firebase…",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is EmailActionDialogStage.ResetPasswordForm -> {
                        val strength = evaluatePasswordStrength(newPassword)
                        val passwordsMatch = newPassword.length >= 8 && newPassword == confirmPassword
                        val showMismatch = confirmPassword.isNotEmpty() && newPassword != confirmPassword

                        if (s.accountEmail.isNotBlank()) {
                            Surface(
                                color = semantic.cardElevated,
                                shape = AppDesignTokens.InputShape,
                                border = BorderStroke(1.dp, semantic.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Email, contentDescription = null, tint = semantic.gold, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text(
                                            "Verified Account",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            s.accountEmail,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        if (!actionError.isNullOrBlank()) {
                            ActionErrorBanner(message = actionError.orEmpty())
                        }

                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = {
                                newPassword = it.take(64)
                                actionError = null
                            },
                            label = { Text("New Password *") },
                            placeholder = { Text("Minimum 8 characters") },
                            singleLine = true,
                            isError = newPassword.isNotEmpty() && newPassword.length < 8,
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
                                .bringIntoViewOnFocus()
                                .testTag("email_action_new_password_input")
                        )

                        // Real-time password strength bar
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Password Strength",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = strength.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when (strength.level) {
                                        PasswordStrengthLevel.WEAK -> if (strength.score == 0) MaterialTheme.colorScheme.onSurfaceVariant else semantic.error
                                        PasswordStrengthLevel.FAIR -> semantic.warning
                                        PasswordStrengthLevel.STRONG -> semantic.success
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val activeColor = when (strength.level) {
                                    PasswordStrengthLevel.WEAK -> semantic.error
                                    PasswordStrengthLevel.FAIR -> semantic.warning
                                    PasswordStrengthLevel.STRONG -> semantic.success
                                }
                                repeat(3) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (idx < strength.score) activeColor else semantic.cardBorder)
                                    )
                                }
                            }
                            Text(
                                text = strength.hint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = {
                                confirmPassword = it.take(64)
                                actionError = null
                            },
                            label = { Text("Confirm New Password *") },
                            placeholder = { Text("Re-enter new password") },
                            singleLine = true,
                            isError = showMismatch,
                            supportingText = when {
                                showMismatch -> {
                                    { Text("Passwords do not match.") }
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
                                .bringIntoViewOnFocus()
                                .testTag("email_action_confirm_password_input")
                        )

                        Button(
                            enabled = !isActionBusy && passwordsMatch,
                            shape = AppDesignTokens.InputShape,
                            onClick = {
                                focusManager.clearFocus()
                                scope.launch {
                                    isActionBusy = true
                                    actionError = null
                                    confirmResetPasswordWithCode(s.oobCode, newPassword)
                                        .onSuccess {
                                            isActionBusy = false
                                            stage = EmailActionDialogStage.Success(
                                                mode = EmailActionMode.RESET_PASSWORD,
                                                accountEmail = s.accountEmail
                                            )
                                            onActionCompleted(EmailActionMode.RESET_PASSWORD, s.accountEmail)
                                        }
                                        .onFailure { err ->
                                            isActionBusy = false
                                            if (isActionCodeExpiredOrUsedThrowable(err)) {
                                                stage = EmailActionDialogStage.Failed(
                                                    mode = EmailActionMode.RESET_PASSWORD,
                                                    title = "Password Reset Link Expired",
                                                    message = err.message ?: "This reset link expired or was already used.",
                                                    isExpiredOrUsed = true
                                                )
                                            } else {
                                                actionError = err.message ?: "Could not update password."
                                            }
                                        }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("email_action_submit_password_btn")
                        ) {
                            if (isActionBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Update Password", fontWeight = FontWeight.Bold)
                        }
                    }

                    is EmailActionDialogStage.ConfirmEmailAction -> {
                        Surface(
                            color = semantic.cardElevated,
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremiumStatusPill(
                                    label = s.mode.shortLabel,
                                    foreground = semantic.info,
                                    background = semantic.infoBg
                                )
                                Text(
                                    text = when (s.mode) {
                                        EmailActionMode.VERIFY_EMAIL ->
                                            "Confirm verification for ${s.targetEmail ?: "your email address"}."
                                        EmailActionMode.VERIFY_AND_CHANGE_EMAIL ->
                                            "Change your login email${if (!s.previousEmail.isNullOrBlank()) " from ${s.previousEmail}" else ""} to ${s.targetEmail ?: "the new address"}?"
                                        EmailActionMode.RECOVER_EMAIL ->
                                            "Restore your previous login email ${s.targetEmail ?: ""}?"
                                        else -> "Apply this verified email security action?"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Completing this step directly inside Hire Advocate updates your account status immediately.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!actionError.isNullOrBlank()) {
                            ActionErrorBanner(message = actionError.orEmpty())
                        }

                        Button(
                            enabled = !isActionBusy,
                            shape = AppDesignTokens.InputShape,
                            onClick = {
                                scope.launch {
                                    isActionBusy = true
                                    actionError = null
                                    applyEmailActionCode(s.oobCode, s.mode)
                                        .onSuccess { appliedMode ->
                                            isActionBusy = false
                                            stage = EmailActionDialogStage.Success(
                                                mode = appliedMode,
                                                accountEmail = s.targetEmail
                                            )
                                            onActionCompleted(appliedMode, s.targetEmail)
                                        }
                                        .onFailure { err ->
                                            isActionBusy = false
                                            if (isActionCodeExpiredOrUsedThrowable(err)) {
                                                stage = EmailActionDialogStage.Failed(
                                                    mode = s.mode,
                                                    title = "${s.mode.shortLabel} Link Expired",
                                                    message = err.message ?: "This link expired or was already used.",
                                                    isExpiredOrUsed = true
                                                )
                                            } else {
                                                actionError = err.message ?: "Could not apply verification."
                                            }
                                        }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("email_action_confirm_apply_btn")
                        ) {
                            if (isActionBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Confirm & Complete", fontWeight = FontWeight.Bold)
                        }
                    }

                    is EmailActionDialogStage.Success -> {
                        Surface(
                            color = semantic.successBg,
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = "Success",
                                    tint = semantic.success,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = when (s.mode) {
                                        EmailActionMode.RESET_PASSWORD ->
                                            "Password Updated Successfully!"
                                        EmailActionMode.VERIFY_EMAIL ->
                                            "Email Verified Successfully!"
                                        EmailActionMode.VERIFY_AND_CHANGE_EMAIL ->
                                            "Login Email Updated & Verified!"
                                        EmailActionMode.RECOVER_EMAIL ->
                                            "Previous Email Restored!"
                                        else -> "Verification Complete!"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.success,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = when (s.mode) {
                                        EmailActionMode.RESET_PASSWORD ->
                                            "You can now sign in to ${s.accountEmail.orEmpty().ifBlank { "your account" }} using your new password."
                                        EmailActionMode.VERIFY_AND_CHANGE_EMAIL ->
                                            "If your session refreshes after this change, sign in again using ${s.accountEmail.orEmpty().ifBlank { "your new email" }}."
                                        else ->
                                            "Your account status has been refreshed."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.success,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Button(
                            onClick = onDismiss,
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("email_action_success_done_btn")
                        ) {
                            Text(
                                text = if (s.mode == EmailActionMode.RESET_PASSWORD && !isUserSignedIn) "Sign In Now" else "Done & Continue",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    is EmailActionDialogStage.Failed -> {
                        Surface(
                            color = semantic.warningBg,
                            shape = AppDesignTokens.InputShape,
                            border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = s.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.warning,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        if (s.isExpiredOrUsed && (s.mode == EmailActionMode.RESET_PASSWORD || s.mode == EmailActionMode.VERIFY_EMAIL || s.mode == EmailActionMode.UNKNOWN)) {
                            val canSendReset = s.mode == EmailActionMode.RESET_PASSWORD || (!isUserSignedIn && s.mode == EmailActionMode.UNKNOWN)
                            if (canSendReset) {
                                OutlinedTextField(
                                    value = resendEmail,
                                    onValueChange = {
                                        resendEmail = it.take(150)
                                        resendError = null
                                    },
                                    label = { Text("Account Email Address") },
                                    placeholder = { Text("name@example.com") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        autoCorrectEnabled = false,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                                    shape = AppDesignTokens.InputShape,
                                    colors = AppDesignTokens.outlinedTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bringIntoViewOnFocus()
                                        .testTag("email_action_resend_email_input")
                                )
                            }

                            if (!resendFeedback.isNullOrBlank()) {
                                Surface(
                                    color = semantic.successBg,
                                    shape = AppDesignTokens.InputShape,
                                    border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = resendFeedback.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.success,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            if (!resendError.isNullOrBlank()) {
                                ActionErrorBanner(message = resendError.orEmpty())
                            }

                            Button(
                                enabled = !resendBusy && resendCooldownSec == 0 && (!canSendReset || isValidEmailAddress(resendEmail)),
                                shape = AppDesignTokens.InputShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                onClick = {
                                    focusManager.clearFocus()
                                    scope.launch {
                                        resendBusy = true
                                        resendError = null
                                        resendFeedback = null
                                        if (canSendReset) {
                                            sendPasswordResetEmailTo(resendEmail.trim())
                                                .onSuccess {
                                                    resendFeedback = "Fresh reset link sent to ${resendEmail.trim()}. Check Inbox/Spam and open ONLY this latest email."
                                                    resendCooldownSec = EMAIL_RESEND_COOLDOWN_SECONDS
                                                }
                                                .onFailure { err ->
                                                    resendError = err.message ?: "Failed to send fresh reset link."
                                                }
                                        } else {
                                            sendCurrentEmailVerification()
                                                .onSuccess { res ->
                                                    resendFeedback = if (res.alreadyVerified) {
                                                        "Your email ${res.email} is already verified!"
                                                    } else {
                                                        "Fresh verification link sent to ${res.email}. Open ONLY this newest email."
                                                    }
                                                    resendCooldownSec = EMAIL_RESEND_COOLDOWN_SECONDS
                                                }
                                                .onFailure { err ->
                                                    resendError = err.message ?: "Failed to send verification link."
                                                }
                                        }
                                        resendBusy = false
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("email_action_send_fresh_link_btn")
                            ) {
                                if (resendBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                } else {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    text = when {
                                        resendCooldownSec > 0 -> "Resend available in ${resendCooldownSec}s"
                                        canSendReset -> "Send Fresh Reset Link"
                                        else -> "Send Fresh Verification Link"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = openInboxSafely,
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("email_action_failed_open_gmail_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Gmail")
                            }
                            OutlinedButton(
                                onClick = {
                                    rawInput = ""
                                    inputError = null
                                    actionError = null
                                    stage = EmailActionDialogStage.InputLink
                                },
                                shape = AppDesignTokens.InputShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("email_action_paste_another_btn")
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Paste Link")
                            }
                        }

                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionErrorBanner(message: String) {
    val semantic = MaterialTheme.appColors
    Surface(
        color = semantic.errorBg,
        shape = AppDesignTokens.InputShape,
        border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                Icons.Filled.ErrorOutline,
                contentDescription = "Error",
                tint = semantic.error,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = semantic.error
            )
        }
    }
}
