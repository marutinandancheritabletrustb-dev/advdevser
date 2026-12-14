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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.EnquiryStatus
import com.example.data.LegalEnquiry
import com.example.data.PlatformComplianceConfig
import com.example.data.UserProfile
import com.example.ui.components.BciComplianceBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatShortDate
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyPrimary
import com.example.viewmodel.UiState

@Composable
fun AgentDashboardScreen(
    userProfile: UserProfile?,
    enquiriesState: UiState<List<LegalEnquiry>>,
    complianceConfig: PlatformComplianceConfig,
    onDiscoverAdvocates: () -> Unit,
    onOpenChat: (LegalEnquiry) -> Unit,
    onOpenWorkspace: (LegalEnquiry) -> Unit
) {
    val enquiries = (enquiriesState as? UiState.Success)?.data ?: emptyList()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            name = userProfile?.displayName ?: "Agent",
                            photoUrl = userProfile?.photoUrl,
                            sizeDp = 52,
                            showGoldRing = true
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Authorized Agent Dashboard", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(
                                text = userProfile?.agencyName?.takeIf { it.isNotBlank() } ?: (userProfile?.displayName ?: "Authorized Coordinator"),
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Submit authorized client requirements and monitor enquiry milestones transparently.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onDiscoverAdvocates) {
                        Icon(Icons.Filled.Search, contentDescription = null)
                        Text("  Find Advocate for Client")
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
                AgentMetricCard("Submitted", "${enquiries.size}", Modifier.weight(1f))
                AgentMetricCard(
                    "Active",
                    "${enquiries.count { it.status in listOf("DISCUSSION", "CONFIRMED", "IN_PROGRESS") }}",
                    Modifier.weight(1f)
                )
                AgentMetricCard(
                    "Completed",
                    "${enquiries.count { it.status == "COMPLETED" }}",
                    Modifier.weight(1f)
                )
            }
        }

        item {
            Text("Tracked Client Enquiries", style = MaterialTheme.typography.titleMedium)
        }

        if (enquiries.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Badge,
                    title = "No Client Enquiries Submitted Yet",
                    subtitle = "Use Discover to locate a nearby advocate and submit an authorized client requirement.",
                    actionLabel = "Discover Advocates",
                    onAction = onDiscoverAdvocates
                )
            }
        } else {
            items(enquiries, key = { it.id }) { enq ->
                val st = EnquiryStatus.fromWire(enq.status)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                UserAvatar(
                                    name = enq.advocateName,
                                    photoUrl = enq.advocatePhotoUrl,
                                    sizeDp = 38,
                                    showGoldRing = true
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(enq.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Client: ${enq.clientName} • Adv: ${enq.advocateName}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
                                Text(st.label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                        Text("${enq.practiceArea} • ${enq.district}, ${enq.state} • ${formatShortDate(enq.updatedAt ?: enq.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(onClick = { onOpenWorkspace(enq) }, modifier = Modifier.weight(1f)) {
                                Text("Milestones")
                            }
                            OutlinedButton(onClick = { onOpenChat(enq) }, modifier = Modifier.weight(1f)) {
                                Text(if (st.terminal()) "Chat Archive" else "Chat")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentMetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
