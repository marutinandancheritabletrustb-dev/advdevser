package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.data.BidStatus
import com.example.data.CaseRequirement
import com.example.data.EnrichedCaseBid
import com.example.data.RequirementStatus
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.MapVisualTheme
import com.example.ui.components.PremiumStatusPill
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.components.computeCompassBearing
import com.example.ui.components.formatDistanceKm
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.appColors
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private data class PositionedBidderPin(
    val enriched: EnrichedCaseBid,
    val dxKm: Double,
    val dyKm: Double,
    val bearingCardinal: String
)

@Composable
fun BidderRadarMapView(
    requirement: CaseRequirement,
    bids: List<EnrichedCaseBid>,
    revealContactBeforeAward: Boolean,
    selectedBidId: String?,
    onSelectBid: (String?) -> Unit,
    onViewAdvocateProfile: (EnrichedCaseBid) -> Unit,
    onShortlistBid: (EnrichedCaseBid, Boolean) -> Unit,
    onAwardBid: (EnrichedCaseBid) -> Unit,
    onShowMessage: (String) -> Unit,
    canMutateBids: Boolean = true,
    modifier: Modifier = Modifier
) {
    var isFullscreen by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
        BidderRadarCanvasCard(
            requirement = requirement,
            bids = bids,
            selectedBidId = selectedBidId,
            onSelectBid = onSelectBid,
            isFullscreen = false,
            onToggleFullscreen = { isFullscreen = true },
            mapHeightDp = 310
        )

        // Horizontal quick-jump strip of bidder pins ordered nearest-first
        if (bids.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                bids.sortedBy { it.liveDistanceKm }.forEach { item ->
                    val isSelected = item.bid.id == selectedBidId
                    val status = BidStatus.fromWire(item.bid.status)
                    Surface(
                        onClick = { onSelectBid(item.bid.id) },
                        shape = AppDesignTokens.InputShape,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.appColors.cardSurface,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.appColors.gold else MaterialTheme.appColors.cardBorder
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (status == BidStatus.SHORTLISTED || status == BidStatus.AWARDED) {
                                    Icons.Filled.Bookmark
                                } else {
                                    Icons.Filled.LocationOn
                                },
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.appColors.goldBright else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                Text(
                                    text = item.bid.advocateName.ifBlank { "Advocate" },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatDistanceKm(item.liveDistanceKm)} • ₹${item.bid.proposedFeeInr}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.appColors.goldBright else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        val selectedItem = bids.firstOrNull { it.bid.id == selectedBidId }
            ?: bids.minByOrNull { it.liveDistanceKm }
        if (selectedItem != null) {
            BidderMapInspectionCard(
                requirement = requirement,
                item = selectedItem,
                revealContactBeforeAward = revealContactBeforeAward,
                canMutateBids = canMutateBids,
                onViewProfile = { onViewAdvocateProfile(selectedItem) },
                onShortlist = { shortlist -> onShortlistBid(selectedItem, shortlist) },
                onAward = { onAwardBid(selectedItem) },
                onShowMessage = onShowMessage
            )
        }
    }

    if (isFullscreen) {
        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(AppSpacing.sm)) {
                    BidderRadarCanvasCard(
                        requirement = requirement,
                        bids = bids,
                        selectedBidId = selectedBidId,
                        onSelectBid = onSelectBid,
                        isFullscreen = true,
                        onToggleFullscreen = { isFullscreen = false },
                        modifier = Modifier.weight(1f)
                    )
                    val selectedFull = bids.firstOrNull { it.bid.id == selectedBidId }
                        ?: bids.minByOrNull { it.liveDistanceKm }
                    if (selectedFull != null) {
                        Spacer(Modifier.height(8.dp))
                        BidderMapInspectionCard(
                            requirement = requirement,
                            item = selectedFull,
                            revealContactBeforeAward = revealContactBeforeAward,
                            canMutateBids = canMutateBids,
                            onViewProfile = {
                                isFullscreen = false
                                onViewAdvocateProfile(selectedFull)
                            },
                            onShortlist = { onShortlistBid(selectedFull, it) },
                            onAward = {
                                isFullscreen = false
                                onAwardBid(selectedFull)
                            },
                            onShowMessage = onShowMessage
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BidderRadarCanvasCard(
    requirement: CaseRequirement,
    bids: List<EnrichedCaseBid>,
    selectedBidId: String?,
    onSelectBid: (String?) -> Unit,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    mapHeightDp: Int = 310,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    var mapTheme by remember {
        mutableStateOf(if (semantic.isDark) MapVisualTheme.MIDNIGHT_RADAR else MapVisualTheme.DAYLIGHT_ATLAS)
    }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val textMeasurer = rememberTextMeasurer()

    val maxDistKm = remember(bids) {
        max(10.0, (bids.maxOfOrNull { it.liveDistanceKm } ?: 25.0) * 1.25)
    }

    val positionedPins = remember(requirement.id, bids, maxDistKm) {
        bids.mapIndexed { idx, item ->
            val advLat = item.advocateProfile?.latitude ?: item.bid.advocateLatitude
            val advLon = item.advocateProfile?.longitude ?: item.bid.advocateLongitude
            val avgLatRad = Math.toRadians((requirement.latitude + advLat) / 2.0)
            val rawDx = (advLon - requirement.longitude) * 111.32 * cos(avgLatRad)
            val rawDy = (requirement.latitude - advLat) * 110.57
            // Micro-spread if advocate coordinates match requirement center or another advocate closely
            val spreadAngle = (idx * 137.5) * PI / 180.0
            val microKm = if (kotlin.math.hypot(rawDx, rawDy) < 0.8) maxDistKm * 0.14 else (idx % 3) * 0.35
            val dx = rawDx + cos(spreadAngle) * microKm
            val dy = rawDy + sin(spreadAngle) * microKm
            val (_, cardinal) = computeCompassBearing(requirement.latitude, requirement.longitude, advLat, advLon)
            PositionedBidderPin(item, dx, dy, cardinal)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isFullscreen) Modifier.fillMaxSize() else Modifier.height(mapHeightDp.dp)),
        shape = AppDesignTokens.HeroShape,
        border = BorderStroke(1.2.dp, mapTheme.borderColor),
        shadowElevation = 3.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(mapTheme.bgTop, mapTheme.bgBottom)))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        zoom = (zoom * zoomChange).coerceIn(0.65f, 3.5f)
                        panOffset = Offset(
                            x = (panOffset.x + pan.x).coerceIn(-650f, 650f),
                            y = (panOffset.y + pan.y).coerceIn(-650f, 650f)
                        )
                    }
                }
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val minDim = min(widthPx, heightPx)
            val baseRadiusPx = minDim * 0.38f
            val center = Offset(widthPx / 2f + panOffset.x, heightPx / 2f + panOffset.y)
            val pxPerKm = (baseRadiusPx * zoom) / maxDistKm.toFloat()

            Canvas(modifier = Modifier.fillMaxSize()) {
                val gridStep = 48.dp.toPx()
                var gx = center.x % gridStep
                while (gx < size.width) {
                    drawLine(mapTheme.gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                    gx += gridStep
                }
                var gy = center.y % gridStep
                while (gy < size.height) {
                    drawLine(mapTheme.gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                    gy += gridStep
                }

                // Distance Rings
                val ringFractions = listOf(0.33f, 0.66f, 1.0f)
                ringFractions.forEach { frac ->
                    val rPx = baseRadiusPx * zoom * frac
                    drawCircle(
                        color = mapTheme.ringColor,
                        radius = rPx,
                        center = center,
                        style = Stroke(
                            width = 1.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                        )
                    )
                    val labelKm = (maxDistKm * frac).roundToInt()
                    val labelLayout = textMeasurer.measure(
                        text = "$labelKm km",
                        style = TextStyle(color = mapTheme.ringLabelColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    )
                    drawText(
                        textLayoutResult = labelLayout,
                        topLeft = Offset(center.x - labelLayout.size.width / 2f, center.y - rPx + 4f)
                    )
                }

                // Connector lines from center to selected pin
                positionedPins.forEach { pin ->
                    val px = center.x + pin.dxKm.toFloat() * pxPerKm
                    val py = center.y + pin.dyKm.toFloat() * pxPerKm
                    if (pin.enriched.bid.id == selectedBidId) {
                        drawLine(
                            color = mapTheme.beamColor.copy(alpha = 0.72f),
                            start = center,
                            end = Offset(px, py),
                            strokeWidth = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
                        )
                    }
                }
            }

            // Center Requirement Marker
            val centerOffsetX = (center.x - with(density) { 18.dp.toPx() }).roundToInt()
            val centerOffsetY = (center.y - with(density) { 18.dp.toPx() }).roundToInt()
            Surface(
                modifier = Modifier
                    .offset { IntOffset(centerOffsetX, centerOffsetY) }
                    .size(36.dp)
                    .zIndex(2f),
                shape = CircleShape,
                color = semantic.gold,
                border = BorderStroke(2.dp, Color.White),
                shadowElevation = 4.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Gavel,
                        contentDescription = "Case requirement location",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Clickable Advocate Bidder Pins
            positionedPins.forEach { pin ->
                val item = pin.enriched
                val isSelected = item.bid.id == selectedBidId
                val status = BidStatus.fromWire(item.bid.status)
                val px = center.x + pin.dxKm.toFloat() * pxPerKm
                val py = center.y + pin.dyKm.toFloat() * pxPerKm
                val pinHalfW = with(density) { 46.dp.toPx() }
                val pinHalfH = with(density) { 24.dp.toPx() }

                val pillBg = when {
                    isSelected -> semantic.gold
                    status == BidStatus.AWARDED -> semantic.escrow
                    status == BidStatus.SHORTLISTED -> semantic.info
                    else -> mapTheme.hudBg
                }
                val pillFg = when {
                    isSelected -> Color.Black
                    status == BidStatus.AWARDED || status == BidStatus.SHORTLISTED -> Color.White
                    else -> mapTheme.hudText
                }

                Surface(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (px - pinHalfW).roundToInt().coerceIn(8, max(8, (widthPx - pinHalfW * 2).roundToInt())),
                                y = (py - pinHalfH).roundToInt().coerceIn(48, max(48, (heightPx - pinHalfH * 2).roundToInt()))
                            )
                        }
                        .zIndex(if (isSelected) 6f else 3f)
                        .minimumInteractiveTouchCompat()
                        .clickable { onSelectBid(item.bid.id) }
                        .testTag("bidder_map_pin_${item.bid.id}"),
                    shape = AppDesignTokens.PillShape,
                    color = pillBg,
                    border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) Color.White else mapTheme.borderColor),
                    shadowElevation = if (isSelected) 6.dp else 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (item.liveVerified) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = "Verified",
                                tint = if (isSelected) Color.Black else semantic.escrow,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        val firstName = item.bid.advocateName.trim().split(" ").lastOrNull().orEmpty().ifBlank { "Adv" }
                        Text(
                            text = "$firstName • ₹${formatShortInr(item.bid.proposedFeeInr)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = pillFg,
                            maxLines = 1
                        )
                    }
                }
            }

            // Top-Left HUD Banner
            Surface(
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp).zIndex(8f),
                shape = AppDesignTokens.InputShape,
                color = mapTheme.hudBg,
                border = BorderStroke(1.dp, mapTheme.borderColor)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(
                        text = "${bids.size} Advocate Bid(s) near ${requirement.city}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = mapTheme.hudText
                    )
                    Text(
                        text = "Tap any pin for distance, rating, address & contact",
                        style = MaterialTheme.typography.labelSmall,
                        color = mapTheme.hudSubText
                    )
                }
            }

            // Top-Right Controls: Theme Switch & Fullscreen
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).zIndex(8f),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = mapTheme.hudBg,
                    border = BorderStroke(1.dp, mapTheme.borderColor)
                ) {
                    IconButton(onClick = {
                        mapTheme = when (mapTheme) {
                            MapVisualTheme.MIDNIGHT_RADAR -> MapVisualTheme.DAYLIGHT_ATLAS
                            MapVisualTheme.DAYLIGHT_ATLAS -> MapVisualTheme.COURT_DISTRICT
                            MapVisualTheme.COURT_DISTRICT -> MapVisualTheme.MIDNIGHT_RADAR
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = "Cycle map style",
                            tint = mapTheme.hudSubText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = mapTheme.hudBg,
                    border = BorderStroke(1.dp, mapTheme.borderColor)
                ) {
                    IconButton(onClick = onToggleFullscreen) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                            contentDescription = if (isFullscreen) "Exit fullscreen map" else "Expand map fullscreen",
                            tint = mapTheme.hudText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Bottom-Right Zoom & Recenter Controls
            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).zIndex(8f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = mapTheme.hudBg,
                    border = BorderStroke(1.dp, mapTheme.borderColor)
                ) {
                    Column {
                        IconButton(onClick = { zoom = (zoom * 1.25f).coerceAtMost(3.5f) }) {
                            Icon(Icons.Filled.Add, contentDescription = "Zoom in", tint = mapTheme.hudText)
                        }
                        HorizontalDivider(color = mapTheme.borderColor, thickness = 0.6.dp)
                        IconButton(onClick = { zoom = (zoom * 0.8f).coerceAtLeast(0.65f) }) {
                            Icon(Icons.Filled.Remove, contentDescription = "Zoom out", tint = mapTheme.hudText)
                        }
                        HorizontalDivider(color = mapTheme.borderColor, thickness = 0.6.dp)
                        IconButton(onClick = { zoom = 1f; panOffset = Offset.Zero }) {
                            Icon(Icons.Filled.CenterFocusStrong, contentDescription = "Recenter map", tint = mapTheme.hudSubText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BidderMapInspectionCard(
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
    val (_, cardinal) = remember(requirement, item) {
        val advLat = item.advocateProfile?.latitude ?: bid.advocateLatitude
        val advLon = item.advocateProfile?.longitude ?: bid.advocateLongitude
        computeCompassBearing(requirement.latitude, requirement.longitude, advLat, advLon)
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

private fun formatShortInr(amount: Long): String = when {
    amount >= 100_000L -> "${String.format(Locale.US, "%.1f", amount / 100_000.0)}L"
    amount >= 1_000L -> "${amount / 1_000L}k"
    else -> "$amount"
}

private fun Modifier.minimumInteractiveTouchCompat(): Modifier = this.heightIn(min = 48.dp)
