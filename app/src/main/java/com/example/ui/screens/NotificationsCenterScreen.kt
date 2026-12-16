package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import com.example.R
import com.example.data.AppNotification
import com.example.data.NotificationCategory
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSubScreenTopBar
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AppSemanticColors
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsCenterScreen(
    notificationsState: UiState<List<AppNotification>>,
    title: String = "Notifications Center",
    subtitle: String = "Real-time updates for payments, cases, agreements & account",
    hasSystemPermission: Boolean = true,
    onRequestSystemPermission: () -> Unit = {},
    onMarkRead: (String) -> Unit,
    onMarkAllRead: (List<String>) -> Unit,
    onDeleteNotification: (String) -> Unit,
    onOpenNotificationTarget: (AppNotification) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedFilter by remember { mutableStateOf("ALL") }

    val allItems = (notificationsState as? UiState.Success)?.data.orEmpty()
    val unreadIds = remember(allItems) { allItems.filter { !it.read }.map { it.id } }

    val filteredItems = remember(allItems, selectedFilter) {
        when (selectedFilter) {
            "UNREAD" -> allItems.filter { !it.read }
            "PAYMENT" -> allItems.filter {
                it.category == NotificationCategory.PAYMENT.wireValue ||
                    it.category == NotificationCategory.DISPUTE.wireValue
            }
            "MATTERS" -> allItems.filter {
                it.category in listOf(
                    NotificationCategory.CASE_MARKET.wireValue,
                    NotificationCategory.ENQUIRY.wireValue,
                    NotificationCategory.MILESTONE.wireValue,
                    NotificationCategory.AGREEMENT.wireValue,
                    NotificationCategory.CHAT.wireValue,
                    NotificationCategory.DOCUMENT.wireValue
                )
            }
            "GOVERNANCE" -> allItems.filter {
                it.category in listOf(
                    NotificationCategory.VERIFICATION.wireValue,
                    NotificationCategory.GRIEVANCE.wireValue,
                    NotificationCategory.ACCOUNT.wireValue
                )
            }
            else -> allItems
        }
    }

    val semantic = MaterialTheme.appColors

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            PremiumSubScreenTopBar(
                title = title,
                subtitle = if (unreadIds.isNotEmpty()) "${unreadIds.size} unread • $subtitle" else subtitle,
                onBack = onBack,
                backTestTag = "notifications_back_btn",
                actions = {
                    if (unreadIds.isNotEmpty()) {
                        TextButton(
                            onClick = { onMarkAllRead(unreadIds) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("notifications_mark_all_read_btn")
                        ) {
                            Icon(Icons.Filled.DoneAll, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mark All", color = semantic.goldBright, fontWeight = FontWeight.Bold)
                        }
                    }
                }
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = AppDesignTokens.MaxContentWidth)
            ) {
                if (!hasSystemPermission) {
                    Box(modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.xs)) {
                        PremiumSurfaceCard(
                            accentBorder = semantic.warning.copy(alpha = 0.45f),
                            contentPadding = PaddingValues(AppSpacing.sm)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = semantic.warning)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Enable Android Push Alerts",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.warning
                                    )
                                    Text(
                                        text = "Allow device notifications so payment demands, Escrow updates, and messages alert you immediately.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = onRequestSystemPermission,
                                    shape = AppDesignTokens.InputShape,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Allow")
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    listOf(
                        "ALL" to "All (${allItems.size})",
                        "UNREAD" to "Unread (${unreadIds.size})",
                        "PAYMENT" to "Payments",
                        "MATTERS" to "Cases & Chat",
                        "GOVERNANCE" to "Admin & Legal"
                    ).forEach { (key, lbl) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            label = { Text(lbl) },
                            modifier = Modifier.testTag("notif_filter_${key.lowercase()}")
                        )
                    }
                }

                when (notificationsState) {
                    is UiState.Loading -> PremiumShimmerLoadingList(itemCount = 4)

                    is UiState.Error -> Box(modifier = Modifier.padding(AppSpacing.md)) {
                        EmptyStateCard(
                            icon = Icons.Filled.Notifications,
                            title = "Notifications unavailable",
                            subtitle = notificationsState.message,
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    }

                    is UiState.Success -> {
                        if (filteredItems.isEmpty()) {
                            Box(modifier = Modifier.padding(AppSpacing.md)) {
                                EmptyStateCard(
                                    icon = Icons.Filled.NotificationsActive,
                                    title = if (selectedFilter == "UNREAD") "All caught up!" else "No notifications yet",
                                    subtitle = "Payment requests, Escrow updates, digital agreement signatures, milestones, messages, verification & grievance alerts appear here in real time.",
                                    illustrationRes = R.drawable.img_empty_chambers_1797421712140
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = AppSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
                            ) {
                                items(filteredItems, key = { it.id }) { item ->
                                    NotificationItemCard(
                                        item = item,
                                        onClick = {
                                            if (!item.read) onMarkRead(item.id)
                                            onOpenNotificationTarget(item)
                                        },
                                        onDelete = { onDeleteNotification(item.id) }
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

@Composable
private fun NotificationItemCard(
    item: AppNotification,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.appColors
    val category = NotificationCategory.fromWire(item.category)
    val (icon, tint, badgeBg) = notificationVisuals(category, semantic)
    val borderColor = if (!item.read) semantic.gold else semantic.cardBorder

    PremiumSurfaceCard(
        elevated = !item.read,
        accentBorder = borderColor,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("notification_card_${item.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = icon, contentDescription = category.label, tint = tint, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!item.read) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(semantic.error)
                        )
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (!item.read) FontWeight.Bold else FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PremiumStatusPill(
                        label = category.label,
                        foreground = tint,
                        background = badgeBg
                    )
                    Text(
                        text = formatTimestamp(item.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onDelete
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete notification",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun notificationVisuals(
    category: NotificationCategory,
    semantic: AppSemanticColors
): Triple<ImageVector, Color, Color> = when (category) {
    NotificationCategory.PAYMENT -> Triple(Icons.Filled.AccountBalanceWallet, semantic.escrow, semantic.escrowBg)
    NotificationCategory.DISPUTE -> Triple(Icons.Filled.Gavel, semantic.error, semantic.errorBg)
    NotificationCategory.MILESTONE -> Triple(Icons.Filled.Assignment, semantic.onGoldBg, semantic.goldBg)
    NotificationCategory.AGREEMENT -> Triple(Icons.Filled.Draw, semantic.info, semantic.infoBg)
    NotificationCategory.ENQUIRY -> Triple(Icons.Filled.Gavel, semantic.info, semantic.infoBg)
    NotificationCategory.CHAT -> Triple(Icons.Filled.Forum, semantic.info, semantic.infoBg)
    NotificationCategory.DOCUMENT -> Triple(Icons.Filled.Description, semantic.onGoldBg, semantic.goldBg)
    NotificationCategory.CASE_MARKET -> Triple(Icons.Filled.Gavel, semantic.onGoldBg, semantic.goldBg)
    NotificationCategory.VERIFICATION -> Triple(Icons.Filled.VerifiedUser, semantic.escrow, semantic.escrowBg)
    NotificationCategory.GRIEVANCE -> Triple(Icons.Filled.SupportAgent, semantic.error, semantic.errorBg)
    NotificationCategory.ACCOUNT -> Triple(Icons.Filled.Security, semantic.warning, semantic.warningBg)
}
