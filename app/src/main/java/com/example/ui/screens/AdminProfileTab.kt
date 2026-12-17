package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.auth.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.core.DocumentAttachmentHelper
import com.example.data.AdminAuthSecurityState
import com.example.data.AdminInviteRecord
import com.example.data.AdminRoleDoc
import com.example.data.PreRegisteredUserRecord
import com.example.data.ProvisionableRole
import com.example.data.UserProfile
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumPrimaryButton
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatShortDate
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState
import kotlinx.coroutines.launch

private enum class AdminProfileSubTab(val label: String) {
    PROFILE("Profile"),
    SECURITY("Email & Password"),
    TEAM("Admins & Team")
}

@Composable
fun AdminProfileTab(
    currentAdminUid: String,
    currentAdminEmail: String,
    myAdminProfileState: UiState<AdminRoleDoc?>,
    userProfile: UserProfile?,
    authSecurityState: AdminAuthSecurityState,
    adminTeamState: UiState<List<AdminRoleDoc>>,
    adminInvitesState: UiState<List<AdminInviteRecord>>,
    preRegisteredUsersState: UiState<List<PreRegisteredUserRecord>>,
    isBusy: Boolean,
    feedback: Pair<Boolean, String>?,
    pendingReauthReason: String?,
    onClearFeedback: () -> Unit,
    onSaveProfile: (
        displayName: String,
        phone: String?,
        designation: String,
        bio: String?,
        alertEmail: String?,
        city: String?,
        district: String?,
        state: String?,
        photoUrl: String?,
        preferredLanguage: String
    ) -> Unit,
    onRefreshSecurity: (syncEmailToFirestore: Boolean) -> Unit,
    onRequestEmailChange: (newEmail: String, currentPassword: String?) -> Unit,
    onLinkPassword: (newPassword: String) -> Unit,
    onChangePassword: (currentPassword: String, newPassword: String) -> Unit,
    onSendPasswordReset: (targetEmail: String) -> Unit,
    onReauthWithPassword: (String) -> Unit,
    onReauthWithGoogle: () -> Unit,
    onDismissReauth: () -> Unit,
    onOpenCreateUserOrAdmin: (ProvisionableRole) -> Unit,
    onRevokeAdmin: (AdminRoleDoc, fallbackRole: String) -> Unit,
    onRevokeInvite: (AdminInviteRecord) -> Unit,
    onCancelPreReg: (PreRegisteredUserRecord) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = MaterialTheme.appColors
    val adminDoc = (myAdminProfileState as? UiState.Success)?.data
    val effectiveEmail = authSecurityState.authEmail.ifBlank { adminDoc?.email.orEmpty().ifBlank { currentAdminEmail } }
    val isCurrentPrimary = adminDoc?.isPrimary == true || effectiveEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)

    var subTab by remember { mutableStateOf(AdminProfileSubTab.PROFILE) }
    var revokeTarget by remember { mutableStateOf<AdminRoleDoc?>(null) }

    var displayName by remember(adminDoc?.displayName, userProfile?.displayName) {
        mutableStateOf(adminDoc?.displayName?.takeIf { it.isNotBlank() } ?: userProfile?.displayName.orEmpty().ifBlank { "Super Admin" })
    }
    var phone by remember(adminDoc?.phone, userProfile?.phone) {
        mutableStateOf(adminDoc?.phone ?: userProfile?.phone.orEmpty())
    }
    var designation by remember(adminDoc?.designation) {
        mutableStateOf(adminDoc?.designation?.takeIf { it.isNotBlank() } ?: if (isCurrentPrimary) "Primary Super Administrator" else "Super Administrator")
    }
    var bio by remember(adminDoc?.bio) { mutableStateOf(adminDoc?.bio.orEmpty()) }
    var alertEmail by remember(adminDoc?.alertEmail) { mutableStateOf(adminDoc?.alertEmail.orEmpty()) }
    var city by remember(adminDoc?.city, userProfile?.city) { mutableStateOf(adminDoc?.city ?: userProfile?.city ?: "Surat") }
    var district by remember(adminDoc?.district, userProfile?.district) { mutableStateOf(adminDoc?.district ?: userProfile?.district ?: "Surat") }
    var state by remember(adminDoc?.state, userProfile?.state) { mutableStateOf(adminDoc?.state ?: userProfile?.state ?: "Gujarat") }
    var photoUrl by remember(adminDoc?.photoUrl, userProfile?.photoUrl) {
        mutableStateOf(adminDoc?.photoUrl ?: userProfile?.photoUrl)
    }
    var preferredLang by remember(userProfile?.preferredLanguage) { mutableStateOf(userProfile?.preferredLanguage ?: "EN") }
    var uploadingPhoto by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                uploadingPhoto = true
                DocumentAttachmentHelper.encodeProfilePhotoDataUri(context, uri)
                    .onSuccess { dataUri ->
                        photoUrl = dataUri
                        uploadingPhoto = false
                        onSaveProfile(
                            displayName.trim().ifBlank { "Super Admin" },
                            phone.trim().ifBlank { null },
                            designation.trim().ifBlank { "Super Administrator" },
                            bio.trim().ifBlank { null },
                            alertEmail.trim().ifBlank { null },
                            city.trim().ifBlank { null },
                            district.trim().ifBlank { null },
                            state.trim().ifBlank { null },
                            dataUri,
                            preferredLang
                        )
                    }
                    .onFailure { err ->
                        uploadingPhoto = false
                        onShowMessage(err.localizedMessage ?: "Failed to process profile photo.")
                    }
            }
        }
    }

    val adminsList = (adminTeamState as? UiState.Success)?.data.orEmpty()
    val invitesList = (adminInvitesState as? UiState.Success)?.data.orEmpty()
    val preRegsList = (preRegisteredUsersState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        contentPadding = PaddingValues(top = AppSpacing.sm, bottom = AppSpacing.xl)
    ) {
        item {
            PremiumHeroCard(goldBorderAlpha = 0.6f) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        UserAvatar(
                            name = displayName,
                            photoUrl = photoUrl,
                            sizeDp = 70,
                            showGoldRing = true,
                            isVerified = true
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = displayName.ifBlank { "Super Admin" },
                                style = MaterialTheme.typography.titleMedium,
                                color = semantic.onHero,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = effectiveEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.goldBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = designation,
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onHeroMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PremiumStatusPill(
                            label = if (isCurrentPrimary) "Primary Super Admin" else "Super Admin",
                            foreground = semantic.goldBright,
                            background = semantic.heroEnd
                        )
                        PremiumStatusPill(
                            label = if (authSecurityState.isGoogleLinked) "Google Linked" else "No Google Link",
                            foreground = if (authSecurityState.isGoogleLinked) semantic.success else semantic.warning,
                            background = if (authSecurityState.isGoogleLinked) semantic.successBg else semantic.warningBg
                        )
                        PremiumStatusPill(
                            label = if (authSecurityState.isPasswordLinked) "Password Linked" else "Password Not Set",
                            foreground = if (authSecurityState.isPasswordLinked) semantic.success else semantic.info,
                            background = if (authSecurityState.isPasswordLinked) semantic.successBg else semantic.infoBg
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            enabled = !uploadingPhoto && !isBusy,
                            shape = AppDesignTokens.PillShape,
                            border = BorderStroke(1.dp, semantic.goldBright.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_change_photo_btn")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (uploadingPhoto) "Saving..." else "Change Photo", color = semantic.goldBright)
                        }
                        OutlinedButton(
                            onClick = { onRefreshSecurity(true) },
                            enabled = !isBusy,
                            shape = AppDesignTokens.PillShape,
                            border = BorderStroke(1.dp, semantic.onHeroMuted.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_sync_session_btn")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = semantic.onHero, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Auth", color = semantic.onHero)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminProfileSubTab.entries.forEach { tab ->
                    FilterChip(
                        selected = subTab == tab,
                        onClick = { subTab = tab },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("admin_profile_subtab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        if (feedback != null) {
            item {
                val (ok, msg) = feedback
                AnimatedVisibility(visible = true, enter = fadeIn()) {
                    Surface(
                        color = if (ok) semantic.successBg else semantic.errorBg,
                        shape = AppDesignTokens.InputShape,
                        border = BorderStroke(1.dp, (if (ok) semantic.success else semantic.error).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Security,
                                contentDescription = null,
                                tint = if (ok) semantic.success else semantic.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ok) semantic.success else semantic.error,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onClearFeedback) {
                                Icon(Icons.Filled.Close, contentDescription = "Dismiss message", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        when (subTab) {
            AdminProfileSubTab.PROFILE -> {
                item {
                    PremiumSurfaceCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PremiumSectionHeader(
                                title = "Executive Admin Details",
                                subtitle = "Updates your Admin Registry, User Profile & Firebase display name."
                            )
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it.take(100) },
                                label = { Text("Display Name *") },
                                singleLine = true,
                                shape = AppDesignTokens.InputShape,
                                colors = AppDesignTokens.outlinedTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_profile_name_input")
                            )
                            OutlinedTextField(
                                value = designation,
                                onValueChange = { designation = it.take(80) },
                                label = { Text("Designation / Role Title *") },
                                singleLine = true,
                                shape = AppDesignTokens.InputShape,
                                colors = AppDesignTokens.outlinedTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_profile_designation_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { phone = it.take(25) },
                                    label = { Text("Phone Number") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    shape = AppDesignTokens.InputShape,
                                    colors = AppDesignTokens.outlinedTextFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = alertEmail,
                                    onValueChange = { alertEmail = it.take(150) },
                                    label = { Text("Alert / Recovery Email") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    shape = AppDesignTokens.InputShape,
                                    colors = AppDesignTokens.outlinedTextFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            OutlinedTextField(
                                value = bio,
                                onValueChange = { bio = it.take(320) },
                                label = { Text("Governance Bio / Responsibilities") },
                                minLines = 2,
                                maxLines = 4,
                                shape = AppDesignTokens.InputShape,
                                colors = AppDesignTokens.outlinedTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Preferred Language", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("EN" to "English", "GU" to "ગુજરાતી", "HI" to "हिन्दी").forEach { (code, label) ->
                                    FilterChip(
                                        selected = preferredLang == code,
                                        onClick = { preferredLang = code },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            PremiumPrimaryButton(
                                text = if (isBusy) "Saving Profile..." else "Save Admin Profile",
                                enabled = !isBusy && displayName.trim().isNotEmpty(),
                                onClick = {
                                    onSaveProfile(
                                        displayName.trim(),
                                        phone.trim().ifBlank { null },
                                        designation.trim().ifBlank { "Super Administrator" },
                                        bio.trim().ifBlank { null },
                                        alertEmail.trim().ifBlank { null },
                                        city.trim().ifBlank { null },
                                        district.trim().ifBlank { null },
                                        state.trim().ifBlank { null },
                                        photoUrl,
                                        preferredLang
                                    )
                                },
                                icon = Icons.Filled.CheckCircle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_profile_save_btn")
                            )
                        }
                    }
                }
            }

            AdminProfileSubTab.SECURITY -> {
                item {
                    AdminChangeLoginEmailCard(
                        effectiveEmail = effectiveEmail,
                        isCurrentPrimary = isCurrentPrimary,
                        authSecurityState = authSecurityState,
                        isBusy = isBusy,
                        onRequestEmailChange = onRequestEmailChange
                    )
                }
                item {
                    AdminPasswordSecurityCard(
                        effectiveEmail = effectiveEmail,
                        authSecurityState = authSecurityState,
                        isBusy = isBusy,
                        onLinkPassword = onLinkPassword,
                        onChangePassword = onChangePassword,
                        onSendPasswordReset = onSendPasswordReset
                    )
                }
            }

            AdminProfileSubTab.TEAM -> {
                item {
                    PremiumSurfaceCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PremiumSectionHeader(
                                title = "Provision Users & Super Admins",
                                subtitle = "Create Clients, Advocates, Agents, or Co-Admins via Google pre-registration or temporary password."
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                PremiumPrimaryButton(
                                    text = "Create User / Role",
                                    onClick = { onOpenCreateUserOrAdmin(ProvisionableRole.CLIENT) },
                                    icon = Icons.Filled.PersonAdd,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_team_create_user_btn")
                                )
                                Button(
                                    onClick = { onOpenCreateUserOrAdmin(ProvisionableRole.ADMIN) },
                                    shape = AppDesignTokens.InputShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = semantic.gold,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("admin_team_create_admin_btn")
                                ) {
                                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("New Admin", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                item {
                    PremiumSectionHeader(
                        title = "Active Super Admins (${adminsList.size})",
                        subtitle = "Primary Admin cannot be revoked. Co-Admins can be revoked to Client/Advocate/Agent."
                    )
                }

                when (adminTeamState) {
                    is UiState.Loading -> item { PremiumShimmerLoadingList(itemCount = 2) }
                    is UiState.Error -> item { EmptyStateCard(title = "Admins unavailable", subtitle = adminTeamState.message) }
                    is UiState.Success -> {
                        if (adminsList.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.AdminPanelSettings,
                                    title = "No Super Admins Found",
                                    subtitle = "Use New Admin above to appoint a Co-Admin."
                                )
                            }
                        } else {
                            items(adminsList, key = { it.id.ifBlank { it.userId }.ifBlank { it.email } }) { adm ->
                                val admUid = adm.id.ifBlank { adm.userId }
                                val isProtected = adm.isPrimary || adm.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, true)
                                val isSelf = admUid == currentAdminUid
                                PremiumSurfaceCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        UserAvatar(name = adm.displayName.ifBlank { adm.email }, photoUrl = adm.photoUrl, sizeDp = 44, showGoldRing = isProtected)
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = adm.displayName.ifBlank { adm.email } + if (isSelf) " (You)" else "",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(adm.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(adm.designation.ifBlank { "Super Administrator" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        if (isProtected) {
                                            PremiumStatusPill(label = "Primary Protected", foreground = semantic.gold, background = semantic.goldBg)
                                        } else if (!isSelf) {
                                            OutlinedButton(
                                                onClick = { revokeTarget = adm },
                                                enabled = !isBusy,
                                                shape = AppDesignTokens.InputShape,
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.error),
                                                border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("revoke_admin_btn_$admUid")
                                            ) { Text("Revoke") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (invitesList.isNotEmpty()) {
                    item {
                        PremiumSectionHeader(
                            title = "Admin Invitations (${invitesList.size})",
                            subtitle = "Automatically claimed when the invited email signs in and verifies."
                        )
                    }
                    items(invitesList, key = { it.id }) { inv ->
                        val isPending = inv.status == "PENDING"
                        PremiumSurfaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(inv.displayName.ifBlank { inv.email }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(inv.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "${inv.designation} • Created ${formatShortDate(inv.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                if (isPending) {
                                    TextButton(
                                        onClick = { onRevokeInvite(inv) },
                                        colors = ButtonDefaults.textButtonColors(contentColor = semantic.error),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Revoke") }
                                } else {
                                    PremiumStatusPill(
                                        label = inv.status,
                                        foreground = if (inv.status == "CLAIMED") semantic.success else semantic.error,
                                        background = if (inv.status == "CLAIMED") semantic.successBg else semantic.errorBg
                                    )
                                }
                            }
                        }
                    }
                }

                if (preRegsList.isNotEmpty()) {
                    item {
                        PremiumSectionHeader(
                            title = "Pre-Registered Users (${preRegsList.size})",
                            subtitle = "Pending Google Sign-In or temporary-password onboardings."
                        )
                    }
                    items(preRegsList, key = { it.id }) { pre ->
                        val isPending = pre.status == "PENDING"
                        PremiumSurfaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(pre.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(pre.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "Role: ${pre.role} • ${pre.onboardingMode} • ${formatShortDate(pre.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                if (isPending) {
                                    TextButton(
                                        onClick = { onCancelPreReg(pre) },
                                        colors = ButtonDefaults.textButtonColors(contentColor = semantic.error),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) { Text("Cancel") }
                                } else {
                                    PremiumStatusPill(
                                        label = pre.status,
                                        foreground = if (pre.status == "CLAIMED") semantic.success else semantic.error,
                                        background = if (pre.status == "CLAIMED") semantic.successBg else semantic.errorBg
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    revokeTarget?.let { target ->
        AdminRevokeRoleDialog(
            target = target,
            onDismiss = { revokeTarget = null },
            onConfirm = { fallbackRole ->
                onRevokeAdmin(target, fallbackRole)
                revokeTarget = null
            }
        )
    }

    if (pendingReauthReason != null) {
        AdminReauthenticateDialog(
            reason = pendingReauthReason,
            isPasswordLinked = authSecurityState.isPasswordLinked,
            isBusy = isBusy,
            onReauthWithPassword = onReauthWithPassword,
            onReauthWithGoogle = onReauthWithGoogle,
            onDismiss = onDismissReauth
        )
    }
}
