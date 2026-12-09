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
import com.example.data.AppNotification
import com.example.data.NotificationCategory
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ErrorCrimsonBg
import com.example.ui.theme.EscrowEmerald
import com.example.ui.theme.EscrowEmeraldBg
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueBg
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnGoldContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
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

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (unreadIds.isNotEmpty()) "${unreadIds.size} unread • $subtitle" else subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    if (unreadIds.isNotEmpty()) {
                        TextButton(
                            onClick = { onMarkAllRead(unreadIds) },
                            modifier = Modifier.testTag("notifications_mark_all_read_btn")
                        ) {
                            Icon(Icons.Filled.DoneAll, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mark All", color = GoldAccent)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyPrimary)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (!hasSystemPermission) {
                Surface(
                    color = WarningAmberBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = WarningAmber)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable Android Push Alerts",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = WarningAmber
                            )
                            Text(
                                text = "Allow device notifications so payment demands, Escrow updates, and messages alert you immediately.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        OutlinedButton(onClick = onRequestSystemPermission) {
                            Text("Allow")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                is UiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }

                is UiState.Error -> Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Filled.Notifications,
                        title = "Notifications unavailable",
                        subtitle = notificationsState.message
                    )
                }

                is UiState.Success -> {
                    if (filteredItems.isEmpty()) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                icon = Icons.Filled.NotificationsActive,
                                title = if (selectedFilter == "UNREAD") "All caught up!" else "No notifications yet",
                                subtitle = "Payment requests, Escrow updates, digital agreement signatures, milestones, messages, verification & grievance alerts appear here in real time."
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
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

@Composable
private fun NotificationItemCard(
    item: AppNotification,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val category = NotificationCategory.fromWire(item.category)
    val (icon, tint, badgeBg) = notificationVisuals(category)
    val borderColor = if (!item.read) GoldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val cardBg = if (!item.read) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
    else MaterialTheme.colorScheme.surface

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("notification_card_${item.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(if (!item.read) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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
                                .background(ErrorCrimson)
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
                    Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = tint,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = formatTimestamp(item.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete notification",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun notificationVisuals(category: NotificationCategory): Triple<ImageVector, Color, Color> = when (category) {
    NotificationCategory.PAYMENT -> Triple(Icons.Filled.AccountBalanceWallet, EscrowEmerald, EscrowEmeraldBg)
    NotificationCategory.DISPUTE -> Triple(Icons.Filled.Gavel, ErrorCrimson, ErrorCrimsonBg)
    NotificationCategory.MILESTONE -> Triple(Icons.Filled.Assignment, OnGoldContainer, GoldContainer)
    NotificationCategory.AGREEMENT -> Triple(Icons.Filled.Draw, NavyPrimary, InfoBlueBg)
    NotificationCategory.ENQUIRY -> Triple(Icons.Filled.Gavel, InfoBlue, InfoBlueBg)
    NotificationCategory.CHAT -> Triple(Icons.Filled.Forum, InfoBlue, InfoBlueBg)
    NotificationCategory.DOCUMENT -> Triple(Icons.Filled.Description, NavyPrimary, GoldContainer)
    NotificationCategory.VERIFICATION -> Triple(Icons.Filled.VerifiedUser, EscrowEmerald, EscrowEmeraldBg)
    NotificationCategory.GRIEVANCE -> Triple(Icons.Filled.SupportAgent, ErrorCrimson, ErrorCrimsonBg)
    NotificationCategory.ACCOUNT -> Triple(Icons.Filled.Security, WarningAmber, WarningAmberBg)
}
