package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ErrorCrimsonBg
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.VerifiedGreenBg
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberBg
import com.example.viewmodel.AdvocateWithDistance
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max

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
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(NavyPrimary, NavyDark)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Balance,
            contentDescription = "Hire Advocate Emblem",
            tint = GoldAccent,
            modifier = Modifier.size((sizeDp * 0.56f).dp)
        )
    }
}

@Composable
fun BciComplianceBanner(
    notice: String? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "Compliance information",
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = notice ?: strings.bciNoticeShort,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
fun VerificationBadgeChip(statusWire: String) {
    val status = VerificationStatus.fromWire(statusWire)
    val (bg, fg, icon) = when (status) {
        VerificationStatus.VERIFIED -> Triple(VerifiedGreenBg, VerifiedGreen, Icons.Filled.VerifiedUser)
        VerificationStatus.PENDING -> Triple(WarningAmberBg, WarningAmber, Icons.Filled.Pending)
        VerificationStatus.REJECTED -> Triple(ErrorCrimsonBg, ErrorCrimson, Icons.Filled.ReportProblem)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = status.label,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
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
    val adv = item.advocate
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onViewProfile)
            .testTag("advocate_card_${adv.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (adv.verificationStatus == "VERIFIED") {
                GoldAccent.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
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
                            Spacer(modifier = Modifier.width(2.dp))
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
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("bookmark_advocate_${adv.id}")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isFavorite) "Remove from favorite advocates" else "Save to favorite advocates",
                                tint = if (isFavorite) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant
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
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = adv.availabilityStatus.replace("_", " "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (adv.yearsOfPractice > 0L) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${adv.yearsOfPractice} yrs exp.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "${adv.city}, ${adv.state} (${adv.pinCode}) • ${adv.courts.firstOrNull() ?: ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                adv.practiceAreas.take(4).forEach { area ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = area,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onViewProfile,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Text(strings.viewProfile, style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onSubmitEnquiry,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(strings.submitEnquiry, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun AdvocateInteractiveMapCanvas(
    userLocation: ResolvedLocation,
    advocates: List<AdvocateWithDistance>,
    selectedRadiusKm: Int?,
    onViewProfile: (AdvocateProfile) -> Unit,
    onSubmitEnquiry: (AdvocateProfile) -> Unit,
    modifier: Modifier = Modifier,
    favoriteIds: Set<String> = emptySet(),
    onToggleFavorite: ((AdvocateProfile) -> Unit)? = null,
    reviewsByAdvocate: Map<String, List<AdvocateReview>> = emptyMap()
) {
    var selectedItem by remember(advocates) { mutableStateOf(advocates.firstOrNull()) }
    val maxPlotKm = remember(advocates, selectedRadiusKm) {
        selectedRadiusKm?.toDouble()
            ?: max(25.0, (advocates.maxOfOrNull { it.distanceKm } ?: 50.0) * 1.15)
    }

    val pinCoordinates = remember(advocates, userLocation, maxPlotKm) {
        advocates.map { item ->
            val dLatKm = (item.advocate.latitude - userLocation.latitude) * 111.0
            val dLonKm = (item.advocate.longitude - userLocation.longitude) * 111.0 *
                cos(Math.toRadians(userLocation.latitude))
            val normX = (dLonKm / maxPlotKm).toFloat().coerceIn(-0.88f, 0.88f)
            val normY = (-dLatKm / maxPlotKm).toFloat().coerceIn(-0.88f, 0.88f)
            Triple(item, normX, normY)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF173866), NavyDark)
                    )
                )
                .pointerInput(pinCoordinates) {
                    detectTapGestures { tap ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val radiusPx = minOf(size.width, size.height) * 0.44f
                        val hit = pinCoordinates.minByOrNull { (_, nx, ny) ->
                            val px = cx + nx * radiusPx
                            val py = cy + ny * radiusPx
                            hypot(tap.x - px, tap.y - py)
                        }
                        if (hit != null) {
                            val px = cx + hit.second * radiusPx
                            val py = cy + hit.third * radiusPx
                            if (hypot(tap.x - px, tap.y - py) <= 68f) {
                                selectedItem = hit.first
                            }
                        }
                    }
                }
                .testTag("advocate_map_canvas")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxR = minOf(size.width, size.height) * 0.44f
                val gridColor = Color.White.copy(alpha = 0.10f)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)

                // Topographic compass grid lines
                drawLine(gridColor, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 1f)
                drawLine(gridColor, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1f)

                // Concentric distance rings
                listOf(0.33f, 0.66f, 1.0f).forEach { factor ->
                    drawCircle(
                        color = GoldAccent.copy(alpha = 0.28f),
                        radius = maxR * factor,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5f, pathEffect = dashEffect)
                    )
                }

                // User current GPS / selected center marker
                drawCircle(
                    color = Color(0xFF42A5F5).copy(alpha = 0.25f),
                    radius = 22f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color(0xFF42A5F5),
                    radius = 9f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.White,
                    radius = 9f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5f)
                )

                // Advocate office pins from real geographic coordinates
                pinCoordinates.forEach { (item, nx, ny) ->
                    val px = cx + nx * maxR
                    val py = cy + ny * maxR
                    val isSelected = selectedItem?.advocate?.id == item.advocate.id
                    val pinColor = if (item.advocate.verificationStatus == "VERIFIED") GoldAccent else Color(0xFF90CAF9)
                    if (isSelected) {
                        drawCircle(
                            color = pinColor.copy(alpha = 0.35f),
                            radius = 26f,
                            center = Offset(px, py)
                        )
                    }
                    drawCircle(
                        color = pinColor,
                        radius = if (isSelected) 13f else 9.5f,
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = NavyDark,
                        radius = if (isSelected) 5f else 3.5f,
                        center = Offset(px, py)
                    )
                }
            }

            // Map legend overlay
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                color = NavyDark.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(
                        text = "${userLocation.city}, ${userLocation.state}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Radius scale: ${maxPlotKm.toInt()} km • ${advocates.size} office pin(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldAccent
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                color = NavyDark.copy(alpha = 0.8f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "Tap any gold office pin",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        if (selectedItem != null) {
            Spacer(modifier = Modifier.height(12.dp))
            val selAdv = selectedItem!!.advocate
            AdvocateDirectoryCard(
                item = selectedItem!!,
                onViewProfile = { onViewProfile(selAdv) },
                onSubmitEnquiry = { onSubmitEnquiry(selAdv) },
                isFavorite = selAdv.id in favoriteIds,
                onToggleFavorite = onToggleFavorite?.let { cb -> { cb(selAdv) } },
                reviews = reviewsByAdvocate[selAdv.id].orEmpty()
            )
        }
    }
}

