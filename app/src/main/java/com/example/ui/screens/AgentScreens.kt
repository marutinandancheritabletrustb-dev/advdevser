package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.EnquiryStatus
import com.example.data.LegalEnquiry
import com.example.data.PlatformComplianceConfig
import com.example.data.UserProfile
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.BciComplianceBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumHeroCard
import com.example.ui.components.PremiumKpiTile
import com.example.ui.components.PremiumSectionHeader
import com.example.ui.components.PremiumShimmerLoadingList
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatShortDate
import com.example.ui.theme.appColors
import com.example.viewmodel.UiState

@Composable
fun AgentDashboardScreen(
    userProfile: UserProfile?,
    enquiriesState: UiState<List<LegalEnquiry>>,
    complianceConfig: PlatformComplianceConfig,
    onDiscoverAdvocates: () -> Unit,
    onOpenChat: (LegalEnquiry) -> Unit,
    onOpenWorkspace: (LegalEnquiry) -> Unit,
    onOpenWallet: () -> Unit = {}
) {
    val semantic = MaterialTheme.appColors
    val enquiries = (enquiriesState as? UiState.Success)?.data ?: emptyList()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        item {
            PremiumHeroCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        name = userProfile?.displayName ?: "Agent",
                        photoUrl = userProfile?.photoUrl,
                        sizeDp = 54,
                        showGoldRing = true
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Authorized Agent Dashboard",
                            style = MaterialTheme.typography.titleLarge,
                            color = semantic.onHero,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = userProfile?.agencyName?.takeIf { it.isNotBlank() } ?: (userProfile?.displayName ?: "Authorized Coordinator"),
                            style = MaterialTheme.typography.titleSmall,
                            color = semantic.goldBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Submit authorized client requirements and monitor enquiry milestones transparently.",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.onHeroMuted
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDiscoverAdvocates,
                        shape = AppDesignTokens.InputShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semantic.goldBright,
                            contentColor = semantic.heroEnd
                        ),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Find Advocate", maxLines = 1, fontWeight = FontWeight.Bold)
                    }
                    androidx.compose.material3.OutlinedButton(
                        onClick = onOpenWallet,
                        shape = AppDesignTokens.InputShape,
                        border = androidx.compose.foundation.BorderStroke(1.dp, semantic.goldBright),
                        modifier = Modifier.height(48.dp).testTag("agent_hero_open_wallet_button")
                    ) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = semantic.goldBright, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Wallet", color = semantic.goldBright, maxLines = 1, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            BciComplianceBanner(
                notice = if (complianceConfig.agentCommissionEnabled) {
                    "Agent commission feature enabled under configured legal approval."
                } else {
                    "BCI Rule 36 Enforcement: Referral fees, paid leads, and commercial solicitation commissions are strictly disabled."
                }
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PremiumKpiTile(
                    label = "Submitted",
                    value = "${enquiries.size}",
                    icon = Icons.Filled.Badge,
                    tint = MaterialTheme.colorScheme.primary,
                    tintBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f)
                )
                PremiumKpiTile(
                    label = "Active",
                    value = "${enquiries.count { it.status in listOf("DISCUSSION", "CONFIRMED", "IN_PROGRESS") }}",
                    icon = Icons.Filled.WorkHistory,
                    tint = semantic.gold,
                    tintBg = semantic.goldBg,
                    modifier = Modifier.weight(1f)
                )
                PremiumKpiTile(
                    label = "Completed",
                    value = "${enquiries.count { it.status == "COMPLETED" }}",
                    icon = Icons.Filled.CheckCircle,
                    tint = semantic.success,
                    tintBg = semantic.successBg,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            PremiumSectionHeader(
                title = "Tracked Client Enquiries",
                subtitle = "${enquiries.size} coordinator records"
            )
        }

        when (enquiriesState) {
            is UiState.Loading -> item {
                PremiumShimmerLoadingList(itemCount = 3)
            }
            is UiState.Error -> item {
                EmptyStateCard(
                    title = "Unable to load enquiries",
                    subtitle = enquiriesState.message,
                    illustrationRes = R.drawable.img_empty_chambers_1797421712140
                )
            }
            is UiState.Success -> {
                if (enquiries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Badge,
                            title = "No Client Enquiries Submitted Yet",
                            subtitle = "Use Discover to locate a nearby advocate and submit an authorized client requirement.",
                            actionLabel = "Discover Advocates",
                            onAction = onDiscoverAdvocates,
                            illustrationRes = R.drawable.img_empty_chambers_1797421712140
                        )
                    }
                } else {
                    items(enquiries, key = { it.id }) { enq ->
                        val st = EnquiryStatus.fromWire(enq.status)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = AppDesignTokens.CardShape,
                            colors = CardDefaults.cardColors(containerColor = semantic.cardSurface),
                            border = BorderStroke(1.dp, semantic.cardBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        UserAvatar(
                                            name = enq.advocateName,
                                            photoUrl = enq.advocatePhotoUrl,
                                            sizeDp = 42,
                                            showGoldRing = true
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(enq.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("Client: ${enq.clientName} • Adv: ${enq.advocateName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    PremiumStatusPill(
                                        label = st.label,
                                        foreground = if (st == EnquiryStatus.COMPLETED) semantic.success else MaterialTheme.colorScheme.onPrimaryContainer,
                                        background = if (st == EnquiryStatus.COMPLETED) semantic.successBg else MaterialTheme.colorScheme.primaryContainer
                                    )
                                }
                                Text(
                                    "${enq.practiceArea} • ${enq.district}, ${enq.state} • ${formatShortDate(enq.updatedAt ?: enq.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { onOpenWorkspace(enq) },
                                        shape = AppDesignTokens.InputShape,
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Text("Milestones", fontWeight = FontWeight.SemiBold)
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenChat(enq) },
                                        shape = AppDesignTokens.InputShape,
                                        border = BorderStroke(1.dp, semantic.goldBorder),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (st.terminal()) "Chat Archive" else "Chat")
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
