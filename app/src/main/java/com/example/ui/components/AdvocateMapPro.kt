package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import com.example.core.ResolvedLocation
import com.example.data.AdvocateProfile
import com.example.data.AdvocateReview
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.IntegrityTeal
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NavyDark
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnGoldContainer
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.WarningAmber
import com.example.viewmodel.AdvocateWithDistance
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class MapVisualTheme(
    val label: String,
    val bgTop: Color,
    val bgBottom: Color,
    val gridColor: Color,
    val ringColor: Color,
    val ringLabelColor: Color,
    val hudBg: Color,
    val hudText: Color,
    val hudSubText: Color,
    val borderColor: Color,
    val beamColor: Color
) {
    MIDNIGHT_RADAR(
        label = "Midnight Radar",
        bgTop = Color(0xFF132D54),
        bgBottom = NavyDark,
        gridColor = Color(0xFF6FA8FF).copy(alpha = 0.14f),
        ringColor = GoldAccent.copy(alpha = 0.36f),
        ringLabelColor = GoldBright.copy(alpha = 0.85f),
        hudBg = NavyDark.copy(alpha = 0.88f),
        hudText = Color.White,
        hudSubText = GoldBright,
        borderColor = GoldAccent.copy(alpha = 0.45f),
        beamColor = GoldBright
    ),
    DAYLIGHT_ATLAS(
        label = "Daylight Atlas",
        bgTop = Color(0xFFF6F8FC),
        bgBottom = Color(0xFFE3ECF7),
        gridColor = NavyPrimary.copy(alpha = 0.10f),
        ringColor = IntegrityTeal.copy(alpha = 0.35f),
        ringLabelColor = NavyPrimary.copy(alpha = 0.78f),
        hudBg = Color.White.copy(alpha = 0.94f),
        hudText = NavyPrimary,
        hudSubText = IntegrityTeal,
        borderColor = NavyPrimary.copy(alpha = 0.22f),
        beamColor = NavyPrimary
    ),
    COURT_DISTRICT(
        label = "District Grid",
        bgTop = Color(0xFF0E2B33),
        bgBottom = Color(0xFF07161B),
        gridColor = Color(0xFF4DD0E1).copy(alpha = 0.14f),
        ringColor = Color(0xFF4DD0E1).copy(alpha = 0.36f),
        ringLabelColor = Color(0xFF80DEEA),
        hudBg = Color(0xFF07191F).copy(alpha = 0.90f),
        hudText = Color(0xFFE0F7FA),
        hudSubText = GoldBright,
        borderColor = Color(0xFF4DD0E1).copy(alpha = 0.42f),
        beamColor = Color(0xFF4DD0E1)
    )
}

private data class PositionedMapAdvocate(
    val rankIndex: Int,
    val item: AdvocateWithDistance,
    val rawXKm: Double,
    val rawYKm: Double,
    val spreadXKm: Double,
    val spreadYKm: Double,
    val isMicroSpread: Boolean
)

private sealed interface MapPlotNode {
    val key: String
    val screenX: Float
    val screenY: Float
    val items: List<PositionedMapAdvocate>

    data class SinglePin(
        override val key: String,
        override val screenX: Float,
        override val screenY: Float,
        val node: PositionedMapAdvocate,
        val anchorScreenX: Float,
        val anchorScreenY: Float
    ) : MapPlotNode {
        override val items: List<PositionedMapAdvocate> = listOf(node)
    }

    data class ClusterPin(
        override val key: String,
        override val screenX: Float,
        override val screenY: Float,
        override val items: List<PositionedMapAdvocate>,
        val nearestKm: Double
    ) : MapPlotNode
}

