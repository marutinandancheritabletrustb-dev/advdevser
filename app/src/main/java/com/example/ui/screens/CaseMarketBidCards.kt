package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.BidStatus
import com.example.data.CaseRequirement
import com.example.data.EnrichedCaseBid
import com.example.data.RequirementStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.computeCompassBearing
import com.example.ui.components.formatDistanceKm
import com.example.ui.theme.appColors
import java.util.Locale

@Composable
fun EnrichedCaseBidCard(
    requirement: CaseRequirement,
    item: EnrichedCaseBid,
    revealContactBeforeAward: Boolean,
    canMutateBids: Boolean,
    platformFeePercent: Double = 0.0,
    onViewAdvocateProfile: () -> Unit,
    onShortlistBid: (Boolean) -> Unit,
    onAwardBid: () -> Unit,
    onOpenWorkspace: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDeclineBid: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    val bid = item.bid
    val status = BidStatus.fromWire(bid.status)
    val reqStatus = RequirementStatus.fromWire(requirement.status)
    val (_, cardinal) = remember(requirement, item) {
        val advLat = item.advocateProfile?.latitude ?: bid.advocateLatitude
        val advLon = item.advocateProfile?.longitude ?: bid.advocateLongitude
        computeCompassBearing(requirement.latitude, requirement.longitude, advLat, advLon)
    }

    val cardBorderColor = when (status) {
        BidStatus.AWARDED -> semantic.escrow.copy(alpha = 0.7f)
        BidStatus.SHORTLISTED -> semantic.info.copy(alpha = 0.6f)
        else -> null
    }

    PremiumSurfaceCard(
        elevated = status == BidStatus.AWARDED || status == BidStatus.SHORTLISTED,
        accentBorder = cardBorderColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // 1. Advocate Name + Photo + Bar Verification + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val photoUrl = item.advocateProfile?.photoUrl ?: bid.advocatePhotoUrl
                if (!photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = bid.advocateName,
                        modifier = Modifier.size(48.dp).clip(CircleShape)
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = bid.advocateName.trim().take(2).uppercase().ifBlank { "AD" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = bid.advocateName.ifBlank { "Enrolled Advocate" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.liveVerified) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = "Bar Council Verified",
                                tint = semantic.escrow,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "Bar ID: ${bid.advocateEnrollmentNumber.ifBlank { "Listed" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                PremiumStatusPill(
                    label = status.label,
                    foreground = when (status) {
                        BidStatus.AWARDED -> semantic.escrow
                        BidStatus.SHORTLISTED -> semantic.info
                        BidStatus.NOT_SELECTED, BidStatus.WITHDRAWN, BidStatus.MODERATED_REMOVED -> MaterialTheme.colorScheme.onSurfaceVariant
                        BidStatus.PENDING -> semantic.onGoldBg
                    },
                    background = when (status) {
                        BidStatus.AWARDED -> semantic.escrowBg
                        BidStatus.SHORTLISTED -> semantic.infoBg
                        BidStatus.NOT_SELECTED, BidStatus.WITHDRAWN, BidStatus.MODERATED_REMOVED -> MaterialTheme.colorScheme.surfaceVariant
                        BidStatus.PENDING -> semantic.goldBg
                    }
                )
            }

            // 2. Map Distance, Rating & Reviews, Fee, Timeline, Sealed Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PremiumStatusPill(
                    label = "${formatDistanceKm(item.liveDistanceKm)} ($cardinal)",
                    foreground = MaterialTheme.colorScheme.primary,
                    background = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    icon = Icons.Filled.LocationOn
                )
                PremiumStatusPill(
                    label = if (item.liveReviewCount > 0) {
                        "${String.format(Locale.US, "%.1f", item.liveRating)}★ (${item.liveReviewCount})"
                    } else {
                        "New (0★)"
                    },
                    foreground = semantic.onGoldBg,
                    background = semantic.goldBg,
                    icon = Icons.Filled.Star
                )
                if (bid.isSealed) {
                    PremiumStatusPill(
                        label = "Sealed",
                        foreground = semantic.onGoldBg,
                        background = semantic.goldBg,
                        icon = Icons.Filled.Lock
                    )
                }
            }

            // Fee + Estimated Days Highlight Row
            Surface(
                shape = AppDesignTokens.InputShape,
                color = semantic.escrowBg.copy(alpha = 0.65f),
                border = BorderStroke(0.8.dp, semantic.escrow.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        val effectivePct = if (platformFeePercent > 0.0) platformFeePercent else bid.platformFeePercentSnapshot
                        val feeLabel = if (effectivePct <= 0.0) {
                            "Proposed Fee (₹0 Platform Fee)"
                        } else {
                            val cut = kotlin.math.round(bid.proposedFeeInr * (effectivePct.coerceIn(0.0, 25.0) / 100.0)).toLong()
                            "Proposed Fee (${String.format(Locale.US, "%.1f", effectivePct)}% Platform Fee: ₹$cut)"
                        }
                        Text(feeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${bid.proposedFeeInr}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = semantic.escrow)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(16.dp))
                        Text("${bid.estimatedDays} day(s)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = semantic.escrow)
                    }
                }
            }

            // 3. Full Chamber Address + Map Directions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(
                    text = item.liveChamberAddress.ifBlank { "${bid.advocateCity}, ${bid.advocateDistrict}, ${bid.advocateState}" },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    val lat = item.advocateProfile?.latitude ?: bid.advocateLatitude
                    val lon = item.advocateProfile?.longitude ?: bid.advocateLongitude
                    val label = Uri.encode("${bid.advocateName}, ${bid.advocateCity}")
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon($label)"))
                    runCatching { context.startActivity(intent) }
                        .onFailure { onShowMessage("No Maps application found.") }
                }) {
                    Icon(Icons.Filled.Directions, contentDescription = "Open advocate directions", tint = MaterialTheme.colorScheme.primary)
                }
            }

            // 4. Contact Details (Phone + Email with Dial / Mail / Copy)
            ContactActionsRow(
                phone = item.liveContactPhone,
                email = item.liveContactEmail,
                revealPolicyActive = revealContactBeforeAward || status == BidStatus.AWARDED,
                onShowMessage = onShowMessage
            )

            // 5. Strategy Summary & Milestones
            HorizontalDivider(color = semantic.cardBorder)
            Text(
                text = bid.proposalSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (bid.proposedMilestones.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Proposed Milestones (${bid.proposedMilestones.size}):",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    bid.proposedMilestones.forEach { ms ->
                        Text(
                            text = "• ${ms.orderIndex}. ${ms.title} — ₹${ms.amountInr}${ms.dueLabel?.let { " ($it)" }.orEmpty()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!bid.clientNote.isNullOrBlank()) {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Your Note: ${bid.clientNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (status == BidStatus.AWARDED) {
                Surface(
                    shape = AppDesignTokens.InputShape,
                    color = semantic.escrowBg.copy(alpha = 0.55f),
                    border = BorderStroke(0.8.dp, semantic.escrow.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Awarded — bid terms locked & withdrawal disabled.",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semantic.escrow
                        )
                    }
                }
            }

            // 6. Action Buttons: View Profile + Shortlist + Decline + Award OR Open Workspace
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onViewAdvocateProfile,
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("bid_view_profile_${bid.id}")
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("View Profile", maxLines = 1)
                    }

                    if (status == BidStatus.AWARDED && !requirement.linkedEnquiryId.isNullOrBlank()) {
                        Button(
                            onClick = { onOpenWorkspace(requirement.linkedEnquiryId) },
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                            modifier = Modifier.weight(1.2f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open Workspace", maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                    } else if (canMutateBids && reqStatus == RequirementStatus.OPEN && status.isActive()) {
                        OutlinedButton(
                            onClick = { onShortlistBid(status != BidStatus.SHORTLISTED) },
                            shape = AppDesignTokens.InputShape,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("bid_shortlist_${bid.id}")
                        ) {
                            Icon(
                                imageVector = if (status == BidStatus.SHORTLISTED) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (status == BidStatus.SHORTLISTED) "Shortlisted" else "Shortlist", maxLines = 1)
                        }
                    }
                }

                if (canMutateBids && reqStatus == RequirementStatus.OPEN && status.isActive()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (onDeclineBid != null) {
                            OutlinedButton(
                                onClick = onDeclineBid,
                                shape = AppDesignTokens.InputShape,
                                border = BorderStroke(1.dp, semantic.error.copy(alpha = 0.5f)),
                                modifier = Modifier.weight(0.9f).heightIn(min = 48.dp).testTag("bid_decline_${bid.id}")
                            ) {
                                Text("Decline", color = semantic.error, maxLines = 1)
                            }
                        }
                        Button(
                            onClick = onAwardBid,
                            shape = AppDesignTokens.InputShape,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                            modifier = Modifier.weight(1.1f).heightIn(min = 48.dp).testTag("bid_award_${bid.id}")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Award Bid", maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
