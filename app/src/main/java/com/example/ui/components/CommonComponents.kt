package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pending
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.IndiaLegalDirectoryData
import com.example.core.LocalAppStrings
import com.example.core.LocationHelper
import com.example.core.ResolvedLocation
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.data.EnquiryStatus
import com.example.data.VerificationStatus
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.appColors
import com.example.viewmodel.AdvocateWithDistance
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatTimestamp(ts: Timestamp?): String {
    val date = ts?.toDate() ?: Date()
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date)
}

fun formatShortDate(ts: Timestamp?): String {
    val date = ts?.toDate() ?: Date()
    return SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(date)
}

fun formatDistanceKm(km: Double): String {
    return if (km < 1.0) "${(km * 1000).toInt()} m"
    else if (km < 100.0) String.format(Locale.US, "%.1f km", km)
    else "${km.toInt()} km"
}

@Composable
fun BrandCrestBadge(
    modifier: Modifier = Modifier,
    sizeDp: Int = 56
) {
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier.size(sizeDp.dp),
        shape = RoundedCornerShape((sizeDp * 0.28f).dp),
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, semantic.gold.copy(alpha = 0.6f)),
        shadowElevation = 3.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(semantic.heroStart, semantic.heroEnd)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Balance,
                contentDescription = "Hire Advocate Emblem",
                tint = semantic.goldBright,
                modifier = Modifier.size((sizeDp * 0.56f).dp)
            )
        }
    }
}

@Composable
fun BciComplianceBanner(
    notice: String? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val semantic = MaterialTheme.appColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = semantic.goldBg.copy(alpha = if (semantic.isDark) 0.55f else 0.72f),
        shape = AppDesignTokens.InputShape,
        border = BorderStroke(1.dp, semantic.goldBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "Compliance information",
                tint = semantic.onGoldBg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = notice ?: strings.bciNoticeShort,
                style = MaterialTheme.typography.bodySmall,
                color = semantic.onGoldBg
            )
        }
    }
}

