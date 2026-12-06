package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.auth.GoogleSignInButton
import com.example.core.LocalAppStrings
import com.example.data.UserRole
import com.example.ui.components.BciComplianceBanner
import com.example.ui.components.BrandCrestBadge
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyPrimary
import com.google.firebase.auth.FirebaseUser

@Composable
fun SplashLoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NavyPrimary, NavyDark)))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandCrestBadge(sizeDp = 84)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "HIRE ADVOCATE",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "All-India Legal Services Platform",
                style = MaterialTheme.typography.bodyMedium,
                color = GoldAccent
            )
            Spacer(modifier = Modifier.height(28.dp))
            CircularProgressIndicator(
                color = GoldAccent,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun LanguageSelectionScreen(
    selectedCode: String,
    onSelectLanguage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var currentChoice by remember(selectedCode) { mutableStateOf(selectedCode) }

    val options = listOf(
        Triple("EN", "English", "Continue in English • All India"),
        Triple("GU", "ગુજરાતી", "ગુજરાતીમાં આગળ વધો • Gujarat & India"),
        Triple("HI", "हिन्दी", "हिन्दी में आगे बढ़ें • संपूर्ण भारत")
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            BrandCrestBadge(sizeDp = 68)
            Spacer(modifier = Modifier.height(16.dp))
            Icon(
                imageVector = Icons.Filled.Translate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = strings.chooseLanguageTitle,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = strings.chooseLanguageSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(28.dp))

            options.forEach { (code, nativeTitle, sub) ->
                val selected = currentChoice == code
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { currentChoice = code }
                        .testTag("language_option_$code"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = nativeTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
            Button(
                onClick = { onSelectLanguage(currentChoice) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_language_button")
            ) {
                Text(strings.continueText, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun AuthScreen(
    selectedLanguage: String,
    onChangeLanguage: (String) -> Unit,
    onOpenManualRegister: (UserRole) -> Unit,
    onOpenLegalCenter: (initialDocId: String?) -> Unit = {},
    onOpenUserManual: () -> Unit = {},
    onAuthSuccess: (FirebaseUser) -> Unit
) {
    val strings = LocalAppStrings.current
    var consentChecked by remember { mutableStateOf(true) }
    var authError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Quick language pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                listOf("EN" to "EN", "GU" to "ગુજ", "HI" to "हिन्दी").forEach { (code, label) ->
                    Surface(
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .clickable { onChangeLanguage(code) },
                        color = if (selectedLanguage == code) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selectedLanguage == code) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Navy & Gold Premium Header Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(NavyPrimary, NavyDark)))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BrandCrestBadge(sizeDp = 64)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = strings.appTitle.uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.tagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GoldAccent,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RoleTagPill("Client")
                        RoleTagPill("Advocate")
                        RoleTagPill("Agent")
                        RoleTagPill("Admin")
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Manual Registration Options (Dedicated Pages per Role)
            Text(
                text = "New to Hire Advocate? Register Manually",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Choose your account type to open its dedicated registration form. You can verify with Google Sign-In at the final step.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))

            ManualRegisterEntryCard(
                title = "User / Client Registration",
                subtitle = "Register manually to find nearby verified advocates & submit legal enquiries",
                icon = Icons.Filled.Person,
                tag = "auth_manual_register_client",
                onClick = { onOpenManualRegister(UserRole.CLIENT) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            ManualRegisterEntryCard(
                title = "Advocate Registration",
                subtitle = "Register with Bar Council enrollment, practice areas & office GPS location",
                icon = Icons.Filled.Gavel,
                tag = "auth_manual_register_advocate",
                onClick = { onOpenManualRegister(UserRole.ADVOCATE) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            ManualRegisterEntryCard(
                title = "Agent Registration",
                subtitle = "Register authorized agency / legal coordinator profile (BCI Rule 36 compliant)",
                icon = Icons.Filled.Badge,
                tag = "auth_manual_register_agent",
                onClick = { onOpenManualRegister(UserRole.AGENT) }
            )

            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f))
                Text(
                    text = "  OR SIGN IN WITH GOOGLE  ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = strings.signInTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = strings.signInSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { consentChecked = !consentChecked }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = consentChecked,
                    onCheckedChange = { consentChecked = it },
                    modifier = Modifier.testTag("consent_checkbox")
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.termsConsent,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = { onOpenLegalCenter("privacy_policy") },
                    modifier = Modifier.testTag("auth_open_privacy_policy")
                ) {
                    Text("DPDP Privacy Policy", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = { onOpenLegalCenter("legal_disclaimer") },
                    modifier = Modifier.testTag("auth_open_bci_disclaimer")
                ) {
                    Text("BCI Disclaimer", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = { onOpenLegalCenter(null) },
                    modifier = Modifier.testTag("auth_open_all_legal_docs")
                ) {
                    Text("All 12 Policies", style = MaterialTheme.typography.labelMedium)
                }
            }

            OutlinedButton(
                onClick = onOpenUserManual,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .testTag("auth_open_user_manual_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoStories,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("User Manual, App Flow & Payment Guide (EN / हिन्दी / ગુજરાતી)")
            }

            Spacer(modifier = Modifier.height(6.dp))

            GoogleSignInButton(
                label = strings.signInWithGoogle,
                enabled = consentChecked,
                onAuthSuccess = { user ->
                    authError = null
                    onAuthSuccess(user)
                },
                onAuthError = { msg -> authError = msg }
            )

            AnimatedVisibility(visible = authError != null, enter = fadeIn()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = authError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            BciComplianceBanner()

            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Super Admins: Sign in with your authorized Google account to unlock User Management, Advocate Verification, Payment Dispute Resolution & Security Audit Logs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ManualRegisterEntryCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun RoleTagPill(label: String) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun RoleSelectionScreen(
    defaultName: String,
    email: String,
    isAdmin: Boolean,
    onOpenAdminDirectly: () -> Unit,
    onSelectRoleToRegister: (UserRole) -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.selectRoleTitle,
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Signed in as $defaultName ($email). Select your account type to open its dedicated registration form.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isAdmin) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Super Admin Access Verified",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Launch Admin Console immediately or register a workspace profile below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onOpenAdminDirectly,
                            border = BorderStroke(1.dp, GoldAccent),
                            modifier = Modifier.testTag("enter_admin_console_button")
                        ) {
                            Text("Admin", color = GoldAccent)
                        }
                    }
                }
            }

            ManualRegisterEntryCard(
                title = "${strings.roleClient} Registration",
                subtitle = strings.roleClientDesc,
                icon = Icons.Filled.Person,
                tag = "role_client_card",
                onClick = { onSelectRoleToRegister(UserRole.CLIENT) }
            )
            ManualRegisterEntryCard(
                title = "${strings.roleAdvocate} Registration",
                subtitle = strings.roleAdvocateDesc,
                icon = Icons.Filled.Gavel,
                tag = "role_advocate_card",
                onClick = { onSelectRoleToRegister(UserRole.ADVOCATE) }
            )
            ManualRegisterEntryCard(
                title = "${strings.roleAgent} Registration",
                subtitle = strings.roleAgentDesc,
                icon = Icons.Filled.Badge,
                tag = "role_agent_card",
                onClick = { onSelectRoleToRegister(UserRole.AGENT) }
            )

            Spacer(modifier = Modifier.height(6.dp))
            BciComplianceBanner()

            TextButton(
                onClick = onSignOut,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("role_selection_sign_out")
            ) {
                Text("Use a different Google account (${strings.signOut})")
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
