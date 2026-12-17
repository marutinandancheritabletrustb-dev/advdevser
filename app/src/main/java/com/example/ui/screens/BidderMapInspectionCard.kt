package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.IndiaLegalDirectoryData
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
fun BidderMapInspectionCard(
    requirement: CaseRequirement,
    item: EnrichedCaseBid,
    revealContactBeforeAward: Boolean,
    canMutateBids: Boolean,
    onViewProfile: () -> Unit,
    onShortlist: (Boolean) -> Unit,
    onAward: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    val bid = item.bid
    val status = BidStatus.fromWire(bid.status)
    val reqOpen = RequirementStatus.fromWire(requirement.status) == RequirementStatus.OPEN
    val (reqLat, reqLon) = remember(requirement) {
        if (requirement.latitude == 0.0 && requirement.longitude == 0.0) {
            IndiaLegalDirectoryData.resolveCityCoords(requirement.city, requirement.state)
        } else {
            requirement.latitude to requirement.longitude
        }
    }
    val (_, cardinal) = remember(reqLat, reqLon, item) {
        val advLat = item.advocateProfile?.latitude ?: bid.advocateLatitude
        val advLon = item.advocateProfile?.longitude ?: bid.advocateLongitude
        computeCompassBearing(reqLat, reqLon, advLat, advLon)
    }

    PremiumSurfaceCard(elevated = true, accentBorder = semantic.gold.copy(alpha = 0.45f)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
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
                                contentDescription = "Bar Verified",
                                tint = semantic.escrow,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "${formatDistanceKm(item.liveDistanceKm)} ($cardinal) • Bar ID: ${bid.advocateEnrollmentNumber.ifBlank { "Listed" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                PremiumStatusPill(
                    label = status.label,
                    foreground = when (status) {
                        BidStatus.AWARDED -> semantic.escrow
                        BidStatus.SHORTLISTED -> semantic.info
                        BidStatus.WITHDRAWN, BidStatus.NOT_SELECTED -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> semantic.onGoldBg
                    },
                    background = when (status) {
                        BidStatus.AWARDED -> semantic.escrowBg
                        BidStatus.SHORTLISTED -> semantic.infoBg
                        BidStatus.WITHDRAWN, BidStatus.NOT_SELECTED -> MaterialTheme.colorScheme.surfaceVariant
                        else -> semantic.goldBg
                    }
                )
            }

            // Rating & Fee Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = AppDesignTokens.PillShape, color = semantic.goldBg) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = semantic.gold, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (item.liveReviewCount > 0) {
                                "${String.format(Locale.US, "%.1f", item.liveRating)} (${item.liveReviewCount} reviews)"
                            } else {
                                "New Bidder (0 reviews)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onGoldBg
                        )
                    }
                }
                Surface(shape = AppDesignTokens.PillShape, color = semantic.escrowBg) {
                    Text(
                        text = "₹${bid.proposedFeeInr} • ${bid.estimatedDays}d",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = semantic.escrow,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Chamber Address + Maps Link
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(
                    text = item.liveChamberAddress.ifBlank { "${bid.advocateCity}, ${bid.advocateState}" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    val lat = item.advocateProfile?.latitude ?: bid.advocateLatitude
                    val lon = item.advocateProfile?.longitude ?: bid.advocateLongitude
                    val label = Uri.encode("${bid.advocateName}, ${bid.advocateCity}")
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon($label)"))
                    runCatching { context.startActivity(intent) }
                        .onFailure { onShowMessage("No maps app installed on device.") }
                }) {
                    Icon(Icons.Filled.Directions, contentDescription = "Open directions in Maps", tint = MaterialTheme.colorScheme.primary)
                }
            }

            // Contact Details Strip
            ContactActionsRow(
                phone = item.liveContactPhone,
                email = item.liveContactEmail,
                revealPolicyActive = revealContactBeforeAward || status == BidStatus.AWARDED,
                onShowMessage = onShowMessage
            )

            // Action Buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onViewProfile,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("map_view_profile_${bid.id}")
                ) {
                    Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Profile", maxLines = 1)
                }
                if (canMutateBids && reqOpen && status.isActive()) {
                    OutlinedButton(
                        onClick = { onShortlist(status != BidStatus.SHORTLISTED) },
                        shape = AppDesignTokens.InputShape,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = if (status == BidStatus.SHORTLISTED) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (status == BidStatus.SHORTLISTED) "Shortlisted" else "Shortlist", maxLines = 1)
                    }
                    Button(
                        onClick = onAward,
                        shape = AppDesignTokens.InputShape,
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.escrow, contentColor = Color.White),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("map_award_bid_${bid.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Award", maxLines = 1, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ContactActionsRow(
    phone: String?,
    email: String?,
    revealPolicyActive: Boolean,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val semantic = MaterialTheme.appColors
    if (!revealPolicyActive || (phone.isNullOrBlank() && email.isNullOrBlank())) {
        Surface(
            shape = AppDesignTokens.InputShape,
            color = semantic.goldBg.copy(alpha = 0.55f),
            border = BorderStroke(0.8.dp, semantic.goldBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = semantic.onGoldBg, modifier = Modifier.size(16.dp))
                Text(
                    text = if (!revealPolicyActive) "Phone & Email hidden until Bid Award (Super Admin policy)." else "No direct phone/email listed by Advocate.",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.onGoldBg
                )
            }
        }
        return
    }

    Surface(
        shape = AppDesignTokens.InputShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(0.8.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!phone.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Call, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(phone, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                    Row {
                        IconButton(onClick = {
                            copyTextToClipboard(context, "Advocate Phone", phone)
                            onShowMessage("Phone copied: $phone")
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy phone", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}"))
                            runCatching { context.startActivity(dial) }
                                .onFailure { onShowMessage("No dialer app available.") }
                        }) {
                            Icon(Icons.Filled.Call, contentDescription = "Call advocate", tint = semantic.escrow, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            if (!email.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row {
                        IconButton(onClick = {
                            copyTextToClipboard(context, "Advocate Email", email)
                            onShowMessage("Email copied: $email")
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy email", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(email)}"))
                            runCatching { context.startActivity(mail) }
                                .onFailure { onShowMessage("No email app installed.") }
                        }) {
                            Icon(Icons.Filled.Email, contentDescription = "Email advocate", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun copyTextToClipboard(context: Context, label: String, value: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
}