@Composable
fun VerificationBadgeChip(statusWire: String) {
    val status = VerificationStatus.fromWire(statusWire)
    val semantic = MaterialTheme.appColors
    val (bg, fg, icon) = when (status) {
        VerificationStatus.VERIFIED -> Triple(semantic.successBg, semantic.success, Icons.Filled.VerifiedUser)
        VerificationStatus.PENDING -> Triple(semantic.warningBg, semantic.warning, Icons.Filled.Pending)
        VerificationStatus.REJECTED -> Triple(semantic.errorBg, semantic.error, Icons.Filled.ReportProblem)
    }
    PremiumStatusPill(
        label = status.label,
        foreground = fg,
        background = bg,
        icon = icon
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvocateDirectoryCard(
    item: AdvocateWithDistance,
    onViewProfile: () -> Unit,
    onSubmitEnquiry: () -> Unit,
    modifier: Modifier = Modifier,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    reviews: List<AdvocateReview> = emptyList()
) {
    val strings = LocalAppStrings.current
    val semantic = MaterialTheme.appColors
    val adv = item.advocate
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onViewProfile)
            .testTag("advocate_card_${adv.id}"),
        shape = AppDesignTokens.CardShape,
        colors = CardDefaults.cardColors(containerColor = semantic.cardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (semantic.isDark) 0.dp else 2.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (adv.verificationStatus == "VERIFIED") {
                semantic.gold.copy(alpha = 0.55f)
            } else {
                semantic.cardBorder
            }
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(
                        name = adv.fullName,
                        photoUrl = adv.photoUrl,
                        sizeDp = 52,
                        showGoldRing = adv.verificationStatus == "VERIFIED",
                        availabilityStatus = adv.availabilityStatus
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = adv.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${adv.enrollmentNumber} • ${adv.stateBarCouncil}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = "Distance",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = formatDistanceKm(item.distanceKm),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (onToggleFavorite != null) {
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("bookmark_advocate_${adv.id}")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isFavorite) "Remove from favorite advocates" else "Save to favorite advocates",
                                tint = if (isFavorite) semantic.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VerificationBadgeChip(adv.verificationStatus)
                if (reviews.isNotEmpty()) {
                    AdvocateRatingSummaryPill(reviews = reviews)
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = AppDesignTokens.PillShape
                ) {
                    Text(
                        text = adv.availabilityStatus.replace("_", " "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                if (adv.yearsOfPractice > 0L) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = AppDesignTokens.PillShape
                    ) {
                        Text(
                            text = "${adv.yearsOfPractice} yrs exp.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = listOfNotNull(
                    "${adv.city}, ${adv.state}",
                    adv.courts.firstOrNull()?.takeIf { it.isNotBlank() }
                ).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val visibleAreas = adv.practiceAreas.take(3)
                val extraCount = (adv.practiceAreas.size - visibleAreas.size).coerceAtLeast(0)
                visibleAreas.forEach { area ->
                    Surface(
                        color = semantic.goldBg.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = area,
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.onGoldBg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (extraCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "+$extraCount more",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = semantic.cardBorder)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onViewProfile,
                    shape = AppDesignTokens.InputShape,
                    border = BorderStroke(1.dp, semantic.goldBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(strings.viewProfile, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onSubmitEnquiry,
                    shape = AppDesignTokens.InputShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(
                        strings.submitEnquiry,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun EnquiryStatusStepper(statusWire: String, modifier: Modifier = Modifier) {
    val current = EnquiryStatus.fromWire(statusWire)
    val semantic = MaterialTheme.appColors
    val stages = listOf(
        EnquiryStatus.SUBMITTED,
        EnquiryStatus.UNDER_REVIEW,
        EnquiryStatus.MATCHING,
        EnquiryStatus.RESPONSE_RECEIVED,
        EnquiryStatus.DISCUSSION,
        EnquiryStatus.CONFIRMED,
        EnquiryStatus.IN_PROGRESS,
        if (current == EnquiryStatus.CLOSED) EnquiryStatus.CLOSED else EnquiryStatus.COMPLETED
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        stages.forEachIndexed { idx, stage ->
            val reached = idx <= current.stepIndex
            val active = idx == current.stepIndex
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                active -> semantic.gold
                                reached -> semantic.success
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (reached) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stage.label,
                    style = if (active) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
                    color = if (reached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FileComplaintDialog(
    targetUserId: String,
    targetName: String,
    defaultCategory: String = "OTHER",
    onSubmit: (category: String, description: String) -> Unit,
    onDismiss: () -> Unit
) {
    val categories = listOf(
        "PAYMENT_ISSUE" to "Payment Issue",
        "CONDUCT" to "Conduct",
        "SOLICITATION_BCI" to "BCI Rule 36 Violation",
        "FRAUD_SUSPICIOUS" to "Suspicious Activity",
        "TECHNICAL" to "Technical",
        "OTHER" to "Other"
    )
    var selectedCategory by remember { mutableStateOf(defaultCategory) }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report / File Complaint") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Subject: $targetName",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { (code, label) ->
                        AssistChip(
                            onClick = { selectedCategory = code },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            border = BorderStroke(
                                1.dp,
                                if (selectedCategory == code) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Describe the issue (min 5 chars)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (description.trim().length >= 5) {
                        onSubmit(selectedCategory, description.trim())
                        onDismiss()
                    }
                },
                enabled = description.trim().length >= 5
            ) {
                Text("Submit to Admin")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EmptyStateCard(
    icon: ImageVector = Icons.Filled.Gavel,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    @DrawableRes illustrationRes: Int? = null
) {
    val semantic = MaterialTheme.appColors
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = AppDesignTokens.CardShape,
        colors = CardDefaults.cardColors(containerColor = semantic.cardSurface),
        border = BorderStroke(1.dp, semantic.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (illustrationRes != null) {
                Image(
                    painter = painterResource(id = illustrationRes),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 160.dp, height = 116.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(semantic.goldBg.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = semantic.gold,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                PremiumPrimaryButton(
                    text = actionLabel,
                    onClick = onAction
                )
            }
        }
    }
}