@Composable
fun EnquiryStatusStepper(statusWire: String, modifier: Modifier = Modifier) {
    val current = EnquiryStatus.fromWire(statusWire)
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
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        stages.forEachIndexed { idx, stage ->
            val reached = idx <= current.stepIndex
            val active = idx == current.stepIndex
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                active -> MaterialTheme.colorScheme.secondary
                                reached -> VerifiedGreen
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

@Composable
fun LocationPickerDialog(
    currentLocation: ResolvedLocation,
    onLocationSelected: (ResolvedLocation) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var gpsLoading by remember { mutableStateOf(false) }
    var gpsError by remember { mutableStateOf<String?>(null) }
    var searchCity by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            gpsLoading = true
            gpsError = null
            scope.launch {
                LocationHelper.fetchCurrentGpsLocation(context)
                    .onSuccess { loc ->
                        gpsLoading = false
                        onLocationSelected(loc)
                        onDismiss()
                    }
                    .onFailure { err ->
                        gpsLoading = false
                        gpsError = err.localizedMessage ?: "Unable to obtain GPS fix."
                    }
            }
        } else {
            gpsError = "Location permission declined. You can select any Indian city manually below."
        }
    }

    val filteredCities = remember(searchCity) {
        val q = searchCity.trim().lowercase()
        IndiaLegalDirectoryData.majorCities.filter {
            q.isEmpty() || it.city.lowercase().contains(q) ||
                it.state.lowercase().contains(q) || it.pinCode.contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Discovery Location") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Location permission is optional. Coordinates are used only on-demand to compute kilometre distance to advocate offices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    enabled = !gpsLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("use_gps_location_button")
                ) {
                    if (gpsLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Fetching GPS Coordinates...")
                    } else {
                        Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Detect Current Location (GPS)")
                    }
                }
                if (gpsError != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = gpsError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = searchCity,
                    onValueChange = { searchCity = it },
                    label = { Text("Search City, State or PIN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(210.dp)) {
                    items(filteredCities) { city ->
                        val isCurrent = city.city.equals(currentLocation.city, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onLocationSelected(
                                        ResolvedLocation(
                                            latitude = city.latitude,
                                            longitude = city.longitude,
                                            city = city.city,
                                            district = city.district,
                                            state = city.state,
                                            pinCode = city.pinCode,
                                            fromGps = false
                                        )
                                    )
                                    onDismiss()
                                }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.LocationCity,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "${city.city}, ${city.state}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = "PIN ${city.pinCode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (isCurrent) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = VerifiedGreen)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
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
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}
