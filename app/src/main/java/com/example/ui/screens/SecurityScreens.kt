package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.core.AppPreferences
import com.example.core.PinHashRecord
import com.example.core.SecurityEngine
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumPrimaryButton
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSubScreenTopBar
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import kotlinx.coroutines.delay

enum class PinDialogPurpose {
    CREATE_APP_PIN,
    CREATE_PAYMENT_PIN,
    VERIFY_PAYMENT_PIN
}

@Composable
fun AppLockOverlayScreen(
    preferences: AppPreferences,
    onUnlocked: () -> Unit,
    onPinFailed: (Int) -> Unit,
    onPinVerifiedReset: () -> Unit,
    onForgotPinSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    var enteredPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val remainingLockSec = ((preferences.pinLockoutUntilMs - nowMs) / 1000L).coerceAtLeast(0L)
    val isLockedOut = remainingLockSec > 0L

    LaunchedEffect(preferences.pinLockoutUntilMs) {
        while (System.currentTimeMillis() < preferences.pinLockoutUntilMs) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }

    LaunchedEffect(preferences.biometricEnabled) {
        if (preferences.biometricEnabled && SecurityEngine.isBiometricOrDeviceLockAvailable(context)) {
            SecurityEngine.launchBiometricPrompt(
                context = context,
                title = "Unlock Hire Advocate Vault",
                subtitle = "Authenticate with biometric or device lock to access legal records & escrow",
                onSuccess = {
                    onPinVerifiedReset()
                    onUnlocked()
                },
                onError = { /* User can fall back to App PIN pad */ }
            )
        }
    }

    val semantic = MaterialTheme.appColors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(semantic.heroStart, semantic.heroMid, semantic.heroEnd)
                )
            )
            .safeDrawingPadding()
            .padding(AppSpacing.xl),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            Surface(
                shape = CircleShape,
                color = semantic.gold.copy(alpha = 0.16f),
                border = BorderStroke(1.5.dp, semantic.gold)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Vault Locked",
                    tint = semantic.goldBright,
                    modifier = Modifier.padding(18.dp).size(34.dp)
                )
            }
            Text(
                text = "Hire Advocate Vault Locked",
                style = MaterialTheme.typography.headlineSmall,
                color = semantic.onHero,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Enter your 4-digit App Security PIN or use device biometrics to continue.",
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.onHeroMuted,
                textAlign = TextAlign.Center
            )

            PinDotsRow(length = enteredPin.length, total = 4, darkSurface = true)

            if (isLockedOut) {
                PremiumStatusPill(
                    label = "Too many failed attempts. Try again in ${remainingLockSec}s.",
                    foreground = semantic.warning,
                    background = semantic.warningBg
                )
            } else if (errorText != null) {
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.labelMedium,
                    color = semantic.error
                )
            }

            NumericPinPad(
                enabled = !isLockedOut,
                darkSurface = true,
                onDigit = { d ->
                    if (enteredPin.length < 4) {
                        val next = enteredPin + d
                        enteredPin = next
                        errorText = null
                        if (next.length == 4) {
                            val ok = SecurityEngine.verifyPin(next, preferences.appPinSalt, preferences.appPinHash)
                            if (ok) {
                                onPinVerifiedReset()
                                onUnlocked()
                            } else {
                                onPinFailed(preferences.failedPinAttempts)
                                enteredPin = ""
                                errorText = "Incorrect PIN. Attempt ${preferences.failedPinAttempts + 1} recorded."
                            }
                        }
                    }
                },
                onBackspace = {
                    if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                }
            )

            if (preferences.biometricEnabled && SecurityEngine.isBiometricOrDeviceLockAvailable(context)) {
                OutlinedButton(
                    onClick = {
                        SecurityEngine.launchBiometricPrompt(
                            context = context,
                            title = "Unlock Hire Advocate Vault",
                            subtitle = "Verify your identity",
                            onSuccess = {
                                onPinVerifiedReset()
                                onUnlocked()
                            },
                            onError = { msg -> errorText = msg }
                        )
                    },
                    shape = AppDesignTokens.InputShape,
                    border = BorderStroke(1.dp, semantic.gold),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.goldBright),
                    modifier = Modifier
                        .height(AppDesignTokens.ButtonHeight)
                        .testTag("app_lock_biometric_button")
                ) {
                    Icon(Icons.Filled.Fingerprint, contentDescription = "Biometric unlock")
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock with Fingerprint / Face")
                }
            }

            TextButton(
                onClick = { showForgotDialog = true },
                colors = ButtonDefaults.textButtonColors(contentColor = semantic.onHeroMuted),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("app_lock_forgot_pin_button")
            ) {
                Text("Forgot App PIN? Sign out & reset")
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text("Reset App Vault PIN?") },
            text = {
                Text(
                    "To protect your legal records, resetting a forgotten App Vault PIN signs you out of Google Sign-In and clears local PIN lock settings. Your cloud matters and escrow ledger remain safely stored."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showForgotDialog = false
                        onForgotPinSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Sign Out & Reset PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun PinAuthModal(
    purpose: PinDialogPurpose,
    actionTitle: String,
    actionSubtitle: String,
    preferences: AppPreferences,
    onDismiss: () -> Unit,
    onPinCreated: (PinHashRecord) -> Unit = {},
    onVerified: () -> Unit = {},
    onPinFailed: (Int) -> Unit = {},
    onPinVerifiedReset: () -> Unit = {}
) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(0) } // 0 = enter, 1 = confirm (for create)
    var firstPin by remember { mutableStateOf("") }
    var currentPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val remainingLockSec = ((preferences.pinLockoutUntilMs - nowMs) / 1000L).coerceAtLeast(0L)
    val isLockedOut = purpose == PinDialogPurpose.VERIFY_PAYMENT_PIN && remainingLockSec > 0L

    LaunchedEffect(preferences.pinLockoutUntilMs) {
        while (System.currentTimeMillis() < preferences.pinLockoutUntilMs) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }

    val semantic = MaterialTheme.appColors

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (purpose == PinDialogPurpose.VERIFY_PAYMENT_PIN) Icons.Filled.Shield else Icons.Filled.Key,
                contentDescription = "PIN Security",
                tint = semantic.gold
            )
        },
        title = {
            Text(
                text = when {
                    purpose == PinDialogPurpose.VERIFY_PAYMENT_PIN -> actionTitle
                    step == 0 -> actionTitle
                    else -> "Confirm Your 4-Digit PIN"
                },
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (step == 1) "Re-enter the same 4-digit PIN to seal it with salted PBKDF2-HMAC-SHA256."
                    else actionSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                PinDotsRow(length = currentPin.length, total = 4, darkSurface = false)

                if (isLockedOut) {
                    Text(
                        text = "PIN temporarily locked. Wait ${remainingLockSec}s.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (errorText != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = errorText!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        if (purpose == PinDialogPurpose.VERIFY_PAYMENT_PIN) {
                            Text(
                                text = "Forgot PIN? Reset it in Profile -> Security & Privacy Vault.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                NumericPinPad(
                    enabled = !isLockedOut,
                    darkSurface = false,
                    onDigit = { digit ->
                        if (currentPin.length < 4) {
                            val next = currentPin + digit
                            currentPin = next
                            errorText = null
                            if (next.length == 4) {
                                when (purpose) {
                                    PinDialogPurpose.CREATE_APP_PIN,
                                    PinDialogPurpose.CREATE_PAYMENT_PIN -> {
                                        if (step == 0) {
                                            firstPin = next
                                            currentPin = ""
                                            step = 1
                                        } else if (next == firstPin) {
                                            onPinCreated(SecurityEngine.hashPin(next))
                                        } else {
                                            errorText = "PINs did not match. Please enter again."
                                            firstPin = ""
                                            currentPin = ""
                                            step = 0
                                        }
                                    }

                                    PinDialogPurpose.VERIFY_PAYMENT_PIN -> {
                                        val ok = SecurityEngine.verifyPin(
                                            next,
                                            preferences.paymentPinSalt,
                                            preferences.paymentPinHash
                                        )
                                        if (ok) {
                                            onPinVerifiedReset()
                                            onVerified()
                                        } else {
                                            onPinFailed(preferences.failedPinAttempts)
                                            currentPin = ""
                                            errorText = "Incorrect Payment PIN."
                                        }
                                    }
                                }
                            }
                        }
                    },
                    onBackspace = {
                        if (currentPin.isNotEmpty()) currentPin = currentPin.dropLast(1)
                    }
                )

                if (purpose == PinDialogPurpose.VERIFY_PAYMENT_PIN &&
                    preferences.biometricEnabled &&
                    SecurityEngine.isBiometricOrDeviceLockAvailable(context)
                ) {
                    TextButton(
                        onClick = {
                            SecurityEngine.launchBiometricPrompt(
                                context = context,
                                title = actionTitle,
                                subtitle = actionSubtitle,
                                onSuccess = {
                                    onPinVerifiedReset()
                                    onVerified()
                                },
                                onError = { msg -> errorText = msg }
                            )
                        },
                        modifier = Modifier.testTag("payment_pin_biometric_shortcut")
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = "Biometric payment verification")
                        Spacer(Modifier.width(6.dp))
                        Text("Authorize with Biometrics")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PinDotsRow(length: Int, total: Int, darkSurface: Boolean) {
    val semantic = MaterialTheme.appColors
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 6.dp)
    ) {
        repeat(total) { idx ->
            val filled = idx < length
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            filled && darkSurface -> semantic.goldBright
                            filled -> MaterialTheme.colorScheme.primary
                            darkSurface -> semantic.onHero.copy(alpha = 0.16f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (filled) semantic.gold else semantic.cardBorder,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun NumericPinPad(
    enabled: Boolean,
    darkSurface: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "DEL")
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { key ->
                    if (key.isEmpty()) {
                        Spacer(Modifier.size(60.dp))
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = if (darkSurface) semantic.onHero.copy(alpha = 0.10f)
                            else semantic.cardElevated,
                            border = BorderStroke(
                                1.dp,
                                if (darkSurface) semantic.gold.copy(alpha = 0.38f)
                                else semantic.cardBorder
                            ),
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .clickable(enabled = enabled) {
                                    if (key == "DEL") onBackspace() else onDigit(key)
                                }
                                .testTag("pin_key_${key.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (key == "DEL") {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = "Backspace",
                                        tint = if (darkSurface) semantic.onHero else MaterialTheme.colorScheme.onSurface
                                    )
                                } else {
                                    Text(
                                        text = key,
                                        fontFamily = MonoFontFamily,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (darkSurface) semantic.onHero else MaterialTheme.colorScheme.onSurface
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityCenterScreen(
    preferences: AppPreferences,
    onBack: () -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onSaveAppPin: (PinHashRecord) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleScreenshotShield: (Boolean) -> Unit,
    onSavePaymentPin: (PinHashRecord) -> Unit,
    onLockNow: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val biometricSupported = remember(context) { SecurityEngine.isBiometricOrDeviceLockAvailable(context) }
    var activePinSetup by remember { mutableStateOf<PinDialogPurpose?>(null) }

    val activeShields = listOf(
        preferences.appLockEnabled && preferences.hasAppPin,
        preferences.biometricEnabled && biometricSupported,
        preferences.screenshotProtectionEnabled,
        preferences.hasPaymentPin
    ).count { it }

    val semantic = MaterialTheme.appColors

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            PremiumSubScreenTopBar(
                title = "Security & Privacy Vault",
                subtitle = "Zero-Trust Device & Payment Protection",
                onBack = onBack,
                backTestTag = "security_back_button"
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = AppDesignTokens.MaxContentWidth),
                contentPadding = PaddingValues(AppSpacing.md),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                item {
                    PremiumHeroCard {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_escrow_vault_seal_1797421711468),
                                    contentDescription = "Sovereign Vault Protection",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(1.dp, semantic.gold.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sovereign Vault Protection",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = semantic.onHero,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "$activeShields of 4 Device Shields Active • Rules Enforced",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = semantic.goldBright
                                    )
                                }
                            }
                            Text(
                                text = "All PINs are derived locally via 120,000-round salted PBKDF2-HMAC-SHA256 and never leave your phone. Financial mutations are independently locked by Firestore state-machine rules and SHA-256 ledger seals.",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onHeroMuted
                            )
                            if (preferences.appLockEnabled && preferences.hasAppPin) {
                                OutlinedButton(
                                    onClick = onLockNow,
                                    shape = AppDesignTokens.InputShape,
                                    border = BorderStroke(1.dp, semantic.gold),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.goldBright),
                                    modifier = Modifier
                                        .height(AppDesignTokens.ButtonHeight)
                                        .testTag("security_lock_now_button")
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = "Lock App Now", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Test App Vault Lock Now", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                item {
                    SecurityToggleRowCard(
                        icon = Icons.Filled.Lock,
                        title = "App Vault PIN Lock",
                        subtitle = if (preferences.hasAppPin) {
                            "4-digit salted PBKDF2 PIN configured. Locks app on startup."
                        } else {
                            "Protect legal briefs, confidential chats & escrow vault with a 4-digit PIN."
                        },
                        checked = preferences.appLockEnabled && preferences.hasAppPin,
                        testTag = "toggle_app_lock",
                        onCheckedChange = { wantEnable ->
                            if (wantEnable && !preferences.hasAppPin) {
                                activePinSetup = PinDialogPurpose.CREATE_APP_PIN
                            } else {
                                onToggleAppLock(wantEnable)
                            }
                        },
                        actionLabel = if (preferences.hasAppPin) "Change App PIN" else "Set Up App PIN",
                        onActionClick = { activePinSetup = PinDialogPurpose.CREATE_APP_PIN }
                    )
                }

                item {
                    SecurityToggleRowCard(
                        icon = Icons.Filled.Fingerprint,
                        title = "Biometric / Device Lock",
                        subtitle = if (biometricSupported) {
                            "Use fingerprint, face, or device screen lock to unlock the vault and authorize sandbox payments."
                        } else {
                            "Enroll a fingerprint or screen lock in Android Settings to enable biometric unlock."
                        },
                        checked = preferences.biometricEnabled && biometricSupported,
                        enabled = biometricSupported,
                        testTag = "toggle_biometric_lock",
                        onCheckedChange = { wantEnable ->
                            if (wantEnable) {
                                SecurityEngine.launchBiometricPrompt(
                                    context = context,
                                    title = "Enable Biometric Vault",
                                    subtitle = "Confirm your fingerprint or device credential",
                                    onSuccess = { onToggleBiometric(true) },
                                    onError = { /* Keep off if cancelled */ }
                                )
                            } else {
                                onToggleBiometric(false)
                            }
                        }
                    )
                }

                item {
                    SecurityToggleRowCard(
                        icon = Icons.Filled.NoPhotography,
                        title = "Screenshot & Recents Shield (FLAG_SECURE)",
                        subtitle = "Blocks screenshots, screen recording, and blanks your app preview in Android Recents.",
                        checked = preferences.screenshotProtectionEnabled,
                        testTag = "toggle_screenshot_shield",
                        onCheckedChange = onToggleScreenshotShield
                    )
                }

                item {
                    PremiumSurfaceCard {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                            ) {
                                Icon(Icons.Filled.Security, contentDescription = "Payment PIN", tint = semantic.gold)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Payment Confirmation PIN",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (preferences.hasPaymentPin) {
                                            "Active • Required before Funding Escrow, Releasing Payouts, Issuing Refunds & Signing Agreements."
                                        } else {
                                            "Not set yet • Set a 4-digit PIN to authorize every financial transaction."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                PremiumStatusPill(
                                    label = if (preferences.hasPaymentPin) "ACTIVE" else "SETUP",
                                    foreground = if (preferences.hasPaymentPin) semantic.escrow else semantic.warning,
                                    background = if (preferences.hasPaymentPin) semantic.escrowBg else semantic.warningBg
                                )
                            }
                            PremiumPrimaryButton(
                                text = if (preferences.hasPaymentPin) "Change Payment Confirmation PIN" else "Create Payment Confirmation PIN",
                                icon = Icons.Filled.LockReset,
                                onClick = { activePinSetup = PinDialogPurpose.CREATE_PAYMENT_PIN },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setup_payment_pin_button")
                            )
                        }
                    }
                }

                item {
                    PremiumSurfaceCard(elevated = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                            ) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = "Verified Architecture", tint = semantic.success)
                                Text(
                                    text = "Always-On Backend Safeguards",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            HorizontalDivider(color = semantic.cardBorder)
                            SecurityBullet("Immutable Post-Funding Amounts: Firestore rules reject any fee change once Escrow is funded.")
                            SecurityBullet("Role-Locked Two-Way Escrow: Only Clients can release Escrow; only Advocates/Admins can issue Credit Note refunds.")
                            SecurityBullet("Tamper-Evident SHA-256 Ledger: Every payment & refund chains a verifiable receipt hash.")
                            SecurityBullet("Append-Only Audit Trail: Security & payment events cannot be edited or deleted.")
                        }
                    }
                }
            }
        }
    }

    activePinSetup?.let { purpose ->
        PinAuthModal(
            purpose = purpose,
            actionTitle = if (purpose == PinDialogPurpose.CREATE_APP_PIN) "Create App Vault PIN" else "Create Payment Confirmation PIN",
            actionSubtitle = "Choose a 4-digit PIN. Protected locally with random salt + PBKDF2-HMAC-SHA256.",
            preferences = preferences,
            onDismiss = { activePinSetup = null },
            onPinCreated = { record ->
                if (purpose == PinDialogPurpose.CREATE_APP_PIN) {
                    onSaveAppPin(record)
                } else {
                    onSavePaymentPin(record)
                }
                activePinSetup = null
            }
        )
    }
}

@Composable
private fun SecurityToggleRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = checked,
                    enabled = enabled,
                    onCheckedChange = onCheckedChange,
                    modifier = Modifier.testTag(testTag)
                )
            }
            if (actionLabel != null && onActionClick != null) {
                TextButton(
                    onClick = onActionClick,
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SecurityBullet(text: String) {
    val semantic = MaterialTheme.appColors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = semantic.success,
            modifier = Modifier.padding(top = 2.dp).size(15.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
