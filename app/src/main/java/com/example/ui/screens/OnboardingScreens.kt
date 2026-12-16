package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.GoogleSignInButton
import com.example.core.LocalAppStrings
import com.example.data.UserRole
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.BciComplianceBanner
import com.example.ui.components.BrandCrestBadge
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.theme.appColors
import com.google.firebase.auth.FirebaseUser

@Composable
fun SplashLoadingScreen() {
    val semantic = MaterialTheme.appColors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(semantic.heroStart, semantic.heroMid, semantic.heroEnd))),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_legal_hero_banner_1797421711781),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.14f)
        )
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BrandCrestBadge(sizeDp = 88)
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "HIRE ADVOCATE",
                style = MaterialTheme.typography.displaySmall,
                color = semantic.onHero,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "All-India Legal Services Platform",
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.goldBright,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(32.dp))
            CircularProgressIndicator(
                color = semantic.goldBright,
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
    val semantic = MaterialTheme.appColors
    var currentChoice by remember(selectedCode) { mutableStateOf(selectedCode) }

    val options = listOf(
        Triple("EN", "English", "Continue in English • All India" to "EN"),
        Triple("GU", "ગુજરાતી", "ગુજરાતીમાં આગળ વધો • Gujarat & India" to "ગુ"),
        Triple("HI", "हिन्दी", "हिन्दी में आगे बढ़ें • संपूर्ण भारत" to "हि")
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
            Spacer(modifier = Modifier.height(18.dp))
            BrandCrestBadge(sizeDp = 72)
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                color = semantic.goldBg,
                shape = AppDesignTokens.PillShape,
                border = BorderStroke(1.dp, semantic.goldBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Translate,
                        contentDescription = null,
                        tint = semantic.onGoldBg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "MULTILINGUAL LEGAL WORKSPACE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = semantic.onGoldBg
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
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
            Spacer(modifier = Modifier.height(26.dp))

            options.forEach { (code, nativeTitle, meta) ->
                val (sub, monogram) = meta
                val selected = currentChoice == code
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { currentChoice = code }
                        .testTag("language_option_$code"),
                    shape = AppDesignTokens.CardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else semantic.cardSurface
                    ),
                    border = BorderStroke(
                        width = if (selected) 1.8.dp else 1.dp,
                        color = if (selected) semantic.gold else semantic.cardBorder
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (selected && !semantic.isDark) 3.dp else 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                modifier = Modifier.size(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) semantic.heroMid else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = monogram,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) semantic.goldBright else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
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
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected",
                                tint = semantic.gold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
            Button(
                onClick = { onSelectLanguage(currentChoice) },
                shape = AppDesignTokens.InputShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_language_button")
            ) {
                Text(strings.continueText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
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
    val semantic = MaterialTheme.appColors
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
                .widthIn(max = 580.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Segmented quick language switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.cardSurface,
                    border = BorderStroke(1.dp, semantic.cardBorder)
                ) {
                    Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf("EN" to "EN", "GU" to "ગુજ", "HI" to "हिन्दी").forEach { (code, label) ->
                            val isSelected = selectedLanguage == code
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onChangeLanguage(code) },
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Flagship Editorial Header Card with Generated Architectural Legal Artwork
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = AppDesignTokens.HeroShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, semantic.gold.copy(alpha = 0.55f)),
                shadowElevation = 6.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(semantic.heroStart, semantic.heroMid, semantic.heroEnd)))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_legal_hero_banner_1797421711781),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.24f)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BrandCrestBadge(sizeDp = 64)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = strings.appTitle.uppercase(),
                            style = MaterialTheme.typography.headlineMedium,
                            color = semantic.onHero,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = strings.tagline,
                            style = MaterialTheme.typography.bodyMedium,
                            color = semantic.goldBright,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RoleTagPill("Client")
                            RoleTagPill("Advocate")
                            RoleTagPill("Agent")
                            RoleTagPill("Admin")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            PremiumSectionHeader(
                title = "New to Hire Advocate? Register Manually",
                subtitle = "Choose your account type to open its dedicated form. Verify with Google Sign-In at the final step."
            )
            Spacer(modifier = Modifier.height(12.dp))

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

            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = semantic.cardBorder)
                Text(
                    text = "  OR SIGN IN WITH GOOGLE  ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = semantic.cardBorder)
            }
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = strings.signInTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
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
                    .clip(AppDesignTokens.InputShape)
                    .clickable { consentChecked = !consentChecked }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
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
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = { onOpenLegalCenter("privacy_policy") },
                    modifier = Modifier.testTag("auth_open_privacy_policy")
                ) {
                    Text("DPDP Privacy", style = MaterialTheme.typography.labelMedium)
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
                shape = AppDesignTokens.InputShape,
                border = BorderStroke(1.dp, semantic.goldBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("auth_open_user_manual_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoStories,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("User Manual, App Flow & Payment Guide (EN / हि / गु)")
            }

            Spacer(modifier = Modifier.height(12.dp))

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
                    color = semantic.errorBg,
                    shape = AppDesignTokens.InputShape,
                    border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = authError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            BciComplianceBanner()

            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                color = semantic.cardElevated,
                shape = AppDesignTokens.InputShape,
                border = BorderStroke(1.dp, semantic.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = semantic.gold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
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
    val semantic = MaterialTheme.appColors
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = AppDesignTokens.CardShape,
        colors = CardDefaults.cardColors(containerColor = semantic.cardSurface),
        border = BorderStroke(1.dp, semantic.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = if (semantic.isDark) 0.dp else 1.5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = semantic.goldBg.copy(alpha = 0.8f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.8.dp, semantic.goldBorder)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = semantic.onGoldBg,
                    modifier = Modifier
                        .padding(11.dp)
                        .size(23.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open $title",
                tint = semantic.gold
            )
        }
    }
}

@Composable
private fun RoleTagPill(label: String) {
    val semantic = MaterialTheme.appColors
    Surface(
        color = Color.White.copy(alpha = 0.12f),
        shape = AppDesignTokens.PillShape,
        border = BorderStroke(0.8.dp, semantic.gold.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = semantic.onHero,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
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
    val semantic = MaterialTheme.appColors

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
                PremiumHeroCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = semantic.goldBright,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Super Admin Access Verified",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = semantic.onHero,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Launch Admin Console immediately or register a workspace profile below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.onHeroMuted
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = onOpenAdminDirectly,
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.goldBright,
                                contentColor = semantic.heroEnd
                            ),
                            modifier = Modifier.testTag("enter_admin_console_button")
                        ) {
                            Text("Admin", fontWeight = FontWeight.Bold)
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
