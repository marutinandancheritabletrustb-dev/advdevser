package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.core.ProDocumentPrintEngine
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.ComplaintRecord
import com.example.data.EnquiryStatus
import com.example.data.LegalEnquiry
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.PayoutWithdrawal
import com.example.data.UserProfile
import com.example.data.WithdrawalStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatShortDate
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors
import com.google.firebase.Timestamp

enum class AdminCrudEntity(val label: String) {
    USERS("Users"),
    ADVOCATES("Advocates"),
    ENQUIRIES("Matters"),
    PAYMENTS("Payments"),
    WITHDRAWALS("Payouts"),
    COMPLAINTS("Complaints"),
    REVIEWS("Reviews")
}

private enum class DateRangeFilter(val label: String, val days: Int?) {
    ALL("All Time", null),
    D7("7 Days", 7),
    D30("30 Days", 30),
    D90("90 Days", 90)
}

private enum class SortOption(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    NAME_ASC("A -> Z")
}

private fun Timestamp?.matchesDays(days: Int?): Boolean {
    if (days == null) return true
    if (this == null) return false
    val cutoff = System.currentTimeMillis() - (days.toLong() * 86_400_000L)
    return this.toDate().time >= cutoff
}

@Composable
fun AdminDataManagerTab(
    currentAdminUid: String,
    users: List<UserProfile>,
    advocates: List<AdvocateProfile>,
    enquiries: List<LegalEnquiry>,
    payments: List<PaymentRecord>,
    withdrawals: List<PayoutWithdrawal>,
    complaints: List<ComplaintRecord>,
    reviews: List<AdvocateReview>,
    onOpenOnboardAdvocate: () -> Unit,
    onOpenCreateAuthUser: () -> Unit = {},
    onEditAdvocate: (AdvocateProfile) -> Unit,
    onToggleUserStatus: (UserProfile, Boolean) -> Unit,
    onInsertUser: (name: String, email: String, phone: String?, role: String, status: String, city: String?, district: String?, state: String?) -> Unit,
    onUpdateUser: (user: UserProfile, name: String, phone: String?, role: String, status: String, city: String?, district: String?, state: String?) -> Unit,
    onDeleteUser: (UserProfile) -> Unit,
    onDeleteAdvocate: (AdvocateProfile) -> Unit,
    onInsertEnquiry: (client: UserProfile, advocate: AdvocateProfile, subject: String, practiceArea: String, description: String, state: String, district: String, courtName: String?, feeEstimateInr: Long?) -> Unit,
    onUpdateEnquiry: (enquiry: LegalEnquiry, subject: String, practiceArea: String, description: String, state: String, district: String, courtName: String?, status: EnquiryStatus, feeEstimateInr: Long?) -> Unit,
    onDeleteEnquiry: (LegalEnquiry) -> Unit,
    onInsertPayment: (enquiry: LegalEnquiry, baseAmountInr: Long, description: String, applyGst18: Boolean, status: PaymentStatus) -> Unit,
    onUpdatePayment: (payment: PaymentRecord, description: String, baseAmountInr: Long, applyGst18: Boolean, status: PaymentStatus, reference: String?, adminNote: String?) -> Unit,
    onDeletePayment: (PaymentRecord) -> Unit,
    onDeleteWithdrawal: (PayoutWithdrawal) -> Unit,
    onUpdateComplaintStatus: (complaintId: String, status: String, note: String) -> Unit,
    onDeleteComplaint: (ComplaintRecord) -> Unit,
    onDeleteReview: (AdvocateReview) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    var activeEntity by remember { mutableStateOf(AdminCrudEntity.USERS) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var roleFilter by remember { mutableStateOf("ALL") }
    var dateRange by remember { mutableStateOf(DateRangeFilter.ALL) }
    var sortOption by remember { mutableStateOf(SortOption.NEWEST) }

    // Modal state
    var showUserDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }
    var showEnquiryDialog by remember { mutableStateOf(false) }
    var editingEnquiry by remember { mutableStateOf<LegalEnquiry?>(null) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var editingPayment by remember { mutableStateOf<PaymentRecord?>(null) }
    var editingComplaint by remember { mutableStateOf<ComplaintRecord?>(null) }
    var pendingDeleteLabel by remember { mutableStateOf<String?>(null) }
    var pendingDeleteAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val q = searchQuery.trim().lowercase()

    fun resetFilters() {
        searchQuery = ""
        statusFilter = "ALL"
        roleFilter = "ALL"
        dateRange = DateRangeFilter.ALL
        sortOption = SortOption.NEWEST
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = AppDesignTokens.MaxContentWidth)
                .padding(horizontal = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            contentPadding = PaddingValues(top = AppSpacing.sm, bottom = AppSpacing.xl)
        ) {
            // Header & Entity Selector
            item {
                PremiumHeroCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Super Admin CRUD Data Manager",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = semantic.onHero,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Insert, edit, activate/deactivate, filter, print & delete platform records.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onHeroMuted
                                )
                            }
                            if (activeEntity in listOf(
                                    AdminCrudEntity.USERS,
                                    AdminCrudEntity.ADVOCATES,
                                    AdminCrudEntity.ENQUIRIES,
                                    AdminCrudEntity.PAYMENTS
                                )
                            ) {
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        when (activeEntity) {
                                            AdminCrudEntity.USERS -> onOpenCreateAuthUser()
                                            AdminCrudEntity.ADVOCATES -> onOpenOnboardAdvocate()
                                            AdminCrudEntity.ENQUIRIES -> {
                                                if (users.isEmpty() || advocates.isEmpty()) {
                                                    onShowMessage("Add at least 1 User and 1 Advocate before creating a Matter.")
                                                } else {
                                                    editingEnquiry = null
                                                    showEnquiryDialog = true
                                                }
                                            }
                                            AdminCrudEntity.PAYMENTS -> {
                                                if (enquiries.isEmpty()) {
                                                    onShowMessage("Create a Matter first before inserting a Payment record.")
                                                } else {
                                                    editingPayment = null
                                                    showPaymentDialog = true
                                                }
                                            }
                                            else -> Unit
                                        }
                                    },
                                    shape = AppDesignTokens.InputShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = semantic.gold,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_crud_insert_btn")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Insert", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (activeEntity == AdminCrudEntity.USERS) "New User / Admin" else "Add", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AdminCrudEntity.entries.forEach { entity ->
                                val count = when (entity) {
                                    AdminCrudEntity.USERS -> users.size
                                    AdminCrudEntity.ADVOCATES -> advocates.size
                                    AdminCrudEntity.ENQUIRIES -> enquiries.size
                                    AdminCrudEntity.PAYMENTS -> payments.size
                                    AdminCrudEntity.WITHDRAWALS -> withdrawals.size
                                    AdminCrudEntity.COMPLAINTS -> complaints.size
                                    AdminCrudEntity.REVIEWS -> reviews.size
                                }
                                FilterChip(
                                    selected = activeEntity == entity,
                                    onClick = {
                                        activeEntity = entity
                                        statusFilter = "ALL"
                                        roleFilter = "ALL"
                                    },
                                    label = { Text("${entity.label} ($count)") },
                                    modifier = Modifier.testTag("admin_crud_entity_${entity.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // Advanced Search + Multi-Filter + Date Range + Sort Bar
            item {
                PremiumSurfaceCard(contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search ${activeEntity.label.lowercase()} by name, ID, email, invoice, city...") },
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
                                .testTag("admin_crud_search_input")
                        )

                        // Status / Role quick chips per active entity
                        val statusChoices: List<String> = when (activeEntity) {
                            AdminCrudEntity.USERS -> listOf("ALL", "ACTIVE", "SUSPENDED")
                            AdminCrudEntity.ADVOCATES -> listOf("ALL", "VERIFIED", "PENDING", "REJECTED")
                            AdminCrudEntity.ENQUIRIES -> listOf("ALL", "SUBMITTED", "IN_PROGRESS", "COMPLETED", "CLOSED")
                            AdminCrudEntity.PAYMENTS -> listOf("ALL", "PENDING", "ESCROW_FUNDED", "RELEASED", "DISPUTED", "REFUNDED")
                            AdminCrudEntity.WITHDRAWALS -> listOf("ALL", "REQUESTED", "PROCESSING", "SETTLED", "REJECTED")
                            AdminCrudEntity.COMPLAINTS -> listOf("ALL", "OPEN", "INVESTIGATING", "RESOLVED", "DISMISSED")
                            AdminCrudEntity.REVIEWS -> listOf("ALL", "5", "4", "3", "2", "1")
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.FilterList, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            statusChoices.forEach { st ->
                                FilterChip(
                                    selected = statusFilter == st,
                                    onClick = { statusFilter = st },
                                    label = { Text(if (activeEntity == AdminCrudEntity.REVIEWS && st != "ALL") "$st★" else st) }
                                )
                            }
                            if (activeEntity == AdminCrudEntity.USERS) {
                                listOf("ALL", "CLIENT", "ADVOCATE", "AGENT", "ADMIN").forEach { r ->
                                    FilterChip(
                                        selected = roleFilter == r,
                                        onClick = { roleFilter = r },
                                        label = { Text(if (r == "ALL") "Any Role" else r) }
                                    )
                                }
                            }
                        }

                        // Date Range + Sort + Reset Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            DateRangeFilter.entries.forEach { dr ->
                                FilterChip(
                                    selected = dateRange == dr,
                                    onClick = { dateRange = dr },
                                    label = { Text(dr.label) }
                                )
                            }
                            SortOption.entries.forEach { so ->
                                FilterChip(
                                    selected = sortOption == so,
                                    onClick = { sortOption = so },
                                    label = { Text(so.label) }
                                )
                            }
                            if (searchQuery.isNotBlank() || statusFilter != "ALL" || roleFilter != "ALL" || dateRange != DateRangeFilter.ALL) {
                                TextButton(
                                    onClick = ::resetFilters,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Clear")
                                }
                            }
                        }
                    }
                }
            }

            // Entity Lists
            when (activeEntity) {
                AdminCrudEntity.USERS -> {
                    val filtered = users.filter { u ->
                        (q.isEmpty() || u.displayName.lowercase().contains(q) || u.email.lowercase().contains(q) ||
                            (u.phone ?: "").lowercase().contains(q) || (u.city ?: "").lowercase().contains(q) || u.id.lowercase().contains(q)) &&
                            (statusFilter == "ALL" || u.accountStatus.equals(statusFilter, true)) &&
                            (roleFilter == "ALL" || u.role.equals(roleFilter, true)) &&
                            u.createdAt.matchesDays(dateRange.days)
                    }.let { list ->
                        when (sortOption) {
                            SortOption.NEWEST -> list.sortedByDescending { it.createdAt?.seconds ?: 0L }
                            SortOption.OLDEST -> list.sortedBy { it.createdAt?.seconds ?: 0L }
                            SortOption.NAME_ASC -> list.sortedBy { it.displayName.lowercase() }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Matching Users",
                                subtitle = "Try adjusting your search or filter criteria.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        items(filtered, key = { it.id.ifBlank { it.userId } }) { user ->
                            val uid = user.id.ifBlank { user.userId }
                            val isActive = user.accountStatus != "SUSPENDED"
                            val isSelf = uid == currentAdminUid
                            val isProtectedPrimary = user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
                            PremiumSurfaceCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            UserAvatar(name = user.displayName, photoUrl = user.photoUrl, sizeDp = 42)
                                            Column {
                                                Text(
                                                    text = user.displayName + if (isSelf) " (You)" else "",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(
                                                    text = "${user.role} • ${listOfNotNull(user.city, user.state).joinToString(", ").ifBlank { "India" }} • ${formatShortDate(user.createdAt)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = if (isActive) "ACTIVE" else "INACTIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isActive) semantic.success else semantic.error
                                            )
                                            Switch(
                                                checked = isActive,
                                                enabled = !isSelf && !isProtectedPrimary,
                                                onCheckedChange = { checked ->
                                                    onToggleUserStatus(user, !checked)
                                                },
                                                modifier = Modifier.testTag("admin_user_active_switch_$uid")
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = {
                                                editingUser = user
                                                showUserDialog = true
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_user_edit_$uid")
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit")
                                        }
                                        if (!isSelf && !isProtectedPrimary) {
                                            TextButton(
                                                onClick = {
                                                    pendingDeleteLabel = "Delete user '${user.displayName}' (${user.email})?"
                                                    pendingDeleteAction = { onDeleteUser(user) }
                                                },
                                                colors = ButtonDefaults.textButtonColors(contentColor = semantic.error),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_user_delete_$uid")
                                            ) {
                                                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Delete")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminCrudEntity.ADVOCATES -> {
                    val filtered = advocates.filter { a ->
                        (q.isEmpty() || a.fullName.lowercase().contains(q) || a.enrollmentNumber.lowercase().contains(q) ||
                            a.city.lowercase().contains(q) || a.state.lowercase().contains(q) ||
                            a.practiceAreas.any { it.lowercase().contains(q) }) &&
                            (statusFilter == "ALL" || a.verificationStatus.equals(statusFilter, true)) &&
                            a.createdAt.matchesDays(dateRange.days)
                    }.let { list ->
                        when (sortOption) {
                            SortOption.NEWEST -> list.sortedByDescending { it.createdAt?.seconds ?: 0L }
                            SortOption.OLDEST -> list.sortedBy { it.createdAt?.seconds ?: 0L }
                            SortOption.NAME_ASC -> list.sortedBy { it.fullName.lowercase() }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Matching Advocates",
                                subtitle = "Add a verified Advocate or clear filters.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        items(filtered, key = { it.id.ifBlank { it.userId } }) { adv ->
                            val advId = adv.id.ifBlank { adv.userId }
                            val (fg, bg) = when (adv.verificationStatus) {
                                "VERIFIED" -> semantic.escrow to semantic.escrowBg
                                "REJECTED" -> semantic.error to semantic.errorBg
                                else -> semantic.warning to semantic.warningBg
                            }
                            PremiumSurfaceCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(adv.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${adv.enrollmentNumber} • ${adv.stateBarCouncil}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("${adv.city}, ${adv.state} • ${adv.practiceAreas.take(3).joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        PremiumStatusPill(
                                            label = adv.verificationStatus,
                                            foreground = fg,
                                            background = bg
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(
                                            onClick = { onEditAdvocate(adv) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_adv_edit_$advId")
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit Profile")
                                        }
                                        TextButton(
                                            onClick = {
                                                pendingDeleteLabel = "Delete Advocate '${adv.fullName}' (${adv.enrollmentNumber})?"
                                                pendingDeleteAction = { onDeleteAdvocate(adv) }
                                            },
                                            colors = ButtonDefaults.textButtonColors(contentColor = semantic.error),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_adv_delete_$advId")
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminCrudEntity.ENQUIRIES -> {
                    val filtered = enquiries.filter { e ->
                        (q.isEmpty() || e.subject.lowercase().contains(q) || e.clientName.lowercase().contains(q) ||
                            e.advocateName.lowercase().contains(q) || e.practiceArea.lowercase().contains(q) ||
                            e.district.lowercase().contains(q) || e.id.lowercase().contains(q)) &&
                            (statusFilter == "ALL" || e.status.equals(statusFilter, true)) &&
                            e.createdAt.matchesDays(dateRange.days)
                    }.let { list ->
                        when (sortOption) {
                            SortOption.NEWEST -> list.sortedByDescending { it.createdAt?.seconds ?: 0L }
                            SortOption.OLDEST -> list.sortedBy { it.createdAt?.seconds ?: 0L }
                            SortOption.NAME_ASC -> list.sortedBy { it.subject.lowercase() }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Matching Matters",
                                subtitle = "Use Add to create a matter or clear filters.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { enq ->
                            PremiumSurfaceCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(enq.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        Spacer(Modifier.width(8.dp))
                                        PremiumStatusPill(
                                            label = EnquiryStatus.fromWire(enq.status).label,
                                            foreground = semantic.onGoldBg,
                                            background = semantic.goldBg
                                        )
                                    }
                                    Text("Client: ${enq.clientName} -> Counsel: ${enq.advocateName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "${enq.practiceArea} • ${enq.district}, ${enq.state} • Fee: ₹${enq.feeEstimateInr ?: 0L} • ${formatShortDate(enq.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(
                                            onClick = {
                                                editingEnquiry = enq
                                                showEnquiryDialog = true
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_enq_edit_${enq.id}")
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit")
                                        }
                                        TextButton(
                                            onClick = {
                                                pendingDeleteLabel = "Delete Matter '${enq.subject}' and its milestones?"
                                                pendingDeleteAction = { onDeleteEnquiry(enq) }
                                            },
                                            colors = ButtonDefaults.textButtonColors(contentColor = semantic.error),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_enq_delete_${enq.id}")
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminCrudEntity.PAYMENTS -> {
                    val filtered = payments.filter { p ->
                        (q.isEmpty() || p.invoiceNumber.lowercase().contains(q) || p.clientName.lowercase().contains(q) ||
                            p.advocateName.lowercase().contains(q) || p.description.lowercase().contains(q)) &&
                            (statusFilter == "ALL" || p.status.equals(statusFilter, true)) &&
                            p.createdAt.matchesDays(dateRange.days)
                    }.let { list ->
                        when (sortOption) {
                            SortOption.NEWEST -> list.sortedByDescending { it.createdAt?.seconds ?: 0L }
                            SortOption.OLDEST -> list.sortedBy { it.createdAt?.seconds ?: 0L }
                            SortOption.NAME_ASC -> list.sortedByDescending { it.effectiveTotalInr }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Matching Payments",
                                subtitle = "Adjust filters or create a payment invoice.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { pay ->
                            PremiumSurfaceCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(pay.invoiceNumber, fontFamily = MonoFontFamily, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "₹${pay.effectiveTotalInr}",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text("${pay.clientName} -> ${pay.advocateName} • ${PaymentStatus.fromWire(pay.status).label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(pay.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(
                                            onClick = {
                                                ProDocumentPrintEngine.printPaymentReceipt(context = context, payment = pay, onError = onShowMessage)
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Print")
                                        }
                                        TextButton(
                                            onClick = {
                                                editingPayment = pay
                                                showPaymentDialog = true
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_pay_edit_${pay.id}")
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit")
                                        }
                                        TextButton(
                                            onClick = {
                                                pendingDeleteLabel = "Delete Invoice ${pay.invoiceNumber} (₹${pay.effectiveTotalInr})?"
                                                pendingDeleteAction = { onDeletePayment(pay) }
                                            },
                                            colors = ButtonDefaults.textButtonColors(contentColor = semantic.error),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("admin_pay_delete_${pay.id}")
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminCrudEntity.WITHDRAWALS -> {
                    val filtered = withdrawals.filter { w ->
                        (q.isEmpty() || w.advocateName.lowercase().contains(q) || (w.utrNumber ?: "").lowercase().contains(q) ||
                            w.destinationLabel.lowercase().contains(q)) &&
                            (statusFilter == "ALL" || w.status.equals(statusFilter, true)) &&
                            w.requestedAt.matchesDays(dateRange.days)
                    }.let { list ->
                        when (sortOption) {
                            SortOption.NEWEST -> list.sortedByDescending { it.requestedAt?.seconds ?: 0L }
                            SortOption.OLDEST -> list.sortedBy { it.requestedAt?.seconds ?: 0L }
                            SortOption.NAME_ASC -> list.sortedByDescending { it.amountInr }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Matching Payouts",
                                subtitle = "No payout withdrawal records match this filter.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { wd ->
                            PremiumSurfaceCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(wd.advocateName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "₹${wd.amountInr}",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text("${WithdrawalStatus.fromWire(wd.status).label} • ${wd.destinationLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (!wd.utrNumber.isNullOrBlank()) {
                                        Text("UTR: ${wd.utrNumber}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = semantic.success)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(
                                            onClick = { ProDocumentPrintEngine.printPayoutAdvice(context = context, withdrawal = wd, onError = onShowMessage) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Print PDF")
                                        }
                                        TextButton(
                                            onClick = {
                                                pendingDeleteLabel = "Delete payout withdrawal of ₹${wd.amountInr} for ${wd.advocateName}?"
                                                pendingDeleteAction = { onDeleteWithdrawal(wd) }
                                            },
                                            colors = ButtonDefaults.textButtonColors(contentColor = semantic.error),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminCrudEntity.COMPLAINTS -> {
                    val filtered = complaints.filter { c ->
                        (q.isEmpty() || c.targetName.lowercase().contains(q) || c.reporterName.lowercase().contains(q) ||
                            c.category.lowercase().contains(q) || c.description.lowercase().contains(q)) &&
                            (statusFilter == "ALL" || c.status.equals(statusFilter, true)) &&
                            c.createdAt.matchesDays(dateRange.days)
                    }.let { list ->
                        when (sortOption) {
                            SortOption.NEWEST -> list.sortedByDescending { it.createdAt?.seconds ?: 0L }
                            SortOption.OLDEST -> list.sortedBy { it.createdAt?.seconds ?: 0L }
                            SortOption.NAME_ASC -> list.sortedBy { it.targetName.lowercase() }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Matching Complaints",
                                subtitle = "No grievance tickets match the active filter.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { comp ->
                            PremiumSurfaceCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${comp.category} — ${comp.targetName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        Spacer(Modifier.width(8.dp))
                                        Text(comp.status, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text("Reported by ${comp.reporterName} • ${formatShortDate(comp.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(comp.description, style = MaterialTheme.typography.labelSmall)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(
                                            onClick = { editingComplaint = comp },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Update")
                                        }
                                        TextButton(
                                            onClick = {
                                                pendingDeleteLabel = "Delete complaint ticket '${comp.category} (${comp.targetName})'?"
                                                pendingDeleteAction = { onDeleteComplaint(comp) }
                                            },
                                            colors = ButtonDefaults.textButtonColors(contentColor = semantic.error),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminCrudEntity.REVIEWS -> {
                    val filtered = reviews.filter { r ->
                        (q.isEmpty() || r.advocateName.lowercase().contains(q) || r.clientName.lowercase().contains(q) ||
                            (r.comment ?: "").lowercase().contains(q)) &&
                            (statusFilter == "ALL" || r.rating.toString() == statusFilter) &&
                            r.createdAt.matchesDays(dateRange.days)
                    }.let { list ->
                        when (sortOption) {
                            SortOption.NEWEST -> list.sortedByDescending { it.createdAt?.seconds ?: 0L }
                            SortOption.OLDEST -> list.sortedBy { it.createdAt?.seconds ?: 0L }
                            SortOption.NAME_ASC -> list.sortedByDescending { it.rating }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Matching Reviews",
                                subtitle = "No client reviews match this filter.",
                                illustrationRes = R.drawable.img_empty_chambers_1797421712140
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { rev ->
                            PremiumSurfaceCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${rev.advocateName} (${rev.rating}★)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(formatShortDate(rev.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("By ${rev.clientName} • ${rev.practiceArea}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (!rev.comment.isNullOrBlank()) {
                                        Text(rev.comment, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(
                                            onClick = {
                                                pendingDeleteLabel = "Delete ${rev.rating}-star review for ${rev.advocateName}?"
                                                pendingDeleteAction = { onDeleteReview(rev) }
                                            },
                                            colors = ButtonDefaults.textButtonColors(contentColor = semantic.error),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ==================== CRUD MODALS ====================

    if (showUserDialog) {
        AdminUserCrudDialog(
            existing = editingUser,
            onDismiss = { showUserDialog = false; editingUser = null },
            onSave = { name, email, phone, role, status, city, district, state ->
                val target = editingUser
                if (target == null) {
                    onInsertUser(name, email, phone, role, status, city, district, state)
                } else {
                    onUpdateUser(target, name, phone, role, status, city, district, state)
                }
                showUserDialog = false
                editingUser = null
            }
        )
    }

    if (showEnquiryDialog) {
        AdminEnquiryCrudDialog(
            existing = editingEnquiry,
            users = users,
            advocates = advocates,
            onDismiss = { showEnquiryDialog = false; editingEnquiry = null },
            onInsert = { client, advocate, subj, area, desc, st, dist, court, fee ->
                onInsertEnquiry(client, advocate, subj, area, desc, st, dist, court, fee)
                showEnquiryDialog = false
            },
            onUpdate = { enq, subj, area, desc, st, dist, court, status, fee ->
                onUpdateEnquiry(enq, subj, area, desc, st, dist, court, status, fee)
                showEnquiryDialog = false
                editingEnquiry = null
            }
        )
    }

    if (showPaymentDialog) {
        AdminPaymentCrudDialog(
            existing = editingPayment,
            enquiries = enquiries,
            onDismiss = { showPaymentDialog = false; editingPayment = null },
            onInsert = { enq, amount, desc, gst, status ->
                onInsertPayment(enq, amount, desc, gst, status)
                showPaymentDialog = false
            },
            onUpdate = { pay, desc, amount, gst, status, ref, note ->
                onUpdatePayment(pay, desc, amount, gst, status, ref, note)
                showPaymentDialog = false
                editingPayment = null
            }
        )
    }

    editingComplaint?.let { comp ->
        var st by remember(comp.id) { mutableStateOf(comp.status) }
        var note by remember(comp.id) { mutableStateOf(comp.adminNote ?: "") }
        AlertDialog(
            onDismissRequest = { editingComplaint = null },
            shape = AppDesignTokens.CardShape,
            title = { Text("Update Complaint Status", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("OPEN", "INVESTIGATING", "RESOLVED", "DISMISSED").forEach { opt ->
                            FilterChip(selected = st == opt, onClick = { st = opt }, label = { Text(opt) })
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(400) },
                        label = { Text("Admin Resolution Note") },
                        minLines = 3,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    shape = AppDesignTokens.InputShape,
                    onClick = {
                        onUpdateComplaintStatus(comp.id, st, note)
                        editingComplaint = null
                    },
                    modifier = Modifier.height(48.dp)
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingComplaint = null },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }

    pendingDeleteLabel?.let { prompt ->
        AlertDialog(
            onDismissRequest = { pendingDeleteLabel = null; pendingDeleteAction = null },
            shape = AppDesignTokens.CardShape,
            title = { Text("Confirm Permanent Deletion", fontWeight = FontWeight.Bold) },
            text = { Text("$prompt This action cannot be undone and is logged in the immutable audit trail.") },
            confirmButton = {
                Button(
                    shape = AppDesignTokens.InputShape,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.error, contentColor = Color.White),
                    onClick = {
                        pendingDeleteAction?.invoke()
                        pendingDeleteLabel = null
                        pendingDeleteAction = null
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_crud_confirm_delete_btn")
                ) { Text("Delete Permanently", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteLabel = null; pendingDeleteAction = null },
                    modifier = Modifier.height(48.dp)
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminUserCrudDialog(
    existing: UserProfile?,
    onDismiss: () -> Unit,
    onSave: (name: String, email: String, phone: String?, role: String, status: String, city: String?, district: String?, state: String?) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.displayName ?: "") }
    var email by remember(existing) { mutableStateOf(existing?.email ?: "") }
    var phone by remember(existing) { mutableStateOf(existing?.phone ?: "") }
    var role by remember(existing) { mutableStateOf(existing?.role ?: "CLIENT") }
    var status by remember(existing) { mutableStateOf(existing?.accountStatus ?: "ACTIVE") }
    var city by remember(existing) { mutableStateOf(existing?.city ?: "Surat") }
    var district by remember(existing) { mutableStateOf(existing?.district ?: "Surat") }
    var state by remember(existing) { mutableStateOf(existing?.state ?: "Gujarat") }

    val valid = name.trim().isNotEmpty() && (existing != null || (email.trim().contains("@") && email.trim().length >= 5))

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        title = { Text(if (existing == null) "Insert New User" else "Edit User Profile", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(150) },
                    label = { Text("Email Address *") },
                    enabled = existing == null,
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(25) },
                    label = { Text("Phone (Optional)") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Role", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                val isPrimaryExisting = existing?.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("CLIENT", "ADVOCATE", "AGENT", "ADMIN").forEach { r ->
                        FilterChip(
                            selected = role == r,
                            enabled = !isPrimaryExisting || r == "ADMIN",
                            onClick = { role = r },
                            label = { Text(r) }
                        )
                    }
                }
                Text("Account Status", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ACTIVE", "SUSPENDED").forEach { s ->
                        FilterChip(selected = status == s, onClick = { status = s }, label = { Text(if (s == "ACTIVE") "Active" else "Deactivated") })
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
                enabled = valid,
                shape = AppDesignTokens.InputShape,
                onClick = { onSave(name.trim(), email.trim(), phone.trim().ifBlank { null }, role, status, city.trim().ifBlank { null }, district.trim().ifBlank { city.trim().ifBlank { null } }, state.trim().ifBlank { null }) },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("admin_user_dialog_save_btn")
            ) { Text(if (existing == null) "Insert User" else "Update User", fontWeight = FontWeight.Bold) }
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
private fun AdminEnquiryCrudDialog(
    existing: LegalEnquiry?,
    users: List<UserProfile>,
    advocates: List<AdvocateProfile>,
    onDismiss: () -> Unit,
    onInsert: (client: UserProfile, advocate: AdvocateProfile, subject: String, practiceArea: String, description: String, state: String, district: String, courtName: String?, feeEstimateInr: Long?) -> Unit,
    onUpdate: (enquiry: LegalEnquiry, subject: String, practiceArea: String, description: String, state: String, district: String, courtName: String?, status: EnquiryStatus, feeEstimateInr: Long?) -> Unit
) {
    var selectedClient by remember { mutableStateOf(users.firstOrNull()) }
    var selectedAdvocate by remember { mutableStateOf(advocates.firstOrNull()) }
    var subject by remember(existing) { mutableStateOf(existing?.subject ?: "") }
    var practiceArea by remember(existing) { mutableStateOf(existing?.practiceArea ?: "Civil") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var state by remember(existing) { mutableStateOf(existing?.state ?: "Gujarat") }
    var district by remember(existing) { mutableStateOf(existing?.district ?: "Surat") }
    var courtName by remember(existing) { mutableStateOf(existing?.courtName ?: "") }
    var feeText by remember(existing) { mutableStateOf(existing?.feeEstimateInr?.toString() ?: "") }
    var status by remember(existing) { mutableStateOf(EnquiryStatus.fromWire(existing?.status)) }

    val sameAccountSelected = existing == null && selectedClient != null && selectedAdvocate != null &&
        (selectedClient!!.id == selectedAdvocate!!.id || selectedClient!!.id == selectedAdvocate!!.userId)
    val valid = subject.trim().length >= 3 && description.trim().isNotEmpty() &&
        (existing != null || (selectedClient != null && selectedAdvocate != null && !sameAccountSelected))

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        title = { Text(if (existing == null) "Insert Legal Matter" else "Edit Matter", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (existing == null) {
                    Text("Select Client", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        users.take(30).forEach { u ->
                            FilterChip(selected = selectedClient?.id == u.id, onClick = { selectedClient = u }, label = { Text(u.displayName) })
                        }
                    }
                    Text("Select Advocate", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        advocates.take(30).forEach { a ->
                            FilterChip(selected = selectedAdvocate?.id == a.id, onClick = { selectedAdvocate = a }, label = { Text(a.fullName) })
                        }
                    }
                    if (sameAccountSelected) {
                        Text(
                            "Client and Advocate cannot be the same user account.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    Text("Status", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EnquiryStatus.entries.forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                        }
                    }
                }
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it.take(180) },
                    label = { Text("Matter Subject *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = practiceArea,
                    onValueChange = { practiceArea = it.take(80) },
                    label = { Text("Practice Area *") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(2500) },
                    label = { Text("Description *") },
                    minLines = 3,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    value = courtName,
                    onValueChange = { courtName = it.take(150) },
                    label = { Text("Court / Tribunal (Optional)") },
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = feeText,
                    onValueChange = { feeText = it.filter { c -> c.isDigit() }.take(8) },
                    label = { Text("Fee Estimate (INR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                shape = AppDesignTokens.InputShape,
                onClick = {
                    val fee = feeText.toLongOrNull()
                    if (existing == null) {
                        val c = selectedClient ?: return@Button
                        val a = selectedAdvocate ?: return@Button
                        onInsert(c, a, subject, practiceArea, description, state, district, courtName.ifBlank { null }, fee)
                    } else {
                        onUpdate(existing, subject, practiceArea, description, state, district, courtName.ifBlank { null }, status, fee)
                    }
                },
                modifier = Modifier.height(48.dp)
            ) { Text(if (existing == null) "Insert Matter" else "Update Matter", fontWeight = FontWeight.Bold) }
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
private fun AdminPaymentCrudDialog(
    existing: PaymentRecord?,
    enquiries: List<LegalEnquiry>,
    onDismiss: () -> Unit,
    onInsert: (enquiry: LegalEnquiry, baseAmountInr: Long, description: String, applyGst18: Boolean, status: PaymentStatus) -> Unit,
    onUpdate: (payment: PaymentRecord, description: String, baseAmountInr: Long, applyGst18: Boolean, status: PaymentStatus, reference: String?, adminNote: String?) -> Unit
) {
    var selectedEnquiry by remember { mutableStateOf(enquiries.firstOrNull()) }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var baseAmountStr by remember(existing) { mutableStateOf((existing?.effectiveBaseInr ?: 5000L).toString()) }
    var applyGst by remember(existing) { mutableStateOf((existing?.gstRatePercent ?: 0L) > 0L) }
    var status by remember(existing) { mutableStateOf(PaymentStatus.fromWire(existing?.status)) }
    var reference by remember(existing) { mutableStateOf(existing?.paymentReference ?: "") }
    var adminNote by remember(existing) { mutableStateOf(existing?.adminResolutionNote ?: "") }

    val baseAmt = baseAmountStr.toLongOrNull() ?: 0L
    val valid = baseAmt in 1L..50000000L && description.trim().length >= 3 && (existing != null || selectedEnquiry != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppDesignTokens.CardShape,
        title = { Text(if (existing == null) "Insert Payment / Invoice" else "Edit ${existing.invoiceNumber}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (existing == null) {
                    Text("Select Matter", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        enquiries.take(10).forEach { e ->
                            FilterChip(selected = selectedEnquiry?.id == e.id, onClick = { selectedEnquiry = e }, label = { Text(e.subject.take(24)) })
                        }
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(500) },
                    label = { Text("Description *") },
                    minLines = 2,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseAmountStr,
                    onValueChange = { baseAmountStr = it.filter { c -> c.isDigit() }.take(8) },
                    label = { Text("Base Amount (INR) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = AppDesignTokens.InputShape,
                    colors = AppDesignTokens.outlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = applyGst, onCheckedChange = { applyGst = it })
                    Text("Apply 18% GST (CGST 9% + SGST 9%)", style = MaterialTheme.typography.bodySmall)
                }
                Text("Payment Status", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        PaymentStatus.PENDING,
                        PaymentStatus.ESCROW_FUNDED,
                        PaymentStatus.RELEASED,
                        PaymentStatus.PAID,
                        PaymentStatus.DISPUTED,
                        PaymentStatus.RESOLVED
                    ).forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                    }
                }
                if (existing != null) {
                    OutlinedTextField(
                        value = reference,
                        onValueChange = { reference = it.take(120) },
                        label = { Text("Payment Reference (Optional)") },
                        singleLine = true,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = adminNote,
                        onValueChange = { adminNote = it.take(600) },
                        label = { Text("Admin Resolution Note") },
                        minLines = 2,
                        shape = AppDesignTokens.InputShape,
                        colors = AppDesignTokens.outlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = valid,
                shape = AppDesignTokens.InputShape,
                onClick = {
                    if (existing == null) {
                        val enq = selectedEnquiry ?: return@Button
                        onInsert(enq, baseAmt, description, applyGst, status)
                    } else {
                        onUpdate(existing, description, baseAmt, applyGst, status, reference.ifBlank { null }, adminNote.ifBlank { null })
                    }
                },
                modifier = Modifier.height(48.dp)
            ) { Text(if (existing == null) "Create Invoice" else "Save Changes", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) { Text("Cancel") }
        }
    )
}