fun computeCompassBearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Pair<Int, String> {
    if (lat1 == lat2 && lon1 == lon2) return 0 to "Local"
    val phi1 = Math.toRadians(lat1)
    val phi2 = Math.toRadians(lat2)
    val dLambda = Math.toRadians(lon2 - lon1)
    val y = sin(dLambda) * cos(phi2)
    val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
    val deg = (((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0)).roundToInt()
    val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val cardinal = dirs[((deg + 22.5) / 45.0).toInt() % 8]
    return deg to cardinal
}

fun openAdvocateDirectionsInMaps(context: Context, advocate: AdvocateProfile) {
    val label = Uri.encode("${advocate.fullName} Chamber, ${advocate.city}")
    val geoUri = Uri.parse("geo:${advocate.latitude},${advocate.longitude}?q=${advocate.latitude},${advocate.longitude}($label)")
    val geoIntent = Intent(Intent.ACTION_VIEW, geoUri)
    val webUri = Uri.parse("https://maps.google.com/?q=${advocate.latitude},${advocate.longitude}")
    val started = runCatching { context.startActivity(geoIntent) }.isSuccess ||
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }.isSuccess
    if (!started) {
        Toast.makeText(
            context,
            "No Maps application installed. Coordinates: ${String.format(Locale.US, "%.4f, %.4f", advocate.latitude, advocate.longitude)}",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun advocateInitials(fullName: String): String {
    val cleaned = fullName.replace("Adv.", "", ignoreCase = true)
        .replace("Advocate", "", ignoreCase = true)
        .trim()
    val parts = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "AD"
    }
}

private fun advocateShortSurname(fullName: String): String {
    val cleaned = fullName.replace("Adv.", "", ignoreCase = true).trim()
    val parts = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "Advocate"
        parts.size == 1 -> "Adv. ${parts[0].take(10)}"
        else -> "Adv. ${parts.first().take(9)}"
    }
}

private fun computePanToCenterCoordinate(
    lat: Double,
    lon: Double,
    userLocation: ResolvedLocation,
    baseScaleKm: Double,
    baseRadiusPx: Float,
    targetZoom: Float
): Offset {
    if (baseRadiusPx <= 0f || baseScaleKm <= 0.0) return Offset.Zero
    val dNorthKm = (lat - userLocation.latitude) * 111.0
    val dEastKm = (lon - userLocation.longitude) * 111.0 *
        cos(Math.toRadians(userLocation.latitude)).coerceAtLeast(0.25)
    val effR = baseRadiusPx * targetZoom
    return Offset(
        x = -((dEastKm / baseScaleKm) * effR).toFloat(),
        y = +((dNorthKm / baseScaleKm) * effR).toFloat()
    )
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
    reviewsByAdvocate: Map<String, List<AdvocateReview>> = emptyMap(),
    onRadiusChanged: ((Int?) -> Unit)? = null,
    onOpenLocationPicker: (() -> Unit)? = null
) {
    val context = LocalContext.current

    // Pro Map Interactive Filter & Viewport State
    var localRadiusKm by remember(selectedRadiusKm) { mutableStateOf(selectedRadiusKm) }
    var verifiedOnly by remember { mutableStateOf(false) }
    var availableOnly by remember { mutableStateOf(false) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var selectedArea by remember { mutableStateOf<String?>(null) }

    var mapTheme by remember { mutableStateOf(MapVisualTheme.MIDNIGHT_RADAR) }
    var showPinLabels by remember { mutableStateOf(true) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var fullscreenExpanded by remember { mutableStateOf(false) }

    val availableAreas = remember(advocates) {
        advocates.flatMap { it.advocate.practiceAreas }.distinct().take(8)
    }

    // Filter advocates on the map smoothly by distance & quick map toggles
    val mapFilteredAdvocates = remember(
        advocates,
        localRadiusKm,
        verifiedOnly,
        availableOnly,
        favoritesOnly,
        favoriteIds,
        selectedArea
    ) {
        advocates.filter { item ->
            val adv = item.advocate
            val matchesRadius = localRadiusKm == null || item.distanceKm <= localRadiusKm!!
            val matchesVerified = !verifiedOnly || adv.verificationStatus == "VERIFIED"
            val matchesAvailable = !availableOnly || adv.availabilityStatus.equals("AVAILABLE", ignoreCase = true)
            val matchesFav = !favoritesOnly || adv.id in favoriteIds
            val matchesArea = selectedArea == null || adv.practiceAreas.any { it.equals(selectedArea, ignoreCase = true) }
            matchesRadius && matchesVerified && matchesAvailable && matchesFav && matchesArea
        }.sortedBy { it.distanceKm }
    }

    var selectedAdvocateId by remember(mapFilteredAdvocates) {
        mutableStateOf(mapFilteredAdvocates.firstOrNull()?.advocate?.id)
    }
    var activeClusterItems by remember(mapFilteredAdvocates, zoomScale, localRadiusKm) {
        mutableStateOf<List<AdvocateWithDistance>>(emptyList())
    }

    val selectedIndex = remember(mapFilteredAdvocates, selectedAdvocateId) {
        mapFilteredAdvocates.indexOfFirst { it.advocate.id == selectedAdvocateId }
            .let { if (it >= 0) it else if (mapFilteredAdvocates.isNotEmpty()) 0 else -1 }
    }
    val selectedItem = if (selectedIndex in mapFilteredAdvocates.indices) mapFilteredAdvocates[selectedIndex] else null

    val baseScaleKm = remember(mapFilteredAdvocates, localRadiusKm) {
        localRadiusKm?.toDouble()?.coerceAtLeast(2.0)
            ?: max(15.0, (mapFilteredAdvocates.maxOfOrNull { it.distanceKm } ?: 45.0) * 1.15)
    }

    val railListState = rememberLazyListState()
    var lastBaseRadiusPx by remember { mutableFloatStateOf(300f) }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) {
            runCatching { railListState.animateScrollToItem(selectedIndex) }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Pro Map Distance & Quick-Option Control Bar
        MapFilterControlStrip(
            activeRadiusKm = localRadiusKm,
            onSelectRadius = { km ->
                localRadiusKm = km
                zoomScale = 1f
                panOffset = Offset.Zero
                onRadiusChanged?.invoke(km)
            },
            verifiedOnly = verifiedOnly,
            onToggleVerified = { verifiedOnly = !verifiedOnly },
            availableOnly = availableOnly,
            onToggleAvailable = { availableOnly = !availableOnly },
            favoritesOnly = favoritesOnly,
            onToggleFavorites = { favoritesOnly = !favoritesOnly },
            favoriteCount = favoriteIds.size,
            availableAreas = availableAreas,
            selectedArea = selectedArea,
            onSelectArea = { selectedArea = it }
        )

        // 2. Interactive Radar / Atlas Map Viewport (Inline)
        ProMapViewportBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(370.dp)
                .testTag("advocate_map_canvas"),
            userLocation = userLocation,
            filteredAdvocates = mapFilteredAdvocates,
            baseScaleKm = baseScaleKm,
            mapTheme = mapTheme,
            zoomScale = zoomScale,
            panOffset = panOffset,
            showPinLabels = showPinLabels,
            selectedItem = selectedItem,
            selectedIndex = selectedIndex,
            isExpandedDialog = false,
            onZoomAndPan = { zoomFactor, panDelta, baseMinDimPx ->
                val nextZoom = (zoomScale * zoomFactor).coerceIn(0.6f, 10f)
                zoomScale = nextZoom
                val maxPan = baseMinDimPx * 0.95f * nextZoom
                panOffset = Offset(
                    x = (panOffset.x + panDelta.x).coerceIn(-maxPan, maxPan),
                    y = (panOffset.y + panDelta.y).coerceIn(-maxPan, maxPan)
                )
            },
            onViewportRadiusPx = { lastBaseRadiusPx = it },
            onCycleTheme = {
                val vals = MapVisualTheme.entries
                mapTheme = vals[(vals.indexOf(mapTheme) + 1) % vals.size]
            },
            onToggleLabels = { showPinLabels = !showPinLabels },
            onRecenter = {
                zoomScale = 1f
                panOffset = Offset.Zero
            },
            onToggleExpand = { fullscreenExpanded = true },
            onOpenLocationPicker = onOpenLocationPicker,
            onSelectSinglePin = { item ->
                selectedAdvocateId = item.advocate.id
                activeClusterItems = emptyList()
            },
            onSelectClusterPin = { clusterList ->
                activeClusterItems = clusterList
                clusterList.firstOrNull()?.let { first ->
                    selectedAdvocateId = first.advocate.id
                }
            },
            onStepAdvocate = { delta ->
                if (mapFilteredAdvocates.isNotEmpty()) {
                    val cur = if (selectedIndex < 0) 0 else selectedIndex
                    val next = (cur + delta + mapFilteredAdvocates.size) % mapFilteredAdvocates.size
                    val nextItem = mapFilteredAdvocates[next]
                    selectedAdvocateId = nextItem.advocate.id
                    activeClusterItems = emptyList()
                    if (zoomScale > 1.25f) {
                        panOffset = computePanToCenterCoordinate(
                            lat = nextItem.advocate.latitude,
                            lon = nextItem.advocate.longitude,
                            userLocation = userLocation,
                            baseScaleKm = baseScaleKm,
                            baseRadiusPx = lastBaseRadiusPx,
                            targetZoom = zoomScale
                        )
                    }
                }
            },
            onViewProfile = onViewProfile,
            onDirections = { adv -> openAdvocateDirectionsInMaps(context, adv) }
        )

        // 3. Multi-Advocate Cluster Disambiguation Panel (Shown whenever a multi-advocate point is clicked!)
        AnimatedVisibility(
            visible = activeClusterItems.size > 1,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            ClusterAdvocatesPickerCard(
                clusterItems = activeClusterItems,
                selectedAdvocateId = selectedAdvocateId,
                onSelectAdvocate = { adv -> selectedAdvocateId = adv.advocate.id },
                onZoomAndSpread = {
                    val anchor = activeClusterItems.firstOrNull()?.advocate
                    val targetZoom = max(zoomScale * 2.4f, 3.2f).coerceAtMost(10f)
                    zoomScale = targetZoom
                    panOffset = if (anchor != null) {
                        computePanToCenterCoordinate(
                            lat = anchor.latitude,
                            lon = anchor.longitude,
                            userLocation = userLocation,
                            baseScaleKm = baseScaleKm,
                            baseRadiusPx = lastBaseRadiusPx,
                            targetZoom = targetZoom
                        )
                    } else {
                        Offset.Zero
                    }
                    activeClusterItems = emptyList()
                },
                onClose = { activeClusterItems = emptyList() }
            )
        }

        // 4. Ranked Distance Quick-Jump Explorer Strip (All Multiple Advocates Sorted by Distance)
        if (mapFilteredAdvocates.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Advocates by Distance (${mapFilteredAdvocates.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap any card or map pin",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LazyRow(
                    state = railListState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 6.dp),
                    modifier = Modifier.testTag("map_distance_explorer_rail")
                ) {
                    itemsIndexed(mapFilteredAdvocates, key = { _, it -> it.advocate.id }) { idx, item ->
                        val adv = item.advocate
                        val isSel = adv.id == selectedItem?.advocate?.id
                        val isVerified = adv.verificationStatus == "VERIFIED"
                        Surface(
                            modifier = Modifier
                                .width(196.dp)
                                .clickable {
                                    selectedAdvocateId = adv.id
                                    activeClusterItems = emptyList()
                                    if (zoomScale > 1.25f) {
                                        panOffset = computePanToCenterCoordinate(
                                            lat = adv.latitude,
                                            lon = adv.longitude,
                                            userLocation = userLocation,
                                            baseScaleKm = baseScaleKm,
                                            baseRadiusPx = lastBaseRadiusPx,
                                            targetZoom = zoomScale
                                        )
                                    }
                                }
                                .testTag("map_rail_adv_${adv.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSel) NavyPrimary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isSel) 1.5.dp else 1.dp,
                                color = if (isSel) GoldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            ),
                            shadowElevation = if (isSel) 4.dp else 1.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isSel) GoldAccent else MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "#${idx + 1} • ${formatDistanceKm(item.distanceKm)}",
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSel) NavyDark else MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (isVerified) {
                                        Icon(
                                            imageVector = Icons.Filled.VerifiedUser,
                                            contentDescription = "Verified Advocate",
                                            tint = if (isSel) GoldBright else VerifiedGreen,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = adv.fullName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${adv.practiceAreas.firstOrNull() ?: "Legal"} • ${adv.city}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSel) Color(0xFFD6E2F5) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Selected Pin Action Card OR Empty Filter Reset Card
        if (selectedItem != null) {
            val selAdv = selectedItem.advocate
            val (bearingDeg, bearingDir) = remember(userLocation, selAdv) {
                computeCompassBearing(
                    userLocation.latitude,
                    userLocation.longitude,
                    selAdv.latitude,
                    selAdv.longitude
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GoldContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Explore,
                                contentDescription = null,
                                tint = OnGoldContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Pin #${selectedIndex + 1} Selected • ${formatDistanceKm(selectedItem.distanceKm)} ($bearingDir ${bearingDeg}°)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = OnGoldContainer
                                )
                                Text(
                                    text = "${selAdv.officeAddress.take(48)} • ${selAdv.city}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnGoldContainer.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        TextButton(
                            onClick = { openAdvocateDirectionsInMaps(context, selAdv) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("map_selected_directions_btn")
                        ) {
                            Icon(Icons.Filled.Directions, contentDescription = "Open Directions", modifier = Modifier.size(16.dp), tint = NavyPrimary)
                            Spacer(Modifier.width(4.dp))
                            Text("Directions", fontWeight = FontWeight.Bold, color = NavyPrimary)
                        }
                    }
                }

                AdvocateDirectoryCard(
                    item = selectedItem,
                    onViewProfile = { onViewProfile(selAdv) },
                    onSubmitEnquiry = { onSubmitEnquiry(selAdv) },
                    isFavorite = selAdv.id in favoriteIds,
                    onToggleFavorite = onToggleFavorite?.let { cb -> { cb(selAdv) } },
                    reviews = reviewsByAdvocate[selAdv.id].orEmpty()
                )
            }
        } else {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(30.dp))
                    Text("No Advocates in This Map Filter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Try expanding the distance radius to All India or clearing the map filters.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            localRadiusKm = null
                            verifiedOnly = false
                            availableOnly = false
                            favoritesOnly = false
                            selectedArea = null
                            zoomScale = 1f
                            panOffset = Offset.Zero
                            onRadiusChanged?.invoke(null)
                        }
                    ) {
                        Text("Show All India Pins")
                    }
                }
            }
        }
    }

    // 6. Fullscreen Pro Interactive Map Dialog
    if (fullscreenExpanded) {
        Dialog(
            onDismissRequest = { fullscreenExpanded = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pro Advocate Geo-Explorer",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${mapFilteredAdvocates.size} advocates around ${userLocation.city}, ${userLocation.state}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { fullscreenExpanded = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close Fullscreen Map")
                        }
                    }

                    MapFilterControlStrip(
                        activeRadiusKm = localRadiusKm,
                        onSelectRadius = { km ->
                            localRadiusKm = km
                            zoomScale = 1f
                            panOffset = Offset.Zero
                            onRadiusChanged?.invoke(km)
                        },
                        verifiedOnly = verifiedOnly,
                        onToggleVerified = { verifiedOnly = !verifiedOnly },
                        availableOnly = availableOnly,
                        onToggleAvailable = { availableOnly = !availableOnly },
                        favoritesOnly = favoritesOnly,
                        onToggleFavorites = { favoritesOnly = !favoritesOnly },
                        favoriteCount = favoriteIds.size,
                        availableAreas = availableAreas,
                        selectedArea = selectedArea,
                        onSelectArea = { selectedArea = it }
                    )

                    ProMapViewportBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        userLocation = userLocation,
                        filteredAdvocates = mapFilteredAdvocates,
                        baseScaleKm = baseScaleKm,
                        mapTheme = mapTheme,
                        zoomScale = zoomScale,
                        panOffset = panOffset,
                        showPinLabels = showPinLabels,
                        selectedItem = selectedItem,
                        selectedIndex = selectedIndex,
                        isExpandedDialog = true,
                        onZoomAndPan = { zoomFactor, panDelta, baseMinDimPx ->
                            val nextZoom = (zoomScale * zoomFactor).coerceIn(0.6f, 10f)
                            zoomScale = nextZoom
                            val maxPan = baseMinDimPx * 0.95f * nextZoom
                            panOffset = Offset(
                                x = (panOffset.x + panDelta.x).coerceIn(-maxPan, maxPan),
                                y = (panOffset.y + panDelta.y).coerceIn(-maxPan, maxPan)
                            )
                        },
                        onViewportRadiusPx = { lastBaseRadiusPx = it },
                        onCycleTheme = {
                            val vals = MapVisualTheme.entries
                            mapTheme = vals[(vals.indexOf(mapTheme) + 1) % vals.size]
                        },
                        onToggleLabels = { showPinLabels = !showPinLabels },
                        onRecenter = {
                            zoomScale = 1f
                            panOffset = Offset.Zero
                        },
                        onToggleExpand = { fullscreenExpanded = false },
                        onOpenLocationPicker = onOpenLocationPicker,
                        onSelectSinglePin = { item ->
                            selectedAdvocateId = item.advocate.id
                            activeClusterItems = emptyList()
                        },
                        onSelectClusterPin = { clusterList ->
                            activeClusterItems = clusterList
                            clusterList.firstOrNull()?.let { selectedAdvocateId = it.advocate.id }
                        },
                        onStepAdvocate = { delta ->
                            if (mapFilteredAdvocates.isNotEmpty()) {
                                val cur = if (selectedIndex < 0) 0 else selectedIndex
                                val next = (cur + delta + mapFilteredAdvocates.size) % mapFilteredAdvocates.size
                                val nextItem = mapFilteredAdvocates[next]
                                selectedAdvocateId = nextItem.advocate.id
                                activeClusterItems = emptyList()
                                if (zoomScale > 1.25f) {
                                    panOffset = computePanToCenterCoordinate(
                                        lat = nextItem.advocate.latitude,
                                        lon = nextItem.advocate.longitude,
                                        userLocation = userLocation,
                                        baseScaleKm = baseScaleKm,
                                        baseRadiusPx = lastBaseRadiusPx,
                                        targetZoom = zoomScale
                                    )
                                }
                            }
                        },
                        onViewProfile = { adv ->
                            fullscreenExpanded = false
                            onViewProfile(adv)
                        },
                        onDirections = { adv -> openAdvocateDirectionsInMaps(context, adv) }
                    )

                    if (activeClusterItems.size > 1) {
                        ClusterAdvocatesPickerCard(
                            clusterItems = activeClusterItems,
                            selectedAdvocateId = selectedAdvocateId,
                            onSelectAdvocate = { adv -> selectedAdvocateId = adv.advocate.id },
                            onZoomAndSpread = {
                                val anchor = activeClusterItems.firstOrNull()?.advocate
                                val targetZoom = max(zoomScale * 2.4f, 3.2f).coerceAtMost(10f)
                                zoomScale = targetZoom
                                panOffset = if (anchor != null) {
                                    computePanToCenterCoordinate(
                                        lat = anchor.latitude,
                                        lon = anchor.longitude,
                                        userLocation = userLocation,
                                        baseScaleKm = baseScaleKm,
                                        baseRadiusPx = lastBaseRadiusPx,
                                        targetZoom = targetZoom
                                    )
                                } else {
                                    Offset.Zero
                                }
                                activeClusterItems = emptyList()
                            },
                            onClose = { activeClusterItems = emptyList() }
                        )
                    } else if (selectedItem != null) {
                        val selAdv = selectedItem.advocate
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${selAdv.fullName} (${formatDistanceKm(selectedItem.distanceKm)})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${selAdv.practiceAreas.take(2).joinToString(" • ")} • ${selAdv.city}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { openAdvocateDirectionsInMaps(context, selAdv) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Button(
                                        onClick = {
                                            fullscreenExpanded = false
                                            onViewProfile(selAdv)
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("Profile")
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

@Composable
private fun MapFilterControlStrip(
    activeRadiusKm: Int?,
    onSelectRadius: (Int?) -> Unit,
    verifiedOnly: Boolean,
    onToggleVerified: () -> Unit,
    availableOnly: Boolean,
    onToggleAvailable: () -> Unit,
    favoritesOnly: Boolean,
    onToggleFavorites: () -> Unit,
    favoriteCount: Int,
    availableAreas: List<String>,
    selectedArea: String?,
    onSelectArea: (String?) -> Unit
) {
    val radiusChoices = listOf(
        null to "All India",
        5 to "5 km",
        10 to "10 km",
        25 to "25 km",
        50 to "50 km",
        150 to "150 km"
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            radiusChoices.forEach { (km, label) ->
                FilterChip(
                    selected = activeRadiusKm == km,
                    onClick = { onSelectRadius(km) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NavyPrimary,
                        selectedLabelColor = GoldBright
                    )
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = verifiedOnly,
                onClick = onToggleVerified,
                label = { Text("Verified ✓", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = availableOnly,
                onClick = onToggleAvailable,
                label = { Text("Available Now", style = MaterialTheme.typography.labelSmall) }
            )
            FilterChip(
                selected = favoritesOnly,
                onClick = onToggleFavorites,
                label = { Text("Saved ($favoriteCount)", style = MaterialTheme.typography.labelSmall) },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Bookmark,
                        contentDescription = null,
                        tint = if (favoritesOnly) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            )
            if (availableAreas.isNotEmpty()) {
                FilterChip(
                    selected = selectedArea != null,
                    onClick = {
                        if (selectedArea == null) {
                            onSelectArea(availableAreas.first())
                        } else {
                            val idx = availableAreas.indexOf(selectedArea)
                            onSelectArea(if (idx + 1 < availableAreas.size) availableAreas[idx + 1] else null)
                        }
                    },
                    label = { Text(selectedArea ?: "All Practice Areas", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = {
                        Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                )
            }
        }
    }
}

@Composable
private fun ProMapViewportBox(
    modifier: Modifier,
    userLocation: ResolvedLocation,
    filteredAdvocates: List<AdvocateWithDistance>,
    baseScaleKm: Double,
    mapTheme: MapVisualTheme,
    zoomScale: Float,
    panOffset: Offset,
    showPinLabels: Boolean,
    selectedItem: AdvocateWithDistance?,
    selectedIndex: Int,
    isExpandedDialog: Boolean,
    onZoomAndPan: (zoomFactor: Float, panDelta: Offset, baseMinDimPx: Float) -> Unit,
    onViewportRadiusPx: (Float) -> Unit,
    onCycleTheme: () -> Unit,
    onToggleLabels: () -> Unit,
    onRecenter: () -> Unit,
    onToggleExpand: () -> Unit,
    onOpenLocationPicker: (() -> Unit)?,
    onSelectSinglePin: (AdvocateWithDistance) -> Unit,
    onSelectClusterPin: (List<AdvocateWithDistance>) -> Unit,
    onStepAdvocate: (Int) -> Unit,
    onViewProfile: (AdvocateProfile) -> Unit,
    onDirections: (AdvocateProfile) -> Unit
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val infiniteTransition = rememberInfiniteTransition(label = "radar_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_ring"
    )

    val positionedList = remember(filteredAdvocates, userLocation, baseScaleKm) {
        // Project geographic coordinates to local (eastKm, northKm)
        val raw = filteredAdvocates.mapIndexed { idx, item ->
            val dNorthKm = (item.advocate.latitude - userLocation.latitude) * 111.0
            val dEastKm = (item.advocate.longitude - userLocation.longitude) * 111.0 *
                cos(Math.toRadians(userLocation.latitude)).coerceAtLeast(0.25)
            Triple(idx, item, Offset(dEastKm.toFloat(), dNorthKm.toFloat()))
        }

        // Group same-coordinate or ultra-close (<0.2 km) advocates so they fan out cleanly along a micro-spiral when zoomed in
        val buckets = linkedMapOf<Pair<Int, Int>, MutableList<Triple<Int, AdvocateWithDistance, Offset>>>()
        raw.forEach { entry ->
            val key = (entry.third.x * 5f).roundToInt() to (entry.third.y * 5f).roundToInt()
            buckets.getOrPut(key) { mutableListOf() }.add(entry)
        }

        val spreadRadiusKm = max(0.38, baseScaleKm * 0.055)
        buckets.values.flatMap { group ->
            if (group.size <= 1) {
                group.map { (idx, item, off) ->
                    PositionedMapAdvocate(
                        rankIndex = idx,
                        item = item,
                        rawXKm = off.x.toDouble(),
                        rawYKm = off.y.toDouble(),
                        spreadXKm = off.x.toDouble(),
                        spreadYKm = off.y.toDouble(),
                        isMicroSpread = false
                    )
                }
            } else {
                val goldenAngle = PI * (3.0 - sqrt(5.0))
                group.mapIndexed { posInGroup, (idx, item, off) ->
                    val angle = posInGroup * goldenAngle
                    val rKm = spreadRadiusKm * sqrt((posInGroup + 1).toDouble() / group.size.toDouble())
                    PositionedMapAdvocate(
                        rankIndex = idx,
                        item = item,
                        rawXKm = off.x.toDouble(),
                        rawYKm = off.y.toDouble(),
                        spreadXKm = off.x + rKm * cos(angle),
                        spreadYKm = off.y + rKm * sin(angle),
                        isMicroSpread = true
                    )
                }
            }
        }.sortedBy { it.rankIndex }
    }

    val latestOnZoomAndPan by rememberUpdatedState(onZoomAndPan)

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.radialGradient(colors = listOf(mapTheme.bgTop, mapTheme.bgBottom)))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val minDim = min(size.width.toFloat(), size.height.toFloat())
                    latestOnZoomAndPan(zoom, pan, minDim)
                }
            }
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val baseRadiusPx = min(widthPx, heightPx) * 0.41f
        SideEffect { onViewportRadiusPx(baseRadiusPx) }
        val effectiveRadiusPx = baseRadiusPx * zoomScale
        val center = Offset(widthPx / 2f + panOffset.x, heightPx / 2f + panOffset.y)
        val clusterThresholdPx = with(density) { 36.dp.toPx() }

        // Build zoom-adaptive visual nodes (either distinct pin or cluster pin if overlapping on screen)
        val plotNodes = remember(positionedList, center, effectiveRadiusPx, baseScaleKm, zoomScale) {
            fun toScreen(xKm: Double, yKm: Double): Offset {
                val sx = center.x + ((xKm / baseScaleKm) * effectiveRadiusPx).toFloat()
                val sy = center.y - ((yKm / baseScaleKm) * effectiveRadiusPx).toFloat()
                return Offset(sx, sy)
            }

            // When zoomed in enough (>= 2.2x), use spread coordinates so co-located advocates fan out individually
            val useSpread = zoomScale >= 2.2f
            val nodes = mutableListOf<MapPlotNode>()
            val visited = BooleanArray(positionedList.size)

            for (i in positionedList.indices) {
                if (visited[i]) continue
                val p = positionedList[i]
                val pScreen = toScreen(
                    if (useSpread) p.spreadXKm else p.rawXKm,
                    if (useSpread) p.spreadYKm else p.rawYKm
                )
                val anchorScreen = toScreen(p.rawXKm, p.rawYKm)
                val clusterGroup = mutableListOf(p)
                visited[i] = true

                for (j in (i + 1) until positionedList.size) {
                    if (visited[j]) continue
                    val q = positionedList[j]
                    val qScreen = toScreen(
                        if (useSpread) q.spreadXKm else q.rawXKm,
                        if (useSpread) q.spreadYKm else q.rawYKm
                    )
                    if (hypot(pScreen.x - qScreen.x, pScreen.y - qScreen.y) <= clusterThresholdPx) {
                        clusterGroup.add(q)
                        visited[j] = true
                    }
                }

                if (clusterGroup.size == 1) {
                    nodes.add(
                        MapPlotNode.SinglePin(
                            key = "pin_${p.item.advocate.id}",
                            screenX = pScreen.x,
                            screenY = pScreen.y,
                            node = p,
                            anchorScreenX = anchorScreen.x,
                            anchorScreenY = anchorScreen.y
                        )
                    )
                } else {
                    nodes.add(
                        MapPlotNode.ClusterPin(
                            key = "cluster_${clusterGroup.joinToString("_") { it.item.advocate.id.take(6) }}",
                            screenX = pScreen.x,
                            screenY = pScreen.y,
                            items = clusterGroup,
                            nearestKm = clusterGroup.minOf { it.item.distanceKm }
                        )
                    )
                }
            }
            nodes
        }

        // Cartography Canvas: Coordinate Grid, Distance Rings, Scale Bar, Compass Rose & Geodesic Beam
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
            val microGridStep = (baseRadiusPx * 0.33f * zoomScale).coerceIn(36f, 180f)

            // 1. Latitude / Longitude Graticule Lines
            var gx = center.x % microGridStep
            while (gx < size.width) {
                drawLine(mapTheme.gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                gx += microGridStep
            }
            var gy = center.y % microGridStep
            while (gy < size.height) {
                drawLine(mapTheme.gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                gy += microGridStep
            }

            // Primary Cardinal Axes through User Origin
            drawLine(mapTheme.gridColor.copy(alpha = 0.35f), Offset(center.x, 0f), Offset(center.x, size.height), strokeWidth = 1.5f)
            drawLine(mapTheme.gridColor.copy(alpha = 0.35f), Offset(0f, center.y), Offset(size.width, center.y), strokeWidth = 1.5f)

            // 2. Concentric Kilometer Rings + Exact Distance Ring Labels
            listOf(0.33f, 0.66f, 1.0f).forEach { factor ->
                val rPx = effectiveRadiusPx * factor
                drawCircle(
                    color = mapTheme.ringColor,
                    radius = rPx,
                    center = center,
                    style = Stroke(width = if (factor == 1.0f) 2.2f else 1.4f, pathEffect = dashEffect)
                )
                val ringKm = baseScaleKm * factor
                val ringText = if (ringKm < 10.0) String.format(Locale.US, "%.1f km", ringKm) else "${ringKm.roundToInt()} km"
                val labelPos = Offset(center.x + 6f, (center.y - rPx + 4f).coerceIn(18f, size.height - 24f))
                if (labelPos.x in 10f..(size.width - 65f) && rPx >= 28f) {
                    drawText(
                        textMeasurer = textMeasurer,
                        text = ringText,
                        topLeft = labelPos,
                        style = TextStyle(
                            color = mapTheme.ringLabelColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = MonoFontFamily
                        )
                    )
                }
            }

            // 3. Hairline spokes connecting fanned-out chamber pins to their true geo coordinate
            plotNodes.filterIsInstance<MapPlotNode.SinglePin>().forEach { pin ->
                if (pin.node.isMicroSpread && zoomScale >= 2.2f) {
                    drawLine(
                        color = mapTheme.ringColor,
                        start = Offset(pin.anchorScreenX, pin.anchorScreenY),
                        end = Offset(pin.screenX, pin.screenY),
                        strokeWidth = 1.5f
                    )
                }
            }

            // 4. Glowing Geodesic Bearing Beam to Selected Advocate
            if (selectedItem != null) {
                val selNode = plotNodes.firstOrNull { node ->
                    node.items.any { it.item.advocate.id == selectedItem.advocate.id }
                }
                if (selNode != null) {
                    val target = Offset(selNode.screenX, selNode.screenY)
                    drawLine(
                        color = mapTheme.beamColor.copy(alpha = 0.25f),
                        start = center,
                        end = target,
                        strokeWidth = 8f
                    )
                    drawLine(
                        color = mapTheme.beamColor,
                        start = center,
                        end = target,
                        strokeWidth = 2.6f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)
                    )
                }
            }

            // 5. User GPS Origin Radar Pulse + Blue Beacon
            drawCircle(
                color = Color(0xFF42A5F5).copy(alpha = (1f - pulseProgress) * 0.42f),
                radius = 12f + pulseProgress * 36f,
                center = center,
                style = Stroke(width = 2.4f)
            )
            drawCircle(
                color = Color(0xFF42A5F5).copy(alpha = 0.24f),
                radius = 24f,
                center = center
            )
            drawCircle(
                color = Color(0xFF2196F3),
                radius = 10f,
                center = center
            )
            drawCircle(
                color = Color.White,
                radius = 10f,
                center = center,
                style = Stroke(width = 3f)
            )

            // 6. Compass Rose Indicator (Bottom-Left above Scale Bar)
            val compassCenter = Offset(34f, size.height - 62f)
            drawCircle(color = mapTheme.hudBg, radius = 18f, center = compassCenter)
            drawCircle(color = mapTheme.borderColor, radius = 18f, center = compassCenter, style = Stroke(1.5f))
            val arrowPath = Path().apply {
                moveTo(compassCenter.x, compassCenter.y - 11f)
                lineTo(compassCenter.x - 5f, compassCenter.y + 4f)
                lineTo(compassCenter.x, compassCenter.y + 1f)
                lineTo(compassCenter.x + 5f, compassCenter.y + 4f)
                close()
            }
            drawPath(arrowPath, color = GoldAccent)
            drawText(
                textMeasurer = textMeasurer,
                text = "N",
                topLeft = Offset(compassCenter.x - 4f, compassCenter.y - 29f),
                style = TextStyle(color = mapTheme.hudSubText, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            )

            // 7. Dynamic Real-Kilometer Scale Bar (Bottom-Left)
            val barLengthPx = 90f
            val kmPerBar = (barLengthPx / effectiveRadiusPx) * baseScaleKm
            val scaleText = if (kmPerBar < 1.0) "${(kmPerBar * 1000).roundToInt()} m"
            else if (kmPerBar < 10.0) String.format(Locale.US, "%.1f km", kmPerBar)
            else "${kmPerBar.roundToInt()} km"
            val barY = size.height - 20f
            val barStart = Offset(18f, barY)
            val barEnd = Offset(18f + barLengthPx, barY)
            drawLine(mapTheme.hudText, barStart, barEnd, strokeWidth = 2.5f)
            drawLine(mapTheme.hudText, Offset(barStart.x, barY - 6f), Offset(barStart.x, barY + 2f), strokeWidth = 2.5f)
            drawLine(mapTheme.hudText, Offset(barEnd.x, barY - 6f), Offset(barEnd.x, barY + 2f), strokeWidth = 2.5f)
            drawText(
                textMeasurer = textMeasurer,
                text = scaleText,
                topLeft = Offset(barStart.x + 4f, barY - 17f),
                style = TextStyle(
                    color = mapTheme.hudText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = MonoFontFamily
                )
            )
        }

        // Interactive Pin Overlays Positioned Accurately in Screen Coordinates
        plotNodes.forEach { node ->
            val inBounds = node.screenX in -60f..(widthPx + 60f) && node.screenY in -60f..(heightPx + 60f)
            if (!inBounds) return@forEach

            when (node) {
                is MapPlotNode.SinglePin -> {
                    val adv = node.node.item.advocate
                    val isSelected = adv.id == selectedItem?.advocate?.id
                    val isVerified = adv.verificationStatus == "VERIFIED"
                    val isAvail = adv.availabilityStatus.equals("AVAILABLE", ignoreCase = true)
                    val pinScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.18f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f),
                        label = "pin_scale"
                    )
                    val halfBoxPx = with(density) { 24.dp.toPx() }
                    val showTag = showPinLabels && (isSelected || node.node.rankIndex < 5 || zoomScale >= 1.8f)

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (node.screenX - halfBoxPx).roundToInt(),
                                    (node.screenY - halfBoxPx).roundToInt()
                                )
                            }
                            .zIndex(if (isSelected) 10f else 2f)
                            .scale(pinScale)
                            .clickable { onSelectSinglePin(node.node.item) }
                            .testTag("map_pin_${adv.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Surface(
                                    modifier = Modifier
                                        .size(if (isSelected) 38.dp else 32.dp)
                                        .shadow(if (isSelected) 8.dp else 3.dp, CircleShape),
                                    shape = CircleShape,
                                    color = when {
                                        isSelected -> GoldAccent
                                        isVerified -> NavyPrimary
                                        else -> Color(0xFF334E6E)
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 2.5.dp else 1.5.dp,
                                        color = if (isSelected) Color.White else GoldBright.copy(alpha = 0.85f)
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = advocateInitials(adv.fullName),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) NavyDark else Color.White,
                                            fontSize = if (isSelected) 11.sp else 10.sp
                                        )
                                    }
                                }
                                // Live availability dot
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (isAvail) VerifiedGreen else WarningAmber)
                                        .padding(1.dp)
                                )
                            }

                            if (showTag) {
                                Spacer(Modifier.height(2.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isSelected) GoldAccent else mapTheme.hudBg,
                                    border = BorderStroke(0.8.dp, if (isSelected) Color.White else mapTheme.borderColor)
                                ) {
                                    Text(
                                        text = if (isSelected) {
                                            "${advocateShortSurname(adv.fullName)} • ${formatDistanceKm(node.node.item.distanceKm)}"
                                        } else {
                                            "#${node.node.rankIndex + 1} ${formatDistanceKm(node.node.item.distanceKm)}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) NavyDark else mapTheme.hudText,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                is MapPlotNode.ClusterPin -> {
                    val containsSelected = node.items.any { it.item.advocate.id == selectedItem?.advocate?.id }
                    val clusterScale by animateFloatAsState(
                        targetValue = if (containsSelected) 1.14f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f),
                        label = "cluster_scale"
                    )
                    val halfClusterPx = with(density) { 26.dp.toPx() }
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (node.screenX - halfClusterPx).roundToInt(),
                                    (node.screenY - halfClusterPx).roundToInt()
                                )
                            }
                            .zIndex(if (containsSelected) 11f else 5f)
                            .scale(clusterScale)
                            .clickable { onSelectClusterPin(node.items.map { it.item }) }
                            .testTag("map_cluster_${node.key}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                modifier = Modifier
                                    .size(42.dp)
                                    .shadow(6.dp, CircleShape),
                                shape = CircleShape,
                                color = if (containsSelected) GoldAccent else NavyElevated,
                                border = BorderStroke(2.dp, if (containsSelected) Color.White else GoldAccent)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "${node.items.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (containsSelected) NavyDark else Color.White
                                    )
                                    Text(
                                        text = "ADV",
                                        fontSize = 7.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (containsSelected) NavyDark else GoldBright
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = mapTheme.hudBg,
                                border = BorderStroke(0.8.dp, mapTheme.borderColor)
                            ) {
                                Text(
                                    text = "${node.items.size} here • ${formatDistanceKm(node.nearestKm)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = mapTheme.hudText,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top-Left HUD Badge: Location + Pin Summary + Change Location Action
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .then(
                    if (onOpenLocationPicker != null) Modifier.clickable(onClick = onOpenLocationPicker)
                    else Modifier
                ),
            color = mapTheme.hudBg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, mapTheme.borderColor)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (userLocation.fromGps) Icons.Filled.MyLocation else Icons.Filled.LocationOn,
                    contentDescription = "Origin Location",
                    tint = GoldAccent,
                    modifier = Modifier.size(16.dp)
                )
                Column {
                    Text(
                        text = "${userLocation.city}, ${userLocation.state}" + if (onOpenLocationPicker != null) " ▾" else "",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = mapTheme.hudText
                    )
                    Text(
                        text = "${filteredAdvocates.size} advocates • ${String.format(Locale.US, "%.1fx", zoomScale)} zoom",
                        style = MaterialTheme.typography.labelSmall,
                        color = mapTheme.hudSubText
                    )
                }
            }
        }

        // Right-Edge Pro Map Controls Column (Theme, Labels, Zoom +/-, Recenter, Expand)
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            color = mapTheme.hudBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, mapTheme.borderColor)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp)
            ) {
                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.size(38.dp).testTag("map_expand_button")
                ) {
                    Icon(
                        imageVector = if (isExpandedDialog) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                        contentDescription = if (isExpandedDialog) "Exit Fullscreen" else "Expand Fullscreen Map",
                        tint = mapTheme.hudText,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onCycleTheme,
                    modifier = Modifier.size(38.dp).testTag("map_theme_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Layers,
                        contentDescription = "Switch Map Theme (${mapTheme.label})",
                        tint = mapTheme.hudSubText,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onToggleLabels,
                    modifier = Modifier.size(38.dp).testTag("map_labels_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Label,
                        contentDescription = "Toggle Pin Distance Labels",
                        tint = if (showPinLabels) GoldAccent else mapTheme.hudText.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                HorizontalDivider(modifier = Modifier.width(24.dp), color = mapTheme.borderColor)
                IconButton(
                    onClick = { onZoomAndPan(1.45f, Offset.Zero, min(widthPx, heightPx)) },
                    modifier = Modifier.size(38.dp).testTag("map_zoom_in_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Zoom In", tint = mapTheme.hudText, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { onZoomAndPan(1f / 1.45f, Offset.Zero, min(widthPx, heightPx)) },
                    modifier = Modifier.size(38.dp).testTag("map_zoom_out_button")
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Zoom Out", tint = mapTheme.hudText, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onRecenter,
                    modifier = Modifier.size(38.dp).testTag("map_recenter_button")
                ) {
                    Icon(Icons.Filled.CenterFocusStrong, contentDescription = "Recenter Map", tint = GoldAccent, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Bottom-End Floating Selected-Advocate Stepper & Quick Callout Pill inside Map
        if (selectedItem != null) {
            val selAdv = selectedItem.advocate
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(start = 104.dp, end = 10.dp, bottom = 10.dp),
                color = mapTheme.hudBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { onStepAdvocate(-1) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous Advocate Pin",
                            tint = mapTheme.hudText
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable { onViewProfile(selAdv) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = selAdv.fullName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = mapTheme.hudText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (selAdv.verificationStatus == "VERIFIED") {
                                Icon(Icons.Filled.Verified, contentDescription = null, tint = GoldBright, modifier = Modifier.size(13.dp))
                            }
                        }
                        Text(
                            text = "${formatDistanceKm(selectedItem.distanceKm)} • ${selAdv.practiceAreas.firstOrNull() ?: "Legal"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = mapTheme.hudSubText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onDirections(selAdv) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Filled.Directions,
                            contentDescription = "Directions",
                            tint = GoldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { onStepAdvocate(1) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next Advocate Pin",
                            tint = mapTheme.hudText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClusterAdvocatesPickerCard(
    clusterItems: List<AdvocateWithDistance>,
    selectedAdvocateId: String?,
    onSelectAdvocate: (AdvocateWithDistance) -> Unit,
    onZoomAndSpread: () -> Unit,
    onClose: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, GoldAccent),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Groups, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(20.dp))
                    Column {
                        Text(
                            text = "${clusterItems.size} Advocates at This Map Pin",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap any advocate below to inspect or zoom in to separate pins",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onZoomAndSpread,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("cluster_zoom_spread_btn")
                    ) {
                        Icon(Icons.Filled.ZoomIn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Separate")
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close cluster list", modifier = Modifier.size(16.dp))
                    }
                }
            }

            clusterItems.forEach { item ->
                val adv = item.advocate
                val isSelected = adv.id == selectedAdvocateId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectAdvocate(item) }
                        .testTag("cluster_item_${adv.id}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) GoldContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, if (isSelected) GoldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            UserAvatar(
                                name = adv.fullName,
                                photoUrl = adv.photoUrl,
                                sizeDp = 36,
                                showGoldRing = adv.verificationStatus == "VERIFIED",
                                availabilityStatus = adv.availabilityStatus
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = adv.fullName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${adv.practiceAreas.take(2).joinToString(" • ")} • ${adv.courts.firstOrNull() ?: adv.city}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = NavyPrimary
                        ) {
                            Text(
                                text = formatDistanceKm(item.distanceKm),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = GoldBright,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
