package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PublicOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.LegalEnquiry
import com.example.data.UserProfile
import com.example.data.VerificationDocument
import com.example.data.VerificationStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumKpiTile
import com.example.ui.components.PremiumPrimaryButton
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerificationBadgeChip
import com.example.ui.components.formatShortDate
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState

enum class AdvocateDirectoryFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    VERIFIED("Verified"),
    REJECTED("Rejected"),
    UNLISTED("Hidden")
}

enum class AdvocateDirectorySort(val label: String) {
    PENDING_FIRST("Pending First"),
    NEWEST("Newest"),
    EXPERIENCE("Most Experienced"),
    NAME_ASC("Name A-Z")
}

data class AdminAdvocateDirectorySummary(
    val total: Int,
    val pending: Int,
    val verified: Int,
    val rejected: Int,
    val listedPublicly: Int,
    val unlisted: Int,
    val linkedAccounts: Int,
    val duplicateEnrollmentKeys: Set<String>
)

object AdminAdvocatesLogic {
    fun summarize(advocates: List<AdvocateProfile>, usersById: Map<String, UserProfile>): AdminAdvocateDirectorySummary {
        val enrCounts = advocates
            .map { it.enrollmentNumber.trim().lowercase() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()

        return AdminAdvocateDirectorySummary(
            total = advocates.size,
            pending = advocates.count { VerificationStatus.fromWire(it.verificationStatus) == VerificationStatus.PENDING },
            verified = advocates.count { VerificationStatus.fromWire(it.verificationStatus) == VerificationStatus.VERIFIED },
            rejected = advocates.count { VerificationStatus.fromWire(it.verificationStatus) == VerificationStatus.REJECTED },
            listedPublicly = advocates.count { it.listedPublicly },
            unlisted = advocates.count { !it.listedPublicly },
            linkedAccounts = advocates.count { adv ->
                val key = adv.userId.ifBlank { adv.id }
                usersById.containsKey(key)
            },
            duplicateEnrollmentKeys = enrCounts.filterValues { it > 1 }.keys
        )
    }

    fun findUnprofiledAdvocateUsers(
        users: List<UserProfile>,
        advocates: List<AdvocateProfile>
    ): List<UserProfile> {
        val existingAdvIds = advocates.flatMap { listOf(it.id, it.userId) }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
        return users.filter { user ->
            user.role.equals("ADVOCATE", ignoreCase = true) &&
                user.id.ifBlank { user.userId } !in existingAdvIds
        }
    }

    fun filterAndSort(
        advocates: List<AdvocateProfile>,
        usersById: Map<String, UserProfile>,
        filter: AdvocateDirectoryFilter,
        sort: AdvocateDirectorySort,
        query: String
    ): List<AdvocateProfile> {
        val q = query.trim().lowercase()
        val filtered = advocates.filter { adv ->
            val st = VerificationStatus.fromWire(adv.verificationStatus)
            val statusMatches = when (filter) {
                AdvocateDirectoryFilter.ALL -> true
                AdvocateDirectoryFilter.PENDING -> st == VerificationStatus.PENDING
                AdvocateDirectoryFilter.VERIFIED -> st == VerificationStatus.VERIFIED
                AdvocateDirectoryFilter.REJECTED -> st == VerificationStatus.REJECTED
                AdvocateDirectoryFilter.UNLISTED -> !adv.listedPublicly
            }
            if (!statusMatches) return@filter false
            if (q.isEmpty()) return@filter true

            val linkedEmail = usersById[adv.userId.ifBlank { adv.id }]?.email.orEmpty().lowercase()
            adv.fullName.lowercase().contains(q) ||
                adv.enrollmentNumber.lowercase().contains(q) ||
                adv.stateBarCouncil.lowercase().contains(q) ||
                adv.city.lowercase().contains(q) ||
                adv.district.lowercase().contains(q) ||
                adv.state.lowercase().contains(q) ||
                adv.qualifications.lowercase().contains(q) ||
                adv.practiceAreas.any { it.lowercase().contains(q) } ||
                adv.courts.any { it.lowercase().contains(q) } ||
                (adv.professionalContact ?: "").lowercase().contains(q) ||
                linkedEmail.contains(q)
        }

        return when (sort) {
            AdvocateDirectorySort.PENDING_FIRST -> filtered.sortedWith(
                compareBy<AdvocateProfile> {
                    when (VerificationStatus.fromWire(it.verificationStatus)) {
                        VerificationStatus.PENDING -> 0
                        VerificationStatus.REJECTED -> 1
                        VerificationStatus.VERIFIED -> 2
                    }
                }.thenByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            )
            AdvocateDirectorySort.NEWEST -> filtered.sortedByDescending { it.createdAt?.seconds ?: it.updatedAt?.seconds ?: 0L }
            AdvocateDirectorySort.EXPERIENCE -> filtered.sortedByDescending { it.yearsOfPractice }
            AdvocateDirectorySort.NAME_ASC -> filtered.sortedBy { it.fullName.lowercase() }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAdvocatesTab(
    advocatesState: UiState<List<AdvocateProfile>>,
    users: List<UserProfile>,
    enquiries: List<LegalEnquiry>,
    reviews: List<AdvocateReview>,
    selectedAdvocateDocsState: UiState<List<VerificationDocument>>,
    onSelectAdvocateForDocs: (String?) -> Unit,
    onVerifyAdvocate: (AdvocateProfile, VerificationStatus, String, Boolean?) -> Unit,
    onToggleAdvocateListing: (AdvocateProfile, Boolean) -> Unit,
    onReviewVerificationDoc: (AdvocateProfile, VerificationDocument, String, String?, List<String>) -> Unit,
    onEditAdvocate: (AdvocateProfile) -> Unit,
    onDeleteAdvocate: (AdvocateProfile) -> Unit,
    onOpenOnboard: (UserProfile?) -> Unit
) {
    val semantic = MaterialTheme.appColors
    var filter by remember { mutableStateOf(AdvocateDirectoryFilter.ALL) }
    var sort by remember { mutableStateOf(AdvocateDirectorySort.PENDING_FIRST) }
    var searchQuery by remember { mutableStateOf("") }
    var showUnprofiledBannerExpanded by remember { mutableStateOf(false) }
    var inspectTargetId by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<AdvocateProfile?>(null) }

    DisposableEffect(inspectTargetId) {
        onSelectAdvocateForDocs(inspectTargetId)
        onDispose {
            onSelectAdvocateForDocs(null)
        }
    }

    val usersById = remember(users) {
        users.associateBy { it.id.ifBlank { it.userId } }
    }
    val mattersCountByAdvId = remember(enquiries) {
        enquiries.groupingBy { it.advocateId }.eachCount()
    }
    val reviewsCountByAdvId = remember(reviews) {
        reviews.groupingBy { it.advocateId }.eachCount()
    }

    val allAdvocates = (advocatesState as? UiState.Success)?.data.orEmpty()
    val summary = remember(allAdvocates, usersById) {
        AdminAdvocatesLogic.summarize(allAdvocates, usersById)
    }
    val unprofiledAdvocateUsers = remember(users, allAdvocates) {
        AdminAdvocatesLogic.findUnprofiledAdvocateUsers(users, allAdvocates)
    }
    val enrollmentFreq = remember(allAdvocates) {
        allAdvocates.map { it.enrollmentNumber.trim().lowercase() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
    }
    val filteredAdvocates = remember(allAdvocates, usersById, filter, sort, searchQuery) {
        AdminAdvocatesLogic.filterAndSort(allAdvocates, usersById, filter, sort, searchQuery)
    }

    val inspectingAdvocate = remember(inspectTargetId, allAdvocates) {
        inspectTargetId?.let { id ->
            allAdvocates.firstOrNull { it.id.ifBlank { it.userId } == id }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth)
                .padding(horizontal = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            contentPadding = PaddingValues(top = AppSpacing.sm, bottom = 28.dp)
        ) {
            item {
                PremiumHeroCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = semantic.gold,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Bar Council & Advocates Desk",
                                style = MaterialTheme.typography.titleMedium,
                                color = semantic.onHero,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Inspect Bar enrollment records, approve uploaded certificates, control public directory visibility, and onboard verified chambers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onHeroMuted
                        )
                        PremiumPrimaryButton(
                            text = "Onboard Verified Advocate",
                            onClick = { onOpenOnboard(null) },
                            icon = Icons.Filled.Add,
                            containerColor = semantic.gold,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_onboard_advocate_button")
                        )
                    }
                }
            }

            // KPI 2x2 Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PremiumKpiTile(
                            label = "Total Chambers",
                            value = "${summary.total}",
                            subtitle = "${summary.linkedAccounts} linked accounts",
                            icon = Icons.Filled.Gavel,
                            tint = MaterialTheme.colorScheme.primary,
                            tintBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { filter = AdvocateDirectoryFilter.ALL }
                        )
                        PremiumKpiTile(
                            label = "Pending Review",
                            value = "${summary.pending}",
                            subtitle = if (summary.pending > 0) "Needs verification" else "Queue clear",
                            icon = Icons.Filled.HourglassTop,
                            tint = if (summary.pending > 0) semantic.warning else semantic.success,
                            tintBg = if (summary.pending > 0) semantic.warningBg else semantic.successBg,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { filter = AdvocateDirectoryFilter.PENDING }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PremiumKpiTile(
                            label = "Verified",
                            value = "${summary.verified}",
                            subtitle = "${summary.rejected} rejected",
                            icon = Icons.Filled.CheckCircle,
                            tint = semantic.success,
                            tintBg = semantic.successBg,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { filter = AdvocateDirectoryFilter.VERIFIED }
                        )
                        PremiumKpiTile(
                            label = "Public Directory",
                            value = "${summary.listedPublicly}",
                            subtitle = "${summary.unlisted} hidden",
                            icon = if (summary.unlisted > 0) Icons.Filled.PublicOff else Icons.Filled.Public,
                            tint = if (summary.unlisted > 0) semantic.info else semantic.escrow,
                            tintBg = if (summary.unlisted > 0) semantic.infoBg else semantic.escrowBg,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    filter = if (summary.unlisted > 0) AdvocateDirectoryFilter.UNLISTED else AdvocateDirectoryFilter.ALL
                                }
                        )
                    }
                }
            }

            // Duplicate Bar Enrollment Warning Banner if any exist
            if (summary.duplicateEnrollmentKeys.isNotEmpty()) {
                item {
                    Surface(
                        shape = AppDesignTokens.CardShape,
                        color = semantic.warningBg,
                        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = semantic.warning)
                            Text(
                                text = "${summary.duplicateEnrollmentKeys.size} duplicate Bar Enrollment number(s) detected across directory profiles. Review cards marked 'DUPLICATE ENR'.",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.warning
                            )
                        }
                    }
                }
            }

            // Unprofiled Advocate Accounts Banner (registered role == ADVOCATE but missing /advocates/{uid})
            if (unprofiledAdvocateUsers.isNotEmpty()) {
                item {
                    PremiumSurfaceCard(
                        accentBorder = semantic.goldBorder,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = semantic.gold)
                                    Column {
                                        Text(
                                            text = "${unprofiledAdvocateUsers.size} Registered Advocate(s) Pending Profile",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "These signed-up Advocate accounts do not yet have a Bar chamber profile.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = { showUnprofiledBannerExpanded = !showUnprofiledBannerExpanded },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (showUnprofiledBannerExpanded) "Hide" else "View (${unprofiledAdvocateUsers.size})")
                                }
                            }
                            if (showUnprofiledBannerExpanded) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                unprofiledAdvocateUsers.forEach { user ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(user.displayName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "${user.email} • ${listOfNotNull(user.city, user.state).joinToString(", ").ifBlank { "India" }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onOpenOnboard(user) },
                                            shape = AppDesignTokens.InputShape,
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Create Profile")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Search, Filter & Sort Controls
            item {
                PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search name, enrollment no., Bar Council, city, court...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = AppDesignTokens.InputShape,
                            colors = AppDesignTokens.outlinedTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_advocates_search_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AdvocateDirectoryFilter.entries.forEach { f ->
                                val count = when (f) {
                                    AdvocateDirectoryFilter.ALL -> summary.total
                                    AdvocateDirectoryFilter.PENDING -> summary.pending
                                    AdvocateDirectoryFilter.VERIFIED -> summary.verified
                                    AdvocateDirectoryFilter.REJECTED -> summary.rejected
                                    AdvocateDirectoryFilter.UNLISTED -> summary.unlisted
                                }
                                FilterChip(
                                    selected = filter == f,
                                    onClick = { filter = f },
                                    label = { Text("${f.label} ($count)") },
                                    modifier = Modifier.testTag("admin_advocates_filter_${f.name.lowercase()}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Sort,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            AdvocateDirectorySort.entries.forEach { s ->
                                FilterChip(
                                    selected = sort == s,
                                    onClick = { sort = s },
                                    label = { Text(s.label) }
                                )
                            }
                            if (searchQuery.isNotBlank() || filter != AdvocateDirectoryFilter.ALL) {
                                TextButton(
                                    onClick = {
                                        searchQuery = ""
                                        filter = AdvocateDirectoryFilter.ALL
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Reset")
                                }
                            }
                        }
                    }
                }
            }

            // Directory List
            when (advocatesState) {
                is UiState.Loading -> {
                    item { PremiumShimmerLoadingList(itemCount = 3) }
                }
                is UiState.Error -> {
                    item {
                        EmptyStateCard(
                            title = "Advocate queue unavailable",
                            subtitle = advocatesState.message,
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    }
                }
                is UiState.Success -> {
                    if (filteredAdvocates.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Gavel,
                                title = if (allAdvocates.isEmpty()) "No advocate profiles yet" else "No matching advocates",
                                subtitle = if (allAdvocates.isEmpty()) {
                                    "Onboard a verified chamber profile above or wait for Advocate registrations."
                                } else {
                                    "Try clearing search or changing the status filter."
                                },
                                actionLabel = if (allAdvocates.isEmpty()) "Onboard Advocate" else "Show All",
                                onAction = {
                                    if (allAdvocates.isEmpty()) onOpenOnboard(null)
                                    else {
                                        searchQuery = ""
                                        filter = AdvocateDirectoryFilter.ALL
                                    }
                                },
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        items(filteredAdvocates, key = { it.id.ifBlank { it.userId } }) { adv ->
                            val advId = adv.id.ifBlank { adv.userId }
                            val linkedUser = usersById[adv.userId.ifBlank { advId }]
                            val enrNorm = adv.enrollmentNumber.trim().lowercase()
                            val dupCount = enrollmentFreq[enrNorm] ?: 0
                            val mattersCount = mattersCountByAdvId[advId] ?: 0
                            val reviewsCount = reviewsCountByAdvId[advId] ?: 0

                            AdminAdvocateCard(
                                advocate = adv,
                                linkedUser = linkedUser,
                                duplicateEnrollmentCount = dupCount,
                                mattersCount = mattersCount,
                                reviewsCount = reviewsCount,
                                onInspect = { inspectTargetId = advId },
                                onEdit = { onEditAdvocate(adv) },
                                onToggleListing = { onToggleAdvocateListing(adv, !adv.listedPublicly) },
                                onDelete = { deleteTarget = adv }
                            )
                        }
                    }
                }
            }
        }
    }

    inspectingAdvocate?.let { adv ->
        val advId = adv.id.ifBlank { adv.userId }
        val linkedUser = usersById[adv.userId.ifBlank { advId }]
        val dupCount = enrollmentFreq[adv.enrollmentNumber.trim().lowercase()] ?: 0
        AdvocateInspectionAndVerifyDialog(
            advocate = adv,
            linkedUser = linkedUser,
            mattersCount = mattersCountByAdvId[advId] ?: 0,
            reviewsCount = reviewsCountByAdvId[advId] ?: 0,
            duplicateEnrollmentCount = dupCount,
            docsState = selectedAdvocateDocsState,
            onEditProfile = {
                inspectTargetId = null
                onEditAdvocate(adv)
            },
            onReviewDoc = { doc, status, note, reasons ->
                onReviewVerificationDoc(adv, doc, status, note, reasons)
            },
            onSaveDecision = { st, note, listed ->
                onVerifyAdvocate(adv, st, note, listed)
                inspectTargetId = null
            },
            onDismiss = { inspectTargetId = null }
        )
    }

    deleteTarget?.let { adv ->
        val advId = adv.id.ifBlank { adv.userId }
        AdminDeleteAdvocateConfirmDialog(
            advocate = adv,
            mattersCount = mattersCountByAdvId[advId] ?: 0,
            reviewsCount = reviewsCountByAdvId[advId] ?: 0,
            onConfirmDelete = {
                onDeleteAdvocate(adv)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminAdvocateCard(
    advocate: AdvocateProfile,
    linkedUser: UserProfile?,
    duplicateEnrollmentCount: Int,
    mattersCount: Int,
    reviewsCount: Int,
    onInspect: () -> Unit,
    onEdit: () -> Unit,
    onToggleListing: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val advId = advocate.id.ifBlank { advocate.userId }
    val isVerified = VerificationStatus.fromWire(advocate.verificationStatus) == VerificationStatus.VERIFIED
    val isSuspendedUser = linkedUser?.accountStatus.equals("SUSPENDED", ignoreCase = true)

    PremiumSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    name = advocate.fullName,
                    photoUrl = advocate.photoUrl ?: linkedUser?.photoUrl,
                    sizeDp = 50,
                    showGoldRing = isVerified,
                    isVerified = isVerified,
                    availabilityStatus = advocate.availabilityStatus
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = advocate.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${advocate.enrollmentNumber} (${advocate.enrollmentDate}) • ${advocate.stateBarCouncil}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VerificationBadgeChip(advocate.verificationStatus)
                PremiumStatusPill(
                    label = if (advocate.listedPublicly) "PUBLIC" else "HIDDEN",
                    foreground = if (advocate.listedPublicly) semantic.success else semantic.warning,
                    background = if (advocate.listedPublicly) semantic.successBg else semantic.warningBg
                )
                PremiumStatusPill(
                    label = if (linkedUser != null) "ACCOUNT LINKED" else "DIRECTORY ONLY",
                    foreground = if (linkedUser != null) semantic.info else MaterialTheme.colorScheme.onSurfaceVariant,
                    background = if (linkedUser != null) semantic.infoBg else MaterialTheme.colorScheme.surfaceVariant
                )
                if (duplicateEnrollmentCount > 1) {
                    PremiumStatusPill(
                        label = "DUPLICATE ENR",
                        foreground = semantic.error,
                        background = semantic.errorBg
                    )
                }
                if (isSuspendedUser) {
                    PremiumStatusPill(
                        label = "USER SUSPENDED",
                        foreground = semantic.error,
                        background = semantic.errorBg
                    )
                }
            }

            Text(
                text = "${advocate.city}, ${advocate.district}, ${advocate.state} - ${advocate.pinCode} • ${advocate.yearsOfPractice} yrs • ${advocate.qualifications}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Practice: ${advocate.practiceAreas.joinToString(", ")} • Courts: ${advocate.courts.take(2).joinToString(", ")}${if (advocate.courts.size > 2) " +${advocate.courts.size - 2}" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = linkedUser?.email ?: advocate.professionalContact ?: "No linked account email",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$mattersCount matters • $reviewsCount reviews • ${formatShortDate(advocate.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!advocate.verificationNote.isNullOrBlank()) {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Remark: ${advocate.verificationNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Action Row (48.dp touch targets)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onInspect,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_adv_inspect_$advId")
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Inspect & Verify", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onEdit,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_adv_edit_btn_$advId")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
                OutlinedButton(
                    onClick = onToggleListing,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_adv_listing_btn_$advId")
                ) {
                    Icon(
                        imageVector = if (advocate.listedPublicly) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (advocate.listedPublicly) "Hide" else "Show")
                }
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = semantic.error),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_adv_delete_btn_$advId")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete")
                }
            }
        }
    }
}
